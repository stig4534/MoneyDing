<p align="center">
  <img src="docs/logo.png" width="96" height="96" alt="MoneyDing Logo" />
</p>

<h1 align="center">MoneyDing</h1>

<p align="center">
  <strong>100% Offline, Privacy-First Automatic Expense Tracker for Android</strong><br/>
  Auto-capture bank &amp; e-wallet notifications · Dynamic daily allowance · Anti-impulse wishlist pool
</p>

<p align="center">
  <em>Built via AI Vibe Coding (human product direction &amp; testing + AI-assisted implementation)</em>
</p>

<p align="center">
  <a href="README_ZH.md">简体中文</a> ·
  <a href="#features">Features</a> ·
  <a href="#install-android">Install</a> ·
  <a href="PRIVACY.md">Privacy Policy</a> ·
  <a href="#build-from-source">Build</a> ·
  <a href="CONTRIBUTING.md">Contributing</a>
</p>

---

## Why MoneyDing?

Most automatic expense trackers lock multiple banks behind subscriptions or upload your financial alerts to cloud servers. **MoneyDing** listens locally to payment notifications on your Android device (starting with Malaysia's **Touch 'n Go eWallet** and **Maybank MAE**, plus optional CIMB / Public Bank / GXBank / Grab), classifies transactions on-device, and stores everything in a local SQLite database.

**Zero `INTERNET` permission. Zero ads. Zero app limits.**

## Features

- **Automatic Notification Parsing (`NotificationListenerService`)**
  - Captures payment alerts from TNG eWallet, Maybank (MAE / M2U), and more.
  - Automatically ignores OTP / TAC / Secure2u / marketing promo alerts and deduplicates repeated pushes within 3 minutes.
  - **Double-counting prevention**: Recognizes e-wallet reloads (e.g. Maybank → TNG top-up) as internal transfers instead of expenses.
- **Self-Learning Categories**
  - 12 built-in categories and 120+ Malaysian merchant keywords out of the box.
  - Reclassifying a merchant once saves a local rule and retroactively updates all historical transactions from the same merchant.
- **Dynamic Daily Allowance & Home Screen Widget**
  - Set a monthly budget to see how much you can safely spend **today** (automatically reserves unpaid monthly bills like rent/utilities).
  - Native adaptive light/dark Android home screen widget with one-tap quick add.
- **Wishlist & Anti-Impulse Savings Pool**
  - Log items you want (priority, brand, reference price, actual price, purpose, and meaning).
  - Tap **Skip & Save** to bank the avoided impulse spend into your available savings pool, and apply it later when buying something truly worthwhile.
- **Recurring Bills & Scheduled Reports**
  - Monthly/yearly bill reminders (rent, internet, insurance, road tax) with one-tap mark-as-paid.
  - Local weekly & monthly spending summary push notifications via `WorkManager`, plus 80% / 100% budget alerts.
- **Migration & Portability**
  - Native `.xlsx` and `.csv` importer (auto-detects multi-row spreadsheet headers).
  - Full `.json` local backup/restore and UTF-8 `.csv` export.
  - Built-in Light / Dark / System mode with 4 themes (Emerald, Warm Cream, OLED Minimal, Material You).
- **Trilingual UI & Background Shortcuts**
  - Supports **English (default)**, **简体中文**, and **Bahasa Melayu** with instant in-app switching.
  - Built-in one-tap shortcuts to **Notification Access**, **Battery Unrestricted**, and OEM **Autostart** settings (Xiaomi/HyperOS, Huawei, OPPO, Vivo, Asus).

## Privacy & Zero Internet

MoneyDing does **not** declare `android.permission.INTERNET` in `AndroidManifest.xml`.
Your banking notifications, spending history, rules, and backups never leave your phone. See [PRIVACY.md](PRIVACY.md) for full details.

## Install (Android)

Download the latest APK (`MoneyDing-v*.apk`) from [Releases](https://github.com/stig4534/MoneyDing/releases).

> **Note for Malaysia & Enhanced Fraud Protection regions:**  
> Google Play Protect blocks sideloaded apps that request `Notification Listener` access when installed via a browser or file manager — even without `INTERNET` permission.  
> 1. **Option A (Quickest):** Temporarily pause **Google Play Store → Profile → Play Protect → Settings → Scan apps with Play Protect**, install MoneyDing, then **turn it back on immediately**.  
> 2. **Option B (No disabling Play Protect):** Install via computer using `adb install MoneyDing-v*.apk`.

**First-run setup inside the app:**
1. Follow the on-screen Setup Guide: choose language (**English / 中文 / Melayu**), grant **Notification Access** (on Android 13+: *App info → ⋮ → Allow restricted settings* first), and set **Battery → Unrestricted**.
2. On Xiaomi/HyperOS, OPPO, Vivo, Huawei, tap **Autostart** in the guide and enable MoneyDing (and lock the app in Recents).
3. *Upgrading from older `< v1.2.0` (`com.autoledgermy.app`)?* `v1.2.0+` uses package ID `com.moneyding.app` — export a `.json` backup from the old app, restore it in the new app, then uninstall the old one.

## Build from Source

### Prerequisites
- JDK 17 or JDK 21
- Android SDK (API 35)

### Build Debug APK
```bash
./gradlew testDebugUnitTest assembleDebug
```

### Build Signed Release APK (Optional)
Provide your own keystore via environment variables (never commit keystores to Git):

```bash
export KEYSTORE_PATH=/path/to/release.jks
export KEYSTORE_PASSWORD=your_store_password
export KEY_ALIAS=your_alias
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

## Optional Utility: TNG PDF Statement Converter

To migrate historical Touch 'n Go eWallet PDF statements into importable CSV:

```bash
pip install pymupdf
python tools/convert_tng_pdf.py --pdf tng.pdf --out tng_import.csv --owner "YOUR FULL NAME"
```

## Tech Stack

- **Kotlin** + **Jetpack Compose (Material 3)**
- **Native SQLite (`SQLiteOpenHelper`)** — fast, lightweight (~1.3 MB release APK), zero annotation-processor overhead
- **AndroidX WorkManager** & **AppWidgetProvider**

## Disclaimer

- **AI Vibe Coding**: This project was built collaboratively using AI-assisted development ("vibe coding") for personal daily use and shared as-is. Please review the source code and test on your own device before relying on it.
- **Not Affiliated**: MoneyDing is an independent open-source project and is **not** affiliated with, endorsed by, or connected to Touch 'n Go Digital (TNG), Maybank, or any other financial institution.
- **No Financial Liability**: Notification formats may change when banks update their apps. Always verify important balances and payments directly inside your official banking apps.

## License

Released under the [GNU General Public License v3.0 (GPL-3.0)](LICENSE).
