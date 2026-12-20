# Infinity Salon, Nashik — Call Booking Automation (Complete Project Report)

> **Prepared For:** Samadhan (First Salon Client Demo — Infinity Salon, Nashik)
> **Date:** December 20, 2026
> **Status:** Demo Ready, Live Backend Deployed (Version 8), End-to-End Tested

---

## 1. Problem Statement (Salon Owners Ki Asli Problem)

India ke local aur mid-size salons mein zyada tar bookings **phone calls** aur **walk-ins** se aati hain. Is process mein owner/receptionist ko yeh practical problems hoti hain:

1. **Call Ke Dauraan Double Booking:** Call par baat karte hue register ya diary check karne mein time lagta hai, aur ek hi stylist ka slot 2 customers ko mil jata hai.
2. **Free vs Busy Stylist Confusion:** Call par turant nahi pata chalta ki kaunsa stylist free hai, kis service mein expert hai, aur kaunsa slot khali hai.
3. **Expensive Salon Software:** Market ke SaaS tools (Invoay, Dingg, etc.) **₹16,000–₹24,000/year + GST** charge karte hain, aur phir bhi call screen ke upar custom branded booking pop-up nahi dete.
4. **Voice AI Ka Risk & Cost:** Voice AI bots mehenge hote hain aur Indian salon customers ko robotic lagte hain — unhe human touch chahiye.
5. **No-Shows & Manual Follow-Up:** Manual notebook mein booking likhne ke baad reminder bhejna aur cancel/reschedule track karna mushkil hota hai.
6. **Time-Format & Data Clutter:** 24-hour railway time (`16:00`, `18:30`) staff aur owners ko samajhne mein confusing lagta hai.

---

## 2. Our Solution (Start-to-End Architecture)

Humne **₹0 server cost** wala ek lightweight, fast, aur **custom branded Android Call Overlay App + Google Sheets Live Backend** system banaya hai:

```text
Customer Ka Call Aata Hai
         │
         ▼
Android Phone (`CallReceiver.kt`)
  → Real Customer Number Capture Karta Hai
         │
         ▼
Floating Branded Pop-Up (`OverlayService.kt`)
  Step 1: [Private Call] ya [Customer Booking]
  Step 2: 7-Day Date Strip → Service (Duration-aware) → Stylist
          → Red/Green 3-Column Slot Grid (Booked = Red, Free = Green)
          → 1-Tap Save / Cancel / Reschedule
         │
         ▼
Google Apps Script Web App (`backend/Code.gs`, Version 8)
  → `LockService` Double-Booking Guard
  → Automatic `12-hr AM/PM` Time & Sequential Booking ID (`1, 2, 3...`)
         │
         ▼
Live Google Sheet (`Salon Booking Demo`)
  → Tabs: `Config`, `Services`, `Stylists`, `Bookings`
  → Branded Charcoal + Gold Theme + Green/Red Status Badges
```

**Why No Voice AI?**
Cost minimal (₹0) rakhne aur salon ke personal **human touch** ko maintain karne ke liye Voice AI ko deliberately reject kiya gaya.

---

## 3. Technology Stack Used

| Layer | Technology / Tool | Purpose |
|---|---|---|
| **Mobile App** | **Kotlin (Android)** | Native lightweight Android app & foreground call overlay |
| **UI & Styling** | **XML Layouts + Custom Drawables + Ripple Effects** | Zero-overlap rounded cards, pill chips, Red/Green slot grid |
| **Local Performance** | **In-Memory Day Schedule Cache + Local Slot Engine** | Single API call per date, `<1ms` instant Service/Stylist switching |
| **App Icon & Assets** | **Python 3.11 + Pillow (PIL)** | `logo-clean.png` se crisp multi-DPI Android launcher icons (`mdpi`–`xxxhdpi`) |
| **Backend API** | **Google Apps Script (`Code.gs`)** | Free serverless REST API (`doGet` / `doPost`) + `LockService` |
| **Database / Admin UI** | **Google Sheets** | Real-time spreadsheet database (Config, Services, Stylists, Bookings) |
| **Cloud APK Build (CI/CD)** | **GitHub Actions (`build-apk.yml`)** | Bina local Android Studio ke cloud mein automatic `app-debug.apk` build |
| **Website Reference** | **HTML / CSS / JS on Vercel** | `infinity-salon-nashik.vercel.app` se real data, colors, hours, aur logo |
| **WhatsApp Ready** | **Meta WhatsApp Cloud API (v19.0)** | Instant confirmation & 15-min reminder code already integrated |

