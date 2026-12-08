package com.lexuga.smartexpensetracker.data.local

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ExpenseCategory
import com.lexuga.smartexpensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SqlDelightExpenseRepository(
    database: ExpenseDatabase
) : ExpenseRepository {

    private val queries = database.expenseQueries

    override fun observeExpenses(): Flow<List<Expense>> =
        queries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows ->
                rows.map { row ->
                    Expense(
                        id = row.id,
                        description = row.description,
                        amount = row.amount,
                        currency = row.currency,
                        category = runCatching { ExpenseCategory.valueOf(row.category) }
                            .getOrDefault(ExpenseCategory.OTHER),
                        dateInMillis = row.dateInMillis,
                        dateLabel = row.dateLabel
                    )
                }
            }

    override suspend fun getAllExpenses(): List<Expense> =
        queries.selectAll().executeAsList().map { row ->
            Expense(
                id = row.id,
                description = row.description,
                amount = row.amount,
                currency = row.currency,
                category = runCatching { ExpenseCategory.valueOf(row.category) }
                    .getOrDefault(ExpenseCategory.OTHER),
                dateInMillis = row.dateInMillis,
                dateLabel = row.dateLabel
            )
        }

    override suspend fun addExpense(expense: Expense) {
        queries.insertExpense(
            description = expense.description,
            amount = expense.amount,
            currency = expense.currency,
            category = expense.category.name,
            dateInMillis = expense.dateInMillis,
            dateLabel = expense.dateLabel
        )
    }

    override suspend fun deleteExpense(id: Long) {
        queries.deleteById(id)
    }

    override suspend fun getExpensesByRange(
        startMillis: Long,
        endExclusiveMillis: Long
    ): List<Expense> =
        queries.getExpensesByRange(startMillis, endExclusiveMillis)
            .executeAsList()
            .map { it.toDomain() }

    private fun ExpenseEntity.toDomain() = Expense(
        id = id,
        description = description,
        amount = amount,
        currency = currency,
        category = runCatching { ExpenseCategory.valueOf(category) }
            .getOrDefault(ExpenseCategory.OTHER),
        dateInMillis = dateInMillis,
        dateLabel = dateLabel
    )
}