/**
 * Salon Call Booking Automation - Google Apps Script Backend
 * ----------------------------------------------------------
 * 1. Run `setupDemoSheet()` once to auto-create all tabs & sample data.
 * 2. Deploy -> New deployment -> Web app (Execute as: Me, Who has access: Anyone).
 * 3. Copy the Web App URL into the Android Demo App.
 */

const SHEET_NAMES = {
  CONFIG: 'Config',
  SERVICES: 'Services',
  STYLISTS: 'Stylists',
  BOOKINGS: 'Bookings'
};

/**
 * Run this function ONCE from Apps Script editor to create tabs & demo data.
 */
function setupDemoSheet() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();

  // 1. Config Tab
  let configSheet = ss.getSheetByName(SHEET_NAMES.CONFIG) || ss.insertSheet(SHEET_NAMES.CONFIG);
  configSheet.clear();
  configSheet.appendRow(['Key', 'Value', 'Notes']);
  configSheet.appendRow(['SALON_NAME', 'Royal Look Salon', 'Displayed in WhatsApp & App']);
  configSheet.appendRow(['OPEN_TIME', '10:00', '24-hr format (HH:MM)']);
  configSheet.appendRow(['CLOSE_TIME', '20:00', '24-hr format (HH:MM)']);
  configSheet.appendRow(['BUFFER_MINUTES', '10', 'Gap between bookings']);
  configSheet.appendRow(['WHATSAPP_PHONE_NUMBER_ID', '', 'Optional: Meta Cloud API Phone Number ID']);
  configSheet.appendRow(['WHATSAPP_ACCESS_TOKEN', '', 'Optional: Meta Cloud API Permanent/Temp Token']);
  configSheet.appendRow(['WHATSAPP_TEMPLATE_NAME', 'booking_reminder', 'Approved Meta template name']);
  configSheet.getRange('A1:C1').setFontWeight('bold').setBackground('#e8f0fe');

  // 2. Services Tab
  let servicesSheet = ss.getSheetByName(SHEET_NAMES.SERVICES) || ss.insertSheet(SHEET_NAMES.SERVICES);
  servicesSheet.clear();
  servicesSheet.appendRow(['Service', 'DurationMinutes', 'PriceINR']);
  servicesSheet.appendRow(['Haircut', 30, 300]);
  servicesSheet.appendRow(['Beard Trim', 20, 150]);
  servicesSheet.appendRow(['Haircut + Beard', 45, 400]);
  servicesSheet.appendRow(['Hair Styling', 45, 500]);
  servicesSheet.appendRow(['Hair Spa', 60, 800]);
  servicesSheet.getRange('A1:C1').setFontWeight('bold').setBackground('#e8f0fe');

  // 3. Stylists Tab
  let stylistsSheet = ss.getSheetByName(SHEET_NAMES.STYLISTS) || ss.insertSheet(SHEET_NAMES.STYLISTS);
  stylistsSheet.clear();
  stylistsSheet.appendRow(['Name', 'Specialty', 'Active', 'ShiftStart', 'ShiftEnd']);
  stylistsSheet.appendRow(['Rahul', 'Haircut, Haircut + Beard, Hair Styling', 'Yes', '10:00', '20:00']);
  stylistsSheet.appendRow(['Aman', 'Haircut, Beard Trim, Haircut + Beard', 'Yes', '10:00', '20:00']);
  stylistsSheet.appendRow(['Priya', 'Hair Styling, Hair Spa, Haircut', 'Yes', '11:00', '19:00']);
  stylistsSheet.getRange('A1:E1').setFontWeight('bold').setBackground('#e8f0fe');

  // 4. Bookings Tab
  let bookingsSheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS) || ss.insertSheet(SHEET_NAMES.BOOKINGS);
  bookingsSheet.clear();
  bookingsSheet.appendRow([
    'BookingID', 'Date', 'StartTime', 'EndTime',
    'CustomerName', 'Phone', 'Service', 'Stylist',
    'Status', 'ReminderSent', 'CreatedAt'
  ]);
  bookingsSheet.getRange('A1:K1').setFontWeight('bold').setBackground('#e8f0fe');

  // Add 2 sample bookings for today so demo shows busy/free stylists immediately
  const today = Utilities.formatDate(new Date(), Session.getScriptTimeZone(), 'yyyy-MM-dd');
  bookingsSheet.appendRow(['BK-1001', today, '15:00', '15:40', 'Vikram Sharma', '9876543210', 'Haircut', 'Aman', 'Confirmed', 'No', new Date()]);
  bookingsSheet.appendRow(['BK-1002', today, '16:00', '17:10', 'Neha Verma', '9811223344', 'Hair Spa', 'Priya', 'Confirmed', 'No', new Date()]);

  SpreadsheetApp.flush();
}

