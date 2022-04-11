package irinterpreter.visitor

import irinterpreter.IrInterpreterContext
import irinterpreter.calls.interpretBuiltinsCall
import irinterpreter.calls.interpretDefinedCall
import irinterpreter.calls.interpretReflectionCall
import irinterpreter.primitive.Frame
import irinterpreter.primitive.Value
import irinterpreter.primitive.popValue
import irinterpreter.primitive.pushIrCompound
import irinterpreter.primitive.pushValue
import irinterpreter.withCurrentFrame
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.descriptors.IrAbstractDescriptorBasedFunctionFactory
import org.jetbrains.kotlin.ir.expressions.IrBranch
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrDelegatingConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.IrInstanceInitializerCall
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrSetField
import org.jetbrains.kotlin.ir.expressions.IrSetValue
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.types.isAny
import org.jetbrains.kotlin.ir.types.isPrimitiveType
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.isPrimitiveArray
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.visitors.IrElementVisitor
import org.jetbrains.kotlin.psi2ir.generators.COMPARISON_OPERATORS
import org.jetbrains.kotlin.psi2ir.generators.EQUALITY_OPERATORS
import org.jetbrains.kotlin.psi2ir.generators.IDENTITY_OPERATORS

@Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
class IrSingleInterpreter : IrElementVisitor<Unit, IrInterpreterContext> {
    override fun visitElement(element: IrElement, context: IrInterpreterContext) {
        TODO("Don't know how to interpret element: ${element.dump()}")
    }

    override fun visitReturn(expression: IrReturn, context: IrInterpreterContext) {
        with(context) {
            val value = stack.currentFrame.popValue()
            while (stack.currentFrame.owner != expression.returnTargetSymbol) {
                stack.frames.removeLast()
            }
            stack.frames.removeLast()

            if (value != null) {
                stack.currentFrame.pushValue(value)
            }
        }
    }

    override fun visitCall(expression: IrCall, context: IrInterpreterContext) {
        val owner = expression.symbol.owner

        val dispatchReceiverType = owner.dispatchReceiverParameter?.type
        val isBuiltin = (
                dispatchReceiverType != null && (
                        dispatchReceiverType.isPrimitiveArray()
                                || dispatchReceiverType.isPrimitiveType()
                                || dispatchReceiverType.isUnit()
                                || dispatchReceiverType.isAny()
                        // TODO
                ) || expression.origin in COMPARISON_OPERATORS || expression.origin in EQUALITY_OPERATORS || expression.origin in IDENTITY_OPERATORS)

        if (isBuiltin) {
            interpretBuiltinsCall(expression, context)
        } else {
            when (owner.origin) {
                IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB -> {
                    interpretReflectionCall(expression, context)
                }
                IrDeclarationOrigin.DEFINED, IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR, IrAbstractDescriptorBasedFunctionFactory.memberOrigin -> {
                    interpretDefinedCall(expression, context)
                }
                else -> {
                    TODO("Unknown declaration origin: ${owner.origin}")
                }
            }
        }
    }

    override fun visitConstructorCall(expression: IrConstructorCall, context: IrInterpreterContext) {
        val owner = expression.symbol.owner
        if (owner.origin !is IrDeclarationOrigin.DEFINED) {
            throw IllegalArgumentException("Only DEFINED classes are supported atm")
        }
        interpretDefinedCall(expression, context)
    }

    override fun visitDelegatingConstructorCall(expression: IrDelegatingConstructorCall, context: IrInterpreterContext) {
        // TODO
    }

    override fun visitInstanceInitializerCall(expression: IrInstanceInitializerCall, context: IrInterpreterContext) {
        context.withCurrentFrame {
            val classValue = Value.ClassInstance(expression.classSymbol)

            for (property in expression.classSymbol.owner.properties) {
                when (val field = property.backingField) {
                    null -> { /* skip */ }
                    else -> {
                        if (field.initializer != null) {
                            classValue.state.values[field.symbol] = popValue()
                                ?: throw IllegalStateException("Expected value on stack for variable ${expression.dump()}")
                        } else {
                            classValue.state.values[field.symbol] = Value.Const(null, field.type)
                        }
                    }
                }
            }

            pushValue(classValue)
        }
    }

    override fun visitVariable(declaration: IrVariable, context: IrInterpreterContext) {
        with (context) {
            if (declaration.initializer != null) {
                val value = stack.currentFrame.popValue()
                    ?: throw IllegalStateException("Expected value on stack for variable ${declaration.dump()}")
                stack.currentFrame.locals[declaration.symbol] = value
            }
        }
    }

    override fun visitSetValue(expression: IrSetValue, context: IrInterpreterContext) {
        val currentFrame = context.stack.currentFrame
        val value = currentFrame.popValue()
            ?: throw IllegalStateException("Expected value on stack for variable ${expression.symbol.owner.dump()}")

        currentFrame.locals[expression.symbol] = value
    }

    override fun visitGetField(expression: IrGetField, context: IrInterpreterContext) {
        context.withCurrentFrame {
            if (expression.receiver == null) {
                pushValue(context.staticContext[expression.symbol])
            } else {
                val receiver = popValue()
                require(receiver is Value.ClassInstance) {
                    "Get field is not supported for non-interpreted values for now"
                }
                pushValue(receiver.state.values[expression.symbol]!!)
            }
        }
    }

    override fun visitSetField(expression: IrSetField, context: IrInterpreterContext) {
        context.withCurrentFrame {
            if (expression.receiver == null) {
                val value = popValue()
                    ?: throw IllegalStateException("Expected expression value on stack for ${expression.dump()}")
                context.staticContext[expression.symbol] = value
            } else {
                val receiver = popValue()
                val value = popValue()
                    ?: throw IllegalStateException("Expected expression value on stack for ${expression.dump()}")
                require(receiver is Value.ClassInstance) {
                    "Set field is not supported for non-interpreted values for now"
                }
                receiver.state.values[expression.symbol] = value
            }
        }
    }

    override fun visitBranch(branch: IrBranch, context: IrInterpreterContext) {
        context.withCurrentFrame {
            val value = (popValue() as? Value.Const)?.data as? Boolean
                ?: throw IllegalStateException("Expected condition result on stack for ${branch.dump()}")
            if (value) {
                // todo: is there any context to inherit from that frame?
                context.stack.popFrame() // frame with other branches

                val newFrame = Frame(null)
                newFrame.pushIrCompound(branch.result)
                context.stack.pushSubframe(newFrame)
            }
        }
    }

    override fun visitTypeOperator(expression: IrTypeOperatorCall, context: IrInterpreterContext) {
        context.withCurrentFrame {
            when (expression.operator) {
                IrTypeOperator.IMPLICIT_COERCION_TO_UNIT -> {
                    popValue()
                    pushValue(Unit, irType = null)
                }
                else -> {
                    TODO("Unknown type operatoer: ${expression.operator}")
                }
            }
        }
    }
}
