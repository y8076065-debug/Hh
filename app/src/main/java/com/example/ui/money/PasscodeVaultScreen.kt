package com.example.ui.money

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RECOVERY_QUESTIONS
import com.example.data.SecurityVault
import com.example.ui.components.DaylogCard
import com.example.ui.components.PillButton
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class VaultMode {
    UNLOCK,
    RECOVERY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasscodeVaultGate(
    vault: SecurityVault?,
    isBusy: Boolean,
    onSetup: suspend (passcode: String, question: String, answer: String) -> Result<Unit>,
    onVerify: suspend (candidate: String, vault: SecurityVault) -> Boolean,
    onRecover: suspend (answer: String, newPin: String, vault: SecurityVault) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val colors = DaylogThemeTokens.colors
    if (vault == null || !vault.configured) {
        PasscodeSetupScreen(
            isBusy = isBusy,
            onSetup = onSetup,
            modifier = modifier,
        )
    } else {
        var mode by remember { mutableStateOf(VaultMode.UNLOCK) }
        AnimatedContent(targetState = mode, label = "vault_mode", modifier = modifier) { m ->
            when (m) {
                VaultMode.UNLOCK -> PasscodeUnlockScreen(
                    vault = vault,
                    onVerify = onVerify,
                    onForgot = { mode = VaultMode.RECOVERY },
                )
                VaultMode.RECOVERY -> PasscodeRecoveryScreen(
                    vault = vault,
                    isBusy = isBusy,
                    onRecover = onRecover,
                    onBack = { mode = VaultMode.UNLOCK },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasscodeSetupScreen(
    isBusy: Boolean,
    onSetup: suspend (passcode: String, question: String, answer: String) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val colors = DaylogThemeTokens.colors
    val scope = rememberCoroutineScope()
    var pinLength by remember { mutableIntStateOf(4) }
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var selectedQuestion by remember { mutableStateOf(RECOVERY_QUESTIONS.first()) }
    var questionMenuOpen by remember { mutableStateOf(false) }
    var recoveryAnswer by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(listOf(colors.accent, colors.accentSecondary))
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Text(
            text = "Protect Your Money Vault",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Create a 4–6 digit privacy passcode. It is hashed with PBKDF2-HMAC-SHA256 and never stored in plain text.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )

        DaylogCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PASSCODE LENGTH",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 5, 6).forEach { len ->
                    PillButton(
                        text = "$len digits",
                        selected = pinLength == len,
                        onClick = {
                            pinLength = len
                            firstPin = firstPin.take(len)
                            confirmPin = confirmPin.take(len)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = firstPin,
                onValueChange = { input ->
                    if (input.length <= pinLength && input.all { it.isDigit() }) {
                        firstPin = input
                        errorText = null
                    }
                },
                label = { Text("Enter $pinLength-digit passcode") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_passcode_input"),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { input ->
                    if (input.length <= pinLength && input.all { it.isDigit() }) {
                        confirmPin = input
                        errorText = null
                    }
                },
                label = { Text("Confirm passcode") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_passcode_confirm"),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "RECOVERY QUESTION",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            ExposedDropdownMenuBox(
                expanded = questionMenuOpen,
                onExpandedChange = { questionMenuOpen = it },
            ) {
                OutlinedTextField(
                    value = selectedQuestion,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = questionMenuOpen) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = questionMenuOpen,
                    onDismissRequest = { questionMenuOpen = false },
                ) {
                    RECOVERY_QUESTIONS.forEach { q ->
                        DropdownMenuItem(
                            text = { Text(q) },
                            onClick = {
                                selectedQuestion = q
                                questionMenuOpen = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = recoveryAnswer,
                onValueChange = {
                    recoveryAnswer = it
                    errorText = null
                },
                label = { Text("Recovery answer") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_recovery_answer"),
            )
            if (errorText != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorText.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    when {
                        firstPin.length != pinLength -> errorText = "Enter exactly $pinLength digits."
                        firstPin != confirmPin -> errorText = "Passcodes do not match."
                        recoveryAnswer.trim().length < 2 -> errorText = "Enter a recovery answer (min 2 characters)."
                        else -> scope.launch {
                            val res = onSetup(firstPin, selectedQuestion, recoveryAnswer)
                            if (res.isFailure) errorText = res.exceptionOrNull()?.message ?: "Could not save passcode"
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("setup_passcode_save"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Create Passcode & Unlock", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        Text(
            text = "Note: This passcode adds an in-app privacy lock on top of your Google account authentication and per-user Firestore cloud security rules.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun PasscodeUnlockScreen(
    vault: SecurityVault,
    onVerify: suspend (candidate: String, vault: SecurityVault) -> Boolean,
    onForgot: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    val scope = rememberCoroutineScope()
    val requiredLen = vault.passcodeLength.toInt().coerceIn(4, 6)
    var entered by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    fun triggerVerify(pin: String) {
        if (isChecking) return
        isChecking = true
        scope.launch {
            val ok = onVerify(pin, vault)
            isChecking = false
            if (!ok) {
                errorText = "Incorrect passcode. Try again."
                entered = ""
                listOf(-18f, 18f, -12f, 12f, 0f).forEach { target ->
                    shakeOffset.animateTo(target, tween(45))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.14f))
                .border(1.dp, colors.accent.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Money Vault Locked",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Enter your $requiredLen-digit passcode to view balances and graphs",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))

        // PIN Dots
        Row(
            modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(requiredLen) { idx ->
                val filled = idx < entered.length
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (filled) colors.accent else colors.cardElevated)
                        .border(
                            width = 1.5.dp,
                            color = if (filled) colors.accent else colors.border,
                            shape = CircleShape,
                        )
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            when {
                isChecking -> CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                errorText != null -> Text(errorText.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(18.dp))

        // Numeric Keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(Modifier.size(72.dp))
                            "DEL" -> Surface(
                                onClick = {
                                    if (entered.isNotEmpty()) {
                                        entered = entered.dropLast(1)
                                        errorText = null
                                    }
                                },
                                modifier = Modifier.size(72.dp).testTag("keypad_delete"),
                                shape = CircleShape,
                                color = colors.card,
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = "Delete digit",
                                        tint = colors.textPrimary,
                                    )
                                }
                            }
                            else -> Surface(
                                onClick = {
                                    if (!isChecking && entered.length < requiredLen) {
                                        entered += key
                                        errorText = null
                                        if (entered.length == requiredLen) triggerVerify(entered)
                                    }
                                },
                                modifier = Modifier.size(72.dp).testTag("keypad_$key"),
                                shape = CircleShape,
                                color = colors.cardElevated,
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 24.sp,
                                        ),
                                        color = colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        TextButton(onClick = onForgot, modifier = Modifier.testTag("forgot_passcode_button")) {
            Text("Forgot passcode? Recover access", color = colors.accent)
        }
    }
}

@Composable
private fun PasscodeRecoveryScreen(
    vault: SecurityVault,
    isBusy: Boolean,
    onRecover: suspend (answer: String, newPin: String, vault: SecurityVault) -> Result<Unit>,
    onBack: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    val scope = rememberCoroutineScope()
    var answer by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    val targetLen = vault.passcodeLength.toInt().coerceIn(4, 6)
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DaylogCard(modifier = Modifier.fillMaxWidth()) {
            Text("Recover Vault Access", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(vault.recoveryQuestion, style = MaterialTheme.typography.bodyMedium, color = colors.accent)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it; errorText = null },
                label = { Text("Your recovery answer") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = newPin,
                onValueChange = {
                    if (it.length <= targetLen && it.all { ch -> ch.isDigit() }) {
                        newPin = it
                        errorText = null
                    }
                },
                label = { Text("New $targetLen-digit passcode") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorText != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorText.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (answer.isBlank()) errorText = "Enter your recovery answer."
                    else if (newPin.length != targetLen) errorText = "Enter exactly $targetLen digits."
                    else scope.launch {
                        val res = onRecover(answer, newPin, vault)
                        if (res.isFailure) errorText = res.exceptionOrNull()?.message ?: "Recovery failed"
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            ) {
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Verify & Reset Passcode", color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back to Keypad", color = colors.textSecondary)
            }
        }
    }
}
