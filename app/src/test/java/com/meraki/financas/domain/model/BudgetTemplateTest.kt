package com.meraki.financas.domain.model

import com.meraki.financas.ui.components.CategoryIconMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetTemplateTest {

    @Test
    fun `todos os templates somam exatamente 100 por cento e possuem icones e subcategorias validas`() {
        val validIconKeys = CategoryIconMapper.SELECTABLE_ICONS.map { it.key }.toSet()
        assertEquals(3, BudgetTemplates.ALL.size)
        assertEquals(3, BudgetTemplates.ALL.map { it.id }.toSet().size)

        BudgetTemplates.ALL.forEach { template ->
            assertTrue(template.categories.isNotEmpty())
            assertEquals(
                "Template ${template.id} deve somar 100%",
                100,
                template.categories.sumOf { it.percentage }
            )
            template.categories.forEach { category ->
                assertTrue(category.name.isNotBlank())
                assertTrue(category.subcategories.isNotEmpty())
                assertTrue(
                    "Ícone ${category.iconKey} inválido",
                    category.iconKey in validIconKeys
                )
                category.colorHex?.let { hex ->
                    assertNotNull("Cor $hex inválida", CategoryIconMapper.parseHexColor(hex))
                }
            }
        }
    }
}
