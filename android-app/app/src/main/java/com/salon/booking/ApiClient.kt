package com.salon.booking

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class StylistInfo(
    val name: String,
    val status: String,
    val recommended: Boolean,
    val freeSlotsCount: Int,
    val freeSlots: List<String>
)

data class AvailabilityResult(
    val ok: Boolean,
    val salonName: String,
    val totalEmptySlots: Int,
    val stylists: List<StylistInfo>,
    val returningName: String?,
    val returningLastService: String?,
    val returningLastStylist: String?,
    val isClosedDay: Boolean = false,
    val error: String? = null
)

object ApiClient {

    fun fetchAvailability(
        baseUrl: String,
        date: String,
        service: String,
        phone: String
    ): AvailabilityResult {
        if (baseUrl.isBlank()) {
            return demoFallbackAvailability(service)
        }
        return try {
            val query = "?action=availability" +
                "&date=" + URLEncoder.encode(date, "UTF-8") +
                "&service=" + URLEncoder.encode(service, "UTF-8") +
                "&phone=" + URLEncoder.encode(phone, "UTF-8")

            val conn = (URL(baseUrl + query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                instanceFollowRedirects = true
            }

            val responseText = readStream(conn)
            val json = JSONObject(responseText)
            if (!json.optBoolean("ok", false)) {
                return AvailabilityResult(
                    ok = false,
                    salonName = BrandConfig.SALON_NAME,
                    totalEmptySlots = 0,
                    stylists = emptyList(),
                    returningName = null,
                    returningLastService = null,
                    returningLastStylist = null,
                    error = json.optString("error", "API Error")
                )
            }

            val stylistsArr = json.optJSONArray("stylists")
            val stylists = mutableListOf<StylistInfo>()
            if (stylistsArr != null) {
                for (i in 0 until stylistsArr.length()) {
                    val obj = stylistsArr.getJSONObject(i)
                    val slotsArr = obj.optJSONArray("freeSlots")
                    val slots = mutableListOf<String>()
                    if (slotsArr != null) {
                        for (j in 0 until slotsArr.length()) {
                            slots.add(slotsArr.getString(j))
                        }
                    }
                    stylists.add(
                        StylistInfo(
                            name = obj.optString("name"),
                            status = obj.optString("status", "Free Now"),
                            recommended = obj.optBoolean("recommended", false),
                            freeSlotsCount = obj.optInt("freeSlotsCount", slots.size),
                            freeSlots = slots
                        )
                    )
                }
            }

            val retObj = json.optJSONObject("returningCustomer")
            AvailabilityResult(
                ok = true,
                salonName = json.optString("salonName", BrandConfig.SALON_NAME),
                totalEmptySlots = json.optInt("totalEmptySlots", 0),
                stylists = stylists,
                returningName = retObj?.optString("name"),
                returningLastService = retObj?.optString("lastService"),
                returningLastStylist = retObj?.optString("lastStylist"),
                isClosedDay = json.optBoolean("isClosedDay", false)
            )
        } catch (e: Exception) {
            AvailabilityResult(
                ok = false,
                salonName = BrandConfig.SALON_NAME,
                totalEmptySlots = 0,
                stylists = emptyList(),
                returningName = null,
                returningLastService = null,
                returningLastStylist = null,
                error = e.message ?: "Network error"
            )
        }
    }

    fun createBooking(
        baseUrl: String,
        date: String,
        time: String,
        service: String,
        stylist: String,
        name: String,
        phone: String
    ): Pair<Boolean, String> {
        if (baseUrl.isBlank()) {
            return Pair(true, "Demo Mode: Saved $name with $stylist at $time (Add API URL for live Google Sheet)")
        }
        return try {
            val payload = JSONObject().apply {
                put("action", "book")
                put("date", date)
                put("time", time)
                put("service", service)
                put("stylist", stylist)
                put("name", name)
                put("phone", phone)
            }

            val conn = (URL(baseUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 6000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/json")
            }

            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val responseText = readStream(conn)
            val json = JSONObject(responseText)
            val ok = json.optBoolean("ok", false)
            val msg = if (ok) json.optString("message", "Booking Confirmed!") else json.optString("error", "Failed")
            Pair(ok, msg)
        } catch (e: Exception) {
            Pair(false, e.message ?: "Network error")
        }
    }

    private fun readStream(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return BufferedReader(InputStreamReader(stream)).use { it.readText() }
    }

    /**
     * Offline/Demo fallback when API URL is not set yet.
     */
    private fun demoFallbackAvailability(service: String): AvailabilityResult {
        val sampleSlots = listOf("03:30 PM", "04:00 PM", "04:30 PM", "05:30 PM", "06:00 PM")
        val stylists = listOf(
            StylistInfo("Ganesh", "Free Now", recommended = true, freeSlotsCount = 5, freeSlots = sampleSlots),
            StylistInfo("Rohit", "Free Now", recommended = true, freeSlotsCount = 4, freeSlots = listOf("04:00 PM", "04:30 PM", "05:30 PM", "06:30 PM")),
            StylistInfo("Nisha", "Free Now", recommended = service.contains("Facial") || service.contains("Makeup"), freeSlotsCount = 4, freeSlots = sampleSlots)
        )
        return AvailabilityResult(
            ok = true,
            salonName = BrandConfig.SALON_NAME,
            totalEmptySlots = 5,
            stylists = stylists,
            returningName = null,
            returningLastService = null,
            returningLastStylist = null
        )
    }
}
