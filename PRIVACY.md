# Privacy Policy — MoneyDing

**Effective Date:** 2026-12-21  
**Package ID:** `com.moneyding.app`  
**License:** GPL-3.0

MoneyDing is a 100% offline, local-first Android expense tracker.

## 1. Zero Network Access
MoneyDing does **not** declare `android.permission.INTERNET` in `AndroidManifest.xml`. It cannot transmit, upload, or share any data over the internet.

## 2. Data Processed On-Device
- **Payment notifications (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: Only read locally from user-selected payment apps (e.g., Touch 'n Go eWallet, Maybank MAE) after explicit user consent in Android settings. OTP/TAC/Secure2u and promotional notifications are ignored automatically.
- **Transactions, rules, bills, budgets, wishlist**: Stored exclusively in a local SQLite database (`moneyding.db`) inside the app's private storage on your device.
- **No analytics, ads, trackers, or third-party SDKs.**

## 3. Permissions Used
- `POST_NOTIFICATIONS` — show local capture receipts, weekly/monthly summaries, bill reminders, and budget alerts.
- `RECEIVE_BOOT_COMPLETED` — reschedule local summary/reminder workers after device restart.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — optional user-controlled exemption to prevent background termination.
- `BIND_NOTIFICATION_LISTENER_SERVICE` — user-enabled system access to parse payment alerts on-device.

## 4. Data Export & Deletion
You can export your data anytime via `.csv` or `.json` backup, and delete all data permanently by clearing app storage or uninstalling MoneyDing.

## 5. Contact
For questions or privacy reports, open an issue at: https://github.com/stig4534/MoneyDing/issues