/**
 * GET endpoint:
 * ?action=availability&date=2026-12-20&service=Haircut&phone=9876543210
 */
function doGet(e) {
  try {
    const params = (e && e.parameter) ? e.parameter : {};
    const action = params.action || 'availability';

    if (action === 'availability') {
      const tz = Session.getScriptTimeZone();
      const dateStr = params.date || Utilities.formatDate(new Date(), tz, 'yyyy-MM-dd');
      const serviceName = params.service || 'Haircut';
      const phone = normalizePhone(params.phone || '');

      const result = getAvailability(dateStr, serviceName, phone);
      return jsonResponse(result);
    }

    return jsonResponse({ ok: false, error: 'Unknown action' });
  } catch (err) {
    return jsonResponse({ ok: false, error: err.message });
  }
}

/**
 * POST endpoint:
 * Body JSON: { action: "book", date, time, service, stylist, name, phone }
 */
function doPost(e) {
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(10000);
    const body = JSON.parse(e.postData.contents);
    const action = body.action || 'book';

    if (action === 'book') {
      const result = createBooking(body);
      return jsonResponse(result);
    }

    return jsonResponse({ ok: false, error: 'Unknown action' });
  } catch (err) {
    return jsonResponse({ ok: false, error: err.message });
  } finally {
    lock.releaseLock();
  }
}

function getAvailability(dateStr, serviceName, phone) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const config = getConfigMap(ss);
  const serviceDuration = getServiceDuration(ss, serviceName);
  const buffer = parseInt(config.BUFFER_MINUTES || '10', 10);
  const totalBlock = serviceDuration + buffer;

  const stylists = getActiveStylists(ss);
  const bookings = getBookingsForDate(ss, dateStr);

  // Check if returning customer
  let returningCustomer = null;
  if (phone) {
    returningCustomer = findReturningCustomer(ss, phone);
  }

  const now = new Date();
  const tz = Session.getScriptTimeZone();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const currentMinutes = (dateStr === todayStr) ? (now.getHours() * 60 + now.getMinutes()) : 0;

  const stylistResults = [];
  const globalFreeSlotsSet = {};

  stylists.forEach(function (st) {
    const shiftStart = timeToMinutes(st.shiftStart || config.OPEN_TIME || '10:00');
    const shiftEnd = timeToMinutes(st.shiftEnd || config.CLOSE_TIME || '20:00');
    const stBookings = bookings.filter(function (b) { return b.stylist === st.name; });

    // Generate 30-min candidate slots
    const freeSlots = [];
    for (let m = shiftStart; m + serviceDuration <= shiftEnd; m += 30) {
      if (dateStr === todayStr && m <= currentMinutes + 10) {
        continue; // Skip past slots
      }
      const candidateEnd = m + totalBlock;
      const hasConflict = stBookings.some(function (b) {
        return !(candidateEnd <= b.startMin || m >= b.endMin);
      });
      if (!hasConflict) {
        const slotStr = minutesToTime(m);
        freeSlots.push(slotStr);
        globalFreeSlotsSet[slotStr] = true;
      }
    }

    const isExpert = st.specialty.toLowerCase().indexOf(serviceName.toLowerCase()) !== -1;
    const isBusyNow = stBookings.some(function (b) {
      return currentMinutes >= b.startMin && currentMinutes < b.endMin;
    });

    stylistResults.push({
      name: st.name,
      specialty: st.specialty,
      isExpert: isExpert,
      status: isBusyNow ? 'Busy Now' : 'Free Now',
      freeSlotsCount: freeSlots.length,
      freeSlots: freeSlots.slice(0, 8), // Top 8 slots for clean mobile UI
      recommended: isExpert && freeSlots.length > 0 && !isBusyNow
    });
  });

  // Sort recommended stylists first
  stylistResults.sort(function (a, b) {
    if (a.recommended !== b.recommended) return a.recommended ? -1 : 1;
    return b.freeSlotsCount - a.freeSlotsCount;
  });

  const allFreeSlots = Object.keys(globalFreeSlotsSet).sort();

  return {
    ok: true,
    salonName: config.SALON_NAME || 'Royal Look Salon',
    date: dateStr,
    service: serviceName,
    durationMinutes: serviceDuration,
    totalEmptySlots: allFreeSlots.length,
    allFreeSlots: allFreeSlots,
    stylists: stylistResults,
    returningCustomer: returningCustomer
  };
}

