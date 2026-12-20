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
  configSheet.appendRow(['SALON_NAME', 'Infinity Salon, Nashik', 'Displayed in WhatsApp & App']);
  configSheet.appendRow(['SUBTITLE', 'Unisex Salon & Beauty Parlour (Est. 2008)', 'Salon tagline']);
  configSheet.appendRow(['ADDRESS', 'Sarang Apartment, Shantiniketan Chowk, Nashik - 422013', 'Salon location']);
  configSheet.appendRow(['OPEN_TIME', '08:30', 'Tue-Sat open time (24-hr HH:MM)']);
  configSheet.appendRow(['OPEN_TIME_SUN', '08:00', 'Sunday open time (24-hr HH:MM)']);
  configSheet.appendRow(['CLOSE_TIME', '20:00', 'Close time (24-hr HH:MM)']);
  configSheet.appendRow(['CLOSED_DAY', 'Monday', 'Weekly off day']);
  configSheet.appendRow(['BUFFER_MINUTES', '10', 'Gap between bookings']);
  configSheet.appendRow(['TEST_OWNER_PHONE', '9637317939', 'Testing number (Samadhan) - update with owner number when live']);
  configSheet.appendRow(['WHATSAPP_PHONE_NUMBER_ID', '', 'Optional: Meta Cloud API Phone Number ID']);
  configSheet.appendRow(['WHATSAPP_ACCESS_TOKEN', '', 'Optional: Meta Cloud API Permanent/Temp Token']);
  configSheet.appendRow(['WHATSAPP_TEMPLATE_NAME', 'booking_reminder', 'Approved Meta template name']);
  configSheet.getRange('A1:C1').setFontWeight('bold').setBackground('#111214').setFontColor('#f7f5f0');

  // 2. Services Tab (Infinity Salon, Nashik verified catalogue)
  let servicesSheet = ss.getSheetByName(SHEET_NAMES.SERVICES) || ss.insertSheet(SHEET_NAMES.SERVICES);
  servicesSheet.clear();
  servicesSheet.appendRow(['Service', 'DurationMinutes', 'PriceINR']);
  servicesSheet.appendRow(['Advance & Creative Haircut', 45, 'Enquire']);
  servicesSheet.appendRow(['Head Massage', 30, 290]);
  servicesSheet.appendRow(['Beard Clean Shave', 20, 220]);
  servicesSheet.appendRow(['Nose Blackhead Removal', 30, 400]);
  servicesSheet.appendRow(['Hair Smoothening', 120, 'Enquire']);
  servicesSheet.appendRow(['Hair Colour & Highlight', 90, 'Enquire']);
  servicesSheet.appendRow(['Facial & Skin Care', 60, 'Enquire']);
  servicesSheet.appendRow(['Hair Styling', 45, 'Enquire']);
  servicesSheet.appendRow(['Makeup', 90, 'Enquire']);
  servicesSheet.appendRow(['Nails', 45, 'Enquire']);
  servicesSheet.getRange('A1:C1').setFontWeight('bold').setBackground('#111214').setFontColor('#f7f5f0');

  // 3. Stylists Tab (Infinity Salon team)
  let stylistsSheet = ss.getSheetByName(SHEET_NAMES.STYLISTS) || ss.insertSheet(SHEET_NAMES.STYLISTS);
  stylistsSheet.clear();
  stylistsSheet.appendRow(['Name', 'Specialty', 'Active', 'ShiftStart', 'ShiftEnd']);
  stylistsSheet.appendRow(['Ganesh', 'Advance & Creative Haircut, Hair Styling, Head Massage, Beard Clean Shave', 'Yes', '08:30', '20:00']);
  stylistsSheet.appendRow(['Rohit', 'Advance & Creative Haircut, Hair Colour & Highlight, Hair Smoothening, Beard Clean Shave', 'Yes', '08:30', '20:00']);
  stylistsSheet.appendRow(['Nisha', 'Facial & Skin Care, Hair Styling, Makeup, Nails, Nose Blackhead Removal', 'Yes', '09:00', '20:00']);
  stylistsSheet.getRange('A1:E1').setFontWeight('bold').setBackground('#111214').setFontColor('#f7f5f0');

  // 4. Bookings Tab (Clean empty table, BookingID starts from 1)
  let bookingsSheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS) || ss.insertSheet(SHEET_NAMES.BOOKINGS);
  bookingsSheet.clear();
  bookingsSheet.appendRow([
    'BookingID', 'Date', 'StartTime', 'EndTime',
    'CustomerName', 'Phone', 'Service', 'Stylist',
    'Status', 'ReminderSent', 'CreatedAt'
  ]);
  bookingsSheet.getRange('A1:K1').setFontWeight('bold').setBackground('#111214').setFontColor('#f7f5f0');

  // Apply clean Infinity Salon theme styling to all tabs
  styleSheetTable(configSheet, 3);
  styleSheetTable(servicesSheet, 3);
  styleSheetTable(stylistsSheet, 5);
  styleSheetTable(bookingsSheet, 11);

  // Highlight Active badge in Stylists tab
  stylistsSheet.getRange('C2:C4').setBackground('#E6F7EE').setFontColor('#1E9E5A').setFontWeight('bold').setHorizontalAlignment('center');

  SpreadsheetApp.flush();
}

