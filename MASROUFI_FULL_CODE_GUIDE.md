# Masroufi complete code and architecture guide

Masroufi is an offline-first Android personal finance application for Tunisian Dinars (TND). Users manage multiple wallets, record expenses and income, transfer balances between wallets, track monthly and per-category budgets with rollover, and fund savings goals. All data lives locally in an on-device SQLite database (`masroufi.db`) with zero network permissions.

## 1. Tech stack, build config, and manifest

The app uses Java 17, standard Android XML Views, Material Components 3, and the Android SDK's built-in SQLite APIs.

In `app/build.gradle`:
- `namespace 'com.masroufi.app'` and `applicationId "com.masroufi.app"` identify the package.
- `minSdk 26` (Android 8.0), `targetSdk 35`, and `compileSdk 35` define supported Android versions.
- `sourceCompatibility` and `targetCompatibility` are set to `JavaVersion.VERSION_17`.
- Only four dependencies exist: `androidx.appcompat:appcompat:1.7.0`, `com.google.android.material:material:1.12.0`, `androidx.constraintlayout:constraintlayout:2.2.0`, and `junit:junit:4.13.2` (test-only).

In `app/src/main/AndroidManifest.xml`:
- `android:allowBackup="false"` prevents Android ADB or cloud auto-backup from copying private financial data off the device.
- No `<uses-permission>` tags appear because the app makes zero network, storage, or contact calls.
- `.MainActivity` is the single activity (`android:exported="true"` with `MAIN` and `LAUNCHER` intent filters) and locks `android:screenOrientation="portrait"`.

## 2. Architecture and how the layers talk

Masroufi uses a single host activity (`MainActivity`) that swaps three `<include>` screen layouts and delegates each screen to a plain Java controller class.

```text
  activity_main.xml (FrameLayout holding 3 <include> screens)
         |
         v
  MainActivity (owns 1 MasroufiDbHelper + 1 SharedPreferences)
    |-- OverviewController  <-- HostCallbacks --> MainActivity
    |-- WalletsController   <-- HostCallbacks --> MainActivity
    '-- BudgetController    <-- HostCallbacks --> MainActivity
         |                       |
         | calls UI helpers      | reads/writes SQLite
         v                       v
  TransactionListBinder    MasroufiDbHelper (5 tables in masroufi.db)
  SpendingRingView               |
                                 v
                           util/* (pure Java math & formatting)
                           model/* (immutable data objects)
```

Communication rules:
1. Controllers never hold a reference to `MainActivity` directly. Each controller defines a `HostCallbacks` interface (`onDataChanged()`, `onOpenSettings()`, `onBackToOverview()`, `isBalancesHidden()`, `toggleBalancesHidden()`, `onEditTransaction()`). `MainActivity` implements those callbacks anonymously when creating the controllers.
2. Any write to the database triggers `host.onDataChanged()`, which calls `MainActivity.refreshAllScreens()`. That refreshes all three controllers so Overview, Wallets, and Budget never show stale balances or totals.
3. Pure business calculations (TND parsing/formatting, date ranges, rollover math, daily safe-to-spend, share summary text) live in `util/` with zero `android.*` dependencies (except `Categories`, which maps category strings to `R.drawable` and `R.color` IDs).

## 3. MainActivity explained (`MainActivity.java`)

`MainActivity` is the entry point and coordinator in `app/src/main/java/com/masroufi/app/MainActivity.java`.

Fields:
- `PREFS_NAME = "masroufi_prefs"` and `KEY_HIDE_BALANCES = "hide_balances"` store the Eye-button privacy toggle in `SharedPreferences`.
- `db` holds the single `MasroufiDbHelper` instance.
- `screenOverview`, `screenWallets`, `screenBudget` are the three root `View` objects inflated by `activity_main.xml`.
- `currentScreenIndex` tracks which screen is active (`0` = Overview, `1` = Wallets, `2` = Budget).

Method breakdown:
- `onCreate(Bundle)`: Forces light mode via `AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)`, inflates `activity_main.xml`, initializes `db` and `prefs`, finds the three screen root views, and constructs `overviewController`, `walletsController`, and `budgetController` with their `HostCallbacks`. Then it colors bottom navigation highlights, attaches click listeners to all three bottom nav bars, registers the Android back button handler, refreshes data, and shows screen `0`.
- `configureBottomNavHighlights()`, `highlightBottomNavItem(...)`, `applyNavState(...)`: On Screen 1 (`walletsBottomNav`) the Wallets icon and label turn `brand_emerald` and bold; on Screen 2 (`budgetBottomNav`) the Budget icon and label turn `brand_emerald` and bold. On Overview (`0`), neither Wallets nor Budget is highlighted.
- `bindBottomNavigation(View)`: Connects `navWalletsContainer` to `showScreen(1)`, `navBudgetContainer` to `showScreen(2)`, and the center `+` button (`navCenterAdd`) to `overviewController.showTransactionDialog(null)`. Because all three screen layouts include `view_bottom_navigation.xml`, this runs once per screen.
- `getOnBackPressedDispatcher().addCallback(...)`: Overrides the hardware/gesture Back button using `OnBackPressedCallback`. If the user is on Wallets or Budget (`currentScreenIndex != 0`), pressing Back returns to Overview (`showScreen(0)`). When already on Overview, it disables the callback and delegates to the default dispatcher so the app closes normally.
- `showScreen(int index)`: If already on `index` and visible, it only refreshes data. Otherwise it sets `View.VISIBLE` on the selected screen and `View.GONE` on the other two, animates the incoming screen from `alpha = 0f` and `translationY = 14f` to `alpha = 1f` and `translationY = 0f` over `190L` ms with `DecelerateInterpolator`, and calls `refreshAllScreens()`.
- `isBalancesHidden()` / `toggleBalancesHidden()`: Reads or flips the boolean in `SharedPreferences` (`apply()` writes asynchronously in the background) and calls `refreshAllScreens()` so every amount across all screens masks or unmasks at once.
- `showSettingsDialog()` & `confirmResetData()`: Shows a `MaterialAlertDialogBuilder` menu with three items: toggle hide/show balances, share finance summary (`overviewController.shareFinanceSummary()`), and reset all data (opens a confirmation dialog before calling `db.resetAllData()`).

