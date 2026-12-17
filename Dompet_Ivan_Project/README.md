# Dompet Ivan v5.1 — offline Android wallet

An update to Dompet Ivan 4.0. Requires Android 6.0 or newer. No account, ads, server, or internet permission; all data stays on the phone.

The app's interface is in Indonesian. In this document, in-app labels are shown in **bold Indonesian** with an English translation in parentheses where helpful.

Home-screen name: **Dompet Ivan** (short enough not to be cut off). Inside the app, in PDFs, and in backups: **Dompet Ivan v5.1**.

## 5.1.0 (one book per account, a currency per account)

Version 5.1.0, version code **10**. Install `Dompet_Ivan_v5.1.0.apk` over any older version with **Update** (same signing certificate, data is kept). The database is migrated automatically to **schema 7**; backups use schema 7, and older backups (schema 1–6) can still be restored.

### Separate accounts and currencies
Until 5.0.2 the whole app had a single currency, so a rupiah bank account could not live next to a yuan bank account.
- **Each account has its own currency**, chosen when the account is created (for example **Bank Mandiri = IDR**, **Bank of China = CNY**). The opening balance is typed in that currency. An account's currency can be changed later from the account screen; existing amounts in that account are converted at a rate you confirm, and other accounts are not touched.
- **Each account is a separate book.** Home, **Wawasan** (insights and reports), **Kontrol** (spending limits), **Rencana** (budgets, bills, goals, debts, wishlist), **Proyeksi** (forecasts and simulations), templates, PDF/CSV exports and notifications all show one account at a time, in that account's currency. Two accounts in the same currency are not mixed either.
- **Switching accounts:** swipe the card on Home left or right, tap the dots under it, tap the account chip at the top of any tab, or pick it from **Akun & dompet**. The app remembers the last account you viewed.
- **Total wealth** (the only combined figure): the accounts list shows an estimated total of all accounts in your **main currency**, using exchange rates you type yourself. It is information only and never feeds reports.
- **Manual exchange rates** (`•••` → **Kurs & total kekayaan**): set "1 CNY = Rp…" yourself. The app still has **no internet permission**.
- **Upgrading from 5.0.x:** every existing account keeps the old app currency. All existing budgets, bills, limits, goals, debts and wishlist items first belong to the main account. If you have more than one account, the app asks once, on the first launch, which account they belong to. Background checks (bill reminders, overspending alerts, the evening summary) now run for each account and name the account in the notification title.

### Cross-currency transfers
- When the two accounts of a transfer have different currencies, the form asks for the amount **sent** and the amount **received**, and an optional **fee**. The received amount is pre-filled from your rate until you type your own. The fee is recorded as an expense, **Biaya transfer** (transfer fee), in the sending account.
- After saving, a summary shows the **effective rate** and how much you lost or gained against your own rate. You can then use the effective rate as your new rate.
- **Riwayat kiriman** (transfer history) in **Akun & dompet** lists every cross-currency transfer with its effective rate, the difference against your current rate, and your best and worst rates.
- Transfers now appear from the viewed account's side: **Transfer ke …** (out, −) or **Transfer dari …** (in, +, in this account's currency).
- Forecasts for an account count its transfers as cash flow (for example a monthly remittance from the yuan account to the rupiah account). Reports, budgets and spending limits still ignore transfers.

### 3D card wallet
- Home shows **one debit-card-style 3D card per account**, stacked like a card wallet: the next accounts' cards peek out behind the current one. Swipe to switch accounts; the card flies out and the next one swings in.
- Each card shows the account name and a currency badge (flag and code), and has its **own style**. There are two new styles, **Merah Marun** (maroon) and **Hijau Zamrud** (emerald), for **five** in total. Long-press a card to change its style.
- The account chip in the header takes on the colour of the account's card.

### Speed
- Account balances are cached and only recalculated when data changes (`total_changes()` / `data_version`). Before, every lookup of an account name, for example once per row in a transaction list, re-added up every transaction of every account.
- New database indexes for per-account date-range queries.
- The forecast cache now also depends on which account is viewed.

