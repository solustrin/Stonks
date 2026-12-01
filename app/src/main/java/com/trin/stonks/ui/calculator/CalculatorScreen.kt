package com.trin.stonks.ui.calculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trin.stonks.ui.components.StonksCard
import com.trin.stonks.ui.theme.StonksThemeTokens
import com.trin.stonks.utils.CalculationUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private data class CalcHistoryEntry(val expression: String, val result: String)

@Composable
fun CalculatorScreen(
    snackbarHostState: SnackbarHostState? = null,
    scope: CoroutineScope? = null,
    onUseAmountInTransaction: ((Double) -> Unit)? = null
) {
    var input by remember { mutableStateOf("0") }
    var previousInput by remember { mutableStateOf("") }
    var operator by remember { mutableStateOf("") }
    var isNewOperand by remember { mutableStateOf(true) }
    val history = remember { mutableStateListOf<CalcHistoryEntry>() }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val semanticColors = StonksThemeTokens.colors

    fun pushHistory(expression: String, result: String) {
        if (result != "Error") {
            history.add(0, CalcHistoryEntry(expression, result))
            if (history.size > 15) {
                history.removeAt(history.lastIndex)
            }
        }
    }

    fun applyQuickPercent(percentDelta: Double, label: String) {
        val current = input.toDoubleOrNull() ?: return
        val result = current * (1.0 + percentDelta / 100.0)
        val formatted = CalculationUtils.formatCalculatorNumber(result)
        pushHistory("$input $label", formatted)
        input = formatted
        isNewOperand = true
    }

    fun onAction(action: String) {
        when {
            action == "C" -> {
                input = "0"
                previousInput = ""
                operator = ""
                isNewOperand = true
            }
            action == "⌫" -> {
                if (input == "Error" || isNewOperand) {
                    input = "0"
                    isNewOperand = true
                } else if (input.length > 1) {
                    input = input.dropLast(1)
                    if (input == "-") input = "0"
                } else {
                    input = "0"
                    isNewOperand = true
                }
            }
            action == "±" -> {
                val value = input.toDoubleOrNull() ?: return
                input = CalculationUtils.formatCalculatorNumber(-value)
            }
            action == "%" -> {
                val current = input.toDoubleOrNull() ?: return
                input = CalculationUtils.formatCalculatorNumber(current / 100.0)
            }
            action in listOf("+", "-", "×", "÷") -> {
                if (input == "Error") {
                    input = "0"
                    previousInput = ""
                    operator = ""
                    return
                }
                if (operator.isNotEmpty() && !isNewOperand) {
                    val num1 = previousInput.toDoubleOrNull() ?: 0.0
                    val num2 = input.toDoubleOrNull() ?: 0.0
                    val result = CalculationUtils.evaluateBinaryOperation(num1, num2, operator)
                    if (result == null) {
                        input = "Error"
                        previousInput = ""
                        operator = ""
                        isNewOperand = true
                        return
                    }
                    val formatted = CalculationUtils.formatCalculatorNumber(result)
                    pushHistory("$previousInput $operator $input", formatted)
                    input = formatted
                    previousInput = formatted
                } else {
                    previousInput = input
                }
                operator = action
                isNewOperand = true
            }
            action == "=" -> {
                if (operator.isEmpty() || previousInput.isEmpty()) return
                val num1 = previousInput.toDoubleOrNull() ?: 0.0
                val num2 = input.toDoubleOrNull() ?: 0.0
                val result = CalculationUtils.evaluateBinaryOperation(num1, num2, operator)
                val formatted = if (result != null) {
                    CalculationUtils.formatCalculatorNumber(result)
                } else {
                    "Error"
                }
                pushHistory("$previousInput $operator $input", formatted)
                input = formatted
                previousInput = ""
                operator = ""
                isNewOperand = true
            }
            action == "." -> {
                if (isNewOperand || input == "Error") {
                    input = "0."
                    isNewOperand = false
                } else if (!input.contains(".")) {
                    input += "."
                }
            }
            else -> {
                if (isNewOperand || input == "0" || input == "Error") {
                    input = action
                    isNewOperand = false
                } else {
                    input += action
                }
            }
        }
    }

    val buttons = listOf(
        listOf("C", "⌫", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("±", "0", ".", "=")
    )

    val parsedAmount = input.toDoubleOrNull()?.takeIf { it > 0.0 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // History Tape (when calculations exist)
            if (history.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = "History",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        history.forEach { entry ->
                            Surface(
                                onClick = {
                                    input = entry.result
                                    isNewOperand = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "${entry.expression} = ${entry.result}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { history.clear() },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Clear History",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Modern Display Card
            StonksCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (previousInput.isNotEmpty()) "$previousInput $operator" else " ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = input,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onUseAmountInTransaction != null) {
                            FilledTonalButton(
                                enabled = parsedAmount != null,
                                onClick = {
                                    parsedAmount?.let { onUseAmountInTransaction(it) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Log Transaction", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                if (input != "Error") {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Calculator Result", input))
                                    if (snackbarHostState != null && scope != null) {
                                        scope.launch { snackbarHostState.showSnackbar("Copied $input") }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Quick Tax / Markup / Discount Business Shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple(6.0, "+6%", true),
                    Triple(8.0, "+8%", true),
                    Triple(10.0, "+10%", true),
                    Triple(20.0, "+20%", true),
                    Triple(-10.0, "-10%", false),
                    Triple(-20.0, "-20%", false)
                ).forEach { (pct, label, isAdd) ->
                    Surface(
                        onClick = { applyQuickPercent(pct, label) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAdd) semanticColors.profitContainer.copy(alpha = 0.65f) else semanticColors.expenseContainer.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            if (isAdd) semanticColors.profit.copy(alpha = 0.3f) else semanticColors.expense.copy(alpha = 0.3f)
                        )
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAdd) semanticColors.profit else semanticColors.expense,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            buttons.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { btn ->
                        val isEquals = btn == "="
                        val isOperator = btn in listOf("÷", "×", "-", "+")
                        val isClear = btn == "C"
                        val isUtil = btn in listOf("⌫", "%")

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAction(btn)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(18.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    isEquals -> MaterialTheme.colorScheme.primary
                                    isOperator -> MaterialTheme.colorScheme.primaryContainer
                                    isClear -> semanticColors.expenseContainer
                                    isUtil -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                contentColor = when {
                                    isEquals -> MaterialTheme.colorScheme.onPrimary
                                    isOperator -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isClear -> semanticColors.expense
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(text = btn, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
