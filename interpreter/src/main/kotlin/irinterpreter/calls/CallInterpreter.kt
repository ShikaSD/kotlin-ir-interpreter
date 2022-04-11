package irinterpreter.calls

import copied.interpretBinaryFunction
import copied.interpretTernaryFunction
import copied.interpretUnaryFunction
import irinterpreter.primitive.Frame
import irinterpreter.IrInterpreterContext
import irinterpreter.primitive.LocalEnv
import irinterpreter.primitive.Value
import irinterpreter.primitive.popValue
import irinterpreter.primitive.pushIrCompound
import irinterpreter.primitive.pushValue
import irinterpreter.reflection.getKotlinLikeMethod
import irinterpreter.reflection.reflected
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrSetValue
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classifierOrFail
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.ir.util.statements

fun interpretDefinedCall(expression: IrFunctionAccessExpression, context: IrInterpreterContext) {
    val owner = expression.symbol.owner
    val stack = context.stack

    var realFunction = owner
    val capturedLocals = mutableListOf<LocalEnv>()

    // TODO: this thing it too ad-hoc, clean up this logic

    val dispatchReceiverValue = expression.dispatchReceiver?.let {
        val value = stack.currentFrame.popValue()
            ?: throw IllegalStateException("Expected value on stack for dispatch receiver in ${expression.dump()}")
        if (value is Value.Function) {
            capturedLocals += value.captures
        }
        value
    }

    val extensionReceiverValue = expression.extensionReceiver?.let {
        val value = stack.currentFrame.popValue()
            ?: throw IllegalStateException("Expected value on stack for extension receiver in ${expression.dump()}")
        if (value is Value.Function) {
            capturedLocals += value.captures
        }
        value
    }

    if (owner.body == null) {
        if (dispatchReceiverValue is Value.Function) {
            realFunction = dispatchReceiverValue.symbol.owner
        } else {
            TODO("owner body is empty with receiver $dispatchReceiverValue")
        }
    }

    val frame = Frame(realFunction.symbol, locals = LocalEnv(capturedLocals))
    if (expression.dispatchReceiver != null) {
        frame.locals[owner.dispatchReceiverParameter!!.symbol] = dispatchReceiverValue!!
    }
    if (expression.extensionReceiver != null) {
        frame.locals[owner.extensionReceiverParameter!!.symbol] = extensionReceiverValue!!
    }

    if (realFunction.returnType.isUnit()) {
        // FIXME: there could be other values on stack
        frame.pushValue(Value.Const(Unit))
    }

    for (statement in realFunction.body!!.statements.asReversed()) {
        frame.pushIrCompound(statement)
    }

    for (argumentIndex in 0 until expression.valueArgumentsCount) {
        val parameter = owner.valueParameters[argumentIndex]
        val argument = expression.getValueArgument(argumentIndex)
        if (argument != null) {
            val argumentValue = stack.currentFrame.popValue()
                ?: throw IllegalStateException("Expected value on stack for parameter ${parameter.name} in ${expression.dump()}")
            frame.locals[parameter.symbol] = argumentValue
        } else {
            frame.pushIrCompound(IrSetDefaultValue(parameter))
        }
    }

    stack.pushFrame(frame)
}

private class IrSetDefaultValue(parameter: IrValueParameter) : IrSetValue() {
    val defaultIrExpression = parameter.defaultValue?.expression
        ?: throw IllegalStateException("Expected default value for parameter ${parameter.name}")

    override val startOffset: Int = SYNTHETIC_OFFSET
    override val endOffset: Int = SYNTHETIC_OFFSET
    override val origin: IrStatementOrigin? = null
    override val symbol: IrValueSymbol = parameter.symbol
    override var type: IrType = parameter.type
    override var value: IrExpression = defaultIrExpression
}

fun interpretBuiltinsCall(expression: IrCall, context: IrInterpreterContext) {
    val owner = expression.symbol.owner
    val stack = context.stack

    // BuiltIns function
    val parameters = listOfNotNull(
        owner.dispatchReceiverParameter,
        owner.extensionReceiverParameter,
        *owner.valueParameters.toTypedArray()
    )

    fun popSimpleValue(): Any? =
        (stack.currentFrame.popValue() as Value.Const).data

    val result = when (parameters.size) {
        1 -> interpretUnaryFunction(
            owner.name.asString(),
            parameters[0].type.getMappedName(),
            popSimpleValue()
        )
        2 -> interpretBinaryFunction(
            owner.name.asString(),
            parameters[0].type.getMappedName(),
            parameters[1].type.getMappedName(),
            popSimpleValue(),
            popSimpleValue(),
        )
        3 -> interpretTernaryFunction(
            owner.name.asString(),
            parameters[0].type.getMappedName(),
            parameters[1].type.getMappedName(),
            parameters[2].type.getMappedName(),
            popSimpleValue(),
            popSimpleValue(),
            popSimpleValue(),
        )
        else -> throw IllegalStateException("Unknown built-in function ${owner.dump()}")
    }
    stack.currentFrame.pushValue(result, expression.type)
}

private fun IrType.getMappedName(): String {
    if (this !is IrSimpleType) return this.render()
    return (this.classifierOrFail.owner as IrDeclarationWithName).name.asString() + (if (this.hasQuestionMark) "?" else "")
}

fun interpretReflectionCall(expression: IrCall, context: IrInterpreterContext) {
    val owner = expression.symbol.owner
    val cls = owner.parentAsClass

    // Step 1. Searching for the method:
    val reflectedOwner = cls.defaultType.reflected()
    val reflectedParams = mutableListOf<Class<*>>()

    if (owner.extensionReceiverParameter != null) {
        reflectedParams += owner.extensionReceiverParameter!!.type.reflected()
    }

    owner.valueParameters.forEach {
        reflectedParams += it.type.reflected()
    }

    val methodName = owner.name.asString()
    val method = reflectedOwner.getKotlinLikeMethod(methodName, reflectedParams.toTypedArray())
        ?: throw IllegalStateException("Couldn't find $methodName in $reflectedOwner with params $reflectedParams")
    method.isAccessible = true

    // Step 2: Invoking the found method
    val dispatchReceiver = expression.dispatchReceiver?.let {
        context.stack.currentFrame.popValue()
            ?: throw IllegalStateException("Expected value on stack for receiver in ${expression.dump()}")
    }

    val arguments = mutableListOf<Any?>()

    expression.extensionReceiver?.let {
        val value = context.stack.currentFrame.popValue()
            ?: throw IllegalStateException("Expected value on stack for receiver in ${expression.dump()}")
        arguments += value.reflected(context)
    }

    for (i in (0 until expression.valueArgumentsCount)) {
        val argument = expression.getValueArgument(i)
        if (argument != null) {
            val value = context.stack.currentFrame.popValue()
                ?: throw IllegalStateException("Expected value on stack for argument $i in ${expression.dump()}")
            arguments += value.reflected(context)
        }
    }

    val invocationResult = method.invoke(
        dispatchReceiver?.reflected(context),
        *arguments.toTypedArray()
    )

    context.stack.currentFrame.pushValue(invocationResult, null /* TODO */)
}