function createBooking(data) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const config = getConfigMap(ss);
  const bookingsSheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);

  const tz = Session.getScriptTimeZone();
  const dateStr = data.date || Utilities.formatDate(new Date(), tz, 'yyyy-MM-dd');
  const startTime = data.time;
  const serviceName = data.service || 'Haircut';
  const stylistName = data.stylist;
  const customerName = data.name || 'Walk-in / Call Guest';
  const phone = normalizePhone(data.phone || '');

  if (!startTime || !stylistName) {
    return { ok: false, error: 'Time and Stylist are required' };
  }

  const duration = getServiceDuration(ss, serviceName);
  const buffer = parseInt(config.BUFFER_MINUTES || '10', 10);
  const startMin = timeToMinutes(startTime);
  const endMin = startMin + duration + buffer;
  const endTime = minutesToTime(endMin);

  // Double-booking guard
  const existing = getBookingsForDate(ss, dateStr).filter(function (b) {
    return b.stylist === stylistName;
  });
  const conflict = existing.some(function (b) {
    return !(endMin <= b.startMin || startMin >= b.endMin);
  });

  if (conflict) {
    return { ok: false, error: stylistName + ' is already booked at ' + startTime };
  }

  const bookingId = 'BK-' + Math.floor(1000 + Math.random() * 9000);
  bookingsSheet.appendRow([
    bookingId,
    dateStr,
    startTime,
    endTime,
    customerName,
    phone,
    serviceName,
    stylistName,
    'Confirmed',
    'No',
    new Date()
  ]);

  // Send instant WhatsApp confirmation if configured
  const waStatus = sendWhatsAppText(
    config,
    phone,
    'Namaste ' + customerName + '! Aapki ' + serviceName + ' booking ' + dateStr + ' ko ' + startTime + ' baje ' + stylistName + ' ke saath ' + (config.SALON_NAME || 'Salon') + ' mein confirm ho gayi hai. Booking ID: ' + bookingId
  );

  return {
    ok: true,
    bookingId: bookingId,
    message: 'Booking confirmed for ' + customerName + ' with ' + stylistName + ' at ' + startTime,
    whatsappStatus: waStatus
  };
}

/**
 * Set a Time-driven Trigger (Every 15 minutes) on this function
 * to send automatic WhatsApp reminders 60-90 mins before booking time.
 */
function sendUpcomingReminders() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const config = getConfigMap(ss);
  const sheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);
  const rows = sheet.getDataRange().getValues();
  const tz = Session.getScriptTimeZone();
  const now = new Date();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const nowMin = now.getHours() * 60 + now.getMinutes();

  for (let i = 1; i < rows.length; i++) {
    const row = rows[i];
    const rowDate = (row[1] instanceof Date)
      ? Utilities.formatDate(row[1], tz, 'yyyy-MM-dd')
      : String(row[1]);
    const startTime = formatTimeValue(row[2], tz);
    const customerName = String(row[4]);
    const phone = normalizePhone(String(row[5]));
    const service = String(row[6]);
    const stylist = String(row[7]);
    const status = String(row[8]);
    const reminderSent = String(row[9]);

    if (rowDate !== todayStr || status !== 'Confirmed' || reminderSent === 'Yes') {
      continue;
    }

    const startMin = timeToMinutes(startTime);
    const diff = startMin - nowMin;

    // Send reminder if booking is between 15 and 90 minutes away
    if (diff > 15 && diff <= 90) {
      const msg = 'Namaste ' + customerName + ', reminder: aaj ' + startTime + ' baje ' +
        (config.SALON_NAME || 'Salon') + ' mein aapki ' + service + ' booking ' + stylist +
        ' ke saath hai. Kripya 10 min pehle pahuchein!';

      const waRes = sendWhatsAppText(config, phone, msg);
      if (waRes === 'sent' || waRes === 'demo_simulated') {
        sheet.getRange(i + 1, 10).setValue('Yes');
      }
    }
  }
}

/* ---------------- Helper Functions ---------------- */