---

## 4. Key Files Created & Updated

| File / Folder | Role |
|---|---|
| `backend/Code.gs` | Full backend API (`setupDemoSheet`, `day_schedule`, `availability`, `book`, `cancel`, `reschedule`, `sendUpcomingReminders`) |
| `backend/sheet-template.md` | Google Sheet tabs documentation |
| `android-app/.../BrandConfig.kt` | Infinity Salon branding, default live Web App URL, demo test phone (`9637317939`), services |
| `android-app/.../CallReceiver.kt` | Incoming call detector (`READ_PHONE_STATE` + `READ_CALL_LOG`), real caller number capture |
| `android-app/.../OverlayService.kt` | Floating call pop-up, Red/Green grid, inline Cancel/Reschedule, `Size: S/M/L` toggle, draggable header |
| `android-app/.../ApiClient.kt` | Fast `day_schedule` sync, local `<1ms` slot engine, `createBooking`, `cancelBooking`, `rescheduleBooking` |
| `android-app/.../MainActivity.kt` | Home screen, permissions check, API URL config, Demo Call button, **Bookings (Cancel/Reschedule)** list |
| `android-app/.../res/drawable/` | Custom rounded shapes, ripple buttons, Red/Green slots, summary badges, Infinity logo |
| `android-app/.../res/mipmap-*/ic_launcher.png` | Infinity Salon clean logo app icons |
| `.github/workflows/build-apk.yml` | Automatic GitHub Actions APK builder |
| `PROJECT_CONTEXT.md` | AI handoff summary |
| `README.md` | Quick setup guide |
| `PROJECT_REPORT.md` | Yeh detailed project report |

---

## 5. Features Completed & Live-Tested

### A. Branding & Real Infinity Salon Data
- [x] **Website & Folder Sync:** `infinity-salon-nashik.vercel.app` aur `Salon Demo` folder se verified info extract ki gayi.
- [x] **Clean Infinity Logo App Icon:** `logo-clean.png` ko crisp padded square launcher icon (`#111214` background) aur in-app/overlay header mein add kiya.
- [x] **Brand Theme Palette:** Charcoal `#111214`, Burnt Copper `#E0531F`, Warm Gold `#D4A853`, Cream `#FAF8F5`, Open Green `#1E9E5A`, Booked Red `#D93838`.
- [x] **Verified Stylists:** `Ganesh`, `Rohit`, aur `Nisha` (unke specialties aur shifts ke saath).
- [x] **Verified Services (10):** `Advance & Creative Haircut` (45m), `Head Massage` (30m, ₹290), `Beard Clean Shave` (20m, ₹220), `Nose Blackhead Removal` (30m, ₹400), `Hair Smoothening` (120m), `Hair Colour & Highlight` (90m), `Facial & Skin Care` (60m), `Hair Styling` (45m), `Makeup` (90m), `Nails` (45m).
- [x] **Smart Salon Hours:** Tue–Sat `08:30 AM – 08:00 PM`, Sun `08:00 AM – 08:00 PM`, aur **Monday Closed** automatic check.
- [x] **Safe Testing Phone:** Website ke owner number ki jagah testing ke liye **`9637317939`** set kiya gaya hai (baad mein `Config` tab mein asaani se owner ka number update ho sakta hai).

