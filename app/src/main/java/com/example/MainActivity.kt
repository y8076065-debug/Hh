package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccentOption
import com.example.data.DaylogRepository
import com.example.data.DaylogSnapshot
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromDaylog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.gum.GumTrackerScreen
import com.example.ui.history.HistoryCalendarScreen
import com.example.ui.home.HomeScreen
import com.example.ui.money.MoneyTrackerScreen
import com.example.ui.money.PasscodeVaultGate
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.DaylogTheme
import com.example.ui.theme.DaylogThemeTokens
import com.example.viewmodel.DaylogViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class DaylogDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    GUM("gum", "Gum", Icons.Rounded.BubbleChart, Icons.Outlined.BubbleChart),
    MONEY("money", "Money", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    HISTORY("history", "History", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DaylogRoot()
        }
    }
}

@Composable
private fun DaylogRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        DaylogTheme(darkTheme = true, accentOption = AccentOption.ELECTRIC_BLUE) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            DaylogAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email,
            )
        }
    }
}

@Composable
private fun DaylogAuthenticatedShell(
    currentUserId: String,
    userEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DaylogViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                DaylogViewModel(DaylogRepository(db), currentUserId)
            }
        },
    )

    val snapshotUiState by viewModel.snapshotState.collectAsStateWithLifecycle()
    val isMoneyUnlocked by viewModel.isMoneyUnlocked.collectAsStateWithLifecycle()
    val lastUndoAction by viewModel.lastUndoAction.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statsRange by viewModel.statsRange.collectAsStateWithLifecycle()
    val customStartKey by viewModel.customStartKey.collectAsStateWithLifecycle()
    val customEndKey by viewModel.customEndKey.collectAsStateWithLifecycle()

    val currentSnapshot = (snapshotUiState as? UiState.Success)?.data ?: DaylogSnapshot()
    val isDark = currentSnapshot.settings.parsedThemeMode == ThemeMode.DARK
    val accentOption = currentSnapshot.settings.parsedAccent

    var currentDest by remember { mutableStateOf(DaylogDestination.HOME) }
    var gumCustomAddTrigger by remember { mutableStateOf(false) }
    var moneyInitialAction by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Auto-lock on app pause/resume per configured inactivity timeout
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = currentDest != DaylogDestination.HOME) {
        currentDest = DaylogDestination.HOME
    }

    DaylogTheme(darkTheme = isDark, accentOption = accentOption) {
        val colors = DaylogThemeTokens.colors
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = colors.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = colors.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding(),
                        ) {
                            DaylogDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                val showLockBadge = dest == DaylogDestination.MONEY && !isMoneyUnlocked
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentDest = dest
                                        if (dest == DaylogDestination.MONEY && isMoneyUnlocked) {
                                            viewModel.markMoneyActivity()
                                        }
                                    },
                                    icon = {
                                        Box {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                            if (showLockBadge) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Locked",
                                                    tint = colors.accentSecondary,
                                                    modifier = Modifier
                                                        .size(11.dp)
                                                        .align(Alignment.TopEnd),
                                                )
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.accent,
                                        selectedTextColor = colors.accent,
                                        unselectedIconColor = colors.textTertiary,
                                        unselectedTextColor = colors.textTertiary,
                                        indicatorColor = colors.accentContainer,
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = colors.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Spacer(Modifier.height(16.dp))
                            DaylogDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDest = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        when (val state = snapshotUiState) {
                            UiState.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = colors.accent)
                                        Spacer(Modifier.height(12.dp))
                                        Text("Syncing your DAYLOG vault...", color = colors.textSecondary)
                                    }
                                }
                            }
                            is UiState.Error -> {
                                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.ErrorOutline,
                                        title = "Sync Interrupted",
                                        description = state.message,
                                        actionLabel = "Sign out",
                                        onAction = { signOutFromDaylog(credentialManager, scope) },
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val snap = state.data
                                val safePadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding(),
                                    bottom = innerPadding.calculateBottomPadding(),
                                )
                                AnimatedContent(
                                    targetState = currentDest,
                                    transitionSpec = {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                    },
                                    label = "main_nav",
                                ) { dest ->
                                    when (dest) {
                                        DaylogDestination.HOME -> HomeScreen(
                                            snapshot = snap,
                                            isMoneyUnlocked = isMoneyUnlocked,
                                            onQuickAddGum = { delta -> viewModel.quickAddGum(delta) },
                                            onOpenGumTracker = { currentDest = DaylogDestination.GUM },
                                            onOpenGumCustomAdd = {
                                                gumCustomAddTrigger = true
                                                currentDest = DaylogDestination.GUM
                                            },
                                            onOpenMoneySection = { action ->
                                                moneyInitialAction = action
                                                currentDest = DaylogDestination.MONEY
                                            },
                                            onLockMoney = { viewModel.lockMoney() },
                                            onOpenHistory = { currentDest = DaylogDestination.HISTORY },
                                            contentPadding = safePadding,
                                        )

                                        DaylogDestination.GUM -> GumTrackerScreen(
                                            entries = snap.gumEntries,
                                            dailyTarget = snap.settings.dailyGumTarget.toInt(),
                                            lastUndoAction = lastUndoAction,
                                            showCustomAddInitially = gumCustomAddTrigger,
                                            onDismissInitialCustom = { gumCustomAddTrigger = false },
                                            onAddGum = { delta, dk, note -> viewModel.quickAddGum(delta, dk, note) },
                                            onDeleteEntry = { viewModel.deleteGumEntry(it) },
                                            onUndo = { viewModel.undoLastGumAction() },
                                            onResetDate = { viewModel.resetGumForDate(it) },
                                            contentPadding = safePadding,
                                        )

                                        DaylogDestination.MONEY -> {
                                            if (!isMoneyUnlocked || snap.vault?.configured != true) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(
                                                            top = innerPadding.calculateTopPadding(),
                                                            bottom = innerPadding.calculateBottomPadding(),
                                                        ),
                                                ) {
                                                    PasscodeVaultGate(
                                                        vault = snap.vault,
                                                        isBusy = isBusy,
                                                        onSetup = { pin, q, a -> viewModel.setupPasscode(pin, q, a) },
                                                        onVerify = { pin, v -> viewModel.verifyPasscode(pin, v) },
                                                        onRecover = { ans, newPin, v -> viewModel.verifyRecoveryAndReset(ans, newPin, v) },
                                                    )
                                                }
                                            } else {
                                                MoneyTrackerScreen(
                                                    transactions = snap.transactions,
                                                    customCategories = snap.customCategories,
                                                    currency = snap.settings.parsedCurrency,
                                                    statsRange = statsRange,
                                                    customStartKey = customStartKey,
                                                    customEndKey = customEndKey,
                                                    isBusy = isBusy,
                                                    initialAction = moneyInitialAction,
                                                    onConsumeInitialAction = { moneyInitialAction = null },
                                                    onSetRange = { viewModel.setStatsRange(it) },
                                                    onSetCustomRange = { s, e -> viewModel.setCustomDateRange(s, e) },
                                                    onSaveTransaction = { type, amt, desc, cat, dk, note, id, done ->
                                                        viewModel.saveTransaction(type, amt, desc, cat, dk, note, id, done)
                                                    },
                                                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                                    onAddCategory = { name, kind, hex, done ->
                                                        viewModel.addCustomCategory(name, kind, hex, done)
                                                    },
                                                    onUserInteraction = { viewModel.markMoneyActivity() },
                                                    onLockNow = { viewModel.lockMoney() },
                                                    contentPadding = safePadding,
                                                )
                                            }
                                        }

                                        DaylogDestination.HISTORY -> HistoryCalendarScreen(
                                            snapshot = snap,
                                            isMoneyUnlocked = isMoneyUnlocked,
                                            onSaveDailyNote = { dk, content -> viewModel.saveDailyNote(dk, content) },
                                            onOpenMoneyToUnlock = { currentDest = DaylogDestination.MONEY },
                                            contentPadding = safePadding,
                                        )

                                        DaylogDestination.SETTINGS -> SettingsScreen(
                                            userEmail = userEmail,
                                            snapshot = snap,
                                            isMoneyUnlocked = isMoneyUnlocked,
                                            isBusy = isBusy,
                                            onUpdateSettings = { viewModel.updateSettings(it) },
                                            onChangePasscode = { cur, nxt, v -> viewModel.changePasscode(cur, nxt, v) },
                                            onOpenPasscodeSetup = { currentDest = DaylogDestination.MONEY },
                                            onLockMoney = { viewModel.lockMoney() },
                                            onResetGum = { viewModel.resetGumSection() },
                                            onResetMoney = { viewModel.resetMoneySection() },
                                            onClearAll = { viewModel.clearAllData() },
                                            onBuildGumCsv = { viewModel.buildGumCsv() },
                                            onBuildMoneyCsv = { viewModel.buildMoneyCsv() },
                                            onBuildFullJson = { viewModel.buildFullJson() },
                                            onParseBackup = { viewModel.parseBackupJson(it) },
                                            onImportBackup = { viewModel.importBackup(it) },
                                            onNotify = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            },
                                            onSignOut = {
                                                viewModel.lockMoney()
                                                signOutFromDaylog(credentialManager, scope)
                                            },
                                            contentPadding = safePadding,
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
}
