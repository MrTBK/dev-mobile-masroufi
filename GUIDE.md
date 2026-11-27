# Masroufi — Complete Project & Code Defense Guide (For You & Your Binôme)

Welcome to **Masroufi**! This guide explains **everything** in the project from two angles:
1. **Simple, everyday analogies** (so anyone—even a kid—can picture what is happening in 10 seconds).
2. **Real code from our actual files, how it works, and why we wrote it that way** (so your binôme can explain any file and answer any question from your professor!).

---

## 1. The Big Picture (Explained Simply)

Imagine Masroufi is a **smart digital piggy bank** on your Android phone. Building an Android app works just like building a **robot toy**:

- **XML files (`app/src/main/res/layout/`) = The Body & Stickers.**
  XML draws the boxes, buttons, colors, and text on the screen. XML never thinks or does math—it only describes *how things look*.
- **Java files (`app/src/main/java/com/masroufi/app/`) = The Brain.**
  Java listens when you tap a button, checks what you typed, runs the math, and tells the XML screen what new numbers to display.
- **SQLite (`MasroufiDbHelper.java`) = The Forever Notebook.**
  Normal Java variables live in RAM and vanish the moment you close the app. SQLite saves every wallet, transaction, budget, and savings goal into a real database file (`masroufi.db`) inside the phone so nothing is lost when you restart.
- **SharedPreferences (`masroufi_prefs`) = A Tiny Sticky Note.**
  Used for one fast setting: *"Did the user tap the Eye icon to hide balances?"* (`true` or `false`).

### How the Pieces Talk to Each Other

```text
  [ XML Screens ]  <--- updates text/bars ---  [ Controllers (Overview / Wallets / Budget) ]
   screen_overview                                       |
   screen_wallets                                        | asks for data / saves changes
   screen_budget                                         v
                                               [ MasroufiDbHelper (SQLite) ]
                                                 5 tables in masroufi.db
```

**Why did we use Controllers instead of putting all 1,500 lines inside `MainActivity.java`?**
If everything were in `MainActivity.java`, one tiny bug would mean scrolling through 1,500 lines. By splitting the UI into `OverviewController`, `WalletsController`, and `BudgetController`, each binôme partner can understand and maintain one screen independently!

---

## 2. The Golden Money Rule: Why We Use `long` Millimes (Never `double`!)

In Tunisia, **1 Dinar (`1.000 TND`) = 1,000 Millimes**.

If a professor asks *"Why didn't you store balances as `double` or `float`?"*, here is the exact answer:
Computers store `double` and `float` in binary floating point, where `0.1 + 0.2` actually equals `0.30000000000000004`! Over many transactions, rounding errors make balances drift by 1 millime.

Instead, Masroufi stores **every money amount as an exact `long` integer in millimes**:
- `1,250.000 TND` is saved as `1250000L`.
- `25.500 TND` is saved as `25500L`.

### How `CurrencyUtils.java` Converts Text to Millimes and Back

**Code from `app/src/main/java/com/masroufi/app/util/CurrencyUtils.java`:**
```java
BigDecimal tnd = new BigDecimal(normalized);
if (tnd.compareTo(BigDecimal.ZERO) < 0) {
    return -1L;
}
BigDecimal millimes = tnd.multiply(BigDecimal.valueOf(1000L))
        .setScale(0, RoundingMode.HALF_UP);
return millimes.longValueExact();
```
- **How it works**: First we clean spaces and handle both dot (`12.5`) and comma (`12,5`) decimals. Then we parse with `BigDecimal` (exact base-10 math, zero binary rounding bugs!), multiply by `1000`, and extract an exact `long`. Invalid or negative strings return `-1L` so the dialog shows a clean error instead of crashing.
- **Formatting back for the screen** (`formatTnd(long millimes)`): Divides by `1000` with `BigDecimal` and formats with `DecimalFormat("#,##0.000")` so `1250000L` prints `1,250.000 TND`.

---

## 3. Code Walkthrough: Every Layer Explained

### 3.1 Models (`app/src/main/java/com/masroufi/app/model/`)

Models are plain Java "data boxes" (`final` fields set in the constructor so nobody accidentally mutates them halfway through rendering):

