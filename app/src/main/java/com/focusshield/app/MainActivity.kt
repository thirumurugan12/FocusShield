package com.focusshield.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusBadge: TextView
    private lateinit var permButton: Button
    private lateinit var blockedCountText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#090D16"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 56, 44, 56)
        }

        // Modern Gradient Hero Banner
        val heroBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#1E293B"), Color.parseColor("#0F172A"))
            ).apply {
                cornerRadius = 42f
                setStroke(2, Color.parseColor("#334155"))
            }
            setPadding(44, 44, 44, 44)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 36)
            layoutParams = params
        }

        val appTitle = TextView(this).apply {
            text = "🛡️ FocusShield v2.0"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val tagline = TextView(this).apply {
            text = "App & Browser Blocker • 100% Offline"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 6, 0, 28)
        }

        statusBadge = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(28, 14, 28, 14)
        }

        permButton = Button(this).apply {
            text = "Enable Blocker Permission"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = 28f
            }
            val btnParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            btnParams.setMargins(0, 24, 0, 0)
            layoutParams = btnParams
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        heroBanner.addView(appTitle)
        heroBanner.addView(tagline)
        heroBanner.addView(statusBadge)
        heroBanner.addView(permButton)
        root.addView(heroBanner)

        // Stats Highlight Card
        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statsTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        blockedCountText = TextView(this).apply {
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
        }
        val statsLabel = TextView(this).apply {
            text = "Distractions Blocked (Apps & Web)"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 4, 0, 0)
        }
        statsTextCol.addView(blockedCountText)
        statsTextCol.addView(statsLabel)
        statsRow.addView(statsTextCol)
        root.addView(createModernCard(statsRow))

        // Section Header
        val sectionHeader = TextView(this).apply {
            text = "PROTECTION SHIELDS"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#64748B"))
            letterSpacing = 0.1f
            setPadding(8, 8, 0, 20)
        }
        root.addView(sectionHeader)

        // Shield Toggles
        root.addView(createShieldCard(
            "📱 Social Media App Shield",
            "Blocks Instagram, Facebook, X, Snapchat & Reddit apps",
            prefs.getBoolean("social_shield", true)
        ) { isChecked -> prefs.edit().putBoolean("social_shield", isChecked).apply() })

        root.addView(createShieldCard(
            "🌐 Browser Web Shield",
            "Blocks social sites inside Chrome, Brave, Edge & Opera",
            prefs.getBoolean("browser_shield", true)
        ) { isChecked -> prefs.edit().putBoolean("browser_shield", isChecked).apply() })

        root.addView(createShieldCard(
            "🎮 Gaming App Shield",
            "Blocks BGMI, Free Fire, PUBG, COD & Clash of Clans",
            prefs.getBoolean("gamer_shield", false)
        ) { isChecked -> prefs.edit().putBoolean("gamer_shield", isChecked).apply() })

        root.addView(createShieldCard(
            "⚡ Deep Focus Mode",
            "Blocks YouTube app & site; keeps GPay, Calls & Maps open",
            prefs.getBoolean("super_focus", false)
        ) { isChecked -> prefs.edit().putBoolean("super_focus", isChecked).apply() })

        scrollView.addView(root)
        setContentView(scrollView)
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val count = prefs.getInt("blocked_count", 0)
        blockedCountText.text = "🔥 $count Blocked"

        if (isAccessibilityEnabled()) {
            statusBadge.text = "● PROTECTION ACTIVE"
            statusBadge.setTextColor(Color.parseColor("#4ADE80"))
            statusBadge.background = GradientDrawable().apply {
                setColor(Color.parseColor("#14532D"))
                cornerRadius = 50f
            }
            permButton.visibility = View.GONE
        } else {
            statusBadge.text = "● PERMISSION REQUIRED"
            statusBadge.setTextColor(Color.parseColor("#F87171"))
            statusBadge.background = GradientDrawable().apply {
                setColor(Color.parseColor("#7F1D1D"))
                cornerRadius = 50f
            }
            permButton.visibility = View.VISIBLE
        }
    }

    private fun createShieldCard(
        heading: String,
        desc: String,
        initialState: Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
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
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
        }
        val dView = TextView(this).apply {
            text = desc
            textSize = 12.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 6, 20, 0)
        }
        textCol.addView(hView)
        textCol.addView(dView)

        val toggle = Switch(this).apply {
            isChecked = initialState
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(textCol)
        row.addView(toggle)
        return createModernCard(row)
    }

    private fun createModernCard(content: View): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131B2E"))
                cornerRadius = 36f
                setStroke(2, Color.parseColor("#1E293B"))
            }
            setPadding(40, 36, 40, 36)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 26)
            layoutParams = params
            addView(content)
        }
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
