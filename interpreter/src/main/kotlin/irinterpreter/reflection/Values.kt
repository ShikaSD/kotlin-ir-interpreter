package irinterpreter.reflection

import irinterpreter.IrInterpreterContext
import irinterpreter.Value

fun Value.reflected(context: IrInterpreterContext): Any? =
    when (this) {
        is Value.Const -> data
        is Value.ClassInstance -> TODO("Don't know how to convert class instance")
        is Value.Function -> reflected(context)
    }
