package com.meraki.financas.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class BudgetTemplateTest {

    @Test
    fun `all templates sum 100 percent across both English and Portuguese locales`() {
        val ptTemplates = BudgetTemplates.allForLocale(Locale.forLanguageTag("pt-BR"))
        val enTemplates = BudgetTemplates.allForLocale(Locale.ENGLISH)

        assertEquals(3, ptTemplates.size)
        assertEquals(ptTemplates.map { it.id }, enTemplates.map { it.id })

        (ptTemplates + enTemplates).forEach { template ->
            assertEquals(
                "Template '${template.id}' (${template.title}) must sum 100%",
                100,
                template.categories.sumOf { it.percentage }
            )
            assertTrue(template.categories.all { it.name.isNotBlank() })
            assertTrue(template.categories.all { it.subcategories.isNotEmpty() })
        }
    }

    @Test
    fun `defaultTemplate and findById respect active locale and preserve subcategories parity`() {
        val defaultPt = BudgetTemplates.defaultTemplate(Locale.forLanguageTag("pt-BR"))
        val defaultEn = BudgetTemplates.defaultTemplate(Locale.ENGLISH)

        assertEquals("meraki_default", defaultPt.id)
        assertEquals("meraki_default", defaultEn.id)
        assertEquals("Meraki Padrão (9/9/32/50)", defaultPt.title)
        assertEquals("Meraki Default (9/9/32/50)", defaultEn.title)
        assertEquals(defaultPt.categories.size, defaultEn.categories.size)

        val enCategoriesByIndex = defaultEn.categories
        defaultPt.categories.forEachIndexed { idx, ptCat ->
            val enCat = enCategoriesByIndex[idx]
            assertEquals(ptCat.percentage, enCat.percentage)
            assertEquals(ptCat.type, enCat.type)
            assertEquals(ptCat.subcategories.size, enCat.subcategories.size)
        }

        assertEquals(
            "Classic 50 / 30 / 20",
            BudgetTemplates.findById("classic_50_30_20", Locale.ENGLISH).title
        )
        assertEquals(
            "Clássico 50 / 30 / 20",
            BudgetTemplates.findById("classic_50_30_20", Locale.forLanguageTag("pt-BR")).title
        )
        assertEquals(
            defaultEn.id,
            BudgetTemplates.findById("non_existent_id", Locale.ENGLISH).id
        )
    }
}