| File | What it represents | Key fields |
| :--- | :--- | :--- |
| `Wallet.java` | One money pocket (`Cash`, `Bank Card`) | `id`, `name`, `balanceMillimes`, `colorIndex`, `createdAt` |
| `Transaction.java` | One money movement | `id`, `walletId`, `walletName`, `type` (`EXPENSE`, `INCOME`, `TRANSFER_IN`, `TRANSFER_OUT`), `amountMillimes`, `category`, `note`, `timestampMs` |
| `CategoryBudget.java` | Spending cap for 1 category in 1 month | `id`, `monthKey` (`"2026-11"`), `category`, `limitMillimes`, `spentMillimes` |
| `MonthlyBudgetSummary.java` | Overall month budget + rollover math | `monthKey`, `baseLimitMillimes`, `rolloverEnabled`, `rolloverAddedMillimes`, `spentMillimes` |
| `SavingsGoal.java` | Savings target (like `"New Laptop"`) | `id`, `title`, `targetMillimes`, `savedMillimes`, `createdAt` |
| `SpendingStats.java` | The 6 boxes on Overview | `todayMillimes`, `yesterdayMillimes`, `thisWeekMillimes`, `lastWeekMillimes`, `thisMonthMillimes`, `lastMonthMillimes` |
| `CategoryStats.java` | One slice of the Dashboard Donut chart | `category`, `spentMillimes`, `percent` |

Look at `MonthlyBudgetSummary.java`—it computes the effective limit cleanly in one place:
```java
public long getEffectiveLimitMillimes() {
    if (baseLimitMillimes <= 0) {
        return 0L;
    }
    return baseLimitMillimes + (rolloverEnabled ? rolloverAddedMillimes : 0L);
}
```
Notice the safety guard: if no budget is set (`baseLimitMillimes <= 0`), rollover does not invent a fake budget.

---

### 3.2 Database Layer (`MasroufiDbHelper.java`)

**Why `SQLiteOpenHelper`?**
It is built straight into the Android SDK—no heavy external ORM needed—and gives us direct control over SQL queries, `FOREIGN KEY` constraints, and **atomic database transactions**.

#### The 5 Tables (`DB_VERSION = 2`)
1. **`wallets`**: `id` (PK), `name`, `balance_millimes`, `color_index`, `created_at`
2. **`transactions`**: `id` (PK), `wallet_id` (FK -> `wallets.id ON DELETE CASCADE`), `type`, `amount_millimes`, `category`, `note`, `timestamp_ms`
3. **`monthly_budgets`**: `month_key` (PK, e.g. `"2026-11"`), `limit_millimes`, `rollover_enabled` (`0` or `1`)
4. **`category_budgets`**: `id` (PK), `month_key`, `category`, `limit_millimes`, `UNIQUE(month_key, category)`
5. **`savings_goals`**: `id` (PK), `title`, `target_millimes`, `saved_millimes`, `created_at`

**Important details to explain to the professor:**
- **`onConfigure`**: Calls `db.setForeignKeyConstraintsEnabled(true)` because SQLite disables foreign keys by default! Because of `ON DELETE CASCADE`, deleting a wallet automatically cleans up its transactions so no orphan rows remain.
- **`onUpgrade` (Non-Destructive Migration)**: When we bumped `DB_VERSION` from `1` to `2` to add `savings_goals`, we used `CREATE TABLE IF NOT EXISTS savings_goals (...)` instead of dropping existing tables—so users keep all their existing wallets and transactions!
- **`seedStarterWallet(db)`**: Runs inside `onCreate` so on first launch the user already has a `"Cash"` wallet with `1,250.000 TND` (`STARTER_WALLET_BALANCE = 1250000L`).

#### Atomic SQLite Transactions (Why Money Never Disappears!)
Think about **transferring `50.000 TND` from Cash to Savings**. That requires **4 steps**:
1. Subtract `50.000 TND` from Cash.
2. Add `50.000 TND` to Savings.
3. Record `TRANSFER_OUT` in Cash's history.
4. Record `TRANSFER_IN` in Savings's history.

What if the phone battery died after step 1? Without protection, `50.000 TND` would vanish!
So in `MasroufiDbHelper.java` (`transferBetweenWallets`, `addTransaction`, `updateTransaction`, `deleteTransaction`, `topUpSavingsGoal`), we wrap multi-step writes in a **SQLite Transaction**:

```java
SQLiteDatabase db = getWritableDatabase();
db.beginTransaction();
try {
    adjustWalletBalance(db, fromWalletId, -amountMillimes);
    adjustWalletBalance(db, toWalletId, amountMillimes);

    insertTransactionRow(db, fromWalletId, Transaction.TYPE_TRANSFER_OUT,
            amountMillimes, Categories.CATEGORY_TRANSFER, safeNote, now);
    insertTransactionRow(db, toWalletId, Transaction.TYPE_TRANSFER_IN,
            amountMillimes, Categories.CATEGORY_TRANSFER, safeNote, now);

    db.setTransactionSuccessful(); // All 4 succeed together!
    return true;
} finally {
    db.endTransaction(); // Rolls back automatically if setTransactionSuccessful() wasn't reached
}
```

#### How Editing & Deleting Keep Wallet Balances Accurate
In `updateTransaction(...)`, before applying the new amount or wallet, we **undo the old transaction's effect** on the old wallet, then **apply the new effect** on the new wallet:
```java
long oldDelta = existing.isIncome() || Transaction.TYPE_TRANSFER_IN.equals(existing.type)
        ? existing.amountMillimes : -existing.amountMillimes;
adjustWalletBalance(db, existing.walletId, -oldDelta); // Reverse old impact

long newDelta = Transaction.TYPE_INCOME.equals(newType)
        ? newAmountMillimes : -newAmountMillimes;
adjustWalletBalance(db, newWalletId, newDelta); // Apply new impact
```
That way, even if the user edits a `20.000 TND` Expense into a `50.000 TND` Income and moves it to another wallet, both wallet balances stay 100% mathematically right!

#### Parameterized Search (Preventing SQL Injection)
In `getTransactions(..., String searchQuery)`:
```java
if (searchQuery != null && !searchQuery.trim().isEmpty()) {
    String like = "%" + searchQuery.trim() + "%";
    sql.append(" AND (t.note LIKE ? COLLATE NOCASE OR t.category LIKE ? COLLATE NOCASE OR w.name LIKE ? COLLATE NOCASE)");
    args.add(like);
    args.add(like);
    args.add(like);
}
```
We always pass `?` placeholders and `args` instead of concatenating user input into SQL—preventing SQL injection and crash bugs if a user types quotes like `"McDonald's"`.

---

### 3.3 `MainActivity.java` (The Boss Coordinator)

**What `MainActivity` does:**
1. **Forces Light Theme** (`AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)`).
2. **Creates one shared `MasroufiDbHelper` and `SharedPreferences`**.
3. **Wires the 3 Controllers using `HostCallbacks` interfaces**:
   Instead of letting `WalletsController` or `BudgetController` touch `MainActivity` internals directly, each controller defines a small `HostCallbacks` interface (`onDataChanged()`, `onBackToOverview()`, `onOpenSettings()`, `isBalancesHidden()`, `toggleBalancesHidden()`). This is classic **loose coupling**!
4. **Handles Hardware Back Button (`OnBackPressedCallback`)**:
   If the user is on Wallets or Budget, pressing Android's Back button returns to Overview (`showScreen(0)`). Only when already on Overview does Back exit the app.
5. **Animates Screen Switching (`showScreen(int index)`)**:
   ```java
   View activeView = getScreenView(index);
   activeView.setAlpha(0f);
   activeView.setTranslationY(14f);
   activeView.animate()
           .alpha(1f)
           .translationY(0f)
           .setDuration(190L)
           .setInterpolator(new DecelerateInterpolator())
           .start();
   refreshAllScreens();
   ```
   When switching tabs, the incoming screen starts transparent (`alpha = 0`) and `14px` lower, then glides smoothly into place in `190ms`, and `refreshAllScreens()` guarantees all 3 screens stay synchronized with SQLite.

---

### 3.4 Screen 1: `OverviewController.java` + `SpendingRingView.java`

#### A. Smart Insights & Safe-to-Spend
- Inside `refresh()`, `OverviewController` checks if the current month has a monthly budget. If yes, it asks `DateUtils.getDaysRemainingInMonth(...)` how many days remain (including today) and calls `InsightsCalculator.computeDailySafeToSpendMillimes(remaining, daysLeft)` to display `Safe/day: 15.816 TND`.
- Inside `renderDashboard(...)`, it queries `db.getIncomeInRange(...)` and `stats.thisMonthMillimes`, computes `net = monthIncome - monthExpense`, sets the Income vs Expense ratio bar (`InsightsCalculator.computeIncomeSharePercent(...)`), and displays the Month-over-Month comparison (`InsightsCalculator.formatMonthComparison(...)`).

