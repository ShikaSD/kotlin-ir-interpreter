private val lambda1 = { 42 }

fun test1(): Int =
    lambda1()

val lambda2 = {
    lambda1()
}

fun test2(): Int =
    lambda2()

fun test3(): Int {
    val lambda = { 42 }
    return lambda()
}

private fun helper_test4(lambda: () -> Int): Int {
    return lambda()
}

fun test4(): Int {
    var element = 24
    val lambda = { element }
    element = 42
    return helper_test4(lambda)
}

private fun helper_test5(): () -> Int {
    val value = 42
    return { value }
}

fun test5(): Int {
    return helper_test5()()
}
