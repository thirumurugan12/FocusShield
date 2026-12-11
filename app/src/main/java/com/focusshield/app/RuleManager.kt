package com.focusshield.app

import android.app.usage.UsageStatsManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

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

object RuleManager {

    private const val PREF_NAME = "FocusShieldPrefs"
    private const val KEY_RULES = "custom_rules_json"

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
        val list = getRules(context)
        val idx = list.indexOfFirst { it.id.equals(rule.id, ignoreCase = true) }
        if (idx >= 0) list[idx] = rule else list.add(0, rule)
        saveRules(context, list)
    }

    fun removeRule(context: Context, id: String) {
        val list = getRules(context).filterNot { it.id.equals(id, ignoreCase = true) }
        saveRules(context, list)
    }

    fun shouldBlockRule(context: Context, rule: AppRule): Boolean {
        if (!rule.enabled) return false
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

    fun getTodayUsageMinutes(context: Context, pkgName: String): Int {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            val totalMs = stats?.filter { it.packageName == pkgName }?.sumOf { it.totalTimeInForeground } ?: 0L
            (totalMs / 60000L).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun getTopUsedApps(context: Context): List<Pair<String, Int>> {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
                ?: return emptyList()
            val grouped = mutableMapOf<String, Long>()
            for (s in stats) {
                if (s.totalTimeInForeground > 10000L) {
                    grouped[s.packageName] = (grouped[s.packageName] ?: 0L) + s.totalTimeInForeground
                }
            }
            grouped.entries
                .sortedByDescending { it.value }
                .take(8)
                .map { it.key to (it.value / 60000L).toInt() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun formatRuleSummary(context: Context, rule: AppRule): String {
        return when (rule.mode) {
            "ALWAYS" -> "Always Blocked • 24/7 Shield"
            "SCHEDULE_ALLOW" -> String.format("Allowed only %02d:%02d – %02d:%02d", rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "SCHEDULE_BLOCK" -> String.format("Blocked during %02d:%02d – %02d:%02d", rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
            "DAILY_LIMIT" -> {
                val used = getTodayUsageMinutes(context, rule.id)
                "Daily Limit: ${rule.dailyLimitMinutes}m (${used}m used today)"
            }
            else -> "Active"
        }
    }
}
