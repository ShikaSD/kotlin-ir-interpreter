package irinterpreter.model

interface ElementVisitor {
    fun visitElement(element: InterpreterElement)
    fun visitFile(element: FileElement) = visitElement(element)
    fun visitClass(element: ClassElement) = visitElement(element)
    fun visitFunction(element: FunctionElement) = visitElement(element)
    fun visitField(element: FieldElement) = visitElement(element)
    fun visitConst(constExpr: ConstExpr) = visitElement(constExpr)
    fun visitReturn(returnExpr: ReturnExpr) = visitElement(returnExpr)
    fun visitCall(callExpr: CallExpr) = visitElement(callExpr)

}
