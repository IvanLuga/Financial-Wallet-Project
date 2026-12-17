# Dompet Ivan 5.1.0: per-account books and currencies

## Intent

The owner keeps money in two banks with different currencies: Bank of China in yuan (CNY) and Bank Mandiri in rupiah (IDR).
Today the app has a single global currency, so every new account is created in yuan. The owner wants each account to have
its own currency, and also its own separate set of books. Two accounts in the same currency must not be mixed either.

## Decisions from the interview

| Topic | Decision |
|---|---|
| Existing Mandiri data | None yet. No conversion of old transactions is needed. |
| Reporting | One book per account. Every report, chart, projection and limit shows one account at a time. |
| Combined view | Only a single "Total wealth" figure in the accounts list, converted to the main currency (yuan). It is informational only. |
| Plans | Budgets, bills, the spending limit (Control), savings goals, templates, debts and wishlist belong to one account. They switch together with it. |
| Old plan data | On first launch after the update, the app asks once which account owns the existing plans. |
| Exchange rate | Entered by hand. The app stays offline and gets no INTERNET permission. |
| Extra features | (1) 3D card per account, (2) cross-currency transfers and remittances, (3) speed optimisation. |

## Goals

- An account has a currency, chosen when the account is created. It can be changed later; if the account already has
  transactions, the change converts them at a rate the owner confirms.
- An app-wide "active book" (account). Home, Analysis, Plan, Projection and Control all read only that account.
  Amounts are formatted in that account's currency.
- Transfers between books:
  - Same currency: one amount.
  - Different currencies: a sent amount and a received amount, plus an optional fee.
- Total wealth: the sum of all account balances, each converted with the manual rate to the main currency.

## Non-goals

- Live exchange rates and any network access.
- A combined report across accounts, even within one currency.
- Automatically assigning bank notifications to accounts (not chosen).

## Anti-goals

- Rupiah and yuan amounts added together anywhere except the labelled "Total wealth" estimate.
- Any existing data lost or silently re-valued by the upgrade.
- Breaking restore of older backups (schema 6 and below).

## Approaches considered

1. **Scope at the data layer (chosen).** `Db` holds the active book id. Every transaction and plan query filters by it,
   and `Fmt.cur` is set to the book's currency. Book-scoped settings are stored under a per-book key.
   The analytics, forecast and projection code (about 5,000 lines) stays unchanged, because it already works on "the
   transactions it is given".
2. **Pass the account through every analytics function.** This would touch nearly every file, and a missed call site
   would silently mix books. Rejected.
3. **One SQLite file per account.** Cross-book transfers could not be committed atomically, and backup, restore and
   reset would multiply. Rejected.

## Design

### Data (DB_VERSION 7, BACKUP_SCHEMA 7)

- `accounts`:
  - New column `currency TEXT NOT NULL DEFAULT ''`. An empty value means the main currency.
  - New column `card INTEGER NOT NULL DEFAULT 0`, the card style.
- `tx` and `trash`: new column `to_amount INTEGER NOT NULL DEFAULT 0`. This is the amount received in the destination
  currency. 0 means "same as `amount`".
- `budgets`: rebuilt with `book` in the primary key `(book, period, category)`.
- `bills`, `goals`, `debts`, `wishes`: new column `book INTEGER NOT NULL DEFAULT 0`. 0 means not yet assigned.
  `goals.account` keeps its existing meaning (the linked savings account).
- `templates.account` already exists and is used as the book.
- Book-scoped settings (`limit_*`, `unusual_min`, `safe_buffer`, `nospend_target`, `fi_multiple`, `hemat`,
  `pace_personal`, `sim_*`) are read and written as `b<id>.<key>`. Unprefixed legacy values are moved to the owning
  book during the first-launch assignment.
- New global settings:
  - `book`: the active account.
  - `rate_<CODE>`: the value of 1 unit of CODE in the main currency.
- Indexes on `tx(account, date)` and `tx(to_account)`.

### Book balance

The balance of a book is:

- income
- minus expenses
- minus transfers out (`amount`)
- plus transfers in (`to_amount`, or `amount` when `to_amount` is 0)

`Db.total()` returns this value for the active book. Income and expense analytics already ignore transfers.

### Upgrade flow

- One account only: everything is assigned to it silently.
- More than one account and unassigned plan data: a one-time sheet asks "Data rencana lama milik akun mana?" and assigns
  the data to the chosen account.
- Restoring a schema-6 backup takes the same path.

### UI

- **Home 3D card carousel.** The hero becomes a horizontal pager with one BankCard per active account. Each card has its
  own style, its name, a currency badge (flag and code) and its balance. Swiping or snapping to a card switches the
  active book, with a short flip-in animation.
  - Two new card styles are added (five in total), so accounts can be told apart at a glance.
  - Long-pressing a card picks its style; the choice is stored in `accounts.card`.
- **Header book chip.** It shows the active account's icon, name and currency code on every tab. Tapping it opens the
  account picker.
- **Account form.** It gains a currency picker (flag list). On an existing account with transactions, it offers a
  "convert" flow that reuses the existing currency-change dialog, scoped to that book.
- **Accounts sheet.**
  - Each account is listed in its own currency.
  - The "Total wealth ≈ ¥…" line is shown at the top.
  - A "Kurs" row lists the manual rates and lets the owner edit them.
- **Settings "Mata uang".** It becomes two entries: the active account's currency, and the main currency used for the
  total.

### Feature: cross-currency transfers

- When the two accounts differ in currency, the transfer form shows:
  - "Dikirim" in the source currency.
  - "Diterima" in the destination currency, prefilled from the manual rate.
  - "Biaya" (optional), recorded as a separate expense with category "Biaya transfer" in the source book.
- After saving, the app shows the effective rate and the loss against the manual rate (spread plus fee). It also offers
  to update the manual rate to the effective one.
- A "Riwayat kiriman" list (in the accounts sheet) shows past cross-currency transfers with their effective rate, fee
  and total cost.

### Feature: speed

- `Db.accounts()` caches its result, keyed on SQLite `total_changes()`. Any write through the connection invalidates
  the cache.
  - Today `accountName()` re-aggregates every transaction on each call, and is called once per row in transaction lists.
- The new composite indexes serve the per-book date-range queries.

### Background jobs and widget

- The evening check and the morning report loop over books that have a limit set, and name the account in the
  notification.
- The widget shows the active book (balance in its currency).
- The notification inbox stays global. A confirmed suggestion is recorded into the active book.

## Constraints

- No Gradle, no libraries, Java 8 source, no lambdas, API 23 or later.
- The signing key is kept out of git.
- Everything pushed to GitHub is in English (UI strings stay Indonesian).

## Verification

- Logic tests:
  - Book balance with cross-currency transfers.
  - Scoped settings keys.
  - Migration of plan data.
  - Total wealth conversion.
- Schema check updated for V7.
- Robolectric smoke test:
  - Two accounts (CNY and IDR).
  - Swiping the card carousel switches the book.
  - Every tab renders in each book.
  - A cross-currency transfer form is saved.

## Left to the builder

- Exact card colours for the two new styles.
- Copy text.
- Animation timings.
