# Salon Call Booking Automation (Demo Project)

Ek lightweight **Android Call Overlay App + Google Sheet Backend + WhatsApp Reminder** system, jo salon owners ko live call ke dauran booking shortlist karne aur save karne mein madad karta hai.

---

## Project Structure

- `backend/Code.gs` — Google Apps Script (Free backend API + Auto-sheet setup + WhatsApp reminder trigger)
- `backend/sheet-template.md` — Google Sheet tabs ki jankari
- `android-app/` — Custom Android Overlay App (Kotlin) with Salon Branding

---

## Step 1: Google Sheet & Backend Live Karein (3 Minutes, ₹0 Cost)

1. Apne Gmail se [Google Sheets](https://sheets.google.com) par ek nayi **Blank Spreadsheet** banayein (naam rakhein: `Salon Booking Demo`).
2. Upar menu mein **Extensions -> Apps Script** par click karein.
3. Purana code delete karke `backend/Code.gs` ka poora code copy-paste karein aur **Save** karein.
4. Function dropdown mein **`setupDemoSheet`** select karke **Run** dabayein (ek baar permission allow karein).
   - Isse aapki sheet mein `Config`, `Services`, `Stylists`, aur `Bookings` tabs + sample data automatically ban jayenge!
5. Ab upar **Deploy -> New deployment** par click karein:
   - Type: **Web app**
   - Execute as: **Me**
   - Who has access: **Anyone**
   - **Deploy** dabayein aur jo **Web App URL** (`https://script.google.com/macros/s/.../exec`) mile, use copy kar lein.
6. *(Optional - WhatsApp Reminder Trigger)*: Apps Script ke left sidebar mein **Triggers (Clock icon)** -> **Add Trigger** -> Function: `sendUpcomingReminders` -> Time-driven -> **Every 15 minutes** set karein.

---

## Step 2: Android APK Build Karein (2 Aasaan Tareeke)

### Option A: Cloud Build via GitHub (Bina Android Studio Install Kiye)
1. Is `Booking Automation` folder ko GitHub par ek private/public repository mein upload karein.
2. GitHub repo mein **Actions** tab par jayein -> **"Build Salon Booking Demo APK"** select karein -> **Run workflow** dabayein.
3. 2–3 minute mein build complete ho jayega; neeche **Artifacts** mein se **`SalonBookingDemo-APK`** download karke apne Android phone mein install karein.

### Option B: Local PC Par Android Studio Se
1. Apne PC par **Android Studio** open karein (agar install nahi hai toh [developer.android.com/studio](https://developer.android.com/studio) se download karein).
2. **Open** par click karke `android-app` folder select karein aur Gradle sync complete hone dein.
3. Menu mein **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** par click karein.
4. Build complete hone par `app-debug.apk` file apne Android phone mein transfer karke install karein.

---

## Step 3: Android Phone Par Demo Setup

1. App open karein -> **"Enable Pop-Up Over Apps"** aur **"Enable Call Detection"** permissions allow karein.
2. Step 1 mein mila **Google Sheet API URL** paste karke **Save API URL** dabayein. *(Note: Bina API URL ke bhi app Demo Fallback mode mein kaam karta hai!)*
3. **"Simulate Incoming Call Pop-Up"** dabakar turant test karein, ya doosre phone se real call karke dekhein:
   - Call aate hi **`Private Call`** vs **`Customer`** pop-up aayega.
   - `Customer` par tap karte hi live stylists, empty slots, aur recommended stylist dikhenge.
   - `Confirm & Save Booking` dabate hi Google Sheet mein booking add ho jayegi!

---

## Step 4: Salon Branding Kaise Change Karein?

Har naye salon client ke liye sirf 3 files mein naam/color badalna hai:
- `android-app/app/src/main/java/com/salon/booking/BrandConfig.kt` -> `SALON_NAME`, `SALON_TAGLINE`, `DEFAULT_SERVICES`
- `android-app/app/src/main/res/values/strings.xml` -> `app_name`, `salon_name`, `salon_tagline`
- `android-app/app/src/main/res/values/colors.xml` -> `brand_primary`, `brand_accent`
