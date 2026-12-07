# 💰 MoneyTracker Mobile App

A modern, high-performance personal finance Android application built using **Jetpack Compose**, **Kotlin Coroutines & Flow**, **Room Persistence Library (SQLite)**, and **Material 3 Design**.

---

## ✨ Key Features

### 1. 📊 Expense, Cashflow & Self Transfer Tracking
- Add, categorize, and audit daily transactions with currency formatting.
- Instant category tagging (Food & Dining, Groceries, Shopping, Transport, Bills, Entertainment, Health, Investments, etc.).
- **Bank-to-Bank Self Transfers (`⇄ Transfer`)**: Move funds between your own bank accounts cleanly—updating Source (`From`) outflow and Destination (`To`) inflow while keeping Combined Wealth, Income, Expenses, and Budgets completely unaffected.
- Filter and search transactions by date, merchant, note, category, and source/destination bank.

### 2. 💳 Check Payment Methods & Rail Breakdown
- Native tracking across all primary payment rails:
  - 💳 **Credit Cards** (Tracked by individual card, billing cycle, credit limit)
  - 📱 **UPI / Instant Bank Transfer** (GPay, PhonePe, Paytm)
  - 🏧 **Debit Cards**
  - 💵 **Cash Wallet**
  - 🌐 **Net Banking**
- Visual breakdown of spending percentage across payment rails in the Analytics view.

### 3. 📈 Beautiful Visual Analytics & Deep Insights
- **Interactive Donut Chart**: Touch-responsive category breakdown with percentage badges.
- **6-Month Spending Trend Bar Chart**: Side-by-side comparison of income vs expenses trajectory.
- **Savings Ratio Meter**: Calculates real-time savings rate and net disposable surplus.
- **Key Metrics**: Average daily burn rate, top spending categories, and projected monthly expense.

### 4. 🏦 Unified Accounts Hub (Banks & Credit Cards)
- **Single Place to Add & Manage**: Add and track both **Bank Accounts** (Savings, Current, Wallet) and **Credit Cards** together inside the **Accounts** tab and Settings.
- **Total Credit Card Spend & Utilization**: Real-time aggregation of credit card charges, unpaid outstanding bill amount, and utilization meter (`<30%` Green, `30–60%` Amber, `>60%` Red).
- **1-Tap Settle / Pay Bill**: Record bill settlement transfers directly from your bank account.

### 5. 🔄 Recurring Credits & Debits Engine
*(Requirement: "include recurring credits and debits like salary, loan and all")*
- **Recurring Credits**: Monthly salary credits, rental income, and freelance retainers.
- **Loan EMI Tracker**: Home Loan, Car Loan, and Personal Loan tenure progress bars with principal paid vs remaining balance.
- **Months Left & Overdue Alerts**: Tracks months remaining (including current month) with 1-tap **Mark Paid / Received** and automatic red **OVERDUE** status transitions if a month passes unpaid.

### 6. 📩 Smart Messages & Mail (SMS + Email Reader & New Bank Confirmation)
- Scans both bank debit/credit **SMS** alerts (`READ_SMS`) and connected **Email** transaction alerts (**Gmail / Outlook / Yahoo / iCloud / Custom IMAP** + **Gmail API** + **Share from Mail**), extracting Amount, Debit/Credit type, Card/Account last 4 digits, and Bank/Issuer name.
- **New Bank / Card Confirmation**: If a message or email detects a bank/issuer not yet saved in your Accounts, confirms inline whether it is a **Bank Account** or **Credit Card** and auto-creates + links it on save.

### 7. 🎯 Monthly Budgets & Threshold Notifications
- Set an **Overall Monthly Budget** as well as per-**Category** spending limits (including Custom Categories) with configurable alert thresholds (default **80%**).
- Automatically triggers local Android notifications when any budget reaches its **Almost Complete** threshold or **Exceeded** limit.

### 8. 🔐 Masked Balances, Thumb Security & Google Drive Backup
- **Privacy Balance Masking**: Masks account, net disposable, card, and budget balances (`₹••••••`) by default until verified with **Thumbprint / Biometrics** or a **4-Digit Privacy PIN**.
- **App Lock**: Protects opening and background resume using device biometrics/lock + 4-digit backup PIN.
- **Offline-First & Backup**: Local Room SQLite storage with full-app **Google Drive JSON Backup & Restore** and Excel CSV export.

### 9. 📅 Date Range Filtering, Per-Category Analytics & In-App Updates
- **Category Distribution Transactions**: View and edit every transaction directly inside each category breakdown row in **Visual Analytics**.
- Browse previous months or pick custom **From – To** date ranges across Overview, Visual Analytics, Accounts, Budgets, and History.
- **Data-Safe In-App Updates**: Check GitHub releases directly in **Settings → App Updates**, create an automatic pre-update safety JSON backup, download the signed APK, and upgrade in-place without erasing any existing data.

---

## 🛠️ Architecture & Tech Stack

- **UI**: 100% Declarative UI with Jetpack Compose & Material 3.
- **Architecture**: MVVM + Clean Architecture with Repository Pattern.
- **Reactive Streams**: Kotlin Coroutines & `StateFlow`.
- **Database**: Room Database with TypeConverters, Foreign Keys, and reactive queries.
- **Data Privacy**: 100% Offline-First. No financial data leaves the user's device.

---

## 🚀 How to Run in Android Studio

1. Open **Android Studio**.
2. Click **Open** and select this directory: `c:\Users\deeks\Repos\Money-Tracker`.
3. Wait for Android Studio to sync Gradle dependencies (it will automatically download Gradle 8.10.2).
4. Select an Android Emulator (API 34 or 35) or connect a physical Android device with USB Debugging enabled.
5. Click the green **Run (▶)** button!
