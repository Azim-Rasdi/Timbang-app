package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * For legal reasons the scale maker's company name appears nowhere in the repository (the product name,
 * Mi Body Composition Scale 2, is fine). The word is built from parts so this file doesn't contain it.
 */
class NoBrandNameTest {
    private val word = Regex("x" + "iaomi", RegexOption.IGNORE_CASE)
    private val skipDirs = setOf(".git", "build", ".gradle", ".kotlin", ".idea", "node_modules")
    private val textTypes = setOf("kt", "kts", "md", "xml", "json", "gs", "toml", "properties", "yml", "yaml", "txt", "pro", "py")

    @Test fun repositoryHasNoCompanyName() {
        val candidates = generateSequence(File("").absoluteFile) { it.parentFile }.toList()
        val root = candidates.firstOrNull { File(it, ".git").exists() }
            ?: candidates.lastOrNull { File(it, "settings.gradle.kts").exists() }
            ?: candidates.first()
        val hits = root.walkTopDown().onEnter { it.name !in skipDirs }
            .filter { it.isFile && it.extension.lowercase() in textTypes }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, line -> if (word.containsMatchIn(line)) "${f.relativeTo(root)}:${i + 1}" else null } }
            .toList()
        assertEquals(emptyList<String>(), hits)
    }
}
