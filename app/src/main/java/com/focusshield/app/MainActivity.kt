package com.focusshield.app

import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var currentTab = 0 // 0 = Dashboard, 1 = Modes, 2 = Analytics
    private var isUnlockedThisSession = false
    private lateinit var contentContainer: LinearLayout
    private lateinit var navButtons: List<TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0B1324"), Color.parseColor("#050811"))
            )
        }

        // Scrollable Main Body
        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isFillViewport = true
        }

        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 40)
        }
        scrollView.addView(contentContainer)
        root.addView(scrollView)

        // Frosted Glass Bottom Navigation Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60F172A"))
                setStroke(2, Color.parseColor("#3360A5FA"))
            }
            setPadding(20, 20, 20, 28)
        }

        val tabDashboard = createNavTab("🎛️ Dashboard", 0)
        val tabModes = createNavTab("🛡️ Modes", 1)
        val tabAnalytics = createNavTab("📊 Analytics", 2)
        navButtons = listOf(tabDashboard, tabModes, tabAnalytics)

        bottomBar.addView(tabDashboard)
        bottomBar.addView(tabModes)
        bottomBar.addView(tabAnalytics)
        root.addView(bottomBar)

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        checkPinGateAndRender()
    }

    private fun checkPinGateAndRender() {
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val mode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"
        val savedPin = prefs.getString("security_pin", "") ?: ""

        if ((mode == "LOCK" || mode == "STRICT") && savedPin.isNotEmpty() && !isUnlockedThisSession) {
            showPinVerifyDialog(savedPin)
        } else {
            renderCurrentTab()
        }
    }

    private fun showPinVerifyDialog(expectedPin: String) {
        val input = EditText(this).apply {
            hint = "Enter 4-digit PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
            textSize = 20f
        }
        AlertDialog.Builder(this)
            .setTitle("🔒 FocusShield Protected")
            .setMessage("Enter your PIN to access rules & security settings.")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Unlock") { _, _ ->
                if (input.text.toString() == expectedPin) {
                    isUnlockedThisSession = true
                    renderCurrentTab()
                } else {
                    Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show()
                    showPinVerifyDialog(expectedPin)
                }
            }
            .setNegativeButton("Exit") { _, _ -> finish() }
            .show()
    }

    private fun createNavTab(title: String, index: Int): TextView {
        return TextView(this).apply {
            text = title
            textSize = 13.5f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(16, 22, 16, 22)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 8, 0)
            }
            setOnClickListener {
                currentTab = index
                renderCurrentTab()
            }
        }
    }

    private fun updateNavHighlight() {
        navButtons.forEachIndexed { idx, btn ->
            if (idx == currentTab) {
                btn.setTextColor(Color.WHITE)
                btn.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3338BDF8"))
                    cornerRadius = 36f
                    setStroke(2, Color.parseColor("#6638BDF8"))
                }
            } else {
                btn.setTextColor(Color.parseColor("#94A3B8"))
                btn.background = null
            }
        }
    }

    private fun renderCurrentTab() {
        updateNavHighlight()
        contentContainer.removeAllViews()
        when (currentTab) {
            0 -> buildDashboardTab()
            1 -> buildModesTab()
            2 -> buildAnalyticsTab()
        }
    }

    // ==================== TAB 1: DASHBOARD ====================
    private fun buildDashboardTab() {
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val blockedCount = prefs.getInt("blocked_count", 0)
        val secMode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"

        // Header Bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 28)
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "FocusShield v3.0"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        val active = isAccessibilityEnabled()
        titleCol.addView(TextView(this).apply {
            text = if (active) "● SHIELD ACTIVE • $secMode MODE" else "● SETUP REQUIRED"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (active) Color.parseColor("#38BDF8") else Color.parseColor("#F87171"))
            setPadding(0, 6, 0, 0)
        })
        header.addView(titleCol)

        val addBtn = Button(this).apply {
            text = "+ Add Rule"
            textSize = 13.5f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0284C7"), Color.parseColor("#2563EB"))
            ).apply {
                cornerRadius = 40f
            }
            setPadding(34, 16, 34, 16)
            setOnClickListener { showAddRuleChoiceDialog() }
        }
        header.addView(addBtn)
        contentContainer.addView(header)

        // Permissions Glass Card (shown if Accessibility or Usage Stats missing)
        val hasAcc = isAccessibilityEnabled()
        val hasUsage = hasUsageStatsPermission()
        if (!hasAcc || !hasUsage) {
            val permCard = createGlassCard("#26F59E0B", "#66F59E0B")
            permCard.addView(TextView(this).apply {
                text = "Permissions Needed for Full Protection"
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#FDE68A"))
                setPadding(0, 0, 0, 16)
            })
            if (!hasAcc) {
                permCard.addView(createPermissionRow("Accessibility Blocker Service") {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                })
            }
            if (!hasUsage) {
                permCard.addView(createPermissionRow("Usage Stats (Daily Time Limits)") {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                })
            }
            contentContainer.addView(permCard)
        }

        // Hero Screen Time & Blocked Stats Glass Card
        val topUsage = if (hasUsage) RuleManager.getTopUsedApps(this) else emptyList()
        val totalMins = topUsage.sumOf { it.second }
        val screenTimeStr = if (hasUsage) "${totalMins / 60}h ${totalMins % 60}m" else "Enable Usage"

        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val card1 = createGlassCard("#1F38BDF8", "#4D38BDF8").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 14, 24)
            }
        }
        card1.addView(TextView(this).apply {
            text = "Today's Screen Time"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
        })
        card1.addView(TextView(this).apply {
            text = screenTimeStr
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 0)
        })

        val card2 = createGlassCard("#1F818CF8", "#4D818CF8").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(14, 0, 0, 24)
            }
        }
        card2.addView(TextView(this).apply {
            text = "Distractions Blocked"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
        })
        card2.addView(TextView(this).apply {
            text = "$blockedCount"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 8, 0, 0)
        })
        statsRow.addView(card1)
        statsRow.addView(card2)
        contentContainer.addView(statsRow)

        // Active Control Rules Section
        contentContainer.addView(TextView(this).apply {
            text = "APP & WEBSITE CONTROL RULES"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#64748B"))
            letterSpacing = 0.08f
            setPadding(6, 4, 0, 18)
        })

        val rules = RuleManager.getRules(this)
        for (rule in rules) {
            contentContainer.addView(createRuleGlassItem(rule))
        }
    }

    private fun createPermissionRow(label: String, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 8)
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(Button(this).apply {
            text = "Enable"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = 28f
            }
            setOnClickListener { onClick() }
        })
        return row
    }

    private fun createRuleGlassItem(rule: AppRule): LinearLayout {
        val card = createGlassCard("#1A1E293B", "#33475569")
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val iconPrefix = if (rule.isWebsite) "🌐 " else "📱 "
        infoCol.addView(TextView(this).apply {
            text = iconPrefix + rule.label
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        infoCol.addView(TextView(this).apply {
            text = RuleManager.formatRuleSummary(this@MainActivity, rule)
            textSize = 12.5f
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 6, 12, 0)
        })

        val toggle = Switch(this).apply {
            isChecked = rule.enabled
            setOnCheckedChangeListener { _, checked ->
                RuleManager.addOrUpdateRule(this@MainActivity, rule.copy(enabled = checked))
            }
        }

        row.addView(infoCol)
        row.addView(toggle)
        card.addView(row)

        // Tap card to edit rule mode or delete
        card.setOnClickListener {
            showConfigureRuleDialog(rule.id, rule.label, rule.isWebsite, rule)
        }
        return card
    }

    // ==================== ADD / CONFIGURE RULE DIALOGS ====================
    private fun showAddRuleChoiceDialog() {
        val options = arrayOf(
            "📱 Select Installed App (Instagram, YouTube, Games...)",
            "🌐 Add Website Domain (instagram.com, x.com...)"
        )
        AlertDialog.Builder(this)
            .setTitle("Add New Control Rule")
            .setItems(options) { _, which ->
                if (which == 0) showInstalledAppsPicker() else showAddWebsiteDialog()
            }
            .show()
    }

    private fun showInstalledAppsPicker() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || it.packageName == "com.google.android.youtube" }
            .filter { it.packageName != packageName }
            .map { it.loadLabel(pm).toString() to it.packageName }
            .sortedBy { it.first.lowercase() }

        val labels = apps.map { it.first }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Choose App to Control")
            .setItems(labels) { _, idx ->
                val (appName, pkgName) = apps[idx]
                showConfigureRuleDialog(pkgName, appName, false, null)
            }
            .show()
    }

    private fun showAddWebsiteDialog() {
        val input = EditText(this).apply {
            hint = "e.g. youtube.com or reddit.com"
            setPadding(36, 28, 36, 28)
        }
        AlertDialog.Builder(this)
            .setTitle("Block or Limit Website")
            .setView(input)
            .setPositiveButton("Next") { _, _ ->
                val domain = input.text.toString().trim().lowercase()
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .removePrefix("www.")
                if (domain.contains(".")) {
                    showConfigureRuleDialog(domain, domain, true, null)
                } else {
                    Toast.makeText(this, "Enter a valid domain (e.g. x.com)", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showConfigureRuleDialog(id: String, label: String, isWebsite: Boolean, existing: AppRule?) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 28, 44, 16)
        }

        val modes = if (isWebsite) {
            arrayOf("Always Block (24/7)", "Allow Only During Specific Hours", "Block During Specific Hours")
        } else {
            arrayOf(
                "Always Block (24/7)",
                "Allow Only During Specific Hours (e.g. Morning 1h)",
                "Block During Specific Hours (Work/Study)",
                "Daily Time Limit (e.g. 30 mins/day)"
            )
        }

        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes)
        }
        container.addView(TextView(this).apply {
            text = "Select Control Type:"
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        })
        container.addView(spinner)

        var startH = existing?.startHour ?: 8
        var startM = existing?.startMinute ?: 0
        var endH = existing?.endHour ?: 9
        var endM = existing?.endMinute ?: 0

        val timeBtn = Button(this).apply {
            text = String.format("Set Hours: %02d:%02d to %02d:%02d", startH, startM, endH, endM)
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h1, m1 ->
                    startH = h1; startM = m1
                    TimePickerDialog(this@MainActivity, { _, h2, m2 ->
                        endH = h2; endM = m2
                        text = String.format("Set Hours: %02d:%02d to %02d:%02d", startH, startM, endH, endM)
                    }, endH, endM, false).show()
                }, startH, startM, false).show()
            }
        }
        container.addView(timeBtn)

        val limitInput = EditText(this).apply {
            hint = "Daily Limit in Minutes (e.g. 30)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((existing?.dailyLimitMinutes ?: 30).toString())
        }
        if (!isWebsite) container.addView(limitInput)

        val builder = AlertDialog.Builder(this)
            .setTitle("Configure: $label")
            .setView(container)
            .setPositiveButton("Save Rule") { _, _ ->
                val modeCode = when (spinner.selectedItemPosition) {
                    0 -> "ALWAYS"
                    1 -> "SCHEDULE_ALLOW"
                    2 -> "SCHEDULE_BLOCK"
                    else -> "DAILY_LIMIT"
                }
                val mins = limitInput.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 30
                RuleManager.addOrUpdateRule(
                    this,
                    AppRule(id, label, isWebsite, modeCode, startH, startM, endH, endM, mins, true)
                )
                renderCurrentTab()
            }
            .setNegativeButton("Cancel", null)

        if (existing != null) {
            builder.setNeutralButton("Delete Rule") { _, _ ->
                RuleManager.removeRule(this, id)
                renderCurrentTab()
            }
        }
        builder.show()
    }

    // ==================== TAB 2: SECURITY MODES ====================
    private fun buildModesTab() {
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val currentMode = prefs.getString("security_mode", "NORMAL") ?: "NORMAL"

        contentContainer.addView(TextView(this).apply {
            text = "Protection & Security Modes"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(4, 0, 0, 24)
        })

        contentContainer.addView(createModeCard(
            title = "🟢 Normal Mode",
            desc = "Modify rules, pause shields, or change settings freely anytime.",
            isActive = currentMode == "NORMAL"
        ) {
            prefs.edit().putString("security_mode", "NORMAL").apply()
            renderCurrentTab()
        })

        contentContainer.addView(createModeCard(
            title = "🔐 Lock Mode (4-Digit PIN)",
            desc = "Requires your secret 4-digit PIN before opening FocusShield or changing rules.",
            isActive = currentMode == "LOCK"
        ) {
            promptSetPinAndActivate("LOCK")
        })

        contentContainer.addView(createModeCard(
            title = "🛡️ Strict Mode (Anti-Uninstall & Settings Lock)",
            desc = "PIN protected + blocks Device Settings & Installer so FocusShield cannot be disabled or uninstalled.",
            isActive = currentMode == "STRICT"
        ) {
            promptSetPinAndActivate("STRICT")
        })
    }

    private fun promptSetPinAndActivate(targetMode: String) {
        val prefs = getSharedPreferences("FocusShieldPrefs", Context.MODE_PRIVATE)
        val input = EditText(this).apply {
            hint = "Create 4-digit PIN (e.g. 1234)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
            textSize = 20f
        }
        AlertDialog.Builder(this)
            .setTitle("Set Security PIN")
            .setMessage("Remember this PIN. You will need it to unlock FocusShield.")
            .setView(input)
            .setPositiveButton("Activate $targetMode") { _, _ ->
                val pin = input.text.toString().trim()
                if (pin.length == 4) {
                    prefs.edit()
                        .putString("security_pin", pin)
                        .putString("security_mode", targetMode)
                        .apply()
                    isUnlockedThisSession = true
                    renderCurrentTab()
                } else {
                    Toast.makeText(this, "Enter exactly 4 digits", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createModeCard(title: String, desc: String, isActive: Boolean, onSelect: () -> Unit): LinearLayout {
        val bg = if (isActive) "#2638BDF8" else "#1A1E293B"
        val stroke = if (isActive) "#FF38BDF8" else "#33475569"
        val card = createGlassCard(bg, stroke)

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (isActive) {
            topRow.addView(TextView(this).apply {
                text = "ACTIVE"
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#38BDF8"))
                    cornerRadius = 24f
                }
                setPadding(20, 8, 20, 8)
            })
        }
        card.addView(topRow)
        card.addView(TextView(this).apply {
            text = desc
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 12, 0, 0)
        })
        card.setOnClickListener { onSelect() }
        return card
    }

    // ==================== TAB 3: ANALYTICS ====================
    private fun buildAnalyticsTab() {
        contentContainer.addView(TextView(this).apply {
            text = "Digital Wellbeing & Usage"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(4, 0, 0, 24)
        })

        if (!hasUsageStatsPermission()) {
            val card = createGlassCard("#26F59E0B", "#66F59E0B")
            card.addView(createPermissionRow("Grant Usage Access to view App Screen Time") {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            })
            contentContainer.addView(card)
            return
        }

        val topApps = RuleManager.getTopUsedApps(this)
        val maxMins = (topApps.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
        val pm = packageManager

        val overviewCard = createGlassCard("#1A1E293B", "#33475569")
        overviewCard.addView(TextView(this).apply {
            text = "WHERE DOES YOUR ATTENTION GO?"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 0, 0, 20)
        })

        for ((pkg, mins) in topApps) {
            val appName = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                pkg
            }

            val rowHeader = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 10, 0, 6)
            }
            rowHeader.addView(TextView(this).apply {
                text = appName
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            rowHeader.addView(TextView(this).apply {
                text = "${mins / 60}h ${mins % 60}m"
                textSize = 13f
                setTextColor(Color.parseColor("#94A3B8"))
            })
            overviewCard.addView(rowHeader)

            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = maxMins
                progress = mins
                progressDrawable.setColorFilter(Color.parseColor("#38BDF8"), android.graphics.PorterDuff.Mode.SRC_IN)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    16
                ).apply { setMargins(0, 0, 0, 14) }
            }
            overviewCard.addView(bar)
        }
        contentContainer.addView(overviewCard)
    }

    // ==================== GLASSMORPHISM HELPER ====================
    private fun createGlassCard(fillHex: String, strokeHex: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor(fillHex))
                cornerRadius = 40f
                setStroke(2, Color.parseColor(strokeHex))
            }
            setPadding(38, 34, 38, 34)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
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
            if (splitter.next().equals(expectedService, ignoreCase = true)) return true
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
}
