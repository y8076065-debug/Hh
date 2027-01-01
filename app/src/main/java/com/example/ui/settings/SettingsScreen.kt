package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AUTO_LOCK_OPTIONS
import com.example.data.AccentOption
import com.example.data.CurrencyOption
import com.example.data.DateAndFormat
import com.example.data.DaylogSnapshot
import com.example.data.ParsedBackup
import com.example.data.SecurityVault
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DaylogCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SoftPurple
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    userEmail: String?,
    snapshot: DaylogSnapshot,
    isMoneyUnlocked: Boolean,
    isBusy: Boolean,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onChangePasscode: suspend (current: String, next: String, vault: SecurityVault) -> Result<Unit>,
    onOpenPasscodeSetup: () -> Unit,
    onLockMoney: () -> Unit,
    onResetGum: () -> Unit,
    onResetMoney: () -> Unit,
    onClearAll: () -> Unit,
    onBuildGumCsv: () -> String,
    onBuildMoneyCsv: () -> String,
    onBuildFullJson: () -> String,
    onParseBackup: (String) -> Result<ParsedBackup>,
    onImportBackup: (ParsedBackup) -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = DaylogThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = snapshot.settings
    val isDark = settings.parsedThemeMode == ThemeMode.DARK

    var showGoalDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showResetGumConfirm by remember { mutableStateOf(false) }
    var showResetMoneyConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var pendingBackup by remember { mutableStateOf<ParsedBackup?>(null) }

    var pendingExportContent by remember { mutableStateOf<String?>(null) }
    var pendingExportLabel by remember { mutableStateOf("") }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        val payload = pendingExportContent
        pendingExportContent = null
        if (uri != null && payload != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                    }.isSuccess
                }
                onNotify(if (ok) "$pendingExportLabel exported successfully" else "Export failed")
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val payload = pendingExportContent
        pendingExportContent = null
        if (uri != null && payload != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                    }.isSuccess
                }
                onNotify(if (ok) "Full DAYLOG JSON backup saved" else "Backup export failed")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    onNotify("Could not read selected backup file")
                } else {
                    val parsed = onParseBackup(raw)
                    if (parsed.isSuccess) {
                        pendingBackup = parsed.getOrThrow()
                    } else {
                        onNotify(parsed.exceptionOrNull()?.message ?: "Invalid backup JSON")
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        GoalsDialog(
            currentGumTarget = settings.dailyGumTarget.toInt(),
            currentSpendLimit = settings.dailySpendLimit,
            currencySymbol = settings.parsedCurrency.symbol,
            onSave = { gumT, spendL ->
                onUpdateSettings { it.copy(dailyGumTarget = gumT.toLong(), dailySpendLimit = spendL) }
                showGoalDialog = false
                onNotify("Daily goals updated")
            },
            onDismiss = { showGoalDialog = false },
        )
    }

    if (showChangePinDialog && snapshot.vault != null) {
        ChangePasscodeDialog(
            vault = snapshot.vault,
            isBusy = isBusy,
            onChange = onChangePasscode,
            onDismiss = { showChangePinDialog = false },
        )
    }

    pendingBackup?.let { parsed ->
        ConfirmDialog(
            title = "Restore Backup?",
            message = "Found ${parsed.gumEntries.size} gum logs, ${parsed.transactions.size} transactions, ${parsed.categories.size} categories, and ${parsed.notes.size} daily notes. Existing records will be preserved.",
            confirmText = "Restore",
            onConfirm = {
                onImportBackup(parsed)
                pendingBackup = null
            },
            onDismiss = { pendingBackup = null },
        )
    }

    if (showResetGumConfirm) {
        ConfirmDialog(
            title = "Reset Chewing Gum Section?",
            message = "Permanently delete all ${snapshot.gumEntries.size} chewing gum entries?",
            confirmText = "Reset Gum",
            destructive = true,
            onConfirm = { onResetGum(); showResetGumConfirm = false },
            onDismiss = { showResetGumConfirm = false },
        )
    }
    if (showResetMoneyConfirm) {
        ConfirmDialog(
            title = "Reset Money Section?",
            message = "Permanently delete all ${snapshot.transactions.size} transactions and custom categories?",
            confirmText = "Reset Money",
            destructive = true,
            onConfirm = { onResetMoney(); showResetMoneyConfirm = false },
            onDismiss = { showResetMoneyConfirm = false },
        )
    }
    if (showClearAllConfirm) {
        ConfirmDialog(
            title = "Clear ALL DAYLOG Data?",
            message = "This permanently deletes all gum logs, money transactions, custom categories, and daily notes. Your passcode vault stays intact.",
            confirmText = "Clear All",
            destructive = true,
            onConfirm = { onClearAll(); showClearAllConfirm = false },
            onDismiss = { showClearAllConfirm = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Text("Customize theme, currency, security & backups", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }

        // Appearance
        item {
            SectionHeader(title = "Appearance", subtitle = "Dark obsidian default or crisp light mode")
            Spacer(Modifier.height(8.dp))
            DaylogCard(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = colors.accent)
                        Column {
                            Text("Dark Theme", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(if (isDark) "Deep charcoal obsidian" else "Clean daylight mode", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                    Switch(
                        checked = isDark,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(themeMode = if (checked) ThemeMode.DARK.name else ThemeMode.LIGHT.name) }
                        },
                        modifier = Modifier.testTag("settings_dark_theme_switch"),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("Accent Color", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val accentColors = listOf(
                        AccentOption.ELECTRIC_BLUE to ElectricBlue,
                        AccentOption.SOFT_PURPLE to SoftPurple,
                        AccentOption.MINT_PULSE to MintPulse,
                        AccentOption.SOLAR_AMBER to SolarAmber,
                    )
                    accentColors.forEach { (option, swatch) ->
                        val selected = settings.parsedAccent == option
                        Surface(
                            onClick = { onUpdateSettings { it.copy(accentColor = option.name) } },
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = swatch,
                            border = if (selected) BorderStroke(3.dp, colors.textPrimary) else BorderStroke(1.dp, colors.border),
                        ) {}
                    }
                }
            }
        }

        // Currency & Goals
        item {
            SectionHeader(title = "Currency & Daily Goals", subtitle = "Default INR (₹)")
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Text("DISPLAY CURRENCY", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CurrencyOption.entries.forEach { curr ->
                        FilterChip(
                            selected = settings.parsedCurrency == curr,
                            onClick = { onUpdateSettings { it.copy(currencyCode = curr.code) } },
                            label = { Text("${curr.code} (${curr.symbol})") },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Gum Target: ${settings.dailyGumTarget}/day", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            "Spend Limit: ${DateAndFormat.formatMoney(settings.dailySpendLimit, settings.parsedCurrency)}/day",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    OutlinedButton(onClick = { showGoalDialog = true }, shape = RoundedCornerShape(12.dp)) {
                        Text("Edit Goals")
                    }
                }
            }
        }

        // Passcode & Vault Security
        item {
            SectionHeader(title = "Money Vault Security", subtitle = "Privacy passcode with salted PBKDF2 hashing")
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = colors.accentSecondary)
                    Text(
                        text = if (snapshot.vault?.configured == true) "Passcode configured (${snapshot.vault.passcodeLength} digits)" else "Not set up yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "This passcode protects privacy inside the app and is stored as a salted PBKDF2 hash. Account access is separately enforced via Google Sign-In and Firestore security rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Text("AUTO-LOCK INACTIVITY", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AUTO_LOCK_OPTIONS.forEach { (sec, label) ->
                        FilterChip(
                            selected = settings.autoLockSeconds == sec.toLong(),
                            onClick = { onUpdateSettings { it.copy(autoLockSeconds = sec.toLong()) } },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (snapshot.vault?.configured == true) showChangePinDialog = true
                            else onOpenPasscodeSetup()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentSecondary),
                    ) {
                        Text(if (snapshot.vault?.configured == true) "Change Passcode" else "Set Passcode", color = Color.White)
                    }
                    if (isMoneyUnlocked) {
                        OutlinedButton(
                            onClick = onLockMoney,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lock")
                        }
                    }
                }
            }
        }

        // Export & Backup
        item {
            SectionHeader(title = "Export & Backup", subtitle = "Download CSV spreadsheets or full JSON backup")
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            pendingExportContent = onBuildGumCsv()
                            pendingExportLabel = "Gum CSV"
                            saveCsvLauncher.launch("daylog_gum_${DateAndFormat.todayKey()}.csv")
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gum CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!isMoneyUnlocked) {
                                onNotify("Unlock Money section first to export finance data")
                            } else {
                                pendingExportContent = onBuildMoneyCsv()
                                pendingExportLabel = "Money CSV"
                                saveCsvLauncher.launch("daylog_money_${DateAndFormat.todayKey()}.csv")
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Money CSV")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            pendingExportContent = onBuildFullJson()
                            pendingExportLabel = "JSON Backup"
                            saveJsonLauncher.launch("daylog_backup_${DateAndFormat.todayKey()}.json")
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export JSON", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import JSON")
                    }
                }
            }
        }

        // Data Management & Reset
        item {
            SectionHeader(title = "Data Management", subtitle = "Reset sections or clear everything")
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showResetGumConfirm = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Reset Gum", color = colors.warning) }
                    OutlinedButton(
                        onClick = {
                            if (!isMoneyUnlocked) onNotify("Unlock Money section first to reset it")
                            else showResetMoneyConfirm = true
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Reset Money", color = colors.warning) }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!isMoneyUnlocked) onNotify("Unlock Money section first to clear all data")
                        else showClearAllConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.expense.copy(alpha = 0.5f)),
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = colors.expense, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear All Data", color = colors.expense)
                }
            }
        }

        // Account
        item {
            DaylogCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Signed in account", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        Text(userEmail ?: "Google Account", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign out")
                    }
                }
            }
        }
    }
}

