# Google Sheet Structure (Auto-Created by `setupDemoSheet()`)

When you run `setupDemoSheet()` in Google Apps Script, it automatically creates these 4 tabs:

1. **Config**
   - `SALON_NAME`: Name shown in WhatsApp messages.
   - `OPEN_TIME` / `CLOSE_TIME`: Salon working hours (`10:00` to `20:00`).
   - `BUFFER_MINUTES`: Gap between two bookings (`10` mins).
   - `WHATSAPP_PHONE_NUMBER_ID` & `WHATSAPP_ACCESS_TOKEN`: Optional Meta WhatsApp Cloud API credentials. (If left blank, demo runs in simulated mode without crashing.)

2. **Services**
   - Lists each service, duration in minutes, and price in INR.

3. **Stylists**
   - Lists stylist name, specialties, active status (`Yes`/`No`), and shift hours.

4. **Bookings**
   - Stores every confirmed booking with `BookingID`, `Date`, `StartTime`, `EndTime`, `CustomerName`, `Phone`, `Service`, `Stylist`, `Status`, `ReminderSent`, and `CreatedAt`.
