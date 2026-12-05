package com.meraki.financas.domain.usecase

import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.util.TextNormalizer

data class CategorizationResult(
    val confirmedCount: Int,
    val savedRuleKeyword: String?
)

/**
 * Confirma uma transação pendente, opcionalmente aprende a palavra-chave informada
 * e aplica a nova regra às demais transações ainda pendentes.
 */
class CategorizeTransactionUseCase(
    private val transactionRepository: TransactionRepository,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val matchKeywordRuleUseCase: MatchKeywordRuleUseCase
) {
    suspend operator fun invoke(
        transactionId: Long,
        categoryId: Long,
        subcategoryId: Long?,
        saveAsRule: Boolean = false,
        keyword: String? = null,
        applyToExistingPending: Boolean = true
    ): CategorizationResult {
        transactionRepository.confirmTransaction(
            transactionId = transactionId,
            categoryId = categoryId,
            subcategoryId = subcategoryId
        )

        var confirmedCount = 1
        var savedKeyword: String? = null

        if (saveAsRule && !keyword.isNullOrBlank()) {
            val savedRule = keywordRuleRepository.saveRule(
                rawKeyword = keyword,
                categoryId = categoryId,
                subcategoryId = subcategoryId
            )

            if (savedRule != null) {
                savedKeyword = savedRule.keyword
                if (applyToExistingPending) {
                    val allRules = keywordRuleRepository.getAllRulesOrderedForMatching()
                    val remainingPending = transactionRepository.getPendingSnapshot()
                    for (pendingTx in remainingPending) {
                        if (pendingTx.id == transactionId) continue
                        val searchableText = buildString {
                            append(pendingTx.merchantName)
                            if (!pendingTx.rawNotificationText.isNullOrBlank()) {
                                append(' ')
                                append(pendingTx.rawNotificationText)
                            }
                        }
                        val bestMatch = matchKeywordRuleUseCase.findBestMatch(
                            rawText = searchableText,
                            rules = allRules
                        )
                        if (bestMatch != null &&
                            TextNormalizer.normalize(bestMatch.keyword) == savedRule.keyword
                        ) {
                            transactionRepository.confirmTransaction(
                                transactionId = pendingTx.id,
                                categoryId = savedRule.categoryId,
                                subcategoryId = savedRule.subcategoryId
                            )
                            keywordRuleRepository.incrementMatchCount(savedRule.id)
                            confirmedCount++
                        }
                    }
                }
            }
        }

        return CategorizationResult(
            confirmedCount = confirmedCount,
            savedRuleKeyword = savedKeyword
        )
    }
}
