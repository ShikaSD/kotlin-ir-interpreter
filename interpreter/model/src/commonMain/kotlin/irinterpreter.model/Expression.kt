package irinterpreter.model

data class ConstExpr(
    val constType: Type,
    val value: Any?
) : InterpreterElement {
    override val elementType: ElementType = ElementType.Const

    override fun accept(visitor: ElementVisitor) {
        visitor.visitConst(this)
    }

    enum class Type {
        Null,
        Boolean,
        Char,
        Byte,
        Short,
        Int,
        Long,
        String,
        Float,
        Double,
    }
}

data class CallExpr(
    val target: FunctionSymbol,
    val dispatchReceiver: InterpreterElement?,
    val extensionReceiver: InterpreterElement?,
    val arguments: List<InterpreterElement?>
) : InterpreterElement {
    override val elementType: ElementType =
        ElementType.Call

    override fun accept(visitor: ElementVisitor) {
        visitor.visitCall(this)
    }
}

data class ReturnExpr(val target: Symbol, val expression: InterpreterElement): InterpreterElement {
    override val elementType: ElementType =
        ElementType.ReturnExpr

    override fun accept(visitor: ElementVisitor) {
        visitor.visitReturn(this)
    }
}
