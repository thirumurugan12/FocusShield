package com.focusshield.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BlockedActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0B0E2B")
        window.navigationBarColor = Color.parseColor("#171C52")

        val blockedTarget = intent.getStringExtra("BLOCKED_TARGET") ?: "Distracting App"
        val remainingFocusSec = RuleManager.getFocusSessionRemainingSeconds(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#0B0E2B"),
                    Color.parseColor("#11153F"),
                    Color.parseColor("#171C52")
                )
            )
            setPadding(56, 56, 56, 56)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#24FFFFFF"))
                cornerRadius = 56f
                setStroke(2, Color.parseColor("#47FFFFFF"))
            }
            setPadding(48, 60, 48, 60)
        }

        val iconView = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher_focusshield)
            layoutParams = LinearLayout.LayoutParams(196, 196).apply {
                gravity = Gravity.CENTER
            }
        }

        val brandTag = TextView(this).apply {
            text = "FOCUSSHIELD v4.0 • AURORA SHIELD"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
            setTextColor(Color.parseColor("#5EE7D0"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 8)
        }

        val heading = TextView(this).apply {
            text = "Stay in Flow"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 16)
        }

        val targetChip = TextView(this).apply {
            text = "Blocked: $blockedTarget"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FFB4D4"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33FF7EB6"))
                cornerRadius = 40f
                setStroke(2, Color.parseColor("#66FF7EB6"))
            }
            setPadding(30, 12, 30, 12)
        }

        val sessionChip = TextView(this).apply {
            if (remainingFocusSec > 0) {
                val mins = remainingFocusSec / 60
                val secs = remainingFocusSec % 60
                text = String.format("Focus Session Active • %02d:%02d left", mins, secs)
                visibility = View.VISIBLE
            } else {
                visibility = View.GONE
            }
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#5EE7D0"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#245EE7D0"))
                cornerRadius = 40f
                setStroke(2, Color.parseColor("#555EE7D0"))
            }
            setPadding(28, 10, 28, 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 18, 0, 0)
            }
        }

        val message = TextView(this).apply {
            text = "FocusShield intercepted this distraction in real time so you can protect your attention and finish what matters."
            textSize = 14.5f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setLineSpacing(6f, 1.0f)
            setPadding(0, 26, 0, 42)
        }

        val homeBtn = Button(this).apply {
            text = "Return to Home Screen"
            textSize = 15f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0B0E2B"))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.parseColor("#5EE7D0"),
                    Color.parseColor("#8B7BFF")
                )
            ).apply {
                cornerRadius = 40f
            }
            setPadding(52, 26, 52, 26)
            setOnClickListener { goHome() }
        }

        card.addView(iconView)
        card.addView(brandTag)
        card.addView(heading)
        card.addView(targetChip)
        card.addView(sessionChip)
        card.addView(message)
        card.addView(homeBtn)
        root.addView(card)
        setContentView(root)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        goHome()
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }
}