function sendWhatsAppText(config, phone, message) {
  const phoneId = config.WHATSAPP_PHONE_NUMBER_ID;
  const token = config.WHATSAPP_ACCESS_TOKEN;

  if (!phoneId || !token || !phone) {
    Logger.log('WhatsApp Demo Mode -> To: ' + phone + ' | Msg: ' + message);
    return 'demo_simulated';
  }

  // Ensure country code (default India 91 for 10-digit numbers)
  const toNumber = (phone.length === 10) ? ('91' + phone) : phone;
  const url = 'https://graph.facebook.com/v19.0/' + phoneId + '/messages';

  const payload = {
    messaging_product: 'whatsapp',
    to: toNumber,
    type: 'text',
    text: { body: message }
  };

  try {
    const res = UrlFetchApp.fetch(url, {
      method: 'post',
      contentType: 'application/json',
      headers: { Authorization: 'Bearer ' + token },
      payload: JSON.stringify(payload),
      muteHttpExceptions: true
    });
    return (res.getResponseCode() >= 200 && res.getResponseCode() < 300) ? 'sent' : 'failed_' + res.getResponseCode();
  } catch (e) {
    return 'error_' + e.message;
  }
}

function getConfigMap(ss) {
  const sheet = ss.getSheetByName(SHEET_NAMES.CONFIG);
  const rows = sheet.getDataRange().getValues();
  const map = {};
  for (let i = 1; i < rows.length; i++) {
    if (rows[i][0]) map[String(rows[i][0]).trim()] = String(rows[i][1]).trim();
  }
  return map;
}

function getServiceDuration(ss, serviceName) {
  const sheet = ss.getSheetByName(SHEET_NAMES.SERVICES);
  const rows = sheet.getDataRange().getValues();
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]).trim().toLowerCase() === serviceName.toLowerCase()) {
      return parseInt(rows[i][1], 10) || 30;
    }
  }
  return 30;
}

function getActiveStylists(ss) {
  const sheet = ss.getSheetByName(SHEET_NAMES.STYLISTS);
  const rows = sheet.getDataRange().getValues();
  const tz = Session.getScriptTimeZone();
  const list = [];
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][2]).trim().toLowerCase() === 'yes') {
      list.push({
        name: String(rows[i][0]).trim(),
        specialty: String(rows[i][1]).trim(),
        shiftStart: formatTimeValue(rows[i][3], tz),
        shiftEnd: formatTimeValue(rows[i][4], tz)
      });
    }
  }
  return list;
}

function getBookingsForDate(ss, dateStr) {
  const sheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);
  const rows = sheet.getDataRange().getValues();
  const tz = Session.getScriptTimeZone();
  const list = [];
  for (let i = 1; i < rows.length; i++) {
    const rDate = (rows[i][1] instanceof Date)
      ? Utilities.formatDate(rows[i][1], tz, 'yyyy-MM-dd')
      : String(rows[i][1]).trim();
    const status = String(rows[i][8]).trim();
    if (rDate === dateStr && status === 'Confirmed') {
      list.push({
        stylist: String(rows[i][7]).trim(),
        startMin: timeToMinutes(rows[i][2]),
        endMin: timeToMinutes(rows[i][3])
      });
    }
  }
  return list;
}

function findReturningCustomer(ss, phone) {
  const sheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);
  const rows = sheet.getDataRange().getValues();
  for (let i = rows.length - 1; i >= 1; i--) {
    if (normalizePhone(String(rows[i][5])) === phone) {
      return {
        name: String(rows[i][4]),
        lastService: String(rows[i][6]),
        lastStylist: String(rows[i][7])
      };
    }
  }
  return null;
}

function normalizePhone(phone) {
  const digits = String(phone).replace(/\D/g, '');
  return digits.length > 10 ? digits.slice(-10) : digits;
}

function formatTimeValue(val, tz) {
  if (val instanceof Date) {
    return Utilities.formatDate(val, tz, 'HH:mm');
  }
  const str = String(val).trim();
  const match = str.match(/(\d{1,2}):(\d{2})/);
  return match ? ((match[1].length === 1 ? '0' : '') + match[1] + ':' + match[2]) : str;
}

function timeToMinutes(t) {
  if (t instanceof Date) {
    return t.getHours() * 60 + t.getMinutes();
  }
  const str = String(t).trim();
  const match = str.match(/(\d{1,2}):(\d{2})/);
  if (match) {
    return (parseInt(match[1], 10) || 0) * 60 + (parseInt(match[2], 10) || 0);
  }
  return 0;
}

function minutesToTime(m) {
  const hh = Math.floor(m / 60);
  const mm = m % 60;
  return (hh < 10 ? '0' : '') + hh + ':' + (mm < 10 ? '0' : '') + mm;
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