## 4. Database layer explained (`MasroufiDbHelper.java`)

`app/src/main/java/com/masroufi/app/data/MasroufiDbHelper.java` extends `SQLiteOpenHelper` (`DB_NAME = "masroufi.db"`, `DB_VERSION = 2`).

Constructor:
- Calls `super(context.getApplicationContext(), DB_NAME, null, DB_VERSION)`. Passing `getApplicationContext()` prevents leaking an `Activity` reference if the helper outlives a screen rotation or lifecycle event.

Lifecycle methods:
- `onConfigure(SQLiteDatabase db)`: Calls `db.setForeignKeyConstraintsEnabled(true)`. SQLite leaves foreign keys disabled by default, so this call is required for `ON DELETE CASCADE` to work.
- `onCreate(SQLiteDatabase db)`: Creates five tables and calls `seedStarterWallet(db)`:
  1. `wallets`: `id` (PK autoincrement), `name` (TEXT), `balance_millimes` (INTEGER), `color_index` (INTEGER default 0), `created_at` (INTEGER).
  2. `transactions`: `id` (PK autoincrement), `wallet_id` (INTEGER), `type` (TEXT), `amount_millimes` (INTEGER), `category` (TEXT), `note` (TEXT), `timestamp_ms` (INTEGER), with `FOREIGN KEY(wallet_id) REFERENCES wallets(id) ON DELETE CASCADE`. Deleting a wallet automatically deletes all transactions linked to it.
  3. `monthly_budgets`: `month_key` (TEXT PK, format `YYYY-MM`), `limit_millimes` (INTEGER), `rollover_enabled` (INTEGER 0 or 1).
  4. `category_budgets`: `id` (PK autoincrement), `month_key` (TEXT), `category` (TEXT), `limit_millimes` (INTEGER), with `UNIQUE(month_key, category)` so each category has at most one limit per month.
  5. `savings_goals`: `id` (PK autoincrement), `title` (TEXT), `target_millimes` (INTEGER), `saved_millimes` (INTEGER default 0), `created_at` (INTEGER).
- `onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion)`: Checks `if (oldVersion < 2)` and runs `CREATE TABLE IF NOT EXISTS savings_goals (...)`. Using `CREATE TABLE IF NOT EXISTS` keeps existing wallets, transactions, and budgets intact when updating from schema v1 to v2.
- `seedStarterWallet(SQLiteDatabase db)`: Inserts the default `"Cash"` wallet with `STARTER_WALLET_BALANCE = 1250000L` (`1,250.000 TND`) and `color_index = 0`.

Wallet operations:
- `getAllWallets()`: Queries `wallets` ordered by `id ASC` using a try-with-resources `Cursor` (which closes the cursor automatically) and builds `List<Wallet>`.
- `getTotalBalanceMillimes(long walletIdFilter)`: Sums `balance_millimes` using `COALESCE(SUM(balance_millimes), 0)`, which converts SQL `NULL` on an empty table into `0`. Filters by `id = ?` when `walletIdFilter > 0`.
- `addWallet(...)`, `updateWallet(...)`: Inserts or updates a row in `wallets` using `ContentValues` and parameterized `id = ?`.
- `deleteWallet(long walletId)`: Refuses deletion (`return false`) if `getAllWallets().size() <= 1`, so the user always keeps at least one wallet.
- `transferBetweenWallets(fromWalletId, toWalletId, amountMillimes, note)`: Rejects same-wallet or non-positive amounts. Wraps four writes inside `db.beginTransaction()` / `db.setTransactionSuccessful()` / `finally { db.endTransaction(); }`:
  1. Decrements source wallet balance by `amountMillimes`.
  2. Increments destination wallet balance by `amountMillimes`.
  3. Inserts a `TRANSFER_OUT` row for the source wallet.
  4. Inserts a `TRANSFER_IN` row for the destination wallet.
  If any step throws an exception before `setTransactionSuccessful()`, `endTransaction()` rolls back all four steps so money is never lost or duplicated.

