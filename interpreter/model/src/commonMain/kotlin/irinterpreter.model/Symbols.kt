package irinterpreter.model

interface Symbol {
    val owner: InterpreterElement
}

class FieldSymbol(val signature: String) : Symbol {
    override lateinit var owner: FieldElement
}

class ValueSymbol(val signature: String) : Symbol {
    override lateinit var owner: InterpreterElement
}

class FunctionSymbol(val signature: String) : Symbol {
    override lateinit var owner: FunctionElement
}

class ClassSymbol(val signature: String) : Symbol {
    override lateinit var owner: ClassElement
}
