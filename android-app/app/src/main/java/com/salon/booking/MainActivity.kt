package com.salon.booking

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQ_PERMISSIONS = 200
    }

    private data class HomeDateOption(val isoDate: String, val label: String)

    private lateinit var tvPermStatus: TextView
    private lateinit var etApiUrl: EditText
    private lateinit var tvBookingsStatus: TextView
    private lateinit var containerHomeDates: LinearLayout
    private lateinit var containerHomeBookings: LinearLayout

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var homeDates: List<HomeDateOption> = emptyList()
    private var selectedHomeDate: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPermStatus = findViewById(R.id.tvPermStatus)
        etApiUrl = findViewById(R.id.etApiUrl)
        tvBookingsStatus = findViewById(R.id.tvBookingsStatus)
        containerHomeDates = findViewById(R.id.containerHomeDates)
        containerHomeBookings = findViewById(R.id.containerHomeBookings)

        etApiUrl.setText(BrandConfig.getApiUrl(this))

        findViewById<TextView>(R.id.tvBrandName).text = BrandConfig.SALON_NAME
        findViewById<TextView>(R.id.tvBrandTagline).text = BrandConfig.SALON_TAGLINE

        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Overlay permission already enabled!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnGrantPhone).setOnClickListener {
            val perms = mutableListOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), REQ_PERMISSIONS)
        }

        findViewById<Button>(R.id.btnSaveUrl).setOnClickListener {
            val url = etApiUrl.text.toString().trim()
            BrandConfig.setApiUrl(this, url)
            Toast.makeText(this, "API URL Saved!", Toast.LENGTH_SHORT).show()
            loadHomeBookings()
        }

        findViewById<Button>(R.id.btnTestPopup).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please enable 'Pop-Up Over Apps' first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_SHOW
                putExtra(OverlayService.EXTRA_PHONE, BrandConfig.DEMO_TEST_PHONE)
                putExtra(OverlayService.EXTRA_IS_DEMO, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }

        findViewById<TextView>(R.id.btnRefreshBookings).setOnClickListener {
            loadHomeBookings()
        }

        homeDates = buildHomeDateOptions(7)
        selectedHomeDate = homeDates.first().isoDate
        renderHomeDateChips()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        loadHomeBookings()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildHomeDateOptions(days: Int): List<HomeDateOption> {
        val list = mutableListOf<HomeDateOption>()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE d MMM", Locale.US)
        for (i in 0 until days) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, i)
            val iso = isoFmt.format(cal.time)
            val isMon = cal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY
            val label = when {
                i == 0 -> "Today"
                i == 1 && isMon -> "Tomorrow (Off)"
                i == 1 -> "Tomorrow"
                isMon -> "${dayFmt.format(cal.time)} (Off)"
                else -> dayFmt.format(cal.time)
            }
            list.add(HomeDateOption(iso, label))
        }
        return list
    }

    private fun renderHomeDateChips() {
        containerHomeDates.removeAllViews()
        homeDates.forEach { opt ->
            val selected = opt.isoDate == selectedHomeDate
            val chip = TextView(this).apply {
                text = opt.label
                textSize = 11.5f
                gravity = Gravity.CENTER
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setPadding(dp(12), 0, dp(12), 0)
                setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
                setTextColor(ContextCompat.getColor(context, if (selected) R.color.brand_surface else R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(32)
                ).apply { marginEnd = dp(6) }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedHomeDate = opt.isoDate
                    renderHomeDateChips()
                    loadHomeBookings()
                }
            }
            containerHomeDates.addView(chip)
        }
    }

    private fun loadHomeBookings() {
        val apiUrl = BrandConfig.getApiUrl(this)
        val reqDate = selectedHomeDate
        tvBookingsStatus.text = "Loading bookings for $reqDate..."
        containerHomeBookings.removeAllViews()

        executor.execute {
            val result = ApiClient.fetchDaySchedule(apiUrl, reqDate, "")
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                if (selectedHomeDate != reqDate) return@post
                renderHomeBookingsList(result)
            }
        }
    }

    private fun renderHomeBookingsList(result: DayScheduleResult) {
        containerHomeBookings.removeAllViews()
        if (!result.ok) {
            tvBookingsStatus.text = "Error: ${result.error}"
            return
        }
        if (result.isClosedDay) {
            tvBookingsStatus.text = "Salon is closed on Monday (${result.date})."
            return
        }
        val bookings = result.bookings.sortedBy { it.startMin }
        if (bookings.isEmpty()) {
            tvBookingsStatus.text = "No confirmed bookings on ${result.date}."
            return
        }

        tvBookingsStatus.text = "${bookings.size} confirmed booking(s) on ${result.date}:"
        bookings.forEach { b ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_input)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            val timeRange = "${ApiClient.minutesToTime12(b.startMin)} - ${ApiClient.minutesToTime12(b.endMin)}"
            val titleTv = TextView(this).apply {
                text = "#${b.bookingId} • ${b.customerName} (${b.stylist})"
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
            }
            val metaTv = TextView(this).apply {
                text = "${b.service} • $timeRange" + if (b.phone.isNotBlank()) " • ${b.phone}" else ""
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 11.5f
                setPadding(0, dp(2), 0, dp(6))
            }

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnCancel = TextView(this).apply {
                text = "Cancel"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_slot_booked)
                setTextColor(ContextCompat.getColor(context, R.color.red_busy))
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(6) }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    cancelFromHome(this, b.bookingId)
                }
            }

            val btnReschedule = TextView(this).apply {
                text = "Reschedule"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_btn_copper)
                setTextColor(ContextCompat.getColor(context, R.color.brand_surface))
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(this@MainActivity, "Enable 'Pop-Up Over Apps' first!", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, OverlayService::class.java).apply {
                        action = OverlayService.ACTION_RESCHEDULE
                        putExtra(OverlayService.EXTRA_BOOKING_ID, b.bookingId)
                        putExtra(OverlayService.EXTRA_BOOKING_DATE, result.date)
                        putExtra(OverlayService.EXTRA_BOOKING_SERVICE, b.service)
                        putExtra(OverlayService.EXTRA_BOOKING_STYLIST, b.stylist)
                        putExtra(OverlayService.EXTRA_BOOKING_NAME, b.customerName)
                        putExtra(OverlayService.EXTRA_PHONE, b.phone)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent)
                    } else {
                        startService(intent)
                    }
                }
            }

            btnRow.addView(btnCancel)
            btnRow.addView(btnReschedule)
            card.addView(titleTv)
            card.addView(metaTv)
            card.addView(btnRow)
            containerHomeBookings.addView(card)
        }
    }

    private fun cancelFromHome(btn: TextView, bookingId: String) {
        btn.isEnabled = false
        btn.text = "Cancelling..."
        val apiUrl = BrandConfig.getApiUrl(this)
        executor.execute {
            val (ok, msg) = ApiClient.cancelBooking(apiUrl, bookingId)
            mainHandler.post {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                if (ok) {
                    loadHomeBookings()
                } else {
                    btn.isEnabled = true
                    btn.text = "Cancel"
                }
            }
        }
    }

    private fun updatePermissionStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val phoneOk = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val callLogOk = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED

        tvPermStatus.text = buildString {
            append(if (overlayOk) "✓ Pop-Up Over Apps: Ready\n" else "✗ Pop-Up Over Apps: Missing\n")
            append(if (phoneOk && callLogOk) "✓ Call Detection: Ready" else "✗ Call Detection: Missing")
        }
    }
}
