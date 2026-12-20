package com.salon.booking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.transition.TransitionManager
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class OverlayService : Service() {

    companion object {
        const val ACTION_SHOW = "com.salon.booking.SHOW"
        const val ACTION_CALL_ENDED = "com.salon.booking.CALL_ENDED"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_IS_DEMO = "extra_is_demo"
        private const val CHANNEL_ID = "salon_overlay_channel"
        private const val NOTIF_ID = 101
    }

    private data class DateOption(val isoDate: String, val label: String)

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var callerPhone: String = ""
    private var isDemoCall: Boolean = false
    private var selectedDate: String = ""
    private var selectedService: String = BrandConfig.DEFAULT_SERVICES.first()
    private var selectedStylist: String = ""
    private var selectedTime: String = ""
    private var isClosedDay: Boolean = false
    private var currentStylists: List<StylistInfo> = emptyList()
    private var dateOptions: List<DateOption> = emptyList()
    private val availabilityCache = HashMap<String, AvailabilityResult>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        dateOptions = buildDateOptions(7)
        selectedDate = dateOptions.first().isoDate
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> {
                val incoming = intent.getStringExtra(EXTRA_PHONE)?.trim() ?: ""
                val demoFlag = intent.getBooleanExtra(EXTRA_IS_DEMO, false)

                if (overlayView == null) {
                    isDemoCall = demoFlag
                    callerPhone = when {
                        incoming.isNotBlank() -> incoming
                        demoFlag -> BrandConfig.DEMO_TEST_PHONE
                        else -> ""
                    }
                    dateOptions = buildDateOptions(7)
                    selectedDate = dateOptions.first().isoDate
                    selectedService = BrandConfig.DEFAULT_SERVICES.first()
                    selectedStylist = ""
                    selectedTime = ""
                    isClosedDay = false
                    availabilityCache.clear()
                    showOverlay()
                } else if (incoming.isNotBlank()) {
                    // Android 9+ often sends real number on 2nd RINGING broadcast
                    callerPhone = incoming
                    overlayView?.findViewById<TextView>(R.id.tvCallerNumber)?.text = formatCallerHeader()
                }
            }
            ACTION_CALL_ENDED -> {
                val bookingPanel = overlayView?.findViewById<ScrollView>(R.id.layoutBookingPanel)
                if (bookingPanel == null || bookingPanel.visibility != View.VISIBLE) {
                    removeOverlayAndStop()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun formatCallerHeader(): String {
        return when {
            callerPhone.isNotBlank() && isDemoCall -> "Demo Call: $callerPhone"
            callerPhone.isNotBlank() -> "Incoming: $callerPhone"
            else -> "Incoming Call..."
        }
    }

    private fun showOverlay() {
        val inflater = LayoutInflater.from(this)
        val view = inflater.inflate(R.layout.overlay_booking, null)
        overlayView = view

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(24)
        }

        setupOverlayViews(view)
        view.alpha = 0f
        view.translationY = -dp(24).toFloat()
        windowManager?.addView(view, params)
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun setupOverlayViews(view: View) {
        view.findViewById<TextView>(R.id.tvOverlaySalon).text = BrandConfig.SALON_NAME
        view.findViewById<TextView>(R.id.tvCallerNumber).text = formatCallerHeader()

        val cardContainer = view.findViewById<ViewGroup>(R.id.cardContainer)
        val stepChoice = view.findViewById<LinearLayout>(R.id.layoutStepChoice)
        val bookingPanel = view.findViewById<ScrollView>(R.id.layoutBookingPanel)

        view.findViewById<TextView>(R.id.btnCloseOverlay).setOnClickListener {
            removeOverlayAndStop()
        }

        view.findViewById<TextView>(R.id.btnPrivateCall).setOnClickListener {
            removeOverlayAndStop()
        }

        view.findViewById<TextView>(R.id.btnCustomerCall).setOnClickListener {
            TransitionManager.beginDelayedTransition(cardContainer)
            stepChoice.visibility = View.GONE
            bookingPanel.visibility = View.VISIBLE
            renderDateChips(view)
            renderServiceChips(view)
            loadLiveAvailability(view)
        }

        view.findViewById<TextView>(R.id.btnSaveBooking).setOnClickListener {
            submitBooking(view)
        }
    }

    private fun renderDateChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerDates)
        container.removeAllViews()
        dateOptions.forEach { opt ->
            val chip = createChip(opt.label, opt.isoDate == selectedDate) {
                selectedDate = opt.isoDate
                renderDateChips(view)
                loadLiveAvailability(view)
            }
            container.addView(chip)
        }
    }

    private fun renderServiceChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerServices)
        container.removeAllViews()
        BrandConfig.DEFAULT_SERVICES.forEach { service ->
            val chip = createChip(service, service == selectedService) {
                selectedService = service
                renderServiceChips(view)
                loadLiveAvailability(view)
            }
            container.addView(chip)
        }
    }

    private fun loadLiveAvailability(view: View) {
        val cacheKey = "$selectedDate|$selectedService"
        val cached = availabilityCache[cacheKey]
        if (cached != null) {
            applyAvailabilityResult(view, cached)
            return
        }

        val banner = view.findViewById<TextView>(R.id.tvReturningInfo)
        banner.setBackgroundResource(R.drawable.bg_banner_green)
        banner.setTextColor(ContextCompat.getColor(this, R.color.green_available))
        banner.text = "Checking live stylists & slots..."

        val apiUrl = BrandConfig.getApiUrl(this)
        val phoneToSend = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE
        val reqKey = cacheKey

        executor.execute {
            val result = ApiClient.fetchAvailability(apiUrl, selectedDate, selectedService, phoneToSend)
            mainHandler.post {
                if (overlayView == null) return@post
                if (result.ok) {
                    availabilityCache[reqKey] = result
                }
                if ("$selectedDate|$selectedService" == reqKey) {
                    applyAvailabilityResult(view, result)
                }
            }
        }
    }

    private fun applyAvailabilityResult(view: View, result: AvailabilityResult) {
        val banner = view.findViewById<TextView>(R.id.tvReturningInfo)
        if (!result.ok) {
            banner.setBackgroundResource(R.drawable.bg_banner_red)
            banner.setTextColor(ContextCompat.getColor(this, R.color.red_busy))
            banner.text = "Error: ${result.error}"
            return
        }

        isClosedDay = result.isClosedDay
        currentStylists = result.stylists

        if (isClosedDay) {
            selectedStylist = ""
            selectedTime = ""
            banner.setBackgroundResource(R.drawable.bg_banner_red)
            banner.setTextColor(ContextCompat.getColor(this, R.color.red_busy))
            banner.text = "Closed on Monday — Please pick another date"
        } else {
            val recStylist = currentStylists.firstOrNull { it.recommended && it.freeSlots.isNotEmpty() }
                ?: currentStylists.firstOrNull { it.freeSlots.isNotEmpty() }
                ?: currentStylists.firstOrNull()

            if (recStylist != null) {
                selectedStylist = recStylist.name
                selectedTime = recStylist.freeSlots.firstOrNull() ?: ""
            } else {
                selectedStylist = ""
                selectedTime = ""
            }

            banner.setBackgroundResource(R.drawable.bg_banner_green)
            banner.setTextColor(ContextCompat.getColor(this, R.color.green_available))
            val etName = view.findViewById<EditText>(R.id.etCustomerName)
            if (!result.returningName.isNullOrBlank()) {
                banner.text = "Returning: ${result.returningName} (Last: ${result.returningLastService} w/ ${result.returningLastStylist}) • ${result.totalEmptySlots} slots"
                if (etName.text.isNullOrBlank()) etName.setText(result.returningName)
            } else {
                val recText = recStylist?.let { "★ ${it.name} (${it.status})" } ?: ""
                banner.text = "${result.totalEmptySlots} slots open • $recText"
            }
        }

        renderStylistChips(view)
        renderSlotChips(view)
    }

    private fun renderStylistChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerStylists)
        container.removeAllViews()
        currentStylists.forEach { st ->
            val star = if (st.recommended) "★ " else ""
            val label = "$star${st.name} (${st.status})"
            val chip = createChip(label, st.name == selectedStylist) {
                selectedStylist = st.name
                selectedTime = st.freeSlots.firstOrNull() ?: ""
                renderStylistChips(view)
                renderSlotChips(view)
            }
            container.addView(chip)
        }
    }

    private fun renderSlotChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerSlots)
        container.removeAllViews()
        val st = currentStylists.firstOrNull { it.name == selectedStylist }
        val slots = st?.freeSlots ?: emptyList()

        if (slots.isEmpty()) {
            val tv = TextView(this).apply {
                text = if (isClosedDay) "Salon closed on Monday" else "No free slots left — pick another date"
                setTextColor(ContextCompat.getColor(context, R.color.red_busy))
                textSize = 12f
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            container.addView(tv)
            return
        }

        slots.forEach { slot ->
            val chip = createChip(slot, slot == selectedTime) {
                selectedTime = slot
                renderSlotChips(view)
            }
            container.addView(chip)
        }
    }

    private fun submitBooking(view: View) {
        if (isClosedDay) {
            Toast.makeText(this, "Salon is closed on Monday! Please choose another date.", Toast.LENGTH_LONG).show()
            return
        }
        if (selectedStylist.isBlank() || selectedTime.isBlank()) {
            Toast.makeText(this, "Please select a stylist and an available time slot", Toast.LENGTH_SHORT).show()
            return
        }
        val nameInput = view.findViewById<EditText>(R.id.etCustomerName).text.toString().trim()
        val customerName = if (nameInput.isNotBlank()) nameInput else "Call Guest"
        val phoneToSave = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE
        val apiUrl = BrandConfig.getApiUrl(this)

        val saveBtn = view.findViewById<TextView>(R.id.btnSaveBooking)
        saveBtn.isEnabled = false
        saveBtn.text = "Saving..."

        executor.execute {
            val (ok, msg) = ApiClient.createBooking(
                apiUrl, selectedDate, selectedTime, selectedService, selectedStylist, customerName, phoneToSave
            )
            mainHandler.post {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    availabilityCache.clear()
                    removeOverlayAndStop()
                } else {
                    saveBtn.isEnabled = true
                    saveBtn.text = "Confirm & Save Booking"
                }
            }
        }
    }

    private fun createChip(label: String, isSelected: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(14), 0, dp(14), 0)
            setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
            val txtColor = if (isSelected) R.color.brand_surface else R.color.text_primary
            setTextColor(ContextCompat.getColor(context, txtColor))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(36)
            ).apply { marginEnd = dp(8) }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    private fun buildDateOptions(days: Int): List<DateOption> {
        val list = mutableListOf<DateOption>()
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
            list.add(DateOption(iso, label))
        }
        return list
    }

    private fun removeOverlayAndStop() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
            overlayView = null
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Salon Call Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(BrandConfig.SALON_NAME)
            .setContentText("Call booking assistant active")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .build()
    }
}
