package com.meraki.financas.domain.util

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class BillingCyclePeriod(
    val cycleKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val labelPtBr: String
)

/**
 * Calcula o intervalo [startMillis, endMillis) do ciclo financeiro mensal a partir do dia de início.
 */
object BillingCycleCalculator {

    private val monthNamesPtBr = listOf(
        "Janeiro",
        "Fevereiro",
        "Março",
        "Abril",
        "Maio",
        "Junho",
        "Julho",
        "Agosto",
        "Setembro",
        "Outubro",
        "Novembro",
        "Dezembro"
    )

    fun calculate(
        referenceDate: LocalDate,
        billingCycleStartDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BillingCyclePeriod {
        val safeStartDay = billingCycleStartDay.coerceIn(1, 28)
        val startDate = if (referenceDate.dayOfMonth >= safeStartDay) {
            LocalDate.of(referenceDate.year, referenceDate.monthValue, safeStartDay)
        } else {
            val previousMonth = referenceDate.minusMonths(1)
            LocalDate.of(previousMonth.year, previousMonth.monthValue, safeStartDay)
        }
        val endDate = startDate.plusMonths(1)

        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val cycleKey = "%04d-%02d".format(Locale.US, startDate.year, startDate.monthValue)
        val labelPtBr = "${monthNamesPtBr[startDate.monthValue - 1]} ${startDate.year}"

        return BillingCyclePeriod(
            cycleKey = cycleKey,
            startMillis = startMillis,
            endMillis = endMillis,
            labelPtBr = labelPtBr
        )
    }
}
