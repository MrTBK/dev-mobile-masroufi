# Masroufi technical submission guide

Authors: Aziz Tabakh, Souha Kcherdia
Platform: Android (Java 17, XML Views, Material 3)
SDK Range: minSdk 26, targetSdk 35, compileSdk 35
Package: `com.masroufi.app`

Masroufi is an offline-first personal finance application for Tunisian Dinars (TND). Users manage multiple wallets, record expenses and income, transfer balances between wallets, track budgets with rollover, and fund savings goals. All state persists locally in SQLite without network permissions or an external backend.

## 1. Screen structure

The user interface implements the three screens designed in `maquette-masroufi.pdf` inside a single `AppCompatActivity` (`MainActivity`) backed by dedicated view controllers:

1. Overview (`OverviewController`, `screen_overview.xml`): Displays today's spending, total or per-wallet balance with a visibility toggle, a 6-period spending grid (today, yesterday, this week, last week, this month, last month), daily safe-to-spend pill when a monthly budget is set, live transaction search and filtering, shareable text summary, and a Dashboard tab containing an income-versus-expense progress bar, month-over-month spending trend, and the custom `SpendingRingView` donut chart.
2. Wallets (`WalletsController`, `screen_wallets.xml`): Manages multiple colored wallet cards (Mint Green, Sky Blue, Warm Sand, Soft Slate), wallet creation/editing/deletion (blocking deletion of the last wallet), atomic transfers between wallets, wallet-specific transaction history, and savings goals with direct wallet top-ups.
3. Budget (`BudgetController`, `screen_budget.xml`): Supports month navigation across calendar years, monthly spending limits, unused budget rollover from the previous month, copying budgets from the prior month, and per-category spending limits with green/amber/red thresholds (under 80%, 80% to 99%, and 100% or above).

## 2. Architecture and code organization

`MainActivity` owns one `MasroufiDbHelper` instance and one `SharedPreferences` file (`masroufi_prefs`, storing `hide_balances`). Each screen controller communicates back to `MainActivity` through a `HostCallbacks` interface so screen updates stay synchronized across tabs via `refreshAllScreens()`.

| Layer | Files | Responsibility |
| --- | --- | --- |
| Host | `MainActivity.java` | Screen switching, `OnBackPressedCallback`, settings menu, balance masking state |
| Controllers | `OverviewController.java`, `WalletsController.java`, `BudgetController.java` | View binding, dialogs, user actions, screen refresh |
| UI Helpers | `TransactionListBinder.java`, `SpendingRingView.java` | Shared transaction row rendering and custom `Canvas` donut chart |
| Data | `MasroufiDbHelper.java` | SQLite schema, migrations, atomic transactions, aggregations |
| Models | `Wallet.java`, `Transaction.java`, `CategoryBudget.java`, `MonthlyBudgetSummary.java`, `CategoryStats.java`, `SpendingStats.java`, `SavingsGoal.java` | Immutable data records |
| Utilities | `CurrencyUtils.java`, `DateUtils.java`, `Categories.java`, `BudgetCalculator.java`, `InsightsCalculator.java`, `SummaryFormatter.java` | Pure Java business logic decoupled from Android views |

## 3. Exact money arithmetic (millimes)

In Tunisia, 1 TND equals 1,000 millimes. Storing balances in `double` or `float` introduces binary floating-point rounding drift. Masroufi stores every monetary value as a 64-bit integer `long` in millimes (for example, `1,250.000 TND` is stored as `1250000L`).

`CurrencyUtils.parseTndToMillimes` normalizes dot and comma decimal separators, parses with `BigDecimal`, multiplies by `1000`, rounds `HALF_UP`, and returns `-1L` when input is invalid or negative. `CurrencyUtils.formatTnd` divides by `1000` with `RoundingMode.UNNECESSARY` and formats three decimal places (`#,##0.000 TND`). UI styles inherit `Masroufi.AmountText` with `android:fontFeatureSettings="tnum"` for aligned numeric columns.

## 4. SQLite persistence and integrity

`MasroufiDbHelper` extends `SQLiteOpenHelper` (`masroufi.db`, `DB_VERSION = 2`) with five tables:

1. `wallets`: `id`, `name`, `balance_millimes`, `color_index`, `created_at` (seeded on first run with a `Cash` wallet at `1,250.000 TND`).
2. `transactions`: `id`, `wallet_id` (foreign key referencing `wallets(id)` with `ON DELETE CASCADE`), `type` (`EXPENSE`, `INCOME`, `TRANSFER_IN`, `TRANSFER_OUT`), `amount_millimes`, `category`, `note`, `timestamp_ms`.
3. `monthly_budgets`: `month_key` (primary key, `YYYY-MM`), `limit_millimes`, `rollover_enabled`.
4. `category_budgets`: `id`, `month_key`, `category`, `limit_millimes`, `UNIQUE(month_key, category)`.
5. `savings_goals`: `id`, `title`, `target_millimes`, `saved_millimes`, `created_at` (added via non-destructive migration in `onUpgrade` when `oldVersion < 2`).

Foreign keys are enabled in `onConfigure` (`db.setForeignKeyConstraintsEnabled(true)`). Multi-step mutations (`transferBetweenWallets`, `addTransaction`, `updateTransaction`, `deleteTransaction`, `topUpSavingsGoal`, `copyBudgetsFromPreviousMonth`, `resetAllData`) execute inside `db.beginTransaction()` / `db.setTransactionSuccessful()` blocks so partial writes roll back automatically on failure. Search and filter queries pass `?` selection arguments to `rawQuery` to prevent SQL injection.

## 5. Security and verification

Manifest configuration in `app/src/main/AndroidManifest.xml` disables cloud/ADB backup (`android:allowBackup="false"`), requests no dangerous runtime permissions, and sets `android:exported="true"` only on the launcher activity `.MainActivity`.

Automated unit tests cover the pure Java utility layer in `app/src/test/java/com/masroufi/app/util/`:

1. `CurrencyUtilsTest` (3 tests): dot/comma parsing, invalid input rejection, 3-decimal formatting, and masked output.
2. `DateUtilsTest` (2 tests): year-boundary month shifts, adjacent 24-hour today/yesterday ranges, and remaining days in month.
3. `BudgetCalculatorTest` (2 tests): rollover surplus clamping and capped progress bar vs. uncapped percentage text.
4. `InsightsCalculatorTest` (3 tests): daily safe-to-spend division, month-over-month percentage labels, and income-share ratio.
5. `SummaryFormatterTest` (1 test): shareable report formatting across wallet balances and transaction history.

Build and test commands (verified with Android Studio JBR Java 25.0.4, Gradle 9.3.1, AGP 8.11.1):

```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest testReleaseUnitTest --offline
JAVA_HOME=/opt/android-studio/jbr ./gradlew assembleDebug --offline
```

All 11 unit tests across the 5 suites passed on both Debug and Release variants, and `app/build/outputs/apk/debug/app-debug.apk` built cleanly. Known scope limits: SQLite queries run synchronously on the main thread (suitable for personal-scale records), `MainActivity` locks portrait orientation and light mode (`MODE_NIGHT_NO`), and deleting one transfer entry from wallet history adjusts only that single wallet without deleting the paired transfer entry in the other wallet.
