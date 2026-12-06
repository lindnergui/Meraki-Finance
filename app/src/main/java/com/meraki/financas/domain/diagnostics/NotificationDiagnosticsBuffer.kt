package com.meraki.financas.domain.diagnostics

import com.meraki.financas.domain.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class DiagnosticStatus(
    val labelPtBr: String,
    val labelEn: String
) {
    PARSED_CONFIRMED("Categorizado automaticamente", "Auto-categorized"),
    PARSED_PENDING("Enviado para Pendentes", "Sent to Pending"),
    SKIPPED_DUPLICATE("Ignorado (duplicidade)", "Ignored (duplicate)"),
    REJECTED_NOISE_OR_UNPARSED("Ignorado (ruído ou não reconhecido)", "Ignored (noise or unrecognized)");

    fun label(locale: Locale = Locale.getDefault()): String =
        if (AppLanguage.isPortuguese(locale)) labelPtBr else labelEn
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
    val failureReason: String? = null,
    val id: Long = nextDiagnosticEventId()
)

private val diagnosticEventSequence = AtomicLong(0L)

private fun nextDiagnosticEventId(): Long = diagnosticEventSequence.incrementAndGet()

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

    fun buildAnonymizedReport(
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.forLanguageTag("pt-BR")
    ): String {
        val isPt = AppLanguage.isPortuguese(locale)
        val current = _events.value
        if (current.isEmpty()) {
            return if (isPt) {
                "Meraki Finance — Diagnóstico local vazio (nenhum evento em memória)."
            } else {
                "Meraki Finance — Local diagnostics empty (no events in memory)."
            }
        }

        val formatter = DateTimeFormatter.ofPattern(
            if (isPt) "dd/MM HH:mm:ss" else "MM/dd HH:mm:ss",
            Locale.US
        )
        return buildString {
            if (isPt) {
                appendLine("=== Meraki Finance — Diagnóstico Local de Notificações ===")
                appendLine("Eventos em memória (máx. $maxEvents): ${current.size}")
            } else {
                appendLine("=== Meraki Finance — Local Notification Diagnostics ===")
                appendLine("In-memory events (max $maxEvents): ${current.size}")
            }
            appendLine()
            current.forEachIndexed { index, event ->
                val timeText = Instant.ofEpochMilli(event.timestamp)
                    .atZone(zoneId)
                    .format(formatter)
                appendLine("[#${index + 1}] $timeText · ${event.bankDisplayName} (${event.packageName})")
                appendLine("Status: ${event.status.label(locale)}")
                if (event.parsedAmountCents != null || !event.parsedMerchant.isNullOrBlank()) {
                    val installSuffix = event.detectedInstallments?.let { " (${it}x)" }.orEmpty()
                    if (isPt) {
                        appendLine(
                            "Extraído: valor=${event.parsedAmountCents ?: "-"} centavos | estabelecimento=${event.parsedMerchant ?: "-"}$installSuffix"
                        )
                    } else {
                        appendLine(
                            "Parsed: amount=${event.parsedAmountCents ?: "-"} cents | merchant=${event.parsedMerchant ?: "-"}$installSuffix"
                        )
                    }
                }
                if (!event.failureReason.isNullOrBlank()) {
                    appendLine("${if (isPt) "Motivo" else "Reason"}: ${event.failureReason}")
                }
                if (event.titlePreview.isNotBlank()) {
                    appendLine("${if (isPt) "Título" else "Title"}: ${maskSensitiveDigits(event.titlePreview)}")
                }
                if (event.bodyPreview.isNotBlank()) {
                    appendLine("${if (isPt) "Texto" else "Body"}: ${maskSensitiveDigits(event.bodyPreview)}")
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
