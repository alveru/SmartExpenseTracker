package com.lexuga.smartexpensetracker.domain.repository

import com.lexuga.smartexpensetracker.domain.model.Expense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeExpenses(): Flow<List<Expense>>
    suspend fun getAllExpenses(): List<Expense>
    suspend fun getExpensesByRange(startMillis: Long, endExclusiveMillis: Long) : List<Expense>
    suspend fun addExpense(expense: Expense)
    suspend fun deleteExpense(id: Long)
}