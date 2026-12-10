package com.lexuga.smartexpensetracker.testing

import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeExpenseRepository(
    initial: List<Expense> = emptyList(),
) : ExpenseRepository {

    private val state = MutableStateFlow(initial)
    val expenses: List<Expense> get() = state.value

    override fun observeExpenses(): Flow<List<Expense>> = state

    override suspend fun getAllExpenses(): List<Expense> = state.value

    override suspend fun getExpensesByRange(
        startMillis: Long,
        endExclusiveMillis: Long
    ): List<Expense> =
        state.value.filter { it.dateInMillis in startMillis..<endExclusiveMillis }
            .sortedByDescending { it.dateInMillis }

    override suspend fun addExpense(expense: Expense) {
        state.value += expense
    }

    override suspend fun deleteExpense(id: Long) {
        state.value = state.value.filterNot { it.id == id }
    }
}