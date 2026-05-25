package common.irintepreter.visitor

import common.irintepreter.IrInterpreterContext
import common.irintepreter.primitive.executeElement
import common.irintepreter.primitive.unfoldElement
import common.irintepreter.withCurrentFrame
import irinterpreter.model.CallExpr
import irinterpreter.model.ConstExpr
import irinterpreter.model.ElementVisitor
import irinterpreter.model.InterpreterElement

class ElementUnfolder(private val context: IrInterpreterContext) : ElementVisitor {
    override fun visitElement(element: InterpreterElement) {
        TODO("Element is unknown")
    }

    override fun visitConst(constExpr: ConstExpr) {
        context.withCurrentFrame {
            executeElement(constExpr)
        }
    }

    override fun visitCall(callExpr: CallExpr) {
        context.withCurrentFrame {
            executeElement(callExpr)

            callExpr.dispatchReceiver?.let {
                unfoldElement(it)
            }
            callExpr.extensionReceiver?.let {
                unfoldElement(it)
            }
            for (argument in callExpr.arguments) {
                argument?.let {
                    unfoldElement(it)
                }
            }
        }
    }
}
