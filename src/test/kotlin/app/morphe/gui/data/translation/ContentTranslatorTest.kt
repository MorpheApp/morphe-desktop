/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.translation

import app.morphe.gui.data.translation.ContentTranslator.Companion.assemble
import app.morphe.gui.data.translation.ContentTranslator.Companion.chunkedBy
import app.morphe.gui.data.translation.ContentTranslator.Companion.proseOf
import io.ktor.client.HttpClient
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class ContentTranslatorTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `proseOf and assemble preserve code spans links urls emphasis and whitespace`() {
        val source = "Add `Hide pinned posts` patch for [Reddit](https://example.com) and **MicroG**\nSee https://morphe.software/docs"
        val phrases = proseOf(source)
        assertEquals(
            listOf("Add", "patch for", "and", "MicroG", "See"),
            phrases,
        )

        val translated = assemble(
            source,
            mapOf(
                "Add" to "Añadir",
                "patch for" to "parche para",
                "and" to "y",
                "MicroG" to "microg",
                "See" to "Ver",
            ),
        )
        assertEquals(
            "Añadir `Hide pinned posts` parche para [Reddit](https://example.com) y **MicroG**\nVer https://morphe.software/docs",
            translated,
        )
    }

    @Test
    fun `restoreNameCasing restores proper nouns without recasing single-letter words`() {
        val source = "I use A Reddit client with YouTube and MicroG support"
        val translated = "i use a REDDIT client with youtube and microg support"
        assertEquals(
            "i use a Reddit client with YouTube and MicroG support",
            restoreNameCasing(source, translated),
        )
    }

    @Test
    fun `chunkedBy groups phrases within maxChars without dropping items`() {
        val items = listOf("alpha", "beta", "gamma", "delta")
        val chunks = items.chunkedBy(maxChars = 11)
        assertEquals(items, chunks.flatten())
        chunks.forEach { chunk ->
            val joinedLength = chunk.joinToString("\n").length
            assert(joinedLength <= 11 || chunk.size == 1)
        }
    }

    @Test
    fun `disk cache loads saved entries and clearMemoryCache drops them`() = runBlocking {
        val tempDir = createTempDirectory("morphe-translations-test").toFile()
        try {
            File(tempDir, "es.json").writeText(
                json.encodeToString(mapOf("Hello world" to "Hola mundo")),
            )
            val translator = ContentTranslator(
                http = HttpClient(),
                json = json,
                cacheDir = tempDir,
            )

            assertEquals(listOf("Hola mundo"), translator.translate(listOf("Hello world"), "es"))
            assertEquals("Hola mundo", translator.cached("Hello world", "es"))

            translator.clearMemoryCache()
            assertNull(translator.cached("Hello world", "es"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
