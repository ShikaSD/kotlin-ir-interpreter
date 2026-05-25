package irinterpreter.model

interface InterpreterElement {
    val elementType: ElementType

    fun accept(visitor: ElementVisitor)
}

data class Module(val files: List<FileElement>)

data class FileElement(val name: String, val declarations: List<InterpreterElement>) : InterpreterElement {
    override val elementType: ElementType = ElementType.File

    override fun accept(visitor: ElementVisitor) {
        visitor.visitFile(this)
    }
}

data class FunctionElement(
    val symbol: FunctionSymbol,
    val parameters: List<ValueSymbol>,
    val body: List<InterpreterElement>
) : InterpreterElement {
    override val elementType: ElementType = ElementType.Function

    override fun accept(visitor: ElementVisitor) {
        visitor.visitFunction(this)
    }
}

data class FieldElement(
    val symbol: FieldSymbol,
    val isStatic: Boolean,
    val initializer: InterpreterElement?
) : InterpreterElement {
    override val elementType: ElementType = ElementType.Field

    override fun accept(visitor: ElementVisitor) {
        visitor.visitField(this)
    }
}

data class ClassElement(
    val symbol: ClassSymbol,
    val declarations: List<InterpreterElement>
) : InterpreterElement {
    override val elementType: ElementType = ElementType.Class

    override fun accept(visitor: ElementVisitor) {
        visitor.visitClass(this)
    }
}

enum class ElementType {
    Unknown,
    Const,
    Function,
    Field,
    Class,
    File,
    ReturnExpr,
    Call,
}
