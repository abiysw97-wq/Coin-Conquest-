package com.example.data.local

import android.content.Context
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.PocketColor
import com.example.data.model.PocketIcon
import com.example.data.model.PocketMeta
import com.example.data.model.PocketStyleDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists user-managed Pockets (including allowing the default "Personal" Pocket to be renamed
 * or deleted as long as at least one Pocket remains), their styles/budgets/currencies, and the
 * custom monthly cycle start day locally in `snapledger_prefs` without touching the Gemini API
 * key or model name.
 */
class FolderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customFolders = MutableStateFlow(loadOrMigratePockets())
    val customFolders: StateFlow<List<String>> = _customFolders.asStateFlow()

    private val _pocketStyles = MutableStateFlow(loadStyles())
    val pocketStyles: StateFlow<Map<String, PocketMeta>> = _pocketStyles.asStateFlow()

    private val _monthlyStartDay = MutableStateFlow(
        prefs.getInt(KEY_MONTHLY_START_DAY, DEFAULT_MONTHLY_START_DAY).coerceIn(1, 31)
    )
    val monthlyStartDay: StateFlow<Int> = _monthlyStartDay.asStateFlow()

    private val _showWalletBreakdown = MutableStateFlow(
        prefs.getBoolean(KEY_SHOW_WALLET_BREAKDOWN, true)
    )
    val showWalletBreakdown: StateFlow<Boolean> = _showWalletBreakdown.asStateFlow()

    private val _showCategoryBreakdown = MutableStateFlow(
        prefs.getBoolean(KEY_SHOW_CATEGORY_BREAKDOWN, true)
    )
    val showCategoryBreakdown: StateFlow<Boolean> = _showCategoryBreakdown.asStateFlow()

    private val _showIncomeSummary = MutableStateFlow(
        prefs.getBoolean(KEY_SHOW_INCOME_SUMMARY, true)
    )
    val showIncomeSummary: StateFlow<Boolean> = _showIncomeSummary.asStateFlow()

    private val _lastTimeframeMode = MutableStateFlow(
        prefs.getString(KEY_LAST_TIMEFRAME_MODE, DEFAULT_TIMEFRAME_MODE) ?: DEFAULT_TIMEFRAME_MODE
    )
    val lastTimeframeMode: StateFlow<String> = _lastTimeframeMode.asStateFlow()

    private val _showRemainingOrNet = MutableStateFlow(
        prefs.getBoolean(KEY_HEADLINE_REMAINING_NET, false)
    )
    val showRemainingOrNet: StateFlow<Boolean> = _showRemainingOrNet.asStateFlow()

    private val _categoryBudgets = MutableStateFlow(loadCategoryBudgets())
    val categoryBudgets: StateFlow<Map<String, Map<ExpenseCategory, Double>>> = _categoryBudgets.asStateFlow()

    fun getMonthlyStartDay(): Int = _monthlyStartDay.value.coerceIn(1, 31)

    fun setMonthlyStartDay(day: Int) {
        val safe = day.coerceIn(1, 31)
        prefs.edit().putInt(KEY_MONTHLY_START_DAY, safe).apply()
        _monthlyStartDay.value = safe
    }

    fun getShowWalletBreakdown(): Boolean = _showWalletBreakdown.value

    fun setShowWalletBreakdown(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_WALLET_BREAKDOWN, show).apply()
        _showWalletBreakdown.value = show
    }

    fun getShowCategoryBreakdown(): Boolean = _showCategoryBreakdown.value

    fun setShowCategoryBreakdown(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CATEGORY_BREAKDOWN, show).apply()
        _showCategoryBreakdown.value = show
    }

    fun getShowIncomeSummary(): Boolean = _showIncomeSummary.value

    fun setShowIncomeSummary(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_INCOME_SUMMARY, show).apply()
        _showIncomeSummary.value = show
    }

    fun getLastTimeframeMode(): String = _lastTimeframeMode.value

    fun setLastTimeframeMode(modeName: String) {
        val safe = modeName.trim().uppercase().ifBlank { DEFAULT_TIMEFRAME_MODE }
        prefs.edit().putString(KEY_LAST_TIMEFRAME_MODE, safe).apply()
        _lastTimeframeMode.value = safe
    }

    fun getShowRemainingOrNet(): Boolean = _showRemainingOrNet.value

    fun setShowRemainingOrNet(show: Boolean) {
        prefs.edit().putBoolean(KEY_HEADLINE_REMAINING_NET, show).apply()
        _showRemainingOrNet.value = show
    }

    fun getCategoryBudget(pocketName: String?, category: ExpenseCategory): Double? {
        val key = categoryBudgetScopeKey(pocketName)
        return _categoryBudgets.value[key]?.get(category)?.takeIf { it.isFinite() && it > 0.0 }
    }

    fun setCategoryBudget(pocketName: String?, category: ExpenseCategory, monthlyBudget: Double?) {
        val scopeKey = categoryBudgetScopeKey(pocketName)
        val nextAll = _categoryBudgets.value.toMutableMap()
        val nextScope = nextAll[scopeKey]?.toMutableMap() ?: mutableMapOf()
        val cleanBudget = monthlyBudget?.takeIf { it.isFinite() && it > 0.0 }
        if (cleanBudget == null) {
            nextScope.remove(category)
        } else {
            nextScope[category] = cleanBudget
        }
        if (nextScope.isEmpty()) {
            nextAll.remove(scopeKey)
        } else {
            nextAll[scopeKey] = nextScope.toMap()
        }
        persistCategoryBudgets(nextAll)
        _categoryBudgets.value = nextAll
    }

    fun getPrimaryPocketName(): String =
        _customFolders.value.firstOrNull() ?: Expense.DEFAULT_FOLDER

    fun addFolder(rawName: String): String? {
        val cleaned = normalizeName(rawName) ?: return null
        val current = _customFolders.value
        val existing = current.firstOrNull { it.equals(cleaned, ignoreCase = true) }
        if (existing != null) return existing

        val updated = current + cleaned
        persistPockets(updated)
        _customFolders.value = updated
        return cleaned
    }

    fun addOrUpdatePocket(
        rawName: String,
        iconId: String,
        colorId: String,
        currency: String = "IDR",
        monthlyBudget: Double = 0.0
    ): String? {
        val canonicalName = addFolder(rawName) ?: return null

        val safeCurrency = currency.trim().uppercase().ifBlank { "IDR" }
        val safeBudget = monthlyBudget.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

        val nextStyles = _pocketStyles.value.toMutableMap()
        nextStyles[canonicalName.lowercase()] = PocketMeta(
            name = canonicalName,
            iconId = iconId,
            colorId = colorId,
            currency = safeCurrency,
            monthlyBudget = safeBudget
        )
        persistStyles(nextStyles)
        _pocketStyles.value = nextStyles
        return canonicalName
    }

    /**
     * Renames ANY Pocket—including the default "Personal" Pocket—while preserving its order
     * in the Pocket list (so the primary/first Pocket stays primary when renamed).
     */
    fun renamePocket(
        oldName: String,
        rawNewName: String,
        iconId: String,
        colorId: String,
        currency: String = "IDR",
        monthlyBudget: Double = 0.0
    ): String? {
        val cleanedNew = normalizeName(rawNewName) ?: return null

        val currentPockets = _customFolders.value.toMutableList()
        val oldIndex = currentPockets.indexOfFirst { it.equals(oldName, ignoreCase = true) }
        val conflictIndex = currentPockets.indexOfFirst {
            it.equals(cleanedNew, ignoreCase = true) && !it.equals(oldName, ignoreCase = true)
        }
        if (conflictIndex >= 0) return null

        if (oldIndex >= 0) {
            currentPockets[oldIndex] = cleanedNew
        } else {
            currentPockets.add(cleanedNew)
        }
        persistPockets(currentPockets)
        _customFolders.value = currentPockets

        val safeCurrency = currency.trim().uppercase().ifBlank { "IDR" }
        val safeBudget = monthlyBudget.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

        val nextStyles = _pocketStyles.value.toMutableMap()
        nextStyles.remove(oldName.trim().lowercase())
        nextStyles[cleanedNew.lowercase()] = PocketMeta(
            name = cleanedNew,
            iconId = iconId,
            colorId = colorId,
            currency = safeCurrency,
            monthlyBudget = safeBudget
        )
        persistStyles(nextStyles)
        _pocketStyles.value = nextStyles

        val oldBudgetKey = categoryBudgetScopeKey(oldName)
        val newBudgetKey = categoryBudgetScopeKey(cleanedNew)
        if (oldBudgetKey != newBudgetKey && _categoryBudgets.value.containsKey(oldBudgetKey)) {
            val nextBudgets = _categoryBudgets.value.toMutableMap()
            val existing = nextBudgets.remove(oldBudgetKey)
            if (existing != null) {
                nextBudgets[newBudgetKey] = existing
            }
            persistCategoryBudgets(nextBudgets)
            _categoryBudgets.value = nextBudgets
        }
        return cleanedNew
    }

    /**
     * Removes a Pocket as long as at least one Pocket remains. Returns true if removed.
     */
    fun removePocket(name: String): Boolean {
        val current = _customFolders.value
        if (current.size <= 1) return false

        val updated = current.filterNot { it.equals(name, ignoreCase = true) }
        if (updated.isEmpty() || updated.size == current.size) return false

        persistPockets(updated)
        _customFolders.value = updated

        val nextStyles = _pocketStyles.value.toMutableMap()
        nextStyles.remove(name.trim().lowercase())
        persistStyles(nextStyles)
        _pocketStyles.value = nextStyles

        val budgetKey = categoryBudgetScopeKey(name)
        if (_categoryBudgets.value.containsKey(budgetKey)) {
            val nextBudgets = _categoryBudgets.value.toMutableMap()
            nextBudgets.remove(budgetKey)
            persistCategoryBudgets(nextBudgets)
            _categoryBudgets.value = nextBudgets
        }
        return true
    }

    private fun normalizeName(rawName: String): String? {
        val cleaned = rawName.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return null
        if (cleaned.equals(ALL_LABEL, ignoreCase = true) ||
            cleaned.equals(ALL_POCKETS_LABEL, ignoreCase = true)
        ) return null
        return cleaned
    }

    private fun loadOrMigratePockets(): List<String> {
        val migrated = prefs.getBoolean(KEY_POCKETS_MIGRATED, false)
        if (migrated) {
            val saved = parseNameArray(prefs.getString(KEY_POCKETS_LIST, null).orEmpty())
            if (saved.isNotEmpty()) return saved
        }

        // Seamless one-time migration from legacy `custom_folders` (which excluded "Personal")
        val legacyCustom = parseNameArray(prefs.getString(KEY_CUSTOM_FOLDERS, null).orEmpty())
        val initial = buildList {
            add(Expense.DEFAULT_FOLDER)
            legacyCustom.forEach { name ->
                if (none { it.equals(name, ignoreCase = true) }) {
                    add(name)
                }
            }
        }
        persistPockets(initial)
        return initial
    }

    private fun parseNameArray(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val name = array.optString(i).trim()
                if (
                    name.isNotBlank() &&
                    !name.equals(ALL_LABEL, ignoreCase = true) &&
                    !name.equals(ALL_POCKETS_LABEL, ignoreCase = true) &&
                    result.none { it.equals(name, ignoreCase = true) }
                ) {
                    result.add(name)
                }
            }
            result.toList()
        }.getOrDefault(emptyList())
    }

    private fun persistPockets(pockets: List<String>) {
        val array = JSONArray()
        pockets.forEach { array.put(it) }
        prefs.edit()
            .putString(KEY_POCKETS_LIST, array.toString())
            .putBoolean(KEY_POCKETS_MIGRATED, true)
            .apply()
    }

    private fun loadStyles(): Map<String, PocketMeta> {
        val raw = prefs.getString(KEY_POCKET_STYLES, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, PocketMeta>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = obj.optJSONObject(key) ?: continue
                val name = entry.optString("name", key).trim()
                val icon = entry.optString("icon", PocketIcon.WALLET.id)
                val color = entry.optString("color", PocketColor.EMERALD.id)
                val currency = entry.optString("currency", "IDR").trim().uppercase().ifBlank { "IDR" }
                val rawBudget = entry.optDouble("monthlyBudget", 0.0)
                val budget = if (rawBudget.isFinite() && rawBudget > 0.0) rawBudget else 0.0
                result[key.lowercase()] = PocketMeta(
                    name = name,
                    iconId = icon,
                    colorId = color,
                    currency = currency,
                    monthlyBudget = budget
                )
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun persistStyles(styles: Map<String, PocketMeta>) {
        val obj = JSONObject()
        styles.forEach { (key, meta) ->
            val entry = JSONObject()
                .put("name", meta.name)
                .put("icon", meta.iconId)
                .put("color", meta.colorId)
                .put("currency", meta.currency)
                .put("monthlyBudget", meta.monthlyBudget)
            obj.put(key.lowercase(), entry)
        }
        prefs.edit().putString(KEY_POCKET_STYLES, obj.toString()).apply()
    }

    private fun loadCategoryBudgets(): Map<String, Map<ExpenseCategory, Double>> {
        val raw = prefs.getString(KEY_CATEGORY_BUDGETS, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, Map<ExpenseCategory, Double>>()
            val scopeKeys = root.keys()
            while (scopeKeys.hasNext()) {
                val scopeKey = scopeKeys.next().trim().lowercase()
                val scopeObj = root.optJSONObject(scopeKey) ?: continue
                val catMap = mutableMapOf<ExpenseCategory, Double>()
                val catKeys = scopeObj.keys()
                while (catKeys.hasNext()) {
                    val catName = catKeys.next()
                    val category = runCatching { ExpenseCategory.valueOf(catName) }.getOrNull() ?: continue
                    val value = scopeObj.optDouble(catName, 0.0)
                    if (value.isFinite() && value > 0.0) {
                        catMap[category] = value
                    }
                }
                if (catMap.isNotEmpty()) {
                    result[scopeKey] = catMap.toMap()
                }
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun persistCategoryBudgets(budgets: Map<String, Map<ExpenseCategory, Double>>) {
        val root = JSONObject()
        budgets.forEach { (scopeKey, catMap) ->
            if (catMap.isNotEmpty()) {
                val scopeObj = JSONObject()
                catMap.forEach { (category, limit) ->
                    if (limit.isFinite() && limit > 0.0) {
                        scopeObj.put(category.name, limit)
                    }
                }
                if (scopeObj.length() > 0) {
                    root.put(scopeKey.trim().lowercase(), scopeObj)
                }
            }
        }
        prefs.edit().putString(KEY_CATEGORY_BUDGETS, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "snapledger_prefs"
        private const val KEY_CUSTOM_FOLDERS = "custom_folders"
        private const val KEY_POCKETS_LIST = "pockets_list"
        private const val KEY_POCKETS_MIGRATED = "pockets_list_migrated_v2"
        private const val KEY_POCKET_STYLES = "pocket_styles"
        private const val KEY_CATEGORY_BUDGETS = "category_monthly_budgets"
        private const val KEY_MONTHLY_START_DAY = "monthly_cycle_start_day"
        private const val KEY_SHOW_WALLET_BREAKDOWN = "show_wallet_breakdown"
        private const val KEY_SHOW_CATEGORY_BREAKDOWN = "show_category_breakdown"
        private const val KEY_SHOW_INCOME_SUMMARY = "show_income_summary"
        private const val KEY_LAST_TIMEFRAME_MODE = "last_timeframe_mode"
        private const val KEY_HEADLINE_REMAINING_NET = "headline_show_remaining_or_net"
        const val DEFAULT_TIMEFRAME_MODE = "DAILY"
        const val ALL_POCKETS_BUDGET_KEY = "__all_pockets__"
        const val DEFAULT_MONTHLY_START_DAY = 1
        const val ALL_LABEL = "All"
        const val ALL_POCKETS_LABEL = "All Pockets"

        fun categoryBudgetScopeKey(pocketName: String?): String =
            pocketName?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: ALL_POCKETS_BUDGET_KEY

        fun mergeFolders(savedCustom: List<String>, expenseFolders: List<String>): List<String> {
            val result = mutableListOf<String>()
            fun appendIfUnique(name: String) {
                val cleaned = name.trim()
                if (cleaned.isBlank()) return
                if (cleaned.equals(ALL_LABEL, ignoreCase = true) || cleaned.equals(ALL_POCKETS_LABEL, ignoreCase = true)) return
                if (result.none { it.equals(cleaned, ignoreCase = true) }) {
                    result.add(cleaned)
                }
            }
            savedCustom.forEach(::appendIfUnique)
            expenseFolders.forEach(::appendIfUnique)
            if (result.isEmpty()) {
                result.add(Expense.DEFAULT_FOLDER)
            }
            return result
        }

        fun resolveStyle(
            pocketName: String,
            styles: Map<String, PocketMeta>
        ): Pair<PocketIcon, PocketColor> {
            val saved = styles[pocketName.trim().lowercase()]
            return if (saved != null) {
                PocketIcon.fromId(saved.iconId) to PocketColor.fromId(saved.colorId)
            } else {
                PocketStyleDefaults.defaultStyleForName(pocketName)
            }
        }

        fun resolveConfig(
            pocketName: String,
            styles: Map<String, PocketMeta>
        ): PocketMeta {
            val saved = styles[pocketName.trim().lowercase()]
            return if (saved != null) {
                saved.copy(
                    currency = saved.currency.trim().uppercase().ifBlank { "IDR" },
                    monthlyBudget = if (saved.monthlyBudget.isFinite() && saved.monthlyBudget > 0.0) saved.monthlyBudget else 0.0
                )
            } else {
                val (icon, color) = PocketStyleDefaults.defaultStyleForName(pocketName)
                PocketMeta(
                    name = pocketName,
                    iconId = icon.id,
                    colorId = color.id,
                    currency = "IDR",
                    monthlyBudget = 0.0
                )
            }
        }
    }
}
