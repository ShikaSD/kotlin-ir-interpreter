package common.irintepreter

import common.irintepreter.primitive.CallStack
import common.irintepreter.primitive.Frame
import common.irintepreter.primitive.StaticContext

class IrInterpreterContext(
    val stack: CallStack = CallStack(),
    val staticContext: StaticContext = StaticContext(),
)

inline fun IrInterpreterContext.withCurrentFrame(block: Frame.() -> Unit) {
    block(stack.currentFrame)
}
