# Masroufi — The Complete Guide (Explained Simply!)

Welcome to **Masroufi**! Imagine Masroufi is a **smart digital piggy bank** on your Android phone. It helps you answer three big questions every day:
1. **How much money do I have right now, and what did I spend?** (**Overview** screen)
2. **Where is my money kept?** (In my pocket **Cash**? On a **Bank Card**?) (**Wallets** screen)
3. **Am I staying under my monthly spending limit?** (**Budget** screen)

---

## 1. The Big Picture: How an Android App Works

Think of building an Android app like building a **robot toy**:

- **XML files (`app/src/main/res/layout/`) = The Body & Stickers.**
  XML tells the phone *where* to draw buttons, cards, colors, and text. It does not think—it just looks pretty!
- **Java files (`app/src/main/java/com/masroufi/app/`) = The Brain.**
  Java listens when you tap a button, does the math, and tells the XML screen what new numbers to show.
- **SQLite (`MasroufiDbHelper.java`) = The Forever Notebook.**
  Normal variables forget everything when you close the app. SQLite writes every wallet, expense, and budget into a tiny database file (`masroufi.db`) inside your phone so it remembers everything tomorrow!
- **SharedPreferences (`masroufi_prefs`) = Sticky Note.**
  A tiny sticky note used for one quick setting: *"Did the user tap the Eye button to hide money numbers?"*

---

## 2. The Secret Trick for Tunisian Dinars (`TND` and Millimes)

In Tunisia, **1 Dinar (`1.000 TND`) = 1,000 Millimes**.

Computers sometimes make tiny mistakes with decimal numbers like `0.1 + 0.2 = 0.30000000000000004`!
To avoid decimal bugs completely, Masroufi uses a clever trick in [`CurrencyUtils.java`](app/src/main/java/com/masroufi/app/util/CurrencyUtils.java):
- Inside the database, we store **whole millimes** (`long` integers).
- Example: `1,250.000 TND` is stored as `1250000` millimes.
- Example: `4.500 TND` for a sandwich is stored as `4500` millimes.
- When it is time to show it on the screen, `CurrencyUtils.formatTnd(...)` divides by `1,000` and prints `4.500 TND` cleanly!

---

## 3. Tour of the 3 Screens

### Screen 1: Overview (`screen_overview.xml` + `OverviewController.java`)
This is your home base!
- **Top Tabs (`Transactions` / `Dashboard`)**:
  - **Transactions** shows your list of every expense and income with **matching category icons & color badges** (a fork for Food, car for Transport, lightning bolt for Bills, bag for Shopping!). Tap any row to **edit** or **delete** it—and if you delete by accident, tap **UNDO** on the bottom bar!
  - **Dashboard** shows an **Income vs Expenses** bar (`In`, `Out`, `Net`), a **Month-over-Month trend** (`20% less than last month`!), a colorful **Donut Ring Chart (`SpendingRingView.java`)**, and matching colored progress bars underneath.
- **Today Spent, Your Balance & Safe-to-Spend**:
  - Shows how much you spent today in red (`− 0.000 TND`) and your total money across wallets.
  - Once you set a Monthly Budget, a **`Safe/day`** pill appears automatically—it divides your leftover budget by the days left in the month so you know your daily allowance!
  - Tap the **Eye icon** to hide or show amounts (`•••••• TND`) if someone is peeking at your phone!
  - Tap **`Wallets (1)`** to look at one specific wallet or all wallets together.
- **6 Time Boxes**: `Today`, `Yesterday`, `This week`, `Last week`, `This month`, `Last month` are calculated automatically from your saved transactions.
- **Search, Filters & Share**:
  - **Search box** (appears once you add a transaction): type `"Lunch"` or `"Food"` to find matching transactions right away.
  - **Filters button**: Filter your list by **Wallet**, **Category**, or **Type** (Expenses only / Income only).
  - **Share button**: Creates a clean text report (`SummaryFormatter.java`) you can send to family or save in Notes.
- **`+` Center Button & `Add expense` Button**: Opens a popup form where you can pick **Expense** or **Income**, tap a **quick amount chip (`5`, `10`, `20`, `50 TND`)** or type any number, choose the **Date** (`Today`, `Yesterday`, or `Pick date` on a calendar!), pick a wallet & category, and tap **Save**.

### Smooth Animations & Tactile Feel
- Buttons and cards gently **shrink a tiny bit (`0.97x`)** when pressed (`res/animator/press_scale.xml`) and show a soft water **ripple** (`ripple_pill_emerald.xml`), just like real-world fintech apps.
- Switching between Overview, Wallets, and Budget slides and fades smoothly (`MainActivity.java`).