function styleSheetTable(sheet, numCols) {
  const lastRow = sheet.getLastRow();
  sheet.setFrozenRows(1);
  const headerRange = sheet.getRange(1, 1, 1, numCols);
  headerRange.setBackground('#111214').setFontColor('#D4A853').setFontWeight('bold').setFontSize(10).setVerticalAlignment('middle');
  sheet.setRowHeight(1, 32);

  if (lastRow > 1) {
    for (let r = 2; r <= lastRow; r++) {
      const rowRange = sheet.getRange(r, 1, 1, numCols);
      rowRange.setBackground(r % 2 === 0 ? '#FAF8F5' : '#FFFFFF').setFontColor('#18191C').setVerticalAlignment('middle');
      sheet.setRowHeight(r, 26);
    }
    sheet.getRange(1, 1, lastRow, numCols).setBorder(true, true, true, true, true, true, '#E5E0D8', SpreadsheetApp.BorderStyle.SOLID);
  }
  for (let c = 1; c <= numCols; c++) {
    sheet.autoResizeColumn(c);
  }
}

function styleBookingRow(sheet, rowIndex) {
  const rowRange = sheet.getRange(rowIndex, 1, 1, 11);
  rowRange.setBackground(rowIndex % 2 === 0 ? '#FAF8F5' : '#FFFFFF').setFontColor('#18191C').setVerticalAlignment('middle');
  rowRange.setBorder(true, true, true, true, true, true, '#E5E0D8', SpreadsheetApp.BorderStyle.SOLID);
  sheet.setRowHeight(rowIndex, 26);
  sheet.getRange(rowIndex, 9).setBackground('#E6F7EE').setFontColor('#1E9E5A').setFontWeight('bold').setHorizontalAlignment('center');
  sheet.getRange(rowIndex, 10).setBackground('#FEF3C7').setFontColor('#B45309').setFontWeight('bold').setHorizontalAlignment('center');
}

/**
 * GET endpoint:
 * ?action=availability&date=2026-12-20&service=Haircut&phone=9876543210
 */
