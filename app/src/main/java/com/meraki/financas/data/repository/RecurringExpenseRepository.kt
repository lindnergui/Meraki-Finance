package com.meraki.financas.data.repository

import com.meraki.financas.data.local.dao.RecurringExpenseDao
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import kotlinx.coroutines.flow.Flow

class RecurringExpenseRepository(
    private val recurringExpenseDao: RecurringExpenseDao
) {
    fun observeAll(): Flow<List<RecurringExpenseEntity>> =
        recurringExpenseDao.observeAll()

    suspend fun getAllSnapshot(): List<RecurringExpenseEntity> =
        recurringExpenseDao.getAllSnapshot()

    suspend fun getActiveSnapshot(): List<RecurringExpenseEntity> =
        recurringExpenseDao.getActiveSnapshot()

    suspend fun getById(id: Long): RecurringExpenseEntity? =
        recurringExpenseDao.getById(id)

    suspend fun create(
        name: String,
        amountCents: Long,
        categoryId: Long,
        subcategoryId: Long?,
        dayOfMonth: Int,
        notes: String? = null,
        isActive: Boolean = true
    ): Long {
        require(name.isNotBlank()) { "Informe o nome da despesa fixa." }
        require(amountCents > 0L) { "O valor deve ser maior que zero." }
        return recurringExpenseDao.insert(
            RecurringExpenseEntity(
                name = name.trim(),
                amountCents = amountCents,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                dayOfMonth = dayOfMonth.coerceIn(1, 31),
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                isActive = isActive
            )
        )
    }

    suspend fun update(expense: RecurringExpenseEntity) {
        require(expense.name.isNotBlank()) { "Informe o nome da despesa fixa." }
        require(expense.amountCents > 0L) { "O valor deve ser maior que zero." }
        recurringExpenseDao.update(
            expense.copy(
                name = expense.name.trim(),
                dayOfMonth = expense.dayOfMonth.coerceIn(1, 31),
                notes = expense.notes?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun setActive(id: Long, isActive: Boolean) {
        recurringExpenseDao.setActive(id = id, isActive = isActive)
    }

    suspend fun deleteById(id: Long) {
        recurringExpenseDao.deleteById(id)
    }
}
