import kotlin.reflect.KType
import org.jetbrains.kotlin.config.JvmTarget

val ff: KType? = null

fun run(): String = testValue().string().toString()

class testValue {
    fun string(): JvmTarget = JvmTarget.JVM_1_8
}
