package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode {
    DARK,
    LIGHT;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class AccentOption(val label: String) {
    ELECTRIC_BLUE("Electric Blue"),
    SOFT_PURPLE("Soft Purple"),
    MINT_PULSE("Mint Pulse"),
    SOLAR_AMBER("Solar Amber");

    companion object {
        fun fromRaw(raw: String?): AccentOption =
            entries.firstOrNull { it.name == raw } ?: ELECTRIC_BLUE
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    JPY("JPY", "¥", "Japanese Yen (¥)");

    companion object {
        fun fromRaw(raw: String?): CurrencyOption =
            entries.firstOrNull { it.code == raw } ?: INR
    }
}

enum class TransactionType {
    INCOME,
    EXPENSE;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class CategoryKind {
    EXPENSE,
    INCOME,
    BOTH;

    companion object {
        fun fromRaw(raw: String?): CategoryKind =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class StatsRange(val label: String) {
    TODAY("Today"),
    LAST_7("7 Days"),
    LAST_30("30 Days"),
    LAST_90("3 Months"),
    THIS_YEAR("This Year"),
    CUSTOM("Custom"),
}

val DEFAULT_CATEGORIES = listOf(
    "Food",
    "Shopping",
    "Gaming",
    "Entertainment",
    "Transport",
    "Education",
    "Savings",
    "Other",
)

val AUTO_LOCK_OPTIONS = listOf(
    0 to "Immediately",
    30 to "30 seconds",
    60 to "1 minute",
    180 to "3 minutes",
    300 to "5 minutes",
    900 to "15 minutes",
)

val RECOVERY_QUESTIONS = listOf(
    "What was the name of your first school?",
    "What city were you born in?",
    "What is your favorite childhood book?",
    "What was your first pet's name?",
    "What is your favorite meal?",
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    val userId: String = "",
    val themeMode: String = ThemeMode.DARK.name,
    val accentColor: String = AccentOption.ELECTRIC_BLUE.name,
    val currencyCode: String = CurrencyOption.INR.code,
    val dailyGumTarget: Long = 6L,
    val dailySpendLimit: Double = 1000.0,
    val autoLockSeconds: Long = 60L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedThemeMode: ThemeMode get() = ThemeMode.fromRaw(themeMode)
    val parsedAccent: AccentOption get() = AccentOption.fromRaw(accentColor)
    val parsedCurrency: CurrencyOption get() = CurrencyOption.fromRaw(currencyCode)
}

@Keep
@IgnoreExtraProperties
data class SecurityVault(
    val userId: String = "",
    val passcodeHash: String = "",
    val passcodeSalt: String = "",
    val passcodeLength: Long = 4L,
    val recoveryQuestion: String = "",
    val recoveryAnswerHash: String = "",
    val recoveryAnswerSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val configured: Boolean
        get() = passcodeHash.isNotBlank() && passcodeSalt.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class GumEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val delta: Long = 1L,
    val dateKey: String = "",
    val note: String = "",
    val entryTimeMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MoneyTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val description: String = "",
    val category: String = "Other",
    val dateKey: String = "",
    val note: String = "",
    val txTimeMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = CategoryKind.EXPENSE.name,
    val colorHex: String = "#4F8CFF",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedKind: CategoryKind get() = CategoryKind.fromRaw(kind)
}

@Keep
@IgnoreExtraProperties
data class DailyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DaylogSnapshot(
    val settings: UserSettings = UserSettings(),
    val settingsExists: Boolean = false,
    val vault: SecurityVault? = null,
    val gumEntries: List<GumEntry> = emptyList(),
    val transactions: List<MoneyTransaction> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val dailyNotes: List<DailyNote> = emptyList(),
)

data class UndoGumAction(
    val entryId: String,
    val label: String,
    val previousEntry: GumEntry? = null,
    val wasDeletion: Boolean = false,
)