Transaction operations:
- `addTransaction(walletId, type, amountMillimes, category, note, timestampMs)`: Inside a SQLite transaction, computes `delta = TYPE_INCOME.equals(type) ? amountMillimes : -amountMillimes`, updates the wallet balance with `adjustWalletBalance`, and inserts the row into `transactions`.
- `updateTransaction(txId, newWalletId, newType, newAmountMillimes, newCategory, newNote, newTimestampMs)`: Inside a SQLite transaction, loads the existing row via `getTransactionById`. It computes `oldDelta` (positive if `INCOME` or `TRANSFER_IN`, negative otherwise) and passes `-oldDelta` to `adjustWalletBalance` on `existing.walletId` to reverse the previous effect. Then it computes `newDelta` and applies it to `newWalletId`, and updates the `transactions` row. This handles amount edits, income/expense flips, and moving a transaction to another wallet.
- `deleteTransaction(txId)`: Inside a SQLite transaction, fetches the existing row, reverses its balance impact (`-appliedDelta`), and deletes the row. Note: if the user deletes one side of a wallet transfer from wallet history, only that single wallet entry and balance change are reversed; the paired entry on the other wallet stays untouched.
- `getTransactions(walletIdFilter, categoryFilter, typeFilter, searchQuery)`: Builds a `SELECT ... INNER JOIN wallets w ON t.wallet_id = w.id WHERE 1=1` query dynamically while appending `?` placeholders to `args` (never concatenating user input directly into SQL, which prevents SQL injection). When `typeFilter` is empty, it appends `AND t.type IN (?, ?)` for `EXPENSE` and `INCOME` so internal transfers appear in wallet history (`getWalletHistory`) without cluttering the Overview spending/income feed. Search matches `t.note LIKE ? COLLATE NOCASE`, `t.category LIKE ? COLLATE NOCASE`, or `w.name LIKE ? COLLATE NOCASE`. Results sort newest first (`ORDER BY t.timestamp_ms DESC, t.id DESC`).
- `getWalletHistory(long walletId)`: Returns all transactions (including `TRANSFER_IN` and `TRANSFER_OUT`) for a specific wallet, newest first.

Statistics and Dashboard queries:
- `getSpendingStats(walletIdFilter, nowMs)`: Computes the 6 epoch millisecond `[start, end)` ranges from `DateUtils` (today, yesterday, this week, last week, this month, last month) and runs `sumExpensesInRange` on each, returning a `SpendingStats` object.
- `getCategoryBreakdown(walletIdFilter, startMs, endMs)`: Groups `EXPENSE` transactions in `[startMs, endMs)` by `category`, ordered by `total DESC`. Sums `grandTotal` across categories, then computes each category's rounded percentage `Math.round((val * 100.0) / grandTotal)`.
- `getIncomeInRange(walletIdFilter, startMs, endMs)`: Sums `INCOME` transactions in `[startMs, endMs)`.

Savings Goals operations:
- `getAllSavingsGoals()`, `addSavingsGoal(...)`, `updateSavingsGoal(...)`, `deleteSavingsGoal(...)`: Standard CRUD on `savings_goals`.
- `topUpSavingsGoal(goalId, amountMillimes, fromWalletId)`: Inside a SQLite transaction, adds `amountMillimes` to `saved_millimes` on the goal. If `fromWalletId > 0`, it also deducts `amountMillimes` from that wallet and logs a `TRANSFER_OUT` row with note `"Saved to goal"`.

Budget operations:
- `getMonthlyBudgetSummary(monthKey)`: Reads `limit_millimes` and `rollover_enabled` for `monthKey`, calculates `spentThisMonth` via `sumExpensesInRange`, and if `rollover && baseLimit > 0`, reads the previous month's limit and spent amount (`DateUtils.shiftMonthKey(monthKey, -1)`) and passes them to `BudgetCalculator.computeRolloverMillimes(...)`.
- `setMonthlyBudget(monthKey, limitMillimes)` and `setRolloverEnabled(monthKey, enabled)`: Preserve the existing column value (`rolloverEnabled` or `baseLimitMillimes`) and write using `insertWithOnConflict(..., SQLiteDatabase.CONFLICT_REPLACE)`.
- `getCategoryBudgets(monthKey)`: Queries `category_budgets` for `monthKey` ordered alphabetically, and for each row calls `sumCategoryExpensesInRange` to attach live spending for that month.
- `upsertCategoryBudget(monthKey, category, limitMillimes)`: Uses `CONFLICT_REPLACE` on `UNIQUE(month_key, category)` so adding a category that already has a budget updates its limit cleanly.
- `copyBudgetsFromPreviousMonth(targetMonthKey)`: Inside a SQLite transaction, copies the previous month's monthly limit (if `> 0`) and all its `category_budgets` rows into `targetMonthKey`, returning the count of copied items.
- `resetAllData()`: Inside a SQLite transaction, clears all 5 tables in child-to-parent order (`transactions`, `category_budgets`, `monthly_budgets`, `savings_goals`, `wallets`) and calls `seedStarterWallet(db)`.

## 5. Models explained (`app/src/main/java/com/masroufi/app/model/`)

Every model class is an immutable value container with `public final` fields initialized in the constructor. Because fields cannot change after creation, passing models between database, controllers, and undo lambdas stays safe from accidental mutation.

