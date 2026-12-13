package com.focusshield.app

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var isUnlockedThisSession = false
    private var launchingExternalSettings = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applySystemBarTheme(getSavedTheme())

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0E2B"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            overScrollMode = WebView.OVER_SCROLL_NEVER
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            addJavascriptInterface(FocusShieldBridge(), "FocusShieldBridge")
        }

        setContentView(webView)
        webView.loadUrl("file:///android_asset/focusshield_ui.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){ return window.handleBackPress ? window.handleBackPress() : 'exit'; })()"
                ) { result ->
                    if (result == null || !result.contains("handled")) {
                        finish()
                    }
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        launchingExternalSettings = false
        RuleManager.checkAndCompleteFocusSessionIfExpired(this)
        if (::webView.isInitialized) {
            webView.evaluateJavascript("window.onNativeResume && window.onNativeResume();", null)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!launchingExternalSettings) {
            val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
            val mode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"
            val pin = prefs.getString("security_pin", "") ?: ""
            if ((mode == "LOCK" || mode == "STRICT") && pin.isNotEmpty()) {
                isUnlockedThisSession = false
            }
        }
    }

    private fun getSavedTheme(): String {
        return getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
            .getString("ui_theme", "dark") ?: "dark"
    }

    private fun applySystemBarTheme(theme: String) {
        val isLight = theme == "light"
        window.statusBarColor = Color.parseColor(if (isLight) "#E7EEFF" else "#0B0E2B")
        window.navigationBarColor = Color.parseColor(if (isLight) "#DCE6FF" else "#171C52")
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
    }

    private fun isCurrentlyLocked(): Boolean {
        val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"
        val pin = prefs.getString("security_pin", "") ?: ""
        return (mode == "LOCK" || mode == "STRICT") && pin.isNotEmpty() && !isUnlockedThisSession
    }

    private fun buildStateJson(): JSONObject {
        val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"
        val savedPin = prefs.getString("security_pin", "") ?: ""
        val accountName = prefs.getString("account_name", "") ?: ""
        val accountEmail = prefs.getString("account_email", "") ?: ""
        val theme = getSavedTheme()
        val locked = isCurrentlyLocked()

        if (locked) {
            return JSONObject().apply {
                put("version", "4.0")
                put("locked", true)
                put("securityMode", mode)
                put("theme", theme)
                put("hasRecoveryEmail", accountEmail.isNotBlank())
                put("accountName", accountName)
            }
        }

        val hasAcc = isAccessibilityEnabled()
        val hasUsage = hasUsageStatsPermission()
        val rules = RuleManager.getRules(this)
        val topUsage = if (hasUsage) RuleManager.getTopUsedApps(this, 8) else emptyList()
        val screenTimeMins = if (hasUsage) RuleManager.getTodayTotalScreenMinutes(this) else 0
        val blockedToday = RuleManager.getBlockedToday(this)
        val totalBlocked = RuleManager.getTotalBlocked(this)
        val focusState = RuleManager.getFocusSessionState(this)
        val weeklyFocus = RuleManager.getWeeklyFocusData(this)
        val todayFocusMins = RuleManager.getTodayFocusMinutes(this)
        val focusScore = RuleManager.getFocusScore(this, screenTimeMins)

        val rulesArr = JSONArray()
        for (r in rules) {
            rulesArr.put(JSONObject().apply {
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
                put("summary", RuleManager.formatRuleSummary(this@MainActivity, r))
                put("todayUsedMinutes", if (!r.isWebsite && hasUsage) RuleManager.getTodayUsageMinutes(this@MainActivity, r.id) else 0)
            })
        }

        val topAppsArr = JSONArray()
        for (app in topUsage) {
            topAppsArr.put(JSONObject().apply {
                put("packageName", app.packageName)
                put("appName", app.appName)
                put("minutes", app.minutes)
            })
        }

        return JSONObject().apply {
            put("version", "4.0")
            put("locked", false)
            put("hasPin", savedPin.length == 4)
            put("securityMode", mode)
            put("theme", theme)
            put("hasAccessibility", hasAcc)
            put("isPremium", Premium.isPremium(this@MainActivity))
            put("priceMonth", Premium.PRICE_MONTH)
            put("priceYear", Premium.PRICE_YEAR)
            put("freeRuleLimit", Premium.FREE_RULE_LIMIT)
            put("userRuleCount", RuleManager.userRuleCount(rules))
            put("hasUsageStats", hasUsage)
            put("screenTimeMinutes", screenTimeMins)
            put("blockedToday", blockedToday)
            put("totalBlocked", totalBlocked)
            put("activeRulesCount", rules.count { it.enabled })
            put("focusScore", focusScore)
            put("todayFocusMinutes", todayFocusMins)
            put("focusSession", focusState)
            put("account", JSONObject().apply {
                put("name", accountName)
                put("email", accountEmail)
                put("signedIn", accountName.isNotBlank() || accountEmail.isNotBlank())
            })
            put("rules", rulesArr)
            put("topApps", topAppsArr)
            put("weeklyFocus", weeklyFocus)
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val mine = android.content.ComponentName(this, AppBlockerService::class.java)
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val item = splitter.next()
            // Phones store either "pkg/pkg.Service" or the short form "pkg/.Service"
            val comp = android.content.ComponentName.unflattenFromString(item)
            if (comp != null && comp == mine) return true
            if (item.equals(mine.flattenToString(), ignoreCase = true) ||
                item.equals(mine.flattenToShortString(), ignoreCase = true)) return true
        }
        return false
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    inner class FocusShieldBridge {

        @JavascriptInterface
        fun getDashboardState(): String {
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun getInstalledApps(): String {
            if (isCurrentlyLocked()) return "[]"
            val pm = packageManager
            val apps = pm.getInstalledApplications(0)
                .filter { info ->
                    val isUserApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                    val hasLauncher = pm.getLaunchIntentForPackage(info.packageName) != null
                    info.packageName != packageName && (isUserApp || hasLauncher)
                }
                .map { info ->
                    val label = try {
                        pm.getApplicationLabel(info).toString()
                    } catch (_: Exception) {
                        info.packageName
                    }
                    label to info.packageName
                }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }

            val arr = JSONArray()
            for ((label, pkg) in apps) {
                arr.put(JSONObject().apply {
                    put("label", label)
                    put("packageName", pkg)
                })
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun saveRule(
            id: String,
            label: String,
            isWebsite: Boolean,
            mode: String,
            startHour: Int,
            startMinute: Int,
            endHour: Int,
            endMinute: Int,
            dailyLimitMinutes: Int,
            enabled: Boolean
        ): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            val cleanId = if (isWebsite) RuleManager.normalizeDomain(id) else id.trim()
            val rulesNow = RuleManager.getRules(this@MainActivity)
            val isNewRule = rulesNow.none { it.id.equals(cleanId, ignoreCase = true) }
            if (isNewRule && !Premium.isPremium(this@MainActivity) &&
                RuleManager.userRuleCount(rulesNow) >= Premium.FREE_RULE_LIMIT
            ) {
                return buildStateJson().toString()
            }
            if (cleanId.isNotEmpty()) {
                val cleanLabel = label.trim().ifEmpty { cleanId }
                RuleManager.addOrUpdateRule(
                    this@MainActivity,
                    AppRule(
                        id = cleanId,
                        label = cleanLabel,
                        isWebsite = isWebsite,
                        mode = mode,
                        startHour = startHour.coerceIn(0, 23),
                        startMinute = startMinute.coerceIn(0, 59),
                        endHour = endHour.coerceIn(0, 23),
                        endMinute = endMinute.coerceIn(0, 59),
                        dailyLimitMinutes = dailyLimitMinutes.coerceIn(1, 720),
                        enabled = enabled
                    )
                )
            }
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun toggleRule(id: String, enabled: Boolean): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            RuleManager.toggleRule(this@MainActivity, id, enabled)
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun deleteRule(id: String): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            RuleManager.removeRule(this@MainActivity, id)
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun applyQuickTemplate(templateId: String): String {
            if (isCurrentlyLocked()) {
                return JSONObject().apply {
                    put("ok", false)
                    put("state", buildStateJson())
                }.toString()
            }
            if (templateId == "full_lockdown" && !Premium.isPremium(this@MainActivity)) {
                return JSONObject().apply {
                    put("ok", false)
                    put("needsPremium", true)
                    put("state", buildStateJson())
                }.toString()
            }
            val msg = RuleManager.applyQuickTemplate(this@MainActivity, templateId)
            return JSONObject().apply {
                put("ok", true)
                put("toast", msg)
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun startFocusSession(minutes: Int, label: String): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            RuleManager.startFocusSession(this@MainActivity, minutes, label)
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun stopFocusSession(): String {
            if (isCurrentlyLocked()) {
                return JSONObject().apply {
                    put("creditedMinutes", 0)
                    put("state", buildStateJson())
                }.toString()
            }
            val credited = RuleManager.stopFocusSession(this@MainActivity)
            return JSONObject().apply {
                put("creditedMinutes", credited)
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun startPremiumPurchase(plan: String): String {
            val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (debuggable) {
                // Debug builds unlock Premium for testing. Release builds must use Play Billing.
                Premium.setPremium(this@MainActivity, true)
                return JSONObject().apply {
                    put("ok", true)
                    put("toast", "Premium unlocked (debug build)")
                    put("state", buildStateJson())
                }.toString()
            }
            // TODO: launch Google Play Billing for the selected plan ("month" or "year").
            return JSONObject().apply {
                put("ok", false)
                put("toast", "Payments are coming soon")
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun setTheme(theme: String): String {
            val normalized = if (theme == "light") "light" else "dark"
            getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("ui_theme", normalized)
                .apply()
            runOnUiThread { applySystemBarTheme(normalized) }
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun openAccessibilitySettings() {
            launchingExternalSettings = true
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        @JavascriptInterface
        fun openUsageAccessSettings() {
            launchingExternalSettings = true
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        @JavascriptInterface
        fun verifyPin(pin: String): String {
            val savedPin = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
                .getString("security_pin", "") ?: ""
            val ok = savedPin.isNotEmpty() && pin.trim() == savedPin
            if (ok) {
                isUnlockedThisSession = true
            }
            return JSONObject().apply {
                put("ok", ok)
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun recoverPinWithEmail(email: String, newPin: String): String {
            val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
            val savedEmail = prefs.getString("account_email", "") ?: ""
            val cleanNewPin = newPin.trim()
            if (savedEmail.isBlank()) {
                return JSONObject().apply {
                    put("ok", false)
                    put("error", "No recovery email saved in local profile.")
                }.toString()
            }
            if (!email.trim().equals(savedEmail.trim(), ignoreCase = true)) {
                return JSONObject().apply {
                    put("ok", false)
                    put("error", "Email does not match your saved recovery email.")
                }.toString()
            }
            if (cleanNewPin.length != 4 || !cleanNewPin.all { it.isDigit() }) {
                return JSONObject().apply {
                    put("ok", false)
                    put("error", "New PIN must be exactly 4 digits.")
                }.toString()
            }
            prefs.edit().putString("security_pin", cleanNewPin).apply()
            isUnlockedThisSession = true
            return JSONObject().apply {
                put("ok", true)
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun setSecurityMode(mode: String, pin: String): String {
            if (isCurrentlyLocked()) {
                return JSONObject().apply {
                    put("ok", false)
                    put("error", "Unlock FocusShield first.")
                }.toString()
            }
            if ((mode.uppercase() == "LOCK" || mode.uppercase() == "STRICT") && !Premium.isPremium(this@MainActivity)) {
                return JSONObject().apply {
                    put("ok", false)
                    put("needsPremium", true)
                    put("error", "Premium required for Lock and Strict mode.")
                }.toString()
            }
            val normalizedMode = when (mode.uppercase()) {
                "LOCK", "STRICT" -> mode.uppercase()
                else -> "NORMAL"
            }
            val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
            if (normalizedMode == "LOCK" || normalizedMode == "STRICT") {
                val cleanPin = pin.trim()
                val existingPin = prefs.getString("security_pin", "") ?: ""
                val effectivePin = if (cleanPin.isNotEmpty()) cleanPin else existingPin
                if (effectivePin.length != 4 || !effectivePin.all { it.isDigit() }) {
                    return JSONObject().apply {
                        put("ok", false)
                        put("error", "Please enter a 4-digit numeric PIN.")
                    }.toString()
                }
                prefs.edit()
                    .putString("security_pin", effectivePin)
                    .putString("security_mode", normalizedMode)
                    .apply()
                isUnlockedThisSession = true
            } else {
                prefs.edit().putString("security_mode", "NORMAL").apply()
            }
            return JSONObject().apply {
                put("ok", true)
                put("state", buildStateJson())
            }.toString()
        }

        @JavascriptInterface
        fun saveAccount(name: String, email: String): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("account_name", name.trim())
                .putString("account_email", email.trim())
                .apply()
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun signOutAccount(): String {
            if (isCurrentlyLocked()) return buildStateJson().toString()
            getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("account_name")
                .remove("account_email")
                .apply()
            return buildStateJson().toString()
        }

        @JavascriptInterface
        fun copyBackupToClipboard(): String {
            if (isCurrentlyLocked()) {
                return JSONObject().apply { put("ok", false) }.toString()
            }
            val json = RuleManager.exportBackupJson(this@MainActivity)
            val count = RuleManager.getRules(this@MainActivity).size
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("FocusShield Rules Backup", json))
            }
            return JSONObject().apply {
                put("ok", true)
                put("count", count)
                put("backup", json)
            }.toString()
        }

        @JavascriptInterface
        fun restoreBackupFromJson(rawJson: String): String {
            if (isCurrentlyLocked()) {
                return JSONObject().apply {
                    put("ok", false)
                    put("error", "Unlock FocusShield first.")
                }.toString()
            }
            return try {
                val count = RuleManager.importBackupJson(this@MainActivity, rawJson)
                JSONObject().apply {
                    put("ok", true)
                    put("count", count)
                    put("state", buildStateJson())
                }.toString()
            } catch (_: Exception) {
                JSONObject().apply {
                    put("ok", false)
                    put("error", "Invalid backup JSON format.")
                }.toString()
            }
        }

        @JavascriptInterface
        fun showToast(message: String) {
            runOnUiThread {
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun exitApp() {
            runOnUiThread { finish() }
        }
    }
}
