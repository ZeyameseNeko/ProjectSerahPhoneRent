package com.projectserahpisorent.launcher.utils

import android.content.Context

object PrefsHelper {
    private const val PREFS = "piso_prefs"
    private const val KEY_BUSINESS_NAME    = "business_name"
    private const val KEY_PHONE_NAME       = "phone_name"
    private const val KEY_ALLOWED_APPS     = "allowed_apps"
    private const val KEY_ADMIN_PIN        = "admin_pin"
    private const val KEY_ROUTER_IP        = "router_ip"
    private const val KEY_RATES            = "rates"
    private const val KEY_FIRST_RUN        = "first_run"
    private const val KEY_SOUND_ALERT      = "sound_alert"
    private const val KEY_PIN_ATTEMPTS     = "pin_attempts"
    private const val KEY_LOCKOUT_TIME     = "lockout_time"
    private const val KEY_SESSION_REVENUE  = "current_session_revenue"
    private const val KEY_LINKED_GMAIL     = "linked_gmail"

    val DEFAULT_RATES = listOf(1 to 5, 5 to 25, 10 to 50, 20 to 100)
    val DEFAULT_APPS  = listOf(
        "com.facebook.katana", "com.facebook.lite",
        "com.instagram.android", "org.telegram.messenger",
        "com.viber.voip", "com.google.android.youtube",
        "com.android.chrome", "com.tencent.mm"
    )

    fun getBusinessName(ctx: Context) = p(ctx).getString(KEY_BUSINESS_NAME, "IAN CP RENT") ?: "IAN CP RENT"
    fun setBusinessName(ctx: Context, v: String) = p(ctx).edit().putString(KEY_BUSINESS_NAME, v).apply()

    fun getPhoneName(ctx: Context) = p(ctx).getString(KEY_PHONE_NAME, "Phone 1") ?: "Phone 1"
    fun setPhoneName(ctx: Context, v: String) = p(ctx).edit().putString(KEY_PHONE_NAME, v).apply()

    fun getAdminPin(ctx: Context) = p(ctx).getString(KEY_ADMIN_PIN, "1234") ?: "1234"
    fun setAdminPin(ctx: Context, v: String) = p(ctx).edit().putString(KEY_ADMIN_PIN, v).apply()

    fun getRouterIp(ctx: Context) = p(ctx).getString(KEY_ROUTER_IP, "10.0.0.1") ?: "10.0.0.1"
    fun setRouterIp(ctx: Context, v: String) = p(ctx).edit().putString(KEY_ROUTER_IP, v).apply()

    fun getAllowedApps(ctx: Context): List<String> {
        val raw = p(ctx).getString(KEY_ALLOWED_APPS, null) ?: return DEFAULT_APPS
        return raw.split(",").filter { it.isNotBlank() }
    }
    fun setAllowedApps(ctx: Context, pkgs: List<String>) =
        p(ctx).edit().putString(KEY_ALLOWED_APPS, pkgs.joinToString(",")).apply()

    fun getRates(ctx: Context): List<Pair<Int, Int>> {
        val raw = p(ctx).getString(KEY_RATES, null) ?: return DEFAULT_RATES
        return raw.split("|").mapNotNull {
            val s = it.split(":")
            if (s.size == 2) (s[0].toIntOrNull() ?: return@mapNotNull null) to
                             (s[1].toIntOrNull() ?: return@mapNotNull null)
            else null
        }.ifEmpty { DEFAULT_RATES }
    }
    fun setRates(ctx: Context, rates: List<Pair<Int, Int>>) =
        p(ctx).edit().putString(KEY_RATES, rates.joinToString("|") { "${it.first}:${it.second}" }).apply()

    fun getMinutesForPeso(ctx: Context, peso: Int): Int =
        getRates(ctx).firstOrNull { it.first == peso }?.second ?: (peso * 5)

    fun calculateSecondsFromPeso(ctx: Context, peso: Int): Long {
        val rates = getRates(ctx)
        // Find exact match first
        for (rate in rates) {
            if (rate.first == peso) return rate.second * 60L
        }
        // Fallback: use the lowest rate to calculate per-peso value
        if (rates.isNotEmpty()) {
            val basePeso = rates[0].first
            val baseMins = rates[0].second
            return ((peso.toFloat() / basePeso) * baseMins * 60).toLong()
        }
        return 0L
    }

