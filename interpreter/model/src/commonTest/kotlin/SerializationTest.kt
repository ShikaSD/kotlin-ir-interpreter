import irinterpreter.model.ClassElement
import irinterpreter.model.ClassSymbol
import irinterpreter.model.ConstElement
import irinterpreter.model.FunctionElement
import irinterpreter.model.FunctionSymbol
import irinterpreter.model.ValueSymbol
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class SerializationTest {
    @Test
    fun simpleTest() {
        val cls = ClassElement(
            ClassSymbol("TestClass"),
            listOf(
                FunctionElement(
                    FunctionSymbol("TestClass.testFunction"),
                    listOf(ValueSymbol("param1"), ValueSymbol("param2")),
                    listOf(
                        ConstElement(ConstElement.Type.String, "Hello")
                    )
                )
            )
        )

        val json = Json.encodeToString(cls)
        assertEquals("", json)
    }
}
