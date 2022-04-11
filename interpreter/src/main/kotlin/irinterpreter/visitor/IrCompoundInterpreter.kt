package irinterpreter.visitor

import irinterpreter.IrInterpreterContext
import irinterpreter.primitive.Frame
import irinterpreter.primitive.Value
import irinterpreter.primitive.pushIrCompound
import irinterpreter.primitive.pushIrSingle
import irinterpreter.primitive.pushValue
import irinterpreter.withCurrentFrame
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrSymbolOwner
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrBlock
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrExpressionBody
import org.jetbrains.kotlin.ir.expressions.IrFunctionAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrInstanceInitializerCall
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrSetField
import org.jetbrains.kotlin.ir.expressions.IrSetValue
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.visitors.IrElementVisitor

@Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
class IrCompoundInterpreter : IrElementVisitor<Unit, IrInterpreterContext> {
    override fun visitElement(element: IrElement, context: IrInterpreterContext) {
        TODO("Don't know how to interpret element: ${element.dump()}")
    }

    override fun visitConst(expression: IrConst<*>, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushValue(expression.value, expression.type)
        }
    }

    override fun visitReturn(expression: IrReturn, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            pushIrCompound(expression.value)
        }
    }

    override fun visitFunctionAccess(expression: IrFunctionAccessExpression, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            expression.dispatchReceiver?.let { pushIrCompound(it) }
            expression.extensionReceiver?.let { pushIrCompound(it) }
            for (argumentIndex in 0 until expression.valueArgumentsCount) {
                val argumentExpression = expression.getValueArgument(argumentIndex)
                if (argumentExpression != null) {
                    pushIrCompound(argumentExpression)
                }
            }
        }
    }

    override fun visitInstanceInitializerCall(expression: IrInstanceInitializerCall, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            expression.classSymbol.owner.properties.forEach {
                if (it.backingField?.initializer != null) {
                    pushIrCompound(it.backingField!!.initializer!!)
                }
            }
        }
    }

    override fun visitVariable(declaration: IrVariable, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(declaration)
            if (declaration.initializer != null) {
                pushIrCompound(declaration.initializer!!)
            }
        }
    }

    override fun visitGetValue(expression: IrGetValue, context: IrInterpreterContext) {
        context.withCurrentFrame {
            val value = this.locals[expression.symbol]
                    ?: throw IllegalStateException("Can't find value: ${expression.dump()}")
            pushValue(value)
        }
    }

    override fun visitSetValue(expression: IrSetValue, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            pushIrCompound(expression.value)
        }
    }

    override fun visitSetField(expression: IrSetField, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            if (expression.receiver != null) {
                pushIrCompound(expression.receiver!!)
            } else {
                if (!context.staticContext.isStaticInitialized(expression.symbol)) {
                    val parentSymbol = (expression.symbol.owner.parent as IrSymbolOwner).symbol
                    context.stack.pushSubframe(
                        context.staticContext.staticInitFrame(parentSymbol)
                    )
                }
            }
            pushIrCompound(expression.value)
        }
    }

    override fun visitGetField(expression: IrGetField, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            if (expression.receiver != null) {
                pushIrCompound(expression.receiver!!)
            } else {
                if (!context.staticContext.isStaticInitialized(expression.symbol)) {
                    val parentSymbol = (expression.symbol.owner.parent as IrSymbolOwner).symbol
                    context.stack.pushSubframe(
                        context.staticContext.staticInitFrame(parentSymbol)
                    )
                }
            }
        }
    }

    override fun visitWhen(expression: IrWhen, context: IrInterpreterContext) {
        val frame = Frame(null)
        for (branch in expression.branches.asReversed()) {
            frame.pushIrSingle(branch)
            frame.pushIrCompound(branch.condition)
        }
        context.stack.pushSubframe(frame)
    }

    override fun visitExpressionBody(body: IrExpressionBody, context: IrInterpreterContext) {
        val frame = Frame(null)
        frame.pushIrCompound(body.expression)
        context.stack.pushSubframe(frame)
    }

    override fun visitBlock(expression: IrBlock, context: IrInterpreterContext) {
        val frame = Frame(null)
        for (statement in expression.statements.asReversed()) {
            frame.pushIrCompound(statement)
        }
        context.stack.pushSubframe(frame)
    }

    override fun visitFunctionExpression(expression: IrFunctionExpression, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushValue(Value.Function(expression.function.symbol, captures = this.locals))
        }
    }

    override fun visitTypeOperator(expression: IrTypeOperatorCall, context: IrInterpreterContext) {
        context.withCurrentFrame {
            pushIrSingle(expression)
            pushIrCompound(expression.argument)
        }
    }
}
