package com.meraki.financas.resources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourcesParityTest {

    private val placeholderRegex = Regex("""%\d+\$[-+ 0,(#]*\.?\d*[a-zA-Z]""")

    @Test
    fun `en default and pt-BR strings have 1 to 1 key parity and valid percent escaping`() {
        val enFile = resolveResourceFile("values/strings.xml")
        val ptFile = resolveResourceFile("values-pt-rBR/strings.xml")

        val enStrings = parseStringsXml(enFile)
        val ptStrings = parseStringsXml(ptFile)

        assertTrue("Expected > 500 strings in values/strings.xml", enStrings.size > 500)

        val missingInPt = enStrings.keys - ptStrings.keys
        val extraInPt = ptStrings.keys - enStrings.keys

        assertTrue("Missing in values-pt-rBR/strings.xml: $missingInPt", missingInPt.isEmpty())
        assertTrue("Extra in values-pt-rBR/strings.xml: $extraInPt", extraInPt.isEmpty())

        enStrings.forEach { (key, enValue) ->
            val ptValue = ptStrings.getValue(key)
            assertTrue("Blank EN value for $key", enValue.isNotBlank())
            assertTrue("Blank PT-BR value for $key", ptValue.isNotBlank())

            val enPlaceholders = extractPlaceholders(enValue)
            val ptPlaceholders = extractPlaceholders(ptValue)
            assertEquals(
                "Format placeholders mismatch for $key (en='$enValue', pt='$ptValue')",
                enPlaceholders,
                ptPlaceholders
            )

            validatePercentEscaping(key, "EN", enValue, enPlaceholders)
            validatePercentEscaping(key, "PT-BR", ptValue, ptPlaceholders)
        }
    }

    private fun extractPlaceholders(value: String): List<String> =
        placeholderRegex.findAll(value)
            .map { it.value }
            .sorted()
            .toList()

    private fun validatePercentEscaping(
        key: String,
        lang: String,
        value: String,
        placeholders: List<String>
    ) {
        if (placeholders.isEmpty()) {
            assertFalse(
                "$lang string '$key' has 0 format arguments so literal percent must be '%' not '%%': '$value'",
                value.contains("%%")
            )
        } else {
            val stripped = value
                .replace("%%", "")
                .replace(placeholderRegex, "")
            assertFalse(
                "$lang formatted string '$key' contains unescaped '%' (use '%%' when args exist): '$value'",
                stripped.contains("%")
            )
        }
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        doc.documentElement.normalize()
        val nodes = doc.getElementsByTagName("string")
        val result = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertFalse("Duplicate string key '$name' in ${file.path}", result.containsKey(name))
            result[name] = element.textContent
        }
        return result
    }

    private fun resolveResourceFile(relativeResPath: String): File {
        val candidates = listOf(
            File("src/main/res/$relativeResPath"),
            File("app/src/main/res/$relativeResPath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate resource file $relativeResPath from ${File(".").absolutePath}")
    }
}
