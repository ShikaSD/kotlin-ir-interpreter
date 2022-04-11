package irinterpreter.primitive

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrDeclarationContainer
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.dump

class CallStack {
    val currentFrame: Frame
        get() = frames.last()

    val frames: ArrayDeque<Frame> = ArrayDeque()

    fun pushSubframe(frame: Frame) {
        frame.locals.parents.add(currentFrame.locals)
        frames.addLast(frame)
    }

    fun pushFrame(frame: Frame) {
        frames.addLast(frame)
    }

    fun popFrame(): Frame =
        frames.removeLast()
}

sealed interface Value {
    class ClassInstance(val symbol: IrClassSymbol, val state: State = State()) : Value {
        class State(val values: MutableMap<IrSymbol, Value> = mutableMapOf())
    }
    class Function(val symbol: IrFunctionSymbol, val captures: LocalEnv) : Value
    class Const(val data: Any?, val irType: IrType? = null) : Value
}

class StaticContext {
    // TODO this is a bit ad-hoc, rethink later
    private val ownerToValue = mutableMapOf<IrSymbol, Value>()

    fun isStaticInitialized(symbol: IrSymbol): Boolean {
        return symbol in ownerToValue
    }

    fun staticInitFrame(ownerSymbol: IrSymbol): Frame {
        val owner = ownerSymbol.owner
        require(owner is IrDeclarationContainer) {
            "Owner symbol must have declaration to initialize"
        }

        val frame = Frame(owner = ownerSymbol)

        owner.declarations.forEach {
            if (it is IrProperty) {
                if (it.backingField?.initializer != null) {
                    frame.pushInstruction(Instruction.StaticInit(it.backingField!!.symbol))
                    frame.pushIrCompound(it.backingField!!.initializer!!)
                }
            }
        }

        return frame
    }

    operator fun get(elementSymbol: IrSymbol): Value {
        return ownerToValue[elementSymbol]
            ?: throw IllegalStateException("Value for ${elementSymbol.owner.dump()} is not found")
    }

    operator fun set(symbol: IrSymbol, value: Value) {
        ownerToValue[symbol] = value
    }
}

sealed interface Instruction {
    class IrCompound(val element: IrElement) : Instruction
    class IrSingle(val element: IrElement) : Instruction
    class StaticInit(val elementSymbol: IrSymbol) : Instruction
}
