package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.domain.util.TextNormalizer

/**
 * Busca a melhor [KeywordRuleEntity] correspondente a um texto de transação/notificação,
 * priorizando palavras-chave mais longas (ex.: `"uber eats"` antes de `"uber"`).
 */
class MatchKeywordRuleUseCase(
    private val keywordRuleRepository: KeywordRuleRepository
) {
    suspend operator fun invoke(
        rawText: String,
        incrementMatchCount: Boolean = false
    ): KeywordRuleEntity? {
        val rules = keywordRuleRepository.getAllRulesOrderedForMatching()
        val match = findBestMatch(rawText = rawText, rules = rules) ?: return null
        if (incrementMatchCount) {
            keywordRuleRepository.incrementMatchCount(match.id)
        }
        return match
    }

    fun findBestMatch(
        rawText: String,
        rules: List<KeywordRuleEntity>
    ): KeywordRuleEntity? {
        val normalizedText = TextNormalizer.normalize(rawText)
        if (normalizedText.isEmpty() || rules.isEmpty()) return null

        val prioritizedRules = rules.sortedWith(
            compareByDescending<KeywordRuleEntity> { it.keyword.length }
                .thenByDescending { it.matchCount }
                .thenBy { it.id }
        )

        return prioritizedRules.firstOrNull { rule ->
            val normalizedKeyword = TextNormalizer.normalize(rule.keyword)
            normalizedKeyword.isNotEmpty() && normalizedText.contains(normalizedKeyword)
        }
    }
}