function doGet(e) {
  try {
    const params = (e && e.parameter) ? e.parameter : {};
    const action = params.action || 'availability';

    if (action === 'day_schedule') {
      const tz = Session.getScriptTimeZone();
      const dateStr = params.date || Utilities.formatDate(new Date(), tz, 'yyyy-MM-dd');
      const phone = normalizePhone(params.phone || '');
      return jsonResponse(getDaySchedule(dateStr, phone));
    }

    if (action === 'availability') {
      const tz = Session.getScriptTimeZone();
      const dateStr = params.date || Utilities.formatDate(new Date(), tz, 'yyyy-MM-dd');
      const serviceName = params.service || 'Advance & Creative Haircut';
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

    if (action === 'cancel') {
      return jsonResponse(cancelBooking(body));
    }

    if (action === 'reschedule') {
      return jsonResponse(rescheduleBooking(body));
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

  // Check day of week for dateStr (0 = Sunday, 1 = Monday)
  const dateParts = dateStr.split('-');
  const targetDate = new Date(parseInt(dateParts[0], 10), parseInt(dateParts[1], 10) - 1, parseInt(dateParts[2], 10));
  const dayOfWeek = targetDate.getDay();

  // Closed on Mondays (unless user changed CLOSED_DAY)
  if (dayOfWeek === 1 && String(config.CLOSED_DAY || 'Monday').toLowerCase() === 'monday') {
    return {
      ok: true,
      salonName: config.SALON_NAME || 'Infinity Salon, Nashik',
      date: dateStr,
      service: serviceName,
      durationMinutes: serviceDuration,
      isClosedDay: true,
      totalEmptySlots: 0,
      allFreeSlots: [],
      stylists: stylists.map(function (st) {
        return {
          name: st.name,
          specialty: st.specialty,
          isExpert: st.specialty.toLowerCase().indexOf(serviceName.toLowerCase()) !== -1,
          status: 'Closed (Mon)',
          freeSlotsCount: 0,
          freeSlots: [],
          recommended: false
        };
      }),
      returningCustomer: returningCustomer
    };
  }

  const stylistResults = [];
  const globalFreeSlotsSet = {};

  stylists.forEach(function (st) {
    let shiftStart = timeToMinutes(st.shiftStart || config.OPEN_TIME || '08:30');
    if (dayOfWeek === 0 && config.OPEN_TIME_SUN) {
      shiftStart = Math.min(shiftStart, timeToMinutes(config.OPEN_TIME_SUN));
    }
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
        const slotStr = minutesToTime12(m);
        freeSlots.push(slotStr);
        globalFreeSlotsSet[m] = slotStr;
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
      freeSlots: freeSlots.slice(0, 12), // Top 12 slots in 12-hr AM/PM format
      recommended: isExpert && freeSlots.length > 0 && !isBusyNow
    });
  });

  // Sort recommended stylists first
  stylistResults.sort(function (a, b) {
    if (a.recommended !== b.recommended) return a.recommended ? -1 : 1;
    return b.freeSlotsCount - a.freeSlotsCount;
  });

  const allFreeSlots = Object.keys(globalFreeSlotsSet)
    .map(function (k) { return parseInt(k, 10); })
    .sort(function (a, b) { return a - b; })
    .map(function (m) { return globalFreeSlotsSet[m]; });

  return {
    ok: true,
    salonName: config.SALON_NAME || 'Infinity Salon, Nashik',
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
  const serviceName = data.service || 'Advance & Creative Haircut';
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
  const startTime12 = minutesToTime12(startMin);
  const endTime12 = minutesToTime12(endMin);

  // Double-booking guard
  const existing = getBookingsForDate(ss, dateStr).filter(function (b) {
    return b.stylist === stylistName;
  });
  const conflict = existing.some(function (b) {
    return !(endMin <= b.startMin || startMin >= b.endMin);
  });

  if (conflict) {
    return { ok: false, error: stylistName + ' is already booked at ' + startTime12 };
  }

  const bookingId = getNextBookingId(bookingsSheet);
  bookingsSheet.appendRow([
    bookingId,
    dateStr,
    startTime12,
    endTime12,
    customerName,
    phone,
    serviceName,
    stylistName,
    'Confirmed',
    'No',
    new Date()
  ]);
  const newRow = bookingsSheet.getLastRow();
  bookingsSheet.getRange(newRow, 3, 1, 2).setNumberFormat('@');
  styleBookingRow(bookingsSheet, newRow);

  // Send instant WhatsApp confirmation if configured
  const waStatus = sendWhatsAppText(
    config,
    phone,
    'Namaste ' + customerName + '! Aapki ' + serviceName + ' booking ' + dateStr + ' ko ' + startTime12 + ' baje ' + stylistName + ' ke saath ' + (config.SALON_NAME || 'Salon') + ' mein confirm ho gayi hai. Booking ID: #' + bookingId
  );

  return {
    ok: true,
    bookingId: bookingId,
    message: 'Booking #' + bookingId + ' confirmed for ' + customerName + ' with ' + stylistName + ' at ' + startTime12,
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

function getDaySchedule(dateStr, phone) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const config = getConfigMap(ss);
  const buffer = parseInt(config.BUFFER_MINUTES || '10', 10);
  const services = getServicesList(ss);
  const stylistsRaw = getActiveStylists(ss);
  const bookings = getBookingsForDate(ss, dateStr);
  const returningCustomer = phone ? findReturningCustomer(ss, phone) : null;

  const dateParts = dateStr.split('-');
  const targetDate = new Date(parseInt(dateParts[0], 10), parseInt(dateParts[1], 10) - 1, parseInt(dateParts[2], 10));
  const dayOfWeek = targetDate.getDay();
  const isClosedDay = (dayOfWeek === 1 && String(config.CLOSED_DAY || 'Monday').toLowerCase() === 'monday');

  const stylists = stylistsRaw.map(function (st) {
    let shiftStartMin = timeToMinutes(st.shiftStart || config.OPEN_TIME || '08:30');
    if (dayOfWeek === 0 && config.OPEN_TIME_SUN) {
      shiftStartMin = Math.min(shiftStartMin, timeToMinutes(config.OPEN_TIME_SUN));
    }
    const shiftEndMin = timeToMinutes(st.shiftEnd || config.CLOSE_TIME || '20:00');
    return {
      name: st.name,
      specialty: st.specialty,
      shiftStartMin: shiftStartMin,
      shiftEndMin: shiftEndMin
    };
  });

  const tz = Session.getScriptTimeZone();
  const now = new Date();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const currentMinutes = (dateStr === todayStr) ? (now.getHours() * 60 + now.getMinutes()) : -1;

  return {
    ok: true,
    salonName: config.SALON_NAME || 'Infinity Salon, Nashik',
    date: dateStr,
    isClosedDay: isClosedDay,
    bufferMinutes: buffer,
    currentMinutes: currentMinutes,
    services: services,
    stylists: stylists,
    bookings: bookings,
    returningCustomer: returningCustomer
  };
}

function getServicesList(ss) {
  const sheet = ss.getSheetByName(SHEET_NAMES.SERVICES);
  const rows = sheet.getDataRange().getValues();
  const list = [];
  for (let i = 1; i < rows.length; i++) {
    if (rows[i][0]) {
      list.push({
        name: String(rows[i][0]).trim(),
        durationMinutes: parseInt(rows[i][1], 10) || 30,
        price: String(rows[i][2] || 'Enquire').trim()
      });
    }
  }
  return list;
}

function cancelBooking(data) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);
  const targetId = String(data.bookingId || '').trim();
  if (!targetId) {
    return { ok: false, error: 'Booking ID is required' };
  }

  const rows = sheet.getDataRange().getValues();
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]).trim() === targetId) {
      const statusCell = sheet.getRange(i + 1, 9);
      statusCell.setValue('Cancelled');
      statusCell.setBackground('#FDECEC').setFontColor('#D93838').setFontWeight('bold').setHorizontalAlignment('center');
      return {
        ok: true,
        bookingId: targetId,
        message: 'Booking #' + targetId + ' cancelled! Slot is now Free (Green).'
      };
    }
  }
  return { ok: false, error: 'Booking #' + targetId + ' not found' };
}

