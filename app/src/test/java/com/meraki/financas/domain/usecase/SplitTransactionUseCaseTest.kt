package com.meraki.financas.domain.usecase

import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.data.repository.TransactionRepository
import com.meraki.financas.domain.model.BudgetAlertEvent
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.model.TransactionStatus
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class SplitTransactionUseCaseTest {

    private val transactionRepository: TransactionRepository = mockk(relaxed = true)
    private val evaluateBudgetAlertUseCase: EvaluateBudgetAlertUseCase = mockk(relaxed = true)

    private val useCase = SplitTransactionUseCase(
        transactionRepository = transactionRepository,
        evaluateBudgetAlertUseCase = evaluateBudgetAlertUseCase,
        uuidProvider = { "split-uuid-123" },
        zoneIdProvider = { ZoneOffset.UTC }
    )

    @Test
    fun `rejeita menos de 2 partes, valor invalido ou soma diferente do total`() = runTest {
        val onlyOnePart = useCase(
            existingTransactionId = null,
            totalAmountCents = 10_000L,
            merchantName = "Supermercado",
            timestamp = 1_797_000_000_000L,
            parts = listOf(SplitPartInput(1L, 10L, 10_000L))
        )
        assertTrue(onlyOnePart.isFailure)

        val mismatchedSum = useCase(
            existingTransactionId = null,
            totalAmountCents = 10_000L,
            merchantName = "Supermercado",
            timestamp = 1_797_000_000_000L,
            parts = listOf(
                SplitPartInput(1L, 10L, 6_000L),
                SplitPartInput(2L, 20L, 3_000L)
            )
        )
        assertTrue(mismatchedSum.isFailure)

        val zeroPart = useCase(
            existingTransactionId = null,
            totalAmountCents = 10_000L,
            merchantName = "Supermercado",
            timestamp = 1_797_000_000_000L,
            parts = listOf(
                SplitPartInput(1L, 10L, 10_000L),
                SplitPartInput(2L, 20L, 0L)
            )
        )
        assertTrue(zeroPart.isFailure)
    }

    @Test
    fun `divide transacao existente preservando original, gerando splitGroupId e avaliando alertas`() = runTest {
        val original = TransactionEntity(
            id = 42L,
            amountCents = 15_000L,
            merchantName = "CARREFOUR",
            rawNotificationText = "Compra aprovada no valor de R$ 150,00",
            sourcePackage = "com.nu.production",
            categoryId = null,
            subcategoryId = null,
            status = TransactionStatus.PENDING,
            origin = TransactionOrigin.NOTIFICATION,
            timestamp = 1_797_000_000_000L,
            dedupHash = "15000_carrefour"
        )
        coEvery { transactionRepository.getById(42L) } returns original
        coJustRun { transactionRepository.update(any()) }
        coJustRun { transactionRepository.insertAll(any()) }

        val alertEvent = BudgetAlertEvent(
            cycleKey = "2026-12",
            categoryId = 2L,
            categoryName = "Conforto",
            alertLevel = BudgetAlertLevel.WARNING_80,
            spentCents = 85_000L,
            allocatedCents = 100_000L,
            usagePercent = 85.0
        )
        coEvery { evaluateBudgetAlertUseCase(categoryId = 1L, referenceDate = any()) } returns null
        coEvery { evaluateBudgetAlertUseCase(categoryId = 2L, referenceDate = any()) } returns alertEvent

        val result = useCase(
            existingTransactionId = 42L,
            totalAmountCents = 15_000L,
            merchantName = "Carrefour",
            timestamp = 1_797_000_000_000L,
            parts = listOf(
                SplitPartInput(categoryId = 1L, subcategoryId = 11L, amountCents = 10_000L),
                SplitPartInput(categoryId = 2L, subcategoryId = 22L, amountCents = 5_000L)
            )
        ).getOrThrow()

        assertEquals("split-uuid-123", result.splitGroupId)
        assertEquals(2, result.partsCount)
        assertEquals(listOf(alertEvent), result.alertEvents)

        val updatedSlot = slot<TransactionEntity>()
        val insertedSlot = slot<List<TransactionEntity>>()
        coVerify(exactly = 1) { transactionRepository.update(capture(updatedSlot)) }
        coVerify(exactly = 1) { transactionRepository.insertAll(capture(insertedSlot)) }

        assertEquals(42L, updatedSlot.captured.id)
        assertEquals(10_000L, updatedSlot.captured.amountCents)
        assertEquals(1L, updatedSlot.captured.categoryId)
        assertEquals(TransactionStatus.CONFIRMED, updatedSlot.captured.status)
        assertEquals("15000_carrefour", updatedSlot.captured.dedupHash)
        assertEquals("split-uuid-123", updatedSlot.captured.splitGroupId)

        assertEquals(1, insertedSlot.captured.size)
        val sibling = insertedSlot.captured.first()
        assertEquals(0L, sibling.id)
        assertEquals(5_000L, sibling.amountCents)
        assertEquals(2L, sibling.categoryId)
        assertEquals(TransactionOrigin.NOTIFICATION, sibling.origin)
        assertEquals(TransactionStatus.CONFIRMED, sibling.status)
        assertNull(sibling.dedupHash)
        assertEquals("split-uuid-123", sibling.splitGroupId)
    }

    @Test
    fun `cria novo lancamento manual dividido em multiplas partes com splitGroupId compartilhado`() = runTest {
        coJustRun { transactionRepository.insertAll(any()) }
        coEvery { evaluateBudgetAlertUseCase(any(), any()) } returns null

        val result = useCase(
            existingTransactionId = null,
            totalAmountCents = 12_000L,
            merchantName = "Farmácia e Mercado",
            timestamp = 1_797_000_000_000L,
            parts = listOf(
                SplitPartInput(categoryId = 1L, subcategoryId = 10L, amountCents = 7_000L),
                SplitPartInput(categoryId = 2L, subcategoryId = 20L, amountCents = 3_000L),
                SplitPartInput(categoryId = 2L, subcategoryId = 21L, amountCents = 2_000L)
            )
        ).getOrThrow()

        assertEquals("split-uuid-123", result.splitGroupId)
        assertEquals(3, result.partsCount)

        val insertedSlot = slot<List<TransactionEntity>>()
        coVerify(exactly = 1) { transactionRepository.insertAll(capture(insertedSlot)) }
        assertEquals(3, insertedSlot.captured.size)
        assertTrue(insertedSlot.captured.all { it.splitGroupId == "split-uuid-123" })
        assertTrue(insertedSlot.captured.all { it.origin == TransactionOrigin.MANUAL })
        assertTrue(insertedSlot.captured.all { it.dedupHash == null })
        // Categoria 2 aparece duas vezes nas partes, mas alerta é avaliado apenas 1x por categoria distinta
        coVerify(exactly = 1) { evaluateBudgetAlertUseCase(categoryId = 1L, referenceDate = any()) }
        coVerify(exactly = 1) { evaluateBudgetAlertUseCase(categoryId = 2L, referenceDate = any()) }
    }
}
