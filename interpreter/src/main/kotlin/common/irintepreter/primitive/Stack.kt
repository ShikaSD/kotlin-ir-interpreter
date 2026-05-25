package common.irintepreter.primitive

import irinterpreter.model.ClassSymbol
import irinterpreter.model.FunctionSymbol
import irinterpreter.model.InterpreterElement
import irinterpreter.model.Symbol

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
    class ClassInstance(val symbol: ClassSymbol, val state: State = State()) : Value {
        class State(val values: MutableMap<Symbol, Value> = mutableMapOf())
    }
    class Function(val symbol: FunctionSymbol, val captures: LocalEnv) : Value
    class Const(val data: Any?) : Value
}

class StaticContext {
    // TODO this is a bit ad-hoc, rethink later
    private val ownerToValue: MutableMap<Symbol, Value> = mutableMapOf()

    fun isStaticInitialized(symbol: Symbol): Boolean {
        return symbol in ownerToValue
    }

    fun staticInitFrame(ownerSymbol: Symbol): Frame {
//        val owner = ownerSymbol.owner
//        require(owner is IrDeclarationContainer) {
//            "Owner symbol must have declaration to initialize"
//        }
//
        val frame = Frame(owner = ownerSymbol)
//
//        owner.declarations.forEach {
//            if (it is IrProperty) {
//                if (it.backingField?.initializer != null) {
//                    frame.pushInstruction(Instruction.StaticInit(it.backingField!!.symbol))
//                    frame.pushIrCompound(it.backingField!!.initializer!!)
//                }
//            }
//        }

        return frame
    }

    operator fun get(elementSymbol: Symbol): Value {
        return ownerToValue[elementSymbol]
            ?: throw IllegalStateException("Value for ${elementSymbol.owner.dump()} is not found")
    }

    operator fun set(symbol: Symbol, value: Value) {
        ownerToValue[symbol] = value
    }
}

sealed interface Instruction {
    class Unfold(val element: InterpreterElement) : Instruction
    class Execute(val element: InterpreterElement) : Instruction
    class StaticInit(val elementSymbol: Symbol) : Instruction
}
