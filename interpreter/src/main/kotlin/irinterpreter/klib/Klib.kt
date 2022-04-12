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
import org.jetbrains.kotlin.descriptors.ParameterDescriptor
import org.jetbrains.kotlin.descriptors.PropertyDescriptor
import org.jetbrains.kotlin.descriptors.VariableDescriptor
import org.jetbrains.kotlin.descriptors.konan.DeserializedKlibModuleOrigin
import org.jetbrains.kotlin.descriptors.konan.KlibModuleOrigin
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.ObsoleteDescriptorBasedAPI
import org.jetbrains.kotlin.ir.backend.jvm.jvmResolveLibraries
import org.jetbrains.kotlin.ir.backend.jvm.serialization.JvmDescriptorMangler
import org.jetbrains.kotlin.ir.backend.jvm.serialization.JvmIrLinker
import org.jetbrains.kotlin.ir.builders.TranslationPluginContext
import org.jetbrains.kotlin.ir.declarations.IrDeclarationBase
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.symbols.IrBindableSymbol
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrClassifierSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrDelegatingClassSymbolImpl
import org.jetbrains.kotlin.ir.symbols.IrDelegatingConstructorSymbolImpl
import org.jetbrains.kotlin.ir.symbols.IrDelegatingPropertySymbolImpl
import org.jetbrains.kotlin.ir.symbols.IrDelegatingSimpleFunctionSymbolImpl
import org.jetbrains.kotlin.ir.symbols.IrDelegatingSymbol
import org.jetbrains.kotlin.ir.symbols.IrFieldSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.symbols.IrValueParameterSymbol
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.symbols.IrVariableSymbol
import org.jetbrains.kotlin.ir.util.DeepCopySymbolRemapper
import org.jetbrains.kotlin.ir.util.ExternalDependenciesGenerator
import org.jetbrains.kotlin.ir.util.IrMessageLogger
import org.jetbrains.kotlin.ir.util.ReferenceSymbolTable
import org.jetbrains.kotlin.ir.util.SymbolTable
import org.jetbrains.kotlin.ir.util.TypeTranslator
import org.jetbrains.kotlin.ir.util.deepCopySavingMetadata
import org.jetbrains.kotlin.ir.util.nameForIrSerialization
import org.jetbrains.kotlin.ir.visitors.IrElementVisitor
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
fun deserializeKlib(file: File, oldSymbolMap: MutableMap<String, IrSymbol> = mutableMapOf()): IrModuleFragment {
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
    val irModules = generatorContext.moduleDescriptor.allDependencyModules.map {
        val capability = it.getCapability(KlibModuleOrigin.CAPABILITY)
        val kotlinLibrary = (capability as? DeserializedKlibModuleOrigin)?.library

        irLinker.deserializeIrModuleHeader(
            moduleDescriptor = it,
            kotlinLibrary = kotlinLibrary,
            deserializationStrategy = { DeserializationStrategy.ALL },
            _moduleName = it.name.asString()
        )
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

    println("Decompiled IR modules: ${irModules.map { it.files.map { it.name } }}")

    val processedModules = irModules.map {
        val symbols = mutableMapOf<IrSymbol, String>()
        it.accept(StableSigComputer(), StableSigComputer.Context(signature = "", symbolsToSignature = symbols))
        it.deepCopySavingMetadata(symbolRemapper = DelegatingSymbolRemapper(symbols, oldSymbolMap))
    }

    return processedModules.last()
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

private class StableSigComputer : IrElementVisitor<Unit, StableSigComputer.Context> {
    class Context(val signature: String, var index: Int = 0, val symbolsToSignature: MutableMap<IrSymbol, String>)

    override fun visitElement(element: IrElement, data: Context) {
        element.acceptChildren(this, data)
    }

    override fun visitDeclaration(declaration: IrDeclarationBase, data: Context) {
        val signature =
            declaration.symbol.signature?.render() ?: "${data.signature}:${declaration.nameForIrSerialization}:${data.index++}"

        data.symbolsToSignature[declaration.symbol] = signature

        super.visitDeclaration(declaration, Context(signature = signature, symbolsToSignature = data.symbolsToSignature))
    }
}

class IrDelegatingFieldSymbolImpl(delegate: IrFieldSymbol) :
    IrFieldSymbol, IrDelegatingSymbol<IrFieldSymbol, IrField, PropertyDescriptor>(delegate)

class IrDelegatingVariableSymbolImpl(delegate: IrVariableSymbol) :
    IrVariableSymbol, IrDelegatingSymbol<IrVariableSymbol, IrVariable, VariableDescriptor>(delegate)

class IrDelegatingValueParameterSymbolImpl(delegate: IrValueParameterSymbol) :
    IrValueParameterSymbol, IrDelegatingSymbol<IrValueParameterSymbol, IrValueParameter, ParameterDescriptor>(delegate)

private class DelegatingSymbolRemapper(
    val symbols: Map<IrSymbol, String>,
    val oldSymbolMap: MutableMap<String, IrSymbol>
) : DeepCopySymbolRemapper() {
    @Suppress("UNCHECKED_CAST")
    private fun <T : IrBindableSymbol<*, *>> delegated(oldSymbol: T, newSymbol: T, createDelegated: (T) -> IrDelegatingSymbol<out T, *, *>): T {
        val signature = symbols[oldSymbol] ?: return newSymbol
        (oldSymbolMap.getOrPut(signature) { createDelegated(newSymbol) } as IrDelegatingSymbol<T, *, *>).delegate = newSymbol
        return newSymbol
    }

    override fun getDeclaredClass(symbol: IrClassSymbol): IrClassSymbol {
        return delegated(symbol, super.getDeclaredClass(symbol), ::IrDelegatingClassSymbolImpl)
    }

    override fun getReferencedClass(symbol: IrClassSymbol): IrClassSymbol {
        return delegated(symbol, super.getReferencedClass(symbol), ::IrDelegatingClassSymbolImpl)
    }

    override fun getReferencedClassOrNull(symbol: IrClassSymbol?): IrClassSymbol? {
        return symbol?.let {
            delegated(symbol, super.getReferencedClass(symbol), ::IrDelegatingClassSymbolImpl)
        }
    }

    override fun getReferencedClassifier(symbol: IrClassifierSymbol): IrClassifierSymbol {
        return when (symbol) {
            is IrClassSymbol -> getReferencedClass(symbol)
            else -> getReferencedClassifier(symbol)
        }
    }

    override fun getDeclaredConstructor(symbol: IrConstructorSymbol): IrConstructorSymbol {
        return delegated(symbol, super.getDeclaredConstructor(symbol), ::IrDelegatingConstructorSymbolImpl)
    }

    override fun getReferencedConstructor(symbol: IrConstructorSymbol): IrConstructorSymbol {
        return delegated(symbol, super.getReferencedConstructor(symbol), ::IrDelegatingConstructorSymbolImpl)
    }

    override fun getDeclaredFunction(symbol: IrSimpleFunctionSymbol): IrSimpleFunctionSymbol {
        return delegated(symbol, super.getDeclaredFunction(symbol), ::IrDelegatingSimpleFunctionSymbolImpl)
    }

    override fun getReferencedSimpleFunction(symbol: IrSimpleFunctionSymbol): IrSimpleFunctionSymbol {
        return delegated(symbol, super.getReferencedSimpleFunction(symbol), ::IrDelegatingSimpleFunctionSymbolImpl)
    }

    override fun getReferencedFunction(symbol: IrFunctionSymbol): IrFunctionSymbol {
        return when (symbol) {
            is IrSimpleFunctionSymbol -> delegated(symbol, super.getReferencedFunction(symbol) as IrSimpleFunctionSymbol, ::IrDelegatingSimpleFunctionSymbolImpl)
            is IrConstructorSymbol -> delegated(symbol, super.getReferencedFunction(symbol) as IrConstructorSymbol, ::IrDelegatingConstructorSymbolImpl)
            else -> super.getReferencedFunction(symbol)
        }
    }

    override fun getDeclaredProperty(symbol: IrPropertySymbol): IrPropertySymbol {
        return delegated(symbol, super.getDeclaredProperty(symbol), ::IrDelegatingPropertySymbolImpl)
    }

    override fun getReferencedProperty(symbol: IrPropertySymbol): IrPropertySymbol {
        return delegated(symbol, super.getReferencedProperty(symbol), ::IrDelegatingPropertySymbolImpl)
    }

    override fun getDeclaredField(symbol: IrFieldSymbol): IrFieldSymbol {
        return delegated(symbol, super.getDeclaredField(symbol), ::IrDelegatingFieldSymbolImpl)
    }

    override fun getReferencedField(symbol: IrFieldSymbol): IrFieldSymbol {
        return delegated(symbol, super.getReferencedField(symbol), ::IrDelegatingFieldSymbolImpl)
    }

    override fun getDeclaredVariable(symbol: IrVariableSymbol): IrVariableSymbol {
        return delegated(symbol, super.getDeclaredVariable(symbol), ::IrDelegatingVariableSymbolImpl)
    }

    override fun getReferencedVariable(symbol: IrVariableSymbol): IrVariableSymbol {
        return delegated(symbol, super.getReferencedVariable(symbol), ::IrDelegatingVariableSymbolImpl)
    }

    override fun getDeclaredValueParameter(symbol: IrValueParameterSymbol): IrValueParameterSymbol {
        return delegated(symbol, super.getDeclaredValueParameter(symbol), ::IrDelegatingValueParameterSymbolImpl)
    }

    override fun getReferencedValue(symbol: IrValueSymbol): IrValueSymbol {
        return when (symbol) {
            is IrValueParameterSymbol -> delegated(symbol, super.getReferencedValue(symbol) as IrValueParameterSymbol, ::IrDelegatingValueParameterSymbolImpl)
            is IrVariableSymbol -> delegated(symbol, super.getReferencedValue(symbol) as IrVariableSymbol, ::IrDelegatingVariableSymbolImpl)
            else -> super.getReferencedValue(symbol)
        }
    }
}
