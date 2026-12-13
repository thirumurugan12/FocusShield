package com.focusshield.app

import android.content.Context

/**
 * Premium state. Billing is NOT connected yet: isPremium() only reads a local flag.
 * Replace setPremium() with a verified Google Play Billing purchase before release.
 * Change the prices here; the UI reads them from this file.
 */
object Premium {
    const val FREE_RULE_LIMIT = 5
    const val PRICE_MONTH = "₹49"
    const val PRICE_YEAR = "₹199"

    private const val KEY = "is_premium"

    fun isPremium(context: Context): Boolean =
        context.getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setPremium(context: Context, value: Boolean) {
        context.getSharedPreferences(RuleManager.PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}
