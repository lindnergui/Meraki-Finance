package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.diagnostics.DiagnosticStatus
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticsBuffer
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.parser.RawNotificationInput
import java.time.Instant
import java.time.ZoneId

sealed interface NotificationProcessResult {
    data class Ignored(val reason: String) : NotificationProcessResult

    data class AutoCategorized(
        val transactionId: Long,
        val merchantName: String,
        val amountCents: Long,
        val categoryId: Long,
        val alertEvent: BudgetAlertEvent?
    ) : NotificationProcessResult

    data class QueuedAsPending(
        val transactionId: Long,
        val merchantName: String,
        val amountCents: Long,
        val suggestedKeyword: String,
        val currency: SupportedCurrency = SupportedCurrency.BRL
    ) : NotificationProcessResult
}

/**
 * Pipeline completo de ingestão de notificações bancárias:
 * Whitelist -> Parser -> Deduplicação (±2 min) -> Match em KeywordRule -> CONFIRMED ou PENDING.
 */
class ProcessIncomingNotificationUseCase(
    private val notificationParser: NotificationParser,
    private val budgetPreferences: BudgetPreferences,
    private val transactionRepository: TransactionRepository,
    private val matchKeywordRuleUseCase: MatchKeywordRuleUseCase,
    private val keywordRuleRepository: KeywordRuleRepository,
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val diagnosticsBuffer: NotificationDiagnosticsBuffer? = null
) {
    suspend operator fun invoke(input: RawNotificationInput): NotificationProcessResult {
        val settings = budgetPreferences.getSnapshot()
        if (input.packageName !in settings.effectiveMonitoredPackages) {
            return NotificationProcessResult.Ignored(reason = REASON_PACKAGE_NOT_MONITORED)
        }

        val diagnosticsEnabled = settings.diagnosticsCaptureEnabled && diagnosticsBuffer != null
        val effectiveBody = input.bigText?.takeIf { it.isNotBlank() } ?: input.text
        val bankName = SupportedBankCatalog.displayNameFor(input.packageName) ?: input.packageName

        val parsed = notificationParser.parse(input)
        if (parsed == null) {
            if (diagnosticsEnabled) {
                diagnosticsBuffer?.record(
                    NotificationDiagnosticEvent(
                        timestamp = input.timestamp,
                        packageName = input.packageName,
                        bankDisplayName = bankName,
                        titlePreview = input.title,
                        bodyPreview = effectiveBody,
                        status = DiagnosticStatus.REJECTED_NOISE_OR_UNPARSED,
                        failureReason = REASON_NOT_A_TRANSACTION
                    )
                )
            }
            return NotificationProcessResult.Ignored(reason = REASON_NOT_A_TRANSACTION)
        }

        val isDuplicate = transactionRepository.isNotificationDuplicate(
            dedupHash = parsed.dedupHash,
            amountCents = parsed.amountCents,
            sourcePackage = input.packageName,
            timestampMillis = input.timestamp
        )
        if (isDuplicate) {
            if (diagnosticsEnabled) {
                diagnosticsBuffer?.record(
                    NotificationDiagnosticEvent(
                        timestamp = input.timestamp,
                        packageName = input.packageName,
                        bankDisplayName = bankName,
                        titlePreview = input.title,
                        bodyPreview = effectiveBody,
                        status = DiagnosticStatus.SKIPPED_DUPLICATE,
                        parsedAmountCents = parsed.amountCents,
                        parsedMerchant = parsed.merchantName,
                        detectedInstallments = parsed.detectedInstallments,
                        failureReason = REASON_DUPLICATE
                    )
                )
            }
            return NotificationProcessResult.Ignored(reason = REASON_DUPLICATE)
        }

        val matchedRule = matchKeywordRuleUseCase(
            rawText = "${parsed.merchantName} ${parsed.rawText}",
            incrementMatchCount = false
        )

        return if (matchedRule != null) {
            val transactionId = transactionRepository.insert(
                TransactionEntity(
                    amountCents = parsed.amountCents,
                    merchantName = parsed.merchantName,
                    rawNotificationText = parsed.rawText,
                    sourcePackage = input.packageName,
                    categoryId = matchedRule.categoryId,
                    subcategoryId = matchedRule.subcategoryId,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.NOTIFICATION,
                    timestamp = input.timestamp,
                    dedupHash = parsed.dedupHash
                )
            )
            keywordRuleRepository.incrementMatchCount(matchedRule.id)

            val txLocalDate = Instant.ofEpochMilli(input.timestamp)
                .atZone(zoneIdProvider())
                .toLocalDate()
            val alertEvent = evaluateBudgetAlertUseCase(
                categoryId = matchedRule.categoryId,
                referenceDate = txLocalDate
            )

            if (diagnosticsEnabled) {
                diagnosticsBuffer?.record(
                    NotificationDiagnosticEvent(
                        timestamp = input.timestamp,
                        packageName = input.packageName,
                        bankDisplayName = bankName,
                        titlePreview = input.title,
                        bodyPreview = effectiveBody,
                        status = DiagnosticStatus.PARSED_CONFIRMED,
                        parsedAmountCents = parsed.amountCents,
                        parsedMerchant = parsed.merchantName,
                        detectedInstallments = parsed.detectedInstallments
                    )
                )
            }

            NotificationProcessResult.AutoCategorized(
                transactionId = transactionId,
                merchantName = parsed.merchantName,
                amountCents = parsed.amountCents,
                categoryId = matchedRule.categoryId,
                alertEvent = alertEvent
            )
        } else {
            val transactionId = transactionRepository.insert(
                TransactionEntity(
                    amountCents = parsed.amountCents,
                    merchantName = parsed.merchantName,
                    rawNotificationText = parsed.rawText,
                    sourcePackage = input.packageName,
                    status = TransactionStatus.PENDING,
                    origin = TransactionOrigin.NOTIFICATION,
                    timestamp = input.timestamp,
                    dedupHash = parsed.dedupHash
                )
            )

            if (diagnosticsEnabled) {
                diagnosticsBuffer?.record(
                    NotificationDiagnosticEvent(
                        timestamp = input.timestamp,
                        packageName = input.packageName,
                        bankDisplayName = bankName,
                        titlePreview = input.title,
                        bodyPreview = effectiveBody,
                        status = DiagnosticStatus.PARSED_PENDING,
                        parsedAmountCents = parsed.amountCents,
                        parsedMerchant = parsed.merchantName,
                        detectedInstallments = parsed.detectedInstallments
                    )
                )
            }

            NotificationProcessResult.QueuedAsPending(
                transactionId = transactionId,
                merchantName = parsed.merchantName,
                amountCents = parsed.amountCents,
                suggestedKeyword = parsed.suggestedKeyword,
                currency = settings.currency
            )
        }
    }

    companion object {
        const val REASON_PACKAGE_NOT_MONITORED = "PACKAGE_NOT_MONITORED"
        const val REASON_NOT_A_TRANSACTION = "NOT_A_TRANSACTION"
        const val REASON_DUPLICATE = "DUPLICATE"
    }
}
