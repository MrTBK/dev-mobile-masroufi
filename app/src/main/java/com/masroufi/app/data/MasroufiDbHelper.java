package com.masroufi.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.masroufi.app.model.CategoryBudget;
import com.masroufi.app.model.CategoryStats;
import com.masroufi.app.model.MonthlyBudgetSummary;
import com.masroufi.app.model.SavingsGoal;
import com.masroufi.app.model.SpendingStats;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.model.Wallet;
import com.masroufi.app.util.BudgetCalculator;
import com.masroufi.app.util.Categories;
import com.masroufi.app.util.DateUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Masroufi's local SQLite notebook!
 * Every wallet, expense, income, transfer, and budget is saved safely on the phone
 * so nothing disappears when you close the app.
 */
public class MasroufiDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "masroufi.db";
    private static final int DB_VERSION = 2;

    private static final String TABLE_WALLETS = "wallets";
    private static final String TABLE_TRANSACTIONS = "transactions";
    private static final String TABLE_MONTHLY_BUDGETS = "monthly_budgets";
    private static final String TABLE_CATEGORY_BUDGETS = "category_budgets";
    private static final String TABLE_SAVINGS_GOALS = "savings_goals";

    private static final long STARTER_WALLET_BALANCE = 1250000L; // 1,250.000 TND

    public MasroufiDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_WALLETS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "balance_millimes INTEGER NOT NULL, "
                + "color_index INTEGER NOT NULL DEFAULT 0, "
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_TRANSACTIONS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "wallet_id INTEGER NOT NULL, "
                + "type TEXT NOT NULL, "
                + "amount_millimes INTEGER NOT NULL, "
                + "category TEXT NOT NULL, "
                + "note TEXT NOT NULL, "
                + "timestamp_ms INTEGER NOT NULL, "
                + "FOREIGN KEY(wallet_id) REFERENCES " + TABLE_WALLETS + "(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + TABLE_MONTHLY_BUDGETS + " ("
                + "month_key TEXT PRIMARY KEY, "
                + "limit_millimes INTEGER NOT NULL, "
                + "rollover_enabled INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE " + TABLE_CATEGORY_BUDGETS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "month_key TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "limit_millimes INTEGER NOT NULL, "
                + "UNIQUE(month_key, category))");

        db.execSQL("CREATE TABLE " + TABLE_SAVINGS_GOALS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "target_millimes INTEGER NOT NULL, "
                + "saved_millimes INTEGER NOT NULL DEFAULT 0, "
                + "created_at INTEGER NOT NULL)");

        seedStarterWallet(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SAVINGS_GOALS + " ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "title TEXT NOT NULL, "
                    + "target_millimes INTEGER NOT NULL, "
                    + "saved_millimes INTEGER NOT NULL DEFAULT 0, "
                    + "created_at INTEGER NOT NULL)");
        }
    }

    private void seedStarterWallet(SQLiteDatabase db) {
        ContentValues values = new ContentValues();
        values.put("name", "Cash");
        values.put("balance_millimes", STARTER_WALLET_BALANCE);
        values.put("color_index", 0);
        values.put("created_at", System.currentTimeMillis());
        db.insert(TABLE_WALLETS, null, values);
    }

    // -------------------------------------------------------------------------
    // WALLETS
    // -------------------------------------------------------------------------

    public List<Wallet> getAllWallets() {
        List<Wallet> wallets = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, name, balance_millimes, color_index, created_at FROM "
                        + TABLE_WALLETS + " ORDER BY id ASC", null)) {
            while (c.moveToNext()) {
                wallets.add(new Wallet(
                        c.getLong(0),
                        c.getString(1),
                        c.getLong(2),
                        c.getInt(3),
                        c.getLong(4)
                ));
            }
        }
        return wallets;
    }

    public long getTotalBalanceMillimes(long walletIdFilter) {
        SQLiteDatabase db = getReadableDatabase();
        String sql = walletIdFilter > 0
                ? "SELECT COALESCE(SUM(balance_millimes), 0) FROM " + TABLE_WALLETS + " WHERE id = ?"
                : "SELECT COALESCE(SUM(balance_millimes), 0) FROM " + TABLE_WALLETS;
        String[] args = walletIdFilter > 0 ? new String[]{String.valueOf(walletIdFilter)} : null;
        try (Cursor c = db.rawQuery(sql, args)) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    public long addWallet(String name, long initialBalanceMillimes, int colorIndex) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("name", name.trim());
        values.put("balance_millimes", initialBalanceMillimes);
        values.put("color_index", colorIndex);
        values.put("created_at", System.currentTimeMillis());
        return db.insert(TABLE_WALLETS, null, values);
    }

    public void updateWallet(long walletId, String name, long newBalanceMillimes, int colorIndex) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("name", name.trim());
        values.put("balance_millimes", newBalanceMillimes);
        values.put("color_index", colorIndex);
        db.update(TABLE_WALLETS, values, "id = ?", new String[]{String.valueOf(walletId)});
    }

    public boolean deleteWallet(long walletId) {
        SQLiteDatabase db = getWritableDatabase();
        if (getAllWallets().size() <= 1) {
            return false;
        }
        int rows = db.delete(TABLE_WALLETS, "id = ?", new String[]{String.valueOf(walletId)});
        return rows > 0;
    }

    public boolean transferBetweenWallets(
            long fromWalletId,
            long toWalletId,
            long amountMillimes,
            String note
    ) {
        if (fromWalletId == toWalletId || amountMillimes <= 0) {
            return false;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            String safeNote = (note == null || note.trim().isEmpty()) ? "Wallet transfer" : note.trim();

            adjustWalletBalance(db, fromWalletId, -amountMillimes);
            adjustWalletBalance(db, toWalletId, amountMillimes);

            insertTransactionRow(db, fromWalletId, Transaction.TYPE_TRANSFER_OUT,
                    amountMillimes, Categories.CATEGORY_TRANSFER, safeNote, now);
            insertTransactionRow(db, toWalletId, Transaction.TYPE_TRANSFER_IN,
                    amountMillimes, Categories.CATEGORY_TRANSFER, safeNote, now);

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    // -------------------------------------------------------------------------
    // TRANSACTIONS
    // -------------------------------------------------------------------------

    public long addTransaction(
            long walletId,
            String type,
            long amountMillimes,
            String category,
            String note,
            long timestampMs
    ) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long delta = Transaction.TYPE_INCOME.equals(type) ? amountMillimes : -amountMillimes;
            adjustWalletBalance(db, walletId, delta);
            long id = insertTransactionRow(db, walletId, type, amountMillimes, category,
                    note == null ? "" : note.trim(), timestampMs);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public void updateTransaction(
            long txId,
            long newWalletId,
            String newType,
            long newAmountMillimes,
            String newCategory,
            String newNote,
            long newTimestampMs
    ) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Transaction existing = getTransactionById(db, txId);
            if (existing != null) {
                long oldDelta = existing.isIncome() || Transaction.TYPE_TRANSFER_IN.equals(existing.type)
                        ? existing.amountMillimes : -existing.amountMillimes;
                adjustWalletBalance(db, existing.walletId, -oldDelta);

                long newDelta = Transaction.TYPE_INCOME.equals(newType)
                        ? newAmountMillimes : -newAmountMillimes;
                adjustWalletBalance(db, newWalletId, newDelta);

                ContentValues values = new ContentValues();
                values.put("wallet_id", newWalletId);
                values.put("type", newType);
                values.put("amount_millimes", newAmountMillimes);
                values.put("category", newCategory);
                values.put("note", newNote == null ? "" : newNote.trim());
                values.put("timestamp_ms", newTimestampMs);
                db.update(TABLE_TRANSACTIONS, values, "id = ?", new String[]{String.valueOf(txId)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void deleteTransaction(long txId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Transaction existing = getTransactionById(db, txId);
            if (existing != null) {
                long appliedDelta = existing.isIncome() || Transaction.TYPE_TRANSFER_IN.equals(existing.type)
                        ? existing.amountMillimes : -existing.amountMillimes;
                adjustWalletBalance(db, existing.walletId, -appliedDelta);
                db.delete(TABLE_TRANSACTIONS, "id = ?", new String[]{String.valueOf(txId)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Transaction> getTransactions(
            long walletIdFilter,
            String categoryFilter,
            String typeFilter
    ) {
        return getTransactions(walletIdFilter, categoryFilter, typeFilter, "");
    }

    public List<Transaction> getTransactions(
            long walletIdFilter,
            String categoryFilter,
            String typeFilter,
            String searchQuery
    ) {
        List<Transaction> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT t.id, t.wallet_id, w.name, t.type, t.amount_millimes, t.category, t.note, t.timestamp_ms "
                        + "FROM " + TABLE_TRANSACTIONS + " t "
                        + "INNER JOIN " + TABLE_WALLETS + " w ON t.wallet_id = w.id WHERE 1=1");
        List<String> args = new ArrayList<>();

        if (walletIdFilter > 0) {
            sql.append(" AND t.wallet_id = ?");
            args.add(String.valueOf(walletIdFilter));
        }
        if (categoryFilter != null && !categoryFilter.isEmpty()) {
            sql.append(" AND t.category = ?");
            args.add(categoryFilter);
        }
        if (typeFilter != null && !typeFilter.isEmpty()) {
            sql.append(" AND t.type = ?");
            args.add(typeFilter);
        } else {
            // Overview feed focuses on expenses & income (transfers stay in wallet history).
            sql.append(" AND t.type IN (?, ?)");
            args.add(Transaction.TYPE_EXPENSE);
            args.add(Transaction.TYPE_INCOME);
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String like = "%" + searchQuery.trim() + "%";
            sql.append(" AND (t.note LIKE ? COLLATE NOCASE OR t.category LIKE ? COLLATE NOCASE OR w.name LIKE ? COLLATE NOCASE)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY t.timestamp_ms DESC, t.id DESC");

        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                list.add(readTransaction(c));
            }
        }
        return list;
    }

    public List<Transaction> getWalletHistory(long walletId) {
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT t.id, t.wallet_id, w.name, t.type, t.amount_millimes, t.category, t.note, t.timestamp_ms "
                + "FROM " + TABLE_TRANSACTIONS + " t "
                + "INNER JOIN " + TABLE_WALLETS + " w ON t.wallet_id = w.id "
                + "WHERE t.wallet_id = ? ORDER BY t.timestamp_ms DESC, t.id DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(walletId)})) {
            while (c.moveToNext()) {
                list.add(readTransaction(c));
            }
        }
        return list;
    }

    // -------------------------------------------------------------------------
    // STATISTICS & DASHBOARD
    // -------------------------------------------------------------------------

    public SpendingStats getSpendingStats(long walletIdFilter, long nowMs) {
        SQLiteDatabase db = getReadableDatabase();
        long[] today = DateUtils.getTodayRangeMs(nowMs);
        long[] yesterday = DateUtils.getYesterdayRangeMs(nowMs);
        long[] thisWeek = DateUtils.getThisWeekRangeMs(nowMs);
        long[] lastWeek = DateUtils.getLastWeekRangeMs(nowMs);
        long[] thisMonth = DateUtils.getThisMonthRangeMs(nowMs);
        long[] lastMonth = DateUtils.getLastMonthRangeMs(nowMs);

        return new SpendingStats(
                sumExpensesInRange(db, walletIdFilter, today[0], today[1]),
                sumExpensesInRange(db, walletIdFilter, yesterday[0], yesterday[1]),
                sumExpensesInRange(db, walletIdFilter, thisWeek[0], thisWeek[1]),
                sumExpensesInRange(db, walletIdFilter, lastWeek[0], lastWeek[1]),
                sumExpensesInRange(db, walletIdFilter, thisMonth[0], thisMonth[1]),
                sumExpensesInRange(db, walletIdFilter, lastMonth[0], lastMonth[1])
        );
    }

    public List<CategoryStats> getCategoryBreakdown(long walletIdFilter, long startMs, long endMs) {
        List<CategoryStats> items = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        StringBuilder sql = new StringBuilder(
                "SELECT category, COALESCE(SUM(amount_millimes), 0) AS total "
                        + "FROM " + TABLE_TRANSACTIONS
                        + " WHERE type = ? AND timestamp_ms >= ? AND timestamp_ms < ?");
        List<String> args = new ArrayList<>();
        args.add(Transaction.TYPE_EXPENSE);
        args.add(String.valueOf(startMs));
        args.add(String.valueOf(endMs));

        if (walletIdFilter > 0) {
            sql.append(" AND wallet_id = ?");
            args.add(String.valueOf(walletIdFilter));
        }
        sql.append(" GROUP BY category ORDER BY total DESC");

        long grandTotal = 0L;
        List<String> cats = new ArrayList<>();
        List<Long> totals = new ArrayList<>();
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                String cat = c.getString(0);
                long val = c.getLong(1);
                cats.add(cat);
                totals.add(val);
                grandTotal += val;
            }
        }
        for (int i = 0; i < cats.size(); i++) {
            int pct = grandTotal > 0 ? (int) Math.round((totals.get(i) * 100.0) / grandTotal) : 0;
            items.add(new CategoryStats(cats.get(i), totals.get(i), pct));
        }
        return items;
    }

    public long getIncomeInRange(long walletIdFilter, long startMs, long endMs) {
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(amount_millimes), 0) FROM " + TABLE_TRANSACTIONS
                        + " WHERE type = ? AND timestamp_ms >= ? AND timestamp_ms < ?");
        List<String> args = new ArrayList<>();
        args.add(Transaction.TYPE_INCOME);
        args.add(String.valueOf(startMs));
        args.add(String.valueOf(endMs));

        if (walletIdFilter > 0) {
            sql.append(" AND wallet_id = ?");
            args.add(String.valueOf(walletIdFilter));
        }
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    // -------------------------------------------------------------------------
    // SAVINGS GOALS
    // -------------------------------------------------------------------------

    public List<SavingsGoal> getAllSavingsGoals() {
        List<SavingsGoal> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, title, target_millimes, saved_millimes, created_at FROM "
                        + TABLE_SAVINGS_GOALS + " ORDER BY id DESC", null)) {
            while (c.moveToNext()) {
                list.add(new SavingsGoal(
                        c.getLong(0),
                        c.getString(1),
                        c.getLong(2),
                        c.getLong(3),
                        c.getLong(4)
                ));
            }
        }
        return list;
    }

    public long addSavingsGoal(String title, long targetMillimes, long savedMillimes) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", title.trim());
        values.put("target_millimes", targetMillimes);
        values.put("saved_millimes", Math.max(0L, savedMillimes));
        values.put("created_at", System.currentTimeMillis());
        return db.insert(TABLE_SAVINGS_GOALS, null, values);
    }

    public void updateSavingsGoal(long id, String title, long targetMillimes, long savedMillimes) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", title.trim());
        values.put("target_millimes", targetMillimes);
        values.put("saved_millimes", Math.max(0L, savedMillimes));
        db.update(TABLE_SAVINGS_GOALS, values, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteSavingsGoal(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_SAVINGS_GOALS, "id = ?", new String[]{String.valueOf(id)});
    }

    public void topUpSavingsGoal(long goalId, long amountMillimes, long fromWalletId) {
        if (amountMillimes <= 0) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE " + TABLE_SAVINGS_GOALS
                            + " SET saved_millimes = saved_millimes + ? WHERE id = ?",
                    new Object[]{amountMillimes, goalId});
            if (fromWalletId > 0) {
                adjustWalletBalance(db, fromWalletId, -amountMillimes);
                insertTransactionRow(db, fromWalletId, Transaction.TYPE_TRANSFER_OUT,
                        amountMillimes, Categories.CATEGORY_TRANSFER,
                        "Saved to goal", System.currentTimeMillis());
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // -------------------------------------------------------------------------
    // BUDGETS
    // -------------------------------------------------------------------------

    public MonthlyBudgetSummary getMonthlyBudgetSummary(String monthKey) {
        SQLiteDatabase db = getReadableDatabase();
        long baseLimit = 0L;
        boolean rollover = false;

        try (Cursor c = db.rawQuery(
                "SELECT limit_millimes, rollover_enabled FROM " + TABLE_MONTHLY_BUDGETS
                        + " WHERE month_key = ?", new String[]{monthKey})) {
            if (c.moveToFirst()) {
                baseLimit = c.getLong(0);
                rollover = c.getInt(1) == 1;
            }
        }

        long[] monthRange = DateUtils.getMonthRangeMs(monthKey);
        long spentThisMonth = sumExpensesInRange(db, 0L, monthRange[0], monthRange[1]);

        long rolloverAdded = 0L;
        if (rollover && baseLimit > 0) {
            String prevKey = DateUtils.shiftMonthKey(monthKey, -1);
            long prevLimit = 0L;
            try (Cursor c = db.rawQuery(
                    "SELECT limit_millimes FROM " + TABLE_MONTHLY_BUDGETS
                            + " WHERE month_key = ?", new String[]{prevKey})) {
                if (c.moveToFirst()) {
                    prevLimit = c.getLong(0);
                }
            }
            long[] prevRange = DateUtils.getMonthRangeMs(prevKey);
            long prevSpent = sumExpensesInRange(db, 0L, prevRange[0], prevRange[1]);
            rolloverAdded = BudgetCalculator.computeRolloverMillimes(prevLimit, prevSpent);
        }

        return new MonthlyBudgetSummary(monthKey, baseLimit, rollover, rolloverAdded, spentThisMonth);
    }

    public void setMonthlyBudget(String monthKey, long limitMillimes) {
        SQLiteDatabase db = getWritableDatabase();
        MonthlyBudgetSummary current = getMonthlyBudgetSummary(monthKey);
        ContentValues values = new ContentValues();
        values.put("month_key", monthKey);
        values.put("limit_millimes", limitMillimes);
        values.put("rollover_enabled", current.rolloverEnabled ? 1 : 0);
        db.insertWithOnConflict(TABLE_MONTHLY_BUDGETS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void setRolloverEnabled(String monthKey, boolean enabled) {
        SQLiteDatabase db = getWritableDatabase();
        MonthlyBudgetSummary current = getMonthlyBudgetSummary(monthKey);
        ContentValues values = new ContentValues();
        values.put("month_key", monthKey);
        values.put("limit_millimes", current.baseLimitMillimes);
        values.put("rollover_enabled", enabled ? 1 : 0);
        db.insertWithOnConflict(TABLE_MONTHLY_BUDGETS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<CategoryBudget> getCategoryBudgets(String monthKey) {
        List<CategoryBudget> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        long[] range = DateUtils.getMonthRangeMs(monthKey);

        try (Cursor c = db.rawQuery(
                "SELECT id, month_key, category, limit_millimes FROM " + TABLE_CATEGORY_BUDGETS
                        + " WHERE month_key = ? ORDER BY category ASC", new String[]{monthKey})) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String cat = c.getString(2);
                long limit = c.getLong(3);
                long spent = sumCategoryExpensesInRange(db, cat, range[0], range[1]);
                list.add(new CategoryBudget(id, monthKey, cat, limit, spent));
            }
        }
        return list;
    }

    public void upsertCategoryBudget(String monthKey, String category, long limitMillimes) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("month_key", monthKey);
        values.put("category", category);
        values.put("limit_millimes", limitMillimes);
        db.insertWithOnConflict(TABLE_CATEGORY_BUDGETS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void deleteCategoryBudget(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_CATEGORY_BUDGETS, "id = ?", new String[]{String.valueOf(id)});
    }

    public int copyBudgetsFromPreviousMonth(String targetMonthKey) {
        String prevKey = DateUtils.shiftMonthKey(targetMonthKey, -1);
        SQLiteDatabase db = getWritableDatabase();
        int copied = 0;

        db.beginTransaction();
        try {
            MonthlyBudgetSummary prevMonthly = getMonthlyBudgetSummary(prevKey);
            if (prevMonthly.baseLimitMillimes > 0) {
                setMonthlyBudget(targetMonthKey, prevMonthly.baseLimitMillimes);
                copied++;
            }

            try (Cursor c = db.rawQuery(
                    "SELECT category, limit_millimes FROM " + TABLE_CATEGORY_BUDGETS
                            + " WHERE month_key = ?", new String[]{prevKey})) {
                while (c.moveToNext()) {
                    ContentValues values = new ContentValues();
                    values.put("month_key", targetMonthKey);
                    values.put("category", c.getString(0));
                    values.put("limit_millimes", c.getLong(1));
                    db.insertWithOnConflict(TABLE_CATEGORY_BUDGETS, null, values,
                            SQLiteDatabase.CONFLICT_REPLACE);
                    copied++;
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return copied;
    }

    public void resetAllData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_TRANSACTIONS, null, null);
            db.delete(TABLE_CATEGORY_BUDGETS, null, null);
            db.delete(TABLE_MONTHLY_BUDGETS, null, null);
            db.delete(TABLE_SAVINGS_GOALS, null, null);
            db.delete(TABLE_WALLETS, null, null);
            seedStarterWallet(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // -------------------------------------------------------------------------
    // INTERNAL HELPERS
    // -------------------------------------------------------------------------

    private void adjustWalletBalance(SQLiteDatabase db, long walletId, long deltaMillimes) {
        db.execSQL("UPDATE " + TABLE_WALLETS
                        + " SET balance_millimes = balance_millimes + ? WHERE id = ?",
                new Object[]{deltaMillimes, walletId});
    }

    private long insertTransactionRow(
            SQLiteDatabase db,
            long walletId,
            String type,
            long amountMillimes,
            String category,
            String note,
            long timestampMs
    ) {
        ContentValues values = new ContentValues();
        values.put("wallet_id", walletId);
        values.put("type", type);
        values.put("amount_millimes", amountMillimes);
        values.put("category", category);
        values.put("note", note);
        values.put("timestamp_ms", timestampMs);
        return db.insert(TABLE_TRANSACTIONS, null, values);
    }

    private Transaction getTransactionById(SQLiteDatabase db, long txId) {
        String sql = "SELECT t.id, t.wallet_id, w.name, t.type, t.amount_millimes, t.category, t.note, t.timestamp_ms "
                + "FROM " + TABLE_TRANSACTIONS + " t "
                + "INNER JOIN " + TABLE_WALLETS + " w ON t.wallet_id = w.id WHERE t.id = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(txId)})) {
            return c.moveToFirst() ? readTransaction(c) : null;
        }
    }

    private Transaction readTransaction(Cursor c) {
        return new Transaction(
                c.getLong(0),
                c.getLong(1),
                c.getString(2),
                c.getString(3),
                c.getLong(4),
                c.getString(5),
                c.getString(6),
                c.getLong(7)
        );
    }

    private long sumExpensesInRange(SQLiteDatabase db, long walletIdFilter, long startMs, long endMs) {
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(amount_millimes), 0) FROM " + TABLE_TRANSACTIONS
                        + " WHERE type = ? AND timestamp_ms >= ? AND timestamp_ms < ?");
        List<String> args = new ArrayList<>();
        args.add(Transaction.TYPE_EXPENSE);
        args.add(String.valueOf(startMs));
        args.add(String.valueOf(endMs));

        if (walletIdFilter > 0) {
            sql.append(" AND wallet_id = ?");
            args.add(String.valueOf(walletIdFilter));
        }

        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    private long sumCategoryExpensesInRange(
            SQLiteDatabase db,
            String category,
            long startMs,
            long endMs
    ) {
        String sql = "SELECT COALESCE(SUM(amount_millimes), 0) FROM " + TABLE_TRANSACTIONS
                + " WHERE type = ? AND category = ? AND timestamp_ms >= ? AND timestamp_ms < ?";
        try (Cursor c = db.rawQuery(sql, new String[]{
                Transaction.TYPE_EXPENSE,
                category,
                String.valueOf(startMs),
                String.valueOf(endMs)
        })) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }
}
