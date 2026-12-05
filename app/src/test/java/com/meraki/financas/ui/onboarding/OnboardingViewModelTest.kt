package com.meraki.financas.ui.onboarding

import com.meraki.financas.data.local.DatabaseSeeder
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.preferences.BudgetSettings
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val budgetRepository: BudgetRepository = mockk(relaxed = true)
    private val databaseSeeder: DatabaseSeeder = mockk(relaxed = true)

    private val seedCategories = listOf(
        CategoryEntity(id = 1L, name = "Custos Fixos", percentage = 9, type = CategoryType.EXPENSE, iconKey = "home", displayOrder = 0),
        CategoryEntity(id = 2L, name = "Conforto", percentage = 9, type = CategoryType.EXPENSE, iconKey = "weekend", displayOrder = 1),
        CategoryEntity(id = 3L, name = "Metas", percentage = 32, type = CategoryType.GOAL, iconKey = "flag", displayOrder = 2),
        CategoryEntity(id = 4L, name = "Liberdade Financeira", percentage = 50, type = CategoryType.GOAL, iconKey = "trending_up", displayOrder = 3)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        coJustRun { databaseSeeder.seedIfEmpty() }
        coEvery { budgetRepository.getAllCategories() } returns seedCategories
        coEvery { budgetRepository.getSettingsSnapshot() } returns BudgetSettings()
        every { budgetRepository.observeAllIncomeSources() } returns flowOf(emptyList())
        coEvery { budgetRepository.addIncomeSource(any(), any(), any()) } returns 1L
        coEvery { budgetRepository.updateCategoryPercentages(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `soma multiplas fontes de renda e controla bloqueio do passo 1`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canProceedStep1)
        assertEquals(0L, viewModel.uiState.value.totalIncomeCents)

        val firstId = viewModel.uiState.value.incomeDrafts.first().localId
        viewModel.updateIncomeAmount(firstId, 150_500L)
        viewModel.addIncomeDraft()
        val secondId = viewModel.uiState.value.incomeDrafts.last().localId
        viewModel.updateIncomeAmount(secondId, 50_000L)

        assertEquals(200_500L, viewModel.uiState.value.totalIncomeCents)
        assertTrue(viewModel.uiState.value.canProceedStep1)

        viewModel.removeIncomeDraft(secondId)
        assertEquals(150_500L, viewModel.uiState.value.totalIncomeCents)
    }

    @Test
    fun `valida soma exata de 100 por cento e bloqueia quando diferente`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        assertEquals(100, viewModel.uiState.value.totalPercentage)
        assertEquals(0, viewModel.uiState.value.percentageDelta)
        assertTrue(viewModel.uiState.value.canProceedStep2)

        // Sobe Custos Fixos de 9% para 15% (soma = 106%, sobram 6%)
        viewModel.updateCategoryPercentage(categoryId = 1L, percentage = 15)
        assertEquals(106, viewModel.uiState.value.totalPercentage)
        assertEquals(-6, viewModel.uiState.value.percentageDelta)
        assertFalse(viewModel.uiState.value.canProceedStep2)

        // Reduz Custos Fixos para 5% (soma = 96%, faltam 4%)
        viewModel.updateCategoryPercentage(categoryId = 1L, percentage = 5)
        assertEquals(96, viewModel.uiState.value.totalPercentage)
        assertEquals(4, viewModel.uiState.value.percentageDelta)
        assertFalse(viewModel.uiState.value.canProceedStep2)

        // Ajusta de volta +4% para fechar 100%
        viewModel.stepCategoryPercentage(categoryId = 1L, delta = 4)
        assertEquals(100, viewModel.uiState.value.totalPercentage)
        assertTrue(viewModel.uiState.value.canProceedStep2)
    }

    @Test
    fun `completeOnboarding persiste rendas, porcentagens e onboardingCompleted quando valido`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        val firstId = viewModel.uiState.value.incomeDrafts.first().localId
        viewModel.updateUserName("Guilherme Lindner")
        viewModel.updateIncomeName(firstId, "Salário")
        viewModel.updateIncomeAmount(firstId, 200_500L)
        viewModel.updateBillingCycleStartDay(10)

        var finishedCalled = false
        viewModel.completeOnboarding { finishedCalled = true }
        advanceUntilIdle()

        assertTrue(finishedCalled)
        coVerify(exactly = 1) { budgetRepository.setUserName("Guilherme Lindner") }
        coVerify(exactly = 1) { budgetRepository.addIncomeSource("Salário", 200_500L, true) }
        coVerify(exactly = 1) {
            budgetRepository.updateCategoryPercentages(
                mapOf(1L to 9, 2L to 9, 3L to 32, 4L to 50)
            )
        }
        coVerify(exactly = 1) { budgetRepository.setCurrency(SupportedCurrency.BRL) }
        coVerify(exactly = 1) {
            budgetRepository.setBillingCycleConfig(
                mode = BillingCycleMode.FIXED_DAY,
                startDay = 10,
                businessDay = 5
            )
        }
        coVerify(exactly = 1) { budgetRepository.setOnboardingCompleted(true) }
    }

    @Test
    fun `completeOnboarding persiste moeda USD e ciclo por 5o dia util quando selecionados`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        val firstId = viewModel.uiState.value.incomeDrafts.first().localId
        viewModel.selectCurrency(SupportedCurrency.USD)
        viewModel.updateIncomeAmount(firstId, 400_000L)
        viewModel.updateBillingCycleMode(BillingCycleMode.NTH_BUSINESS_DAY)
        viewModel.updateBillingCycleBusinessDay(5)

        var finishedCalled = false
        viewModel.completeOnboarding { finishedCalled = true }
        advanceUntilIdle()

        assertTrue(finishedCalled)
        coVerify(exactly = 1) { budgetRepository.setCurrency(SupportedCurrency.USD) }
        coVerify(exactly = 1) {
            budgetRepository.setBillingCycleConfig(
                mode = BillingCycleMode.NTH_BUSINESS_DAY,
                startDay = 1,
                businessDay = 5
            )
        }
    }

    @Test
    fun `updateUserName limita o tamanho maximo a 30 caracteres`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        val longName = "Nome Muito Comprido Para Caber No Campo"
        viewModel.updateUserName(longName)

        assertEquals(30, viewModel.uiState.value.userName.length)
        assertEquals(longName.take(30), viewModel.uiState.value.userName)
    }

    @Test
    fun `completeOnboarding bloqueia conclusao se soma nao fechar 100 por cento`() = runTest {
        val viewModel = OnboardingViewModel(budgetRepository, databaseSeeder)
        advanceUntilIdle()

        val firstId = viewModel.uiState.value.incomeDrafts.first().localId
        viewModel.updateIncomeAmount(firstId, 200_500L)
        viewModel.updateCategoryPercentage(categoryId = 1L, percentage = 20)

        var finishedCalled = false
        viewModel.completeOnboarding { finishedCalled = true }
        advanceUntilIdle()

        assertFalse(finishedCalled)
        assertNotNull(viewModel.uiState.value.errorMessage)
        coVerify(exactly = 0) { budgetRepository.setOnboardingCompleted(true) }
    }
}
