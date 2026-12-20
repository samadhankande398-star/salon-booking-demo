package com.salon.booking

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ServiceInfo(
    val name: String,
    val durationMinutes: Int,
    val price: String
)

data class StylistScheduleInfo(
    val name: String,
    val specialty: String,
    val shiftStartMin: Int,
    val shiftEndMin: Int
)

data class BookingBlock(
    val bookingId: String,
    val stylist: String,
    val startMin: Int,
    val endMin: Int,
    val customerName: String,
    val phone: String,
    val service: String
)

data class DayScheduleResult(
    val ok: Boolean,
    val salonName: String,
    val date: String,
    val isClosedDay: Boolean,
    val bufferMinutes: Int,
    val currentMinutes: Int,
    val services: List<ServiceInfo>,
    val stylists: List<StylistScheduleInfo>,
    val bookings: List<BookingBlock>,
    val returningName: String?,
    val returningLastService: String?,
    val returningLastStylist: String?,
    val error: String? = null
)

data class TimeSlotItem(
    val label12: String,
    val startMin: Int,
    val isBooked: Boolean,
    val bookingId: String? = null,
    val bookedBy: String? = null,
    val bookedService: String? = null,
    val bookedRange: String? = null
)

object ApiClient {

    fun fetchDaySchedule(
        baseUrl: String,
        date: String,
        phone: String
    ): DayScheduleResult {
        if (baseUrl.isBlank()) {
            return demoFallbackSchedule(date)
        }
        return try {
            val query = "?action=day_schedule" +
                "&date=" + URLEncoder.encode(date, "UTF-8") +
                "&phone=" + URLEncoder.encode(phone, "UTF-8")

            val conn = (URL(baseUrl + query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 8000
                instanceFollowRedirects = true
            }

            val responseText = readStream(conn)
            val json = JSONObject(responseText)
            if (!json.optBoolean("ok", false)) {
                return DayScheduleResult(
                    ok = false,
                    salonName = BrandConfig.SALON_NAME,
                    date = date,
                    isClosedDay = false,
                    bufferMinutes = 10,
                    currentMinutes = -1,
                    services = emptyList(),
                    stylists = emptyList(),
                    bookings = emptyList(),
                    returningName = null,
                    returningLastService = null,
                    returningLastStylist = null,
                    error = json.optString("error", "API Error")
                )
            }

            val services = mutableListOf<ServiceInfo>()
            val servicesArr = json.optJSONArray("services")
            if (servicesArr != null) {
                for (i in 0 until servicesArr.length()) {
                    val obj = servicesArr.getJSONObject(i)
                    services.add(
                        ServiceInfo(
                            name = obj.optString("name"),
                            durationMinutes = obj.optInt("durationMinutes", 30),
                            price = obj.optString("price", "Enquire")
                        )
                    )
                }
            }

            val stylists = mutableListOf<StylistScheduleInfo>()
            val stylistsArr = json.optJSONArray("stylists")
            if (stylistsArr != null) {
                for (i in 0 until stylistsArr.length()) {
                    val obj = stylistsArr.getJSONObject(i)
                    stylists.add(
                        StylistScheduleInfo(
                            name = obj.optString("name"),
                            specialty = obj.optString("specialty", ""),
                            shiftStartMin = obj.optInt("shiftStartMin", 510),
                            shiftEndMin = obj.optInt("shiftEndMin", 1200)
                        )
                    )
                }
            }

            val bookings = mutableListOf<BookingBlock>()
            val bookingsArr = json.optJSONArray("bookings")
            if (bookingsArr != null) {
                for (i in 0 until bookingsArr.length()) {
                    val obj = bookingsArr.getJSONObject(i)
                    bookings.add(
                        BookingBlock(
                            bookingId = obj.optString("bookingId", ""),
                            stylist = obj.optString("stylist"),
                            startMin = obj.optInt("startMin", 0),
                            endMin = obj.optInt("endMin", 0),
                            customerName = obj.optString("customerName", "Booked"),
                            phone = obj.optString("phone", ""),
                            service = obj.optString("service", "")
                        )
                    )
                }
            }

            val retObj = json.optJSONObject("returningCustomer")
            DayScheduleResult(
                ok = true,
                salonName = json.optString("salonName", BrandConfig.SALON_NAME),
                date = json.optString("date", date),
                isClosedDay = json.optBoolean("isClosedDay", false),
                bufferMinutes = json.optInt("bufferMinutes", 10),
                currentMinutes = json.optInt("currentMinutes", -1),
                services = services,
                stylists = stylists,
                bookings = bookings,
                returningName = retObj?.optString("name"),
                returningLastService = retObj?.optString("lastService"),
                returningLastStylist = retObj?.optString("lastStylist")
            )
        } catch (e: Exception) {
            DayScheduleResult(
                ok = false,
                salonName = BrandConfig.SALON_NAME,
                date = date,
                isClosedDay = false,
                bufferMinutes = 10,
                currentMinutes = -1,
                services = emptyList(),
                stylists = emptyList(),
                bookings = emptyList(),
                returningName = null,
                returningLastService = null,
                returningLastStylist = null,
                error = e.message ?: "Network error"
            )
        }
    }

    /**
     * Local <1ms slot calculator: returns BOTH Green (Free) and Red (Booked) slots
     * tailored to the selected stylist's shift & selected service duration!
     */
    fun computeSlotsForStylist(
        schedule: DayScheduleResult,
        stylist: StylistScheduleInfo,
        serviceDurationMin: Int
    ): List<TimeSlotItem> {
        if (schedule.isClosedDay) return emptyList()

        val buffer = schedule.bufferMinutes
        val totalBlock = serviceDurationMin + buffer
        val step = if (serviceDurationMin <= 20) 20 else 30
        val stBookings = schedule.bookings.filter {
            it.stylist.equals(stylist.name, ignoreCase = true)
        }

        val items = mutableListOf<TimeSlotItem>()
        var m = stylist.shiftStartMin
        while (m + serviceDurationMin <= stylist.shiftEndMin) {
            val isPastToday = schedule.currentMinutes >= 0 && m <= schedule.currentMinutes + 5
            if (!isPastToday) {
                val candidateEnd = m + totalBlock
                val conflict = stBookings.firstOrNull { b ->
                    !(candidateEnd <= b.startMin || m >= b.endMin)
                }
                if (conflict != null) {
                    val range = "${minutesToTime12(conflict.startMin)} - ${minutesToTime12(conflict.endMin)}"
                    items.add(
                        TimeSlotItem(
                            label12 = minutesToTime12(m),
                            startMin = m,
                            isBooked = true,
                            bookingId = conflict.bookingId,
                            bookedBy = conflict.customerName,
                            bookedService = conflict.service,
                            bookedRange = range
                        )
                    )
                } else {
                    items.add(
                        TimeSlotItem(
                            label12 = minutesToTime12(m),
                            startMin = m,
                            isBooked = false
                        )
                    )
                }
            }
            m += step
        }
        return items
    }

    fun isStylistBusyNow(schedule: DayScheduleResult, stylistName: String): Boolean {
        if (schedule.currentMinutes < 0) return false
        return schedule.bookings.any {
            it.stylist.equals(stylistName, ignoreCase = true) &&
                schedule.currentMinutes >= it.startMin &&
                schedule.currentMinutes < it.endMin
        }
    }

    fun minutesToTime12(m: Int): String {
        var hh = m / 60
        val mm = m % 60
        val ampm = if (hh >= 12) "PM" else "AM"
        hh %= 12
        if (hh == 0) hh = 12
        val hhStr = if (hh < 10) "0$hh" else "$hh"
        val mmStr = if (mm < 10) "0$mm" else "$mm"
        return "$hhStr:$mmStr $ampm"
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
            return Pair(true, "Demo Mode: Saved $name with $stylist at $time")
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

    fun cancelBooking(baseUrl: String, bookingId: String): Pair<Boolean, String> {
        if (baseUrl.isBlank()) {
            return Pair(true, "Demo Mode: Booking #$bookingId cancelled")
        }
        return try {
            val payload = JSONObject().apply {
                put("action", "cancel")
                put("bookingId", bookingId)
            }
            postJson(baseUrl, payload)
        } catch (e: Exception) {
            Pair(false, e.message ?: "Network error")
        }
    }

    fun rescheduleBooking(
        baseUrl: String,
        bookingId: String,
        newDate: String,
        newTime: String,
        newStylist: String
    ): Pair<Boolean, String> {
        if (baseUrl.isBlank()) {
            return Pair(true, "Demo Mode: Booking #$bookingId rescheduled to $newDate $newTime ($newStylist)")
        }
        return try {
            val payload = JSONObject().apply {
                put("action", "reschedule")
                put("bookingId", bookingId)
                put("date", newDate)
                put("time", newTime)
                put("stylist", newStylist)
            }
            postJson(baseUrl, payload)
        } catch (e: Exception) {
            Pair(false, e.message ?: "Network error")
        }
    }

    private fun postJson(baseUrl: String, payload: JSONObject): Pair<Boolean, String> {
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
        val msg = if (ok) json.optString("message", "Success!") else json.optString("error", "Failed")
        return Pair(ok, msg)
    }

    private fun readStream(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return BufferedReader(InputStreamReader(stream)).use { it.readText() }
    }

    private fun demoFallbackSchedule(date: String): DayScheduleResult {
        val services = listOf(
            ServiceInfo("Advance & Creative Haircut", 45, "Enquire"),
            ServiceInfo("Head Massage", 30, "290"),
            ServiceInfo("Beard Clean Shave", 20, "220"),
            ServiceInfo("Nose Blackhead Removal", 30, "400"),
            ServiceInfo("Facial & Skin Care", 60, "Enquire")
        )
        val stylists = listOf(
            StylistScheduleInfo("Ganesh", "Haircut, Styling, Head Massage, Beard", 510, 1200),
            StylistScheduleInfo("Rohit", "Haircut, Colour, Smoothening, Beard", 510, 1200),
            StylistScheduleInfo("Nisha", "Facial, Skin Care, Makeup, Nails", 540, 1200)
        )
        return DayScheduleResult(
            ok = true,
            salonName = BrandConfig.SALON_NAME,
            date = date,
            isClosedDay = false,
            bufferMinutes = 10,
            currentMinutes = -1,
            services = services,
            stylists = stylists,
            bookings = emptyList(),
            returningName = null,
            returningLastService = null,
            returningLastStylist = null
        )
    }
}
