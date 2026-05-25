package common.irintepreter.primitive

import irinterpreter.model.ClassSymbol
import irinterpreter.model.InterpreterElement
import irinterpreter.model.Symbol

class Frame(val owner: Symbol?, val locals: LocalEnv = LocalEnv()) {
    var currentInstruction: Instruction? = null
    val values: ArrayDeque<Value> = ArrayDeque()
    val instructions: ArrayDeque<Instruction> = ArrayDeque()
}

fun Frame.unfoldElement(element: InterpreterElement) =
    pushInstruction(Instruction.Unfold(element))

fun Frame.executeElement(element: InterpreterElement) =
    pushInstruction(Instruction.Execute(element))

fun Frame.pushInstruction(instruction: Instruction) =
    instructions.addLast(instruction)

fun Frame.popInstruction(): Instruction =
    instructions.removeLast()

fun Frame.pushValue(value: Value) =
    values.addLast(value)

fun Frame.pushValue(value: Any?) =
    pushValue(Value.Const(value))

fun Frame.pushClassValue(symbol: ClassSymbol) =
    pushValue(Value.ClassInstance(symbol, Value.ClassInstance.State()))

fun Frame.dupValue() =
    values.addLast(values.last())

fun Frame.popValue() =
    values.removeLastOrNull()

class LocalEnv(val parents: MutableList<LocalEnv> = mutableListOf()) {
    private val values: MutableMap<Symbol, Value> = mutableMapOf()

    operator fun get(symbol: Symbol): Value? =
        values[symbol] ?: findValueInParents(symbol)

    operator fun set(symbol: Symbol, value: Value) {
        values[symbol] = value
    }

    private fun findValueInParents(symbol: Symbol): Value? {
        var value: Value? = null
        for (parent in parents) {
            value = parent[symbol]
            if (value != null) {
                break
            }
        }
        return value
    }
}
