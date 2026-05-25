fun returnsString() = "Test12"
fun returnsInt() = 0
fun returnsNull() = null

fun returnsStringWithVariable(): String {
    val first = "String"
    val second = first
    return second
}

fun returnsNestedCall(): String {
    val variable = returnsStringWithVariable()
    return nestedCall(value = variable)
}

fun nestedCall(value: String, o: String = value): String {
    return o
}

fun returnsConditional(): String {
    val value = 2 + 2

    if (value < 5) {
        println("Hello")
    }

    return when (val value = "String") {
        "String" -> value
        else -> "NotString"
    }
}
