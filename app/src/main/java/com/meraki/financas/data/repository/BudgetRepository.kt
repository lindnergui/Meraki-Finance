package com.meraki.financas.data.repository

import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.IncomeSourceDao
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

class BudgetRepository(
    private val incomeSourceDao: IncomeSourceDao,
    private val categoryDao: CategoryDao,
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

    suspend fun addCategory(
        name: String,
        percentage: Int,
        type: CategoryType,
        iconKey: String,
        displayOrder: Int
    ): Long {
        require(name.isNotBlank()) { "O nome da categoria não pode ser vazio." }
        require(percentage in 0..100) { "O percentual deve estar entre 0 e 100." }
        return categoryDao.insertCategory(
            CategoryEntity(
                name = name.trim(),
                percentage = percentage,
                type = type,
                iconKey = iconKey,
                displayOrder = displayOrder
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        require(category.name.isNotBlank()) { "O nome da categoria não pode ser vazio." }
        require(category.percentage in 0..100) { "O percentual deve estar entre 0 e 100." }
        categoryDao.updateCategory(category.copy(name = category.name.trim()))
    }

    suspend fun addSubcategory(categoryId: Long, name: String, displayOrder: Int): Long {
        require(name.isNotBlank()) { "O nome do subitem não pode ser vazio." }
        return categoryDao.insertSubcategory(
            SubcategoryEntity(
                categoryId = categoryId,
                name = name.trim(),
                displayOrder = displayOrder
            )
        )
    }

    suspend fun deleteSubcategory(id: Long) {
        categoryDao.deleteSubcategoryById(id)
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
}
