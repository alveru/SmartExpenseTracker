package com.lexuga.smartexpensetracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lexuga.smartexpensetracker.data.ai.ExpenseAgentResult
import com.lexuga.smartexpensetracker.data.ai.ExpenseAgentService
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ExpenseUiState
import com.lexuga.smartexpensetracker.domain.model.ScannedImageReview
import com.lexuga.smartexpensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val agent: ExpenseAgentService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExpenseUiState())
    val uiState: StateFlow<ExpenseUiState> = _uiState

    init {
        viewModelScope.launch {
            repository.observeExpenses().collect { list ->
                val total = list.sumOf { it.amount }
                val byCat = list.groupBy { it.category }
                    .mapValues { (_, items) -> items.sumOf { it.amount } }
                _uiState.update {
                    it.copy(
                        expenses = list,
                        totalSpent = total,
                        categoryTotals = byCat
                    )
                }
            }
        }
    }

    fun sendPrompt(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    aiReply = "Processing..."
                )
            }
            runCatching { agent.processInput(prompt) }
                .onSuccess { result ->
                    val replyText = when (result) {
                        is ExpenseAgentResult.ExpensesLogged -> "✅ Logged ${result.count} expenses(s)."
                        else -> (result as? ExpenseAgentResult.TextAnswer)?.message
                            ?: "Error while communicating with Gemini."
                    }
                    _uiState.update { it.copy(isLoading = false, aiReply = replyText) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            aiReply = "",
                            errorMessage = error.message ?: "Error while communicating with Gemini."
                        )
                    }
                }
        }
    }

    fun processImage(image: ByteArray) {

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    aiReply = "Uploading image...",
                    scannedImageReview = null,
                    errorMessage = null
                )
            }

            runCatching {
                agent.processImage(image)
            }.onSuccess { result ->
                when (result) {
                    is ExpenseAgentResult.ItemsDetectedFromImage -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                scannedImageReview = ScannedImageReview(
                                    imageBytes = image,
                                    items = result.items
                                )
                            )
                        }
                    }

                    else -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            aiReply = (result as? ExpenseAgentResult.TextAnswer)?.message
                                ?: "No items were detected in image."
                        )
                    }
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        aiReply = "Error while communicating with Gemini."
                    )
                }
            }
        }
    }

    fun onConfirmScannedItems(items: List<Expense>) {
        viewModelScope.launch(Dispatchers.IO) {

            _uiState.update {
                it.copy(
                    isLoading = true,
                    aiReply = "",
                    scannedImageReview = null
                )
            }
            items.forEach { expense ->
                repository.addExpense(expense)
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    aiReply = "Added ${items.size} items from receipt."
                )
            }
        }
    }

    fun onDismissScannedItems() {
        _uiState.update {
            it.copy(
                scannedImageReview = null,
                aiReply = "Ready."
            )
        }
    }

    fun requestDeleteExpense(expense: Expense) {
        _uiState.update {
            it.copy(
                pendingDeleteExpense = expense
            )
        }
    }

    fun confirmDeleteExpense() {
        val target = _uiState.value.pendingDeleteExpense ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteExpense(target.id)
            _uiState.update {
                it.copy(
                    pendingDeleteExpense = null,
                    aiReply = "Expense ${target.description} was deleted."
                )
            }

        }
    }

    fun cancelDeleteExpense() {
        _uiState.update {
            it.copy(
                pendingDeleteExpense = null,
            )
        }
    }
}