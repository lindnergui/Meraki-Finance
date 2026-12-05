package com.meraki.financas.domain.util

import java.time.Instant
import java.time.ZoneId

enum class InstallmentAmountMode(val labelPtBr: String) {
    TOTAL_AMOUNT("Valor total"),
    PER_INSTALLMENT("Valor da parcela")
}

data class InstallmentPlanItem(
    val installmentNumber: Int,
    val totalInstallments: Int,
    val amountCents: Long,
    val timestamp: Long
)

object InstallmentCalculator {

    const val MIN_INSTALLMENTS = 2
    const val MAX_INSTALLMENTS = 48

    fun generatePlan(
        baseAmountCents: Long,
        totalInstallments: Int,
        mode: InstallmentAmountMode,
        firstTimestampMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<InstallmentPlanItem> {
        require(baseAmountCents > 0L) { "O valor deve ser maior que zero." }
        require(totalInstallments in 1..MAX_INSTALLMENTS) {
            "O número de parcelas deve estar entre 1 e $MAX_INSTALLMENTS."
        }

        if (totalInstallments == 1) {
            return listOf(
                InstallmentPlanItem(
                    installmentNumber = 1,
                    totalInstallments = 1,
                    amountCents = baseAmountCents,
                    timestamp = firstTimestampMillis
                )
            )
        }

        val perInstallmentCents = when (mode) {
            InstallmentAmountMode.TOTAL_AMOUNT -> baseAmountCents / totalInstallments
            InstallmentAmountMode.PER_INSTALLMENT -> baseAmountCents
        }
        val remainderCents = when (mode) {
            InstallmentAmountMode.TOTAL_AMOUNT -> (baseAmountCents % totalInstallments).toInt()
            InstallmentAmountMode.PER_INSTALLMENT -> 0
        }

        val baseZonedDateTime = Instant.ofEpochMilli(firstTimestampMillis).atZone(zoneId)

        return (0 until totalInstallments).map { index ->
            val installmentAmount = perInstallmentCents + if (index < remainderCents) 1L else 0L
            val installmentTimestamp = baseZonedDateTime
                .plusMonths(index.toLong())
                .toInstant()
                .toEpochMilli()

            InstallmentPlanItem(
                installmentNumber = index + 1,
                totalInstallments = totalInstallments,
                amountCents = installmentAmount,
                timestamp = installmentTimestamp
            )
        }
    }

    fun calculateTotalCents(
        baseAmountCents: Long,
        totalInstallments: Int,
        mode: InstallmentAmountMode
    ): Long {
        if (baseAmountCents <= 0L || totalInstallments <= 0) return 0L
        return when (mode) {
            InstallmentAmountMode.TOTAL_AMOUNT -> baseAmountCents
            InstallmentAmountMode.PER_INSTALLMENT -> baseAmountCents * totalInstallments.toLong()
        }
    }
}
