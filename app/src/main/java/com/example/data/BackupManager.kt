package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackup(
    val settings: UserSettings? = null,
    val gumEntries: List<GumEntry> = emptyList(),
    val transactions: List<MoneyTransaction> = emptyList(),
    val categories: List<CustomCategory> = emptyList(),
    val notes: List<DailyNote> = emptyList(),
)

object BackupManager {
    fun gumToCsv(entries: List<GumEntry>): String = buildString {
        appendLine("id,dateKey,delta,note,entryTimeMillis")
        entries.sortedByDescending { it.entryTimeMillis }.forEach { e ->
            appendLine(
                listOf(
                    csvEscape(e.id),
                    csvEscape(e.dateKey),
                    e.delta.toString(),
                    csvEscape(e.note),
                    e.entryTimeMillis.toString(),
                ).joinToString(",")
            )
        }
    }

    fun moneyToCsv(transactions: List<MoneyTransaction>): String = buildString {
        appendLine("id,dateKey,type,amount,category,description,note,txTimeMillis")
        transactions.sortedByDescending { it.txTimeMillis }.forEach { t ->
            appendLine(
                listOf(
                    csvEscape(t.id),
                    csvEscape(t.dateKey),
                    csvEscape(t.type),
                    t.amount.toString(),
                    csvEscape(t.category),
                    csvEscape(t.description),
                    csvEscape(t.note),
                    t.txTimeMillis.toString(),
                ).joinToString(",")
            )
        }
    }

    fun exportAllToJson(
        settings: UserSettings,
        gumEntries: List<GumEntry>,
        transactions: List<MoneyTransaction>,
        categories: List<CustomCategory>,
        notes: List<DailyNote>,
    ): String {
        val root = JSONObject()
        root.put("app", "DAYLOG")
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put(
            "settings",
            JSONObject().apply {
                put("themeMode", settings.themeMode)
                put("accentColor", settings.accentColor)
                put("currencyCode", settings.currencyCode)
                put("dailyGumTarget", settings.dailyGumTarget)
                put("dailySpendLimit", settings.dailySpendLimit)
                put("autoLockSeconds", settings.autoLockSeconds)
            },
        )

        root.put(
            "gumEntries",
            JSONArray().apply {
                gumEntries.forEach { e ->
                    put(
                        JSONObject().apply {
                            put("id", e.id)
                            put("delta", e.delta)
                            put("dateKey", e.dateKey)
                            put("note", e.note)
                            put("entryTimeMillis", e.entryTimeMillis)
                        }
                    )
                }
            },
        )

        root.put(
            "transactions",
            JSONArray().apply {
                transactions.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("type", t.type)
                            put("amount", t.amount)
                            put("description", t.description)
                            put("category", t.category)
                            put("dateKey", t.dateKey)
                            put("note", t.note)
                            put("txTimeMillis", t.txTimeMillis)
                        }
                    )
                }
            },
        )

        root.put(
            "categories",
            JSONArray().apply {
                categories.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("kind", c.kind)
                            put("colorHex", c.colorHex)
                        }
                    )
                }
            },
        )

        root.put(
            "dailyNotes",
            JSONArray().apply {
                notes.forEach { n ->
                    put(
                        JSONObject().apply {
                            put("dateKey", n.dateKey)
                            put("content", n.content)
                        }
                    )
                }
            },
        )
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<ParsedBackup> = runCatching {
        val root = JSONObject(rawJson)
        val appName = root.optString("app", "")
        require(appName == "DAYLOG" || root.has("gumEntries") || root.has("transactions")) {
            "This file is not a valid DAYLOG JSON backup."
        }

        val settings = root.optJSONObject("settings")?.let { s ->
            UserSettings(
                themeMode = s.optString("themeMode", ThemeMode.DARK.name),
                accentColor = s.optString("accentColor", AccentOption.ELECTRIC_BLUE.name),
                currencyCode = s.optString("currencyCode", CurrencyOption.INR.code),
                dailyGumTarget = s.optLong("dailyGumTarget", 6L).coerceIn(1L, 100L),
                dailySpendLimit = s.optDouble("dailySpendLimit", 1000.0).coerceIn(0.0, 100_000_000.0),
                autoLockSeconds = s.optLong("autoLockSeconds", 60L),
            )
        }

        val gumList = mutableListOf<GumEntry>()
        root.optJSONArray("gumEntries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val dateKey = obj.optString("dateKey")
                val delta = obj.optLong("delta", 0L)
                if (delta == 0L || delta !in -50L..50L || !DATE_REGEX.matches(dateKey)) continue
                gumList.add(
                    GumEntry(
                        id = obj.optString("id"),
                        delta = delta,
                        dateKey = dateKey,
                        note = obj.optString("note").take(300),
                        entryTimeMillis = obj.optLong("entryTimeMillis", DateAndFormat.millisFromDateKey(dateKey)),
                    )
                )
            }
        }

        val txList = mutableListOf<MoneyTransaction>()
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val dateKey = obj.optString("dateKey")
                val amount = obj.optDouble("amount", 0.0)
                val desc = obj.optString("description").trim()
                if (amount <= 0.0 || desc.isEmpty() || !DATE_REGEX.matches(dateKey)) continue
                txList.add(
                    MoneyTransaction(
                        id = obj.optString("id"),
                        type = TransactionType.fromRaw(obj.optString("type")).name,
                        amount = amount.coerceAtMost(100_000_000.0),
                        description = desc.take(120),
                        category = obj.optString("category", "Other").ifBlank { "Other" }.take(40),
                        dateKey = dateKey,
                        note = obj.optString("note").take(400),
                        txTimeMillis = obj.optLong("txTimeMillis", DateAndFormat.millisFromDateKey(dateKey)),
                    )
                )
            }
        }

        val catList = mutableListOf<CustomCategory>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                catList.add(
                    CustomCategory(
                        id = obj.optString("id"),
                        name = name.take(30),
                        kind = CategoryKind.fromRaw(obj.optString("kind")).name,
                        colorHex = obj.optString("colorHex", "#4F8CFF"),
                    )
                )
            }
        }

        val noteList = mutableListOf<DailyNote>()
        root.optJSONArray("dailyNotes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val dateKey = obj.optString("dateKey")
                val content = obj.optString("content").trim()
                if (content.isEmpty() || !DATE_REGEX.matches(dateKey)) continue
                noteList.add(
                    DailyNote(
                        dateKey = dateKey,
                        content = content.take(1000),
                    )
                )
            }
        }

        ParsedBackup(
            settings = settings,
            gumEntries = gumList,
            transactions = txList,
            categories = catList,
            notes = noteList,
        )
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else escaped
    }

    private val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
}
