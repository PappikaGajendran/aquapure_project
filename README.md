# AquaPure – Smart Water Solutions

Full-stack water purifier e-commerce and B2B dealer ecosystem consisting of a native **Android App (Kotlin + Jetpack Compose + Material 3)**, a **Web Admin Console (React + TypeScript + Vite, Vercel-ready)**, **Firebase Authentication & Cloud Firestore**, **Razorpay Test Mode Cloud Functions**, **OpenStreetMap delivery location selection**, **EmailJS / TextBee order alerts**, and an **n8n AI Instagram & WAHA WhatsApp Status automation workflow**.

---

## Project Overview

AquaPure connects three roles on a single shared Cloud Firestore database:

- **Customers**: Browse 56 water purifier products across 8 categories, search & filter, manage saved cart and addresses, pin delivery locations on OpenStreetMap, check out with Cash on Delivery or Razorpay Test Mode, track orders, and book RO maintenance services.
- **B2B Dealers**: Register with GSTIN for admin review (`PENDING` → `APPROVED` / `REJECTED`). Once approved, dealers unlock isolated wholesale pricing (`dealerProducts`), minimum order quantities (MOQ), bulk tier discounts, bulk cart, and dealer invoice ordering.
- **Admin**: Manage customers, dealers, products, categories, inventory, customer/dealer orders, wholesale pricing, and service bookings via the real-time React Web Admin Panel (`/admin-panel/`).

---

## Architecture & Repository Structure

```text
├── app/                         # Native Android app (Kotlin, Jetpack Compose, Material 3, MVVM)
│   ├── src/main/                # UI screens, ViewModel, repositories, models, resources
│   ├── src/test/                # JVM unit tests (AquaPureUnitTests, ExampleUnitTest)
│   ├── build.gradle.kts         # App Gradle configuration & Secrets Gradle Plugin setup
│   └── google-services.json     # Firebase Android config (public client identifiers — see Security Notes)
├── admin-panel/                 # Standalone React + TypeScript + Vite Web Admin Panel (Vercel-ready)
│   ├── src/pages/               # Dashboard, Customers, Products, Orders, Dealers, Service Desk
│   ├── src/services/            # Real-time Firestore subscriptions & atomic batch writes
│   ├── src/firebase/            # Firebase Web SDK initialization via VITE_* env vars
│   ├── vercel.json              # SPA routing rewrite configuration for Vercel
│   └── .env.example             # Web Admin environment variable placeholders
├── functions/                   # Firebase Cloud Functions (Razorpay order & HMAC-SHA256 verification)
│   ├── index.js                 # createRazorpayOrder & verifyRazorpayPayment HTTPS functions
│   └── .env.example             # Cloud Functions environment variable placeholders
├── automation/                  # Optional n8n daily Instagram & WAHA WhatsApp automation
│   ├── n8n-workflows/           # Importable n8n workflow JSON
│   ├── sheets-template.csv      # Google Sheets product catalog template
│   └── waha-docker-compose.yml  # Local WAHA WhatsApp container setup
├── documentation/               # Demo walkthrough & assessment guide
├── firestore.rules              # Zero-trust RBAC rules (Customer / Dealer / Admin isolation)
├── firestore.test.js            # Firebase Emulator automated security rules test suite
├── firebase.json                # Firebase CLI / Emulator configuration
├── gradle/                      # Gradle wrapper & libs.versions.toml version catalog
├── .env.example                 # Android third-party integration placeholders
└── .gitignore                   # Excludes .env files, keystores, node_modules, build outputs & logs
```

---

## Technologies Used

- **Android App**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose (type-safe `@Serializable` routes), MVVM (`ViewModel` + `StateFlow`), Coroutines/Flow, Credential Manager (Google Sign-In), Coil, `osmdroid` (OpenStreetMap), Secrets Gradle Plugin.
- **Backend & Security**: Firebase Authentication (Google Sign-In + Email/Password), Cloud Firestore (named database), Firestore Security Rules (RBAC), Firebase Cloud Functions (Node.js v2).
- **Web Admin Panel**: React 19, TypeScript, Vite 6, Firebase JS SDK v11, Recharts, Lucide React, Vercel SPA hosting.
- **Integrations & Automation**: Razorpay Test Mode, EmailJS, TextBee SMS Gateway, n8n, Hugging Face / Gemini API, ImgBB / Cloudinary, WAHA (WhatsApp).
- **Testing**: JUnit 4 (JVM unit tests), `@firebase/rules-unit-testing` with Node.js test runner + Firebase Firestore Emulator.

