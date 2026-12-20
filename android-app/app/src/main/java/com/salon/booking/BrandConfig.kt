package com.salon.booking

import android.content.Context

/**
 * Central Salon Branding & App Configuration for Infinity Salon, Nashik.
 */
object BrandConfig {
    const val SALON_NAME = "Infinity Salon, Nashik"
    const val SALON_TAGLINE = "Unisex Salon & Beauty Parlour (Est. 2008)"
    const val DEMO_TEST_PHONE = "9637317939"

    val DEFAULT_SERVICES = listOf(
        "Advance & Creative Haircut",
        "Head Massage",
        "Beard Clean Shave",
        "Nose Blackhead Removal",
        "Hair Smoothening",
        "Hair Colour & Highlight",
        "Facial & Skin Care",
        "Hair Styling",
        "Makeup",
        "Nails"
    )

    private const val PREFS_NAME = "salon_booking_prefs"
    private const val KEY_API_URL = "apps_script_api_url"
    private const val DEFAULT_API_URL = "https://script.google.com/macros/s/AKfycbysGsf-raWKzbPUXzp3B5FnkLfNd3P_z3F7iPWNJtvBs2G4JuxyAJdBcAZBVGubK3R4tQ/exec"

    fun getApiUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_API_URL, null)
        return if (saved.isNullOrBlank()) DEFAULT_API_URL else saved
    }

    fun setApiUrl(context: Context, url: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API_URL, url.trim()).apply()
    }
}