### Screen 2: Wallets (`screen_wallets.xml` + `WalletsController.java`)
Think of wallets as **different jars or pockets** for your money.
- On your very first launch, Masroufi creates one starter wallet called **Cash** with `1,250.000 TND`.
- **Add Wallet (`+ Add wallet`)**: Create new wallets (like `Savings`, `Bank Card`, or `Pocket Money`) and pick a card color (`Mint Green`, `Sky Blue`, `Warm Sand`, `Soft Slate`).
- **Tap a Wallet Card**: Selects that wallet and updates the **History** list underneath to show only what happened inside that wallet.
- **Pencil Icon on a Card**: Rename the wallet, fix its balance, or delete it (Masroufi always keeps at least 1 wallet so you never get stuck).
- **Transfer Button**: Appears automatically once you have **2 or more wallets**. Lets you move money from one wallet to another—subtracting from the first and adding to the second in one safe step!
- **Savings Goals (`+ New goal` & `+ Top up`)**: Save for something special (like `"New Bike"` or `"Laptop"`). Tap **`+ Top up`** to add money to your goal, and optionally take that money straight out of one of your wallets!
- **Back Arrow (`←`)**: Takes you right back to Overview.

### Screen 3: Budget (`screen_budget.xml` + `BudgetController.java`)
A budget is a **safety fence** so you don't accidentally spend too much in one month.
- **Month Arrows (`<` and `>`)**: Switch between months (like `October 2026`, `November 2026`, `December 2026`).
- **Monthly Budget (`Set budget` or Pencil FAB)**: Pick your overall spending limit for the month. A bar shows how much you spent and how much is left:
  - **Green** = Safe (under 80% used)
  - **Amber/Orange** = Careful! (80% to 99% used)
  - **Red** = Over budget! (100%+ used)
- **Rollover Unused Budget Switch**:
  - Imagine your limit last month was `500.000 TND`, and you only spent `420.000 TND`. You saved `80.000 TND`!
  - When this switch is **ON**, Masroufi carries that leftover `80.000 TND` into this month as a bonus!
- **Copy Last Month's Budgets**: One tap copies last month's monthly limit and all category limits into the current month so you don't have to re-type them.
- **Category Budgets (`+ Set category budget`)**: Set separate limits for categories like `Food` or `Transport`. Tap any category budget card to edit or delete it.

---

## 4. Map of Every Folder and File

```text
app/src/main/
├── AndroidManifest.xml                  -> App passport (app name, icon, starts MainActivity)
├── java/com/masroufi/app/
│   ├── MainActivity.java                -> App boss: loads DB, switches screens, handles Settings
│   ├── data/
│   │   └── MasroufiDbHelper.java        -> SQLite database (creates 4 tables + saves/loads data)
│   ├── model/                           -> Simple data boxes (what each item looks like in Java)
│   │   ├── Wallet.java
│   │   ├── Transaction.java
│   │   ├── CategoryBudget.java
│   │   ├── MonthlyBudgetSummary.java
│   │   ├── SavingsGoal.java
│   │   ├── CategoryStats.java
│   │   └── SpendingStats.java
│   ├── util/                            -> Helper tools (no screens, just smart math & lists)
│   │   ├── CurrencyUtils.java           -> Turns text into millimes & formats "1,250.000 TND"
│   │   ├── DateUtils.java               -> Finds Today, Yesterday, This Week, Days Left
│   │   ├── Categories.java              -> Category names, icons, and ring/badge colors
│   │   ├── BudgetCalculator.java        -> Rollover & progress-percentage math
│   │   ├── InsightsCalculator.java      -> Safe-to-Spend/day & Month-over-Month math
│   │   └── SummaryFormatter.java        -> Builds the shareable text report
│   └── ui/                              -> Screen helpers (connects buttons & lists to the DB)
│       ├── OverviewController.java      -> Powers Screen 1 (Overview, Search, Dashboard)
│       ├── WalletsController.java       -> Powers Screen 2 (Wallets & Transfers)
│       ├── BudgetController.java        -> Powers Screen 3 (Monthly & Category Budgets)
│       ├── SpendingRingView.java        -> Custom Canvas Donut Chart on the Dashboard tab
│       └── TransactionListBinder.java   -> Draws transaction cards with category icons
└── res/
    ├── animator/press_scale.xml         -> Makes buttons gently squish when tapped
    ├── drawable/                        -> Category icons, ripples, and rounded card shapes
    ├── mipmap-anydpi-v26/               -> App launcher icon on the phone home screen
    ├── values/                          -> Colors, spacing sizes, text strings, light theme
    └── layout/                          -> XML blueprints for screens, cards, and popup forms
        ├── activity_main.xml
        ├── screen_overview.xml
        ├── screen_wallets.xml
        ├── screen_budget.xml
        ├── view_bottom_navigation.xml
        ├── view_subscreen_header.xml
        ├── item_transaction.xml
        ├── item_dashboard_category.xml
        ├── item_wallet_card.xml
        ├── item_category_budget.xml
        ├── dialog_transaction.xml
        ├── dialog_wallet.xml
        ├── dialog_transfer.xml
        ├── dialog_budget_limit.xml
        └── dialog_filters.xml
```