### B. Smart Call Pop-Up & Booking Engine
- [x] **Real Customer Phone Capture:** Real call aane par `CallReceiver` customer ka asli number capture karta hai (demo button par `9637317939` use hota hai).
- [x] **2-Step Pop-Up:** Call aate hi **`Private Call`** vs **`Customer Booking`** — personal calls instantly dismiss ho jaate hain.
- [x] **7-Day Scrollable Date Strip:** `Today`, `Tomorrow`, aur aage ke 7 din horizontal scroll mein (Monday par `(Off)` badge).
- [x] **Service-Duration-Aware Slots:** 20-min service ke liye 20-min step aur 30m+ services ke liye 30-min step + `10m` buffer automatically apply hota hai.
- [x] **Red & Green 3-Column Slot Grid:**
  - **Green (`Free`)** = Available slot (tap karke select karein; selected slot dark green).
  - **Red (`Booked`)** = Occupied slot (tap karke booking details dekhein + 1-tap Cancel/Reschedule karein).
- [x] **Top Live Summary Counters:** Selected date ke total **`● Free`** aur **`● Booked`** counts.
- [x] **12-Hour AM/PM Time Format:** Sheet aur app dono mein simple `08:30 AM`, `04:00 PM` format.
- [x] **Sequential Booking IDs (`1, 2, 3...`):** 4-digit random ID hata kar simple sequential numbers.
- [x] **Blazing Fast Speed (`day_schedule`):** Ek date par sirf 1 API call — Service aur Stylist switch karne par `<1ms` instant local calculation (zero lag).
- [x] **Popup Size Control & Drag:** Header mein **`Size: S / M / L`** button (`36%`, `50%`, `70%` screen height) + **draggable dark top bar** to reposition during live calls.
- [x] **Today's Bookings + 1-Tap Cancel & Reschedule:** Home screen par aur live call pop-up (Red slot) dono jagah se.
- [x] **Double-Booking Guard:** Server-side `LockService` se ek hi stylist par overlapping booking block hoti hai.
- [x] **Returning Customer Recognition:** Purane phone number se customer ka naam, last service, aur last stylist auto-detect hota hai.

### C. Google Sheet Design (Live Version 8)
- [x] Dark Charcoal (`#111214`) + Gold (`#D4A853`) bold headers, frozen row 1.
- [x] Alternating warm cream (`#FAF8F5`) / white (`#FFFFFF`) rows aur clean `#E5E0D8` borders.
- [x] Green **`Confirmed` / `Yes`** badges, Amber **`No`** reminder badges, Red **`Cancelled`** badges.
- [x] Auto-resized columns aur clean row heights.

### D. End-to-End Tests Verified
- [x] `day_schedule` API returns services (10), stylists (3), bookings with `bookingId` & `phone`, buffer (`10m`), and `isClosedDay`.
- [x] Monday (`2026-12-21`) correctly returns `isClosedDay: true` & `0` slots.
- [x] `book` -> `reschedule` (`#10` Ganesh `10:00 AM` → Rohit `11:30 AM`) -> `cancel` (`AFTER_CANCEL_COUNT: 0`) verified live on Version 8.
- [x] Google Sheets typed-column bug (`.setNumberFormat('@')`) caught during testing and fixed.
- [x] Double-booking conflict check verified (`"Ganesh is already booked at 10:00 AM"`).
- [x] All GitHub Actions APK builds succeeded cleanly (`SalonBookingDemo-APK` / `InfinitySalonBooking.apk`).

---

## 6. Future Features Roadmap (Aage Kya Add Kar Sakte Hain)

| Priority | Feature | Benefit for Salon Owner |
|---|---|---|
| **High** | **Website Booking Sync** (`infinity-salon-nashik.vercel.app`) | Website aur Call bookings dono ek hi Google Sheet mein live sync |
| **High** | **Meta WhatsApp Cloud API Live** | Instant booking confirmation + 15–90 min automatic appointment reminders (no-shows kam) |
| **Medium** | **Google Sheet `Dashboard` Tab** | Daily/monthly total bookings, revenue estimate, top stylist, top service |
| **Medium** | **Walk-In Quick Add Button** | Phone call ke bina bhi receptionist 5 seconds mein walk-in customer add kar sake |
| **Medium** | **Customer Loyalty / Repeat Reminder** | 30 din baad regular customers ko automated haircut reminder / offer |
| **Low** | **Staff Attendance & Commission Tracker** | Har stylist ke bookings aur monthly commission ka automatic hisaab |
| **Low** | **Signed Release APK / Play Store** | Multi-salon onboarding & automatic updates |

