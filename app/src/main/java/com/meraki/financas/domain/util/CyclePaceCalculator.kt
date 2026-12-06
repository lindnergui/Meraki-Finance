package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.CategoryType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class CyclePaceInfo(
    val isCurrentCycle: Boolean,
    val daysElapsed: Int,
    val totalDays: Int,
    val daysRemaining: Int,
    val elapsedRatio: Float,
    val elapsedPercent: Int,
    val daysUntilNextCycle: Int = daysRemaining
)

enum class SpendingPaceStatus {
    ON_TRACK,
    SLIGHTLY_AHEAD,
    FAST_PACE
}

/**
 * Calcula o ritmo temporal do ciclo financeiro atual e avalia se o gasto por categoria
 * está compatível com o avanço dos dias.
 */
object CyclePaceCalculator {

    private const val SLIGHTLY_AHEAD_DELTA = 0.05f
    private const val FAST_PACE_DELTA = 0.15f

    fun calculate(
        period: BillingCyclePeriod,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CyclePaceInfo {
        val startDate = Instant.ofEpochMilli(period.startMillis)
            .atZone(zoneId)
            .toLocalDate()
        val endDateExclusive = Instant.ofEpochMilli(period.endMillis)
            .atZone(zoneId)
            .toLocalDate()

        val totalDays = ChronoUnit.DAYS.between(startDate, endDateExclusive)
            .toInt()
            .coerceAtLeast(1)

        if (today.isBefore(startDate) || !today.isBefore(endDateExclusive)) {
            return CyclePaceInfo(
                isCurrentCycle = false,
                daysElapsed = 0,
                totalDays = totalDays,
                daysRemaining = 0,
                elapsedRatio = 0f,
                elapsedPercent = 0,
                daysUntilNextCycle = 0
            )
        }

        val daysElapsed = (ChronoUnit.DAYS.between(startDate, today).toInt() + 1)
            .coerceIn(1, totalDays)
        val daysRemaining = (totalDays - daysElapsed + 1).coerceAtLeast(1)
        val daysUntilNextCycle = ChronoUnit.DAYS.between(today, endDateExclusive)
            .toInt()
            .coerceAtLeast(1)
        val elapsedRatio = (daysElapsed.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        val elapsedPercent = (elapsedRatio * 100f).roundToInt().coerceIn(0, 100)

        return CyclePaceInfo(
            isCurrentCycle = true,
            daysElapsed = daysElapsed,
            totalDays = totalDays,
            daysRemaining = daysRemaining,
            elapsedRatio = elapsedRatio,
            elapsedPercent = elapsedPercent,
            daysUntilNextCycle = daysUntilNextCycle
        )
    }

    fun evaluateCategoryPace(
        usageRatio: Float,
        pace: CyclePaceInfo,
        type: CategoryType
    ): SpendingPaceStatus? {
        if (!usageRatio.isFinite() || type != CategoryType.EXPENSE || !pace.isCurrentCycle || usageRatio <= 0f) {
            return null
        }

        return when {
            usageRatio >= 1f || usageRatio > pace.elapsedRatio + FAST_PACE_DELTA -> SpendingPaceStatus.FAST_PACE
            usageRatio > pace.elapsedRatio + SLIGHTLY_AHEAD_DELTA -> SpendingPaceStatus.SLIGHTLY_AHEAD
            else -> SpendingPaceStatus.ON_TRACK
        }
    }

    fun computeSuggestedDailyBudgetCents(
        remainingExpenseCents: Long,
        daysRemaining: Int
    ): Long {
        if (remainingExpenseCents <= 0L || daysRemaining <= 0) return 0L
        return remainingExpenseCents / daysRemaining.toLong()
    }
}
