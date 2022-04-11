package irinterpreter.primitive

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.IrType
import java.util.IdentityHashMap

class Frame(val owner: IrSymbol?, val locals: LocalEnv = LocalEnv()) {
    var currentInstruction: Instruction? = null
    val values: ArrayDeque<Value> = ArrayDeque()
    val instructions: ArrayDeque<Instruction> = ArrayDeque()
}

fun Frame.pushIrCompound(element: IrElement) =
    pushInstruction(Instruction.IrCompound(element))

fun Frame.pushIrSingle(element: IrElement) =
    pushInstruction(Instruction.IrSingle(element))

fun Frame.pushInstruction(instruction: Instruction) =
    instructions.addLast(instruction)

fun Frame.popInstruction(): Instruction =
    instructions.removeLast()

fun Frame.pushValue(value: Value) =
    values.addLast(value)

fun Frame.pushValue(value: Any?, irType: IrType?) =
    pushValue(Value.Const(value, irType))

fun Frame.pushClassValue(irSymbol: IrClassSymbol) =
    pushValue(Value.ClassInstance(irSymbol, Value.ClassInstance.State()))

fun Frame.dupValue() =
    values.addLast(values.last())

fun Frame.popValue() =
    values.removeLastOrNull()

class LocalEnv(val parents: MutableList<LocalEnv> = mutableListOf()) {
    private val values: MutableMap<IrSymbol, Value> = IdentityHashMap()

    operator fun get(symbol: IrSymbol): Value? =
        values[symbol] ?: findValueInParents(symbol)

    operator fun set(symbol: IrSymbol, value: Value) {
        values[symbol] = value
    }

    private fun findValueInParents(symbol: IrSymbol): Value? {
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