- `Wallet.java`: Holds `id`, `name`, `balanceMillimes`, `colorIndex` (`0`..`3`), and `createdAt`.
- `Transaction.java`: Defines four type constants (`TYPE_EXPENSE`, `TYPE_INCOME`, `TYPE_TRANSFER_OUT`, `TYPE_TRANSFER_IN`), holds `id`, `walletId`, `walletName` (joined from `wallets`), `type`, `amountMillimes`, `category`, `note`, `timestampMs`, and provides `isExpense()`, `isIncome()`, `isTransfer()`.
- `CategoryBudget.java`: Holds `id`, `monthKey` (`YYYY-MM`), `category`, `limitMillimes`, and `spentMillimes`.
- `MonthlyBudgetSummary.java`: Holds `monthKey`, `baseLimitMillimes`, `rolloverEnabled`, `rolloverAddedMillimes`, `spentMillimes`. Its two helper methods are:
  - `getEffectiveLimitMillimes()`: Returns `0L` if `baseLimitMillimes <= 0` (so enabling rollover without setting a budget limit does not invent a fake budget); otherwise returns `baseLimitMillimes + (rolloverEnabled ? rolloverAddedMillimes : 0L)`.
  - `getRemainingMillimes()`: Returns `getEffectiveLimitMillimes() - spentMillimes` (negative when over budget).
- `SavingsGoal.java`: Holds `id`, `title`, `targetMillimes`, `savedMillimes`, `createdAt`.
- `SpendingStats.java`: Holds the 6 `long` totals for Overview (`todayMillimes`, `yesterdayMillimes`, `thisWeekMillimes`, `lastWeekMillimes`, `thisMonthMillimes`, `lastMonthMillimes`).
- `CategoryStats.java`: Holds `category`, `spentMillimes`, and `percent` (integer `0`..`100`) for Dashboard rendering.

## 6. Pure Java utility classes (`app/src/main/java/com/masroufi/app/util/`)

### `CurrencyUtils.java`
In Tunisia, `1 TND = 1,000 millimes`. Binary floating-point types (`float` and `double`) cannot represent base-10 decimals like `0.1` or `0.3` accurately, which causes rounding drift over many additions and subtractions. Masroufi stores every monetary value as a 64-bit integer `long` in millimes (`1,250.000 TND` = `1250000L`) and uses `BigDecimal` only at string boundaries.

Methods:
- `parseTndToMillimes(String rawInput)`:
  1. Returns `-1L` for `null` or empty text after stripping spaces.
  2. Normalizes separators: if a dot `.` is present, commas are treated as thousands separators (`1,250.000` -> `1250.000`) and stripped. If no dot is present and a comma exists, a single comma with `<= 3` trailing digits (`5,25`) becomes a decimal dot (`5.25`); otherwise commas are stripped.
  3. Parses with `new BigDecimal(normalized)`, rejects negative values (`< 0` returns `-1L`), multiplies by `1000L`, rounds `HALF_UP` at scale `0`, and returns `longValueExact()`. Catches `NumberFormatException` and `ArithmeticException` to return `-1L`.
- `formatTnd(long millimes)`: Records `negative = millimes < 0`, divides `Math.abs(millimes)` by `1000L` using `RoundingMode.UNNECESSARY` (since dividing an integer by `1000` always terminates within 3 decimals), formats with US `DecimalFormat("#,##0.000")`, appends `" TND"`, and prepends `"− "` (Unicode minus `U+2212`) if negative.
- `formatSpentNegative(long spentMillimes)`: Always prepends `"− "` to `formatTnd(Math.abs(spentMillimes))` for the Overview hero figure.
- `formatForInput(long millimes)`: Produces an ungrouped string like `"1250.000"` suitable for pre-filling edit fields.
- `formatMaybeHidden(long millimes, boolean hidden)`: Returns `MASKED_AMOUNT` (`"•••••• TND"`) when `hidden` is true, or `formatTnd(millimes)` when false.

### `DateUtils.java`
Computes `[startMs, endMs)` half-open intervals (`timestamp >= start && timestamp < end`) using `java.util.Calendar` so boundaries never double-count midnight.

Methods:
- `getCurrentMonthKey()` and `getMonthKey(Calendar)`: Format year and 1-based month as `"YYYY-MM"` (`Locale.US`).
- `shiftMonthKey(String monthKey, int deltaMonths)`: Parses `"YYYY-MM"` into a `Calendar` on day 1, calls `cal.add(Calendar.MONTH, deltaMonths)`, and formats back to `"YYYY-MM"` (handles year rollovers like `"2026-01"` -> `"2025-12"`).
- `formatMonthLabel(monthKey)` -> `"MMMM yyyy"` (e.g. `"November 2026"`).
- `formatTransactionDate(timestampMs)` -> `"MMM d • HH:mm"`.
- `formatShortDay(timestampMs, nowMs)`: Returns `"Today"`, `"Yesterday"`, or `"MMM d, yyyy"` by checking `getTodayRangeMs` and `getYesterdayRangeMs`.
- `getDaysRemainingInMonth(nowMs)`: Computes `maxDay - today + 1`, clamped at `1`.
- `getTodayRangeMs`, `getYesterdayRangeMs`, `getThisWeekRangeMs`, `getLastWeekRangeMs`, `getThisMonthRangeMs`, `getLastMonthRangeMs`, `getMonthRangeMs`: All return `new long[]{startMs, endMs}`. Weeks start on Monday via `startOfWeekMonday`, which calculates `daysFromMonday = (dayOfWeek + 7 - Calendar.MONDAY) % 7` and subtracts those days after zeroing hours/minutes/seconds/milliseconds (`clearTime`).

