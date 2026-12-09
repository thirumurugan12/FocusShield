package com.focusshield.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AppBlockerService : AccessibilityService() {

    private val socialApps = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.twitter.android",
        "com.snapchat.android",
        "com.reddit.frontpage"
    )

    private val gamingApps = setOf(
        "com.pubg.imobile",
        "com.tencent.ig",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.activision.callofduty.shooter",
        "com.supercell.clashofclans"
    )

    private val supportedBrowsers = setOf(
        "com.android.chrome",
        "com.brave.browser",
        "com.opera.browser",
        "com.microsoft.emmx"
    )

    private val socialDomains = listOf(
        "instagram.com",
        "facebook.com",
        "m.facebook.com",
        "x.com",
        "twitter.com",
        "snapchat.com",
        "reddit.com"
    )

    private val superFocusDomains = listOf(
        "youtube.com",
        "m.youtube.com",
        "youtu.be"
    )

    private val safeWhitelist = setOf(
        "com.focusshield.app",
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "com.whatsapp",
        "com.google.android.apps.maps",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.settings"
    )

    private var lastBlockTime = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg in safeWhitelist) return

        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val socialOn = prefs.getBoolean("social_shield", true)
        val gamerOn = prefs.getBoolean("gamer_shield", false)
        val browserBlockOn = prefs.getBoolean("browser_shield", true)
        val superFocusOn = prefs.getBoolean("super_focus", false)

        // 1. Check Direct App Launch
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val blockApp = (socialOn && pkg in socialApps) ||
                    (gamerOn && pkg in gamingApps) ||
                    (superFocusOn && (pkg in socialApps || pkg in gamingApps || pkg == "com.google.android.youtube"))

            if (blockApp) {
                triggerBlock(prefs, pkg)
                return
            }
        }

        // 2. Check Browser URL Bar
        if ((browserBlockOn || superFocusOn) && pkg in supportedBrowsers) {
            val rootNode = rootInActiveWindow ?: return
            val detectedUrl = extractUrlFromBrowser(rootNode)?.lowercase() ?: return

            val blockSocialSite = browserBlockOn && socialOn && socialDomains.any { detectedUrl.contains(it) }
            val blockSuperSite = superFocusOn && (socialDomains.any { detectedUrl.contains(it) } || superFocusDomains.any { detectedUrl.contains(it) })

            if (blockSocialSite || blockSuperSite) {
                triggerBlock(prefs, detectedUrl)
            }
        }
    }

    private fun extractUrlFromBrowser(node: AccessibilityNodeInfo?): String? {
        if (node == null) return null
        val viewId = node.viewIdResourceName ?: ""
        if (viewId.contains("url_bar") || viewId.contains("address_bar") || viewId.contains("location_bar")) {
            return node.text?.toString()
        }
        for (i in 0 until node.childCount) {
            val result = extractUrlFromBrowser(node.getChild(i))
            if (result != null) return result
        }
        return null
    }

    private fun triggerBlock(prefs: android.content.SharedPreferences, target: String) {
        val now = System.currentTimeMillis()
        if (now - lastBlockTime < 1200) return
        lastBlockTime = now

        val count = prefs.getInt("blocked_count", 0) + 1
        prefs.edit().putInt("blocked_count", count).apply()

        val blockIntent = Intent(this, BlockedActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("BLOCKED_TARGET", target)
        }
        startActivity(blockIntent)
    }

    override fun onInterrupt() {}
}
