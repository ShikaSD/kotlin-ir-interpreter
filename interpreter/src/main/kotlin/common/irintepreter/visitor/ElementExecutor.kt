package common.irintepreter.visitor

import common.irintepreter.IrInterpreterContext
import common.irintepreter.primitive.pushValue
import common.irintepreter.withCurrentFrame
import irinterpreter.model.CallExpr
import irinterpreter.model.ConstExpr
import irinterpreter.model.ElementVisitor
import irinterpreter.model.InterpreterElement

class ElementExecutor(private val context: IrInterpreterContext) : ElementVisitor {
    override fun visitElement(element: InterpreterElement) {
        TODO("Unknown element $element")
    }

    override fun visitConst(constExpr: ConstExpr) {
        context.withCurrentFrame {
            pushValue(constExpr)
        }
    }

    override fun visitCall(callExpr: CallExpr) {
        context.withCurrentFrame {
            TODO()
        }
    }
}
