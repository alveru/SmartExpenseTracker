package com.lexuga.smartexpensetracker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ScannedImageReview
import com.lexuga.smartexpensetracker.utils.formatCurrency

@Composable
fun ScannedItemsDialog(
    review: ScannedImageReview,
    onConfirm: (List<Expense>) -> Unit,
    onDismiss: () -> Unit
) {
    // Decode image bytes to ImageBitmap once
    val imageBitmap = remember(review.imageBytes) {
        review.imageBytes.decodeToImageBitmap()
    }

    // All items are initially selected (true) so user can unselect the items not wanted
    val checkedStates = remember(review.items) {
        List(review.items.size) { true }.toMutableStateList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Detected Items",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                imageBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "Scanned image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Text(
                    text = "Please select which items would you like to add to your expenses:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                review.items.forEachIndexed { index, expense ->
                    val isChecked = checkedStates[index] ?: true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { checkedStates[index] = !isChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checkedStates[index] = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${expense.category.emoji} ${expense.description}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${expense.category.label} • ${expense.dateLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$${expense.amount} ${expense.currency}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            val selected = review.items.filterIndexed { index, _ -> checkedStates[index] }
            val totalSelected = ((selected.sumOf { it.amount } * 100).toLong() / 100.0)
            Button(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty()
            ) {
                Text("Add ${selected.size} (${totalSelected.formatCurrency()})")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
