package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.domain.util.TextNormalizer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TextNormalizerAndMatcherTest {

    private val keywordRuleRepository: KeywordRuleRepository = mockk(relaxed = true)
    private val matchKeywordRuleUseCase = MatchKeywordRuleUseCase(keywordRuleRepository)

    @Test
    fun `TextNormalizer remove acentos, maiusculas e espacos extras`() {
        assertEquals(
            "cafe padaria sao joao",
            TextNormalizer.normalize("   Café   Padaria   São   João  ")
        )
        assertEquals(
            "acai & cia - shopping",
            TextNormalizer.normalize("AÇAÍ & CIA - Shopping")
        )
        assertEquals("", TextNormalizer.normalize("   "))
    }

    @Test
    fun `matcher prioriza palavra-chave mais longa - uber eats antes de uber`() = runTest {
        val uberRule = KeywordRuleEntity(
            id = 1L,
            keyword = "uber",
            categoryId = 1L,
            subcategoryId = 8L,
            matchCount = 25
        )
        val uberEatsRule = KeywordRuleEntity(
            id = 2L,
            keyword = "uber eats",
            categoryId = 2L,
            subcategoryId = 13L,
            matchCount = 1
        )

        // Retorna intencionalmente fora de ordem para provar a ordenação interna no UseCase
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } returns listOf(
            uberRule,
            uberEatsRule
        )

        val matched = matchKeywordRuleUseCase(
            rawText = "Compra aprovada no cartão: UBER EATS *PEDIDO 9821",
            incrementMatchCount = true
        )

        assertNotNull(matched)
        assertEquals("uber eats", matched!!.keyword)
        assertEquals(2L, matched.categoryId)
        coVerify(exactly = 1) { keywordRuleRepository.incrementMatchCount(2L) }
    }

    @Test
    fun `matcher realiza match ignorando acentos e caixa alta`() = runTest {
        val bakeryRule = KeywordRuleEntity(
            id = 10L,
            keyword = "padaria sao joao",
            categoryId = 1L,
            subcategoryId = 4L
        )
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } returns listOf(bakeryRule)

        val matched = matchKeywordRuleUseCase(
            rawText = "Compra no débito: CAFÉ PADARIA SÃO JOÃO LTDA",
            incrementMatchCount = false
        )

        assertNotNull(matched)
        assertEquals(10L, matched!!.id)
        coVerify(exactly = 0) { keywordRuleRepository.incrementMatchCount(any()) }
    }

    @Test
    fun `matcher retorna null quando nenhuma regra corresponde`() = runTest {
        val rule = KeywordRuleEntity(id = 1L, keyword = "netflix", categoryId = 2L)
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } returns listOf(rule)

        val matched = matchKeywordRuleUseCase(
            rawText = "Compra em Farmácia Droga Raia",
            incrementMatchCount = true
        )

        assertNull(matched)
        coVerify(exactly = 0) { keywordRuleRepository.incrementMatchCount(any()) }
    }
}
