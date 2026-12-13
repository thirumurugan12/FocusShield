package com.focusshield.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AppBlockerService : AccessibilityService() {

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.brave.browser",
        "com.brave.browser_beta",
        "com.brave.browser_nightly",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "org.mozilla.focus",
        "com.duckduckgo.mobile.android",
        "com.kiwibrowser.browser",
        "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser",
        "com.android.browser"
    )

    private val safeWhitelist = setOf(
        "com.focusshield.app",
        // Essential Payments & Messaging
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "com.whatsapp",
        "com.whatsapp.w4b",
        // Maps & Navigation
        "com.google.android.apps.maps",
        // Phone / Dialer
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.incallui",
        "com.android.phone",
        "com.android.server.telecom",
        // System UI & Launchers
        "com.android.systemui",
        "com.miui.home",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.oppo.launcher",
        "com.vivo.launcher",
        "com.oneplus.launcher"
    )

    private val handler = Handler(Looper.getMainLooper())
    private var lastActivityLaunchTime = 0L
    private var lastCountIncrementTime = 0L

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            try {
                RuleManager.checkAndCompleteFocusSessionIfExpired(this@AppBlockerService)
                scanActiveScreen(null)
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 160L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(watchdogRunnable)
        handler.post(watchdogRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            scanActiveScreen(event)
        } catch (_: Exception) {
        }
    }

    private fun scanActiveScreen(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow
        val activePkg = rootNode?.packageName?.toString()
            ?: event?.packageName?.toString()
            ?: return

        if (activePkg in safeWhitelist) return

        val prefs = getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE)
        val securityMode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"

        // Strict Mode: Block System Settings & Package Installer to prevent disabling or uninstall
        if (securityMode == "STRICT" &&
            (activePkg == "com.android.settings" || activePkg.contains("packageinstaller", ignoreCase = true))
        ) {
            enforceHardBlock("Settings Locked (Strict Mode)")
            return
        }

        val rules = RuleManager.getRules(this)
        val inFocusSession = RuleManager.isFocusSessionActive(this)

        // 1. Check App Rules
        val matchedAppRule = rules.firstOrNull { !it.isWebsite && it.id.equals(activePkg, ignoreCase = true) }
        if (matchedAppRule != null && RuleManager.shouldBlockRule(this, matchedAppRule)) {
            val label = if (inFocusSession) "Focus Session • ${matchedAppRule.label}" else matchedAppRule.label
            enforceHardBlock(label)
            return
        }

        // 1b. Focus session: common distraction apps are blocked even without a rule
        if (inFocusSession && activePkg.lowercase() in RuleManager.FOCUS_DISTRACTION_APPS) {
            enforceHardBlock("Focus Session • ${appLabelOf(activePkg)}")
            return
        }

        // 2. Check Browser Websites
        val isBrowser = activePkg in browserPackages ||
            activePkg.contains("browser", ignoreCase = true) ||
            activePkg.contains("chrome", ignoreCase = true) ||
            activePkg.contains("brave", ignoreCase = true) ||
            activePkg.contains("firefox", ignoreCase = true)

        if (isBrowser && rootNode != null) {
            val activeWebRules = rules.filter { it.isWebsite && RuleManager.shouldBlockRule(this, it) }
            val domains = (activeWebRules.map { RuleManager.normalizeDomain(it.id) } +
                (if (inFocusSession) RuleManager.FOCUS_DISTRACTION_SITES else emptyList()))
                .filter { it.isNotEmpty() }
                .distinct()
            if (domains.isNotEmpty()) {
                val matchedDomain = findBlockedDomain(rootNode, domains, 0)
                if (matchedDomain != null) {
                    val label = if (inFocusSession) "Focus Session • $matchedDomain" else matchedDomain
                    enforceHardBlock(label)
                }
            }
        }
    }

    private fun appLabelOf(pkg: String): String {
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun findBlockedDomain(node: AccessibilityNodeInfo?, domains: List<String>, depth: Int): String? {
        if (node == null || depth > 18) return null

        val viewId = node.viewIdResourceName?.lowercase() ?: ""
        val className = node.className?.toString() ?: ""
        val rawText = node.text?.toString()?.lowercase()?.trim() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase()?.trim() ?: ""

        val isUrlField = viewId.contains("url") ||
            viewId.contains("address") ||
            viewId.contains("location") ||
            viewId.contains("omnibox") ||
            viewId.contains("toolbar") ||
            className.contains("EditText") ||
            (rawText.length in 4..180 && rawText.contains("."))

        if (isUrlField) {
            val hit = domains.firstOrNull { matchesDomain(rawText, it) || matchesDomain(contentDesc, it) }
            if (hit != null) return hit
        }

        for (i in 0 until node.childCount) {
            val childFound = findBlockedDomain(node.getChild(i), domains, depth + 1)
            if (childFound != null) return childFound
        }
        return null
    }

    private fun matchesDomain(text: String, domain: String): Boolean {
        if (text.isEmpty() || domain.isEmpty()) return false
        var idx = text.indexOf(domain)
        while (idx >= 0) {
            val beforeOk = idx == 0 || !isHostChar(text[idx - 1])
            val afterIdx = idx + domain.length
            val afterOk = afterIdx >= text.length || !isHostChar(text[afterIdx])
            if (beforeOk && afterOk) return true
            idx = text.indexOf(domain, idx + 1)
        }
        return false
    }

    private fun isHostChar(ch: Char): Boolean {
        return ch.isLetterOrDigit() || ch == '-'
    }

    private fun enforceHardBlock(target: String) {
        val now = System.currentTimeMillis()
        performGlobalAction(GLOBAL_ACTION_HOME)

        if (now - lastCountIncrementTime > 1000L) {
            lastCountIncrementTime = now
            RuleManager.recordBlockedUrge(this)
        }

        if (now - lastActivityLaunchTime > 300L) {
            lastActivityLaunchTime = now
            val blockIntent = Intent(this, BlockedActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra("BLOCKED_TARGET", target)
            }
            startActivity(blockIntent)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(watchdogRunnable)
        super.onDestroy()
    }

    override fun onInterrupt() {}
}
