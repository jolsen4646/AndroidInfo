package com.example.androidinfo

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Enforces the app's central rule: readers read the system, cards only format. Every value
 * is read once (in `data/readers`) and then shown by as many cards as need it, so code in
 * `data/cards` must never reach for the system itself.
 */
class CardsArePureTest {
    private val forbidden = listOf(
        Regex("""\bContext\b""") to "Context",
        Regex("""getSystemService""") to "getSystemService",
        Regex("""\bSysFs\b""") to "SysFs",
        Regex("""\bStatFs\b""") to "StatFs",
        Regex("""\bBuild\.""") to "android.os.Build",
        Regex("""System\.getProperty""") to "System.getProperty",
        Regex("""\bFile\(""") to "File",
        Regex("""Runtime\.getRuntime""") to "Runtime",
        Regex("""import com\.example\.androidinfo\.data\.readers\.\w+Reader\b""") to "a reader",
    )

    private fun cardSources(): List<File> {
        // Unit tests run with the module directory as the working directory.
        val dir = listOf("src/main/java", "app/src/main/java")
            .map { File(it, "com/example/androidinfo/data/cards") }
            .firstOrNull { it.isDirectory }
            ?: error("data/cards not found from ${File(".").absolutePath}")
        return dir.listFiles { file -> file.extension == "kt" }!!.toList()
    }

    @Test
    fun cardCodeNeverReadsTheSystem() {
        val sources = cardSources()
        assertTrue("expected card sources", sources.size > 5)
        val violations = sources.flatMap { file ->
            file.readLines().withIndex()
                .filterNot { [_, line] -> line.trimStart().startsWith("*") || line.trimStart().startsWith("//") || line.trimStart().startsWith("/*") }
                .flatMap { [index, line] ->
                    forbidden.filter { [pattern, _] -> pattern.containsMatchIn(line) }
                        .map { [_, name] -> "${file.name}:${index + 1} uses $name" }
                }
        }
        assertTrue("Cards must only format readings:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
