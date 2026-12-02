# MoneyTracker PWA (Cross-Browser Progressive Web App)

A zero-dependency, offline-first Progressive Web App companion for the **MoneyTracker** Android app, designed to work across **all modern browsers** (Chrome, Edge, Safari on iOS/iPadOS/macOS, Firefox, Brave, Samsung Internet, and Opera).

## ✨ Cross-Browser & PWA Capabilities

- **Installable Everywhere**:
  - **Chrome / Edge / Brave / Samsung Internet / Opera**: Native `beforeinstallprompt` install banner and address-bar install button.
  - **iPhone & iPad Safari**: `apple-mobile-web-app-capable`, `apple-mobile-web-app-status-bar-style`, `apple-touch-icon` (`180×180`), `viewport-fit=cover`, and CSS `env(safe-area-inset-*)` notch/home-indicator spacing.
  - **macOS Safari**: Supports **File → Add to Dock** with standalone display.
  - **Firefox**: Standard `manifest.webmanifest`, SVG/PNG icons, and Android Firefox **Install / Add to Home Screen**.
- **Offline-First App Shell (`sw.js`)**: Caches all HTML, CSS, JS, and icons locally so it works with zero internet connection.
- **Offline Storage (`db.js`)**: Uses **IndexedDB** (`MoneyTrackerDB`) with automatic **`localStorage` fallback** for private-browsing modes.
- **Android APK Backup Compatibility**: Exports and restores `version: 7` `.json` backup files matching `GoogleAuthDriveHelper.kt` in the Android app, plus 6-section Excel-ready `.csv` exports.
- **Full Feature Parity**:
  - Overview & Bank Cash Flows + Date Range Filter (Monthly, Custom From–To, All Time)
  - Visual Analytics (Interactive SVG Donut Chart, 6-Month Income vs Expense Bar Chart, Savings Ratio, Burn Rate, Payment Rail Breakdown)
  - Accounts Hub (Bank Accounts & Credit Cards with Utilization Meter & 1-Tap Bill Settlement)
  - Monthly Budgets & Threshold Alerts (Browser Notifications + In-App Alerts)
  - Recurring Credits, Loan EMIs (tenure progress & overdue engine) & Money Lent / Split Bills
  - Smart Messages (Single & Bulk Bank SMS Alert Parser)
  - Transaction History (Search & Multi-Filter)
  - Privacy & Security (Balance Masking, 4-Digit PIN, WebAuthn Biometric Passkey unlock on HTTPS/localhost)

## 🚀 Running Locally

Browsers require `http://localhost` (or `https://`) for Service Workers and ES Modules:

```powershell
cd pwa
python -m http.server 8080
```

Then open `http://localhost:8080` in Chrome, Edge, Firefox, or Safari.

## 🌐 Deploying

Deploy the `pwa/` folder directly to any static HTTPS host with zero build step required:
- GitHub Pages
- Cloudflare Pages
- Netlify / Vercel
- Any Nginx / Apache / S3 static server (make sure `.webmanifest` serves as `application/manifest+json` or `application/json`, and `sw.js` as `application/javascript`).
