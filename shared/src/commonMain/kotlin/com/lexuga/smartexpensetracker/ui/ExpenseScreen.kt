package com.lexuga.smartexpensetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButtonDefaults.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ExpenseUiState
import com.lexuga.smartexpensetracker.ui.components.ScannedItemsDialog
import com.lexuga.smartexpensetracker.utils.formatCurrency
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ExpenseApp() {
    val viewModel: ExpenseViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsState()

    MaterialTheme {
        ExpenseScreen(
            state = state,
            onSendPrompt = viewModel::sendPrompt,
            onRequestDelete = viewModel::requestDeleteExpense,
            onConfirmDelete = viewModel::confirmDeleteExpense,
            onCancelDelete = viewModel::cancelDeleteExpense,
            onImageSelected = viewModel::processImage,
            onConfirmScannedItems = viewModel::onConfirmScannedItems,
            onDismissScannedItems = viewModel::onDismissScannedItems
        )
    }
}

@Composable
@Preview
fun Preview() {
    ExpenseScreen(
        state = ExpenseUiState(),
        {},
        {},
        {},
        {},
        {},
        {},
        {}
    )
}

@Composable
fun ExpenseScreen(
    state: ExpenseUiState,
    onSendPrompt: (String) -> Unit,
    onRequestDelete: (Expense) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onImageSelected: (ByteArray) -> Unit,
    onConfirmScannedItems: (List<Expense>) -> Unit,
    onDismissScannedItems: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var input by remember { mutableStateOf("") }
    val samplePrompt = listOf(
        "I spent 35 on gas today",
        "I spent 45 on utilities & 140 eating tacos",
        "How much have I spent."
    )

    state.pendingDeleteExpense?.let { expense ->
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text(text = "Confirm deletion.") },
            text = { Text(text = "Delete ${expense.description} : ${expense.amount} [${expense.currency}]") },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = "Delete")
                }
            },
            dismissButton = {
                Button(onClick = onCancelDelete) {
                    Text(text = "Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {

                    Column {
                        Text("KMP Smart Expense Agent")

                        ReceiptAttachmentButtons(
                            isLoading = state.isLoading,
                            onImageSelected = onImageSelected
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Total Spent (SqlDelight)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${state.totalSpent.formatCurrency()} USD",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    if (state.categoryTotals.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.categoryTotals.forEach { (cat, sum) ->
                                Text(
                                    text = "${cat.emoji} ${cat.label} : $$sum",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        samplePrompt.forEach { sample ->
                            AssistChip(
                                onClick = {
                                    input = sample
                                    onSendPrompt(sample)
                                },
                                enabled = !state.isLoading,
                                label = {
                                    Text(text = sample, style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = input,
                        onValueChange = { input = it },
                        enabled = !state.isLoading,
                        label = { Text(text = "Register a new expense or consult your finances") },
                        maxLines = 3
                    )

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isLoading && input.isNotBlank(),
                        onClick = {
                            onSendPrompt(input)
                            input = ""
                        }) {
                        Text(text = "Sent to agent")
                    }

                    state.errorMessage?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (state.aiReply.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.aiReply,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Text(
                        text = "Recent movements",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.expenses.isEmpty()) {
                        Text(
                            text = "There are no recorded expenses yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.expenses.forEach { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.category.emoji} ${item.description}",
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "${item.category.label} • ${item.dateLabel}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${item.amount}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )

                                        TextButton(onClick = { onRequestDelete(item) }) {
                                            Text(
                                                text = "X",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        state.scannedImageReview?.let { scannedImageReview ->
            ScannedItemsDialog(
                review = scannedImageReview,
                onConfirm = onConfirmScannedItems,
                onDismiss = onDismissScannedItems
            )
        }
    }
}

enum class ImageSource {
    CAMERA,
    GALLERY
}

interface MediaPickerLauncher {
    fun launch(source: ImageSource)
}

@Composable
expect fun rememberMediaPickerLauncher(
    maxDimension: Int = 1280,
    compressionQuality: Int = 80,
    onResult: (ByteArray?) -> Unit
): MediaPickerLauncher

@Composable
fun ReceiptAttachmentButtons(
    isLoading: Boolean,
    onImageSelected: (ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaPicker = rememberMediaPickerLauncher { bytes ->
        if (bytes != null) {
            onImageSelected(bytes)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = { mediaPicker.launch(ImageSource.CAMERA) },
            enabled = !isLoading,
            modifier = Modifier.weight(1f)
        ) {
            Text("📷 Camera")
        }

        OutlinedButton(
            onClick = { mediaPicker.launch(ImageSource.GALLERY) },
            enabled = !isLoading,
            modifier = Modifier.weight(1f)
        ) {
            Text("🖼️ Gallery")
        }
    }
}
