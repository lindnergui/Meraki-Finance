package com.meraki.financas.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    private val parser = NotificationParser()

    @Test
    fun `parse Nubank credito extrai valor, estabelecimento e keyword`() {
        val result = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 42,90 APROVADA em PADARIA SAO JOAO para o cartão com final 1234.",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(4290L, result!!.amountCents)
        assertEquals("PADARIA SAO JOAO", result.merchantName)
        assertEquals("padaria sao joao", result.suggestedKeyword)
        assertEquals("4290_padaria sao joao", result.dedupHash)
    }

    @Test
    fun `parse Nubank debito e bigText prioriza bigText`() {
        val result = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra no débito",
                text = "Você gastou R$ 29,90...",
                bigText = "Você gastou R$ 29,90 em UBER *TRIP no cartão com final 9012 às 18:30",
                timestamp = 1_797_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(2990L, result!!.amountCents)
        assertEquals("UBER *TRIP", result.merchantName)
        assertEquals("uber trip", result.suggestedKeyword)
    }

    @Test
    fun `parse Itau Cartoes e formata milhares corretamente`() {
        val result = parser.parse(
            RawNotificationInput(
                packageName = "com.itaucard.activity",
                title = "Itaú Cartões",
                text = "Compra aprovada no cartão final 5678 em IFOOD *IFOOD no valor de R$ 1.250,00",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(125_000L, result!!.amountCents)
        assertEquals("IFOOD *IFOOD", result.merchantName)
        assertEquals("ifood", result.suggestedKeyword)
    }

    @Test
    fun `parse Pix enviado e pagamento para destinatario`() {
        val nubankPix = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Pix enviado",
                text = "Você enviou um Pix de R$ 150,00 para ACADEMIA SMARTFIT",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertNotNull(nubankPix)
        assertEquals(15_000L, nubankPix!!.amountCents)
        assertEquals("ACADEMIA SMARTFIT", nubankPix.merchantName)
        assertEquals("academia smartfit", nubankPix.suggestedKeyword)

        val itauPix = parser.parse(
            RawNotificationInput(
                packageName = "com.itau",
                title = "Itaú",
                text = "Pix de R$ 200,00 enviado para MARIA SOUZA",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertNotNull(itauPix)
        assertEquals(20_000L, itauPix!!.amountCents)
        assertEquals("MARIA SOUZA", itauPix.merchantName)

        val billPayment = parser.parse(
            RawNotificationInput(
                packageName = "com.itau.pers",
                title = "Pagamento",
                text = "Você pagou R$ 9,90 para ENEL",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertNotNull(billPayment)
        assertEquals(990L, billPayment!!.amountCents)
        assertEquals("ENEL", billPayment.merchantName)
    }

    @Test
    fun `parse Google Wallet prioriza titulo do estabelecimento quando nao generico`() {
        val result = parser.parse(
            RawNotificationInput(
                packageName = "com.google.android.apps.walletnfcrel",
                title = "Starbucks",
                text = "R$ 24,50 com Mastercard •• 1234",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(2450L, result!!.amountCents)
        assertEquals("Starbucks", result.merchantName)
        assertEquals("starbucks", result.suggestedKeyword)
    }

    @Test
    fun `suggestKeyword limpa prefixos de maquininhas, codigos numericos e sufixos empresariais`() {
        assertEquals("uber trip", parser.suggestKeyword("UBER *TRIP 892"))
        assertEquals("ifood", parser.suggestKeyword("IFOOD *BR 123"))
        assertEquals("padaria sao joao", parser.suggestKeyword("PADARIA SAO JOAO LTDA"))
        assertEquals("josesilva", parser.suggestKeyword("PAG*JoseSilva 001"))
        assertEquals("mercado livre", parser.suggestKeyword("MP *MERCADO LIVRE"))
    }

    @Test
    fun `rejeita entradas, estornos, faturas, cashback, tokens e notificacoes sem valor`() {
        val noiseSamples = listOf(
            "Você recebeu um Pix de R$ 300,00 de CARLOS",
            "Transferência recebida de R$ 500,00",
            "Estorno de R$ 42,90 em PADARIA SAO JOAO",
            "Reembolso aprovado no valor de R$ 80,00",
            "Sua fatura fechada de R$ 1.200,00 vence em 10/12",
            "Limite aumentado para R$ 5.000,00!",
            "Seu dinheiro rendeu R$ 12,30 este mês",
            "Você ganhou R$ 5,00 de cashback!",
            "Código de verificação: 445566 para pagamento de R$ 100,00",
            "Oferta especial: ganhe bônus hoje de R$ 50,00",
            "Compra de R$ 0,00 aprovada em TESTE"
        )

        noiseSamples.forEach { sample ->
            val parsed = parser.parse(
                RawNotificationInput(
                    packageName = "com.nu.production",
                    title = "Nubank",
                    text = sample,
                    bigText = null,
                    timestamp = 1_797_000_000_000L
                )
            )
            assertNull("Deveria ignorar: $sample", parsed)
        }

        val noOutgoingIndicator = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Nubank",
                text = "Confira seu saldo de R$ 100,00 no app",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertNull(noOutgoingIndicator)
    }

    @Test
    fun `suporta bancos e carteiras brasileiras do catalogo`() {
        val ts = 1_797_000_000_000L

        val inter = parser.parse(
            RawNotificationInput(
                packageName = "br.com.intermedium",
                title = "Banco Inter",
                text = "Compra no débito aprovada de R$ 48,50 em DROGARIA ARAUJO",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(inter)
        assertEquals(48_50L, inter!!.amountCents)
        assertEquals("DROGARIA ARAUJO", inter.merchantName)

        val c6 = parser.parse(
            RawNotificationInput(
                packageName = "com.c6bank.app",
                title = "C6 Bank",
                text = "Compra aprovada no cartão final 4321: R$ 89,90 em CARREFOUR",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(c6)
        assertEquals(89_90L, c6!!.amountCents)
        assertEquals("CARREFOUR", c6.merchantName)

        val bb = parser.parse(
            RawNotificationInput(
                packageName = "br.com.bb.android",
                title = "BB",
                text = "Compra aprovada no cartao final 9988, R$ 74,00, em FARMACIA DROGASIL, em 15/12.",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(bb)
        assertEquals(74_00L, bb!!.amountCents)
        assertEquals("FARMACIA DROGASIL", bb.merchantName)

        val bradesco = parser.parse(
            RawNotificationInput(
                packageName = "com.bradesco",
                title = "Bradesco Cartões",
                text = "Compra aprovada de R$ 119,00 no estabelecimento RENNER em 10/05.",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(bradesco)
        assertEquals(119_00L, bradesco!!.amountCents)
        assertEquals("RENNER", bradesco.merchantName)

        val santander = parser.parse(
            RawNotificationInput(
                packageName = "com.santander.way",
                title = "Santander Way",
                text = "Compra aprovada em ZARA BRASIL de R$ 199,90",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(santander)
        assertEquals(199_90L, santander!!.amountCents)
        assertEquals("ZARA BRASIL", santander.merchantName)

        val samsungWallet = parser.parse(
            RawNotificationInput(
                packageName = "com.samsung.android.spay",
                title = "Starbucks",
                text = "Você pagou R$ 24,50",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(samsungWallet)
        assertEquals(24_50L, samsungWallet!!.amountCents)
        assertEquals("Starbucks", samsungWallet.merchantName)
    }

    @Test
    fun `detecta parcelamento distinguindo valor total e valor por parcela`() {
        val ts = 1_797_000_000_000L

        val totalForm = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 300,00 APROVADA em LOJA X em 6x no cartão final 1234.",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(totalForm)
        assertEquals(300_00L, totalForm!!.amountCents)
        assertEquals("LOJA X", totalForm.merchantName)
        assertEquals(6, totalForm.detectedInstallments)
        assertEquals(false, totalForm.amountIsPerInstallment)

        val totalPlusSliceForm = parser.parse(
            RawNotificationInput(
                packageName = "com.itaucard.activity",
                title = "Itaú",
                text = "Compra de R$ 300,00 em LOJA X em 6x de R$ 50,00",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(totalPlusSliceForm)
        assertEquals(300_00L, totalPlusSliceForm!!.amountCents)
        assertEquals(6, totalPlusSliceForm.detectedInstallments)
        assertEquals(false, totalPlusSliceForm.amountIsPerInstallment)

        val perInstallmentForm = parser.parse(
            RawNotificationInput(
                packageName = "br.com.intermedium",
                title = "Banco Inter",
                text = "Compra aprovada em LOJA Y em 3x de R$ 50,00",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(perInstallmentForm)
        assertEquals(50_00L, perInstallmentForm!!.amountCents)
        assertEquals("LOJA Y", perInstallmentForm.merchantName)
        assertEquals(3, perInstallmentForm.detectedInstallments)
        assertEquals(true, perInstallmentForm.amountIsPerInstallment)

        val parceladoForm = parser.parse(
            RawNotificationInput(
                packageName = "com.btgpactual.pactualdigital",
                title = "BTG Pactual",
                text = "Compra de R$ 1.200,00 parcelado em 10x em AMAZON",
                bigText = null,
                timestamp = ts
            )
        )
        assertNotNull(parceladoForm)
        assertEquals(1200_00L, parceladoForm!!.amountCents)
        assertEquals("AMAZON", parceladoForm.merchantName)
        assertEquals(10, parceladoForm.detectedInstallments)
        assertEquals(false, parceladoForm.amountIsPerInstallment)

        val declined = parser.parse(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra negada",
                text = "Compra negada de R$ 50,00 em LOJA X por saldo insuficiente.",
                bigText = null,
                timestamp = ts
            )
        )
        assertNull(declined)
    }
}
