# Project Context & Handoff Summary

> **For the AI Assistant in this Workspace:** Read this file to understand all decisions and progress made with the user so far.

## 1. User Goal & Background
- **User Profile:** Non-technical / beginner in automation, building a **demo** to pitch and sell to **Salon Owners** in India.
- **Language Preference:** Hinglish (Hindi written in Roman script). Keep explanations simple, practical, and step-by-step.

## 2. Finalized Architecture (Decisions Made)
- **No Voice AI on Call:** Rejected Voice AI to keep monthly cost minimal and preserve human touch.
- **Android Call Overlay App (Option B):**
  - When a call arrives on the salon's Android phone, a floating pop-up appears over the call screen.
  - **Step 1 of Pop-Up:** Shows 2 buttons — **`Private Call`** (dismisses immediately) and **`Customer`** (expands booking panel).
  - **Step 2 of Pop-Up:** Shows returning customer info (if matched), live stylist availability (`Free Now` / `Busy Now`), recommended stylist (`★`), empty time slots, and 1-tap chips for Service, Date, Stylist, and Slot.
  - **On Save:** Saves to Google Sheet, prevents double booking, and triggers WhatsApp confirmation + 15-min scheduled WhatsApp reminders (via Meta WhatsApp Cloud API).
- **Salon Branding:** App supports easy customization of Salon Name, Tagline, Services, and Brand Colors (`BrandConfig.kt`, `strings.xml`, `colors.xml`).

## 3. Files Created in This Workspace
- `backend/Code.gs` — Google Apps Script (`setupDemoSheet()`, `doGet` availability API, `doPost` booking API with `LockService`, `sendUpcomingReminders()`).
- `backend/sheet-template.md` — Sheet tabs documentation.
- `android-app/` — Complete Kotlin Android project (`MainActivity.kt`, `CallReceiver.kt`, `OverlayService.kt`, `ApiClient.kt`, `BrandConfig.kt`, layouts, resources).
- `.github/workflows/build-apk.yml` — GitHub Actions workflow to build `app-debug.apk` in the cloud without local Android Studio.
- `README.md` — Step-by-step setup guide.

## 4. Next Steps to Help the User With
1. Guide the user through **Step 1** in `README.md` (creating Google Sheet, pasting `Code.gs`, running `setupDemoSheet()`, deploying Web App URL).
2. Help the user build the APK (via GitHub Actions or Android Studio) and install it on their Android phone.
3. Help test the live demo (`Simulate Incoming Call Pop-Up` + real call) and customize salon branding if requested.
