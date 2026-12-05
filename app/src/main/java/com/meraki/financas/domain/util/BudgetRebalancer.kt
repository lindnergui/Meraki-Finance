package com.meraki.financas.domain.util

import kotlin.math.floor

/**
 * Algoritmos puros de rebalanceamento percentual para garantir soma exata de 100%
 * ao adicionar ou remover categorias do orçamento.
 */
object BudgetRebalancer {

    /**
     * Normaliza um mapa arbitrário de percentuais para somar exatamente [targetSum],
     * preservando proporções via método dos maiores restos e sem gerar valores negativos.
     */
    fun normalizeToTarget(
        percentages: Map<Long, Int>,
        targetSum: Int = 100
    ): Map<Long, Int> {
        require(targetSum in 0..100) { "A soma alvo deve estar entre 0 e 100." }
        if (percentages.isEmpty()) return emptyMap()

        val orderedKeys = percentages.keys.sorted()
        val sanitized = orderedKeys.associateWith { (percentages[it] ?: 0).coerceAtLeast(0) }
        val total = sanitized.values.sum()

        if (targetSum == 0) {
            return orderedKeys.associateWith { 0 }
        }

        if (total == 0) {
            val base = targetSum / orderedKeys.size
            val remainder = targetSum % orderedKeys.size
            return orderedKeys.mapIndexed { index, id ->
                id to (base + if (index < remainder) 1 else 0)
            }.toMap()
        }

        val quotas = orderedKeys.map { id ->
            val exact = (sanitized.getValue(id).toDouble() * targetSum.toDouble()) / total.toDouble()
            val floored = floor(exact).toInt().coerceIn(0, targetSum)
            Triple(id, floored, exact - floored)
        }

        val mutableResult = quotas.associate { it.first to it.second }.toMutableMap()
        var delta = targetSum - mutableResult.values.sum()

        if (delta > 0) {
            val byLargestRemainder = quotas
                .sortedWith(compareByDescending<Triple<Long, Int, Double>> { it.third }.thenBy { it.first })
            var cursor = 0
            while (delta > 0) {
                val id = byLargestRemainder[cursor % byLargestRemainder.size].first
                val current = mutableResult.getValue(id)
                if (current < targetSum) {
                    mutableResult[id] = current + 1
                    delta -= 1
                }
                cursor += 1
            }
        } else if (delta < 0) {
            val bySmallestRemainder = quotas
                .sortedWith(compareBy<Triple<Long, Int, Double>> { it.third }.thenByDescending { it.first })
            var cursor = 0
            while (delta < 0) {
                val id = bySmallestRemainder[cursor % bySmallestRemainder.size].first
                val current = mutableResult.getValue(id)
                if (current > 0) {
                    mutableResult[id] = current - 1
                    delta += 1
                }
                cursor += 1
            }
        }

        return mutableResult
    }

    /**
     * Calcula os novos percentuais após inserir [newCategoryId] com [desiredNewPercent],
     * reduzindo proporcionalmente as demais categorias para manter soma exata de 100%.
     */
    fun rebalanceAfterAdd(
        existing: Map<Long, Int>,
        newCategoryId: Long,
        desiredNewPercent: Int
    ): Map<Long, Int> {
        val clampedNew = desiredNewPercent.coerceIn(0, 100)
        val filteredExisting = existing.filterKeys { it != newCategoryId }
        if (filteredExisting.isEmpty()) {
            return mapOf(newCategoryId to 100)
        }

        val targetExistingSum = 100 - clampedNew
        val rebalancedExisting = normalizeToTarget(
            percentages = filteredExisting,
            targetSum = targetExistingSum
        )
        return rebalancedExisting + (newCategoryId to clampedNew)
    }

    /**
     * Calcula os novos percentuais após excluir [deletedCategoryId], redistribuindo o percentual
     * liberado para [absorbIntoCategoryId] (se informado) ou proporcionalmente entre as restantes.
     */
    fun rebalanceAfterDelete(
        existing: Map<Long, Int>,
        deletedCategoryId: Long,
        absorbIntoCategoryId: Long? = null
    ): Map<Long, Int> {
        val remaining = existing.filterKeys { it != deletedCategoryId }
        require(remaining.isNotEmpty()) { "É necessário manter ao menos uma categoria ativa." }

        val freedPercent = (existing[deletedCategoryId] ?: 0).coerceAtLeast(0)
        if (absorbIntoCategoryId != null && absorbIntoCategoryId in remaining) {
            val updated = remaining.toMutableMap()
            updated[absorbIntoCategoryId] = (updated.getValue(absorbIntoCategoryId) + freedPercent)
                .coerceAtLeast(0)
            return normalizeToTarget(updated, targetSum = 100)
        }

        return normalizeToTarget(remaining, targetSum = 100)
    }
}
