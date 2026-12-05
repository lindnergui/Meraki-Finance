package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.KeywordRuleRepository
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.parser.NotificationParser
import com.meraki.financas.domain.parser.RawNotificationInput
import com.meraki.financas.domain.util.TextNormalizer
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class ProcessIncomingNotificationUseCaseTest {

    private val notificationParser = NotificationParser()
    private val budgetPreferences: BudgetPreferences = mockk()
    private val transactionRepository: TransactionRepository = mockk(relaxed = true)
    private val keywordRuleRepository: KeywordRuleRepository = mockk(relaxed = true)
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase = mockk()

    private val matchKeywordRuleUseCase = MatchKeywordRuleUseCase(keywordRuleRepository)

    private fun createUseCase(): ProcessIncomingNotificationUseCase =
        ProcessIncomingNotificationUseCase(
            notificationParser = notificationParser,
            budgetPreferences = budgetPreferences,
            transactionRepository = transactionRepository,
            matchKeywordRuleUseCase = matchKeywordRuleUseCase,
            keywordRuleRepository = keywordRuleRepository,
            evaluateBudgetAlertUseCase = evaluateBudgetAlertUseCase,
            zoneIdProvider = { ZoneOffset.UTC }
        )

    @Test
    fun `ignora pacote fora da whitelist`() = runTest {
        coEvery { budgetPreferences.getSnapshot() } returns BudgetSettings(
            monitoredPackages = setOf("com.nu.production")
        )

        val result = createUseCase().invoke(
            RawNotificationInput(
                packageName = "com.whatsapp",
                title = "Compra aprovada",
                text = "Compra de R$ 50,00 em Padaria",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )

        assertTrue(result is NotificationProcessResult.Ignored)
        assertEquals(
            ProcessIncomingNotificationUseCase.REASON_PACKAGE_NOT_MONITORED,
            (result as NotificationProcessResult.Ignored).reason
        )
        coVerify(exactly = 0) { transactionRepository.insert(any()) }
    }

    @Test
    fun `ignora duplicata na janela de 2 minutos inclusive entre Wallet e banco`() = runTest {
        coEvery { budgetPreferences.getSnapshot() } returns BudgetSettings(
            monitoredPackages = setOf("com.nu.production", BudgetPreferences.GOOGLE_WALLET_PACKAGE)
        )
        coEvery {
            transactionRepository.isNotificationDuplicate(
                dedupHash = any(),
                amountCents = 4290L,
                sourcePackage = BudgetPreferences.GOOGLE_WALLET_PACKAGE,
                timestampMillis = any(),
                windowMillis = any()
            )
        } returns true

        val result = createUseCase().invoke(
            RawNotificationInput(
                packageName = BudgetPreferences.GOOGLE_WALLET_PACKAGE,
                title = "Padaria São João",
                text = "Pagamento de R$ 42,90",
                bigText = null,
                timestamp = 1_797_000_030_000L
            )
        )

        assertTrue(result is NotificationProcessResult.Ignored)
        assertEquals(
            ProcessIncomingNotificationUseCase.REASON_DUPLICATE,
            (result as NotificationProcessResult.Ignored).reason
        )
        coVerify(exactly = 0) { transactionRepository.insert(any()) }
    }

    @Test
    fun `notificacao com regra conhecida salva como CONFIRMED, incrementa matchCount e avalia alerta`() = runTest {
        coEvery { budgetPreferences.getSnapshot() } returns BudgetSettings(
            monitoredPackages = setOf("com.itaucard.activity")
        )
        coEvery {
            transactionRepository.isNotificationDuplicate(any(), any(), any(), any(), any())
        } returns false
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } returns listOf(
            KeywordRuleEntity(
                id = 7L,
                keyword = "ifood",
                categoryId = 2L,
                subcategoryId = 13L
            )
        )
        coEvery { transactionRepository.insert(any()) } returns 99L
        val alertEvent = BudgetAlertEvent(
            cycleKey = "2026-12",
            categoryId = 2L,
            categoryName = "Conforto",
            alertLevel = BudgetAlertLevel.WARNING_80,
            spentCents = 15_000L,
            allocatedCents = 18_045L,
            usagePercent = 83.1
        )
        coEvery { evaluateBudgetAlertUseCase(2L, any()) } returns alertEvent

        val result = createUseCase().invoke(
            RawNotificationInput(
                packageName = "com.itaucard.activity",
                title = "Itaú Cartões",
                text = "Compra aprovada no cartão final 5678 em IFOOD *IFOOD no valor de R$ 65,50",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )

        assertTrue(result is NotificationProcessResult.AutoCategorized)
        val auto = result as NotificationProcessResult.AutoCategorized
        assertEquals(99L, auto.transactionId)
        assertEquals(6550L, auto.amountCents)
        assertEquals(2L, auto.categoryId)
        assertEquals(alertEvent, auto.alertEvent)

        coVerify(exactly = 1) {
            transactionRepository.insert(match {
                it.status == TransactionStatus.CONFIRMED &&
                    it.categoryId == 2L &&
                    it.subcategoryId == 13L &&
                    it.amountCents == 6550L
            })
        }
        coVerify(exactly = 1) { keywordRuleRepository.incrementMatchCount(7L) }
    }

    @Test
    fun `notificacao desconhecida entra como PENDING e apos aprender palavra-chave entra como AutoCategorized`() = runTest {
        val storedRules = mutableListOf<KeywordRuleEntity>()
        val storedTransactions = mutableListOf<TransactionEntity>()
        var nextTxId = 1L

        coEvery { budgetPreferences.getSnapshot() } returns BudgetSettings(
            monitoredPackages = setOf("com.nu.production")
        )
        coEvery {
            transactionRepository.isNotificationDuplicate(any(), any(), any(), any(), any())
        } returns false
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } answers { storedRules.toList() }
        coEvery { keywordRuleRepository.saveRule(any(), any(), any()) } answers {
            val rawKeyword = firstArg<String>()
            val catId = secondArg<Long>()
            val subId = thirdArg<Long?>()
            val rule = KeywordRuleEntity(
                id = (storedRules.size + 1).toLong(),
                keyword = TextNormalizer.normalize(rawKeyword),
                categoryId = catId,
                subcategoryId = subId
            )
            storedRules.add(rule)
            rule
        }
        coEvery { transactionRepository.insert(any()) } answers {
            val tx = firstArg<TransactionEntity>().copy(id = nextTxId++)
            storedTransactions.add(tx)
            tx.id
        }
        coEvery { transactionRepository.getPendingSnapshot() } answers {
            storedTransactions.filter { it.status == TransactionStatus.PENDING }
        }
        coJustRun { transactionRepository.confirmTransaction(any(), any(), any()) }
        coEvery { evaluateBudgetAlertUseCase(any(), any()) } returns null

        val useCase = createUseCase()
        val categorizeUseCase = CategorizeTransactionUseCase(
            transactionRepository = transactionRepository,
            keywordRuleRepository = keywordRuleRepository,
            matchKeywordRuleUseCase = matchKeywordRuleUseCase
        )

        // 1. Primeira compra na Padaria São João -> PENDING
        val firstResult = useCase(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 42,90 APROVADA em PADARIA SAO JOAO para o cartão com final 1234.",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertTrue(firstResult is NotificationProcessResult.QueuedAsPending)
        val pending = firstResult as NotificationProcessResult.QueuedAsPending
        assertEquals("padaria sao joao", pending.suggestedKeyword)

        // 2. Usuário categoriza e ativa aprendizado da palavra-chave
        categorizeUseCase(
            transactionId = pending.transactionId,
            categoryId = 1L,
            subcategoryId = 4L,
            saveAsRule = true,
            keyword = pending.suggestedKeyword,
            applyToExistingPending = false
        )

        // 3. Próxima compra na mesma padaria -> AutoCategorized automaticamente!
        val secondResult = useCase(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 19,50 APROVADA em PADARIA SAO JOAO para o cartão com final 1234.",
                bigText = null,
                timestamp = 1_797_000_600_000L
            )
        )
        assertTrue(secondResult is NotificationProcessResult.AutoCategorized)
        val auto = secondResult as NotificationProcessResult.AutoCategorized
        assertEquals(1950L, auto.amountCents)
        assertEquals(1L, auto.categoryId)
    }

    @Test
    fun `diagnostico registra apenas apps monitorados quando capture esta ativado`() = runTest {
        val diagnosticsBuffer = com.meraki.financas.domain.diagnostics.NotificationDiagnosticsBuffer()
        val useCaseWithDiagnostics = ProcessIncomingNotificationUseCase(
            notificationParser = com.meraki.financas.domain.parser.NotificationParser(),
            budgetPreferences = budgetPreferences,
            transactionRepository = transactionRepository,
            matchKeywordRuleUseCase = matchKeywordRuleUseCase,
            keywordRuleRepository = keywordRuleRepository,
            evaluateBudgetAlertUseCase = evaluateBudgetAlertUseCase,
            zoneIdProvider = { java.time.ZoneOffset.UTC },
            diagnosticsBuffer = diagnosticsBuffer
        )

        coEvery { budgetPreferences.getSnapshot() } returns com.meraki.financas.data.preferences.BudgetSettings(
            monitoredPackages = setOf("com.nu.production"),
            customMonitoredPackages = setOf("com.custom.bank"),
            diagnosticsCaptureEnabled = true
        )

        // Pacote fora da whitelist nunca entra no buffer mesmo com diagnostico ligado
        useCaseWithDiagnostics(
            RawNotificationInput(
                packageName = "com.whatsapp",
                title = "Chat",
                text = "Comprei R$ 50,00 em LOJA",
                bigText = null,
                timestamp = 1_797_000_000_000L
            )
        )
        assertEquals(0, diagnosticsBuffer.events.value.size)

        // Pacote customizado na whitelist registra quando diagnostico esta ativo
        coEvery {
            transactionRepository.isNotificationDuplicate(any(), any(), any(), any(), any())
        } returns false
        coEvery { keywordRuleRepository.getAllRulesOrderedForMatching() } returns emptyList()
        coEvery { transactionRepository.insert(any()) } returns 123L

        useCaseWithDiagnostics(
            RawNotificationInput(
                packageName = "com.custom.bank",
                title = "Compra aprovada",
                text = "Compra de R$ 75,00 em LIVRARIA CULTURA em 3x",
                bigText = null,
                timestamp = 1_797_000_010_000L
            )
        )
        assertEquals(1, diagnosticsBuffer.events.value.size)
        val logged = diagnosticsBuffer.events.value.first()
        assertEquals("com.custom.bank", logged.packageName)
        assertEquals(3, logged.detectedInstallments)
        assertEquals(com.meraki.financas.domain.diagnostics.DiagnosticStatus.PARSED_PENDING, logged.status)

        // Quando diagnostico esta desativado, nao registra nada
        coEvery { budgetPreferences.getSnapshot() } returns com.meraki.financas.data.preferences.BudgetSettings(
            monitoredPackages = setOf("com.nu.production"),
            diagnosticsCaptureEnabled = false
        )
        useCaseWithDiagnostics(
            RawNotificationInput(
                packageName = "com.nu.production",
                title = "Compra aprovada",
                text = "Compra de R$ 20,00 em PADARIA",
                bigText = null,
                timestamp = 1_797_000_020_000L
            )
        )
        assertEquals(1, diagnosticsBuffer.events.value.size)
    }
}
