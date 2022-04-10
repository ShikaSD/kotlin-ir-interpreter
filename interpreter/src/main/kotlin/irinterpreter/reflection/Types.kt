package irinterpreter.reflection

import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import java.lang.reflect.Method

internal fun IrType.reflected(): Class<*> =
    when (this) {
        is IrSimpleType -> {
            when (val classifierSymbol = classifier) {
                is IrClassSymbol -> {
                    val cls = classifierSymbol.owner
                    val kotlinClassName = cls.fqNameWhenAvailable?.asString()
                    javaClassForKName(kotlinClassName, isMarkedNullable())
                }
                is IrTypeParameterSymbol -> {
                    java.lang.Object::class.java
                }
                else -> {
                    TODO()
                }
            }
        }
        else -> java.lang.Object::class.java
    }

fun Class<*>.getKotlinLikeMethod(name: String, parameters: Array<Class<*>>): Method? {
    var cls: Class<*>? = this
    var method: Method? = null

    while (cls != null && method == null) {
        try {
            method = cls.getDeclaredMethod(name, *parameters)
        } catch (e: NoSuchMethodException) {
            cls = cls.superclass
        }
    }

    return method
}

private val kClassNameToPrimitiveType: Map<String, Class<*>> = mapOf(
    Int::class.qualifiedName!! to Int::class.java,
    Byte::class.qualifiedName!! to Byte::class.java,
    Short::class.qualifiedName!! to Short::class.java,
    Boolean::class.qualifiedName!! to Boolean::class.java,
    Long::class.qualifiedName!! to Long::class.java,
)

private val kClassNameToJavaClass: Map<String, Class<*>> = mapOf(
    String::class.qualifiedName!! to String::class.java,
    Int::class.qualifiedName!! to Int::class.javaObjectType,
    Byte::class.qualifiedName!! to Byte::class.javaObjectType,
    Short::class.qualifiedName!! to Short::class.javaObjectType,
    Boolean::class.qualifiedName!! to Boolean::class.javaObjectType,
    Long::class.qualifiedName!! to Long::class.javaObjectType,
    List::class.qualifiedName!! to List::class.java,
    "kotlin.collections.MutableList" to MutableList::class.java,
    Map::class.qualifiedName!! to Map::class.java,
    Iterable::class.qualifiedName!! to Iterable::class.java,
    Iterator::class.qualifiedName!! to Iterator::class.java,
    Any::class.qualifiedName!! to Any::class.java
)

private fun javaClassForKName(className: String?, isNullable: Boolean): Class<*> {
    if (!isNullable) {
        kClassNameToPrimitiveType[className]?.also { return it }
    }

    kClassNameToJavaClass[className]?.also { return it }

    if (className?.startsWith("kotlin.Function") == true) {
        return Class.forName("kotlin.jvm.functions." + className.removePrefix("kotlin."))
    }

    return Class.forName(className)
}
