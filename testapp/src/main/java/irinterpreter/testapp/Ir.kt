package irinterpreter.testapp

import android.content.Context
import irinterpreter.IrInterpreter
import irinterpreter.IrInterpreterContext
import irinterpreter.klib.deserializeKlib
import irinterpreter.primitive.Value
import org.jetbrains.kotlin.backend.common.ir.simpleFunctions
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import java.io.File

data class Compilation(
    val appContext: Context,
    val dependencies: List<File> = emptyList(),
    val klib: File? = null,
    private val symbols: MutableMap<String, IrSymbol> = hashMapOf()
) {
    val isReady = klib != null

    private val irModule by lazy {
        klib?.let {
            deserializeKlib(it, dependencies, symbols)
        }
    }

    private val context by lazy {
        IrInterpreterContext()
    }

    fun execute(fileName: String, functionName: String): Value {
        require(irModule != null) {
            "Cannot execute non-existent module"
        }

        val file = irModule!!.files.first { it.name == fileName }
        val function = file.simpleFunctions().first { it.name.asString() == functionName }
        val call = IrCallImpl(
            startOffset = SYNTHETIC_OFFSET,
            endOffset = SYNTHETIC_OFFSET,
            type = function.returnType,
            symbol = function.symbol,
            typeArgumentsCount = 0,
            valueArgumentsCount = 0
        )

        val interpreter = IrInterpreter(context)
        return interpreter.interpret(call)
    }
}