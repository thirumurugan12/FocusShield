package com.focusshield.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var blockedCountText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0D1117"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "🛡️ FocusShield"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        val subtitle = TextView(this).apply {
            text = "Ultra Battery-Friendly • 100% Offline Privacy"
            textSize = 13f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, 8, 0, 40)
        }
        root.addView(title)
        root.addView(subtitle)

        statusText = TextView(this).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }
        val permButton = Button(this).apply {
            text = "Enable Blocker Permission"
            setBackgroundColor(Color.parseColor("#238636"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        root.addView(createCard(statusText, permButton))

        blockedCountText = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#58A6FF"))
            setTypeface(null, Typeface.BOLD)
        }
        val statsSub = TextView(this).apply {
            text = "Distractions blocked today (GPay, Calls & Maps stay unlocked)"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, 8, 0, 0)
        }
        root.addView(createCard(blockedCountText, statsSub))

        root.addView(createShieldCard(
            "📱 Social Shield",
            "Blocks Instagram, Facebook, X, Snapchat & Reddit",
            prefs.getBoolean("social_shield", true)
        ) { isChecked -> prefs.edit().putBoolean("social_shield", isChecked).apply() })

        root.addView(createShieldCard(
            "🎮 Gamer Shield",
            "Blocks BGMI, Free Fire, PUBG, COD & Mobile Games",
            prefs.getBoolean("gamer_shield", false)
        ) { isChecked -> prefs.edit().putBoolean("gamer_shield", isChecked).apply() })

        root.addView(createShieldCard(
            "⚡ Super Focus Whitelist Mode",
            "Blocks YouTube & Chrome; allows only Calls, WhatsApp, GPay & Maps",
            prefs.getBoolean("super_focus", false)
        ) { isChecked -> prefs.edit().putBoolean("super_focus", isChecked).apply() })

        scrollView.addView(root)
        setContentView(scrollView)
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val count = prefs.getInt("blocked_count", 0)
        blockedCountText.text = "🔥 $count Distractions Blocked"

        if (isAccessibilityEnabled()) {
            statusText.text = "✅ Shield Protection is ACTIVE"
            statusText.setTextColor(Color.parseColor("#3FB950"))
        } else {
            statusText.text = "⚠️ Permission Needed: Tap below & turn ON FocusShield"
            statusText.setTextColor(Color.parseColor("#F85149"))
        }
    }

    private fun createShieldCard(
        heading: String,
        desc: String,
        initialState: Boolean,
        onToggle: (Boolean) -> Unit
    ): CardView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hView = TextView(this).apply {
            text = heading
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        val dView = TextView(this).apply {
            text = desc
            textSize = 13f
            setTextColor(Color.parseColor("#8B949E"))
            setPadding(0, 6, 16, 0)
        }
        textCol.addView(hView)
        textCol.addView(dView)

        val toggle = Switch(this).apply {
            isChecked = initialState
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(textCol)
        row.addView(toggle)
        return createCard(row)
    }

    private fun createCard(vararg views: android.view.View): CardView {
        val card = CardView(this).apply {
            setCardBackgroundColor(Color.parseColor("#161B22"))
            radius = 28f
            cardElevation = 4f
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 32)
            layoutParams = params
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 36, 40, 36)
        }
        views.forEach { inner.addView(it) }
        card.addView(inner)
        return card
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expectedService = "$packageName/${AppBlockerService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expectedService, ignoreCase = true)) {
                return true
            }
        }
        return false
    }
}
