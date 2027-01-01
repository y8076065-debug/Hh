package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnalyticsEngine
import com.example.data.BackupManager
import com.example.data.CategoryKind
import com.example.data.CustomCategory
import com.example.data.DailyNote
import com.example.data.DateAndFormat
import com.example.data.DaylogRepository
import com.example.data.DaylogSnapshot
import com.example.data.GumEntry
import com.example.data.GumStats
import com.example.data.MoneyStats
import com.example.data.MoneyTransaction
import com.example.data.ParsedBackup
import com.example.data.PasscodeHasher
import com.example.data.SecurityVault
import com.example.data.StatsRange
import com.example.data.StreakStats
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UndoGumAction
import com.example.data.UserSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DaylogViewModel(
    private val repository: DaylogRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    private val _isMoneyUnlocked = MutableStateFlow(false)
    val isMoneyUnlocked: StateFlow<Boolean> = _isMoneyUnlocked.asStateFlow()

    private val _lastUndoAction = MutableStateFlow<UndoGumAction?>(null)
    val lastUndoAction: StateFlow<UndoGumAction?> = _lastUndoAction.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statsRange = MutableStateFlow(StatsRange.LAST_30)
    val statsRange: StateFlow<StatsRange> = _statsRange.asStateFlow()

    private val _customStartKey = MutableStateFlow(DateAndFormat.shiftDateKey(DateAndFormat.todayKey(), -29))
    val customStartKey: StateFlow<String> = _customStartKey.asStateFlow()

    private val _customEndKey = MutableStateFlow(DateAndFormat.todayKey())
    val customEndKey: StateFlow<String> = _customEndKey.asStateFlow()

    private var autoLockJob: Job? = null
    private var lastActivityMillis: Long = System.currentTimeMillis()
    private var lastGumWriteMillis: Long = 0L

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    private val combinedDataFlow = combine(
        repository.observeSettings(currentUserId),
        repository.observeVault(currentUserId),
        repository.observeGumEntries(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeCategories(currentUserId),
    ) { settingsPair, vault, gum, tx, cats ->
        DaylogSnapshot(
            settings = settingsPair.first,
            settingsExists = settingsPair.second,
            vault = vault,
            gumEntries = gum,
            transactions = tx,
            customCategories = cats,
        )
    }.combine(repository.observeDailyNotes(currentUserId)) { snap, notes ->
        snap.copy(dailyNotes = notes)
    }

    val snapshotState: StateFlow<UiState<DaylogSnapshot>> = combinedDataFlow
        .map<DaylogSnapshot, UiState<DaylogSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreOrRethrow()
            emit(UiState.Error(root.message ?: "Unable to sync your DAYLOG data."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val currentSnapshot: DaylogSnapshot
        get() = (snapshotState.value as? UiState.Success)?.data ?: DaylogSnapshot()

    fun computeGumStats(entries: List<GumEntry>): GumStats =
        AnalyticsEngine.computeGumStats(entries)

    fun computeMoneyStats(
        transactions: List<MoneyTransaction>,
        range: StatsRange,
        customStart: String,
        customEnd: String,
    ): MoneyStats = AnalyticsEngine.computeMoneyStats(transactions, range, customStart, customEnd)

    fun computeStreaks(snap: DaylogSnapshot): StreakStats =
        AnalyticsEngine.computeStreaks(snap.gumEntries, snap.transactions, snap.dailyNotes)

    // --- PASSCODE & AUTO-LOCK ---
    fun markMoneyActivity() {
        lastActivityMillis = System.currentTimeMillis()
        if (_isMoneyUnlocked.value) scheduleAutoLock()
    }

    fun onAppBackgrounded() {
        if (!_isMoneyUnlocked.value) return
        val timeout = currentSnapshot.settings.autoLockSeconds
        if (timeout == 0L) lockMoney()
    }

    fun onAppForegrounded() {
        if (!_isMoneyUnlocked.value) return
        val timeout = currentSnapshot.settings.autoLockSeconds
        val elapsedSec = (System.currentTimeMillis() - lastActivityMillis) / 1000L
        if (timeout == 0L || elapsedSec >= timeout) {
            lockMoney()
        } else {
            scheduleAutoLock()
        }
    }

    private fun scheduleAutoLock() {
        autoLockJob?.cancel()
        val timeoutSec = currentSnapshot.settings.autoLockSeconds
        if (timeoutSec <= 0L) return
        autoLockJob = viewModelScope.launch {
            delay(timeoutSec * 1000L)
            lockMoney()
        }
    }

    fun lockMoney() {
        autoLockJob?.cancel()
        _isMoneyUnlocked.value = false
    }

    suspend fun setupPasscode(
        passcode: String,
        question: String,
        answer: String,
    ): Result<Unit> {
        _isBusy.value = true
        return try {
            val exists = currentSnapshot.vault != null
            val result = withContext(Dispatchers.Default) {
                repository.saveVault(currentUserId, passcode, question, answer, exists)
            }
            if (result.isSuccess) {
                _isMoneyUnlocked.value = true
                lastActivityMillis = System.currentTimeMillis()
                scheduleAutoLock()
                _toastMessages.tryEmit("Money vault secured")
            } else {
                _toastMessages.tryEmit(result.exceptionOrNull()?.message ?: "Could not save passcode")
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun verifyPasscode(candidate: String, vault: SecurityVault): Boolean {
        val ok = withContext(Dispatchers.Default) {
            PasscodeHasher.verifySecret(candidate, vault.passcodeHash, vault.passcodeSalt)
        }
        if (ok) {
            _isMoneyUnlocked.value = true
            lastActivityMillis = System.currentTimeMillis()
            scheduleAutoLock()
        }
        return ok
    }

    suspend fun verifyRecoveryAndReset(
        answer: String,
        newPasscode: String,
        vault: SecurityVault,
    ): Result<Unit> {
        _isBusy.value = true
        return try {
            val normalized = PasscodeHasher.normalizeAnswer(answer)
            val matched = withContext(Dispatchers.Default) {
                PasscodeHasher.verifySecret(normalized, vault.recoveryAnswerHash, vault.recoveryAnswerSalt)
            }
            if (!matched) {
                return Result.failure(IllegalArgumentException("Recovery answer does not match."))
            }
            val result = withContext(Dispatchers.Default) {
                repository.updatePasscodeOnly(currentUserId, newPasscode)
            }
            if (result.isSuccess) {
                _isMoneyUnlocked.value = true
                lastActivityMillis = System.currentTimeMillis()
                scheduleAutoLock()
                _toastMessages.tryEmit("Passcode reset & unlocked")
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun changePasscode(
        currentPasscode: String,
        newPasscode: String,
        vault: SecurityVault,
    ): Result<Unit> {
        _isBusy.value = true
        return try {
            val matched = withContext(Dispatchers.Default) {
                PasscodeHasher.verifySecret(currentPasscode, vault.passcodeHash, vault.passcodeSalt)
            }
            if (!matched) {
                return Result.failure(IllegalArgumentException("Current passcode is incorrect."))
            }
            val result = withContext(Dispatchers.Default) {
                repository.updatePasscodeOnly(currentUserId, newPasscode)
            }
            if (result.isSuccess) {
                _toastMessages.tryEmit("Passcode updated")
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    // --- SETTINGS ---
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val snap = currentSnapshot
        val updated = transform(snap.settings.copy(userId = currentUserId))
        viewModelScope.launch {
            val res = repository.saveSettings(currentUserId, updated, snap.settingsExists)
            if (res.isFailure) {
                _toastMessages.tryEmit("Failed to save setting: ${res.exceptionOrNull()?.message ?: "Error"}")
            } else {
                if (_isMoneyUnlocked.value) scheduleAutoLock()
            }
        }
    }

    // --- GUM TRACKER ---
    fun quickAddGum(delta: Long, dateKey: String = DateAndFormat.todayKey(), note: String = "") {
        val now = System.currentTimeMillis()
        if (now - lastGumWriteMillis < 120L && note.isEmpty()) return
        lastGumWriteMillis = now
        val today = DateAndFormat.todayKey()
        val timeMillis = if (dateKey == today) now else DateAndFormat.millisFromDateKey(dateKey, 12, 0)

        // Prevent going negative below 0 on selected day
        val currentForDay = currentSnapshot.gumEntries
            .filter { it.dateKey == dateKey }
            .sumOf { it.delta }
        if (delta < 0 && currentForDay + delta < 0) {
            _toastMessages.tryEmit("Count is already 0 for this day")
            return
        }

        viewModelScope.launch {
            val res = repository.addGumEntry(currentUserId, delta, dateKey, note, timeMillis)
            if (res.isSuccess) {
                val id = res.getOrThrow()
                _lastUndoAction.value = UndoGumAction(
                    entryId = id,
                    label = if (delta > 0) "+$delta gum" else "$delta gum",
                )
                if (note.isNotBlank() || kotlin.math.abs(delta) > 1) {
                    _toastMessages.tryEmit(if (delta > 0) "Added $delta gum" else "Removed ${-delta} gum")
                }
            } else {
                _toastMessages.tryEmit("Could not save gum entry")
            }
        }
    }

    fun deleteGumEntry(entry: GumEntry) {
        viewModelScope.launch {
            val res = repository.deleteGumEntry(currentUserId, entry.id)
            if (res.isSuccess) {
                _lastUndoAction.value = UndoGumAction(
                    entryId = entry.id,
                    label = "deleted entry",
                    previousEntry = entry,
                    wasDeletion = true,
                )
                _toastMessages.tryEmit("Entry removed")
            } else {
                _toastMessages.tryEmit("Could not delete entry")
            }
        }
    }

    fun undoLastGumAction() {
        val action = _lastUndoAction.value ?: return
        _lastUndoAction.value = null
        viewModelScope.launch {
            val res = if (action.wasDeletion && action.previousEntry != null) {
                val e = action.previousEntry
                repository.addGumEntry(currentUserId, e.delta, e.dateKey, e.note, e.entryTimeMillis, e.id)
            } else {
                repository.deleteGumEntry(currentUserId, action.entryId)
            }
            if (res.isSuccess) {
                _toastMessages.tryEmit("Undid ${action.label}")
            } else {
                _toastMessages.tryEmit("Undo failed")
            }
        }
    }

    fun resetGumForDate(dateKey: String) {
        val toDelete = currentSnapshot.gumEntries.filter { it.dateKey == dateKey }
        if (toDelete.isEmpty()) {
            _toastMessages.tryEmit("No gum entries for this day")
            return
        }
        viewModelScope.launch {
            val res = repository.deleteGumEntriesForDate(currentUserId, toDelete)
            if (res.isSuccess) {
                _lastUndoAction.value = null
                _toastMessages.tryEmit("Reset gum count for ${DateAndFormat.compactDateLabel(dateKey)}")
            } else {
                _toastMessages.tryEmit("Could not reset day count")
            }
        }
    }

    // --- MONEY TRACKER ---
    fun setStatsRange(range: StatsRange) {
        markMoneyActivity()
        _statsRange.value = range
    }

    fun setCustomDateRange(startKey: String, endKey: String) {
        markMoneyActivity()
        _customStartKey.value = startKey
        _customEndKey.value = endKey
        _statsRange.value = StatsRange.CUSTOM
    }

    fun saveTransaction(
        type: TransactionType,
        amount: Double,
        description: String,
        category: String,
        dateKey: String,
        note: String,
        existingId: String? = null,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_isBusy.value) return
        markMoneyActivity()
        _isBusy.value = true
        val now = System.currentTimeMillis()
        val timeMillis = if (dateKey == DateAndFormat.todayKey()) now else DateAndFormat.millisFromDateKey(dateKey, 12, 0)
        viewModelScope.launch {
            try {
                val res = repository.saveTransaction(
                    userId = currentUserId,
                    type = type,
                    amount = amount,
                    description = description,
                    category = category,
                    dateKey = dateKey,
                    note = note,
                    txTimeMillis = timeMillis,
                    existingId = existingId,
                )
                if (res.isSuccess) {
                    val currency = currentSnapshot.settings.parsedCurrency
                    val prefix = if (existingId == null) "Saved" else "Updated"
                    _toastMessages.tryEmit("$prefix ${DateAndFormat.formatMoney(amount, currency)}")
                    onDone(true)
                } else {
                    _toastMessages.tryEmit(res.exceptionOrNull()?.message ?: "Could not save transaction")
                    onDone(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteTransaction(tx: MoneyTransaction) {
        markMoneyActivity()
        viewModelScope.launch {
            val res = repository.deleteTransaction(currentUserId, tx.id)
            if (res.isSuccess) {
                _toastMessages.tryEmit("Transaction deleted")
            } else {
                _toastMessages.tryEmit("Could not delete transaction")
            }
        }
    }

    fun addCustomCategory(name: String, kind: CategoryKind, colorHex: String, onDone: (Boolean) -> Unit = {}) {
        markMoneyActivity()
        viewModelScope.launch {
            val res = repository.addCustomCategory(currentUserId, name, kind, colorHex)
            if (res.isSuccess) {
                _toastMessages.tryEmit("Added category \"$name\"")
                onDone(true)
            } else {
                _toastMessages.tryEmit(res.exceptionOrNull()?.message ?: "Could not add category")
                onDone(false)
            }
        }
    }

    fun deleteCustomCategory(category: CustomCategory) {
        markMoneyActivity()
        viewModelScope.launch {
            val res = repository.deleteCustomCategory(currentUserId, category.id)
            if (res.isSuccess) _toastMessages.tryEmit("Removed category")
            else _toastMessages.tryEmit("Could not remove category")
        }
    }

    // --- DAILY NOTES ---
    fun saveDailyNote(dateKey: String, content: String, onDone: (Boolean) -> Unit = {}) {
        val exists = currentSnapshot.dailyNotes.any { it.dateKey == dateKey }
        viewModelScope.launch {
            val res = repository.saveDailyNote(currentUserId, dateKey, content, exists)
            if (res.isSuccess) {
                _toastMessages.tryEmit(if (content.isBlank()) "Note cleared" else "Note saved")
                onDone(true)
            } else {
                _toastMessages.tryEmit(res.exceptionOrNull()?.message ?: "Could not save note")
                onDone(false)
            }
        }
    }

    // --- RESETS ---
    fun resetGumSection() {
        val snap = currentSnapshot
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.resetGumSection(currentUserId, snap.gumEntries)
                if (res.isSuccess) {
                    _lastUndoAction.value = null
                    _toastMessages.tryEmit("Chewing gum history cleared")
                } else {
                    _toastMessages.tryEmit("Failed to reset gum section")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resetMoneySection() {
        val snap = currentSnapshot
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.resetMoneySection(currentUserId, snap.transactions, snap.customCategories)
                if (res.isSuccess) _toastMessages.tryEmit("Money records cleared")
                else _toastMessages.tryEmit("Failed to reset money section")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun clearAllData() {
        val snap = currentSnapshot
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.clearAllUserData(
                    currentUserId,
                    snap.gumEntries,
                    snap.transactions,
                    snap.customCategories,
                    snap.dailyNotes,
                )
                if (res.isSuccess) {
                    _lastUndoAction.value = null
                    _toastMessages.tryEmit("All tracking data cleared")
                } else {
                    _toastMessages.tryEmit("Failed to clear all data")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- EXPORT / IMPORT ---
    fun buildGumCsv(): String = BackupManager.gumToCsv(currentSnapshot.gumEntries)
    fun buildMoneyCsv(): String = BackupManager.moneyToCsv(currentSnapshot.transactions)
    fun buildFullJson(): String {
        val snap = currentSnapshot
        return BackupManager.exportAllToJson(
            snap.settings,
            snap.gumEntries,
            snap.transactions,
            snap.customCategories,
            snap.dailyNotes,
        )
    }

    fun parseBackupJson(raw: String): Result<ParsedBackup> = BackupManager.parseBackupJson(raw)

    fun importBackup(backup: ParsedBackup, onDone: (Boolean, Int) -> Unit = { _, _ -> }) {
        val snap = currentSnapshot
        val existingNotes = snap.dailyNotes.map { it.dateKey }.toSet()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.restoreBackup(
                    currentUserId,
                    backup,
                    existingNotes,
                    snap.settingsExists,
                )
                if (res.isSuccess) {
                    val count = res.getOrDefault(0)
                    _toastMessages.tryEmit("Imported $count records from backup")
                    onDone(true, count)
                } else {
                    _toastMessages.tryEmit(res.exceptionOrNull()?.message ?: "Backup import failed")
                    onDone(false, 0)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
