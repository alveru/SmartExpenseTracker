package com.lexuga.smartexpensetracker.domain.model

data class ExpenseUiState(
    val expenses: List<Expense> = emptyList(),
    val totalSpent: Double = 0.0,
    val categoryTotals: Map<ExpenseCategory, Double> = emptyMap(),
    val aiReply: String = "Try typing: 'I spent 35 in gas & 14 in food today'",
    val isLoading: Boolean = false,
    val pendingDeleteExpense: Expense? = null, // Guardrail HITL before deleting an expense
    val errorMessage: String? = null,
    val scannedImageReview: ScannedImageReview? = null
)

data class ScannedImageReview(
    val imageBytes: ByteArray,
    val items: List<Expense>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as ScannedImageReview

        if (!imageBytes.contentEquals(other.imageBytes)) return false
        if (items != other.items) return false

        return true
    }

    override fun hashCode(): Int {
        var result = imageBytes.contentHashCode()
        result = 31 * result + items.hashCode()
        return result
    }
}