function rescheduleBooking(data) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const config = getConfigMap(ss);
  const sheet = ss.getSheetByName(SHEET_NAMES.BOOKINGS);
  const targetId = String(data.bookingId || '').trim();
  const newDate = String(data.date || '').trim();
  const newTime = String(data.time || '').trim();
  const newStylist = String(data.stylist || '').trim();

  if (!targetId || !newDate || !newTime || !newStylist) {
    return { ok: false, error: 'Booking ID, date, time, and stylist are required' };
  }

  const rows = sheet.getDataRange().getValues();
  let foundRow = -1;
  let serviceName = 'Advance & Creative Haircut';
  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]).trim() === targetId) {
      foundRow = i + 1;
      serviceName = String(rows[i][6] || serviceName).trim();
      break;
    }
  }
  if (foundRow === -1) {
    return { ok: false, error: 'Booking #' + targetId + ' not found' };
  }

  const duration = getServiceDuration(ss, serviceName);
  const buffer = parseInt(config.BUFFER_MINUTES || '10', 10);
  const startMin = timeToMinutes(newTime);
  const endMin = startMin + duration + buffer;
  const startTime12 = minutesToTime12(startMin);
  const endTime12 = minutesToTime12(endMin);

  // Double-booking guard (exclude this bookingId itself)
  const existing = getBookingsForDate(ss, newDate).filter(function (b) {
    return b.stylist === newStylist && String(b.bookingId) !== targetId;
  });
  const conflict = existing.some(function (b) {
    return !(endMin <= b.startMin || startMin >= b.endMin);
  });
  if (conflict) {
    return { ok: false, error: newStylist + ' is already booked at ' + startTime12 };
  }

  sheet.getRange(foundRow, 2).setValue(newDate);
  sheet.getRange(foundRow, 3).setNumberFormat('@').setValue(startTime12);
  sheet.getRange(foundRow, 4).setNumberFormat('@').setValue(endTime12);
  sheet.getRange(foundRow, 8).setValue(newStylist);
  sheet.getRange(foundRow, 9).setValue('Confirmed').setBackground('#E6F7EE').setFontColor('#1E9E5A').setFontWeight('bold').setHorizontalAlignment('center');
  sheet.getRange(foundRow, 10).setValue('No').setBackground('#FEF3C7').setFontColor('#B45309').setFontWeight('bold').setHorizontalAlignment('center');

  return {
    ok: true,
    bookingId: targetId,
    message: 'Booking #' + targetId + ' rescheduled to ' + newDate + ' at ' + startTime12 + ' (' + newStylist + ')'
  };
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
        bookingId: String(rows[i][0]).trim(),
        stylist: String(rows[i][7]).trim(),
        startMin: timeToMinutes(rows[i][2]),
        endMin: timeToMinutes(rows[i][3]),
        customerName: String(rows[i][4] || 'Booked').trim(),
        phone: normalizePhone(String(rows[i][5] || '')),
        service: String(rows[i][6] || '').trim()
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

