package com.meraki.financas.data.backup

import androidx.room.withTransaction
import com.meraki.financas.data.local.AppDatabase
import com.meraki.financas.data.local.dao.BudgetAlertLogDao
import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.IncomeSourceDao
import com.meraki.financas.data.local.dao.KeywordRuleDao
import com.meraki.financas.data.local.dao.RecurringExpenseDao
import com.meraki.financas.data.local.dao.TransactionDao
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class BackupManager(
    private val database: AppDatabase,
    private val incomeSourceDao: IncomeSourceDao,
    private val categoryDao: CategoryDao,
    private val keywordRuleDao: KeywordRuleDao,
    private val transactionDao: TransactionDao,
    private val budgetAlertLogDao: BudgetAlertLogDao,
    private val recurringExpenseDao: RecurringExpenseDao,
    private val budgetPreferences: BudgetPreferences,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    suspend fun exportToJson(): String {
        val settings = budgetPreferences.getSnapshot()
        val incomeSources = incomeSourceDao.getAllSourcesSnapshot()
        val categories = categoryDao.getAllCategories()
        val subcategories = categoryDao.getAllSubcategories()
        val keywordRules = keywordRuleDao.getAll()
        val transactions = transactionDao.getAllSnapshot()
        val recurringExpenses = recurringExpenseDao.getAllSnapshot()

        val snapshot = MerakiBackupSnapshot(
            schemaVersion = MerakiBackupSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            preferences = BackupPreferencesDto(
                onboardingCompleted = settings.onboardingCompleted,
                billingCycleStartDay = settings.billingCycleStartDay,
                alertsEnabled = settings.alertsEnabled,
                warningThresholdPercent = settings.warningThresholdPercent,
                monitoredPackages = settings.monitoredPackages.sorted(),
                userName = settings.userName,
                userAvatarBadge = settings.userAvatarBadge,
                hideValues = settings.hideValues,
                biometricLockEnabled = settings.biometricLockEnabled,
                lockTimeoutSeconds = settings.lockTimeoutSeconds,
                blockScreenshots = settings.blockScreenshots,
                customMonitoredPackages = settings.customMonitoredPackages.sorted(),
                diagnosticsCaptureEnabled = settings.diagnosticsCaptureEnabled,
                currencyCode = settings.currency.code,
                billingCycleMode = settings.billingCycleMode.name,
                billingCycleBusinessDay = settings.billingCycleBusinessDay
            ),
            incomeSources = incomeSources.map {
                BackupIncomeSourceDto(
                    id = it.id,
                    name = it.name,
                    amountCents = it.amountCents,
                    isActive = it.isActive,
                    createdAt = it.createdAt
                )
            },
            categories = categories.map {
                BackupCategoryDto(
                    id = it.id,
                    name = it.name,
                    percentage = it.percentage,
                    type = it.type.name,
                    iconKey = it.iconKey,
                    displayOrder = it.displayOrder,
                    colorHex = it.colorHex
                )
            },
            subcategories = subcategories.map {
                BackupSubcategoryDto(
                    id = it.id,
                    categoryId = it.categoryId,
                    name = it.name,
                    displayOrder = it.displayOrder
                )
            },
            keywordRules = keywordRules.map {
                BackupKeywordRuleDto(
                    id = it.id,
                    keyword = it.keyword,
                    categoryId = it.categoryId,
                    subcategoryId = it.subcategoryId,
                    matchCount = it.matchCount,
                    createdAt = it.createdAt
                )
            },
            transactions = transactions.map {
                BackupTransactionDto(
                    id = it.id,
                    amountCents = it.amountCents,
                    merchantName = it.merchantName,
                    rawNotificationText = it.rawNotificationText,
                    sourcePackage = it.sourcePackage,
                    categoryId = it.categoryId,
                    subcategoryId = it.subcategoryId,
                    status = it.status.name,
                    origin = it.origin.name,
                    timestamp = it.timestamp,
                    dedupHash = it.dedupHash,
                    notes = it.notes,
                    splitGroupId = it.splitGroupId,
                    installmentGroupId = it.installmentGroupId,
                    installmentNumber = it.installmentNumber,
                    installmentTotal = it.installmentTotal,
                    recurringExpenseId = it.recurringExpenseId,
                    recurringCycleKey = it.recurringCycleKey
                )
            },
            recurringExpenses = recurringExpenses.map {
                BackupRecurringExpenseDto(
                    id = it.id,
                    name = it.name,
                    amountCents = it.amountCents,
                    categoryId = it.categoryId,
                    subcategoryId = it.subcategoryId,
                    dayOfMonth = it.dayOfMonth,
                    notes = it.notes,
                    isActive = it.isActive,
                    createdAt = it.createdAt
                )
            }
        )

        return encodeSnapshot(snapshot)
    }

    suspend fun exportEncryptedJson(password: CharArray): String {
        val plainJson = exportToJson()
        return BackupCrypto.encrypt(plainJson, password)
    }

    suspend fun restoreAuto(
        rawContent: String,
        password: CharArray? = null
    ): Result<BackupRestoreSummary> {
        val plainJson = resolvePlainSnapshotJson(rawContent, password).getOrElse { error ->
            return Result.failure(error)
        }
        return restoreFromJson(plainJson)
    }

    suspend fun restoreFromJson(jsonString: String): Result<BackupRestoreSummary> {
        val snapshot = decodeAndValidateSnapshot(jsonString).getOrElse { error ->
            return Result.failure(error)
        }

        val categoryIds = snapshot.categories.map { it.id }.toSet()
        val subcategoryIds = snapshot.subcategories.map { it.id }.toSet()

        val categoryEntities = snapshot.categories.map { dto ->
            val type = runCatching { CategoryType.valueOf(dto.type) }
                .getOrElse { return Result.failure(it) }
            CategoryEntity(
                id = dto.id,
                name = dto.name.trim(),
                percentage = dto.percentage,
                type = type,
                iconKey = dto.iconKey,
                displayOrder = dto.displayOrder,
                colorHex = dto.colorHex?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        val subcategoryEntities = snapshot.subcategories
            .filter { it.categoryId in categoryIds }
            .map { dto ->
                SubcategoryEntity(
                    id = dto.id,
                    categoryId = dto.categoryId,
                    name = dto.name.trim(),
                    displayOrder = dto.displayOrder
                )
            }

        val incomeEntities = snapshot.incomeSources.map { dto ->
            IncomeSourceEntity(
                id = dto.id,
                name = dto.name.trim(),
                amountCents = dto.amountCents.coerceAtLeast(0L),
                isActive = dto.isActive,
                createdAt = dto.createdAt
            )
        }

        val keywordEntities = snapshot.keywordRules
            .mapNotNull { dto ->
                val normalized = TextNormalizer.normalize(dto.keyword)
                if (normalized.isEmpty() || dto.categoryId !in categoryIds) return@mapNotNull null
                KeywordRuleEntity(
                    id = dto.id,
                    keyword = normalized,
                    categoryId = dto.categoryId,
                    subcategoryId = dto.subcategoryId?.takeIf { it in subcategoryIds },
                    matchCount = dto.matchCount.coerceAtLeast(0),
                    createdAt = dto.createdAt
                )
            }
            .distinctBy { it.keyword }

        val transactionEntities = snapshot.transactions.map { dto ->
            val status = runCatching { TransactionStatus.valueOf(dto.status) }
                .getOrElse { return Result.failure(it) }
            val origin = runCatching { TransactionOrigin.valueOf(dto.origin) }
                .getOrElse { return Result.failure(it) }
            TransactionEntity(
                id = dto.id,
                amountCents = dto.amountCents,
                merchantName = dto.merchantName,
                rawNotificationText = dto.rawNotificationText,
                sourcePackage = dto.sourcePackage,
                categoryId = dto.categoryId?.takeIf { it in categoryIds },
                subcategoryId = dto.subcategoryId?.takeIf { it in subcategoryIds },
                status = status,
                origin = origin,
                timestamp = dto.timestamp,
                dedupHash = dto.dedupHash,
                notes = dto.notes,
                splitGroupId = dto.splitGroupId?.trim()?.takeIf { it.isNotEmpty() },
                installmentGroupId = dto.installmentGroupId?.trim()?.takeIf { it.isNotEmpty() },
                installmentNumber = dto.installmentNumber,
                installmentTotal = dto.installmentTotal,
                recurringExpenseId = dto.recurringExpenseId,
                recurringCycleKey = dto.recurringCycleKey?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        val recurringEntities = snapshot.recurringExpenses.mapNotNull { dto ->
            val cleanName = dto.name.trim()
            if (cleanName.isEmpty() || dto.amountCents <= 0L || dto.categoryId !in categoryIds) {
                return@mapNotNull null
            }
            RecurringExpenseEntity(
                id = dto.id,
                name = cleanName,
                amountCents = dto.amountCents,
                categoryId = dto.categoryId,
                subcategoryId = dto.subcategoryId?.takeIf { it in subcategoryIds },
                dayOfMonth = dto.dayOfMonth.coerceIn(1, 31),
                notes = dto.notes?.trim()?.takeIf { it.isNotEmpty() },
                isActive = dto.isActive,
                createdAt = dto.createdAt
            )
        }

        return runCatching {
            database.withTransaction {
                // Limpa em ordem inversa de dependências de Foreign Key
                budgetAlertLogDao.deleteAll()
                transactionDao.deleteAll()
                keywordRuleDao.deleteAll()
                recurringExpenseDao.deleteAll()
                categoryDao.deleteAllSubcategories()
                categoryDao.deleteAllCategories()
                incomeSourceDao.deleteAll()

                // Reinsere preservando os IDs originais
                categoryDao.insertCategories(categoryEntities)
                if (subcategoryEntities.isNotEmpty()) {
                    categoryDao.insertSubcategories(subcategoryEntities)
                }
                if (incomeEntities.isNotEmpty()) {
                    incomeSourceDao.insertAll(incomeEntities)
                }
                if (recurringEntities.isNotEmpty()) {
                    recurringExpenseDao.insertAll(recurringEntities)
                }
                if (keywordEntities.isNotEmpty()) {
                    keywordRuleDao.insertAll(keywordEntities)
                }
                if (transactionEntities.isNotEmpty()) {
                    transactionDao.insertAll(transactionEntities)
                }
            }

            budgetPreferences.setBillingCycleConfig(
                mode = BillingCycleMode.fromName(snapshot.preferences.billingCycleMode),
                startDay = snapshot.preferences.billingCycleStartDay.coerceIn(1, 28),
                businessDay = snapshot.preferences.billingCycleBusinessDay.coerceIn(
                    BudgetPreferences.MIN_BUSINESS_DAY,
                    BudgetPreferences.MAX_BUSINESS_DAY
                )
            )
            budgetPreferences.setCurrencyCode(snapshot.preferences.currencyCode)
            budgetPreferences.setAlertsEnabled(snapshot.preferences.alertsEnabled)
            budgetPreferences.setWarningThresholdPercent(snapshot.preferences.warningThresholdPercent.coerceIn(1, 99))
            budgetPreferences.setMonitoredPackages(snapshot.preferences.monitoredPackages.toSet())
            budgetPreferences.setCustomMonitoredPackages(snapshot.preferences.customMonitoredPackages.toSet())
            budgetPreferences.setDiagnosticsCaptureEnabled(snapshot.preferences.diagnosticsCaptureEnabled)
            budgetPreferences.setUserName(snapshot.preferences.userName)
            budgetPreferences.setUserAvatarBadge(snapshot.preferences.userAvatarBadge)
            budgetPreferences.setHideValues(snapshot.preferences.hideValues)
            budgetPreferences.setBiometricLockEnabled(snapshot.preferences.biometricLockEnabled)
            budgetPreferences.setLockTimeoutSeconds(snapshot.preferences.lockTimeoutSeconds)
            budgetPreferences.setBlockScreenshots(snapshot.preferences.blockScreenshots)
            budgetPreferences.setOnboardingCompleted(true)

            BackupRestoreSummary(
                categoriesCount = categoryEntities.size,
                incomeSourcesCount = incomeEntities.size,
                keywordRulesCount = keywordEntities.size,
                transactionsCount = transactionEntities.size,
                recurringExpensesCount = recurringEntities.size
            )
        }
    }

    suspend fun exportMonthlyCsv(
        referenceDate: LocalDate = LocalDate.now(),
        locale: Locale = localeProvider()
    ): String {
        val settings = budgetPreferences.getSnapshot()
        val zoneId = zoneIdProvider()
        val period = BillingCycleCalculator.calculate(
            referenceDate = referenceDate,
            billingCycleStartDay = settings.billingCycleStartDay,
            zoneId = zoneId,
            mode = settings.billingCycleMode,
            businessDay = settings.billingCycleBusinessDay,
            locale = locale
        )
        val transactions = transactionDao.getConfirmedInPeriod(
            startMillis = period.startMillis,
            endMillis = period.endMillis
        )
        val categories = categoryDao.getAllCategories()
        val subcategories = categoryDao.getAllSubcategories()

        return formatTransactionsCsv(
            transactions = transactions,
            categories = categories,
            subcategories = subcategories,
            zoneId = zoneId,
            currency = settings.currency,
            locale = locale
        )
    }

    companion object {
        private const val UTF8_BOM = "\uFEFF"

        fun csvHeader(
            currency: SupportedCurrency = SupportedCurrency.BRL,
            locale: Locale = Locale.forLanguageTag("pt-BR")
        ): String = if (AppLanguage.isPortuguese(locale)) {
            "Data;Estabelecimento;Categoria;Subcategoria;Origem;Valor (${currency.code});Observacoes"
        } else {
            "Date,Merchant,Category,Subcategory,Origin,Amount (${currency.code}),Notes"
        }

        private val backupJson = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        fun encodeSnapshot(snapshot: MerakiBackupSnapshot): String =
            backupJson.encodeToString(snapshot)

        fun resolvePlainSnapshotJson(
            rawContent: String,
            password: CharArray? = null
        ): Result<String> {
            if (rawContent.isBlank()) {
                return Result.failure(IllegalArgumentException("Arquivo de backup vazio."))
            }
            if (!BackupCrypto.isEncryptedBackup(rawContent)) {
                return Result.success(rawContent)
            }
            if (password == null || password.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Este backup está criptografado. Informe a senha para restaurar.")
                )
            }
            return BackupCrypto.decrypt(rawContent, password)
        }

        fun decodeAndValidateSnapshot(jsonString: String): Result<MerakiBackupSnapshot> {
            if (jsonString.isBlank()) {
                return Result.failure(IllegalArgumentException("Arquivo de backup vazio."))
            }

            val snapshot = runCatching {
                backupJson.decodeFromString<MerakiBackupSnapshot>(jsonString)
            }.getOrElse { error ->
                return Result.failure(
                    IllegalArgumentException("Formato JSON de backup inválido: ${error.message}")
                )
            }

            if (snapshot.schemaVersion !in MerakiBackupSnapshot.SUPPORTED_SCHEMA_VERSIONS) {
                return Result.failure(
                    IllegalArgumentException("Versão de backup não suportada: v${snapshot.schemaVersion}.")
                )
            }

            if (snapshot.categories.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("O backup precisa conter ao menos uma categoria.")
                )
            }

            if (snapshot.categories.any { it.percentage !in 0..100 }) {
                return Result.failure(
                    IllegalArgumentException("O backup contém porcentagens de categoria inválidas.")
                )
            }

            val totalPercentage = snapshot.categories.sumOf { it.percentage }
            if (totalPercentage != 100) {
                return Result.failure(
                    IllegalArgumentException("As categorias do backup devem somar 100% (atual: $totalPercentage%).")
                )
            }

            snapshot.categories.forEach { category ->
                runCatching { CategoryType.valueOf(category.type) }.getOrElse {
                    return Result.failure(
                        IllegalArgumentException("Tipo de categoria inválido: ${category.type}")
                    )
                }
            }

            snapshot.transactions.forEach { tx ->
                runCatching { TransactionStatus.valueOf(tx.status) }.getOrElse {
                    return Result.failure(
                        IllegalArgumentException("Status de transação inválido: ${tx.status}")
                    )
                }
                runCatching { TransactionOrigin.valueOf(tx.origin) }.getOrElse {
                    return Result.failure(
                        IllegalArgumentException("Origem de transação inválida: ${tx.origin}")
                    )
                }
            }

            return Result.success(snapshot)
        }

        fun formatTransactionsCsv(
            transactions: List<TransactionEntity>,
            categories: List<CategoryEntity>,
            subcategories: List<SubcategoryEntity>,
            zoneId: ZoneId = ZoneId.systemDefault(),
            currency: SupportedCurrency = SupportedCurrency.BRL,
            locale: Locale = Locale.forLanguageTag("pt-BR")
        ): String {
            val isPt = AppLanguage.isPortuguese(locale)
            val delimiter = if (isPt) ';' else ','
            val categoryMap = categories.associateBy { it.id }
            val subcategoryMap = subcategories.associateBy { it.id }

            return buildString {
                append(UTF8_BOM)
                append(csvHeader(currency, locale))
                transactions.forEach { tx ->
                    append('\n')
                    val dateTime = Instant.ofEpochMilli(tx.timestamp).atZone(zoneId)
                    val formattedDate = if (isPt) {
                        "%02d/%02d/%04d %02d:%02d".format(
                            Locale.US,
                            dateTime.dayOfMonth,
                            dateTime.monthValue,
                            dateTime.year,
                            dateTime.hour,
                            dateTime.minute
                        )
                    } else {
                        "%04d-%02d-%02d %02d:%02d".format(
                            Locale.US,
                            dateTime.year,
                            dateTime.monthValue,
                            dateTime.dayOfMonth,
                            dateTime.hour,
                            dateTime.minute
                        )
                    }
                    val categoryName = tx.categoryId?.let { categoryMap[it]?.name }
                        ?: if (isPt) "Sem categoria" else "Uncategorized"
                    val subcategoryName = tx.subcategoryId?.let { subcategoryMap[it]?.name } ?: ""
                    val originLabel = when (tx.origin) {
                        TransactionOrigin.NOTIFICATION -> if (isPt) "Notificação" else "Notification"
                        TransactionOrigin.MANUAL -> "Manual"
                    }
                    val formattedAmount = CurrencyFormatter.formatCents(tx.amountCents, currency)
                    val notes = tx.notes.orEmpty()

                    val columns = listOf(
                        formattedDate,
                        tx.merchantName,
                        categoryName,
                        subcategoryName,
                        originLabel,
                        formattedAmount,
                        notes
                    ).map { escapeCsvField(it, delimiter) }

                    append(columns.joinToString(delimiter.toString()))
                }
            }
        }

        private fun escapeCsvField(value: String, delimiter: Char): String {
            val needsQuotes = value.contains(delimiter) ||
                value.contains('"') ||
                value.contains('\n') ||
                value.contains('\r')
            if (!needsQuotes) return value
            val escaped = value.replace("\"", "\"\"")
            return "\"$escaped\""
        }
    }
}
