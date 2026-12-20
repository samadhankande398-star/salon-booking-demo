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
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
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
        const val ACTION_RESCHEDULE = "com.salon.booking.RESCHEDULE"
        const val ACTION_CALL_ENDED = "com.salon.booking.CALL_ENDED"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_IS_DEMO = "extra_is_demo"
        const val EXTRA_BOOKING_ID = "extra_booking_id"
        const val EXTRA_BOOKING_DATE = "extra_booking_date"
        const val EXTRA_BOOKING_SERVICE = "extra_booking_service"
        const val EXTRA_BOOKING_STYLIST = "extra_booking_stylist"
        const val EXTRA_BOOKING_NAME = "extra_booking_name"
        private const val CHANNEL_ID = "salon_overlay_channel"
        private const val NOTIF_ID = 101
    }

    private data class DateOption(val isoDate: String, val label: String)

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var callerPhone: String = ""
    private var isDemoCall: Boolean = false
    private var selectedDate: String = ""
    private var selectedService: String = BrandConfig.DEFAULT_SERVICES.first()
    private var selectedStylist: String = ""
    private var selectedTime: String = ""
    private var currentSchedule: DayScheduleResult? = null
    private var dateOptions: List<DateOption> = emptyList()
    private val scheduleCache = HashMap<String, DayScheduleResult>()

    // Popup height mode: 0 = S (38%), 1 = M (52%), 2 = L (72%)
    private var sizeMode: Int = 1

    // Optional Reschedule Mode state
    private var reschedulingBookingId: String? = null
    private var reschedulingCustomerName: String? = null
    private var activeBookedSlot: TimeSlotItem? = null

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
                    reschedulingBookingId = null
                    reschedulingCustomerName = null
                    activeBookedSlot = null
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
                    currentSchedule = null
                    scheduleCache.clear()
                    showOverlay(startExpanded = false)
                } else if (incoming.isNotBlank()) {
                    callerPhone = incoming
                    overlayView?.findViewById<TextView>(R.id.tvCallerNumber)?.text = formatCallerHeader()
                }
            }
            ACTION_RESCHEDULE -> {
                reschedulingBookingId = intent.getStringExtra(EXTRA_BOOKING_ID)
                reschedulingCustomerName = intent.getStringExtra(EXTRA_BOOKING_NAME)
                val bDate = intent.getStringExtra(EXTRA_BOOKING_DATE)
                val bService = intent.getStringExtra(EXTRA_BOOKING_SERVICE)
                val bStylist = intent.getStringExtra(EXTRA_BOOKING_STYLIST)
                callerPhone = intent.getStringExtra(EXTRA_PHONE) ?: ""
                isDemoCall = false
                activeBookedSlot = null
                dateOptions = buildDateOptions(7)
                selectedDate = if (!bDate.isNullOrBlank()) bDate else dateOptions.first().isoDate
                selectedService = if (!bService.isNullOrBlank()) bService else BrandConfig.DEFAULT_SERVICES.first()
                selectedStylist = bStylist ?: ""
                selectedTime = ""
                currentSchedule = null
                scheduleCache.clear()
                if (overlayView != null) {
                    removeOverlayOnly()
                }
                showOverlay(startExpanded = true)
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

    private fun applyPanelHeight(view: View) {
        val screenH = resources.displayMetrics.heightPixels
        val ratio = when (sizeMode) {
            0 -> 0.36f
            1 -> 0.50f
            else -> 0.70f
        }
        val label = when (sizeMode) {
            0 -> "Size: S"
            1 -> "Size: M"
            else -> "Size: L"
        }
        val panel = view.findViewById<ScrollView>(R.id.layoutBookingPanel)
        val lp = panel.layoutParams
        lp.height = (screenH * ratio).toInt()
        panel.layoutParams = lp
        view.findViewById<TextView>(R.id.btnResizeOverlay).text = label
    }

    private fun formatCallerHeader(): String {
        if (!reschedulingBookingId.isNullOrBlank()) {
            return "Rescheduling #$reschedulingBookingId • ${reschedulingCustomerName ?: "Guest"}"
        }
        return when {
            callerPhone.isNotBlank() && isDemoCall -> "Demo Call: $callerPhone"
            callerPhone.isNotBlank() -> "Incoming: $callerPhone"
            else -> "Incoming Call..."
        }
    }

    private fun showOverlay(startExpanded: Boolean) {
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
            y = dp(20)
        }
        overlayParams = params

        setupOverlayViews(view, startExpanded)
        view.alpha = 0f
        view.translationY = -dp(20).toFloat()
        windowManager?.addView(view, params)
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(180)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun setupOverlayViews(view: View, startExpanded: Boolean) {
        view.findViewById<TextView>(R.id.tvOverlaySalon).text = BrandConfig.SALON_NAME
        view.findViewById<TextView>(R.id.tvCallerNumber).text = formatCallerHeader()
        applyPanelHeight(view)

        // Draggable header bar to move popup up/down during live calls
        var initialY = 0
        var initialTouchY = 0f
        view.findViewById<LinearLayout>(R.id.overlayHeaderBar).setOnTouchListener { _, event ->
            val p = overlayParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = p.y
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.y = (initialY + (event.rawY - initialTouchY)).toInt().coerceAtLeast(0)
                    try {
                        windowManager?.updateViewLayout(view, p)
                    } catch (_: Exception) {
                    }
                    true
                }
                else -> false
            }
        }

        view.findViewById<TextView>(R.id.btnResizeOverlay).setOnClickListener {
            sizeMode = (sizeMode + 1) % 3
            applyPanelHeight(view)
        }

        val stepChoice = view.findViewById<LinearLayout>(R.id.layoutStepChoice)
        val bookingPanel = view.findViewById<ScrollView>(R.id.layoutBookingPanel)
        val saveBtn = view.findViewById<TextView>(R.id.btnSaveBooking)
        val etName = view.findViewById<EditText>(R.id.etCustomerName)

        view.findViewById<TextView>(R.id.btnCloseOverlay).setOnClickListener {
            removeOverlayAndStop()
        }

        view.findViewById<TextView>(R.id.btnPrivateCall).setOnClickListener {
            removeOverlayAndStop()
        }

        view.findViewById<TextView>(R.id.btnCustomerCall).setOnClickListener {
            stepChoice.visibility = View.GONE
            bookingPanel.visibility = View.VISIBLE
            renderDateChips(view)
            loadDaySchedule(view)
        }

        // Inline Booked Action Bar buttons
        view.findViewById<TextView>(R.id.btnActionDismiss).setOnClickListener {
            activeBookedSlot = null
            view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
        }

        view.findViewById<TextView>(R.id.btnActionCancelBooking).setOnClickListener {
            val slot = activeBookedSlot ?: return@setOnClickListener
            val bId = slot.bookingId
            if (bId.isNullOrBlank()) {
                Toast.makeText(this, "Booking ID not found", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            cancelBookingInline(view, bId)
        }

        view.findViewById<TextView>(R.id.btnActionRescheduleBooking).setOnClickListener {
            val slot = activeBookedSlot ?: return@setOnClickListener
            val bId = slot.bookingId ?: return@setOnClickListener
            reschedulingBookingId = bId
            reschedulingCustomerName = slot.bookedBy
            if (!slot.bookedService.isNullOrBlank()) selectedService = slot.bookedService
            if (!slot.bookedBy.isNullOrBlank()) etName.setText(slot.bookedBy)
            activeBookedSlot = null
            view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
            view.findViewById<TextView>(R.id.tvCallerNumber).text = formatCallerHeader()
            saveBtn.text = "Move Booking #$bId Here"
            applyScheduleLocally(view)
        }

        saveBtn.setOnClickListener {
            submitBooking(view)
        }

        if (startExpanded) {
            stepChoice.visibility = View.GONE
            bookingPanel.visibility = View.VISIBLE
            if (!reschedulingCustomerName.isNullOrBlank()) {
                etName.setText(reschedulingCustomerName)
            }
            if (!reschedulingBookingId.isNullOrBlank()) {
                saveBtn.text = "Move Booking #$reschedulingBookingId Here"
            }
            renderDateChips(view)
            loadDaySchedule(view)
        }
    }

    private fun cancelBookingInline(view: View, bookingId: String) {
        val btn = view.findViewById<TextView>(R.id.btnActionCancelBooking)
        btn.isEnabled = false
        btn.text = "Cancelling..."
        val apiUrl = BrandConfig.getApiUrl(this)

        executor.execute {
            val (ok, msg) = ApiClient.cancelBooking(apiUrl, bookingId)
            mainHandler.post {
                if (overlayView == null) return@post
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                btn.isEnabled = true
                btn.text = "Cancel Booking"
                if (ok) {
                    activeBookedSlot = null
                    view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
                    scheduleCache.remove(selectedDate)
                    loadDaySchedule(view)
                }
            }
        }
    }

    private fun loadDaySchedule(view: View) {
        val cached = scheduleCache[selectedDate]
        if (cached != null) {
            currentSchedule = cached
            applyScheduleLocally(view)
            return
        }

        val banner = view.findViewById<TextView>(R.id.tvReturningInfo)
        banner.setBackgroundResource(R.drawable.bg_banner_green)
        banner.setTextColor(ContextCompat.getColor(this, R.color.green_available))
        banner.text = "Syncing live schedule for $selectedDate..."

        val apiUrl = BrandConfig.getApiUrl(this)
        val phoneToSend = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE
        val reqDate = selectedDate

        executor.execute {
            val result = ApiClient.fetchDaySchedule(apiUrl, reqDate, phoneToSend)
            mainHandler.post {
                if (overlayView == null) return@post
                if (result.ok) {
                    scheduleCache[reqDate] = result
                }
                if (selectedDate == reqDate) {
                    currentSchedule = result
                    applyScheduleLocally(view)
                }
            }
        }
    }

    private fun applyScheduleLocally(view: View) {
        val sched = currentSchedule ?: return
        val banner = view.findViewById<TextView>(R.id.tvReturningInfo)
        val tvFree = view.findViewById<TextView>(R.id.tvSummaryFree)
        val tvBooked = view.findViewById<TextView>(R.id.tvSummaryBooked)

        if (!sched.ok) {
            banner.setBackgroundResource(R.drawable.bg_banner_red)
            banner.setTextColor(ContextCompat.getColor(this, R.color.red_busy))
            banner.text = "Error: ${sched.error}"
            return
        }

        val services = sched.services
        if (services.isNotEmpty() && services.none { it.name.equals(selectedService, ignoreCase = true) }) {
            selectedService = services.first().name
        }
        val activeServiceDuration = services.firstOrNull {
            it.name.equals(selectedService, ignoreCase = true)
        }?.durationMinutes ?: 30

        if (sched.stylists.isNotEmpty() && sched.stylists.none { it.name == selectedStylist }) {
            selectedStylist = sched.stylists.first().name
        }

        var totalFreeAll = 0
        val perStylistSlots = HashMap<String, List<TimeSlotItem>>()
        sched.stylists.forEach { st ->
            val list = ApiClient.computeSlotsForStylist(sched, st, activeServiceDuration)
            perStylistSlots[st.name] = list
            totalFreeAll += list.count { !it.isBooked }
        }

        tvFree.text = "● $totalFreeAll Free"
        tvBooked.text = "● ${sched.bookings.size} Booked"

        if (sched.isClosedDay) {
            selectedTime = ""
            banner.setBackgroundResource(R.drawable.bg_banner_red)
            banner.setTextColor(ContextCompat.getColor(this, R.color.red_busy))
            banner.text = "Closed on Monday — Please pick another date"
        } else {
            banner.setBackgroundResource(R.drawable.bg_banner_green)
            banner.setTextColor(ContextCompat.getColor(this, R.color.green_available))
            val etName = view.findViewById<EditText>(R.id.etCustomerName)
            when {
                !reschedulingBookingId.isNullOrBlank() -> {
                    banner.text = "Reschedule Mode (#$reschedulingBookingId): Pick a Green slot & tap Move!"
                }
                !sched.returningName.isNullOrBlank() -> {
                    banner.text = "Returning: ${sched.returningName} • Last: ${sched.returningLastService} w/ ${sched.returningLastStylist}"
                    if (etName.text.isNullOrBlank()) etName.setText(sched.returningName)
                }
                else -> {
                    banner.text = "Service: $selectedService (${activeServiceDuration}m) • Tap Red slot to Cancel/Move"
                }
            }

            val activeSlots = perStylistSlots[selectedStylist] ?: emptyList()
            val validSelected = activeSlots.firstOrNull { it.label12 == selectedTime && !it.isBooked }
            if (validSelected == null) {
                selectedTime = activeSlots.firstOrNull { !it.isBooked }?.label12 ?: ""
            }
        }

        renderServiceChips(view, services)
        renderStylistChips(view, sched, perStylistSlots)
        renderSlotsGrid(view, sched, perStylistSlots[selectedStylist] ?: emptyList())
    }

    private fun renderDateChips(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.containerDates)
        container.removeAllViews()
        dateOptions.forEach { opt ->
            val chip = createChip(opt.label, opt.isoDate == selectedDate) {
                if (selectedDate != opt.isoDate) {
                    selectedDate = opt.isoDate
                    activeBookedSlot = null
                    view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
                    renderDateChips(view)
                    loadDaySchedule(view)
                }
            }
            container.addView(chip)
        }
    }

    private fun renderServiceChips(view: View, services: List<ServiceInfo>) {
        val container = view.findViewById<LinearLayout>(R.id.containerServices)
        container.removeAllViews()
        val list = if (services.isNotEmpty()) services else BrandConfig.DEFAULT_SERVICES.map {
            ServiceInfo(it, 30, "Enquire")
        }
        list.forEach { svc ->
            val label = "${svc.name} • ${svc.durationMinutes}m"
            val chip = createChip(label, svc.name.equals(selectedService, ignoreCase = true)) {
                if (!svc.name.equals(selectedService, ignoreCase = true)) {
                    selectedService = svc.name
                    applyScheduleLocally(view)
                }
            }
            container.addView(chip)
        }
    }

    private fun renderStylistChips(
        view: View,
        sched: DayScheduleResult,
        perStylistSlots: Map<String, List<TimeSlotItem>>
    ) {
        val container = view.findViewById<LinearLayout>(R.id.containerStylists)
        container.removeAllViews()

        val sorted = sched.stylists.sortedByDescending { st ->
            val isExpert = st.specialty.contains(selectedService, ignoreCase = true)
            val freeCnt = perStylistSlots[st.name]?.count { !it.isBooked } ?: 0
            (if (isExpert && freeCnt > 0) 1000 else 0) + freeCnt
        }

        sorted.forEach { st ->
            val slots = perStylistSlots[st.name] ?: emptyList()
            val freeCnt = slots.count { !it.isBooked }
            val bookedCnt = slots.count { it.isBooked }
            val isExpert = st.specialty.contains(selectedService, ignoreCase = true)
            val star = if (isExpert && !sched.isClosedDay) "★ " else ""
            val busyTag = if (ApiClient.isStylistBusyNow(sched, st.name)) "Busy" else "$freeCnt Free"
            val label = if (sched.isClosedDay) {
                "${st.name} (Off)"
            } else if (bookedCnt > 0) {
                "$star${st.name} ($busyTag • $bookedCnt Red)"
            } else {
                "$star${st.name} ($busyTag)"
            }

            val chip = createChip(label, st.name == selectedStylist) {
                if (selectedStylist != st.name) {
                    selectedStylist = st.name
                    activeBookedSlot = null
                    view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
                    val stSlots = perStylistSlots[st.name] ?: emptyList()
                    selectedTime = stSlots.firstOrNull { !it.isBooked }?.label12 ?: ""
                    applyScheduleLocally(view)
                }
            }
            container.addView(chip)
        }
    }

    private fun renderSlotsGrid(
        view: View,
        sched: DayScheduleResult,
        slots: List<TimeSlotItem>
    ) {
        val grid = view.findViewById<LinearLayout>(R.id.containerSlotsGrid)
        val header = view.findViewById<TextView>(R.id.tvSlotsHeader)
        grid.removeAllViews()

        val freeCnt = slots.count { !it.isBooked }
        val bookedCnt = slots.count { it.isBooked }
        header.text = if (selectedStylist.isNotBlank()) {
            "4. $selectedStylist's Slots ($freeCnt Free, $bookedCnt Booked)"
        } else {
            "4. Time Slots"
        }

        if (sched.isClosedDay) {
            val tv = TextView(this).apply {
                text = "Salon is closed on Monday. Please pick another date above."
                setTextColor(ContextCompat.getColor(context, R.color.red_busy))
                textSize = 12f
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            grid.addView(tv)
            return
        }

        if (slots.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No slots left today — pick another date above."
                setTextColor(ContextCompat.getColor(context, R.color.red_busy))
                textSize = 12f
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            grid.addView(tv)
            return
        }

        val cols = 3
        val rows = (slots.size + cols - 1) / cols
        for (r in 0 until rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            for (c in 0 until cols) {
                val idx = r * cols + c
                if (idx < slots.size) {
                    val slot = slots[idx]
                    val isSelected = !slot.isBooked && slot.label12 == selectedTime
                    val cell = TextView(this).apply {
                        text = slot.label12
                        textSize = 11.5f
                        gravity = Gravity.CENTER
                        typeface = if (isSelected || slot.isBooked) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        setBackgroundResource(
                            when {
                                slot.isBooked -> R.drawable.bg_slot_booked
                                isSelected -> R.drawable.bg_slot_selected
                                else -> R.drawable.bg_slot_free
                            }
                        )
                        setTextColor(
                            when {
                                slot.isBooked -> ContextCompat.getColor(context, R.color.red_busy)
                                isSelected -> ContextCompat.getColor(context, R.color.brand_surface)
                                else -> ContextCompat.getColor(context, R.color.green_available)
                            }
                        )
                        layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                            if (c < cols - 1) marginEnd = dp(6)
                        }
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            if (slot.isBooked) {
                                activeBookedSlot = slot
                                val bar = view.findViewById<LinearLayout>(R.id.layoutBookedAction)
                                val info = view.findViewById<TextView>(R.id.tvBookedActionInfo)
                                info.text = "#${slot.bookingId ?: "?"} • ${slot.bookedBy} • ${slot.bookedService}\n${slot.bookedRange}"
                                bar.visibility = View.VISIBLE
                            } else {
                                activeBookedSlot = null
                                view.findViewById<LinearLayout>(R.id.layoutBookedAction).visibility = View.GONE
                                selectedTime = slot.label12
                                renderSlotsGrid(view, sched, slots)
                            }
                        }
                    }
                    rowLayout.addView(cell)
                } else {
                    val spacer = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
                    }
                    rowLayout.addView(spacer)
                }
            }
            grid.addView(rowLayout)
        }
    }

    private fun submitBooking(view: View) {
        val sched = currentSchedule
        if (sched == null || sched.isClosedDay) {
            Toast.makeText(this, "Salon is closed on Monday! Please choose another date.", Toast.LENGTH_LONG).show()
            return
        }
        if (selectedStylist.isBlank() || selectedTime.isBlank()) {
            Toast.makeText(this, "Please select an available (Green) time slot", Toast.LENGTH_SHORT).show()
            return
        }

        val apiUrl = BrandConfig.getApiUrl(this)
        val saveBtn = view.findViewById<TextView>(R.id.btnSaveBooking)
        saveBtn.isEnabled = false
        val rescheduleId = reschedulingBookingId

        if (!rescheduleId.isNullOrBlank()) {
            saveBtn.text = "Moving #$rescheduleId..."
            executor.execute {
                val (ok, msg) = ApiClient.rescheduleBooking(
                    apiUrl, rescheduleId, selectedDate, selectedTime, selectedStylist
                )
                mainHandler.post {
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        scheduleCache.clear()
                        removeOverlayAndStop()
                    } else {
                        saveBtn.isEnabled = true
                        saveBtn.text = "Move Booking #$rescheduleId Here"
                        scheduleCache.remove(selectedDate)
                        loadDaySchedule(view)
                    }
                }
            }
            return
        }

        val nameInput = view.findViewById<EditText>(R.id.etCustomerName).text.toString().trim()
        val customerName = if (nameInput.isNotBlank()) nameInput else "Call Guest"
        val phoneToSave = if (callerPhone.isNotBlank()) callerPhone else BrandConfig.DEMO_TEST_PHONE

        saveBtn.text = "Saving..."
        executor.execute {
            val (ok, msg) = ApiClient.createBooking(
                apiUrl, selectedDate, selectedTime, selectedService, selectedStylist, customerName, phoneToSave
            )
            mainHandler.post {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    scheduleCache.remove(selectedDate)
                    removeOverlayAndStop()
                } else {
                    saveBtn.isEnabled = true
                    saveBtn.text = "Confirm & Save Booking"
                    scheduleCache.remove(selectedDate)
                    loadDaySchedule(view)
                }
            }
        }
    }

    private fun createChip(label: String, isSelected: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            gravity = Gravity.CENTER
            typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(12), 0, dp(12), 0)
            setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
            val txtColor = if (isSelected) R.color.brand_surface else R.color.text_primary
            setTextColor(ContextCompat.getColor(context, txtColor))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { marginEnd = dp(7) }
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

    private fun removeOverlayOnly() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
            overlayView = null
        }
    }

    private fun removeOverlayAndStop() {
        removeOverlayOnly()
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