Unit tests live in `app/src/test/java/com/masroufi/app/util/`:
- `CurrencyUtilsTest.java`
- `DateUtilsTest.java`
- `BudgetCalculatorTest.java`
- `InsightsCalculatorTest.java`
- `SummaryFormatterTest.java`

---

## 5. How the SQLite Database Tables Fit Together

Inside `MasroufiDbHelper.java`, there are **5 tables** (like 5 spreadsheets in one notebook):

1. **`wallets`**: `id`, `name`, `balance_millimes`, `color_index`, `created_at`
2. **`transactions`**: `id`, `wallet_id` (points to a wallet!), `type` (`EXPENSE`, `INCOME`, `TRANSFER_OUT`, `TRANSFER_IN`), `amount_millimes`, `category`, `note`, `timestamp_ms`
3. **`monthly_budgets`**: `month_key` (like `"2026-11"`), `limit_millimes`, `rollover_enabled` (`0` or `1`)
4. **`category_budgets`**: `id`, `month_key`, `category`, `limit_millimes`
5. **`savings_goals`**: `id`, `title`, `target_millimes`, `saved_millimes`, `created_at`

Whenever you add an expense in `MainActivity` / `OverviewController`:
1. `MasroufiDbHelper` opens a **database transaction** (meaning *"do BOTH steps together, or do neither if anything fails"*).
2. It subtracts the millimes from the wallet's `balance_millimes`.
3. It saves a new row in `transactions`.
4. All 3 screens refresh immediately so your balance, 6 time stats, Dashboard, Wallet history, and Budget progress bars all stay 100% in sync!

---

## 6. How to Open and Run Masroufi in Android Studio

1. Open **Android Studio** and click **Open** on this project folder (`/home/tbk/Projects/projectdev`).
2. Wait for **Gradle Sync** to finish.
   - *Important tip*: This project compiles with Java 17 bytecode. If your computer's system Java is very new (like Java 27), make sure Android Studio's **Gradle JDK** is set to **jbr-17 / Embedded JDK** (`Settings -> Build, Execution, Deployment -> Build Tools -> Gradle -> Gradle JDK`).
3. Pick an Android Emulator (like **Pixel 6**) or plug in a real Android phone with USB Debugging turned on.
4. Click the green **Run (`▶`)** button!

### Running from the Terminal (Command Line)

```bash
# 1. Run the JUnit math & date tests
JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest --offline

# 2. Build the debug APK file
JAVA_HOME=/opt/android-studio/jbr ./gradlew assembleDebug --offline

# 3. Install and launch on a running emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.masroufi.app/.MainActivity
```

---

## 7. Quick Checklist to Try Everything Inside the App

1. **Add an Expense**: Tap the big green **`+`** button -> choose `Expense`, type `25.500`, pick `Cash`, pick `Food`, type `"Lunch"` -> tap **Save**. Watch `Today Spent`, `Your balance`, and the 6 stats update immediately!
2. **Check the Dashboard**: Tap **Dashboard** at the top of Overview to see `Food: 100%`.
3. **Hide Your Balance**: Tap the **Eye** icon next to `Your balance` -> numbers turn into `•••••• TND`. Tap again to reveal them.
4. **Create a Second Wallet & Transfer**: Tap **Wallets** at the bottom -> tap **`+ Add wallet`** -> create `"Savings"` with `100.000 TND` -> tap **Transfer** to move `50.000 TND` from `Cash` to `Savings`.
5. **Set a Budget & Test Rollover**: Tap **Budget** at the bottom -> tap **Set budget** (`500.000 TND`) -> tap **`+ Set category budget`** (`Food` = `100.000 TND`) -> watch the progress bar fill up from your `"Lunch"` expense!
6. **Reset Anytime**: Tap the **Settings gear** icon in the top-right corner to hide/show balances or reset back to the starter `Cash` wallet.