#### B. Undo Snackbar on Delete
When the user deletes a transaction inside `showTransactionDialog(Transaction existing)`:
```java
db.deleteTransaction(existing.id);
host.onDataChanged();
View anchor = root.getRootView().findViewById(android.R.id.content);
Snackbar.make(anchor != null ? anchor : root, "Transaction deleted", Snackbar.LENGTH_LONG)
        .setAction(R.string.action_undo, undoView -> {
            db.addTransaction(
                    existing.walletId,
                    existing.type,
                    existing.amountMillimes,
                    existing.category,
                    existing.note,
                    existing.timestampMs
            );
            host.onDataChanged();
        })
        .show();
```
Because `existing` still holds all fields of the deleted `Transaction` object in memory, tapping `UNDO` re-inserts the exact row and re-adjusts the wallet balance atomically!

#### C. Custom Donut Chart (`SpendingRingView.java`)
Instead of importing a heavy charting library, we built a lightweight custom Android `View` using `Canvas` and `Paint`:
```java
if (!categories.isEmpty() && totalSpentMillimes > 0) {
    float gapDegrees = categories.size() > 1 ? 2.5f : 0f;
    float startAngle = -90f; // -90 degrees = 12 o'clock (top of the circle)
    for (CategoryStats item : categories) {
        float sweep = (item.spentMillimes * 360f) / totalSpentMillimes;
        float drawSweep = Math.max(2f, sweep - gapDegrees);
        slicePaint.setColor(ContextCompat.getColor(
                getContext(), Categories.getAccentColorRes(item.category)));
        canvas.drawArc(arcBounds, startAngle, drawSweep, false, slicePaint);
        startAngle += sweep;
    }
}
```
- **Why `-90f`?** In Android `Canvas`, `0°` points to 3 o'clock (right). Starting at `-90°` starts the first slice cleanly at 12 o'clock (top).
- **Why `density` (`10f * density`, `14f * density`)?** Android `Canvas.drawText` coordinates are in raw **pixels**, whereas phones have different screen densities (e.g. `2.75x` on Pixel 6). Multiplying by `density` converts `dp` into physical pixels so text spacing looks identical on small and large screens!

#### D. Shared Transaction Rows (`TransactionListBinder.java`)
Both Overview (`Transactions`) and Wallets (`History`) need to draw transaction cards with category icons, tinted circular badges, and red/green signed amounts. Instead of copy-pasting that code into two controllers, both call `TransactionListBinder.render(...)`, passing a callback `OnTransactionClickListener`!

---

### 3.5 Screen 2: `WalletsController.java`

Manages two lists on Screen 2:
1. **Wallets**:
   - Supports 4 visual card palettes (`Mint Green`, `Sky Blue`, `Warm Sand`, `Soft Slate`) selected via `wallet.colorIndex`.
   - Selecting any wallet card highlights it with a `2dp` emerald border and updates `History • <WalletName>` underneath.
   - `deleteWallet(id)` refuses to delete if `wallets.size() <= 1` so the user always has at least one wallet to record expenses into.
   - `Transfer` button appears automatically when `wallets.size() >= 2` and opens `dialog_transfer.xml`.
2. **Savings Goals**:
   - Lists `SavingsGoal` cards (`item_savings_goal.xml`) with progress bars.
   - `+ Top up` opens `dialog_top_up.xml`, letting the user either add external cash OR deduct the amount directly from one of their wallets (`topUpSavingsGoal(...)` inside a SQLite transaction!).

---

### 3.6 Screen 3: `BudgetController.java` & `BudgetCalculator.java`

- **Month Navigation**: `<` and `>` arrows call `DateUtils.shiftMonthKey(currentMonthKey, -1 / +1)` to move cleanly across years (e.g. `2026-01` -> `2025-12`).
- **Rollover Unused Budget Switch**:
  Notice the `updatingSwitch` boolean flag in `BudgetController.java`:
  ```java
  updatingSwitch = true;
  rolloverSwitch.setChecked(summary.rolloverEnabled);
  updatingSwitch = false;
  ```
  **Why do we need `updatingSwitch`?** Calling `rolloverSwitch.setChecked(...)` triggers `OnCheckedChangeListener`. Without that flag, `refresh()` would accidentally trigger a database write and an infinite refresh loop!