---

## 7. Cost Analysis (Abhi Tak Ki Cost vs Future Cost)

### A. Abhi Tak Aayi Hui Cost (Demo & Build)
| Item | Cost (INR) | Reason |
|---|---|---|
| Google Sheets Database | **₹0** | Free Gmail account |
| Google Apps Script Backend API | **₹0** | Free serverless hosting |
| GitHub Repository & Actions APK Build | **₹0** | Free public repo build minutes |
| Vercel Demo Website Hosting | **₹0** | Free Hobby tier |
| Android App Icon & Code Development | **₹0** | Local Python/Pillow + custom code |
| **Total Cost Till Now** | **₹0** | **100% Free Demo Stack** |

### B. Future Running Costs (Jab Live Salon Client Use Karega)
| Item | Estimated Cost | Paid By |
|---|---|---|
| **WhatsApp Utility Messages** (Confirmation + Reminders) | ~**₹0.11 – ₹0.17 / message** *(1,000 msgs ≈ ₹110–₹170/mo)* | Salon Owner (at actuals to Meta) |
| **WhatsApp Marketing Messages** (Optional Offers/Broadcasts) | ~**₹0.86 – ₹0.98 / message** | Salon Owner (only if used) |
| **Custom Domain** (Optional, e.g. `infinitysalonnashik.in`) | ~**₹800 – ₹1,200 / year** | Salon Owner |
| **Google Play Console** (Optional, public Play Store publish) | **$25 one-time** (~₹2,100) | Developer (only if publishing) |
| **Dedicated Cloud Server / VPS** (Only if 20+ salons scale) | ~**₹500 – ₹1,500 / month** | Developer (covered by monthly AMC) |

---

## 8. Market Pricing & Sales Recommendation (India 2025–2026)

### Competitor Benchmark
- **Zylu (Lite):** ~₹625–₹799/mo (~₹7,500/yr + GST)
- **Invoay (Grow — booking + WhatsApp reminders):** **₹16,189/yr + GST** (~₹1,349/mo)
- **Dingg (Basic/Growth):** **₹20,000–₹24,000/yr + GST**
- **Freelance WhatsApp Booking Setup (India):** **₹8,000–₹18,000 one-time**

### Recommended Pricing For Your Business
| Plan | One-Time Setup | Monthly Fee | Best For |
|---|---|---|---|
| **First Client Special (Infinity Salon)** | **₹6,000** *(₹5k–₹8k)* | **₹500 / month** | Deal close karne + case study/testimonial |
| **Yearly No-Stress Plan** | ₹0 | **₹999 / mo** ya **₹9,999 / yr** | Owners jo bada upfront amount nahi dena chahte |
| **Standard Price (2nd Client Se)** | **₹12,000 – ₹15,000** | **₹800 – ₹1,200 / mo** | Live portfolio & video demo banne ke baad |

*(Meta WhatsApp message charges always extra at actuals — payment structure: 50% advance, 50% after live handover.)*

---

## 9. Live Links & Important References

- **Google Sheet (Live):** [Salon Booking Demo](https://docs.google.com/spreadsheets/d/17yqxKJyeo5hxAXJ0zOvGkiVQdcqzGBnfej2Z_l_uvNo/edit)
- **Apps Script Web App URL (Version 8):** `https://script.google.com/macros/s/AKfycbysGsf-raWKzbPUXzp3B5FnkLfNd3P_z3F7iPWNJtvBs2G4JuxyAJdBcAZBVGubK3R4tQ/exec`
- **GitHub Repository:** [samadhankande398-star/salon-booking-demo](https://github.com/samadhankande398-star/salon-booking-demo)
- **Latest APK (Local PC):** `C:\Users\Asus\Downloads\InfinitySalonBooking.apk`
- **Reference Website (Vercel):** [infinity-salon-nashik.vercel.app](https://infinity-salon-nashik.vercel.app/)
- **Owner Number Note:** Abhi testing number **`9637317939`** set hai — live handover ke waqt Google Sheet ke `Config` tab (`TEST_OWNER_PHONE`) mein owner ka real number update karein.
