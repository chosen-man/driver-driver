package com.ubercharged.driverdriver

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class TranslationTest {
    private val res = File("src/main/res")
    private val folders = linkedMapOf(
        "en" to "values", "es" to "values-es", "pt-BR" to "values-pt-rBR", "fr" to "values-fr",
        "de" to "values-de", "it" to "values-it", "ja" to "values-ja", "zh-Hans" to "values-b+zh+Hans",
        "ko" to "values-ko", "id" to "values-in", "ru" to "values-ru",
    )

    private fun elements(path: String, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(res, path)).getElementsByTagName(tag)
        return List(nodes.length) { nodes.item(it) as Element }
    }

    @Test fun androidAndPickerOfferTheSameLanguages() {
        val system = elements("xml/locales_config.xml", "locale").map { it.getAttribute("android:name") }
        assertEquals(folders.keys, supportedLanguages.keys)
        assertEquals(folders.keys.toList(), system)
        system.forEach { assertEquals(it, languageTag(Locale.forLanguageTag(it))) }
        assertEquals("", languageTag(null))
        assertEquals("", languageTag(Locale.forLanguageTag("fi")))
    }

    @Test fun allMessagesAndIndexedPlaceholdersArePresentInEveryLanguage() {
        val format = Regex("""%\d+\$[sd]""")
        fun inventory(folder: String) = elements("$folder/strings.xml", "string").associate { element ->
            val key = element.getAttribute("name")
            val value = element.textContent
            assertTrue("$folder $key is empty", value.isNotBlank())
            assertFalse("$folder $key has an unindexed placeholder", Regex("%[sd]").containsMatchIn(value))
            key to format.findAll(value).map { it.value }.sorted().toList()
        }
        val english = inventory("values")
        assertTrue("Missing safety prompt", "different_gpu_warning" in english)
        folders.values.drop(1).forEach { folder ->
            val actual = inventory(folder)
            assertEquals("$folder missing or extra messages", english.keys, actual.keys)
            english.forEach { (name, tokens) -> assertEquals("$folder $name", tokens, actual[name]) }
        }
    }

    @Test fun pinAndUnpinConfirmationsAreDistinctFromSavingForEveryLanguage() {
        for (folder in folders.values) {
            val messages = elements("$folder/strings.xml", "string")
                .associate { it.getAttribute("name") to it.textContent }
            val feedback = listOf("driver_pinned", "driver_unpinned", "library_saved")
                .map { messages.getValue(it) }
            assertEquals(folder, 3, feedback.distinct().size)
        }
    }
}
