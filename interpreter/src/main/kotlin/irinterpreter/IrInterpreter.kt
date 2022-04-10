package irinterpreter

import org.jetbrains.kotlin.ir.expressions.IrExpression

class IrInterpreterContext(
    val stack: CallStack = CallStack(),
    val staticContext: StaticContext = StaticContext(),
)

inline fun IrInterpreterContext.withCurrentFrame(block: Frame.() -> Unit) {
    block(stack.currentFrame)
}

class IrInterpreter(private val context: IrInterpreterContext) {
    private val compoundExpressionInterpreter = IrCompoundInterpreter()
    private val singleExpressionInterpreter = IrSingleInterpreter()

    fun interpret(irExpression: IrExpression): Value {
        val frame = Frame(owner = null)
        frame.pushIrCompound(irExpression)

        return interpretFrame(frame)
    }

    fun interpretFrame(frame: Frame): Value {
        val wrapperFrame = Frame(owner = null)
        context.stack.pushFrame(wrapperFrame)
        context.stack.pushFrame(frame)

        execute(context)

        // execute runs until there's only one empty frame left
        context.stack.popFrame()

        return wrapperFrame.popValue()!!
    }

    private fun execute(context: IrInterpreterContext) {
        val callStack = context.stack
        while (callStack.currentFrame.instructions.isNotEmpty() || callStack.frames.size > 1) {
            // Frame management to connect frames together
            if (callStack.currentFrame.instructions.isEmpty()) {
                val previousFrame = callStack.popFrame()
                if (previousFrame.values.isNotEmpty()) {
                    val value = previousFrame.popValue()!!
                    callStack.currentFrame.pushValue(value)
                }
            }

            // Instruction loop
            while (callStack.currentFrame.instructions.isNotEmpty()) {
                val instruction = callStack.currentFrame.popInstruction()
                callStack.currentFrame.currentInstruction = instruction
                when (instruction) {
                    is Instruction.IrCompound -> instruction.element.accept(compoundExpressionInterpreter, context)
                    is Instruction.IrSingle -> instruction.element.accept(singleExpressionInterpreter, context)
                    is Instruction.StaticInit -> {
                        val value = callStack.currentFrame.popValue()!!
                        context.staticContext[instruction.elementSymbol] = value
                    }
                }
            }
            callStack.currentFrame.currentInstruction = null
        }
    }
}
