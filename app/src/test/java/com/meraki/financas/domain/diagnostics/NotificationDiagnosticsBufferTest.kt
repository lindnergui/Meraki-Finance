package com.meraki.financas.domain.diagnostics

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class NotificationDiagnosticsBufferTest {

    @Test
    fun `mantem no maximo 15 eventos mais recentes em ordem decrescente`() = runTest {
        val buffer = NotificationDiagnosticsBuffer(maxEvents = 15)

        for (i in 1..20) {
            buffer.record(
                NotificationDiagnosticEvent(
                    timestamp = i * 1_000L,
                    packageName = "com.nu.production",
                    bankDisplayName = "Nubank",
                    titlePreview = "Titulo $i\nquebrado",
                    bodyPreview = "Compra de R$ 10,00 em LOJA $i",
                    status = DiagnosticStatus.PARSED_PENDING,
                    parsedAmountCents = 10_00L,
                    parsedMerchant = "LOJA $i"
                )
            )
        }

        val current = buffer.events.value
        assertEquals(15, current.size)
        assertEquals(20_000L, current.first().timestamp)
        assertEquals(6_000L, current.last().timestamp)
        assertFalse(current.first().titlePreview.contains("\n"))
    }

    @Test
    fun `clear zera o buffer e buildAnonymizedReport mascara sequencias longas de digitos`() = runTest {
        val buffer = NotificationDiagnosticsBuffer()
        buffer.record(
            NotificationDiagnosticEvent(
                timestamp = 1_797_000_000_000L,
                packageName = "br.com.intermedium",
                bankDisplayName = "Banco Inter",
                titlePreview = "Compra aprovada",
                bodyPreview = "Compra no cartao 123456789012 de R$ 89,90 em FARMACIA",
                status = DiagnosticStatus.PARSED_CONFIRMED,
                parsedAmountCents = 89_90L,
                parsedMerchant = "FARMACIA",
                detectedInstallments = 3
            )
        )

        val report = buffer.buildAnonymizedReport(zoneId = ZoneOffset.UTC)
        assertTrue(report.contains("Banco Inter"))
        assertTrue(report.contains("****12"))
        assertFalse(report.contains("123456789012"))
        assertTrue(report.contains("(3x)"))

        buffer.clear()
        assertEquals(0, buffer.events.value.size)
    }
}
