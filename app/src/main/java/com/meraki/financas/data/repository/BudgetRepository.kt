package com.meraki.financas.data.repository

import androidx.room.withTransaction
import com.meraki.financas.data.local.AppDatabase
import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.IncomeSourceDao
import com.meraki.financas.data.local.dao.TransactionDao
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetTemplate
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BudgetRebalancer
import kotlinx.coroutines.flow.Flow

class BudgetRepository(
    private val database: AppDatabase,
    private val incomeSourceDao: IncomeSourceDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val preferences: BudgetPreferences
) {
    // --- Renda Mensal ---

    fun observeActiveIncomeSources(): Flow<List<IncomeSourceEntity>> =
        incomeSourceDao.observeActiveSources()

    fun observeAllIncomeSources(): Flow<List<IncomeSourceEntity>> =
        incomeSourceDao.observeAllSources()

    fun observeTotalActiveIncomeCents(): Flow<Long> =
        incomeSourceDao.observeTotalActiveIncomeCents()

    suspend fun getTotalActiveIncomeCents(): Long =
        incomeSourceDao.getTotalActiveIncomeCents()

    suspend fun addIncomeSource(name: String, amountCents: Long, isActive: Boolean = true): Long {
        require(name.isNotBlank()) { "O nome da fonte de renda não pode ser vazio." }
        require(amountCents >= 0L) { "O valor da fonte de renda não pode ser negativo." }
        return incomeSourceDao.insert(
            IncomeSourceEntity(
                name = name.trim(),
                amountCents = amountCents,
                isActive = isActive
            )
        )
    }

    suspend fun updateIncomeSource(source: IncomeSourceEntity) {
        require(source.name.isNotBlank()) { "O nome da fonte de renda não pode ser vazio." }
        require(source.amountCents >= 0L) { "O valor da fonte de renda não pode ser negativo." }
        incomeSourceDao.update(source.copy(name = source.name.trim()))
    }

    suspend fun deleteIncomeSource(id: Long) {
        incomeSourceDao.deleteById(id)
    }

    // --- Categorias e Subcategorias ---

    fun observeCategories(): Flow<List<CategoryEntity>> =
        categoryDao.observeCategories()

    fun observeCategoriesWithSubcategories(): Flow<List<CategoryWithSubcategories>> =
        categoryDao.observeCategoriesWithSubcategories()

    suspend fun getAllCategories(): List<CategoryEntity> =
        categoryDao.getAllCategories()

    suspend fun getCategoryById(id: Long): CategoryEntity? =
        categoryDao.getById(id)

    suspend fun countTransactionsForCategory(categoryId: Long): Int =
        transactionDao.countByCategoryId(categoryId)

    suspend fun addCategory(
        name: String,
        percentage: Int,
        type: CategoryType,
        iconKey: String,
        displayOrder: Int,
        colorHex: String? = null
    ): Long {
        require(name.isNotBlank()) { "O nome da categoria não pode ser vazio." }
        require(percentage in 0..100) { "O percentual deve estar entre 0 e 100." }
        return categoryDao.insertCategory(
            CategoryEntity(
                name = name.trim(),
                percentage = percentage,
                type = type,
                iconKey = iconKey,
                displayOrder = displayOrder,
                colorHex = colorHex?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        require(category.name.isNotBlank()) { "O nome da categoria não pode ser vazio." }
        require(category.percentage in 0..100) { "O percentual deve estar entre 0 e 100." }
        categoryDao.updateCategory(
            category.copy(
                name = category.name.trim(),
                colorHex = category.colorHex?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    /**
     * Cria uma nova categoria com subitens iniciais e rebalanceia automaticamente as demais para manter 100%.
     */
    suspend fun createCategoryWithSubcategories(
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String?,
        initialPercentage: Int,
        initialSubcategories: List<String> = listOf("Outros")
    ): Result<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome da categoria não pode ser vazio."))
        }
        if (initialPercentage !in 0..100) {
            return Result.failure(IllegalArgumentException("O percentual deve estar entre 0% e 100%."))
        }

        return runCatching {
            database.withTransaction {
                val existingCategories = categoryDao.getAllCategories()
                val nextOrder = (existingCategories.maxOfOrNull { it.displayOrder } ?: -1) + 1
                val newCategoryId = categoryDao.insertCategory(
                    CategoryEntity(
                        name = cleanName,
                        percentage = initialPercentage,
                        type = type,
                        iconKey = iconKey.ifBlank { "category" },
                        displayOrder = nextOrder,
                        colorHex = colorHex?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )

                val existingMap = existingCategories.associate { it.id to it.percentage }
                val rebalanced = BudgetRebalancer.rebalanceAfterAdd(
                    existing = existingMap,
                    newCategoryId = newCategoryId,
                    desiredNewPercent = initialPercentage
                )
                categoryDao.updatePercentagesAtomically(rebalanced)

                val cleanSubcategories = initialSubcategories
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .ifEmpty { listOf("Outros") }

                cleanSubcategories.forEachIndexed { index, subName ->
                    categoryDao.insertSubcategory(
                        SubcategoryEntity(
                            categoryId = newCategoryId,
                            name = subName,
                            displayOrder = index
                        )
                    )
                }

                newCategoryId
            }
        }
    }

    /**
     * Atualiza metadados visuais e de regra da categoria sem alterar seu percentual atual.
     */
    suspend fun updateCategoryMetadata(
        categoryId: Long,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String?
    ): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome da categoria não pode ser vazio."))
        }
        return runCatching {
            val existing = categoryDao.getById(categoryId)
                ?: throw IllegalArgumentException("Categoria não encontrada.")
            categoryDao.updateCategory(
                existing.copy(
                    name = cleanName,
                    type = type,
                    iconKey = iconKey.ifBlank { "category" },
                    colorHex = colorHex?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
        }
    }

    /**
     * Move uma categoria para cima ou para baixo e normaliza `displayOrder` sequencialmente.
     */
    suspend fun moveCategory(categoryId: Long, moveUp: Boolean): Result<Unit> = runCatching {
        database.withTransaction {
            val ordered = categoryDao.getAllCategories().toMutableList()
            val index = ordered.indexOfFirst { it.id == categoryId }
            if (index == -1) return@withTransaction
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (targetIndex !in ordered.indices) return@withTransaction

            val moved = ordered.removeAt(index)
            ordered.add(targetIndex, moved)

            val updatedOrders = ordered.mapIndexed { order, category ->
                category.id to order
            }.toMap()
            categoryDao.updateCategoryOrdersAtomically(updatedOrders)
        }
    }

    /**
     * Exclui uma categoria, reatribui lançamentos vinculados se necessário e fecha 100% nas restantes.
     */
    suspend fun deleteCategory(
        categoryId: Long,
        reassignToCategoryId: Long? = null
    ): Result<Unit> = runCatching {
        database.withTransaction {
            val categories = categoryDao.getAllCategories()
            if (categories.size <= 1) {
                throw IllegalStateException("É necessário manter ao menos uma categoria ativa.")
            }
            if (categories.none { it.id == categoryId }) {
                throw IllegalArgumentException("Categoria não encontrada.")
            }

            val remaining = categories.filterNot { it.id == categoryId }
            val linkedCount = transactionDao.countByCategoryId(categoryId)
            val effectiveTargetId = if (linkedCount > 0) {
                val targetId = reassignToCategoryId?.takeIf { candidate ->
                    remaining.any { it.id == candidate }
                } ?: throw IllegalArgumentException(
                    "Selecione uma categoria de destino para os $linkedCount lançamento(s) vinculado(s)."
                )
                transactionDao.reassignCategory(fromCategoryId = categoryId, toCategoryId = targetId)
                targetId
            } else {
                reassignToCategoryId?.takeIf { candidate -> remaining.any { it.id == candidate } }
            }

            val rebalanced = BudgetRebalancer.rebalanceAfterDelete(
                existing = categories.associate { it.id to it.percentage },
                deletedCategoryId = categoryId,
                absorbIntoCategoryId = effectiveTargetId
            )

            categoryDao.deleteCategoryById(categoryId)
            categoryDao.updatePercentagesAtomically(rebalanced)

            val normalizedOrders = remaining.mapIndexed { order, category ->
                category.id to order
            }.toMap()
            categoryDao.updateCategoryOrdersAtomically(normalizedOrders)
        }
    }

    suspend fun addSubcategory(categoryId: Long, name: String, displayOrder: Int? = null): Long {
        require(name.isNotBlank()) { "O nome do subitem não pode ser vazio." }
        val resolvedOrder = displayOrder ?: (
            categoryDao.getSubcategoriesForCategory(categoryId).maxOfOrNull { it.displayOrder } ?: -1
            ) + 1
        return categoryDao.insertSubcategory(
            SubcategoryEntity(
                categoryId = categoryId,
                name = name.trim(),
                displayOrder = resolvedOrder
            )
        )
    }

    suspend fun renameSubcategory(subcategoryId: Long, newName: String): Result<Unit> {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome do subitem não pode ser vazio."))
        }
        return runCatching {
            categoryDao.renameSubcategory(subcategoryId = subcategoryId, name = cleanName)
        }
    }

    suspend fun deleteSubcategory(id: Long) {
        categoryDao.deleteSubcategoryById(id)
    }

    /**
     * Substitui as categorias iniciais por um [BudgetTemplate] durante a configuração inicial.
     */
    suspend fun applyBudgetTemplate(
        template: BudgetTemplate,
        percentageOverrides: List<Int>? = null
    ): Result<Unit> = runCatching {
        val effectivePercentages = percentageOverrides ?: template.categories.map { it.percentage }
        require(effectivePercentages.size == template.categories.size) {
            "Quantidade de percentuais incompatível com o modelo selecionado."
        }
        require(effectivePercentages.all { it in 0..100 } && effectivePercentages.sum() == 100) {
            "Os percentuais do modelo devem somar exatamente 100%."
        }

        database.withTransaction {
            categoryDao.deleteAllSubcategories()
            categoryDao.deleteAllCategories()

            template.categories.forEachIndexed { index, templateCategory ->
                val categoryId = categoryDao.insertCategory(
                    CategoryEntity(
                        name = templateCategory.name,
                        percentage = effectivePercentages[index],
                        type = templateCategory.type,
                        iconKey = templateCategory.iconKey,
                        displayOrder = index,
                        colorHex = templateCategory.colorHex
                    )
                )

                val subNames = templateCategory.subcategories.ifEmpty { listOf("Outros") }
                subNames.forEachIndexed { subIndex, subName ->
                    categoryDao.insertSubcategory(
                        SubcategoryEntity(
                            categoryId = categoryId,
                            name = subName,
                            displayOrder = subIndex
                        )
                    )
                }
            }
        }
    }

    /**
     * Atualiza as porcentagens das categorias de forma atômica, exigindo soma exata de 100%.
     */
    suspend fun updateCategoryPercentages(percentagesByCategoryId: Map<Long, Int>): Result<Unit> {
        if (percentagesByCategoryId.values.any { it < 0 || it > 100 }) {
            return Result.failure(
                IllegalArgumentException("Cada porcentagem deve estar entre 0% e 100%.")
            )
        }

        val existingCategories = categoryDao.getAllCategories()
        if (existingCategories.isEmpty()) {
            return Result.failure(IllegalStateException("Nenhuma categoria cadastrada."))
        }

        val updatedMap = existingCategories.associate { category ->
            category.id to (percentagesByCategoryId[category.id] ?: category.percentage)
        }
        val totalPercentage = updatedMap.values.sum()
        if (totalPercentage != 100) {
            return Result.failure(
                IllegalArgumentException(
                    "A soma das categorias deve ser exatamente 100% (atual: $totalPercentage%)."
                )
            )
        }

        categoryDao.updatePercentagesAtomically(updatedMap)
        return Result.success(Unit)
    }

    // --- Preferências (DataStore) ---

    val settingsFlow: Flow<BudgetSettings> = preferences.settingsFlow
    val onboardingCompleted: Flow<Boolean> = preferences.onboardingCompleted
    val billingCycleStartDay: Flow<Int> = preferences.billingCycleStartDay
    val alertsEnabled: Flow<Boolean> = preferences.alertsEnabled
    val warningThresholdPercent: Flow<Int> = preferences.warningThresholdPercent
    val monitoredPackages: Flow<Set<String>> = preferences.monitoredPackages

    suspend fun getSettingsSnapshot(): BudgetSettings = preferences.getSnapshot()

    suspend fun setOnboardingCompleted(completed: Boolean) =
        preferences.setOnboardingCompleted(completed)

    suspend fun setBillingCycleStartDay(day: Int) =
        preferences.setBillingCycleStartDay(day)

    suspend fun setAlertsEnabled(enabled: Boolean) =
        preferences.setAlertsEnabled(enabled)

    suspend fun setWarningThresholdPercent(percent: Int) =
        preferences.setWarningThresholdPercent(percent)

    suspend fun setMonitoredPackages(packages: Set<String>) =
        preferences.setMonitoredPackages(packages)

    suspend fun toggleMonitoredPackage(packageName: String, enabled: Boolean) =
        preferences.toggleMonitoredPackage(packageName, enabled)

    suspend fun toggleBankPackages(packages: Set<String>, enabled: Boolean) =
        preferences.toggleBankPackages(packages, enabled)

    suspend fun addCustomMonitoredPackage(packageName: String): Result<Unit> {
        val normalized = packageName.trim()
        if (!SupportedBankCatalog.isValidPackageName(normalized)) {
            return Result.failure(
                IllegalArgumentException("Package inválido. Use o formato ex.: com.banco.app")
            )
        }
        preferences.addCustomMonitoredPackage(normalized)
        return Result.success(Unit)
    }

    suspend fun removeCustomMonitoredPackage(packageName: String) =
        preferences.removeCustomMonitoredPackage(packageName)

    suspend fun setDiagnosticsCaptureEnabled(enabled: Boolean) =
        preferences.setDiagnosticsCaptureEnabled(enabled)

    suspend fun setUserName(name: String) =
        preferences.setUserName(name)

    suspend fun setUserAvatarBadge(badge: String) =
        preferences.setUserAvatarBadge(badge)

    suspend fun setHideValues(hidden: Boolean) =
        preferences.setHideValues(hidden)

    suspend fun toggleHideValues() =
        preferences.toggleHideValues()

    suspend fun setBiometricLockEnabled(enabled: Boolean) =
        preferences.setBiometricLockEnabled(enabled)

    suspend fun setLockTimeoutSeconds(seconds: Int) =
        preferences.setLockTimeoutSeconds(seconds)

    suspend fun setBlockScreenshots(block: Boolean) =
        preferences.setBlockScreenshots(block)

    suspend fun setCurrencyCode(code: String) =
        preferences.setCurrencyCode(code)

    suspend fun setCurrency(currency: SupportedCurrency) =
        preferences.setCurrency(currency)

    suspend fun setBillingCycleMode(mode: BillingCycleMode) =
        preferences.setBillingCycleMode(mode)

    suspend fun setBillingCycleBusinessDay(businessDay: Int) =
        preferences.setBillingCycleBusinessDay(businessDay)

    suspend fun setBillingCycleConfig(
        mode: BillingCycleMode,
        startDay: Int,
        businessDay: Int
    ) = preferences.setBillingCycleConfig(mode, startDay, businessDay)
}
