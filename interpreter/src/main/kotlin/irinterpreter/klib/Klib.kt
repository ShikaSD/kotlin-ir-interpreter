package irinterpreter.klib

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.serialization.DescriptorByIdSignatureFinderImpl
import org.jetbrains.kotlin.backend.common.serialization.DeserializationStrategy
import org.jetbrains.kotlin.backend.jvm.JvmGeneratorExtensionsImpl
import org.jetbrains.kotlin.backend.jvm.JvmIrTypeSystemContext
import org.jetbrains.kotlin.backend.jvm.serialization.JvmIdSignatureDescriptor
import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys
import org.jetbrains.kotlin.cli.common.config.addKotlinSourceRoots
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.compiler.CliBindingTrace
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.cli.jvm.compiler.TopDownAnalyzerFacadeForJVM
import org.jetbrains.kotlin.cli.jvm.config.addJvmClasspathRoots
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.jetbrains.kotlin.config.JvmTarget
import org.jetbrains.kotlin.config.languageVersionSettings
import org.jetbrains.kotlin.descriptors.ModuleDescriptor
import org.jetbrains.kotlin.descriptors.konan.DeserializedKlibModuleOrigin
import org.jetbrains.kotlin.descriptors.konan.KlibModuleOrigin
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.ObsoleteDescriptorBasedAPI
import org.jetbrains.kotlin.ir.backend.jvm.jvmResolveLibraries
import org.jetbrains.kotlin.ir.backend.jvm.serialization.JvmDescriptorMangler
import org.jetbrains.kotlin.ir.backend.jvm.serialization.JvmIrLinker
import org.jetbrains.kotlin.ir.builders.TranslationPluginContext
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.util.ExternalDependenciesGenerator
import org.jetbrains.kotlin.ir.util.IrMessageLogger
import org.jetbrains.kotlin.ir.util.ReferenceSymbolTable
import org.jetbrains.kotlin.ir.util.SymbolTable
import org.jetbrains.kotlin.ir.util.TypeTranslator
import org.jetbrains.kotlin.psi2ir.Psi2IrConfiguration
import org.jetbrains.kotlin.psi2ir.Psi2IrTranslator
import org.jetbrains.kotlin.psi2ir.generators.DeclarationStubGeneratorImpl
import org.jetbrains.kotlin.resolve.AnalyzingUtils
import org.jetbrains.kotlin.util.Logger
import java.io.File
import java.net.URL
import java.net.URLClassLoader

val logger = object : Logger {
    override fun error(message: String) {
        kotlin.error(message)
    }

    override fun fatal(message: String): Nothing {
        kotlin.error(message)
    }

    override fun log(message: String) {
    }

    override fun warning(message: String) {
    }

}

@OptIn(ObsoleteDescriptorBasedAPI::class)
fun deserializeKlib(file: File): IrModuleFragment {
    val configuration = CompilerConfiguration()
    val depJars = systemClassLoaderJars()
    configuration.addJvmClasspathRoots(depJars.toList())
    configuration.addKotlinSourceRoots(emptyList())
    configuration.put(
        CommonConfigurationKeys.MODULE_NAME,
        "TestKLib"
    )
    configuration.put(CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY, object : MessageCollector {
        override fun clear() {
        }

        override fun hasErrors(): Boolean = false

        override fun report(
            severity: CompilerMessageSeverity,
            message: String,
            location: CompilerMessageSourceLocation?
        ) {
            println("${severity.presentableName}: $message")
        }
    })
    configuration.put(JVMConfigurationKeys.IR, true)
    configuration.put(JVMConfigurationKeys.JVM_TARGET, JvmTarget.JVM_1_8)

    val environment = KotlinCoreEnvironment.createForProduction(
        { }, configuration, EnvironmentConfigFiles.JVM_CONFIG_FILES
    )

    val mangler = JvmDescriptorMangler(null)

    val psi2ir = Psi2IrTranslator(
        environment.configuration.languageVersionSettings,
        Psi2IrConfiguration(ignoreErrors = false)
    )
    val messageLogger = environment.configuration[IrMessageLogger.IR_MESSAGE_LOGGER]
        ?: IrMessageLogger.None
    val symbolTable = SymbolTable(
        JvmIdSignatureDescriptor(mangler),
        IrFactoryImpl
    )

    val resolved = jvmResolveLibraries(listOf(file.toString()), logger)
    val klibs = resolved.getFullList()

    val analysisResult = TopDownAnalyzerFacadeForJVM.analyzeFilesWithJavaIntegration(
        environment.project,
        environment.getSourceFiles(),
        CliBindingTrace(),
        configuration,
        environment::createPackagePartProvider,
        klibList = klibs
    )

    AnalyzingUtils.throwExceptionOnErrors(analysisResult.bindingContext)

    val extensions = JvmGeneratorExtensionsImpl(configuration)
    val generatorContext = psi2ir.createGeneratorContext(
        analysisResult.moduleDescriptor,
        analysisResult.bindingContext,
        symbolTable,
        extensions = extensions
    )
    val stubGenerator = DeclarationStubGeneratorImpl(
        generatorContext.moduleDescriptor,
        generatorContext.symbolTable,
        generatorContext.irBuiltIns,
        DescriptorByIdSignatureFinderImpl(generatorContext.moduleDescriptor, mangler),
        extensions
    )
    val frontEndContext = object : TranslationPluginContext {
        override val moduleDescriptor: ModuleDescriptor
            get() = generatorContext.moduleDescriptor
        override val symbolTable: ReferenceSymbolTable
            get() = symbolTable
        override val typeTranslator: TypeTranslator
            get() = generatorContext.typeTranslator
        override val irBuiltIns: IrBuiltIns
            get() = generatorContext.irBuiltIns
    }
    val irLinker = JvmIrLinker(
        generatorContext.moduleDescriptor,
        messageLogger,
        JvmIrTypeSystemContext(generatorContext.irBuiltIns),
        generatorContext.symbolTable,
        frontEndContext,
        stubGenerator,
        mangler,
        enableIdSignatures = false
    )
    val irModules = generatorContext.moduleDescriptor.allDependencyModules.mapNotNull {
        val capability = it.getCapability(KlibModuleOrigin.CAPABILITY)
        val kotlinLibrary = (capability as? DeserializedKlibModuleOrigin)?.library

        irLinker.deserializeIrModuleHeader(
            moduleDescriptor = it,
            kotlinLibrary = kotlinLibrary,
            deserializationStrategy = { DeserializationStrategy.ALL },
            _moduleName = it.name.asString()
        ).apply { }
    }

    val irProviders = listOf(irLinker, stubGenerator)

    psi2ir.generateModuleFragment(
        generatorContext,
        environment.getSourceFiles(),
        irProviders,
        IrGenerationExtension.getInstances(environment.project),
        expectDescriptorToSymbol = mutableMapOf()
    )

    ExternalDependenciesGenerator(
        generatorContext.symbolTable,
        irProviders
    ).generateUnboundSymbolsAsDependencies()
    irLinker.postProcess()

    println(irModules.map { it.files.map { it.name } })

    return irModules.last()
}

private fun systemClassLoaderJars(): List<File> {
    val classpath = System.getProperty("java.class.path")!!.split(
        System.getProperty("path.separator")!!
    )
    val urls = classpath.map { URL("file://$it") }
    val result = URLClassLoader(urls.toTypedArray()).urLs?.filter {
        it.protocol == "file"
    }?.map {
        File(it.path)
    }?.toList() ?: emptyList()
    return result
}

