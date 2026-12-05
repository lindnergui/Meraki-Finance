package com.meraki.financas.data.repository

import com.meraki.financas.data.local.dao.BudgetAlertLogDao
import com.meraki.financas.data.local.dao.KeywordRuleDao
import com.meraki.financas.data.local.entity.BudgetAlertLogEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.flow.Flow

class KeywordRuleRepository(
    private val keywordRuleDao: KeywordRuleDao,
    private val budgetAlertLogDao: BudgetAlertLogDao
) {
    fun observeAllRules(): Flow<List<KeywordRuleEntity>> =
        keywordRuleDao.observeAll()

    suspend fun getAllRulesOrderedForMatching(): List<KeywordRuleEntity> =
        keywordRuleDao.getAll()

    suspend fun saveRule(
        rawKeyword: String,
        categoryId: Long,
        subcategoryId: Long?
    ): KeywordRuleEntity? {
        val normalized = TextNormalizer.normalize(rawKeyword)
        if (normalized.isEmpty()) return null

        val existing = keywordRuleDao.getByKeyword(normalized)
        val entityToSave = existing?.copy(
            categoryId = categoryId,
            subcategoryId = subcategoryId
        ) ?: KeywordRuleEntity(
            keyword = normalized,
            categoryId = categoryId,
            subcategoryId = subcategoryId
        )

        val rowId = keywordRuleDao.upsert(entityToSave)
        return if (existing != null) entityToSave else entityToSave.copy(id = rowId)
    }

    suspend fun incrementMatchCount(ruleId: Long) {
        keywordRuleDao.incrementMatchCount(ruleId)
    }

    suspend fun deleteRule(id: Long) {
        keywordRuleDao.deleteById(id)
    }

    suspend fun hasAlertBeenLogged(
        cycleKey: String,
        categoryId: Long,
        alertLevel: BudgetAlertLevel
    ): Boolean = budgetAlertLogDao.exists(
        cycleKey = cycleKey,
        categoryId = categoryId,
        alertLevel = alertLevel
    )

    /**
     * Registra um alerta de forma idempotente; retorna `true` apenas se o registro foi inserido agora.
     */
    suspend fun recordAlertLogged(
        cycleKey: String,
        categoryId: Long,
        alertLevel: BudgetAlertLevel,
        notifiedAt: Long = System.currentTimeMillis()
    ): Boolean {
        val insertedId = budgetAlertLogDao.insertIgnore(
            BudgetAlertLogEntity(
                cycleKey = cycleKey,
                categoryId = categoryId,
                alertLevel = alertLevel,
                notifiedAt = notifiedAt
            )
        )
        return insertedId != -1L
    }

    suspend fun clearAlertsForCycle(cycleKey: String) {
        budgetAlertLogDao.deleteByCycle(cycleKey)
    }
}
