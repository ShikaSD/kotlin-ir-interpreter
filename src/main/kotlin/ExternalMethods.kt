fun externalMethodTest1(): String {
    return 42.toString()
}

fun externalMethodTest2(): Int {
    return "42".toInt()
}

fun externalMethodTest3(): List<Int> {
    return emptyList()
}

fun externalMethodTest4(): List<Int> {
    return (1..3).map { it }
}

fun externalMethodTest5() {
    // returns unit
}

private var test6_helper = 1
fun externalMethodTest6(): List<Int> {
    val list = mutableListOf<Int>()
    repeat(3) {
        list.add(test6_helper++)
    }
    return list
}
