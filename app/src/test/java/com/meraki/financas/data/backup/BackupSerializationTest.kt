package com.meraki.financas.data.backup

import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class BackupSerializationTest {

    private fun sampleSnapshot(
        schemaVersion: Int = MerakiBackupSnapshot.CURRENT_SCHEMA_VERSION,
        categoryPercentages: List<Int> = listOf(9, 9, 32, 50)
    ): MerakiBackupSnapshot = MerakiBackupSnapshot(
        schemaVersion = schemaVersion,
        exportedAt = 1_797_000_000_000L,
        preferences = BackupPreferencesDto(
            onboardingCompleted = true,
            billingCycleStartDay = 5,
            alertsEnabled = true,
            warningThresholdPercent = 80,
            monitoredPackages = listOf("com.nu.production", "com.itau"),
            userName = "Guilherme",
            userAvatarBadge = BudgetPreferences.AVATAR_BADGE_LEAF,
            hideValues = true,
            biometricLockEnabled = true,
            lockTimeoutSeconds = 60,
            blockScreenshots = true,
            customMonitoredPackages = listOf("br.com.meubanco.app"),
            diagnosticsCaptureEnabled = true,
            currencyCode = "USD",
            billingCycleMode = BillingCycleMode.NTH_BUSINESS_DAY.name,
            billingCycleBusinessDay = 5
        ),
        incomeSources = listOf(
            BackupIncomeSourceDto(
                id = 1L,
                name = "Salário",
                amountCents = 200_500L,
                isActive = true,
                createdAt = 1_796_000_000_000L
            )
        ),
        categories = listOf(
            BackupCategoryDto(1L, "Custos Fixos", categoryPercentages[0], "EXPENSE", "home", 0, "#4DD0E1"),
            BackupCategoryDto(2L, "Conforto", categoryPercentages[1], "EXPENSE", "weekend", 1, "#F5B841"),
            BackupCategoryDto(3L, "Metas", categoryPercentages[2], "GOAL", "flag", 2, null),
            BackupCategoryDto(4L, "Liberdade Financeira", categoryPercentages[3], "GOAL", "trending_up", 3, "#D9FF66")
        ),
        subcategories = listOf(
            BackupSubcategoryDto(1L, 1L, "Transporte", 0),
            BackupSubcategoryDto(2L, 2L, "Restaurantes / Lazer", 0)
        ),
        keywordRules = listOf(
            BackupKeywordRuleDto(1L, "uber", 1L, 1L, 5, 1_796_000_000_000L),
            BackupKeywordRuleDto(2L, "ifood", 2L, 2L, 3, 1_796_000_000_000L)
        ),
        transactions = listOf(
            BackupTransactionDto(
                id = 10L,
                amountCents = 4290L,
                merchantName = "PADARIA SAO JOAO",
                rawNotificationText = "Compra aprovada",
                sourcePackage = "com.nu.production",
                categoryId = 1L,
                subcategoryId = 1L,
                status = "CONFIRMED",
                origin = "NOTIFICATION",
                timestamp = 1_797_000_000_000L,
                dedupHash = "4290_padaria sao joao",
                notes = "Café da manhã",
                splitGroupId = "split-abc-01",
                installmentGroupId = "inst-01",
                installmentNumber = 1,
                installmentTotal = 6,
                recurringExpenseId = null,
                recurringCycleKey = null
            )
        ),
        recurringExpenses = listOf(
            BackupRecurringExpenseDto(
                id = 5L,
                name = "Internet Fibra",
                amountCents = 129_90L,
                categoryId = 1L,
                subcategoryId = 1L,
                dayOfMonth = 10,
                notes = "Plano 600MB",
                isActive = true,
                createdAt = 1_796_000_000_000L
            )
        )
    )

    @Test
    fun `round-trip JSON preserva todos os dados do MerakiBackupSnapshot`() {
        val original = sampleSnapshot()
        val encoded = BackupManager.encodeSnapshot(original)
        val decodedResult = BackupManager.decodeAndValidateSnapshot(encoded)

        assertTrue(decodedResult.isSuccess)
        assertEquals(original, decodedResult.getOrThrow())
    }

    @Test
    fun `decodifica backup v0_1_0 sem os novos campos de perfil e seguranca mantendo defaults`() {
        val legacyV010Json = """
            {
              "schemaVersion": 1,
              "exportedAt": 1797000000000,
              "preferences": {
                "onboardingCompleted": true,
                "billingCycleStartDay": 5,
                "alertsEnabled": true,
                "warningThresholdPercent": 80,
                "monitoredPackages": ["com.nu.production"]
              },
              "incomeSources": [],
              "categories": [
                {"id": 1, "name": "Custos Fixos", "percentage": 50, "type": "EXPENSE", "iconKey": "home", "displayOrder": 0},
                {"id": 2, "name": "Liberdade Financeira", "percentage": 50, "type": "GOAL", "iconKey": "trending_up", "displayOrder": 1}
              ],
              "subcategories": [],
              "keywordRules": [],
              "transactions": []
            }
        """.trimIndent()

        val result = BackupManager.decodeAndValidateSnapshot(legacyV010Json)
        assertTrue(result.isSuccess)

        val prefs = result.getOrThrow().preferences
        assertEquals("", prefs.userName)
        assertEquals(BudgetPreferences.AVATAR_BADGE_INITIALS, prefs.userAvatarBadge)
        assertEquals(false, prefs.hideValues)
        assertEquals(false, prefs.biometricLockEnabled)
        assertEquals(0, prefs.lockTimeoutSeconds)
        assertEquals(false, prefs.blockScreenshots)
        assertEquals("BRL", prefs.currencyCode)
        assertEquals(BillingCycleMode.FIXED_DAY.name, prefs.billingCycleMode)
        assertEquals(5, prefs.billingCycleBusinessDay)
    }

    @Test
    fun `decodifica backup v0_2_0 sem colorHex e splitGroupId mantendo null por padrao`() {
        val v020Json = """
            {
              "schemaVersion": 1,
              "exportedAt": 1797000000000,
              "preferences": {
                "onboardingCompleted": true,
                "billingCycleStartDay": 1,
                "alertsEnabled": true,
                "warningThresholdPercent": 80,
                "monitoredPackages": ["com.nu.production"],
                "userName": "Guilherme",
                "userAvatarBadge": "initials",
                "hideValues": true,
                "biometricLockEnabled": true,
                "lockTimeoutSeconds": 60,
                "blockScreenshots": false
              },
              "incomeSources": [],
              "categories": [
                {"id": 1, "name": "Essenciais", "percentage": 70, "type": "EXPENSE", "iconKey": "home", "displayOrder": 0},
                {"id": 2, "name": "Reserva", "percentage": 30, "type": "GOAL", "iconKey": "savings", "displayOrder": 1}
              ],
              "subcategories": [],
              "keywordRules": [],
              "transactions": [
                {
                  "id": 99,
                  "amountCents": 8500,
                  "merchantName": "Mercado Central",
                  "categoryId": 1,
                  "status": "CONFIRMED",
                  "origin": "MANUAL",
                  "timestamp": 1797000000000
                }
              ]
            }
        """.trimIndent()

        val result = BackupManager.decodeAndValidateSnapshot(v020Json)
        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertEquals(null, snapshot.categories.first().colorHex)
        assertEquals(null, snapshot.transactions.first().splitGroupId)
        assertEquals(null, snapshot.transactions.first().installmentGroupId)
        assertEquals(emptyList<BackupRecurringExpenseDto>(), snapshot.recurringExpenses)
        assertEquals(emptyList<String>(), snapshot.preferences.customMonitoredPackages)
        assertEquals(false, snapshot.preferences.diagnosticsCaptureEnabled)
        assertEquals(true, snapshot.preferences.hideValues)
        assertEquals(60, snapshot.preferences.lockTimeoutSeconds)
        assertEquals("BRL", snapshot.preferences.currencyCode)
        assertEquals(BillingCycleMode.FIXED_DAY.name, snapshot.preferences.billingCycleMode)
    }

    @Test
    fun `decodifica backup v0_3_0 com schemaVersion 2 mantendo compatibilidade na v0_4_0`() {
        val v030Json = """
            {
              "schemaVersion": 2,
              "exportedAt": 1797000000000,
              "preferences": {
                "onboardingCompleted": true,
                "billingCycleStartDay": 5,
                "alertsEnabled": true,
                "warningThresholdPercent": 80,
                "monitoredPackages": ["com.nu.production"]
              },
              "incomeSources": [],
              "categories": [
                {"id": 1, "name": "Custos Fixos", "percentage": 50, "type": "EXPENSE", "iconKey": "home", "displayOrder": 0, "colorHex": "#4DD0E1"},
                {"id": 2, "name": "Liberdade Financeira", "percentage": 50, "type": "GOAL", "iconKey": "trending_up", "displayOrder": 1}
              ],
              "subcategories": [],
              "keywordRules": [],
              "transactions": []
            }
        """.trimIndent()

        val result = BackupManager.decodeAndValidateSnapshot(v030Json)
        assertTrue(result.isSuccess)
        val decoded = result.getOrThrow()
        assertEquals(2, decoded.schemaVersion)
        assertEquals(emptyList<BackupRecurringExpenseDto>(), decoded.recurringExpenses)
        assertEquals(emptyList<String>(), decoded.preferences.customMonitoredPackages)
        assertEquals("BRL", decoded.preferences.currencyCode)
        assertEquals(BillingCycleMode.FIXED_DAY.name, decoded.preferences.billingCycleMode)
        assertEquals(5, decoded.preferences.billingCycleBusinessDay)
    }

    @Test
    fun `rejeita JSON invalido, schemaVersion incompativel e soma diferente de 100 por cento`() {
        assertTrue(BackupManager.decodeAndValidateSnapshot("").isFailure)
        assertTrue(BackupManager.decodeAndValidateSnapshot("{invalid_json").isFailure)

        val wrongSchema = BackupManager.encodeSnapshot(sampleSnapshot(schemaVersion = 99))
        assertTrue(BackupManager.decodeAndValidateSnapshot(wrongSchema).isFailure)

        val invalidSum = BackupManager.encodeSnapshot(
            sampleSnapshot(categoryPercentages = listOf(10, 10, 30, 40))
        )
        assertTrue(BackupManager.decodeAndValidateSnapshot(invalidSum).isFailure)
    }

    @Test
    fun `formatTransactionsCsv gera BOM UTF-8, cabecalho dinamico por moeda, separador ponto-e-virgula e escape correto`() {
        val categories = listOf(
            CategoryEntity(1L, "Custos Fixos", 9, CategoryType.EXPENSE, "home", 0)
        )
        val subcategories = listOf(
            SubcategoryEntity(10L, 1L, "Mantimentos Básicos", 0)
        )
        val timestamp = LocalDateTime.of(2026, 12, 4, 18, 30)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

        val transactions = listOf(
            TransactionEntity(
                id = 1L,
                amountCents = 4290L,
                merchantName = "Padaria \"Central\"; Matriz",
                categoryId = 1L,
                subcategoryId = 10L,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.MANUAL,
                timestamp = timestamp,
                notes = "Pão; café"
            )
        )

        val csvBrl = BackupManager.formatTransactionsCsv(
            transactions = transactions,
            categories = categories,
            subcategories = subcategories,
            zoneId = ZoneOffset.UTC
        )

        assertTrue(csvBrl.startsWith("\uFEFF"))
        val brlLines = csvBrl.removePrefix("\uFEFF").lines()
        assertEquals(2, brlLines.size)
        assertEquals(
            "Data;Estabelecimento;Categoria;Subcategoria;Origem;Valor (BRL);Observacoes",
            brlLines[0]
        )
        assertEquals(
            "04/12/2026 18:30;\"Padaria \"\"Central\"\"; Matriz\";Custos Fixos;Mantimentos Básicos;Manual;R\$ 42,90;\"Pão; café\"",
            brlLines[1]
        )

        val csvUsd = BackupManager.formatTransactionsCsv(
            transactions = transactions,
            categories = categories,
            subcategories = subcategories,
            zoneId = ZoneOffset.UTC,
            currency = SupportedCurrency.USD
        )
        val usdLines = csvUsd.removePrefix("\uFEFF").lines()
        assertEquals(
            "Data;Estabelecimento;Categoria;Subcategoria;Origem;Valor (USD);Observacoes",
            usdLines[0]
        )
        assertEquals(
            "04/12/2026 18:30;\"Padaria \"\"Central\"\"; Matriz\";Custos Fixos;Mantimentos Básicos;Manual;\$ 42.90;\"Pão; café\"",
            usdLines[1]
        )
    }

    @Test
    fun `formatTransactionsCsv generates comma delimited ISO dates and English labels for EN locale`() {
        val timestamp = LocalDateTime.of(2026, 12, 4, 18, 30)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

        val transactions = listOf(
            TransactionEntity(
                id = 2L,
                amountCents = 1850L,
                merchantName = "Corner Bakery, \"Main\"",
                categoryId = null,
                subcategoryId = null,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.NOTIFICATION,
                timestamp = timestamp,
                notes = "Coffee, toast"
            )
        )

        val csvEn = BackupManager.formatTransactionsCsv(
            transactions = transactions,
            categories = emptyList(),
            subcategories = emptyList(),
            zoneId = ZoneOffset.UTC,
            currency = SupportedCurrency.USD,
            locale = Locale.ENGLISH
        )

        assertTrue(csvEn.startsWith("\uFEFF"))
        val lines = csvEn.removePrefix("\uFEFF").lines()
        assertEquals(2, lines.size)
        assertEquals(
            "Date,Merchant,Category,Subcategory,Origin,Amount (USD),Notes",
            lines[0]
        )
        assertEquals(
            "2026-12-04 18:30,\"Corner Bakery, \"\"Main\"\"\",Uncategorized,,Notification,\$ 18.50,\"Coffee, toast\"",
            lines[1]
        )
    }

    @Test
    fun `resolvePlainSnapshotJson trata automaticamente backups abertos antigos e backups criptografados`() {
        val plainSnapshotJson = BackupManager.encodeSnapshot(sampleSnapshot(schemaVersion = 2))

        // Backup aberto v0.3.0 sem senha funciona diretamente
        val openResolved = BackupManager.resolvePlainSnapshotJson(plainSnapshotJson, password = null)
        assertTrue(openResolved.isSuccess)
        assertTrue(BackupManager.decodeAndValidateSnapshot(openResolved.getOrThrow()).isSuccess)

        // Backup criptografado exige senha e restaura o JSON original com sucesso
        val encrypted = BackupCrypto.encrypt(plainSnapshotJson, "Meraki@2026".toCharArray())
        val missingPassword = BackupManager.resolvePlainSnapshotJson(encrypted, password = null)
        assertTrue(missingPassword.isFailure)

        val wrongPassword = BackupManager.resolvePlainSnapshotJson(encrypted, "errada".toCharArray())
        assertTrue(wrongPassword.isFailure)

        val decrypted = BackupManager.resolvePlainSnapshotJson(encrypted, "Meraki@2026".toCharArray())
        assertTrue(decrypted.isSuccess)
        val decoded = BackupManager.decodeAndValidateSnapshot(decrypted.getOrThrow())
        assertTrue(decoded.isSuccess)
        assertEquals(sampleSnapshot(schemaVersion = 2), decoded.getOrThrow())
    }
}