    fun calculatePesoFromSeconds(ctx: Context, seconds: Long): Int {
        val rates = getRates(ctx).sortedBy { it.first } // Sort by peso ascending
        val mins = (seconds / 60.0).let { if (it > 0 && it < 1) 1.0 else it }.toInt()
        
        if (mins <= 0) return 0

        // 1. Try to find the highest rate that is <= mins
        // If mins is 9 and rates are (1:5, 5:25), it should see that 9 is closer to 10 (2x1) than 5 (1x1).
        
        val baseMins = rates.firstOrNull { it.first == 1 }?.second ?: 5
        
        // If we have custom rates, we might have bonus minutes.
        // Example: 1:5, 5:30. 
        // If mins is 31, it's likely a 5 peso payment.
        
        var bestPeso = 0
        var minDiff = Int.MAX_VALUE

        // Test common multipliers (up to 500 pesos)
        for (p in 1..500) {
            val expectedMins = getMinutesForPeso(ctx, p)
            val diff = Math.abs(expectedMins - mins)
            if (diff < minDiff) {
                minDiff = diff
                bestPeso = p
            }
            if (expectedMins > mins + baseMins) break
        }

        return bestPeso
    }

    fun isFirstRun(ctx: Context): Boolean {
        val first = p(ctx).getBoolean(KEY_FIRST_RUN, true)
        if (first) p(ctx).edit().putBoolean(KEY_FIRST_RUN, false).apply()
        return first
    }

    fun isSoundAlertEnabled(ctx: Context) = p(ctx).getBoolean(KEY_SOUND_ALERT, true)
    fun setSoundAlertEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean(KEY_SOUND_ALERT, v).apply()

    fun getPinAttempts(ctx: Context) = p(ctx).getInt(KEY_PIN_ATTEMPTS, 0)
    fun setPinAttempts(ctx: Context, v: Int) = p(ctx).edit().putInt(KEY_PIN_ATTEMPTS, v).apply()

    fun getLockoutTime(ctx: Context) = p(ctx).getLong(KEY_LOCKOUT_TIME, 0L)
    fun setLockoutTime(ctx: Context, v: Long) = p(ctx).edit().putLong(KEY_LOCKOUT_TIME, v).apply()

    fun getCurrentSessionRevenue(ctx: Context) = p(ctx).getInt(KEY_SESSION_REVENUE, 0)
    fun setCurrentSessionRevenue(ctx: Context, v: Int) = p(ctx).edit().putInt(KEY_SESSION_REVENUE, v).apply()

    fun getLinkedGmail(ctx: Context) = p(ctx).getString(KEY_LINKED_GMAIL, null)
    fun setLinkedGmail(ctx: Context, v: String?) = p(ctx).edit().putString(KEY_LINKED_GMAIL, v).apply()

    fun maskEmail(email: String?): String {
        if (email.isNullOrBlank() || !email.contains("@")) return "No Gmail Linked"
        val parts = email.split("@")
        val user = parts[0]
        val fullDomain = parts[1]
        
        // Aggressive User Masking: y***********3
        val maskedUser = if (user.length <= 1) {
            "*"
        } else {
            val start = user.take(1)
            val end = user.takeLast(1)
            val stars = "*".repeat(user.length - 2).ifEmpty { "*" }
            "$start$stars$end"
        }

        // Aggressive Domain Masking: g****.c**
        val domainParts = fullDomain.split(".")
        val maskedDomain = if (domainParts.size >= 2) {
            val provider = domainParts[0]
            val tld = domainParts[1]
            
            val mProvider = provider.take(1) + "*".repeat(provider.length - 1)
            val mTld = tld.take(1) + "*".repeat(tld.length - 1)
            "$mProvider.$mTld"
        } else {
            fullDomain.take(1) + "****"
        }
        
        return "$maskedUser@$maskedDomain"
    }

    private fun p(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