### `Categories.java`
Defines `EXPENSE_CATEGORIES` (8 items: Food, Transport, Bills, Shopping, Health, Entertainment, Education, Other), `INCOME_CATEGORIES` (5 items: Allowance, Salary, Gift, Refund, Other), and `CATEGORY_TRANSFER = "Transfer"`. Its three static switch methods (`getIconRes`, `getAccentColorRes`, `getSoftBgColorRes`) map each category name to a vector drawable resource, a foreground accent color, and a soft circular badge background color.

### `BudgetCalculator.java`
- `computeRolloverMillimes(previousLimitMillimes, previousSpentMillimes)`: Returns `0L` if `previousLimitMillimes <= 0`, otherwise `Math.max(0L, previousLimitMillimes - Math.max(0L, previousSpentMillimes))`. Overspending last month returns `0L` so it never penalizes the new month.
- `computeProgressPercent(spentMillimes, limitMillimes)`: Integer `(spentMillimes * 100L) / limitMillimes` capped at `100` so `LinearProgressIndicator` never overflows.
- `computeDisplayPercent(spentMillimes, limitMillimes)`: Rounded uncapped percentage (`Math.round((spentMillimes * 100.0) / limitMillimes)`) so text can honestly display `"115%"` when over budget.

### `InsightsCalculator.java`
- `computeDailySafeToSpendMillimes(remainingMillimes, daysLeft)`: Returns `remainingMillimes / daysLeft`, or `0L` if either input is `<= 0`.
- `formatMonthComparison(thisMonthMillimes, lastMonthMillimes)`: Handles both zero (`"No spending recorded yet"`), zero last month (`"First spending month"`), zero diff (`"Same as last month"`), and `"X% less than last month"` / `"X% more than last month"`.
- `computeIncomeSharePercent(incomeMillimes, expenseMillimes)`: Computes `Math.round((safeInc * 100.0) / (safeInc + safeExp))` for the dual Income vs Expense bar, defaulting to `50` when both are zero.

### `SummaryFormatter.java`
- `buildShareReport(totalBalanceMillimes, stats, wallets, transactions)`: Uses `StringBuilder` to format total balance, spent today, spent this month, all wallets, and up to the first 20 transactions (appending `"...and N more."` if there are more than 20).

## 7. UI controllers and custom views (`app/src/main/java/com/masroufi/app/ui/`)

### `OverviewController.java`
Manages Screen 1 (`screen_overview.xml`).

State fields:
- `showingDashboard` (starts `false`, showing Transactions tab).
- `selectedWalletFilterId` (`0L` = all wallets).
- `selectedCategoryFilter` (`""` = all categories).
- `selectedTypeFilter` (`""` = expenses + income).
- `searchQuery` (`""`).

Key methods:
- `bindClicks()`: Wires settings buttons, Eye toggle, `+ Add expense`, `Filters`, `Share`, `Clear filters`, `Clear search`, live search `TextWatcher` (re-renders transactions on every keystroke without rebuilding the whole screen), `Transactions` / `Dashboard` tab clicks, and `walletSelectorChip` (`showWalletQuickPicker`).
- `refresh()`:
  1. Loads all wallets and verifies `selectedWalletFilterId` still exists (resets to `0L` if that wallet was deleted). Updates `walletSelectorLabel` to `"Wallets (N)"` or the chosen wallet's name.
  2. Updates `totalBalanceValue`, `todaySpentValue`, and all 6 cells in the spending grid (`statTodayValue` .. `statLastMonthValue`).
  3. Checks `db.getMonthlyBudgetSummary(DateUtils.getCurrentMonthKey())`. If a monthly budget is set, shows `safeToSpendPill` with either `"Safe/day: X TND"` in emerald or `"Over monthly budget"` in red.
  4. Shows or hides `clearFilterChip` and updates `filtersLabel` to `"Filters • Active"` when any filter is set.
  5. Calls `renderDashboard(hidden)` or `renderTransactions(hidden)` based on `showingDashboard`.
