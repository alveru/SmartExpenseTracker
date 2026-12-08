package com.lexuga.smartexpensetracker.domain.model

import com.lexuga.smartexpensetracker.getCurrentDateInMillis
import kotlinx.serialization.Serializable

enum class ExpenseCategory(val label: String, val emoji: String) {
    FOOD("Food", "🍔"),
    TRANSPORT("Transportation", "⛽"),
    UTILITIES("Utilities", "💡"),
    HEALTH("Health", "💊"),
    ENTERTAINMENT("Entertainment", "🎬"),
    OTHER("Other", "📦")
}

@Serializable
data class Expense(
    val id: Long = 0,
    val description: String,
    val amount: Double,
    val currency: String = "USD",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val dateInMillis: Long = getCurrentDateInMillis(),
    val dateLabel: String
)
