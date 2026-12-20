package com.salon.booking

import android.content.Context

/**
 * Central Salon Branding & App Configuration.
 * Change SALON_NAME and SALON_TAGLINE here to customize for any salon client.
 */
object BrandConfig {
    const val SALON_NAME = "Royal Look Salon"
    const val SALON_TAGLINE = "Smart Call Booking Assistant"

    val DEFAULT_SERVICES = listOf(
        "Haircut",
        "Beard Trim",
        "Haircut + Beard",
        "Hair Styling",
        "Hair Spa"
    )

    private const val PREFS_NAME = "salon_booking_prefs"
    private const val KEY_API_URL = "apps_script_api_url"
    private const val DEFAULT_API_URL = "https://script.google.com/macros/s/AKfycbysGsf-raWKzbPUXzp3B5FnkLfNd3P_z3F7iPWNJtvBs2G4JuxyAJdBcAZBVGubK3R4tQ/exec"

    fun getApiUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_API_URL, DEFAULT_API_URL) ?: DEFAULT_API_URL
    }

    fun setApiUrl(context: Context, url: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API_URL, url.trim()).apply()
    }
}
