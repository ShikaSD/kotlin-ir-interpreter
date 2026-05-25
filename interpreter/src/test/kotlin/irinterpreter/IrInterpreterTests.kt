package irinterpreter

import common.irintepreter.primitive.Value
import irinterpreter.klib.deserializeKlib
import org.jetbrains.kotlin.backend.common.ir.simpleFunctions
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals

class IrInterpreterTests {
    private val klibs =
        listOf(
            File(javaClass.classLoader.getResource("main.klib")!!.file)
        )

    private val module = deserializeKlib(klibs.first())
    private val interpreter = IrInterpreter(IrInterpreterContext())

    private fun IrFile.callFunction(name: String): IrCall {
        val function = simpleFunctions().first { it.name.asString() == name }
        return IrCallImpl(UNDEFINED_OFFSET, UNDEFINED_OFFSET, function.returnType, function.symbol, 0, 0)
    }

    private fun IrModuleFragment.file(name: String) =
        files.first { it.name == name }

    private fun IrInterpreter.callFunction(file: IrFile, name: String): Any? {
        return (interpreter.interpret(
            file.callFunction(name)
        ) as Value.Const).data
    }

    @Test
    fun interpretsConst() {
        val file = module.file("ConstTest.kt")
        assertEquals("String", interpreter.callFunction(file, "returnsString"))
        assertEquals(0, interpreter.callFunction(file, "returnsInt"))
        assertEquals(null, interpreter.callFunction(file, "returnsNull"))
    }

    @Test
    fun interpretsVariables() {
        val file = module.file("ConstTest.kt")

        assertEquals("String", interpreter.callFunction(file, "returnsStringWithVariable"))
    }

    @Test
    fun interpretsCalls() {
        val file = module.file("ConstTest.kt")

        assertEquals("String", interpreter.callFunction(file, "returnsNestedCall"))
    }

    @Test
    fun interpretsConditionals() {
        val file = module.file("ConstTest.kt")

        assertEquals("String", interpreter.callFunction(file, "returnsConditional"))
    }

    @Test
    fun interpretsClassAccess() {
        val file = module.file("ClassTest.kt")

        assertEquals("test", interpreter.callFunction(file, "classTest"))
    }

    @Test
    fun interpretsClassAccess2() {
        val file = module.file("ClassTest.kt")

        assertEquals("Test2", interpreter.callFunction(file, "classTest2"))
    }

    @Test
    fun interpretsClassAccess3() {
        val file = module.file("ClassTest.kt")

        assertEquals("42", interpreter.callFunction(file, "classTest3"))
    }

    @Test
    fun interpretsClassAccess4() {
        val file = module.file("ClassTest.kt")

        assertEquals("24", interpreter.callFunction(file, "classTest4"))
    }

    @Test
    fun interpretsLambda1() {
        val file = module.file("LambdaTest.kt")

        assertEquals(42, interpreter.callFunction(file, "test1"))
    }

    @Test
    fun interpretsLambda2() {
        val file = module.file("LambdaTest.kt")

        assertEquals(42, interpreter.callFunction(file, "test2"))
    }

    @Test
    fun interpretsLambda3() {
        val file = module.file("LambdaTest.kt")

        assertEquals(42, interpreter.callFunction(file, "test3"))
    }

    @Test
    fun interpretsLambda4() {
        val file = module.file("LambdaTest.kt")

        assertEquals(42, interpreter.callFunction(file, "test4"))
    }

    @Test
    fun interpretsLambda5() {
        val file = module.file("LambdaTest.kt")

        assertEquals(42, interpreter.callFunction(file, "test5"))
    }

    @Test
    fun interpretsExternalMethods1() {
        val file = module.file("ExternalMethods.kt")

        assertEquals("42", interpreter.callFunction(file, "externalMethodTest1"))
    }

    @Test
    fun interpretsExternalMethods2() {
        val file = module.file("ExternalMethods.kt")

        assertEquals(42, interpreter.callFunction(file, "externalMethodTest2"))
    }

    @Test
    fun interpretsExternalMethods3() {
        val file = module.file("ExternalMethods.kt")

        assertEquals(emptyList<Int>(), interpreter.callFunction(file, "externalMethodTest3"))
    }

    @Test
    fun interpretsExternalMethods4() {
        val file = module.file("ExternalMethods.kt")

        assertEquals(listOf(1, 2, 3), interpreter.callFunction(file, "externalMethodTest4"))
    }

    @Test
    fun interpretsExternalMethods5() {
        val file = module.file("ExternalMethods.kt")

        assertEquals(Unit, interpreter.callFunction(file, "externalMethodTest5"))
    }

    @Test
    fun interpretsExternalMethods6() {
        val file = module.file("ExternalMethods.kt")

        assertEquals(listOf(1, 2, 3), interpreter.callFunction(file, "externalMethodTest6"))
    }
}
