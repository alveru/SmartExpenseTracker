package com.lexuga.smartexpensetracker.domain.model

data class ExpenseUiState(
    val expenses: List<Expense> = emptyList(),
    val totalSpent: Double = 0.0,
    val categoryTotals: Map<ExpenseCategory, Double> = emptyMap(),
    val aiReply: String = "Try typing: 'I spent 35 in gas & 14 in food today'",
    val isLoading: Boolean = false,
    val pendingDeleteExpense: Expense? = null, // Guardrail HITL before deleting an expense
    val errorMessage: String? = null
)