package irinterpreter

import irinterpreter.primitive.CallStack
import irinterpreter.primitive.Frame
import irinterpreter.primitive.StaticContext

class IrInterpreterContext(
    val stack: CallStack = CallStack(),
    val staticContext: StaticContext = StaticContext(),
)

inline fun IrInterpreterContext.withCurrentFrame(block: Frame.() -> Unit) {
    block(stack.currentFrame)
}
