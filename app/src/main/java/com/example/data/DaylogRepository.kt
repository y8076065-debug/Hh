package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class DaylogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun settingsDoc(uid: String) = userDoc(uid).collection("profile").document("settings")
    private fun vaultDoc(uid: String) = userDoc(uid).collection("vault").document("security")
    private fun gumCol(uid: String) = userDoc(uid).collection("gum_entries")
    private fun txCol(uid: String) = userDoc(uid).collection("transactions")
    private fun categoryCol(uid: String) = userDoc(uid).collection("categories")
    private fun notesCol(uid: String) = userDoc(uid).collection("daily_notes")

    private fun <T> Flow<T>.handleStreamErrors(uid: String, operationType: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    // --- REALTIME OBSERVERS ---
    fun observeSettings(userId: String): Flow<Pair<UserSettings, Boolean>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/profile/settings"
        emitAll(
            settingsDoc(uid).snapshots()
                .map { snap ->
                    val parsed = snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (snap.exists() && parsed != null) parsed to true else UserSettings(userId = uid) to false
                }
                .handleStreamErrors(uid, OperationType.GET, path)
        )
    }

    fun observeVault(userId: String): Flow<SecurityVault?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/vault/security"
        emitAll(
            vaultDoc(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(SecurityVault::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleStreamErrors(uid, OperationType.GET, path)
        )
    }

    fun observeGumEntries(userId: String): Flow<List<GumEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/gum_entries"
        emitAll(
            gumCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(GumEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.entryTimeMillis }
                }
                .handleStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<MoneyTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            txCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(MoneyTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.txTimeMillis }
                }
                .handleStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCategories(userId: String): Flow<List<CustomCategory>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/categories"
        emitAll(
            categoryCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(CustomCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .handleStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeDailyNotes(userId: String): Flow<List<DailyNote>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/daily_notes"
        emitAll(
            notesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(DailyNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .handleStreamErrors(uid, OperationType.LIST, path)
        )
    }

    // --- SETTINGS ---
    suspend fun saveSettings(userId: String, settings: UserSettings, exists: Boolean): Result<Unit> {
        val path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            val clampedTarget = settings.dailyGumTarget.coerceIn(1L, 100L)
            val clampedLimit = settings.dailySpendLimit.coerceIn(0.0, 100_000_000.0)
            val validAutoLock = if (AUTO_LOCK_OPTIONS.any { it.first.toLong() == settings.autoLockSeconds }) {
                settings.autoLockSeconds
            } else 60L
            if (!exists) {
                val payload = mapOf(
                    "userId" to uid,
                    "themeMode" to ThemeMode.fromRaw(settings.themeMode).name,
                    "accentColor" to AccentOption.fromRaw(settings.accentColor).name,
                    "currencyCode" to CurrencyOption.fromRaw(settings.currencyCode).code,
                    "dailyGumTarget" to clampedTarget,
                    "dailySpendLimit" to clampedLimit,
                    "autoLockSeconds" to validAutoLock,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                settingsDoc(uid).set(payload).await()
            } else {
                val payload = mapOf(
                    "themeMode" to ThemeMode.fromRaw(settings.themeMode).name,
                    "accentColor" to AccentOption.fromRaw(settings.accentColor).name,
                    "currencyCode" to CurrencyOption.fromRaw(settings.currencyCode).code,
                    "dailyGumTarget" to clampedTarget,
                    "dailySpendLimit" to clampedLimit,
                    "autoLockSeconds" to validAutoLock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                settingsDoc(uid).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (exists) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SECURITY VAULT (PASSCODE HASH ONLY) ---
    suspend fun saveVault(
        userId: String,
        passcode: String,
        recoveryQuestion: String,
        recoveryAnswer: String,
        exists: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/vault/security"
        return try {
            val uid = requireUserId(userId)
            require(passcode.length in 4..6 && passcode.all { it.isDigit() }) {
                "Passcode must be 4 to 6 digits."
            }
            val cleanQuestion = recoveryQuestion.trim()
            require(cleanQuestion.length in 4..140) { "Select a recovery question." }
            val normalizedAnswer = PasscodeHasher.normalizeAnswer(recoveryAnswer)
            require(normalizedAnswer.length >= 2) { "Recovery answer must be at least 2 characters." }

            val pinHash = PasscodeHasher.hashSecret(passcode)
            val answerHash = PasscodeHasher.hashSecret(normalizedAnswer)

            if (!exists) {
                val payload = mapOf(
                    "userId" to uid,
                    "passcodeHash" to pinHash.hashHex,
                    "passcodeSalt" to pinHash.saltHex,
                    "passcodeLength" to passcode.length.toLong(),
                    "recoveryQuestion" to cleanQuestion,
                    "recoveryAnswerHash" to answerHash.hashHex,
                    "recoveryAnswerSalt" to answerHash.saltHex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                vaultDoc(uid).set(payload).await()
            } else {
                val payload = mapOf(
                    "passcodeHash" to pinHash.hashHex,
                    "passcodeSalt" to pinHash.saltHex,
                    "passcodeLength" to passcode.length.toLong(),
                    "recoveryQuestion" to cleanQuestion,
                    "recoveryAnswerHash" to answerHash.hashHex,
                    "recoveryAnswerSalt" to answerHash.saltHex,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                vaultDoc(uid).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (exists) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePasscodeOnly(
        userId: String,
        newPasscode: String,
    ): Result<Unit> {
        val path = "users/$userId/vault/security"
        return try {
            val uid = requireUserId(userId)
            require(newPasscode.length in 4..6 && newPasscode.all { it.isDigit() }) {
                "Passcode must be 4 to 6 digits."
            }
            val pinHash = PasscodeHasher.hashSecret(newPasscode)
            vaultDoc(uid).update(
                mapOf(
                    "passcodeHash" to pinHash.hashHex,
                    "passcodeSalt" to pinHash.saltHex,
                    "passcodeLength" to newPasscode.length.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- GUM ENTRIES ---
    suspend fun addGumEntry(
        userId: String,
        delta: Long,
        dateKey: String,
        note: String = "",
        entryTimeMillis: Long = System.currentTimeMillis(),
        entryId: String = UUID.randomUUID().toString(),
    ): Result<String> {
        val path = "users/$userId/gum_entries/$entryId"
        return try {
            val uid = requireUserId(userId)
            require(delta in -50L..50L && delta != 0L) { "Delta must be between -50 and 50 (non-zero)." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) { "Invalid date format." }
            val cleanNote = note.trim().take(300)
            val safeTime = entryTimeMillis.coerceIn(1L, 4_102_444_800_000L)
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("delta", delta)
                put("dateKey", dateKey)
                if (cleanNote.isNotEmpty()) put("note", cleanNote)
                put("entryTimeMillis", safeTime)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            gumCol(uid).document(entryId).set(payload).await()
            Result.success(entryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGumEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/gum_entries/$entryId"
        return try {
            val uid = requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID required" }
            gumCol(uid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGumEntriesForDate(userId: String, entries: List<GumEntry>): Result<Unit> {
        val path = "users/$userId/gum_entries"
        return try {
            val uid = requireUserId(userId)
            if (entries.isEmpty()) return Result.success(Unit)
            entries.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    if (entry.id.isNotBlank()) batch.delete(gumCol(uid).document(entry.id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MONEY TRANSACTIONS ---
    suspend fun saveTransaction(
        userId: String,
        type: TransactionType,
        amount: Double,
        description: String,
        category: String,
        dateKey: String,
        note: String = "",
        txTimeMillis: Long = System.currentTimeMillis(),
        existingId: String? = null,
    ): Result<String> {
        val txId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val path = "users/$userId/transactions/$txId"
        return try {
            val uid = requireUserId(userId)
            require(amount > 0.0 && amount <= 100_000_000.0) { "Enter a valid positive amount." }
            val cleanDesc = description.trim().take(120)
            require(cleanDesc.isNotEmpty()) { "Description is required." }
            val cleanCat = category.trim().take(40).ifEmpty { "Other" }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) { "Invalid date format." }
            val cleanNote = note.trim().take(400)
            val safeTime = txTimeMillis.coerceIn(1L, 4_102_444_800_000L)

            if (existingId.isNullOrBlank()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("type", type.name)
                    put("amount", amount)
                    put("description", cleanDesc)
                    put("category", cleanCat)
                    put("dateKey", dateKey)
                    if (cleanNote.isNotEmpty()) put("note", cleanNote)
                    put("txTimeMillis", safeTime)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                txCol(uid).document(txId).set(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("type", type.name)
                    put("amount", amount)
                    put("description", cleanDesc)
                    put("category", cleanCat)
                    put("dateKey", dateKey)
                    put("note", cleanNote)
                    put("txTimeMillis", safeTime)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                txCol(uid).document(txId).update(payload).await()
            }
            Result.success(txId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path,
            )
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, txId: String): Result<Unit> {
        val path = "users/$userId/transactions/$txId"
        return try {
            val uid = requireUserId(userId)
            require(txId.isNotBlank()) { "Transaction ID required" }
            txCol(uid).document(txId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOM CATEGORIES ---
    suspend fun addCustomCategory(
        userId: String,
        name: String,
        kind: CategoryKind,
        colorHex: String = "#4F8CFF",
    ): Result<String> {
        val catId = UUID.randomUUID().toString()
        val path = "users/$userId/categories/$catId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(30)
            require(cleanName.isNotEmpty()) { "Category name required." }
            val safeColor = if (Regex("^#[0-9a-fA-F]{6}$").matches(colorHex)) colorHex else "#4F8CFF"
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "kind" to kind.name,
                "colorHex" to safeColor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            categoryCol(uid).document(catId).set(payload).await()
            Result.success(catId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(userId: String, catId: String): Result<Unit> {
        val path = "users/$userId/categories/$catId"
        return try {
            val uid = requireUserId(userId)
            categoryCol(uid).document(catId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DAILY NOTES ---
    suspend fun saveDailyNote(
        userId: String,
        dateKey: String,
        content: String,
        exists: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/daily_notes/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) { "Invalid date format." }
            val clean = content.trim().take(1000)
            if (clean.isEmpty()) {
                if (exists) notesCol(uid).document(dateKey).delete().await()
                return Result.success(Unit)
            }
            if (!exists) {
                val payload = mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "content" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                notesCol(uid).document(dateKey).set(payload).await()
            } else {
                notesCol(uid).document(dateKey).update(
                    mapOf(
                        "content" to clean,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (exists) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyNote(userId: String, dateKey: String): Result<Unit> {
        val path = "users/$userId/daily_notes/$dateKey"
        return try {
            val uid = requireUserId(userId)
            notesCol(uid).document(dateKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- RESET HELPERS ---
    suspend fun resetGumSection(userId: String, entries: List<GumEntry>): Result<Unit> =
        deleteGumEntriesForDate(userId, entries)

    suspend fun resetMoneySection(
        userId: String,
        transactions: List<MoneyTransaction>,
        categories: List<CustomCategory>,
    ): Result<Unit> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            transactions.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { if (it.id.isNotBlank()) batch.delete(txCol(uid).document(it.id)) }
                batch.commit().await()
            }
            categories.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { if (it.id.isNotBlank()) batch.delete(categoryCol(uid).document(it.id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllUserData(
        userId: String,
        gumEntries: List<GumEntry>,
        transactions: List<MoneyTransaction>,
        categories: List<CustomCategory>,
        notes: List<DailyNote>,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            resetGumSection(uid, gumEntries).getOrThrow()
            resetMoneySection(uid, transactions, categories).getOrThrow()
            notes.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { if (it.dateKey.isNotBlank()) batch.delete(notesCol(uid).document(it.dateKey)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BACKUP RESTORE ---
    suspend fun restoreBackup(
        userId: String,
        backup: ParsedBackup,
        existingNoteKeys: Set<String>,
        settingsExists: Boolean,
    ): Result<Int> {
        val path = "users/$userId/backup_restore"
        return try {
            val uid = requireUserId(userId)
            var count = 0
            backup.settings?.let { s ->
                saveSettings(uid, s.copy(userId = uid), settingsExists).getOrThrow()
            }
            backup.gumEntries.forEach { entry ->
                val id = entry.id.takeIf { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
                    ?: UUID.randomUUID().toString()
                addGumEntry(uid, entry.delta, entry.dateKey, entry.note, entry.entryTimeMillis, id).getOrThrow()
                count++
            }
            backup.transactions.forEach { tx ->
                val id = tx.id.takeIf { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
                    ?: UUID.randomUUID().toString()
                val alreadyExists = txCol(uid).document(id).get().await().exists()
                if (!alreadyExists) {
                    val cleanDesc = tx.description.trim().take(120)
                    val cleanCat = tx.category.trim().take(40).ifEmpty { "Other" }
                    val cleanNote = tx.note.trim().take(400)
                    val safeTime = tx.txTimeMillis.coerceIn(1L, 4_102_444_800_000L)
                    val payload = buildMap<String, Any> {
                        put("userId", uid)
                        put("type", tx.parsedType.name)
                        put("amount", tx.amount)
                        put("description", cleanDesc)
                        put("category", cleanCat)
                        put("dateKey", tx.dateKey)
                        if (cleanNote.isNotEmpty()) put("note", cleanNote)
                        put("txTimeMillis", safeTime)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    txCol(uid).document(id).set(payload).await()
                    count++
                }
            }
            backup.categories.forEach { cat ->
                addCustomCategory(uid, cat.name, cat.parsedKind, cat.colorHex).getOrThrow()
                count++
            }
            backup.notes.forEach { note ->
                saveDailyNote(
                    uid,
                    note.dateKey,
                    note.content,
                    existingNoteKeys.contains(note.dateKey),
                ).getOrThrow()
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
