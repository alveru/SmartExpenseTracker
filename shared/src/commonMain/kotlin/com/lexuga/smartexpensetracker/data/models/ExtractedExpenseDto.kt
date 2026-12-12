package com.lexuga.smartexpensetracker.data.models

import com.lexuga.smartexpensetracker.domain.model.ExpenseCategory
import kotlinx.serialization.Serializable

@Serializable
data class ExtractedExpenseDto(
    val description: String,
    val amount: Double,
    val currency: String = "MXN",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val date: String? = null
)