### Tests
- `tests/V510Test.java`: 46 checks for book-scoped settings keys, currency conversion, effective rate and spread of a transfer, rate text and parsing, and transfers as an account's cash flow.
- `tests/check_schema.py`: migrations to **schema 7** (budgets table rebuilt with the account, existing plans assigned to the main account, account currency adopted, settings moved to the main account's book), plus balances with cross-currency transfers.
- `tests/run_ui_smoke.sh`: a new two-bank test (CNY + IDR). It covers:
  - books are isolated (budgets, bills, limits, templates);
  - balances with cross-currency transfers, and the total wealth figure;
  - changing one account's currency and back;
  - moving the old plans to another account;
  - a backup → restore round trip;
  - deleting an empty account;
  - swiping the card to switch accounts;
  - every tab and every new sheet, in every book.

## 5.0.2 (interface redesign + calculation review)

Version 5.0.2, version code **9**. Install `Dompet_Ivan_v5.0.2.apk` over any older version with **Update**. No database changes (still schema 6), same signing certificate.

### New interface
- **3D balance card styled like a bank debit card** on Home: solid deep colour, a wavy accent band, fine concentric-circle pattern, a gold EMV-style chip with contactless symbol, a glossy layer and a shiny rim. Three styles, chosen by **long-pressing** the card: **Biru Samudra** (deep blue + gold wave), **Toska Senja** (teal + orange wave), **Obsidian** (matte black + silver). Original design inspired by Indonesian bank cards, not a copy of any bank's card. Drag a finger across it to tilt it in 3D, tap to flip it to the back (magnetic stripe, cycle breakdown and 30-day balance line). The gold coin on the card opens accounts. When you scroll, the card leans back and fades into the distance.
- **Quick actions** under the card: **Catat**, **Akun**, **Template**, **Rapor**, **Cari**.
- **Floating navigation bar** with a sliding marker and a raised **+** button (long-press it for templates). The **+** sits over its own gap between **Wawasan** and **Proyeksi** (an early 5.0.2 build centred it on the screen, so it covered **Proyeksi**). The header now has an avatar with your initials that opens the menu; the `•••` button still works.
- **Aurora background and glass cards**, a new deeper colour palette for both light and dark themes, gradient buttons and progress bars.
- **3D motion everywhere**: screens swing in like a door when you change tabs, cards stand up as they appear, wide cards tilt toward your finger when pressed, and the category chart in **Wawasan** is now a tilted **3D doughnut** whose selected slice lifts up.
- The lock screen uses the spinning coin as its logo.
- All of it follows the existing **Matikan animasi** switch in the menu: with animations off, nothing moves or tilts.

### Calculation fixes
- **"Saldo awal" (opening balance) is no longer counted as income** in reports, the savings rate, the health score, the Home "Masuk" figure, monthly charts and the weekly/monthly report. Before, recording Rp10m of existing money as an opening balance made that month look like a 90% savings rate. It is now shown as its own note; search-result totals still include it.
- **Spending pace no longer multiplies one-off big purchases.** The end-of-cycle projection used to be "spent so far ÷ share of the month elapsed", so paying rent on day 3 projected ten rents and raised a false **Boros** status. Transactions at or above your "unusual transaction" threshold are now counted once, and only ordinary spending is extrapolated.
- **Health score mid-cycle**: the savings-rate part used income and expenses so far, which looks far too good right after payday. For the running cycle it now uses the projected end-of-cycle income and expenses (once there are 14+ days of history). The "obligations in 30 days" part now also counts debts you owe that fall due, not only bills.
- **Yearly projection with a payday cycle**: the rest of the current month was taken from the pay cycle (for example up to the 24th of next month) and then the whole next calendar month was added on top, counting up to a month twice (or skipping a few days). It now uses the rest of the calendar month.
- **Goal "per month" amount**: months left were counted from month names, so 1 Nov → 31 Dec was "1 month" and the required monthly deposit showed double. It is now based on the number of days. The same figure feeds "safe to spend".
- **Busiest weekday**: future-dated transactions were added to the total but not to the number of days, inflating that weekday's average.

### Tests
- `tests/V502Test.java`: 22 checks for the fixes above (run by `tests/run_logic_tests.sh`).
- `tests/run_ui_smoke.sh` (new): opens every tab, sub-tab and main sheet on the JVM with Robolectric, checks that the **+** button sits over its gap at three screen sizes, renders all three card styles, in light and dark themes, with and without animations and with empty data, then measures, lays out and draws the whole view tree. It catches crashes without a phone; it does not judge how the screens look. Needs JDK 8 and Maven; the libraries are downloaded once to `tests/ui/lib` (not committed).

## 5.0.1 (small update)
- New launcher icon from the "Digital Wallet v5.0 · Keep Your Money" logo (adaptive icon for Android 8+, rounded icon for older versions). Source image and generator: `art/logo.jpg`, `art/make_icons.py`.
- Version 5.0.1, version code **8**: install `Dompet_Ivan_v5.0.1.apk` over 5.0 (or older) with **Update**. No database or feature changes.

## Installing the update (3.x / 4.0 → 5.0)

1. In the old app, open the `•••` menu → **Cadangkan data (JSON)** (Back up data). Keep a copy somewhere off the phone as well.
2. Open `Dompet_Ivan_v5.0.apk` and choose **Update**. **Do not uninstall the old app**, because that also deletes its local data.
3. The package is still `id.ivan.dompet` and the signing certificate is the same as v1–4.0 (SHA-256 `4d:b3:85:79…7f:6d:8e`). The version code goes up to **7**. The database is migrated automatically to **schema 6** (from 4.0: goal-account link, envelope rollover flag, and a suggestion inbox table; from 3.x: also the bill-cycle column and the trash table). All existing data stays intact; goals stay unlinked, envelopes don't roll over, bills keep their cycle, and months stay calendar months until you change them.
4. On first launch, a summary of the new features is shown.

## What's new in 5.0

### 1. Smarter money rules
- **Month starts on your payday** (`•••` menu → **Awal bulan keuangan**): choose any day from 1 to 28. Reports, limits, envelopes, the no-spend challenge, the calendar, "safe to spend", and the end-of-month forecast all follow your pay cycle. A cycle is named after the month that holds most of its days: starting on the 25th, "November" = 25 Oct – 24 Nov. The default (day 1) keeps normal calendar months, so nothing changes unless you set it.
- **Safe to spend today** (new card at the top of Home): the highest steady daily spending that keeps your available balance above a minimum buffer on every day until the end of the cycle. It accounts for scheduled bills, installments, debts and detected recurring payments, counts scheduled income only from the day it arrives (salary on the 25th can't be spent on the 10th), sets aside the monthly amount your dated savings goals need, and never exceeds what's left of your monthly limit after scheduled bills. Tap it for the full breakdown and to change the buffer (default Rp100k). It also replaces the automatic daily allowance in the Control tab and in evening notifications.
- **Personal spending path**: the "ideal" line in the spending-pace chart (and the Safe / Caution / Overspending status) is now built from the median shape of your last 6 cycles, instead of a straight line. If rent and groceries always land early in the month, the app no longer says you're overspending on day 3. Needs at least 3 cycles of data; can be switched back to a straight line.
- **Goals linked to an account**: a savings goal can use a real account (for example "Tabungan BCA"). Its progress is that account's balance, the balance no longer counts as free money, and deposits/withdrawals are recorded as transfers.
- **Financial independence multiple is adjustable** (`•••` → **Asumsi proyeksi**), default now **30×** annual spending (≈3.3% withdrawal per year). The old 25× comes from the 4% rule, which is based on US market data; with Indonesia's higher inflation, 30–33× is safer.
- **Envelope rollover**: each envelope can carry its positive leftover into the next cycle (overspending does not become "envelope debt").

### 2. Less typing
- **Suggestions from notifications** (`•••` → **Saran dari notifikasi**): after you grant Android's "Notification access", payment notifications from the banking/e-wallet apps you tick (GoPay, OVO, DANA, ShopeePay, LinkAja, BCA, BRImo, Livin', BNI, Jago, SeaBank, Jenius, and more) become suggestions in an inbox. Nothing is recorded until you confirm it in the transaction form (category is guessed from your history). OTP codes, promos, failed payments and bill reminders are ignored. Other apps that send money notifications are listed as "detected" so you can enable them. Text is processed on the phone only; the app still has no internet permission, and the original text is deleted once a suggestion is handled. There's a **test box** to paste a notification and see how it's read.
- **Home-screen widget** ("Dompet Ivan"): available balance, today's safe-to-spend amount, and your 3 most-used templates. Tapping a template records it for today straight away, with an **Undo** notification. Amounts are hidden on the widget when a PIN is set, unless you allow them.
- **Import bank statements (CSV)** (`•••` → **Impor mutasi (CSV)**): reads common formats: amount with DB/CR (e.g. BCA, including dates without a year), separate debit and credit columns, signed amounts (e-wallet exports), and Dompet's own CSV export. A preview shows totals, flags likely duplicates (same date, type and amount; skipped by default), lets you include/exclude rows and change categories, and imports into the account you pick. Transfers between accounts are skipped.
- **Automatic backup** (`•••` → **Cadangan otomatis**): daily, weekly or monthly JSON backups to a folder you choose, keeping the newest 3/5/10/20 files. Optionally **password-protected** (AES-256-GCM, key from PBKDF2). Restoring a protected file asks for the password.

### 3. New insights (Insights tab)
- **Personal inflation**: compares what you used to pay and what you pay now for things you buy often (same category + note, at least 4 purchases over at least 4 months, median prices so the odd double purchase doesn't count), e.g. "Kopi susu: Rp18,000 → Rp23,000 (+28%)". A spending-weighted yearly index is compared with your inflation assumption (not official BPS data, since the app is offline).
- **Subscription audit**: bills of type "Langganan" plus recurring payments that look like subscriptions (Netflix, Spotify, iCloud, YouTube, Canva, gym, and so on), with the yearly total. Every 90 days it asks "still using it?" (once-a-month reminder, can be turned off). Marking one as stopped removes the bill and shows how much you save per year.
- **Weekly & monthly report ("Dompet Wrapped")**: a badge (e.g. "Penabung andal" / Great saver, "Makin hemat" / Spending less), biggest categories, and fun facts (most frequent purchase, priciest weekday, no-spend days, biggest expense, change vs. the previous period). Can be saved as an image, by default without amounts. The weekly summary and monthly report notifications now open the report, and Home shows "last month's report is ready" during the first 3 days of a cycle.

### 4. Fixes to existing formulas
- The automatic daily allowance (Control tab and evening notification) was "remaining monthly limit ÷ remaining days" and ignored bills still due this month. It now uses the safe-to-spend amount above.
- The spending-pace status called normal early-month spending (rent, groceries) "overspending" because the ideal line was straight. With 3+ cycles of data it now follows your own pattern.
- The financial independence number used a fixed 25×; it's now adjustable with a 30× default.

## Features from 4.0 (still included)

### 1. Financial reset (`•••` menu → Danger zone → **Reset keuangan**)
All money goes back to zero and the app returns to a fresh-install state: Home, **Insights, Projection, Control, and Plan are all empty**. Transactions, accounts, custom categories, templates, envelope budgets, bills, savings goals and their allocations, debts and receivables, wishlist, trash, control limits, projection assumptions, saved simulations, and notification alert history are all deleted. The default categories and the "Dompet utama" (Main wallet) account are recreated. Kept: theme, animation setting, PIN and fingerprint, and nickname.

Layered safeguards against an accidental reset:
1. It sits in the red **Danger zone** at the very bottom of the menu.
2. A summary screen shows **exactly what will be deleted** (number of transactions, balance, accounts, bills, and so on), the date of the last backup, and a **Cadangkan dulu** (Back up first) button.
3. If a PIN is set, **the PIN must be entered** (3 wrong attempts cancel the reset).
4. You must **type `RESET`**, and the button only becomes active after a **5-second countdown**.
5. Before deleting anything, the app saves an **automatic snapshot** to its internal storage. For **7 days**, the `•••` menu shows **Batalkan reset terakhir** (Undo last reset), which restores everything. If the snapshot can't be written, the reset doesn't run. A second reset while the data is still empty does not overwrite the first snapshot.

Options: **keep the list of accounts, categories and templates** (balances still go to zero) and, when using a currency other than rupiah, **keep that currency**.

### 2. Currency switching (`•••` menu → **Mata uang**)
- 18 currencies: IDR, USD, EUR, SGD, MYR, JPY, GBP, AUD, SAR, CNY, KRW, THB, PHP, INR, HKD, AED, VND, BND.
- Amounts are formatted for the selected currency, including **cents/decimals** (for example `$1.250,50`). Separators keep the Indonesian style: dot = thousands, comma = decimal. On the keypad, the `000` key becomes `,` for currencies with cents.
- When switching, choose one of:
  - **Konversi dengan kurs** (Convert at a rate): type your own exchange rate (for example `1 USD = 16.300 IDR`) and every amount is converted: transactions, balances, envelope budgets, bills, goals, debts, wishlist, templates, trash, control limits, and saved simulations. A before/after balance preview is shown.
  - **Hanya ganti simbol** (Change symbol only): the numbers stay the same; only the symbol changes.
- Exchange rates are **not** fetched from the internet (the app still has no internet permission). The number pre-filled in the rate field is only a built-in estimate.
- Automatic thresholds (small leaks, unusually large transactions, quick-add amounts, suggested limits) scale with the currency.
- PDFs, CSVs (column "Jumlah (USD)"), and JSON backups record the currency. Restoring a backup also restores its currency (older backups = rupiah).

### 3. Three additional features
1. **Transaction trash** (`•••` menu → **Tempat sampah**): deleted transactions are kept for **30 days** and can be **restored** with their original date (categories that were deleted are recreated, and archived accounts are reopened). Items can also be deleted permanently one by one, or the whole trash can be emptied. The **Urungkan** (Undo) button after deleting now brings back the same transaction.
2. **Flexible recurring bills** (Plan → Bills): cycles can be **weekly, every 2 weeks, monthly, every 3 months, every 6 months, or yearly** (vehicle tax, insurance, annual subscriptions). The due date advances by the chosen cycle (a bill due on the 31st or on 29 February doesn't drift permanently). Forecasts, the 30-day cash flow, "next 30 days", the installment ratio, and the PDF all use the cycle: a yearly bill lands in the month it's due, and a weekly bill can appear several times.
3. **Fingerprint unlock** (`•••` menu → PIN → **Buka dengan sidik jari**): a shortcut for the PIN on the lock screen (requires a PIN and a fingerprint enrolled in Android). The PIN can still be used at any time.

### 4. Bug and security fixes
- **Wait time after wrong PINs**: 5 wrong attempts = 30-second wait, doubling up to a maximum of 15 minutes (persists even if the app is closed). Previously the PIN could be guessed without limit.
- After **Tandai dibayar** (Mark as paid) on a bill, the spending-control alert now checks that payment transaction itself. Previously it could check a different transaction if one was dated in the future.
- After **Pulihkan dari cadangan** (Restore from backup), category icons and on-screen state (such as simulation scenarios) no longer use stale data left in memory.
- Privacy mode now masks amounts in insight/projection text without also swallowing the comma that follows, and works with every currency symbol.
- Searching by amount works correctly for currencies with cents.

## Features from 3.5 (still included): **Proyeksi** tab (Forecast · Simulation · Tools)

The bottom navigation has 5 tabs plus the add button: Home, Insights, **＋**, **Projection**, Control, Plan.

### 1. Forecasts from your data (Daily · Monthly · Yearly)

A **forecast confidence** card (Low/Medium/High) is always shown at the top, with the number of days of data, months of history, and how far off the model has been. Tap it for an explanation of the method and its limits.

**Daily**
- Expected spending for tomorrow and the next 7 days, and today's spending compared with a "typical day" (per weekday).
- **Available balance projection** for 14/30/60/90 days with an 80% uncertainty band. If the balance is predicted to go negative, a warning shows the date and how much to set aside.
- A 14-day spending forecast chart (weekday pattern + scheduled bills).
- **Scheduled cash flow for 30 days**: bills, installments (stop automatically when paid off), debts coming due, and **automatically detected recurring transactions** (for example salary on the 25th, rent on the 3rd). Items that are already due but not yet recorded are flagged.

**Monthly**
- **End-of-month forecast**: spending (with a range), income, and money left over, compared with the monthly limit and the 3-month average, plus a **daily allowance that keeps this month out of deficit**.
- **Per-category forecast** against envelope budgets, including the expected **date each envelope runs out**.
- **3/6/12-month forecast** (transparent bars = forecast), a table with ranges, and automatic notes such as "Motorbike installment paid off Dec 2026 → spending drops Rp900.000/month".
- **Model accuracy** from backtesting: how far the forecast missed in previous months.

**Yearly**
- Projection for the current year (actuals + forecast for the remaining months), savings rate, and comparison with last year.
- Balance projection for 3/5/10/20 years using adjustable assumptions for income growth, inflation, and investment return (`•••` menu → **Asumsi proyeksi**).
- **Financial independence number** (25× annual spending) and the estimated year it's reached.

### 2. "What if" simulation (Daily · Monthly · Yearly)
- Duration of 30–365 days, 6–60 months, 3–20 years, or a custom value (max. 730 days / 600 months / 60 years).
- Base figures (starting balance, income, spending per period) are pre-filled from the forecast and can be edited. When the period unit changes, amounts are converted automatically.
- **Sliders** for income (−50% to +100%) and spending (−50% to +50%); results and charts update live while sliding.
- **Per-category cuts** (−10/25/50%) based on the 3-month average.
- **One-off events** (max. 5): buying a motorbike, holiday bonus, bonus, wedding costs, and so on, on a specific day/month/year.
- Assumptions for income growth, inflation, and investment return (applied to positive balances only).
- Results: ending balance, difference vs. "no change", net savings, **real value after inflation**, a warning showing when the balance goes negative and by how much, scenario vs. baseline chart, per-period table, and **CSV export**.
- **Saved scenarios** (max. 5): reload, delete, or **compare several scenarios** as dashed lines on the same chart.

### 3. Planning tools
1. **Savings goal**: when it will be reached and the monthly deposit needed for a deadline, compared with your monthly surplus. Can be filled from an existing goal and saved straight to the Plan tab.
2. **Installments & credit**: flat-rate or effective (annuity) installments, total interest, the **equivalent effective rate** for flat interest (e.g. flat 10%/yr over 24 months ≈ 18% effective), the **installment-to-income ratio** (including existing installments; common guideline ≤30%), money left after installments, and a "save first" alternative. Can be turned directly into an installment bill.
3. **Cut a habit**: the impact of cutting back a habit (pre-filled from frequent notes, e.g. "iced milk coffee 2.3×/week") per week/month/year, and its value if saved for 1–20 years.
4. **Emergency fund & stress test**: how many months you could last if income stopped (all spending vs. essentials only, with selectable essential categories), a sudden-expense test, targets of 3/6/9/12× essential spending, and how long it takes to build.
5. **Regular investing & financial independence**: future value with deposits that rise each year, investment returns, purchasing power after inflation, and the estimated time to reach the financial independence number.

### 4. Other integrations
- **Home**: an "End-of-month forecast" card (spending, money left over, and the lowest balance in the next 30 days). Tap to open Projection.
- **Predictive notifications** (Control → Notifications, can be turned off), at 09:00: balance predicted to go negative within ≤10 days (at most once a week), and an envelope predicted to run out within ≤7 days (once per envelope per month).
- **PDF**: reports whose period includes today now contain a **Forecast & projection** section (KPIs, chart and table for the current month + 6 months, warnings, and accuracy).

### How the model works (short version)
- **Daily**: average regular spending per weekday over the last 90 days. Large transactions (≥3× the median, at least Rp250k) are treated as irregular and spread evenly across days. Scheduled cash flow is added on top.
- **Recurring transactions**: groups of type + category + note (income without a note is grouped by category alone) that appear in ≥3 months, were active in ≥2 of the last 3 months, occur about once a month, and have a stable amount (±35%). Payments made through the Bills feature are not counted twice.
- **Monthly**: exponential smoothing over complete months of history, with spike months trimmed to the median ± 3 MAD (the excess is spread as an irregular allowance), a damped Theil–Sen trend, adjustments for installments about to be paid off or new bills, and an 80% range from backtest errors.
- Transfers between accounts and the "Saldo awal" (Opening balance) category are not counted as cash flow.

## Features from 3.0 (still included)

#### 1. Insights & reports (Insights tab)

- Period: per month (follows the month picker), 3, 6, or 12 months, or a custom date range.
- KPIs: income, spending (with ▲▼ vs. the previous period of the same length), net flow, savings rate, daily average, and number of no-spend days.
- **Financial health score 0–100** from five components: savings rate, spending control, emergency fund, bill burden, and recording consistency. Tap the card to see the breakdown.
- **Automatic insights** sorted from most to least serious. Examples: deficit, spending pace, over-budget envelopes, categories rising sharply, one category dominating, the most expensive weekday, frequently repeated notes ("coffee appears 12×"), small leaks (<Rp50k), an emergency fund below one month, bills exceeding the balance, and incomplete records.
- Interactive charts (touch/drag to see values): income vs. spending trend for 6/12 months, spending/income composition donut, daily spending with a limit line, a heat-map calendar (tap a date to see its transactions), and the weekday pattern.
- Category changes (biggest increases/decreases), largest expenses, and most frequent notes.
- **Multi-page A4 PDF export**: cover, KPIs, score, insights, trend chart, donut, daily chart, category and income-source tables, weekday pattern, control & envelopes, balance per account, bills, goals, debts and receivables, largest transactions, score breakdown, and the full transaction list. Once saved, the file can be **opened** or **shared** right away. CSV export is also available.

#### 2. New interactive, animated UI

- Light/dark theme (follows the system or chosen manually), a gradient balance card with a count-up animation and a 30-day sparkline, and bottom navigation with a **+** button in the middle.
- Forms as *bottom sheets* that slide up, press and subtle haptic effects on buttons, staggered card entrances, sliding transitions between tabs, and charts that grow in when shown.
- **Calculator keypad** in the transaction form: type `25000+12000` or `15000×3`, with quick buttons +5k…+100k.
- Categories shown as emoji chips, quick date choices (Today/Yesterday), and note suggestions from the category's history.
- Transactions grouped by day with daily totals. Long-press a transaction to duplicate it, turn it into a template, or delete it. Every deletion can be **undone**.
- Animations can be turned off from the menu.

#### 3. Spending control & overspending reminders (Control tab)

- **Monthly limit** with a gauge, a status (Safe / Caution / Overspending / Over the limit), an end-of-month projection, and a safe daily allowance. A suggested limit based on your average spending is available.
- **Weekly limit** and **daily limit**. If the daily limit is left empty, it's calculated automatically from the remaining monthly limit divided by the remaining days.
- **Spending pace chart** comparing actual cumulative spending with the ideal path, the limit, and the projection.
- **Envelope budget per category**, sorted from fullest, and can be copied from last month.
- **Frugal mode**: alerts appear earlier (50/75/90/100%) and when 80% of the daily allowance is used.
- **No-spend challenge**: a target number of no-spend days per month.
- **Notifications** (each can be turned on or off):
  - Immediately when recording: envelope 50/80/100%, monthly limit, spending pace too high, daily/weekly limit exceeded, and unusually large transactions (≥3× the 90-day median or ≥ a threshold you set).
  - Evening (time configurable, default 20:00): today's summary vs. the allowance, a reminder to record (optional), a spending-pace warning, and a weekly summary every Sunday.
  - Morning (09:00): bills and debts due within ≤3 days, wishlist items whose cooling-off period has ended, backup reminders, and a monthly report on the 1st.
  - Each alert is sent once per event so it doesn't become spam. There's also a **Kirim notifikasi uji** (Send test notification) button.

#### 4. Additional features

1. **Multiple accounts & transfers**: cash, bank, e-wallet, and savings, each with its own balance. Transfers between accounts are not counted as income or spending.
2. **Debts & receivables**: record who, how much, and the due date; pay in instalments, with the option to record the transaction at the same time.
3. **Anti-impulse wishlist**: items you want are "cooled off" for 2/7/14/30 days. After the cooling-off period, choose to buy or cancel. The total of cancelled purchases is shown as money saved.
4. **Full category management**: rename (all transactions, envelopes, and templates are updated), change the icon, or delete by moving its transactions to another category.
5. **Goals with deadlines**: shows the monthly deposit needed, an emergency-fund suggestion of 3× spending, and a celebration when a goal is reached.
6. **PIN lock** (4–6 digits, hashed with a salt), required when the app opens or when returning after 30 seconds.
7. **Backup reminder** every 14 days and a "last backed up" label.
8. **Advanced search**: by keyword, type (including transfers), category, account, and date range. Results can be exported to CSV.
9. **Bug fixes**: bills due on the 31st no longer permanently drift to the 28th after February, and the balance formula is now safe for transfers.

## Backups and reports

- JSON backups use **schema 7** (5.1: account currency and card style, the account that owns each budget/bill/goal/debt/wish, and the received amount of cross-currency transfers) and include transactions (with accounts), accounts, categories + icons, templates, budgets (+ rollover), bills (+ cycle), goals + deadlines (+ linked account), allocations, debts and receivables, wishlist, trash, the suggestion inbox, and settings (including currency, pay-cycle start day, safe-to-spend buffer, projection assumptions, and simulation scenarios). Device-only preferences (notification-reader apps, widget, auto-backup folder and password) are not included.
- Backups with schema 1–5 (Dompet 1.x–4.0) can still be restored, including password-protected automatic backups. Restoring **replaces** all data on the phone.
- PDF, CSV, and JSON files always contain the real amounts, even when privacy mode is on.

## Testing and limitations (please read)

Verified:

- The 5.0 APK was compiled, dexed, aligned, and signed (v1/v2/v3 schemes). Its SHA-256 certificate `4d:b3:85:79…7f:6d:8e` is **the same** as releases 3.5 and 4.0, so it installs as an update.
- `python3 tests/check_schema.py`: migrations from v1, v2, v2.5, and 3.x (schema 4) to **schema 7** (data, balances, categories, main account and its currency, goals, and templates stay intact; existing bills stay monthly; existing plans belong to the main account), adopting a 5.0 database, a fresh install, balances with same- and cross-currency transfers, **every SQL query in the source code** against schema 7, and checks that **reset and currency conversion cover every table and amount column** and that every table is included in backups.
- `bash tests/run_logic_tests.sh`: all earlier suites still pass (980+ logic, 12,000+ forecast & simulation, 150,000+ 4.0 checks), **plus 129,000+ new 5.0 checks** (`tests/V5Test.java`): the pay cycle for every start day 1–28 over three years, cycle-aware end-of-month forecast, safe-to-spend (bills, income timing, buffer, goals, monthly limit, and 2,000 randomized runs proving the balance never drops below the buffer), the personal pace curve, notification parsing (real-world style texts, ignored OTP/promo/failed messages, amount formats, 3,000 random texts), CSV import (BCA, Mandiri/BRI, e-wallet, Dompet's own export, date formats, 1,000 random files), backup encryption (wrong password rejected, Base64 matches the JDK), personal inflation, subscription detection, and weekly/monthly reports. The 4.0 checks are (`tests/V4Test.java`): formatting/parsing/calculator for 18 currencies (including cents, decimal comma, and symbols with a space), round-trip rate conversion, extreme values, scaled thresholds, privacy masking, conversion of simulation scenarios, bill cycles (weekly through yearly, 31 Jan → 30 Apr → 31 Jul, 29 Feb), monthly burden, scheduling and monthly forecasts with yearly/weekly/quarterly bills, and 300 randomized tests.

**Not** yet verified:

- **5.0 has not been tested on a phone or emulator.** The build environment has no emulator, and Android tests (Robolectric) couldn't be downloaded because Google's repository was blocked. All new logic is covered by the JVM tests above; the new screens, the widget, the notification reader, and folder backups follow the existing code patterns and were reviewed manually, but layout bugs or crashes are still possible. The widget and the notification reader in particular depend on the phone and launcher.
- **Notification formats differ between banks and change over time.** The reader was built from typical Indonesian notification wording, not from real notifications from your phone, so some apps may be missed or read incorrectly. Use the test box in the settings and tell me which texts aren't recognized. Nothing is ever recorded without your confirmation.
- **CSV exports also differ per bank.** If a file is rejected, the header row usually needs a "Tanggal" column and either "Jumlah" or "Debit"/"Kredit".
- **Automatic backup** needs a folder whose storage provider supports folder selection (phone storage always works; some cloud apps don't offer it). The backup password is stored on the phone so backups can run unattended; a forgotten password cannot be recovered.
- **Personal inflation** reads any change in price for the same note as inflation, including a different portion size or brand.
- 4.0 was tested on your phone without problems; that doesn't cover the 5.0 changes. **Back up your data before updating**, and report any screen that misbehaves.
- **Fingerprint unlock** uses `FingerprintManager` (API 23). On newer Android versions this API is deprecated but still works on most phones; on phones with face unlock only, the option doesn't appear. If the sensor doesn't respond, the PIN still works.
- **Exchange rates** are not automatic. Conversion uses the rate you type; each amount is rounded to the smallest unit (cent/rupiah), so converting back and forth can differ by a few rupiah per transaction.
- **The reset-undo snapshot** is kept in the app's internal storage for 7 days. If the app's data is cleared from Android Settings, the snapshot is lost too; only a JSON backup is safe.
- The APK is built with Android build tools from the Ubuntu repositories (aapt2, dx, apksigner) and compiled against API 23. Newer Android APIs (notification channels) are called through reflection.
- Scheduled notifications use inexact alarms, so they can be late by minutes to hours, especially on Samsung phones with battery saving. Set Battery → **Unrestricted** for Dompet Ivan.
- Forecasts need data: with <30 days of records or <2 complete months of history, confidence is **Low**. The 80% range is not a guarantee; investment returns in the simulation and tools are assumptions, not promises. Insights and the health score are aids, not professional financial advice.
- A forgotten PIN can't be recovered (there's no server). The only way is to clear the app's data and restore from a backup.
- Privacy mode only masks the display; it is not encryption.

## Code structure

| File | Contents |
|---|---|
| `Schema.java` | Migration SQL v1→v5, default categories & icons |
| `Db.java` | SQLite access: transactions, **trash**, accounts, categories, budgets, bills, goals, debts, wishlist, settings, **reset & currency conversion** |
| `Model.java`, `Fmt.java`, `Analytics.java` | Pure Java logic (tested on the JVM): currency, formatting, calculator, dates, **pay cycles**, bill cycles, reports, insights, score, **personal pace curve** |
| `Forecast.java`, `Simulator.java` | Pure forecast, **safe-to-spend**, and simulation/tool logic (tested in `tests/ForecastTest.java`, `tests/V4Test.java`, `tests/V5Test.java`) |
| `DataTools.java` | Currency, trash, financial reset + undo (4.0); pay-cycle setting, suggestion inbox, notification-reader settings, CSV import preview, auto-backup and widget settings (5.0) |
| `Fingerprint.java` | Fingerprint unlock (4.0) |
| `NotifParser.java`, `NotifReader.java` | **5.0**: reading bank/e-wallet notifications into suggestions (pure parser + Android listener) |
| `CsvImport.java` | **5.0**: bank-statement CSV parser (pure Java) |
| `Crypto.java`, `AutoBackup.java` | **5.0**: password encryption (pure Java) and scheduled folder backups |
| `SaldoWidget.java` | **5.0**: home-screen widget with one-tap recording |
| `Review.java`, `Wrapped.java` | **5.0**: personal inflation, subscription audit, weekly/monthly report (pure logic + screens) |
| `Projection.java` | Projection tab: Forecast, Simulation, Tools, home card |
| `Control.java`, `Notifier.java`, `ReminderReceiver.java` | Control & notification rules, morning/evening alarms |
| `Ui.java`, `Charts.java` | Theme, components, bottom sheets, animation, custom charts |
| `MainActivity.java` | App shell, navigation, PIN & fingerprint, menu, file export/import |
| `Home.java`, `Insights.java`, `ControlScreen.java`, `Plan.java`, `Forms.java` | Screens and forms |
| `PdfReport.java`, `Backup.java` | PDF reports, JSON backup, CSV |

## Rebuilding

`dompet-release.keystore` and `signing-password.txt` are **not** in this repository (on purpose, see `.gitignore`). Keep both files from your project archive somewhere safe: **the same key must be used for every future update**; if it's lost, updates can't be installed without uninstalling the old app. Put both files in this folder before building.

On Ubuntu/Debian:

```bash
sudo apt install openjdk-17-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 zip
KEY_PASSWORD="$(cat signing-password.txt)" bash build.sh
python3 tests/check_schema.py
bash tests/run_logic_tests.sh
```

The output is `Dompet_Ivan_v5.1.0.apk`. With the official Android SDK, set `ANDROID_JAR=/path/sdk/platforms/android-35/android.jar` (the code stays compatible with API 23). For the next update, increase `versionCode` in `AndroidManifest.xml`, `build.sh`, and `MainActivity.VERSION_CODE`.

Coding rules: **don't use lambdas or method references**, because `dx` doesn't desugar them. Don't call APIs above level 23 directly; use `Build.VERSION.SDK_INT` checks and reflection.
