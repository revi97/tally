package com.rev.onenumber.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.util.AmountInputHelper

@Composable
fun MonthlyCapDialog(
    currentCapPaise: Long,
    localCurrency: AppCurrency,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember(currentCapPaise) {
        mutableStateOf(AmountInputHelper.fromPaise(currentCapPaise))
    }
    val parsedPaise = AmountInputHelper.toPaise(inputText)
    val canSave = inputText.isBlank() || parsedPaise > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Monthly spend cap",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set one optional guardrail in ${localCurrency.code} to see daily pace and month-end forecast.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1 && filtered.length <= 10) {
                            inputText = filtered
                        }
                    },
                    singleLine = true,
                    prefix = { Text("${localCurrency.symbol} ") },
                    placeholder = { Text("e.g. 25000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(if (inputText.isBlank()) 0L else parsedPaise)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (currentCapPaise > 0L) {
                    TextButton(
                        onClick = {
                            onSave(0L)
                            onDismiss()
                        }
                    ) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