- **Rollover Math (`BudgetCalculator.java`)**:
  ```java
  public static long computeRolloverMillimes(long previousLimitMillimes, long previousSpentMillimes) {
      if (previousLimitMillimes <= 0) {
          return 0L;
      }
      return Math.max(0L, previousLimitMillimes - Math.max(0L, previousSpentMillimes));
  }
  ```
  If last month's limit was `500.000 TND` and you spent `420.000 TND`, `80.000 TND` carries over. If you overspent (`550.000 TND`), `Math.max(0L, ...)` prevents subtracting from this month's budget!
- **Color-Coded Warnings**: Progress bars turn **emerald** (`<80%`), **amber** (`80%–99%`), or **red** (`>=100%`) automatically via `getProgressColor(displayPercent)`.

---

### 3.7 XML Layouts, Design System & Animations (`app/src/main/res/`)

- **Responsive Scrolling**: Each screen places its body inside a `ScrollView` (`fillViewport="true"`) constrained above the pinned `view_bottom_navigation.xml` (`ConstraintLayout`), so nothing clips on small phones.
- **Reusable Layouts**: `view_bottom_navigation.xml` and `view_subscreen_header.xml` are included via `<include>` across screens instead of duplicating XML.
- **Tabular Numerics**: `Masroufi.AmountText` in `themes.xml` sets `android:fontFeatureSettings="tnum"` so digits (`0`–`9`) have equal width and numbers align neatly in columns.
- **Tactile Micro-Interactions**:
  - `res/animator/press_scale.xml` scales buttons/cards to `0.97` over `90ms` when `android:state_pressed="true"`, then springs back to `1.0` over `120ms`.
  - `res/drawable/ripple_pill_emerald.xml` & `ripple_pill_outlined.xml` provide Material `<ripple>` touch feedback.

---

## 4. Unit Tests (`app/src/test/java/com/masroufi/app/util/`)

Because we separated pure business math from Android UI classes, **JUnit 4** tests run directly on the JVM in seconds without needing an emulator:

- **`CurrencyUtilsTest.java`**: Verifies parsing `"12.5"`, `"1,250.000"`, `"5,25"`, rejecting negatives/invalid text, formatting `3` decimal places, and `•••••• TND` masking.
- **`DateUtilsTest.java`**: Verifies `shiftMonthKey` across year boundaries (`"2026-01"` -> `"2025-12"`), Today/Yesterday adjacent 24h ranges, `formatShortDay`, and `getDaysRemainingInMonth`.
- **`BudgetCalculatorTest.java`**: Verifies rollover surplus, overspending clamping to `0`, and `100%` bar cap vs uncapped display `%`.
- **`InsightsCalculatorTest.java`**: Verifies Daily Safe-to-Spend division, Month-over-Month `%` formatting, and Income vs Expense share ratio.
- **`SummaryFormatterTest.java`**: Verifies the shareable text report contains balances, wallets, and formatted transactions.

---

## 5. Professor Defense Q&A Cheat Sheet (For Your Binôme!)

Here are **12 likely questions** a mobile development professor will ask during your presentation, with crisp answers:

1. **Q: Why did you choose Java + XML Views instead of Jetpack Compose?**
   *A:* Standard Android XML with `ConstraintLayout` and Material Components (`1.12.0`) gives full explicit control over `View` lifecycles, custom `Canvas` views, and lightweight APK size without Compose compiler overhead.

2. **Q: Why use `SQLiteOpenHelper` instead of `SharedPreferences` or Room?**
   *A:* `SharedPreferences` is only good for tiny key-value pairs (we use it solely for the Eye hide/show boolean). Financial data is relational—transactions belong to wallets (`FOREIGN KEY`), need date-range `SUM()` aggregations, and require atomic transfers (`beginTransaction()`). `SQLiteOpenHelper` gives full SQL relational integrity directly from the Android SDK with zero extra library dependencies.

