package com.salon.booking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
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
        private const val CHANNEL_ID = "salon_overlay_channel"
        private const val NOTIF_ID = 101
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var callerPhone: String = ""
    private var selectedDate: String = ""
    private var selectedService: String = BrandConfig.DEFAULT_SERVICES.first()
    private var selectedStylist: String = ""
    private var selectedTime: String = ""
    private var currentStylists: List<StylistInfo> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        selectedDate = formatDateOffset(0)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> {
                val phone = intent.getStringExtra(EXTRA_PHONE) ?: ""
                if (phone.isNotBlank()) callerPhone = phone
                showOverlay()
            }
            ACTION_CALL_ENDED -> {
                // Keep overlay open for 20s after call ends if owner is still filling Customer booking
                val bookingPanel = overlayView?.findViewById<ScrollView>(R.id.layoutBookingPanel)
                if (bookingPanel == null || bookingPanel.visibility != View.VISIBLE) {
                    removeOverlayAndStop()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) {
            overlayView?.findViewById<TextView>(R.id.tvCallerNumber)?.text =
                if (callerPhone.isNotBlank()) "Incoming: $callerPhone" else "Incoming Call"
            return
        }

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
            y = 100
        }

        setupOverlayViews(view)
        view.alpha = 0f
        view.translationY = -40f
        windowManager?.addView(view, params)
        view.animate().alpha(1f).translationY(0f).setDuration(240).start()
    }

    private fun animateTap(v: View, action: () -> Unit) {
        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            action()
        }.start()
    }

    private fun setupOverlayViews(view: View) {
        view.findViewById<TextView>(R.id.tvOverlaySalon).text = BrandConfig.SALON_NAME
        view.findViewById<TextView>(R.id.tvCallerNumber).text =
            if (callerPhone.isNotBlank()) "Incoming: $callerPhone" else "Demo Call: +91 ${BrandConfig.DEMO_TEST_PHONE}"

        val stepChoice = view.findViewById<LinearLayout>(R.id.layoutStepChoice)
        val bookingPanel = view.findViewById<ScrollView>(R.id.layoutBookingPanel)

        view.findViewById<Button>(R.id.btnCloseOverlay).setOnClickListener { v ->
            animateTap(v) { removeOverlayAndStop() }
        }

        view.findViewById<Button>(R.id.btnPrivateCall).setOnClickListener { v ->
            animateTap(v) { removeOverlayAndStop() }
        }

        view.findViewById<Button>(R.id.btnCustomerCall).setOnClickListener { v ->
            animateTap(v) {
                stepChoice.visibility = View.GONE
                bookingPanel.alpha = 0f
                bookingPanel.visibility = View.VISIBLE
                bookingPanel.animate().alpha(1f).setDuration(220).start()
                renderServiceChips(view)
                loadLiveAvailability(view)
            }
        }

        val btnToday = view.findViewById<Button>(R.id.btnDateToday)
        val btnTomorrow = view.findViewById<Button>(R.id.btnDateTomorrow)

        btnToday.setOnClickListener { v ->
            animateTap(v) {
                selectedDate = formatDateOffset(0)
                styleDateButtons(btnToday, btnTomorrow, isToday = true)
                loadLiveAvailability(view)
            }
        }
        btnTomorrow.setOnClickListener { v ->
            animateTap(v) {
                selectedDate = formatDateOffset(1)
                styleDateButtons(btnToday, btnTomorrow, isToday = false)
                loadLiveAvailability(view)
            }
        }

        view.findViewById<Button>(R.id.btnSaveBooking).setOnClickListener { v ->
            animateTap(v) { submitBooking(view) }
        }
    }

    private fun renderServiceChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerServices)
        container.removeAllViews()
        BrandConfig.DEFAULT_SERVICES.forEach { service ->
            val btn = createChipButton(service, service == selectedService) {
                selectedService = service
                renderServiceChips(view)
                loadLiveAvailability(view)
            }
            container.addView(btn)
        }
    }

    private fun loadLiveAvailability(view: View) {
        val banner = view.findViewById<TextView>(R.id.tvReturningInfo)
        banner.text = "Checking live stylists & empty slots..."
        val apiUrl = BrandConfig.getApiUrl(this)
        val phoneToSend = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE

        executor.execute {
            val result = ApiClient.fetchAvailability(apiUrl, selectedDate, selectedService, phoneToSend)
            mainHandler.post {
                if (overlayView == null) return@post
                if (!result.ok) {
                    banner.text = "Error: ${result.error}"
                    return@post
                }

                currentStylists = result.stylists
                val recStylist = currentStylists.firstOrNull { it.recommended } ?: currentStylists.firstOrNull()
                if (recStylist != null) {
                    selectedStylist = recStylist.name
                    selectedTime = recStylist.freeSlots.firstOrNull() ?: ""
                }

                val etName = view.findViewById<EditText>(R.id.etCustomerName)
                if (!result.returningName.isNullOrBlank()) {
                    banner.text = "Returning: ${result.returningName} (Last: ${result.returningLastService} w/ ${result.returningLastStylist}) | ${result.totalEmptySlots} slots open"
                    if (etName.text.isNullOrBlank()) etName.setText(result.returningName)
                } else {
                    val recText = recStylist?.let { "Recommended: ${it.name} (${it.status})" } ?: ""
                    banner.text = "${result.totalEmptySlots} slots open | $recText"
                }

                renderStylistChips(view)
                renderSlotChips(view)
            }
        }
    }

    private fun renderStylistChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerStylists)
        container.removeAllViews()
        currentStylists.forEach { st ->
            val star = if (st.recommended) "★ " else ""
            val label = "$star${st.name} (${st.status})"
            val btn = createChipButton(label, st.name == selectedStylist) {
                selectedStylist = st.name
                selectedTime = st.freeSlots.firstOrNull() ?: ""
                renderStylistChips(view)
                renderSlotChips(view)
            }
            container.addView(btn)
        }
    }

    private fun renderSlotChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerSlots)
        container.removeAllViews()
        val st = currentStylists.firstOrNull { it.name == selectedStylist }
        val slots = st?.freeSlots ?: emptyList()

        if (slots.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No free slots for $selectedStylist"
                setTextColor(ContextCompat.getColor(context, R.color.red_busy))
                textSize = 12f
            }
            container.addView(tv)
            return
        }

        slots.forEach { slot ->
            val btn = createChipButton(slot, slot == selectedTime) {
                selectedTime = slot
                renderSlotChips(view)
            }
            container.addView(btn)
        }
    }

    private fun submitBooking(view: View) {
        if (selectedStylist.isBlank() || selectedTime.isBlank()) {
            Toast.makeText(this, "Please select stylist and time slot", Toast.LENGTH_SHORT).show()
            return
        }
        val nameInput = view.findViewById<EditText>(R.id.etCustomerName).text.toString().trim()
        val customerName = if (nameInput.isNotBlank()) nameInput else "Call Guest"
        val phoneToSave = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE
        val apiUrl = BrandConfig.getApiUrl(this)

        val saveBtn = view.findViewById<Button>(R.id.btnSaveBooking)
        saveBtn.isEnabled = false
        saveBtn.text = "Saving..."

        executor.execute {
            val (ok, msg) = ApiClient.createBooking(
                apiUrl, selectedDate, selectedTime, selectedService, selectedStylist, customerName, phoneToSave
            )
            mainHandler.post {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    removeOverlayAndStop()
                } else {
                    saveBtn.isEnabled = true
                    saveBtn.text = "Confirm & Save Booking"
                }
            }
        }
    }

    private fun createChipButton(label: String, isSelected: Boolean, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setPadding(30, 8, 30, 8)
            setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
            val txtColor = if (isSelected) R.color.brand_surface else R.color.text_primary
            setTextColor(ContextCompat.getColor(context, txtColor))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                94
            ).apply { marginEnd = 12 }
            setOnClickListener { v -> animateTap(v) { onClick() } }
        }
    }

    private fun styleDateButtons(btnToday: Button, btnTomorrow: Button, isToday: Boolean) {
        val activeTxt = ContextCompat.getColor(this, R.color.brand_surface)
        val inactiveTxt = ContextCompat.getColor(this, R.color.text_primary)

        btnToday.setBackgroundResource(if (isToday) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
        btnToday.setTextColor(if (isToday) activeTxt else inactiveTxt)
        btnTomorrow.setBackgroundResource(if (!isToday) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
        btnTomorrow.setTextColor(if (!isToday) activeTxt else inactiveTxt)
    }

    private fun formatDateOffset(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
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
