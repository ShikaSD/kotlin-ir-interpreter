import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.http.content.file
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds
import java.nio.file.StandardWatchEventKinds.OVERFLOW
import kotlin.concurrent.thread

fun watchFolder(folder: File, onChange: () -> Unit) {
    val path = folder.toPath()
    FileSystems.getDefault().newWatchService()
        .use { watcher ->
            path.register(
                watcher,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE
            )

            while (true) {
                val key = watcher.take()

                for (event in key.pollEvents()) {
                    val kind = event.kind()
                    if (kind == OVERFLOW) {
                        continue;
                    }

                    val changedPath = event.context() as Path
                    onChange()
                    println("$changedPath change: $kind")
                }

                val valid = key.reset()
                if (!valid) break
            }
        }
}

fun Application.klibListener(
    sources: SetProperty<File>,
    deps: Property<FileCollection>,
    output: Property<File>,
    compile: () -> Unit
) {
    install(WebSockets)

    val parentFolder = sources.get().first().parentFile
    val watchNotifications = Channel<Unit>()
    // only notifies of change, new files are not added to compilation
    val thread = thread {
        watchFolder(parentFolder) {
            watchNotifications.trySend(Unit)
        }
    }

    launch {
        try {
            awaitCancellation()
        } finally {
            println("watcher shutdown")
            thread.interrupt()
            thread.join()
        }
    }

    val depFiles = deps.get().files

    routing {
        // static host deps
        for (depArtifact in depFiles) {
            file("files/${depArtifact.name}", depArtifact)
        }
        file("files/${output.get().name}", output.get())

        // websocket for pushes
        webSocket("/") {
            println("Connected, isClosed: ${outgoing.isClosedForSend}!")

            // todo: formalize communication scheme
            send(Frame.Text("deps[${depFiles.joinToString(separator = ",") { it.name }}]"))

            launch {
                for (notification in watchNotifications) {
                    compile()
                    println("Sending refresh...")
                    send(Frame.Text("refresh"))
                    println("Refresh sent!")
                }
            }

            for (message in incoming) {
                println(message)
            }
        }
    }
}
