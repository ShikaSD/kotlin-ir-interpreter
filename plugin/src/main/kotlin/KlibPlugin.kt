import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import java.io.File
import javax.inject.Inject

class KlibCompilationPlugin : KotlinCompilerPluginSupportPlugin {
    override fun apply(target: Project) {

    }

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>): Provider<List<SubpluginOption>> {
        val project = kotlinCompilation.target.project

        project.tasks.register(
            "generate${kotlinCompilation.name.capitalize()}Klib",
            CompileKlibTask::class.java,
            kotlinCompilation
        )

        project.tasks.register(
            "watch${kotlinCompilation.name.capitalize()}Klib",
            ContinuousCompileKlibTask::class.java,
            kotlinCompilation
        )

        return kotlinCompilation.target.project.provider { emptyList() }
    }

    override fun getCompilerPluginId(): String =
        ""

    override fun getPluginArtifact(): SubpluginArtifact =
        SubpluginArtifact("org.jetbrains.kotlin", "kotlin-stdlib")

    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
        kotlinCompilation.platformType == KotlinPlatformType.jvm
}

abstract class CompileKlibTask @Inject constructor(compilation: KotlinCompilation<*>) :
    DefaultTask() {

    @get:InputFiles
    val sources: SetProperty<File> = project.objects.setProperty(File::class.java)

    @get:InputFiles
    val deps: Property<FileCollection> = project.objects.property(FileCollection::class.java)

    @get:OutputFile
    val outputKlib: Property<File> = project.objects.property(File::class.java)

    init {
        sources.set(compilation.allKotlinSourceSets.flatMap { it.kotlin.files }.toSet())
        deps.set(compilation.compileDependencyFiles)
        outputKlib.set(File(project.buildDir, "generated/klib/${compilation.name}.klib"))
    }

    @TaskAction
    open fun action() {
        val outputFile = outputKlib.get()
        if (!outputFile.exists()) {
            outputFile.createNewFile()
        }
        JvmCompilation().compile("Test", deps.get().files, sources.get(), outputFile)
    }

}

abstract class ContinuousCompileKlibTask @Inject constructor(compilation: KotlinCompilation<*>) :
    CompileKlibTask(compilation) {
    @TaskAction
    override fun action() {
        val server = embeddedServer(Netty, port = 5556) {
            klibListener(sources, deps, outputKlib) { super.action() }
        }

        try {
            server.start(wait = true)
        } finally {
            server.stop()
        }
    }
}