@Composable
private fun DaylogCard(
    verticalArrangement: Arrangement.Vertical,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    com.example.ui.components.DaylogCard {
        Column(verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
private fun GoalsDialog(
    currentGumTarget: Int,
    currentSpendLimit: Double,
    currencySymbol: String,
    onSave: (Int, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    var gumText by remember { mutableStateOf(currentGumTarget.toString()) }
    var spendText by remember { mutableStateOf(if (currentSpendLimit % 1.0 == 0.0) currentSpendLimit.toLong().toString() else currentSpendLimit.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = { Text("Configure Daily Goals", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = gumText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) gumText = it },
                    label = { Text("Daily chewing gum target (1–100)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = spendText,
                    onValueChange = { s ->
                        val f = s.filter { it.isDigit() || it == '.' }
                        if (f.count { it == '.' } <= 1) spendText = f
                    },
                    label = { Text("Daily spending limit ($currencySymbol)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val g = gumText.toIntOrNull()
                    val s = spendText.toDoubleOrNull()
                    if (g == null || g !in 1..100) error = "Gum target must be 1–100."
                    else if (s == null || s < 0.0) error = "Enter a valid spending limit."
                    else onSave(g, s)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}

@Composable
private fun ChangePasscodeDialog(
    vault: SecurityVault,
    isBusy: Boolean,
    onChange: suspend (current: String, next: String, vault: SecurityVault) -> Result<Unit>,
    onDismiss: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    val scope = rememberCoroutineScope()
    val len = vault.passcodeLength.toInt().coerceIn(4, 6)
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = { Text("Change Passcode", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= len && it.all { c -> c.isDigit() }) { currentPin = it; error = null } },
                    label = { Text("Current $len-digit passcode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) { newPin = it; error = null } },
                    label = { Text("New passcode (4–6 digits)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (currentPin.length != len) error = "Enter your current $len-digit passcode."
                    else if (newPin.length !in 4..6) error = "New passcode must be 4–6 digits."
                    else scope.launch {
                        val res = onChange(currentPin, newPin, vault)
                        if (res.isSuccess) onDismiss()
                        else error = res.exceptionOrNull()?.message ?: "Could not update passcode"
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentSecondary),
            ) { Text("Update", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}
