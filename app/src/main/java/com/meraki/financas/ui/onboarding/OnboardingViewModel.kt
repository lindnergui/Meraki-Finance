package com.meraki.financas.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.R
import com.meraki.financas.data.local.DatabaseSeeder
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetTemplate
import com.meraki.financas.domain.model.BudgetTemplates
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrentDateProvider
import com.meraki.financas.ui.util.UiText
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class OnboardingViewModel(
    private val budgetRepository: BudgetRepository,
    private val databaseSeeder: DatabaseSeeder,
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater(),
    private val currentDateProvider: CurrentDateProvider = CurrentDateProvider(),
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState(currentDate = currentDateProvider.today()))
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var nextLocalIncomeId = 2
    private var initialDbCategoryDrafts: List<CategoryAllocationDraft> = emptyList()

    init {
        loadInitialData()
        observeCurrentDate()
    }

    private fun observeCurrentDate() {
        viewModelScope.launch {
            currentDateProvider.currentDate.collect { date ->
                _uiState.update { it.copy(currentDate = date) }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            databaseSeeder.seedIfEmpty()
            val categories = budgetRepository.getAllCategories()
            val settings = budgetRepository.getSettingsSnapshot()
            val existingIncomes = budgetRepository.observeAllIncomeSources().first()

            val defaultSalaryName = if (AppLanguage.isPortuguese(localeProvider())) {
                "Salário"
            } else {
                "Salary"
            }
            val initialIncomes = if (existingIncomes.isNotEmpty()) {
                nextLocalIncomeId = existingIncomes.size + 1
                existingIncomes.mapIndexed { index, source ->
                    IncomeDraft(
                        localId = index + 1,
                        name = source.name,
                        amountCents = source.amountCents
                    )
                }
            } else {
                listOf(IncomeDraft(localId = 1, name = defaultSalaryName, amountCents = 0L))
            }

            val dbDrafts = categories.map { category ->
                CategoryAllocationDraft(
                    categoryId = category.id,
                    name = category.name,
                    type = category.type,
                    iconKey = category.iconKey,
                    percentage = category.percentage,
                    colorHex = category.colorHex
                )
            }
            initialDbCategoryDrafts = dbDrafts

            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    userName = settings.userName,
                    incomeDrafts = initialIncomes,
                    currency = settings.currency,
                    billingCycleStartDay = settings.billingCycleStartDay,
                    billingCycleMode = settings.billingCycleMode,
                    billingCycleBusinessDay = settings.billingCycleBusinessDay,
                    currentDate = currentDateProvider.today(),
                    selectedTemplateId = BudgetTemplates.MERAKI_DEFAULT.id,
                    hasCustomTemplateSelected = false,
                    categoryDrafts = dbDrafts,
                    monitoredPackages = settings.monitoredPackages
                )
            }
        }
    }

    fun updateUserName(name: String) {
        val clamped = name.take(BudgetPreferences.MAX_USER_NAME_LENGTH)
        _uiState.update { it.copy(userName = clamped, errorMessage = null) }
    }

    fun addIncomeDraft() {
        val isPt = AppLanguage.isPortuguese(localeProvider())
        val suggestedLabel = when (_uiState.value.incomeDrafts.size) {
            1 -> "Freelance"
            2 -> if (isPt) "Rendimentos" else "Investments"
            else -> if (isPt) "Outra renda" else "Other income"
        }
        val newDraft = IncomeDraft(
            localId = nextLocalIncomeId++,
            name = suggestedLabel,
            amountCents = 0L
        )
        _uiState.update { state ->
            state.copy(incomeDrafts = state.incomeDrafts + newDraft, errorMessage = null)
        }
    }

    fun removeIncomeDraft(localId: Int) {
        _uiState.update { state ->
            if (state.incomeDrafts.size <= 1) return@update state
            state.copy(
                incomeDrafts = state.incomeDrafts.filterNot { it.localId == localId },
                errorMessage = null
            )
        }
    }

    fun updateIncomeName(localId: Int, name: String) {
        _uiState.update { state ->
            state.copy(
                incomeDrafts = state.incomeDrafts.map { draft ->
                    if (draft.localId == localId) draft.copy(name = name) else draft
                },
                errorMessage = null
            )
        }
    }

    fun updateIncomeAmount(localId: Int, amountCents: Long) {
        val safeCents = amountCents.coerceAtLeast(0L)
        _uiState.update { state ->
            state.copy(
                incomeDrafts = state.incomeDrafts.map { draft ->
                    if (draft.localId == localId) draft.copy(amountCents = safeCents) else draft
                },
                errorMessage = null
            )
        }
    }

    fun selectCurrency(currency: SupportedCurrency) {
        _uiState.update { it.copy(currency = currency, errorMessage = null) }
    }

    fun updateBillingCycleMode(mode: BillingCycleMode) {
        _uiState.update { it.copy(billingCycleMode = mode, errorMessage = null) }
    }

    fun updateBillingCycleStartDay(day: Int) {
        val safeDay = day.coerceIn(
            BillingCycleCalculator.MIN_FIXED_DAY,
            BillingCycleCalculator.MAX_FIXED_DAY
        )
        _uiState.update { it.copy(billingCycleStartDay = safeDay, errorMessage = null) }
    }

    fun updateBillingCycleBusinessDay(businessDay: Int) {
        val safeBusinessDay = businessDay.coerceIn(
            BillingCycleCalculator.MIN_BUSINESS_DAY,
            BillingCycleCalculator.MAX_BUSINESS_DAY
        )
        _uiState.update { it.copy(billingCycleBusinessDay = safeBusinessDay, errorMessage = null) }
    }

    fun selectTemplate(template: BudgetTemplate) {
        val useInitialDbRows =
            template.id == BudgetTemplates.MERAKI_DEFAULT.id && initialDbCategoryDrafts.isNotEmpty()
        val updatedDrafts = if (useInitialDbRows) {
            initialDbCategoryDrafts
        } else {
            template.categories.mapIndexed { index, cat ->
                CategoryAllocationDraft(
                    categoryId = -(index + 1L),
                    name = cat.name,
                    type = cat.type,
                    iconKey = cat.iconKey,
                    percentage = cat.percentage,
                    colorHex = cat.colorHex
                )
            }
        }
        _uiState.update { state ->
            state.copy(
                selectedTemplateId = template.id,
                hasCustomTemplateSelected = !useInitialDbRows,
                categoryDrafts = updatedDrafts,
                errorMessage = null
            )
        }
    }

    fun updateCategoryPercentage(categoryId: Long, percentage: Int) {
        val safePercentage = percentage.coerceIn(0, 100)
        _uiState.update { state ->
            state.copy(
                categoryDrafts = state.categoryDrafts.map { draft ->
                    if (draft.categoryId == categoryId) {
                        draft.copy(percentage = safePercentage)
                    } else {
                        draft
                    }
                },
                errorMessage = null
            )
        }
    }

    fun stepCategoryPercentage(categoryId: Long, delta: Int) {
        val current = _uiState.value.categoryDrafts
            .firstOrNull { it.categoryId == categoryId }
            ?.percentage ?: return
        updateCategoryPercentage(categoryId = categoryId, percentage = current + delta)
    }

    fun toggleBankPackages(packages: Set<String>) {
        if (packages.isEmpty()) return
        _uiState.update { state ->
            val currentlyEnabled = packages.any { it in state.monitoredPackages }
            val updated = if (currentlyEnabled) {
                state.monitoredPackages - packages
            } else {
                state.monitoredPackages + packages
            }
            state.copy(monitoredPackages = updated, errorMessage = null)
        }
    }

    fun toggleBankPackage(packageName: String) {
        toggleBankPackages(setOf(packageName))
    }

    fun updateNotificationPermissionStatus(granted: Boolean) {
        _uiState.update { it.copy(isNotificationAccessGranted = granted) }
    }

    fun nextStep() {
        _uiState.update { state ->
            when (state.currentStep) {
                0 -> if (state.canProceedStep1) state.copy(currentStep = 1, errorMessage = null) else state
                1 -> if (state.canProceedStep2) state.copy(currentStep = 2, errorMessage = null) else state
                else -> state
            }
        }
    }

    fun previousStep() {
        _uiState.update { state ->
            if (state.currentStep > 0) {
                state.copy(currentStep = state.currentStep - 1, errorMessage = null)
            } else {
                state
            }
        }
    }

    fun completeOnboarding(onFinished: () -> Unit = {}) {
        val snapshot = _uiState.value
        if (snapshot.isSaving) return
        if (!snapshot.canProceedStep1 || !snapshot.canProceedStep2) {
            _uiState.update {
                it.copy(errorMessage = UiText.StringResource(R.string.onboarding_error_invalid_setup))
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            val activeLocale = localeProvider()
            val isPt = AppLanguage.isPortuguese(activeLocale)
            runCatching {
                val existingSources = budgetRepository.observeAllIncomeSources().first()
                existingSources.forEach { oldSource ->
                    budgetRepository.deleteIncomeSource(oldSource.id)
                }

                snapshot.incomeDrafts
                    .filter { it.amountCents > 0L }
                    .forEachIndexed { index, draft ->
                        val fallback = if (isPt) "Fonte ${index + 1}" else "Source ${index + 1}"
                        val cleanName = draft.name.trim().ifEmpty { fallback }
                        budgetRepository.addIncomeSource(
                            name = cleanName,
                            amountCents = draft.amountCents,
                            isActive = true
                        )
                    }

                if (snapshot.hasCustomTemplateSelected) {
                    val selectedTemplate = BudgetTemplates.findById(snapshot.selectedTemplateId, activeLocale)
                    budgetRepository.applyBudgetTemplate(
                        template = selectedTemplate,
                        percentageOverrides = snapshot.categoryDrafts.map { it.percentage }
                    ).getOrThrow()
                } else {
                    val percentagesMap = snapshot.categoryDrafts.associate {
                        it.categoryId to it.percentage
                    }
                    budgetRepository.updateCategoryPercentages(percentagesMap).getOrThrow()
                }
                budgetRepository.setUserName(snapshot.userName)
                budgetRepository.setCurrency(snapshot.currency)
                budgetRepository.setBillingCycleConfig(
                    mode = snapshot.billingCycleMode,
                    startDay = snapshot.billingCycleStartDay,
                    businessDay = snapshot.billingCycleBusinessDay
                )
                budgetRepository.setMonitoredPackages(snapshot.monitoredPackages)
                budgetRepository.setOnboardingCompleted(true)
            }.onSuccess {
                widgetUpdater.requestUpdateAll()
                _uiState.update { it.copy(isSaving = false) }
                onFinished()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                            ?.let { msg -> UiText.DynamicString(msg) }
                            ?: UiText.StringResource(R.string.onboarding_error_save_failed)
                    )
                }
            }
        }
    }
}