- `renderTransactions(boolean hidden)`: Shows `searchTransactionsBar` whenever any transaction exists or search text is non-empty, queries `db.getTransactions(...)`, toggles empty state visibility, and calls `TransactionListBinder.render(...)` passing `this::showTransactionDialog` as click callback.
- `renderDashboard(boolean hidden)`: Computes current month range, queries `getIncomeInRange` and `getSpendingStats`, populates `In`, `Out`, `Net` (colored green if `>= 0` or red if `< 0`), `dashIncomeExpenseBar`, and `dashTrendBadge`. Queries `getCategoryBreakdown`, feeds `dashboardRingView.setData(breakdown, hidden)`, and inflates one `item_dashboard_category.xml` row per category with matching color, amount, percentage, and progress bar.
- `updateTabVisuals(boolean animate)` & `styleTab(...)`: Toggles `transactionsSection` vs `dashboardSection` visibility with a `180ms` fade/slide animation when `animate` is true, and applies `bg_pill_emerald` + white bold text to the active tab.
- `showWalletQuickPicker(View anchor)`: Opens a `PopupMenu` anchored to the wallet chip listing `"All wallets (N)"` plus each wallet by ID.
- `shareFinanceSummary()`: Builds the report via `SummaryFormatter.buildShareReport(...)` and launches Android's system share sheet (`Intent.ACTION_SEND`, `"text/plain"`, wrapped in `Intent.createChooser`).
- `showTransactionDialog(Transaction existing)`:
  - If `existing != null && existing.isTransfer()`, shows a delete confirmation dialog and skips the edit form because transfers pair two wallets.
  - Otherwise inflates `dialog_transaction.xml`.
  - Wires quick-amount chips (`5.000`, `10.000`, `20.000`, `50.000`).
  - Stores the chosen date in `final long[] chosenTimestampMs = { ... }` (a 1-element array so inner lambdas can mutate it, because Java requires variables captured by lambdas to be effectively final). Wires `Today`, `Yesterday`, and `Pick date` (`DatePickerDialog` preserving the existing time-of-day while updating year/month/day).
  - Populates `walletSpinner` and updates `categorySpinner` dynamically whenever `MaterialButtonToggleGroup` switches between Expense (`EXPENSE_CATEGORIES`) and Income (`INCOME_CATEGORIES`).
  - When editing (`existing != null`), adds a Delete neutral button that deletes the row, refreshes all screens, and shows a `Snackbar` with an `"UNDO"` action that re-inserts the exact `Transaction` fields via `db.addTransaction(...)`.
  - Uses `dialog.setOnShowListener(...)` to attach the Save button's `OnClickListener` *after* the dialog opens. Setting the listener in `setOnShowListener` prevents Android's `AlertDialog` from auto-closing when validation fails (`millimes <= 0` shows an inline error on `amountLayout` and keeps the dialog open).
- `showFiltersDialog()`: Inflates `dialog_filters.xml`, populates wallet/category/type spinners, and applies or resets the three filter fields on confirm.

### `WalletsController.java`
Manages Screen 2 (`screen_wallets.xml`).

Key methods:
- Constructor: Sets the reusable subscreen header (`walletsHeader`) title to `Wallets`, connects its back and settings buttons, and binds `+ Add`, `+ New goal`, and `Transfer`.
- `refresh()`: Fetches all wallets, ensures `selectedWalletId` points to an existing wallet (defaulting to the first), hides `btnTransfer` unless `wallets.size() >= 2`, then calls `renderWalletCards`, `renderSavingsGoals`, and `renderHistory`.
- `renderSavingsGoals(boolean hidden)`: Inflates `item_savings_goal.xml` per goal, computes `displayPct` and `barPct` with `BudgetCalculator`, tapping a row opens `showSavingsGoalDialog(goal)`, and tapping `+ Top up` opens `showTopUpGoalDialog(goal)`.
- `showSavingsGoalDialog(SavingsGoal existing)`: Creates, edits, or deletes a savings goal with inline validation on title, target (`> 0`), and saved amount (`>= 0`).
- `showTopUpGoalDialog(SavingsGoal goal)`: Lets the user enter a top-up amount and choose either `"External / Cash jar (don't deduct wallet)"` (`walletId = 0L`) or any wallet, then calls `db.topUpSavingsGoal(...)` and `host.onDataChanged()`.
- `renderWalletCards(...)` & `applyWalletPalette(...)`: Inflates `item_wallet_card.xml` per wallet. Maps `wallet.colorIndex` (`0`..`3`) to Mint Green, Sky Blue, Warm Sand, or Soft Slate surface/stroke colors. Highlights the active card with a `2dp` `brand_emerald` border (`1dp` palette border for unselected cards). Connects card tap to change `selectedWalletId`, Edit icon to `showWalletDialog(wallet)`, and Eye icon to `host.toggleBalancesHidden()`.
- `renderHistory(Wallet wallet, boolean hidden)`: Loads `db.getWalletHistory(wallet.id)` and renders rows via `TransactionListBinder.render(..., host::onEditTransaction)`.
- `showWalletDialog(Wallet existing)`: Creates or edits a wallet (name, balance, color palette). Only adds the Delete button if `existing != null && db.getAllWallets().size() > 1`.
- `showTransferDialog()`: Loads wallets, populates `From` and `To` spinners (selecting index `1` for `To` by default), validates `from.id != to.id` and `millimes > 0`, and calls `db.transferBetweenWallets(...)`.

### `BudgetController.java`
Manages Screen 3 (`screen_budget.xml`).

Key methods:
- Constructor: Initializes `currentMonthKey = DateUtils.getCurrentMonthKey()`, sets `budgetHeader` `<` and `>` arrows visible to shift `currentMonthKey` by `-1` or `+1` month, binds Set/Edit budget, `+ Add category`, `Copy last month`, and `rolloverSwitch`.
- `refresh()`:
  1. Sets header title `"Budget • <Month Year>"` and fetches `MonthlyBudgetSummary`.
  2. Sets `updatingSwitch = true`, updates `rolloverSwitch.setChecked(summary.rolloverEnabled)`, and sets `updatingSwitch = false`. Without this guard flag, calling `setChecked` programmatically inside `refresh()` would fire `OnCheckedChangeListener`, write to the database, and trigger an infinite refresh loop.
  3. If `effectiveLimit > 0`, shows the limit, spent, left/over amount, progress bar (colored by `getProgressColor`), `"Safe to spend: X/day (N days left)"` if viewing the current calendar month with positive remaining balance, and the rollover note if rollover added `> 0`.
  4. Calls `renderCategoryBudgets()`.
