package com.meraki.financas.ui

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.domain.diagnostics.DiagnosticStatus
import com.meraki.financas.domain.diagnostics.NotificationDiagnosticEvent
import com.meraki.financas.domain.model.AnalyticsOverview
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.FutureInstallmentMonth
import com.meraki.financas.domain.model.MerchantSpendItem
import com.meraki.financas.domain.model.MonthlyBudgetOverview
import com.meraki.financas.domain.model.MonthlyHistoryPoint
import com.meraki.financas.domain.model.SubcategorySpendItem
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import com.meraki.financas.domain.usecase.EnrichedTransaction
import com.meraki.financas.domain.usecase.TransactionDateGroup
import com.meraki.financas.domain.usecase.TransactionSearchFilter
import com.meraki.financas.domain.usecase.TransactionSearchResult
import com.meraki.financas.domain.usecase.TransactionSortOrder
import com.meraki.financas.domain.util.BillingCyclePeriod
import com.meraki.financas.domain.util.CyclePaceInfo
import com.meraki.financas.ui.analytics.AnalyticsScreen
import com.meraki.financas.ui.analytics.AnalyticsUiState
import com.meraki.financas.ui.analytics.AnalyticsViewModel
import com.meraki.financas.ui.analytics.BreakdownTab
import com.meraki.financas.ui.dashboard.DashboardScreen
import com.meraki.financas.ui.dashboard.DashboardTransactionItem
import com.meraki.financas.ui.dashboard.DashboardUiState
import com.meraki.financas.ui.dashboard.DashboardViewModel
import com.meraki.financas.ui.pending.PendingScreen
import com.meraki.financas.ui.pending.PendingTransactionItem
import com.meraki.financas.ui.pending.PendingUiState
import com.meraki.financas.ui.pending.PendingViewModel
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.settings.NotificationDiagnosticsSheet
import com.meraki.financas.ui.settings.SettingsScreen
import com.meraki.financas.ui.settings.SettingsUiState
import com.meraki.financas.ui.settings.SettingsViewModel
import com.meraki.financas.ui.theme.MerakiTheme
import com.meraki.financas.ui.transactions.TransactionsScreen
import com.meraki.financas.ui.transactions.TransactionsUiState
import com.meraki.financas.ui.transactions.TransactionsViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScreenScrollStressTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val verticalLazyListMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        .and(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))

    private val basePeriod = BillingCyclePeriod(
        cycleKey = "2026-11-06_2026-12-06",
        startMillis = 1_793_923_200_000L,
        endMillis = 1_796_601_599_999L,
        labelPtBr = "Novembro 2026",
        startDate = LocalDate.of(2026, 11, 6),
        endDateInclusive = LocalDate.of(2026, 12, 6),
        rangeLabelPtBr = "06 nov – 06 dez"
    )

    private fun buildStressCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(1L, "Custos Fixos", 0, CategoryType.EXPENSE, "home", 0, null),
        CategoryEntity(2L, "Conforto", 0, CategoryType.EXPENSE, "weekend", 1, "#NOT_HEX"),
        CategoryEntity(3L, "Prazeres", 20, CategoryType.EXPENSE, "restaurant", 2, "#D2F456"),
        CategoryEntity(4L, "Educação", 15, CategoryType.EXPENSE, "unknown_icon_key", 3, "#89A34E"),
        CategoryEntity(5L, "Transporte", 10, CategoryType.EXPENSE, "directions_car", 4, null),
        CategoryEntity(6L, "Saúde", 5, CategoryType.EXPENSE, "favorite", 5, "#D99B26"),
        CategoryEntity(7L, "Metas", 25, CategoryType.GOAL, "flag", 6, null),
        CategoryEntity(8L, "Liberdade Financeira", 25, CategoryType.GOAL, "trending_up", 7, null)
    )

    private fun buildStressSummaries(categories: List<CategoryEntity>): List<CategoryBudgetSummary> {
        val allocated = listOf(0L, 0L, 100_000L, 75_000L, 50_000L, 25_000L, 125_000L, 125_000L)
        val spent = listOf(0L, 45_000L, 42_500L, 64_000L, 50_000L, 40_000L, 90_000L, 150_000L)
        val levels = listOf(
            BudgetAlertLevel.NORMAL,
            BudgetAlertLevel.EXCEEDED_100,
            BudgetAlertLevel.NORMAL,
            BudgetAlertLevel.WARNING_80,
            BudgetAlertLevel.EXCEEDED_100,
            BudgetAlertLevel.EXCEEDED_100,
            BudgetAlertLevel.NORMAL,
            BudgetAlertLevel.EXCEEDED_100
        )
        return categories.mapIndexed { idx, cat ->
            val alloc = allocated[idx]
            val sp = spent[idx]
            val ratio = if (alloc > 0L) sp.toFloat() / alloc.toFloat() else if (sp > 0L) 1f else 0f
            CategoryBudgetSummary(
                category = cat,
                allocatedCents = alloc,
                spentCents = sp,
                remainingCents = alloc - sp,
                usageRatio = ratio,
                usagePercent = ratio * 100.0,
                alertLevel = levels[idx]
            )
        }
    }

    private fun buildCategoriesWithSubs(categories: List<CategoryEntity>): List<CategoryWithSubcategories> =
        categories.map { cat ->
            CategoryWithSubcategories(
                category = cat,
                subcategories = listOf(
                    SubcategoryEntity(id = cat.id * 10L + 1L, categoryId = cat.id, name = "Sub ${cat.name} A", displayOrder = 0),
                    SubcategoryEntity(id = cat.id * 10L + 2L, categoryId = cat.id, name = "Sub ${cat.name} B", displayOrder = 1)
                )
            )
        }

    private fun buildStressTransactions(categories: List<CategoryEntity>): List<TransactionEntity> =
        (1..25).map { idx ->
            val cat = categories[(idx - 1) % categories.size]
            val isNullCategory = idx == 20
            val isInstallment = idx % 5 == 0
            val isSplit = idx % 7 == 0
            val isRecurring = idx % 6 == 0
            TransactionEntity(
                id = idx.toLong(),
                amountCents = if (idx == 1) 0L else idx * 1_990L,
                merchantName = "Mercadinho Stress $idx",
                rawNotificationText = if (idx % 2 == 0) "Compra aprovada R$ 19,90" else null,
                sourcePackage = if (idx % 2 == 0) "com.nu.production" else null,
                categoryId = if (isNullCategory) null else cat.id,
                subcategoryId = if (isNullCategory || idx % 3 == 0) null else cat.id * 10L + 1L,
                status = TransactionStatus.CONFIRMED,
                origin = if (idx % 2 == 0) TransactionOrigin.NOTIFICATION else TransactionOrigin.MANUAL,
                timestamp = basePeriod.endMillis - idx * 3_600_000L,
                notes = if (idx % 4 == 0) "Observação longa de teste para estressar layout $idx" else null,
                splitGroupId = if (isSplit) "split-group-$idx" else null,
                installmentGroupId = if (isInstallment) "inst-group-$idx" else null,
                installmentNumber = if (isInstallment) (idx % 6) + 1 else null,
                installmentTotal = if (isInstallment) 6 else null,
                recurringExpenseId = if (isRecurring) idx.toLong() else null,
                recurringCycleKey = if (isRecurring) basePeriod.cycleKey else null
            )
        }

    @Test
    fun `dashboard rola ate o fim com IDs sobrepostos de categorias e transacoes sem crashar`() {
        val categories = buildStressCategories()
        val summaries = buildStressSummaries(categories)
        val txs = buildStressTransactions(categories)
        val recentItems = txs.mapIndexed { idx, tx ->
            val cat = categories[idx % categories.size]
            DashboardTransactionItem(
                transaction = tx,
                categoryName = if (tx.categoryId == null) "Sem categoria" else cat.name,
                categoryIconKey = cat.iconKey,
                categoryColorHex = cat.colorHex,
                subcategoryName = if (tx.subcategoryId != null) "Sub ${cat.name} A" else null
            )
        }
        val state = DashboardUiState(
            isLoading = false,
            overview = MonthlyBudgetOverview(
                period = basePeriod,
                totalIncomeCents = 500_000L,
                totalSpentCents = 441_500L,
                remainingCents = 58_500L,
                overallUsagePercent = 88.3,
                categories = summaries,
                pendingCount = 5,
                cyclePace = CyclePaceInfo(
                    isCurrentCycle = true,
                    daysElapsed = 30,
                    totalDays = 31,
                    daysRemaining = 1,
                    elapsedRatio = 30f / 31f,
                    elapsedPercent = 96
                ),
                suggestedDailyExpenseCents = 58_500L,
                currency = SupportedCurrency.BRL
            ),
            categoriesWithSubcategories = buildCategoriesWithSubs(categories),
            recentTransactions = recentItems,
            userName = "Guilherme",
            hideValues = false,
            currency = SupportedCurrency.BRL
        )

        val viewModel = mockk<DashboardViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                DashboardScreen(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    onOpenPending = {},
                    onOpenAllTransactions = {},
                    viewModel = viewModel
                )
            }
        }

        // Scroll past all 8 categories and all 25 transactions (overlapping Room IDs 1..8 and 1..25)
        val listNode = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        listNode.performScrollToIndex(30)
        composeTestRule.waitForIdle()
        listNode.performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Mercadinho Stress 25", substring = true).assertIsDisplayed()

        // Scroll back to top to ensure reverse recycling works smoothly too
        listNode.performScrollToIndex(0)
        composeTestRule.waitForIdle()
    }

    @Test
    fun `dashboard suporta valores NaN Infinity e renda zero sem crashar`() {
        val categories = buildStressCategories().take(4)
        val summaries = listOf(
            CategoryBudgetSummary(categories[0], 0L, 0L, 0L, Float.NaN, Double.NaN, BudgetAlertLevel.NORMAL),
            CategoryBudgetSummary(categories[1], 0L, 50_000L, -50_000L, Float.POSITIVE_INFINITY, 999.0, BudgetAlertLevel.EXCEEDED_100),
            CategoryBudgetSummary(categories[2], 10_000L, 0L, 10_000L, Float.NEGATIVE_INFINITY, -1.0, BudgetAlertLevel.NORMAL),
            CategoryBudgetSummary(categories[3], 10_000L, 30_000L, -20_000L, 3.0f, 300.0, BudgetAlertLevel.EXCEEDED_100)
        )
        val state = DashboardUiState(
            isLoading = false,
            overview = MonthlyBudgetOverview(
                period = basePeriod,
                totalIncomeCents = 0L,
                totalSpentCents = 80_000L,
                remainingCents = -80_000L,
                overallUsagePercent = Double.NaN,
                categories = summaries,
                pendingCount = 0,
                cyclePace = CyclePaceInfo(
                    isCurrentCycle = true,
                    daysElapsed = 0,
                    totalDays = 0,
                    daysRemaining = 0,
                    elapsedRatio = Float.NaN,
                    elapsedPercent = 0
                ),
                suggestedDailyExpenseCents = null,
                currency = SupportedCurrency.USD
            ),
            categoriesWithSubcategories = buildCategoriesWithSubs(categories),
            recentTransactions = emptyList(),
            currency = SupportedCurrency.USD
        )

        val viewModel = mockk<DashboardViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                DashboardScreen(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    onOpenPending = {},
                    onOpenAllTransactions = {},
                    viewModel = viewModel
                )
            }
        }

        val listNode = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        listNode.performTouchInput { repeat(4) { swipeUp() } }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `pending rola por 15 itens incluindo parcelamentos sem crashar`() {
        val categories = buildStressCategories()
        val pendingItems = (1..15).map { idx ->
            PendingTransactionItem(
                transaction = TransactionEntity(
                    id = idx.toLong(),
                    amountCents = idx * 4_500L,
                    merchantName = "Pendente Merchant $idx",
                    rawNotificationText = "Compra aprovada R$ ${idx * 45},00",
                    sourcePackage = if (idx % 2 == 0) "com.nu.production" else null,
                    status = TransactionStatus.PENDING,
                    origin = TransactionOrigin.NOTIFICATION,
                    timestamp = basePeriod.endMillis - idx * 60_000L
                ),
                bankLabel = if (idx % 2 == 0) "Nubank" else "Banco Desconhecido",
                suggestedKeyword = "merchant$idx",
                detectedInstallments = if (idx % 4 == 0) 6 else null,
                amountIsPerInstallment = idx % 8 == 0
            )
        }
        val state = PendingUiState(
            isLoading = false,
            items = pendingItems,
            categoriesWithSubcategories = buildCategoriesWithSubs(categories),
            isNotificationAccessGranted = true,
            currency = SupportedCurrency.BRL
        )

        val viewModel = mockk<PendingViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                PendingScreen(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    viewModel = viewModel
                )
            }
        }

        val listNode = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        listNode.performScrollToIndex(15)
        composeTestRule.waitForIdle()
        listNode.performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Pendente Merchant 15", substring = true).assertIsDisplayed()
    }

    @Test
    fun `analytics rola por graficos subcategorias lojistas e parcelas futuras sem crashar`() {
        val categories = buildStressCategories()
        val summaries = buildStressSummaries(categories)
        val history = (0 until 6).map { offset ->
            MonthlyHistoryPoint(
                period = basePeriod.copy(
                    cycleKey = "cycle-$offset",
                    labelPtBr = "Mês $offset",
                    rangeLabelPtBr = "01/0${offset + 1}",
                    label = "Mês $offset",
                    rangeLabel = "01/0${offset + 1}"
                ),
                shortLabel = "M$offset",
                spentCents = if (offset == 0) 0L else offset * 45_000L,
                budgetedCents = if (offset == 2) 0L else 180_000L,
                isSelected = offset == 5
            )
        }
        val topSubs = (1..8).map { idx ->
            SubcategorySpendItem(
                subcategoryId = if (idx == 8) null else idx.toLong(),
                subcategoryName = "Subcategoria Top $idx",
                categoryName = categories[idx % categories.size].name,
                categoryIconKey = categories[idx % categories.size].iconKey,
                spentCents = idx * 12_000L,
                sharePercent = if (idx == 1) Double.NaN else idx * 10.0
            )
        }
        val topMerchants = (1..8).map { idx ->
            MerchantSpendItem(
                merchantName = "Estabelecimento Top $idx",
                spentCents = idx * 15_000L,
                transactionCount = idx,
                sharePercent = idx * 11.5
            )
        }
        val futureInstallments = (1..4).map { idx ->
            FutureInstallmentMonth(
                period = basePeriod.copy(
                    cycleKey = "future-$idx",
                    labelPtBr = "Futuro $idx",
                    rangeLabelPtBr = "06/0$idx",
                    label = "Futuro $idx",
                    rangeLabel = "06/0$idx"
                ),
                shortLabel = "Fut $idx",
                installmentsCount = idx,
                totalCents = idx * 25_000L
            )
        }
        val overview = AnalyticsOverview(
            monthlyOverview = MonthlyBudgetOverview(
                period = basePeriod,
                totalIncomeCents = 500_000L,
                totalSpentCents = 441_500L,
                remainingCents = 58_500L,
                overallUsagePercent = 88.3,
                categories = summaries,
                pendingCount = 2
            ),
            monthlyHistory = history,
            topSubcategories = topSubs,
            topMerchants = topMerchants,
            futureInstallments = futureInstallments
        )

        var currentTab by mutableStateOf(BreakdownTab.SUBCATEGORIES)
        val stateFlow = MutableStateFlow(
            AnalyticsUiState(
                isLoading = false,
                overview = overview,
                selectedBreakdownTab = BreakdownTab.SUBCATEGORIES
            )
        )
        val viewModel = mockk<AnalyticsViewModel>(relaxed = true)
        every { viewModel.uiState } returns stateFlow
        every { viewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                AnalyticsScreen(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    viewModel = viewModel,
                    appLockManager = AppLockManager()
                )
            }
        }

        val listNode = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        listNode.performScrollToIndex(5)
        composeTestRule.waitForIdle()
        listNode.performTouchInput { repeat(4) { swipeUp() } }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Futuro 4", substring = true).assertIsDisplayed()

        // Also stress MERCHANTS tab rendering
        currentTab = BreakdownTab.MERCHANTS
        stateFlow.value = stateFlow.value.copy(selectedBreakdownTab = currentTab)
        listNode.performScrollToIndex(4)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Estabelecimento Top 8", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `extrato rola por 25 transacoes agrupadas e controles sem crashar`() {
        val categories = buildStressCategories()
        val catsWithSubs = buildCategoriesWithSubs(categories)
        val txs = buildStressTransactions(categories)
        val enriched = txs.mapIndexed { idx, tx ->
            val cat = categories[idx % categories.size]
            EnrichedTransaction(
                transaction = tx.copy(merchantName = "Extrato Merchant ${idx + 1}"),
                categoryName = if (tx.categoryId == null) "Sem categoria" else cat.name,
                categoryIconKey = cat.iconKey,
                categoryColorHex = cat.colorHex,
                subcategoryName = if (tx.subcategoryId != null) "Sub ${cat.name} A" else null
            )
        }
        val groups = listOf(
            TransactionDateGroup(
                date = LocalDate.of(2026, 12, 6),
                headerLabel = "Hoje · 06 dez",
                totalCents = 100_000L,
                items = enriched.take(12)
            ),
            TransactionDateGroup(
                date = LocalDate.of(2026, 12, 5),
                headerLabel = "Ontem · 05 dez",
                totalCents = 250_000L,
                items = enriched.drop(12)
            )
        )
        val result = TransactionSearchResult(
            items = enriched,
            dateGroups = groups,
            totalCount = enriched.size,
            totalAmountCents = 350_000L,
            categoriesWithSubcategories = catsWithSubs,
            currentCycleLabel = "06 nov – 06 dez"
        )
        val state = TransactionsUiState(
            isLoading = false,
            filter = TransactionSearchFilter(sortOrder = TransactionSortOrder.HIGHEST_AMOUNT),
            result = result,
            currency = SupportedCurrency.BRL
        )

        val viewModel = mockk<TransactionsViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                TransactionsScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }

        val listNode = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        listNode.performTouchInput { repeat(10) { swipeUp() } }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Extrato Merchant 25", substring = true).assertIsDisplayed()
    }

    @Test
    fun `ajustes e diagnostico rolam ate o final incluindo 20 eventos com mesmo timestamp e crash log`() {
        val categories = buildStressCategories()
        val catsWithSubs = buildCategoriesWithSubs(categories)
        val settingsState = SettingsUiState(
            isLoading = false,
            incomeSources = listOf(IncomeSourceEntity(1L, "Salário", 500_000L)),
            totalIncomeCents = 500_000L,
            categoriesWithSubcategories = catsWithSubs,
            settings = BudgetSettings(
                onboardingCompleted = true,
                userName = "Guilherme",
                currencyCode = "BRL"
            ),
            recurringExpenses = listOf(
                RecurringExpenseEntity(1L, "Internet", 12_000L, 1L, null, 10)
            ),
            lastCrashLog = "java.lang.IllegalArgumentException: Key 1 used twice\n\tat com.meraki.Test(Test.kt:10)"
        )
        val settingsViewModel = mockk<SettingsViewModel>(relaxed = true)
        every { settingsViewModel.uiState } returns MutableStateFlow(settingsState)
        every { settingsViewModel.events } returns emptyFlow()

        composeTestRule.setContent {
            MerakiTheme {
                SettingsScreen(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    onOpenManageCategories = {},
                    viewModel = settingsViewModel,
                    appLockManager = AppLockManager()
                )
            }
        }

        val settingsList = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        settingsList.performTouchInput { repeat(8) { swipeUp() } }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Meraki Finance", substring = true).assertIsDisplayed()
    }

    @Test
    fun `diagnostico rola por 20 eventos com mesmo timestamp e stacktrace de crash sem crashar`() {
        val crashLog = "java.lang.IllegalArgumentException: Key 1 used twice\n\tat com.meraki.Test(Test.kt:10)"
        val identicalTimestamp = 1_796_000_000_000L
        val events = (1..20).map { idx ->
            NotificationDiagnosticEvent(
                timestamp = identicalTimestamp,
                packageName = "com.nu.production",
                bankDisplayName = "Nubank",
                titlePreview = "Compra aprovada",
                bodyPreview = "Compra #$idx em LOJA STRESS",
                status = if (idx % 2 == 0) DiagnosticStatus.PARSED_CONFIRMED else DiagnosticStatus.REJECTED_NOISE_OR_UNPARSED,
                failureReason = "Teste estresse #$idx"
            )
        }

        composeTestRule.setContent {
            MerakiTheme {
                NotificationDiagnosticsSheet(
                    captureEnabled = true,
                    events = events,
                    hideValues = false,
                    currency = SupportedCurrency.BRL,
                    onToggleCapture = {},
                    onCopyReport = {},
                    onClearEvents = {},
                    onDismiss = {},
                    lastCrashLog = crashLog,
                    onCopyCrashLog = {},
                    onClearCrashLog = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val diagList = composeTestRule.onAllNodes(verticalLazyListMatcher).onFirst()
        diagList.performScrollToIndex(22)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Compra #20", substring = true).assertIsDisplayed()

        diagList.performScrollToIndex(23)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Key 1 used twice", substring = true).assertIsDisplayed()
    }
}