function getNextBookingId(sheet) {
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return '1';
  const ids = sheet.getRange(2, 1, lastRow - 1, 1).getValues();
  let maxId = 0;
  for (let i = 0; i < ids.length; i++) {
    const n = parseInt(String(ids[i][0]).replace(/\D/g, ''), 10);
    if (!isNaN(n) && n > maxId) maxId = n;
  }
  return String(maxId + 1);
}

function formatTimeValue(val, tz) {
  if (val instanceof Date) {
    return Utilities.formatDate(val, tz, 'hh:mm a');
  }
  const str = String(val).trim();
  const m12 = str.match(/(\d{1,2}):(\d{2})\s*(AM|PM)/i);
  if (m12) {
    return (m12[1].length === 1 ? '0' : '') + m12[1] + ':' + m12[2] + ' ' + m12[3].toUpperCase();
  }
  const m24 = str.match(/(\d{1,2}):(\d{2})/);
  if (m24) {
    return minutesToTime12((parseInt(m24[1], 10) || 0) * 60 + (parseInt(m24[2], 10) || 0));
  }
  return str;
}

function timeToMinutes(t) {
  if (t instanceof Date) {
    return t.getHours() * 60 + t.getMinutes();
  }
  const str = String(t).trim();
  const m12 = str.match(/(\d{1,2}):(\d{2})\s*(AM|PM)/i);
  if (m12) {
    let hh = parseInt(m12[1], 10) || 0;
    const mm = parseInt(m12[2], 10) || 0;
    const ampm = m12[3].toUpperCase();
    if (ampm === 'PM' && hh < 12) hh += 12;
    if (ampm === 'AM' && hh === 12) hh = 0;
    return hh * 60 + mm;
  }
  const m24 = str.match(/(\d{1,2}):(\d{2})/);
  if (m24) {
    return (parseInt(m24[1], 10) || 0) * 60 + (parseInt(m24[2], 10) || 0);
  }
  return 0;
}

function minutesToTime(m) {
  const hh = Math.floor(m / 60);
  const mm = m % 60;
  return (hh < 10 ? '0' : '') + hh + ':' + (mm < 10 ? '0' : '') + mm;
}

function minutesToTime12(m) {
  let hh = Math.floor(m / 60);
  const mm = m % 60;
  const ampm = hh >= 12 ? 'PM' : 'AM';
  hh = hh % 12;
  if (hh === 0) hh = 12;
  return (hh < 10 ? '0' : '') + hh + ':' + (mm < 10 ? '0' : '') + mm + ' ' + ampm;
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
