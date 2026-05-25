package common.irintepreter

import common.irintepreter.primitive.Frame
import common.irintepreter.primitive.Instruction
import common.irintepreter.primitive.Value
import common.irintepreter.primitive.popInstruction
import common.irintepreter.primitive.popValue
import common.irintepreter.primitive.pushValue
import common.irintepreter.primitive.unfoldElement
import common.irintepreter.visitor.ElementExecutor
import common.irintepreter.visitor.ElementUnfolder
import irinterpreter.model.InterpreterElement

class IrInterpreter(private val context: IrInterpreterContext) {
    private val unfolder = ElementUnfolder(context)
    private val executor = ElementExecutor(context)

    fun interpret(expression: InterpreterElement): Value {
        val frame = Frame(owner = null)
        frame.unfoldElement(expression)

        return interpretFrame(frame)
    }

    fun interpretFrame(frame: Frame): Value {
        val wrapperFrame = Frame(owner = null)
        context.stack.pushFrame(wrapperFrame)
        context.stack.pushFrame(frame)

        execute(context)

        // execute runs until there's only one empty frame left
        context.stack.popFrame()

        return frame.popValue()!!
    }

    private fun execute(context: IrInterpreterContext) {
        val callStack = context.stack
        while (callStack.currentFrame.instructions.isNotEmpty() || callStack.frames.size > 1) {
            // Frame management to connect frames together
            if (callStack.currentFrame.instructions.isEmpty()) {
                val previousFrame = callStack.popFrame()
                if (previousFrame.values.isNotEmpty()) {
                    val value = previousFrame.popValue()!!
                    previousFrame.pushValue(value)
                }
            }

            // Instruction loop
            while (callStack.currentFrame.instructions.isNotEmpty()) {
                val instruction = callStack.currentFrame.popInstruction()
                callStack.currentFrame.currentInstruction = instruction
                when (instruction) {
                    is Instruction.Unfold -> instruction.element.accept(unfolder)
                    is Instruction.Execute -> instruction.element.accept(executor)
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
