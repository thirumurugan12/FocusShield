package com.focusshield.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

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

    private val superFocusBlocked = setOf(
        "com.google.android.youtube",
        "com.android.chrome",
        "com.brave.browser",
        "com.opera.browser"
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        if (pkg in safeWhitelist) return

        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val socialOn = prefs.getBoolean("social_shield", true)
        val gamerOn = prefs.getBoolean("gamer_shield", false)
        val superFocusOn = prefs.getBoolean("super_focus", false)

        val shouldBlock = (socialOn && pkg in socialApps) ||
                (gamerOn && pkg in gamingApps) ||
                (superFocusOn && (pkg in socialApps || pkg in gamingApps || pkg in superFocusBlocked))

        if (shouldBlock) {
            val count = prefs.getInt("blocked_count", 0) + 1
            prefs.edit().putInt("blocked_count", count).apply()

            val blockIntent = Intent(this, BlockedActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("BLOCKED_PKG", pkg)
            }
            startActivity(blockIntent)
        }
    }

    override fun onInterrupt() {
    }
}
