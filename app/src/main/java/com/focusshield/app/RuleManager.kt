package com.focusshield.app

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppRule(
    val id: String,
    val label: String,
    val isWebsite: Boolean,
    val mode: String, // "ALWAYS", "SCHEDULE_ALLOW", "SCHEDULE_BLOCK", "DAILY_LIMIT"
    val startHour: Int = 8,
    val startMinute: Int = 0,
    val endHour: Int = 9,
    val endMinute: Int = 0,
    val dailyLimitMinutes: Int = 30,
    val enabled: Boolean = true
)

data class UsedAppStat(
    val packageName: String,
    val appName: String,
    val minutes: Int
)

object RuleManager {

    const val PREF_NAME = "FocusShieldPrefs"
    private const val KEY_RULES = "custom_rules_json"
    private const val KEY_BLOCKED_HISTORY = "blocked_history_json"
    private const val KEY_FOCUS_HISTORY = "focus_history_json"
    private const val KEY_FOCUS_END_MS = "focus_session_end_ms"
    private const val KEY_FOCUS_START_MS = "focus_session_start_ms"
    private const val KEY_FOCUS_TOTAL_MS = "focus_session_total_ms"
    private const val KEY_FOCUS_LABEL = "focus_session_label"

    private val dateKeyFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun todayKey(): String = dateKeyFormat.format(Date())