- `renderCategoryBudgets()`: Inflates `item_category_budget.xml` per `CategoryBudget`, computes `displayPct` and `barPct`, colors text and bar via `getProgressColor(displayPct)`, and opens `showCategoryBudgetDialog(cb)` on click.
- `getProgressColor(int displayPercent)`: Returns red (`spent_negative`) at `>= 100%`, amber (`warning_amber`) at `80%..99%`, and emerald (`brand_emerald`) under `80%`.
- `showMonthlyBudgetDialog()`: Reuses `dialog_budget_limit.xml` by hiding `budgetCategoryLabel` and `budgetCategorySpinner`. Allows `0` to clear the monthly budget.
- `showCategoryBudgetDialog(CategoryBudget existing)`: Shows `dialog_budget_limit.xml` with `EXPENSE_CATEGORIES`. When editing an existing category budget, disables `categorySpinner` (`setEnabled(false)`) and provides a Delete button.
- `copyFromPreviousMonth()`: Calls `db.copyBudgetsFromPreviousMonth(currentMonthKey)` and shows a toast if the previous month had no budgets, or refreshes and confirms.

### `SpendingRingView.java`
Custom Android `View` drawing the Dashboard donut chart directly on `Canvas`.

- Constructors: Implements the 1-arg, 2-arg (required for XML layout inflation), and 3-arg `View` constructors, all calling `init(context)`.
- `init(Context)`: Reads `displayMetrics.density` so stroke width (`18f * density`) and text sizes (`12f * density`, `16f * density`) scale identically across screen densities. Configures four `Paint` objects with `Paint.ANTI_ALIAS_FLAG`: `trackPaint` (`STROKE`), `slicePaint` (`STROKE`, `Paint.Cap.BUTT`), `labelPaint` (centered secondary text), and `amountPaint` (centered bold primary text).
- `setData(List<CategoryStats> stats, boolean hideAmounts)`: Replaces the cached list, sums `totalSpentMillimes`, stores `hideAmounts`, and calls `invalidate()` so Android schedules `onDraw`.
- `onDraw(Canvas canvas)`:
  1. Computes the largest centered square `arcBounds` fitting inside the view minus half the stroke width and `8f` padding.
  2. Draws the background track circle with `canvas.drawOval(arcBounds, trackPaint)`.
  3. If spending exists, starts at `-90f` degrees (12 o'clock, because `0f` in Android `Canvas` is 3 o'clock) with a `2.5f` degree gap when there are multiple slices. Loops through categories, computes `sweep = (item.spentMillimes * 360f) / totalSpentMillimes`, draws each arc with `Math.max(2f, sweep - gapDegrees)` so small categories stay visible, and advances `startAngle += sweep`.
  4. Draws `"This month"` above center (`centerY - 10f * density`) and the formatted or masked total below center (`centerY + 14f * density`).

### `TransactionListBinder.java`
Stateless helper (`private` constructor) used by both `OverviewController` and `WalletsController` so transaction row rendering logic lives in one place.

- `render(context, container, items, hideAmounts, clickListener)`: Clears `container`, inflates `item_transaction.xml` per `Transaction`, applies the category's soft background tint and icon via `Categories`, formats title (`category • note` or `category`) and metadata (`walletName • date`), sets green `+ ` for `INCOME` / `TRANSFER_IN` or red `− ` for `EXPENSE` / `TRANSFER_OUT` (or masked bullets if hidden), and wires `clickListener`.

## 8. XML layouts, styling, and micro-interactions

- `activity_main.xml`: Uses a `FrameLayout` with `android:fitsSystemWindows="true"` and three `<include>` tags (`screenOverview` visible, `screenWallets` and `screenBudget` set to `visibility="gone"`).
- `screen_overview.xml`, `screen_wallets.xml`, `screen_budget.xml`: Each wraps scrollable content in a `ScrollView` (`fillViewport="true"`) constrained above a pinned `<include layout="@layout/view_bottom_navigation" />` inside a `ConstraintLayout`.
- `view_subscreen_header.xml`: Shared header bar for Wallets and Budget containing back arrow, optional `<` / `>` month shift arrows, title, and settings icon.
- `themes.xml`: Inherits `Theme.Material3.Light.NoActionBar` with `android:forceDarkAllowed="false"`, light status/navigation bars, and `Masroufi.AmountText` setting `android:fontFeatureSettings="tnum"` (tabular numerals) so digits have equal width and decimal columns line up.
- `colors.xml`: Warm canvas `#F6F5F1`, white cards `#FFFFFF`, emerald primary `#0B5D4B`, semantic negative `#B91C1C`, income `#047857`, amber warning `#D97706`, 4 wallet card palettes, and 10 category accent/background pairs.
- `res/animator/press_scale.xml`: A `stateListAnimator` that animates `scaleX` and `scaleY` to `0.97` in `90ms` on `state_pressed="true"` and back to `1.0` in `120ms` on release.
- `res/drawable/ripple_pill_emerald.xml` & `ripple_pill_outlined.xml`: Material `<ripple>` drawables providing press ripples over pill shapes.

## 9. Unit tests (`app/src/test/java/com/masroufi/app/util/`)

Pure Java classes under `util/` and `model/` run on the local JVM with JUnit 4 (`./gradlew testDebugUnitTest`), requiring no Android device or emulator:

