package com.focusshield.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BlockedActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val blockedTarget = intent.getStringExtra("BLOCKED_TARGET") ?: "Distracting App"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#090D16"))
            )
            setPadding(56, 56, 56, 56)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131B2E"))
                cornerRadius = 48f
                setStroke(2, Color.parseColor("#334155"))
            }
            setPadding(48, 64, 48, 64)
        }

        val icon = TextView(this).apply {
            text = "🛡️"
            textSize = 56f
            gravity = Gravity.CENTER
        }

        val heading = TextView(this).apply {
            text = "Stay Focused!"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 12)
        }

        val targetChip = TextView(this).apply {
            text = "Blocked: $blockedTarget"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F87171"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#450A0A"))
                cornerRadius = 40f
            }
            setPadding(28, 10, 28, 10)
        }

        val message = TextView(this).apply {
            text = "FocusShield blocked this distraction so you can protect your time and reach your goals."
            textSize = 15f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 44)
        }

        val homeBtn = Button(this).apply {
            text = "Return to Home Screen"
            textSize = 15f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = 32f
            }
            setPadding(48, 24, 48, 24)
            setOnClickListener { goHome() }
        }

        card.addView(icon)
        card.addView(heading)
        card.addView(targetChip)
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
