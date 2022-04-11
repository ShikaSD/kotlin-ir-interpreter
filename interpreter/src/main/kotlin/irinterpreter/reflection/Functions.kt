package irinterpreter.reflection

import irinterpreter.primitive.Frame
import irinterpreter.IrInterpreter
import irinterpreter.IrInterpreterContext
import irinterpreter.primitive.Value
import irinterpreter.primitive.pushIrCompound
import org.jetbrains.kotlin.ir.util.statements

fun Value.Function.reflected(context: IrInterpreterContext): Any {
    val function = symbol.owner
    val parametersSize = function.valueParameters.size +
            if (function.extensionReceiverParameter != null) 1 else 0

    return when (parametersSize) {
        0 -> function0(context)
        1 -> function1(context)
        else -> TODO("Function is not implemented for $parametersSize")
    }
}

fun Value.Function.function0(context: IrInterpreterContext): () -> Any? {
    return {
        val frame = Frame(symbol, captures)

        val function = symbol.owner
        function.body!!.statements.forEach {
            frame.pushIrCompound(it)
        }

        val interpreter = IrInterpreter(IrInterpreterContext(staticContext = context.staticContext))
        val resultValue = interpreter.interpretFrame(frame)

        resultValue.reflected(context)
    }
}

fun Value.Function.function1(context: IrInterpreterContext): (Any?) -> Any? {
    return {
        val frame = Frame(symbol, captures)

        val function = symbol.owner
        val paramSymbol = if (function.extensionReceiverParameter != null) {
            function.extensionReceiverParameter!!.symbol
        } else {
            function.valueParameters[0].symbol
        }
        frame.locals[paramSymbol] = Value.Const(it)

        function.body!!.statements.forEach {
            frame.pushIrCompound(it)
        }

        val interpreter = IrInterpreter(IrInterpreterContext(staticContext = context.staticContext))
        val resultValue = interpreter.interpretFrame(frame)

        resultValue.reflected(context)
    }
}