1. `CurrencyUtilsTest` (3 tests): `parseTndToMillimes_handlesValidFormats` (`"0"`, `"12.5"`, `"1,250.000"`, `"5,25"`), `parseTndToMillimes_rejectsInvalidOrNegative` (`""`, `"-10"`, `"abc"`), and `formatTnd_formatsThreeDecimalsAndNegativeSign` (`0L`, `1250000L`, `-4750L`, masked output).
2. `DateUtilsTest` (2 tests): `shiftMonthKey_crossesYearBoundaries` (`"2026-01"` -1 -> `"2025-12"`, `"2026-12"` +1 -> `"2027-01"`) and `periodRanges_todayAndYesterdayAreAdjacent24h` (checks `today[0] == yesterday[1]`, `"Today"`, `"Yesterday"`, and `getDaysRemainingInMonth` = `4` on Nov 27).
3. `BudgetCalculatorTest` (2 tests): `computeRolloverMillimes_returnsUnusedOrZero` (surplus, overspend clamped to `0`, zero limit) and `computeProgressPercent_capsBarAt100ButDisplayUncapped` (`75`, bar `100` vs display `150`, zero limit).
4. `InsightsCalculatorTest` (3 tests): `computeDailySafeToSpendMillimes_calculatesCorrectly`, `formatMonthComparison_handlesIncreaseDecreaseAndFirstMonth` (`20% less`, `50% more`, `"First spending month"`), and `computeIncomeSharePercent_balancesZeroAndCalculatesRatio` (`50`, `75`, `0`).
5. `SummaryFormatterTest` (1 test): `buildShareReport_includesBalanceWalletsAndTransactions` (checks formatted total, wallet line, and signed transaction line).

## 10. Professor oral-defense Q&A on specific code details

### Why does showTransactionDialog store the date in `final long[] chosenTimestampMs = { ... }`?
Java lambdas (`btnDateToday.setOnClickListener`, `DatePickerDialog` callback) can only access local variables that are `final` or effectively final. Wrapping a single `long` inside a 1-element `final long[]` array keeps the array reference final while letting inner click listeners mutate `chosenTimestampMs[0]`.

### Why does showTransactionDialog put Save validation inside `dialog.setOnShowListener(...)`?
If you pass a click listener directly to `builder.setPositiveButton(R.string.action_save, listener)`, Android's `AlertDialog` automatically dismisses the dialog on every click, even when the user entered an invalid amount. Attaching the listener to `dialog.getButton(AlertDialog.BUTTON_POSITIVE)` inside `setOnShowListener` overrides that behavior so invalid input shows an error on `TextInputLayout` and keeps the dialog open.

### Why does BudgetController have `private boolean updatingSwitch = false`?
`rolloverSwitch` has an `OnCheckedChangeListener` that writes to SQLite and calls `refresh()`. Inside `refresh()`, `rolloverSwitch.setChecked(summary.rolloverEnabled)` also fires that listener. Setting `updatingSwitch = true` before `setChecked(...)` and `false` right after stops programmatic UI sync from triggering a database write and an infinite `refresh()` loop.

### Why does MasroufiDbHelper pass `context.getApplicationContext()` to `super(...)`?
Holding a reference to an `Activity` context inside a database helper can leak the entire `Activity` view tree across configuration changes. The application context lives for the whole process and never leaks an `Activity`.

### Why does MasroufiDbHelper.onConfigure call `db.setForeignKeyConstraintsEnabled(true)`?
SQLite parses `FOREIGN KEY(...) REFERENCES ... ON DELETE CASCADE` in `CREATE TABLE`, but disables enforcement by default for backwards compatibility. Calling `setForeignKeyConstraintsEnabled(true)` in `onConfigure` activates cascade deletion whenever a wallet is deleted.

### Why does getTransactions filter out `TRANSFER_IN` and `TRANSFER_OUT` when `typeFilter` is empty?
Moving money from Cash to Bank does not change net worth and is neither spending nor income. Filtering the Overview feed to `t.type IN ('EXPENSE', 'INCOME')` keeps total spending and income uncluttered, while `getWalletHistory(walletId)` still displays transfers for each wallet.

### Why do you start drawing arcs at `-90f` degrees in `SpendingRingView.onDraw`?
Android's `Canvas.drawArc` defines `0` degrees at 3 o'clock (right) and sweeps clockwise. Starting at `-90f` places the first category slice at 12 o'clock (top).

### Why does SpendingRingView multiply sizes by `density`?
`Canvas` drawing coordinates and `Paint.setTextSize` take raw physical pixels, while screens range from ~1x to 4x pixel density. Multiplying `dp`/`sp` values by `context.getResources().getDisplayMetrics().density` keeps stroke widths and text proportions consistent on any phone.

### What happens if a user deletes one transfer row from wallet history?
`deleteTransaction(txId)` checks `existing.isIncome() || TYPE_TRANSFER_IN.equals(existing.type)` to reverse that single wallet's balance and deletes that single row. It leaves the paired entry in the other wallet untouched (a known scope limit documented in `PROFESSOR_GUIDE.md`).

### Why does Masroufi.AmountText set `android:fontFeatureSettings="tnum"`?
Proportional fonts draw `1` narrower than `8`, making stacked monetary numbers jitter horizontally. Enabling OpenType tabular numerals (`tnum`) gives every digit equal width so decimal points and `TND` suffixes line up vertically.