---

## Setup Instructions

### 1. Android Application (`/app`)

1. Open the repository root in **Android Studio** (or build via Gradle CLI with JDK 11+ / Android SDK).
2. Ensure `app/google-services.json` points to your Firebase project (replace with your own project's file if forking).
3. Copy `.env.example` to `.env` in the repository root and fill in optional integration keys (or configure them in the AI Studio Secrets panel):
   - `RAZORPAY_KEY_ID` (Razorpay Test Mode key, e.g. `rzp_test_...`)
   - `RAZORPAY_VERIFY_URL` (optional Cloud Function URL for payment signature verification)
   - `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`, `EMAILJS_PUBLIC_KEY` (optional order/service emails)
   - `TEXTBEE_API_KEY`, `TEXTBEE_DEVICE_ID` (optional SMS alerts)
4. Enable **Google Sign-In** and **Email/Password** providers in Firebase Authentication and deploy `firestore.rules` to your Firestore database.

### 2. Web Admin Panel (`/admin-panel`)

```bash
cd admin-panel
cp .env.example .env
# Fill VITE_FIREBASE_API_KEY, VITE_FIREBASE_APP_ID, VITE_FIREBASE_PROJECT_ID,
# VITE_FIREBASE_DATABASE_ID, and VITE_ADMIN_EMAIL (plus optional Cloudinary/ImgBB keys)
npm install
npm run dev
```

To deploy to **Vercel**:
1. Import the GitHub repository into Vercel.
2. Set the **Root Directory** to `admin-panel`.
3. Add all variables from `admin-panel/.env.example` under **Project Settings → Environment Variables**.
4. Deploy (`admin-panel/vercel.json` handles SPA routing rewrites).
5. Add your deployed `*.vercel.app` domain to **Firebase Console → Authentication → Settings → Authorized domains** so Google Sign-In works.

### 3. Firebase Cloud Functions (`/functions`)

```bash
cd functions
cp .env.example .env
# Fill RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, and FIRESTORE_DATABASE_ID
npm install
firebase deploy --only functions
```

### 4. n8n AI Instagram & WhatsApp Automation (`/automation`)

1. Create a Google Sheet with tabs `Products` (import `automation/sheets-template.csv`) and `PostedLog` (`product_id`, `sku`, `ig_media_id`, `image_url`, `posted_at`).
2. Configure environment variables in n8n: `AQUAPURE_GOOGLE_SHEET_ID`, `GEMINI_API_KEY`, `HUGGINGFACE_TOKEN`, `IMGBB_API_KEY`, `IG_BUSINESS_ACCOUNT_ID`, `META_IG_ACCESS_TOKEN`, and optional `WAHA_BASE_URL` / `WAHA_API_KEY`.
3. Optionally start WAHA locally:
   ```bash
   docker compose -f automation/waha-docker-compose.yml up -d
   ```
4. Import `automation/n8n-workflows/aquapure-daily-instagram-whatsapp.json` into n8n.

---

## Build & Test Instructions

### Android Build & Unit Tests
```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run JVM unit tests (validation, catalog, pricing, cart, dealer & admin role checks)
./gradlew :app:testDebugUnitTest
```

### Web Admin Panel Production Build
```bash
cd admin-panel
npm install
npm run build
```

### Firestore Security Rules Tests (Emulator)
```bash
firebase emulators:exec --project demo-no-project --only firestore "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"
```

---

## Security Notes for Public Repositories

- **Never commit** `.env`, `.env.local`, `debug.keystore`, `debug.keystore.base64`, `*.jks`, service account JSONs, or private API secrets (`.gitignore` excludes all of these).
- **`app/google-services.json`** contains Firebase client configuration identifiers (including a public Android API key, *not* a private service account key). Before making the repository public, restrict that API key in **Google Cloud Console → APIs & Services → Credentials** to your Android package name (`com.aistudio.aquapure.wq7mzk`) and SHA-1 fingerprint — or remove it from Git and supply it privately per developer/CI.
- **Release signing** reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` strictly from environment variables.
