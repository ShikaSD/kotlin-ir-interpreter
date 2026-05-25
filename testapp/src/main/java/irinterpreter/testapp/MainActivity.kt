package irinterpreter.testapp

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dalvik.system.DexClassLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.*
import okio.ByteString
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.properties.Delegates

class MainActivity : AppCompatActivity() {
    val httpClient = OkHttpClient.Builder().build()
    var webSocket: WebSocket? = null
    var compilation by mutableStateOf(Compilation(this))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val connected = mutableStateOf(false)

        fun connectToWebSocket() {
            val request = Request.Builder()
                .url("ws://localhost:5556")
                .build()
            webSocket = httpClient.newWebSocket(request, WebSocketHandle {
                connected.value = it
            })
        }

        fun disconnectFromWebSocket() {
            webSocket?.close(1000, null)
        }

        setContent {
            Screen(connected.value) {
                if (connected.value) {
                    disconnectFromWebSocket()
                } else {
                    connectToWebSocket()
                }
            }
            
            if (compilation.isReady) {
                Text(compilation.execute(
                    "ConstTest.kt",
                    "returnsString"
                ).toString())
            } else {
                Text("Compilation not ready")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        httpClient.dispatcher.executorService.shutdownNow()
        webSocket?.close(1001, null)
    }

    private inner class WebSocketHandle(private val onStateChange: (Boolean) -> Unit) : WebSocketListener() {
        private val fileFolder = externalCacheDir ?: cacheDir

        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i("WebSocket", "Connected!")
            onStateChange(true)
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            println("Message: $bytes")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            Log.i("WebSocket", text)
            when {
                text.startsWith("deps[") -> {
                    val depFiles = text.removePrefix("deps[").removeSuffix("]").split(",")

                    CoroutineScope(Dispatchers.IO).apply {
                        launch {
                            val files = depFiles.map { file ->
                                val downloadedFile = File(fileFolder, file)
                                async {
                                    downloadFile(file, downloadedFile)
                                    downloadedFile
                                }
                            }.awaitAll()

                            val klibName = "main.klib"
                            val outputFile = File(fileFolder, klibName)
                            downloadFile(klibName, outputFile)

                            withContext(Dispatchers.Main) {
                                compilation = compilation.copy(dependencies = files, klib = outputFile)
                            }
                        }
                    }
                }
                text == "refresh" -> {
                    CoroutineScope(Dispatchers.IO).apply {
                        launch {
                            val klibName = "main.klib"
                            val outputFile = File(fileFolder, klibName)
                            downloadFile(klibName, outputFile)

                            withContext(Dispatchers.Main) {
                                compilation = compilation.copy(klib = outputFile)
                            }
                        }
                    }
                }
            }
        }

        private suspend fun downloadFile(name: String, outputFile: File) {
            val request = Request.Builder()
                .url("http://localhost:5556/files/$name")
                .get()
                .build()
            suspendCancellableCoroutine<Unit> { continuation ->
                val call = httpClient.newCall(request)
                call.enqueue(object : Callback {
                    override fun onResponse(call: Call, response: Response) {
                        FileOutputStream(outputFile).use {
                            val body = response.body?.bytes()
                            it.write(body)
                        }
                        continuation.resume(Unit)
                    }

                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWithException(e)
                    }
                })
                continuation.invokeOnCancellation {
                    call.cancel()
                }
            }
            println("Downloaded $outputFile")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            onStateChange(false)
            Log.e("WebSocket", "Connection failure", t)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            onStateChange(false)
            Log.i("WebSocket", "Connection closing")
        }
    }
}
