package com.example.ui.money

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CategoryKind
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.DEFAULT_CATEGORIES
import com.example.data.DateAndFormat
import com.example.data.MoneyTransaction
import com.example.data.TransactionType
import com.example.ui.components.DaylogDatePickerDialog
import com.example.ui.theme.DaylogThemeTokens

@Composable
fun TransactionFormDialog(
    initialType: TransactionType,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
    editingTx: MoneyTransaction? = null,
    isBusy: Boolean = false,
    onSave: (
        type: TransactionType,
        amount: Double,
        description: String,
        category: String,
        dateKey: String,
        note: String,
        existingId: String?,
    ) -> Unit,
    onAddCustomCategory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    var type by remember(editingTx, initialType) {
        mutableStateOf(editingTx?.parsedType ?: initialType)
    }
    var amountText by remember(editingTx) {
        mutableStateOf(
            editingTx?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
        )
    }
    var description by remember(editingTx) { mutableStateOf(editingTx?.description ?: "") }
    var category by remember(editingTx) { mutableStateOf(editingTx?.category ?: "Food") }
    var dateKey by remember(editingTx) { mutableStateOf(editingTx?.dateKey ?: DateAndFormat.todayKey()) }
    var note by remember(editingTx) { mutableStateOf(editingTx?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val quickAmounts = remember(currency) {
        when (currency) {
            CurrencyOption.INR -> listOf(50, 100, 200, 500, 1000)
            CurrencyOption.JPY -> listOf(500, 1000, 2000, 5000)
            else -> listOf(10, 25, 50, 100, 250)
        }
    }

    val allCategories = remember(customCategories, type) {
        val customs = customCategories
            .filter { it.parsedKind == CategoryKind.BOTH || it.parsedKind.name == type.name }
            .map { it.name }
        (DEFAULT_CATEGORIES + customs).distinct()
    }

    if (showDatePicker) {
        DaylogDatePickerDialog(
            initialDateKey = dateKey,
            onDateSelected = { dateKey = it },
            onDismiss = { showDatePicker = false },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = when {
                    editingTx != null -> "Edit Transaction"
                    type == TransactionType.INCOME -> "Add Money"
                    else -> "Record Spending"
                },
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { type = TransactionType.INCOME },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (type == TransactionType.INCOME) colors.incomeContainer else colors.card,
                        border = BorderStroke(1.dp, if (type == TransactionType.INCOME) colors.income else colors.border),
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Text(
                                "Income (+)",
                                color = if (type == TransactionType.INCOME) colors.income else colors.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Surface(
                        onClick = { type = TransactionType.EXPENSE },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (type == TransactionType.EXPENSE) colors.expenseContainer else colors.card,
                        border = BorderStroke(1.dp, if (type == TransactionType.EXPENSE) colors.expense else colors.border),
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Text(
                                "Spend (-)",
                                color = if (type == TransactionType.EXPENSE) colors.expense else colors.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1 && filtered.length <= 12) {
                            amountText = filtered
                            error = null
                        }
                    },
                    label = { Text("Amount (${currency.symbol})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
                )

                // Quick-add amount chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickAmounts.forEach { amt ->
                        FilterChip(
                            selected = amountText == amt.toString(),
                            onClick = { amountText = amt.toString(); error = null },
                            label = { Text("${currency.symbol}$amt") },
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 120) { description = it; error = null } },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_description_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                    TextButton(onClick = onAddCustomCategory) {
                        Text("+ Custom", color = colors.accent, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    allCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${DateAndFormat.shortDateLabel(dateKey)} ($dateKey)")
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 400) note = it },
                    label = { Text("Optional notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (error != null) {
                    Text(error.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    when {
                        amt == null || amt <= 0.0 -> error = "Enter an amount greater than 0."
                        amt > 100_000_000.0 -> error = "Amount is too large."
                        description.trim().isEmpty() -> error = "Enter a short description."
                        else -> onSave(type, amt, description.trim(), category, dateKey, note.trim(), editingTx?.id)
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.INCOME) colors.income else colors.expense,
                ),
                modifier = Modifier.testTag("tx_save_button"),
            ) {
                Text(if (editingTx == null) "Save" else "Update", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}

@Composable
fun AddCategoryDialog(
    onSave: (name: String, kind: CategoryKind, colorHex: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var selectedHex by remember { mutableStateOf("#4F8CFF") }
    var error by remember { mutableStateOf<String?>(null) }
    val palette = listOf("#4F8CFF", "#9B72FF", "#2DD4BF", "#22C55E", "#F59E0B", "#F43F5E")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = { Text("New Custom Category", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) { name = it; error = null } },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_category_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                Text("COLOR TAG", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val parsed = Color(android.graphics.Color.parseColor(hex))
                        Surface(
                            onClick = { selectedHex = hex },
                            modifier = Modifier.size(34.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = parsed,
                            border = if (selectedHex == hex) BorderStroke(2.5.dp, Color.White) else null,
                        ) {}
                    }
                }
                if (error != null) Text(error.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) error = "Enter a category name."
                    else onSave(name.trim(), kind, selectedHex)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.testTag("custom_category_save"),
            ) { Text("Create", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}
