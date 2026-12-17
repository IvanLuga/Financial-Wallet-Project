# Financial-Wallet-Project
Create a Digital Wallet for my personal needs. But i think it's okay to share it. Just for fun and experimental

## Dompet Ivan v5.1

A personal wallet app for Android ("Dompet" means "wallet" in Indonesian). It works fully offline: no account, no ads, no internet permission. The app's interface is in Indonesian.

- Ready-to-install APK: [`releases/Dompet_Ivan_v5.1.0.apk`](https://github.com/IvanLuga/Financial-Wallet-Project/raw/main/releases/Dompet_Ivan_v5.1.0.apk) (5.1.0 = one book and one currency per account). It installs as an update over any earlier version (same signing certificate, existing data is kept). Previous versions stay available in [`releases/`](releases/).
- Source code, release notes, build steps, and testing: [`Dompet_Ivan_Project/README.md`](Dompet_Ivan_Project/README.md).

New in 5.1.0:
- Every account is its own book, with its own currency (for example a rupiah account and a yuan account). Reports, budgets, limits and forecasts are kept per account.
- Cross-currency transfers record the amount sent, the amount received and the fee, and show the effective rate. Exchange rates are typed by hand, so the app stays offline.
- A 3D card wallet on Home with one card per account; swipe to switch accounts.
- Faster account balances.

New in 5.0.2: a redesigned interface (3D balance card you can tilt and flip, floating navigation, aurora background, 3D doughnut chart) and fixes to several calculations (opening balance no longer counted as income, fairer spending pace, mid-cycle health score, yearly projection with a payday cycle).

New in 5.0: months that start on your payday, a "safe to spend today" amount that accounts for upcoming bills and goals, a personal spending-pace curve, goals linked to accounts, envelope rollover, transaction suggestions from bank/e-wallet notifications, a home-screen widget with one-tap recording, bank-statement CSV import, password-protected automatic backups, personal inflation, a subscription audit, and weekly/monthly reports.

In 4.0: a financial reset with safeguards, currency switching, a transaction trash bin, weekly-to-yearly bills, and fingerprint unlock.