    fun getRules(context: Context): MutableList<AppRule> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RULES, null)
        if (raw == null) {
            val defaults = mutableListOf(
                AppRule("com.instagram.android", "Instagram", false, "ALWAYS", enabled = true),
                AppRule("instagram.com", "instagram.com", true, "ALWAYS", enabled = true),
                AppRule("facebook.com", "facebook.com", true, "ALWAYS", enabled = true)
            )
            saveRules(context, defaults)
            return defaults
        }
        val list = mutableListOf<AppRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AppRule(
                        id = obj.getString("id"),
                        label = obj.optString("label", obj.getString("id")),
                        isWebsite = obj.optBoolean("isWebsite", false),
                        mode = obj.optString("mode", "ALWAYS"),
                        startHour = obj.optInt("startHour", 8),
                        startMinute = obj.optInt("startMinute", 0),
                        endHour = obj.optInt("endHour", 9),
                        endMinute = obj.optInt("endMinute", 0),
                        dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 30),
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveRules(context: Context, rules: List<AppRule>) {
        val arr = JSONArray()
        for (r in rules) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("label", r.label)
                put("isWebsite", r.isWebsite)
                put("mode", r.mode)
                put("startHour", r.startHour)
                put("startMinute", r.startMinute)
                put("endHour", r.endHour)
                put("endMinute", r.endMinute)
                put("dailyLimitMinutes", r.dailyLimitMinutes)
                put("enabled", r.enabled)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RULES, arr.toString())
            .apply()
    }

    fun addOrUpdateRule(context: Context, rule: AppRule) {
        val normalizedId = if (rule.isWebsite) normalizeDomain(rule.id) else rule.id.trim()
        val normalizedRule = rule.copy(id = normalizedId)
        val list = getRules(context)
        val idx = list.indexOfFirst { it.id.equals(normalizedRule.id, ignoreCase = true) }
        if (idx >= 0) list[idx] = normalizedRule else list.add(0, normalizedRule)
        saveRules(context, list)
    }

    fun toggleRule(context: Context, id: String, enabled: Boolean) {
        val list = getRules(context)
        val idx = list.indexOfFirst { it.id.equals(id, ignoreCase = true) }
        if (idx >= 0) {
            list[idx] = list[idx].copy(enabled = enabled)
            saveRules(context, list)
        }
    }

    fun removeRule(context: Context, id: String) {
        val list = getRules(context).filterNot { it.id.equals(id, ignoreCase = true) }
        saveRules(context, list)
    }

    /** Starter list for the Adult Shield template. */
    val ADULT_DOMAINS = listOf(
        "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com",
        "redtube.com", "youporn.com", "onlyfans.com"
    )

    /** Apps blocked during a focus session even if the user has no rule for them. */
    val FOCUS_DISTRACTION_APPS = setOf(
        "com.instagram.android", "com.google.android.youtube", "com.facebook.katana",
        "com.facebook.lite", "com.snapchat.android", "com.twitter.android", "com.reddit.frontpage",
        "com.pinterest", "com.netflix.mediaclient", "com.zhiliaoapp.musically",
        "com.instagram.barcelona", "in.mohalla.sharechat", "com.google.android.apps.youtube.music",
        "com.amazon.avod.thirdpartyclient", "in.startv.hotstar"
    )

    /** Websites blocked in browsers during a focus session. */
    val FOCUS_DISTRACTION_SITES = listOf(
        "instagram.com", "youtube.com", "facebook.com", "x.com", "twitter.com",
        "reddit.com", "netflix.com", "snapchat.com"
    ) + ADULT_DOMAINS

    fun isAdultRule(rule: AppRule): Boolean = rule.isWebsite && rule.id.lowercase() in ADULT_DOMAINS

    /** Rules that count against the free-plan limit (the adult shield is always free). */
    fun userRuleCount(rules: List<AppRule>): Int = rules.count { !isAdultRule(it) }

    fun normalizeDomain(raw: String): String {
        return raw.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
    }

    fun applyQuickTemplate(context: Context, templateId: String): String {
        val current = getRules(context)
        val socialSeed = listOf(
            Triple("com.instagram.android", "Instagram", false),
            Triple("com.google.android.youtube", "YouTube", false),
            Triple("instagram.com", "instagram.com", true),
            Triple("youtube.com", "youtube.com", true)
        )
        val socialAppsSeed = listOf(
            Triple("com.instagram.android", "Instagram", false),
            Triple("com.facebook.katana", "Facebook", false),
            Triple("com.twitter.android", "X (Twitter)", false),
            Triple("com.zhiliaoapp.musically", "TikTok", false),
            Triple("com.reddit.frontpage", "Reddit", false)
        )

        return when (templateId) {
            "morning_1hr" -> {
                for ((id, label, isWeb) in socialSeed) {
                    val existing = current.indexOfFirst { it.id.equals(id, true) }
                    val updated = AppRule(id, label, isWeb, "SCHEDULE_ALLOW", 8, 0, 9, 0, 30, true)
                    if (existing >= 0) current[existing] = updated else current.add(updated)
                }
                saveRules(context, current)
                "Morning 1 Hr applied (08:00–09:00 allow window)"
            }
            "social_cap_30m" -> {
                for ((id, label, isWeb) in socialAppsSeed) {
                    val existing = current.indexOfFirst { it.id.equals(id, true) }
                    val updated = AppRule(id, label, isWeb, "DAILY_LIMIT", 8, 0, 9, 0, 30, true)
                    if (existing >= 0) current[existing] = updated else current.add(updated)
                }
                saveRules(context, current)
                "30m Social Cap applied to social apps"
            }
            "full_lockdown" -> {
                val updatedList = current.map { it.copy(mode = "ALWAYS", enabled = true) }.toMutableList()
                for ((id, label, isWeb) in socialSeed) {
                    if (updatedList.none { it.id.equals(id, true) }) {
                        updatedList.add(AppRule(id, label, isWeb, "ALWAYS", enabled = true))
                    }
                }
                saveRules(context, updatedList)
                "Full Lockdown active (24/7 block on all rules)"
            }
            "deep_work" -> {
                val updatedList = if (current.isEmpty()) {
                    socialSeed.map { (id, label, isWeb) ->
                        AppRule(id, label, isWeb, "SCHEDULE_BLOCK", 9, 0, 17, 0, 30, true)
                    }.toMutableList()
                } else {
                    current.map {
                        if (isAdultRule(it)) it else it.copy(mode = "SCHEDULE_BLOCK", startHour = 9, startMinute = 0, endHour = 17, endMinute = 0, enabled = true)
                    }.toMutableList()
                }
                saveRules(context, updatedList)
                "Deep Work applied (Blocked 09:00–17:00)"
            }
            "adult_shield" -> {
                for (d in ADULT_DOMAINS) {
                    val existing = current.indexOfFirst { it.id.equals(d, true) }
                    val updated = AppRule(d, d, true, "ALWAYS", 8, 0, 9, 0, 30, true)
                    if (existing >= 0) current[existing] = updated else current.add(updated)
                }
                saveRules(context, current)
                "Adult Shield on (7 sites, always blocked)"
            }
            else -> "Template applied"
        }
    }

    fun shouldBlockRule(context: Context, rule: AppRule): Boolean {
        if (!rule.enabled) return false
        if (isFocusSessionActive(context)) return true
        return when (rule.mode) {
            "ALWAYS" -> true
            "SCHEDULE_ALLOW" -> !isCurrentTimeInWindow(rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "SCHEDULE_BLOCK" -> isCurrentTimeInWindow(rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "DAILY_LIMIT" -> {
                if (rule.isWebsite) return true
                val usedMinutes = getTodayUsageMinutes(context, rule.id)
                usedMinutes >= rule.dailyLimitMinutes
            }
            else -> true
        }
    }

    private fun isCurrentTimeInWindow(startH: Int, startM: Int, endH: Int, endM: Int): Boolean {
        val cal = Calendar.getInstance()
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMins = startH * 60 + startM
        val endMins = endH * 60 + endM
        return if (startMins <= endMins) {
            nowMins in startMins until endMins
        } else {
            nowMins >= startMins || nowMins < endMins
        }
    }

    private fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun getTodayUsageMinutes(context: Context, pkgName: String): Int {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val start = startOfTodayMillis()
            val end = System.currentTimeMillis()
            val agg = usm.queryAndAggregateUsageStats(start, end)
            val totalMs = agg?.get(pkgName)?.totalTimeInForeground ?: 0L
            (totalMs / 60000L).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun getTopUsedApps(context: Context, limit: Int = 8): List<UsedAppStat> {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val pm = context.packageManager
            val agg = usm.queryAndAggregateUsageStats(startOfTodayMillis(), System.currentTimeMillis())
                ?: return emptyList()

            val excluded = setOf(
                context.packageName,
                "com.android.systemui",
                "com.google.android.apps.nexuslauncher",
                "com.miui.home",
                "com.sec.android.app.launcher",
                "com.android.launcher",
                "com.android.launcher3"
            )

            agg.values
                .filter { it.packageName !in excluded && it.totalTimeInForeground >= 30_000L }
                .sortedByDescending { it.totalTimeInForeground }
                .take(limit)
                .map { stat ->
                    val label = try {
                        val info = pm.getApplicationInfo(stat.packageName, 0)
                        pm.getApplicationLabel(info).toString()
                    } catch (_: Exception) {
                        stat.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                    }
                    UsedAppStat(
                        packageName = stat.packageName,
                        appName = label,
                        minutes = (stat.totalTimeInForeground / 60000L).toInt().coerceAtLeast(1)
                    )
                }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getTodayTotalScreenMinutes(context: Context): Int {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val agg = usm.queryAndAggregateUsageStats(startOfTodayMillis(), System.currentTimeMillis())
                ?: return 0
            val pm = context.packageManager
            val excluded = setOf(
                "com.android.systemui",
                "com.google.android.apps.nexuslauncher",
                "com.miui.home",
                "com.sec.android.app.launcher",
                "com.android.launcher",
                "com.android.launcher3"
            )
            var totalMs = 0L
            for ((pkg, stat) in agg) {
                if (pkg in excluded) continue
                val isLauncherOrSys = try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        pm.getLaunchIntentForPackage(pkg) == null
                } catch (_: Exception) {
                    false
                }
                if (!isLauncherOrSys) {
                    totalMs += stat.totalTimeInForeground
                }
            }
            (totalMs / 60000L).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun formatRuleSummary(context: Context, rule: AppRule): String {
        return when (rule.mode) {
            "ALWAYS" -> "Always Blocked • 24/7 Shield"
            "SCHEDULE_ALLOW" -> String.format(Locale.US, "Allowed only %02d:%02d – %02d:%02d", rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "SCHEDULE_BLOCK" -> String.format(Locale.US, "Blocked during %02d:%02d – %02d:%02d", rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "DAILY_LIMIT" -> {
                val used = getTodayUsageMinutes(context, rule.id)
                "Daily Limit: ${rule.dailyLimitMinutes}m (${used}m used today)"
            }
            else -> "Active"
        }
    }

    // ==================== BLOCKED URGES & INSIGHTS ====================

    fun recordBlockedUrge(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val total = prefs.getInt("blocked_count", 0) + 1
        val history = getHistoryMap(context, KEY_BLOCKED_HISTORY)
        val key = todayKey()
        history[key] = (history[key] ?: 0) + 1
        prefs.edit()
            .putInt("blocked_count", total)
            .putString(KEY_BLOCKED_HISTORY, mapToJsonString(history))
            .apply()
    }

    fun getBlockedToday(context: Context): Int {
        val history = getHistoryMap(context, KEY_BLOCKED_HISTORY)
        return history[todayKey()] ?: 0
    }

    fun getTotalBlocked(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("blocked_count", 0)
    }

    // ==================== FOCUS SESSION TIMER ====================

    fun startFocusSession(context: Context, durationMinutes: Int, label: String = "Focus Session") {
        val now = System.currentTimeMillis()
        val totalMs = durationMinutes.coerceIn(1, 360) * 60_000L
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_FOCUS_START_MS, now)
            .putLong(KEY_FOCUS_END_MS, now + totalMs)
            .putLong(KEY_FOCUS_TOTAL_MS, totalMs)
            .putString(KEY_FOCUS_LABEL, label)
            .apply()
    }

    fun stopFocusSession(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val startMs = prefs.getLong(KEY_FOCUS_START_MS, 0L)
        val endMs = prefs.getLong(KEY_FOCUS_END_MS, 0L)
        var creditedMins = 0
        if (startMs > 0L && endMs > 0L) {
            val effectiveEnd = minOf(System.currentTimeMillis(), endMs)
            creditedMins = ((effectiveEnd - startMs) / 60_000L).toInt().coerceAtLeast(0)
            if (creditedMins > 0) {
                addTodayFocusMinutes(context, creditedMins)
            }
        }
        prefs.edit()
            .remove(KEY_FOCUS_START_MS)
            .remove(KEY_FOCUS_END_MS)
            .remove(KEY_FOCUS_TOTAL_MS)
            .remove(KEY_FOCUS_LABEL)
            .apply()
        return creditedMins
    }

    fun checkAndCompleteFocusSessionIfExpired(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val endMs = prefs.getLong(KEY_FOCUS_END_MS, 0L)
        if (endMs <= 0L) return false
        val now = System.currentTimeMillis()
        if (now >= endMs) {
            val totalMs = prefs.getLong(KEY_FOCUS_TOTAL_MS, 0L)
            val mins = (totalMs / 60_000L).toInt().coerceAtLeast(1)
            addTodayFocusMinutes(context, mins)
            prefs.edit()
                .remove(KEY_FOCUS_START_MS)
                .remove(KEY_FOCUS_END_MS)
                .remove(KEY_FOCUS_TOTAL_MS)
                .remove(KEY_FOCUS_LABEL)
                .apply()
            return true
        }
        return false
    }

    fun isFocusSessionActive(context: Context): Boolean {
        checkAndCompleteFocusSessionIfExpired(context)
        val endMs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_FOCUS_END_MS, 0L)
        return endMs > System.currentTimeMillis()
    }

    fun getFocusSessionRemainingSeconds(context: Context): Int {
        if (!isFocusSessionActive(context)) return 0
        val endMs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_FOCUS_END_MS, 0L)
        return ((endMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
    }

    fun getFocusSessionState(context: Context): JSONObject {
        val active = isFocusSessionActive(context)
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val endMs = prefs.getLong(KEY_FOCUS_END_MS, 0L)
        val totalMs = prefs.getLong(KEY_FOCUS_TOTAL_MS, 0L)
        val label = prefs.getString(KEY_FOCUS_LABEL, "Focus Session") ?: "Focus Session"
        val remainingSec = if (active) ((endMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0) else 0
        return JSONObject().apply {
            put("active", active)
            put("remainingSeconds", remainingSec)
            put("totalSeconds", (totalMs / 1000L).toInt().coerceAtLeast(0))
            put("endMs", endMs)
            put("label", label)
        }
    }

    private fun addTodayFocusMinutes(context: Context, minutes: Int) {
        if (minutes <= 0) return
        val history = getHistoryMap(context, KEY_FOCUS_HISTORY)
        val key = todayKey()
        history[key] = (history[key] ?: 0) + minutes
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOCUS_HISTORY, mapToJsonString(history))
            .apply()
    }

    fun getTodayFocusMinutes(context: Context): Int {
        val history = getHistoryMap(context, KEY_FOCUS_HISTORY)
        return history[todayKey()] ?: 0
    }

    fun getWeeklyFocusData(context: Context): JSONArray {
        val focusHistory = getHistoryMap(context, KEY_FOCUS_HISTORY)
        val blockedHistory = getHistoryMap(context, KEY_BLOCKED_HISTORY)
        val dayLabelFmt = SimpleDateFormat("EEE", Locale.US)
        val arr = JSONArray()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        val today = todayKey()
        for (i in 0 until 7) {
            val d = cal.time
            val key = dateKeyFormat.format(d)
            val obj = JSONObject().apply {
                put("date", key)
                put("day", dayLabelFmt.format(d))
                put("focusMinutes", focusHistory[key] ?: 0)
                put("blockedCount", blockedHistory[key] ?: 0)
                put("isToday", key == today)
            }
            arr.put(obj)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return arr
    }

    fun getFocusScore(context: Context, screenMinutes: Int): Int {
        val activeRulesCount = getRules(context).count { it.enabled }
        val focusMinsToday = getTodayFocusMinutes(context)
        val blockedToday = getBlockedToday(context)

        var score = 55
        score += (activeRulesCount * 4).coerceAtMost(20)
        score += (focusMinsToday / 4).coerceAtMost(15)
        score += (blockedToday * 2).coerceAtMost(10)
        if (screenMinutes > 240) {
            score -= ((screenMinutes - 240) / 30).coerceAtMost(15)
        }
        return score.coerceIn(10, 100)
    }

    // ==================== ACCOUNT & BACKUP ====================

    fun exportBackupJson(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val root = JSONObject().apply {
            put("app", "FocusShield")
            put("version", "4.0")
            put("exportedAt", System.currentTimeMillis())
            put("accountName", prefs.getString("account_name", "") ?: "")
            put("accountEmail", prefs.getString("account_email", "") ?: "")
            put("rules", JSONArray().apply {
                for (r in getRules(context)) {
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("label", r.label)
                        put("isWebsite", r.isWebsite)
                        put("mode", r.mode)
                        put("startHour", r.startHour)
                        put("startMinute", r.startMinute)
                        put("endHour", r.endHour)
                        put("endMinute", r.endMinute)
                        put("dailyLimitMinutes", r.dailyLimitMinutes)
                        put("enabled", r.enabled)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun importBackupJson(context: Context, rawJson: String): Int {
        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("rules")
        val imported = mutableListOf<AppRule>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.getString("id")
            val isWeb = obj.optBoolean("isWebsite", false)
            imported.add(
                AppRule(
                    id = if (isWeb) normalizeDomain(id) else id,
                    label = obj.optString("label", id),
                    isWebsite = isWeb,
                    mode = obj.optString("mode", "ALWAYS"),
                    startHour = obj.optInt("startHour", 8),
                    startMinute = obj.optInt("startMinute", 0),
                    endHour = obj.optInt("endHour", 9),
                    endMinute = obj.optInt("endMinute", 0),
                    dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 30),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        saveRules(context, imported)
        return imported.size
    }

    private fun getHistoryMap(context: Context, prefKey: String): MutableMap<String, Int> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(prefKey, null)
            ?: return mutableMapOf()
        val map = mutableMapOf<String, Int>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 0)
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun mapToJsonString(map: Map<String, Int>): String {
        val obj = JSONObject()
        // Retain last 30 days to keep SharedPreferences small
        map.entries.sortedByDescending { it.key }.take(30).forEach { (k, v) ->
            obj.put(k, v)
        }
        return obj.toString()
    }
}
