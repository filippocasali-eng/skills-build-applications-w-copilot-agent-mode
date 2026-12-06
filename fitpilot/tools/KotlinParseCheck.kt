import org.jetbrains.kotlin.cli.jvm.compiler.*
import org.jetbrains.kotlin.config.*
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.*
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.idea.KotlinLanguage
import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import java.io.File

fun main(args: Array<String>) {
    val conf = CompilerConfiguration()
    conf.put(CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
    conf.put(CommonConfigurationKeys.MODULE_NAME, "p")
    val env = KotlinCoreEnvironment.createForProduction(Disposer.newDisposable(), conf, EnvironmentConfigFiles.JVM_CONFIG_FILES)
    val f = PsiFileFactory.getInstance(env.project)
    var n = 0
    args.forEach { path ->
        val text = File(path).readText().replace("\r", "")
        val psi = f.createFileFromText(File(path).name, KotlinLanguage.INSTANCE, text)
        PsiTreeUtil.collectElementsOfType(psi, PsiErrorElement::class.java).forEach { e ->
            val off = e.textOffset; val line = text.substring(0, off).count { it == '\n' } + 1
            println("$path:$line: ${e.errorDescription}"); n++
        }
    }
    println("parse errors: $n")
}
