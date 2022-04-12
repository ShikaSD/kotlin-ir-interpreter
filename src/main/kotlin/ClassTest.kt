private class ClassTest {
    var a: String? = null
}

private class ClassTest2(val a: String = "Test2")

private class ClassTest3(private var a: String) {
    fun setA(value: String) {
        a = value
    }

    fun getA(): String {
        return a
    }
}

fun classTest(): String? {
    val instance = ClassTest()
    instance.a = "test"
    return instance.a
}

fun classTest2(): String {
    return ClassTest2().a
}

fun classTest3(): String {
    return ClassTest3("42").getA()
}

fun classTest4(): String {
    val test = ClassTest3("42")
    test.setA("24")
    return test.getA()
}
