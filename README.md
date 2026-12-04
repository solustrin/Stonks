# STONKS — Offline-First Business Accounting, Stock & Tax Suite for Android

**STONKS** is a modern, privacy-first Android bookkeeping, inventory tracking, A4 PDF invoicing, and progressive income tax estimation app built natively with **Kotlin**, **Jetpack Compose**, and **Material 3**.

Designed for small businesses, solo founders, pop-up merchants, and side hustles who want complete financial clarity with **zero subscriptions**, **zero ads**, and **zero vendor lock-in**.

- **Interactive Live Showcase & Browser Demo:** [solustrin.pages.dev/stonks](https://solustrin.pages.dev/stonks)

---

## Key Capabilities

### 1. Home Profit Command Center
- Animated **Net Profit**, profit margin badge, **Today's pulse**, and compact **Revenue vs. Expenses** summary cards.
- Interactive **Donut**, **Bar**, and smooth **Trend** point charts across exact calendar filters (**Hour**, **Today**, **Week**, **Month**, **Year**) plus **All Time** grouping (**Daily / Weekly / Monthly / Yearly**).
- Live **Pending Invoice Receivables** & **Low-Stock / Out-of-Stock** alert banners, **Sales by Payment Method** share bars, **Top Items** leaderboard, and **Recent Transactions**.

### 2. Multi-Item Transaction Ledger & Encrypted Receipts
- Record single or grouped multi-item **Sales** and **Expenses** with inventory auto-suggest, custom/backdated dates, staff attribution, payment channels, and optional automatic stock sync.
- Attach camera or gallery **receipt photos** (encrypted at rest on-device with AES-256-GCM or synced via optional ImgBB Cloud).
- Two-way **Pending ↔ Paid** sync with Invoices so unpaid invoices never inflate realized profit or tax until settled.
- Full-text search, multi-criteria filtering (Year, Month, Type, User, Payment Method), 4-way sorting, 1-tap duplication, stock-reconciled editing, and spreadsheet **CSV export**.

### 3. Smart Stock Tracker & Per-Item Insights
- Real-time **Total Inventory Value**, **Overall Profit**, and **Stock Overview** normalized multi-metric graph (**Profit / Price / Stock**).
- Per-item **Performance Insights** modal with Unit Price, Stock Value, Total Spent, Revenue, signed Net Profit, ROI %, **Cumulative Profit Trend** & **Compare** graphs, and recent item activity.
- Quick `±1` steppers, **Restock / Deduct** batch adjustment presets, 8 sort modes, configurable low-stock alert threshold, and **Inventory CSV export**.

### 4. Progressive & Flat Income Tax Engine
- Built-in presets for **Malaysia LHDN Resident (0%–30%)**, **Malaysia SME Corporate (15%–24%)**, **US Federal Single (10%–37%)**, **Flat Rate**, and **Custom** progressive bracket tiers.
- Filter by **All Time**, **Year**, or **Quarter (Q1–Q4)**; toggle deductible expenses, add other taxable income/salary and personal reliefs, inspect **Product Tax Attribution**, and include/exclude individual products or records.
- One-tap **Copy Summary** and **Share Report**.

### 5. Native A4 PDF Invoice Studio & Client Book
- Generate crisp, multi-page **A4 PDF invoices** natively via Android `PdfDocument` with theme-matched accent styling, `PAID` / `UNPAID` status badges, discounts, tax %, notes, and auto-incrementing `INV-XXXX` numbers.
- Saved **Client Book**, 1-tap stock item quick-add, optional **Record in Ledger as Pending** + **Reserve Stock**, full invoice editing (with automatic pending ledger & stock reconciliation), and instant PDF preview/sharing.

### 6. Built-In Business Calculator
- Scrollable 15-entry **history tape** (tap any calculation to recall), quick markup/tax/discount chips (`+6%`, `+8%`, `+10%`, `+20%`, `-10%`, `-20%`), clipboard copy, and 1-tap **Log Transaction** handoff.

### 7. Personalization, Multi-Workspace & Dual Storage Architecture
- **5 Accent Themes + Dynamic Launcher Icon:** Switch between *Emerald*, *Ocean Blue*, *Royal Purple*, *Synth Rose*, and *Amber Gold* in Light or Dark mode — automatically updating your Android home-screen app icon too.
- **10 Currency Presets + Custom Symbol:** `RM`, `$`, `S$`, `€`, `£`, `Rp`, `₱`, `฿`, `¥`, `₹`, or any custom 1–5 character symbol.
- **Isolated Workspaces:** Keep separate books (*Main Shop*, *Side Business*, *Personal*) with independent users, payment methods, stock, and invoices.
- **Dual Storage Modes:**
  - **Offline Local Vault:** Hardware-backed Android Keystore **AES-256-GCM** encryption for the local JSON database, receipt photos (decrypted strictly in-memory), preferences, and optional **PBKDF2 + AES-256-GCM** passphrase-protected JSON backups.
  - **BYO Firebase Cloud Sync:** Connect your own `google-services.json` Firebase Firestore project for real-time multi-device team sync with zero middleman servers.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Coroutines & `StateFlow`
- **Security:** Android Keystore `AES/GCM/NoPadding` (256-bit), `EncryptedSharedPreferences`, `PBKDF2WithHmacSHA256` (120k iterations)
- **Storage & Cloud:** Unified `StonksRepository` (`LocalRepository` + `CloudRepository` via Firebase Firestore & optional ImgBB REST API)
- **Documents:** Android `PdfDocument` (native A4 PDF generation) & RFC-4180 CSV exporter
- **Min SDK / Target SDK:** Android 8.0 (API 26) / Android 16 (API 36)

---

## Building & Running Tests

```bash
# Build debug APK
./gradlew assembleDebug

# Run unit test suite
./gradlew testDebugUnitTest
```