3. **Q: Why store money as `long` millimes instead of `double`?**
   *A:* Floating-point `double` causes binary precision errors (e.g., `0.1 + 0.2 != 0.3`). Storing integer millimes (`1 TND = 1000 millimes`) and parsing inputs via `BigDecimal` guarantees exact arithmetic to the millime.

4. **Q: What happens if the app crashes in the middle of transferring money between two wallets?**
   *A:* It is safe because `transferBetweenWallets()` wraps both balance updates and both history inserts inside `db.beginTransaction()` ... `db.setTransactionSuccessful()` ... `finally { db.endTransaction(); }`. If anything fails before `setTransactionSuccessful()`, SQLite automatically rolls back all changes.

5. **Q: How do you prevent SQL injection in the Transactions search bar?**
   *A:* Every query in `MasroufiDbHelper` uses parameterized placeholders (`?`) and a `String[]` selection-arguments array (`t.note LIKE ? COLLATE NOCASE`), never raw string concatenation.

6. **Q: What happens to transactions when a user deletes a wallet?**
   *A:* We enabled `db.setForeignKeyConstraintsEnabled(true)` in `onConfigure` and defined `FOREIGN KEY(wallet_id) REFERENCES wallets(id) ON DELETE CASCADE`. Deleting a wallet automatically deletes its transactions cleanly, and our UI prevents deleting the last remaining wallet.

7. **Q: How did you migrate the database when adding Savings Goals without losing user data?**
   *A:* We incremented `DB_VERSION` from `1` to `2` and inside `onUpgrade()` checked `if (oldVersion < 2)` to run `CREATE TABLE IF NOT EXISTS savings_goals (...)`, preserving existing tables.

8. **Q: How is the code structured so it doesn't all pile up in `MainActivity`?**
   *A:* `MainActivity` acts as the screen host and dependency coordinator, while each screen has its own controller (`OverviewController`, `WalletsController`, `BudgetController`) communicating back through `HostCallbacks` interfaces. Shared row rendering lives in `TransactionListBinder`, and pure math lives in `util/` classes.

9. **Q: How does the Undo button work after deleting a transaction?**
   *A:* When deleting, we keep the immutable `Transaction` object in scope inside the `Snackbar` `"UNDO"` click listener. Tapping `UNDO` re-inserts the exact `walletId`, `type`, `amountMillimes`, `category`, `note`, and `timestampMs` via `db.addTransaction(...)` and refreshes all screens.

10. **Q: How did you build the Dashboard Donut chart?**
    *A:* We subclassed `android.view.View` in `SpendingRingView.java` and overrode `onDraw(Canvas)`. It draws a background ring, loops over `CategoryStats` calling `canvas.drawArc(...)` starting at `-90°` (12 o'clock) with a `2.5°` visual gap between categories, and draws the centered monthly total scaled by screen `density`.

11. **Q: How does `Rollover unused budget` calculate the bonus?**
    *A:* In `BudgetCalculator.computeRolloverMillimes()`, it subtracts last month's spending from last month's limit and clamps at `0` (`Math.max(0L, prevLimit - prevSpent)`). That way leftover savings boost the next month, while overspending never penalizes the next month.

12. **Q: How did you test the app?**
    *A:* Two layers: (1) automated JVM unit tests with JUnit 4 (`./gradlew testDebugUnitTest`) covering currency parsing/formatting, calendar date math, budget rollover/progress, insights math, and summary formatting; and (2) live end-to-end testing on an Android `Pixel_6` emulator inspecting UI behavior and `logcat`.

---

## 6. How to Open, Build, Test, and Run in Android Studio

1. Open **Android Studio** and select **Open** -> `/home/tbk/Projects/projectdev`.
2. Wait for **Gradle Sync** to finish.
   - *Tip*: This project targets Java 17 bytecode. If your system PATH uses a newer JDK (like Java 27), set Android Studio's **Gradle JDK** to the embedded **jbr** (`Settings -> Build, Execution, Deployment -> Build Tools -> Gradle -> Gradle JDK`).
3. Choose an emulator (e.g., **Pixel 6**) or a USB-connected phone and press **Run (`▶`)**.

### Terminal Commands

```bash
# 1. Run all JUnit unit tests
JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest --offline

# 2. Build the debug APK
JAVA_HOME=/opt/android-studio/jbr ./gradlew assembleDebug --offline

# 3. Install and launch on an attached emulator/device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.masroufi.app/.MainActivity
```
