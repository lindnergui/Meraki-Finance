package com.meraki.financas.domain.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DiagnosticStatus(val labelPtBr: String) {
    PARSED_CONFIRMED("Categorizado automaticamente"),
    PARSED_PENDING("Enviado para Pendentes"),
    SKIPPED_DUPLICATE("Ignorado (duplicidade)"),
    REJECTED_NOISE_OR_UNPARSED("Ignorado (ruído ou não reconhecido)")
}

data class NotificationDiagnosticEvent(
    val timestamp: Long,
    val packageName: String,
    val bankDisplayName: String,
    val titlePreview: String,
    val bodyPreview: String,
    val status: DiagnosticStatus,
    val parsedAmountCents: Long? = null,
    val parsedMerchant: String? = null,
    val detectedInstallments: Int? = null,
    val failureReason: String? = null
)

/**
 * Buffer circular estritamente em memória RAM (nunca persistido em disco ou SQLite)
 * para inspeção opcional de notificações bancárias capturadas.
 */
class NotificationDiagnosticsBuffer(
    private val maxEvents: Int = DEFAULT_MAX_EVENTS
) {
    private val mutex = Mutex()
    private val _events = MutableStateFlow<List<NotificationDiagnosticEvent>>(emptyList())
    val events: StateFlow<List<NotificationDiagnosticEvent>> = _events.asStateFlow()

    suspend fun record(event: NotificationDiagnosticEvent) {
        val sanitized = event.copy(
            titlePreview = sanitizePreview(event.titlePreview, MAX_TITLE_LENGTH),
            bodyPreview = sanitizePreview(event.bodyPreview, MAX_BODY_LENGTH)
        )
        mutex.withLock {
            _events.value = (listOf(sanitized) + _events.value).take(maxEvents.coerceAtLeast(1))
        }
    }

    suspend fun clear() {
        mutex.withLock {
            _events.value = emptyList()
        }
    }

    fun buildAnonymizedReport(zoneId: ZoneId = ZoneId.systemDefault()): String {
        val current = _events.value
        if (current.isEmpty()) {
            return "Meraki Finance — Diagnóstico local vazio (nenhum evento em memória)."
        }

        val formatter = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss", Locale.US)
        return buildString {
            appendLine("=== Meraki Finance — Diagnóstico Local de Notificações ===")
            appendLine("Eventos em memória (máx. $maxEvents): ${current.size}")
            appendLine()
            current.forEachIndexed { index, event ->
                val timeText = Instant.ofEpochMilli(event.timestamp)
                    .atZone(zoneId)
                    .format(formatter)
                appendLine("[#${index + 1}] $timeText · ${event.bankDisplayName} (${event.packageName})")
                appendLine("Status: ${event.status.labelPtBr}")
                if (event.parsedAmountCents != null || !event.parsedMerchant.isNullOrBlank()) {
                    val installSuffix = event.detectedInstallments?.let { " (${it}x)" }.orEmpty()
                    appendLine(
                        "Extraído: valor=${event.parsedAmountCents ?: "-"} centavos | estabelecimento=${event.parsedMerchant ?: "-"}$installSuffix"
                    )
                }
                if (!event.failureReason.isNullOrBlank()) {
                    appendLine("Motivo: ${event.failureReason}")
                }
                if (event.titlePreview.isNotBlank()) {
                    appendLine("Título: ${maskSensitiveDigits(event.titlePreview)}")
                }
                if (event.bodyPreview.isNotBlank()) {
                    appendLine("Texto: ${maskSensitiveDigits(event.bodyPreview)}")
                }
                appendLine()
            }
        }.trimEnd()
    }

    private fun sanitizePreview(value: String, maxLength: Int): String =
        value
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .take(maxLength)

    private fun maskSensitiveDigits(value: String): String =
        value.replace(LONG_DIGITS_REGEX) { match ->
            val digits = match.value
            "****${digits.takeLast(2)}"
        }

    companion object {
        const val DEFAULT_MAX_EVENTS = 15
        private const val MAX_TITLE_LENGTH = 80
        private const val MAX_BODY_LENGTH = 180
        private val MULTI_SPACE_REGEX = Regex("""\s+""")
        private val LONG_DIGITS_REGEX = Regex("""\b\d{5,}\b""")
    }
}
