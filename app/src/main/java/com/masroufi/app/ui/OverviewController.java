package com.masroufi.app.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.masroufi.app.R;
import com.masroufi.app.data.MasroufiDbHelper;
import com.masroufi.app.model.CategoryStats;
import com.masroufi.app.model.MonthlyBudgetSummary;
import com.masroufi.app.model.SpendingStats;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.model.Wallet;
import com.masroufi.app.util.Categories;
import com.masroufi.app.util.CurrencyUtils;
import com.masroufi.app.util.DateUtils;
import com.masroufi.app.util.InsightsCalculator;
import com.masroufi.app.util.SummaryFormatter;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Controls Screen 1 (Overview): balance, 6 spending periods, Transactions vs Dashboard tabs,
 * live search, filters, sharing summary, and adding/editing/deleting expenses and income.
 */
public class OverviewController {

    public interface HostCallbacks {
        boolean isBalancesHidden();
        void toggleBalancesHidden();
        void onDataChanged();
        void onOpenSettings();
    }

    private final Context context;
    private final MasroufiDbHelper db;
    private final HostCallbacks host;
    private final View root;

    private final LinearLayout tabTransactions;
    private final LinearLayout tabDashboard;
    private final ImageView tabTransactionsIcon;
    private final TextView tabTransactionsLabel;
    private final ImageView tabDashboardIcon;
    private final TextView tabDashboardLabel;

    private final TextView todaySpentValue;
    private final TextView totalBalanceValue;
    private final TextView walletSelectorLabel;
    private final TextView safeToSpendPill;
    private final TextView statTodayValue;
    private final TextView statYesterdayValue;
    private final TextView statThisWeekValue;
    private final TextView statLastWeekValue;
    private final TextView statThisMonthValue;
    private final TextView statLastMonthValue;

    private final View transactionsSection;
    private final View dashboardSection;
    private final TextView dashNetText;
    private final TextView dashIncomeText;
    private final TextView dashExpenseText;
    private final LinearProgressIndicator dashIncomeExpenseBar;
    private final TextView dashTrendBadge;
    private final View dashboardRingCard;
    private final SpendingRingView dashboardRingView;
    private final TextView filtersLabel;
    private final TextView clearFilterChip;
    private final View searchTransactionsBar;
    private final EditText searchTransactionsInput;
    private final View btnClearSearch;
    private final LinearLayout transactionsListContainer;
    private final View emptyTransactionsState;
    private final LinearLayout dashboardBreakdownList;
    private final View dashboardEmptyHint;

    private boolean showingDashboard = false;
    private long selectedWalletFilterId = 0L; // 0 = all wallets
    private String selectedCategoryFilter = "";
    private String selectedTypeFilter = "";
    private String searchQuery = "";

    public OverviewController(
            Context context,
            View root,
            MasroufiDbHelper db,
            HostCallbacks host
    ) {
        this.context = context;
        this.root = root;
        this.db = db;
        this.host = host;

        tabTransactions = root.findViewById(R.id.tabTransactions);
        tabDashboard = root.findViewById(R.id.tabDashboard);
        tabTransactionsIcon = root.findViewById(R.id.tabTransactionsIcon);
        tabTransactionsLabel = root.findViewById(R.id.tabTransactionsLabel);
        tabDashboardIcon = root.findViewById(R.id.tabDashboardIcon);
        tabDashboardLabel = root.findViewById(R.id.tabDashboardLabel);

        todaySpentValue = root.findViewById(R.id.todaySpentValue);
        totalBalanceValue = root.findViewById(R.id.totalBalanceValue);
        walletSelectorLabel = root.findViewById(R.id.walletSelectorLabel);
        safeToSpendPill = root.findViewById(R.id.safeToSpendPill);
        statTodayValue = root.findViewById(R.id.statTodayValue);
        statYesterdayValue = root.findViewById(R.id.statYesterdayValue);
        statThisWeekValue = root.findViewById(R.id.statThisWeekValue);
        statLastWeekValue = root.findViewById(R.id.statLastWeekValue);
        statThisMonthValue = root.findViewById(R.id.statThisMonthValue);
        statLastMonthValue = root.findViewById(R.id.statLastMonthValue);

        transactionsSection = root.findViewById(R.id.transactionsSection);
        dashboardSection = root.findViewById(R.id.dashboardSection);
        dashNetText = root.findViewById(R.id.dashNetText);
        dashIncomeText = root.findViewById(R.id.dashIncomeText);
        dashExpenseText = root.findViewById(R.id.dashExpenseText);
        dashIncomeExpenseBar = root.findViewById(R.id.dashIncomeExpenseBar);
        dashTrendBadge = root.findViewById(R.id.dashTrendBadge);
        dashboardRingCard = root.findViewById(R.id.dashboardRingCard);
        dashboardRingView = root.findViewById(R.id.dashboardRingView);
        filtersLabel = root.findViewById(R.id.filtersLabel);
        clearFilterChip = root.findViewById(R.id.clearFilterChip);
        searchTransactionsBar = root.findViewById(R.id.searchTransactionsBar);
        searchTransactionsInput = root.findViewById(R.id.searchTransactionsInput);
        btnClearSearch = root.findViewById(R.id.btnClearSearch);
        transactionsListContainer = root.findViewById(R.id.transactionsListContainer);
        emptyTransactionsState = root.findViewById(R.id.emptyTransactionsState);
        dashboardBreakdownList = root.findViewById(R.id.dashboardBreakdownList);
        dashboardEmptyHint = root.findViewById(R.id.dashboardEmptyHint);

        bindClicks();
        updateTabVisuals(false);
    }

    private void bindClicks() {
        root.findViewById(R.id.overviewSettingsIcon).setOnClickListener(v -> host.onOpenSettings());
        root.findViewById(R.id.overviewQuickSettingsIcon).setOnClickListener(v -> host.onOpenSettings());
        root.findViewById(R.id.eyeToggleBtn).setOnClickListener(v -> host.toggleBalancesHidden());
        root.findViewById(R.id.btnAddExpense).setOnClickListener(v -> showTransactionDialog(null));
        root.findViewById(R.id.filtersButton).setOnClickListener(v -> showFiltersDialog());
        root.findViewById(R.id.btnShareSummary).setOnClickListener(v -> shareFinanceSummary());

        clearFilterChip.setOnClickListener(v -> {
            selectedWalletFilterId = 0L;
            selectedCategoryFilter = "";
            selectedTypeFilter = "";
            refresh();
        });

        btnClearSearch.setOnClickListener(v -> {
            searchQuery = "";
            searchTransactionsInput.setText("");
            refresh();
        });

        searchTransactionsInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString();
                btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                renderTransactions(host.isBalancesHidden());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        tabTransactions.setOnClickListener(v -> {
            if (showingDashboard) {
                showingDashboard = false;
                updateTabVisuals(true);
                refresh();
            }
        });

        tabDashboard.setOnClickListener(v -> {
            if (!showingDashboard) {
                showingDashboard = true;
                updateTabVisuals(true);
                refresh();
            }
        });

        root.findViewById(R.id.walletSelectorChip).setOnClickListener(this::showWalletQuickPicker);
    }

    public void refresh() {
        List<Wallet> wallets = db.getAllWallets();
        boolean hidden = host.isBalancesHidden();

        if (selectedWalletFilterId > 0) {
            boolean found = false;
            for (Wallet w : wallets) {
                if (w.id == selectedWalletFilterId) {
                    found = true;
                    walletSelectorLabel.setText(w.name);
                    break;
                }
            }
            if (!found) {
                selectedWalletFilterId = 0L;
            }
        }
        if (selectedWalletFilterId == 0L) {
            walletSelectorLabel.setText("Wallets (" + wallets.size() + ")");
        }

        long balance = db.getTotalBalanceMillimes(selectedWalletFilterId);
        totalBalanceValue.setText(CurrencyUtils.formatMaybeHidden(balance, hidden));

        SpendingStats stats = db.getSpendingStats(selectedWalletFilterId, System.currentTimeMillis());
        todaySpentValue.setText(hidden
                ? CurrencyUtils.MASKED_AMOUNT
                : CurrencyUtils.formatSpentNegative(stats.todayMillimes));
        statTodayValue.setText(CurrencyUtils.formatMaybeHidden(stats.todayMillimes, hidden));
        statYesterdayValue.setText(CurrencyUtils.formatMaybeHidden(stats.yesterdayMillimes, hidden));
        statThisWeekValue.setText(CurrencyUtils.formatMaybeHidden(stats.thisWeekMillimes, hidden));
        statLastWeekValue.setText(CurrencyUtils.formatMaybeHidden(stats.lastWeekMillimes, hidden));
        statThisMonthValue.setText(CurrencyUtils.formatMaybeHidden(stats.thisMonthMillimes, hidden));
        statLastMonthValue.setText(CurrencyUtils.formatMaybeHidden(stats.lastMonthMillimes, hidden));

        MonthlyBudgetSummary budget = db.getMonthlyBudgetSummary(DateUtils.getCurrentMonthKey());
        if (budget.getEffectiveLimitMillimes() > 0) {
            safeToSpendPill.setVisibility(View.VISIBLE);
            long remaining = budget.getRemainingMillimes();
            if (remaining >= 0) {
                int daysLeft = DateUtils.getDaysRemainingInMonth(System.currentTimeMillis());
                long perDay = InsightsCalculator.computeDailySafeToSpendMillimes(remaining, daysLeft);
                safeToSpendPill.setText(hidden
                        ? "Safe/day: " + CurrencyUtils.MASKED_AMOUNT
                        : "Safe/day: " + CurrencyUtils.formatTnd(perDay));
                safeToSpendPill.setTextColor(ContextCompat.getColor(context, R.color.brand_emerald));
            } else {
                safeToSpendPill.setText("Over monthly budget");
                safeToSpendPill.setTextColor(ContextCompat.getColor(context, R.color.spent_negative));
            }
        } else {
            safeToSpendPill.setVisibility(View.GONE);
        }

        boolean hasActiveFilter = selectedWalletFilterId > 0
                || !selectedCategoryFilter.isEmpty()
                || !selectedTypeFilter.isEmpty();
        clearFilterChip.setVisibility(hasActiveFilter ? View.VISIBLE : View.GONE);
        filtersLabel.setText(hasActiveFilter ? "Filters • Active" : context.getString(R.string.action_filters));

        if (showingDashboard) {
            renderDashboard(hidden);
        } else {
            renderTransactions(hidden);
        }
    }

    private void renderTransactions(boolean hidden) {
        boolean anyExist = !db.getTransactions(0L, "", "", "").isEmpty();
        searchTransactionsBar.setVisibility(
                (anyExist || !searchQuery.trim().isEmpty()) ? View.VISIBLE : View.GONE);

        List<Transaction> items = db.getTransactions(
                selectedWalletFilterId,
                selectedCategoryFilter,
                selectedTypeFilter,
                searchQuery
        );
        if (items.isEmpty()) {
            transactionsListContainer.setVisibility(View.GONE);
            emptyTransactionsState.setVisibility(View.VISIBLE);
        } else {
            transactionsListContainer.setVisibility(View.VISIBLE);
            emptyTransactionsState.setVisibility(View.GONE);
            TransactionListBinder.render(context, transactionsListContainer, items, hidden,
                    this::showTransactionDialog);
        }
    }

    private void renderDashboard(boolean hidden) {
        long nowMs = System.currentTimeMillis();
        long[] thisMonth = DateUtils.getThisMonthRangeMs(nowMs);
        SpendingStats stats = db.getSpendingStats(selectedWalletFilterId, nowMs);
        long monthIncome = db.getIncomeInRange(selectedWalletFilterId, thisMonth[0], thisMonth[1]);
        long monthExpense = stats.thisMonthMillimes;
        long net = monthIncome - monthExpense;

        dashIncomeText.setText("In: " + CurrencyUtils.formatMaybeHidden(monthIncome, hidden));
        dashExpenseText.setText("Out: " + CurrencyUtils.formatMaybeHidden(monthExpense, hidden));
        dashNetText.setText(hidden
                ? "Net: " + CurrencyUtils.MASKED_AMOUNT
                : "Net: " + (net >= 0 ? "+ " : "") + CurrencyUtils.formatTnd(net));
        dashNetText.setTextColor(ContextCompat.getColor(
                context, net >= 0 ? R.color.income_positive : R.color.spent_negative));
        dashIncomeExpenseBar.setProgress(
                InsightsCalculator.computeIncomeSharePercent(monthIncome, monthExpense));
        dashTrendBadge.setText(
                InsightsCalculator.formatMonthComparison(stats.thisMonthMillimes, stats.lastMonthMillimes));

        List<CategoryStats> breakdown = db.getCategoryBreakdown(
                selectedWalletFilterId, thisMonth[0], thisMonth[1]);

        dashboardRingView.setData(breakdown, hidden);
        dashboardBreakdownList.removeAllViews();

        if (breakdown.isEmpty()) {
            dashboardRingCard.setVisibility(View.GONE);
            dashboardEmptyHint.setVisibility(View.VISIBLE);
            return;
        }
        dashboardRingCard.setVisibility(View.VISIBLE);
        dashboardEmptyHint.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(context);
        for (CategoryStats item : breakdown) {
            View row = inflater.inflate(R.layout.item_dashboard_category, dashboardBreakdownList, false);
            View badge = row.findViewById(R.id.dashCatBadge);
            ImageView icon = row.findViewById(R.id.dashCatIcon);
            TextView name = row.findViewById(R.id.dashCatName);
            TextView amount = row.findViewById(R.id.dashCatAmount);
            TextView percent = row.findViewById(R.id.dashCatPercent);
            LinearProgressIndicator progress = row.findViewById(R.id.dashCatProgress);

            int accentColor = ContextCompat.getColor(
                    context, Categories.getAccentColorRes(item.category));
            int softBgColor = ContextCompat.getColor(
                    context, Categories.getSoftBgColorRes(item.category));

            badge.setBackgroundTintList(ColorStateList.valueOf(softBgColor));
            icon.setImageResource(Categories.getIconRes(item.category));
            icon.setColorFilter(accentColor);

            name.setText(item.category);
            amount.setText(CurrencyUtils.formatMaybeHidden(item.spentMillimes, hidden));
            percent.setText(item.percent + "%");
            percent.setTextColor(accentColor);
            progress.setProgress(item.percent);
            progress.setIndicatorColor(accentColor);
            progress.setTrackColor(softBgColor);
            dashboardBreakdownList.addView(row);
        }
    }

    private void updateTabVisuals(boolean animate) {
        View incoming = showingDashboard ? dashboardSection : transactionsSection;
        View outgoing = showingDashboard ? transactionsSection : dashboardSection;

        outgoing.setVisibility(View.GONE);
        incoming.setVisibility(View.VISIBLE);
        if (animate) {
            incoming.setAlpha(0f);
            incoming.setTranslationY(12f);
            incoming.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        styleTab(tabTransactions, tabTransactionsIcon, tabTransactionsLabel, !showingDashboard);
        styleTab(tabDashboard, tabDashboardIcon, tabDashboardLabel, showingDashboard);
    }

    private void styleTab(LinearLayout container, ImageView icon, TextView label, boolean active) {
        if (active) {
            container.setBackgroundResource(R.drawable.bg_pill_emerald);
            int white = ContextCompat.getColor(context, R.color.ink_on_emerald);
            icon.setColorFilter(white);
            label.setTextColor(white);
            label.setTypeface(null, Typeface.BOLD);
        } else {
            container.setBackground(null);
            int muted = ContextCompat.getColor(context, R.color.ink_secondary);
            icon.setColorFilter(muted);
            label.setTextColor(muted);
            label.setTypeface(null, Typeface.NORMAL);
        }
    }

    private void showWalletQuickPicker(View anchor) {
        List<Wallet> wallets = db.getAllWallets();
        PopupMenu popup = new PopupMenu(context, anchor);
        popup.getMenu().add(0, 0, 0, "All wallets (" + wallets.size() + ")");
        for (int i = 0; i < wallets.size(); i++) {
            Wallet w = wallets.get(i);
            popup.getMenu().add(0, (int) w.id, i + 1, w.name);
        }
        popup.setOnMenuItemClickListener(item -> {
            selectedWalletFilterId = item.getItemId();
            refresh();
            return true;
        });
        popup.show();
    }

    public void shareFinanceSummary() {
        long total = db.getTotalBalanceMillimes(0L);
        SpendingStats stats = db.getSpendingStats(0L, System.currentTimeMillis());
        List<Wallet> wallets = db.getAllWallets();
        List<Transaction> txs = db.getTransactions(0L, "", "", "");

        String report = SummaryFormatter.buildShareReport(total, stats, wallets, txs);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "Masroufi Finance Summary");
        intent.putExtra(Intent.EXTRA_TEXT, report);
        context.startActivity(Intent.createChooser(intent, "Share Masroufi Summary"));
    }

    public void showTransactionDialog(Transaction existing) {
        if (existing != null && existing.isTransfer()) {
            new MaterialAlertDialogBuilder(context)
                    .setTitle("Wallet Transfer")
                    .setMessage("Delete this transfer entry from " + existing.walletName + "?")
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_delete, (d, w) -> {
                        db.deleteTransaction(existing.id);
                        host.onDataChanged();
                    })
                    .show();
            return;
        }

        List<Wallet> wallets = db.getAllWallets();
        if (wallets.isEmpty()) {
            return;
        }

        View form = LayoutInflater.from(context).inflate(R.layout.dialog_transaction, null);
        MaterialButtonToggleGroup typeGroup = form.findViewById(R.id.txTypeToggleGroup);
        TextInputLayout amountLayout = form.findViewById(R.id.txAmountLayout);
        TextInputEditText amountInput = form.findViewById(R.id.txAmountInput);
        Spinner walletSpinner = form.findViewById(R.id.txWalletSpinner);
        Spinner categorySpinner = form.findViewById(R.id.txCategorySpinner);
        TextInputEditText noteInput = form.findViewById(R.id.txNoteInput);

        TextView btnDateToday = form.findViewById(R.id.btnDateToday);
        TextView btnDateYesterday = form.findViewById(R.id.btnDateYesterday);
        View btnDatePick = form.findViewById(R.id.btnDatePick);
        TextView btnDatePickLabel = form.findViewById(R.id.btnDatePickLabel);

        form.findViewById(R.id.chipAmt5).setOnClickListener(v -> amountInput.setText("5.000"));
        form.findViewById(R.id.chipAmt10).setOnClickListener(v -> amountInput.setText("10.000"));
        form.findViewById(R.id.chipAmt20).setOnClickListener(v -> amountInput.setText("20.000"));
        form.findViewById(R.id.chipAmt50).setOnClickListener(v -> amountInput.setText("50.000"));

        final long nowMs = System.currentTimeMillis();
        final long[] chosenTimestampMs = {
                existing != null ? existing.timestampMs : nowMs
        };

        Runnable refreshDateChips = () -> {
            String dayLabel = DateUtils.formatShortDay(chosenTimestampMs[0], nowMs);
            boolean isToday = "Today".equals(dayLabel);
            boolean isYesterday = "Yesterday".equals(dayLabel);
            boolean isCustom = !isToday && !isYesterday;

            styleDateChip(btnDateToday, isToday);
            styleDateChip(btnDateYesterday, isYesterday);
            btnDatePick.setBackgroundResource(
                    isCustom ? R.drawable.ripple_pill_emerald : R.drawable.ripple_pill_outlined);
            btnDatePickLabel.setText(isCustom ? dayLabel : context.getString(R.string.date_pick));
            btnDatePickLabel.setTextColor(ContextCompat.getColor(
                    context, isCustom ? R.color.ink_on_emerald : R.color.brand_emerald));
        };
        refreshDateChips.run();

        btnDateToday.setOnClickListener(v -> {
            chosenTimestampMs[0] = System.currentTimeMillis();
            refreshDateChips.run();
        });
        btnDateYesterday.setOnClickListener(v -> {
            chosenTimestampMs[0] = DateUtils.daysAgoTimestamp(System.currentTimeMillis(), 1);
            refreshDateChips.run();
        });
        btnDatePick.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(chosenTimestampMs[0]);
            new DatePickerDialog(
                    context,
                    (view, year, month, dayOfMonth) -> {
                        Calendar picked = Calendar.getInstance();
                        picked.setTimeInMillis(chosenTimestampMs[0]);
                        picked.set(Calendar.YEAR, year);
                        picked.set(Calendar.MONTH, month);
                        picked.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                        chosenTimestampMs[0] = picked.getTimeInMillis();
                        refreshDateChips.run();
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            ).show();
        });

        List<String> walletNames = new ArrayList<>();
        for (Wallet w : wallets) {
            walletNames.add(w.name + " (" + CurrencyUtils.formatTnd(w.balanceMillimes) + ")");
        }
        walletSpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, walletNames));

        Runnable updateCategoriesForType = () -> {
            boolean isIncome = typeGroup.getCheckedButtonId() == R.id.btnTypeIncome;
            String[] cats = isIncome ? Categories.INCOME_CATEGORIES : Categories.EXPENSE_CATEGORIES;
            categorySpinner.setAdapter(new ArrayAdapter<>(context,
                    android.R.layout.simple_spinner_dropdown_item, cats));
        };

        if (existing != null) {
            typeGroup.check(existing.isIncome() ? R.id.btnTypeIncome : R.id.btnTypeExpense);
            amountInput.setText(CurrencyUtils.formatForInput(existing.amountMillimes));
            noteInput.setText(existing.note);
            for (int i = 0; i < wallets.size(); i++) {
                if (wallets.get(i).id == existing.walletId) {
                    walletSpinner.setSelection(i);
                    break;
                }
            }
        } else if (selectedWalletFilterId > 0) {
            for (int i = 0; i < wallets.size(); i++) {
                if (wallets.get(i).id == selectedWalletFilterId) {
                    walletSpinner.setSelection(i);
                    break;
                }
            }
        }

        updateCategoriesForType.run();
        if (existing != null) {
            String[] cats = existing.isIncome()
                    ? Categories.INCOME_CATEGORIES : Categories.EXPENSE_CATEGORIES;
            for (int i = 0; i < cats.length; i++) {
                if (cats[i].equals(existing.category)) {
                    categorySpinner.setSelection(i);
                    break;
                }
            }
        }

        typeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                updateCategoriesForType.run();
            }
        });

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "New transaction" : "Edit transaction")
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);

        if (existing != null) {
            builder.setNeutralButton(R.string.action_delete, (d, w) -> {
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
            });
        }

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(dlg -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String rawAmt = amountInput.getText() == null ? "" : amountInput.getText().toString();
                    long millimes = CurrencyUtils.parseTndToMillimes(rawAmt);
                    if (millimes <= 0) {
                        amountLayout.setError("Enter a valid TND amount above 0");
                        return;
                    }
                    amountLayout.setError(null);
                    long walletId = wallets.get(walletSpinner.getSelectedItemPosition()).id;
                    String type = typeGroup.getCheckedButtonId() == R.id.btnTypeIncome
                            ? Transaction.TYPE_INCOME : Transaction.TYPE_EXPENSE;
                    String category = String.valueOf(categorySpinner.getSelectedItem());
                    String note = noteInput.getText() == null ? "" : noteInput.getText().toString();

                    if (existing == null) {
                        db.addTransaction(walletId, type, millimes, category, note, chosenTimestampMs[0]);
                    } else {
                        db.updateTransaction(existing.id, walletId, type, millimes, category, note, chosenTimestampMs[0]);
                    }
                    dialog.dismiss();
                    host.onDataChanged();
                }));
        dialog.show();
    }

    private void styleDateChip(TextView chip, boolean active) {
        chip.setBackgroundResource(
                active ? R.drawable.ripple_pill_emerald : R.drawable.ripple_pill_outlined);
        chip.setTextColor(ContextCompat.getColor(
                context, active ? R.color.ink_on_emerald : R.color.ink_secondary));
    }

    private void showFiltersDialog() {
        List<Wallet> wallets = db.getAllWallets();
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_filters, null);
        Spinner walletSpinner = form.findViewById(R.id.filterWalletSpinner);
        Spinner categorySpinner = form.findViewById(R.id.filterCategorySpinner);
        Spinner typeSpinner = form.findViewById(R.id.filterTypeSpinner);

        List<String> walletLabels = new ArrayList<>();
        walletLabels.add("All wallets");
        int walletSelection = 0;
        for (int i = 0; i < wallets.size(); i++) {
            Wallet w = wallets.get(i);
            walletLabels.add(w.name);
            if (w.id == selectedWalletFilterId) {
                walletSelection = i + 1;
            }
        }
        walletSpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, walletLabels));
        walletSpinner.setSelection(walletSelection);

        List<String> catLabels = new ArrayList<>();
        catLabels.add("All categories");
        for (String c : Categories.EXPENSE_CATEGORIES) {
            catLabels.add(c);
        }
        for (String c : Categories.INCOME_CATEGORIES) {
            if (!catLabels.contains(c)) {
                catLabels.add(c);
            }
        }
        categorySpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, catLabels));
        for (int i = 0; i < catLabels.size(); i++) {
            if (catLabels.get(i).equals(selectedCategoryFilter)) {
                categorySpinner.setSelection(i);
                break;
            }
        }

        String[] typeOptions = {"All types", "Expenses only", "Income only"};
        typeSpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, typeOptions));
        if (Transaction.TYPE_EXPENSE.equals(selectedTypeFilter)) {
            typeSpinner.setSelection(1);
        } else if (Transaction.TYPE_INCOME.equals(selectedTypeFilter)) {
            typeSpinner.setSelection(2);
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle("Filter transactions")
                .setView(form)
                .setNeutralButton(R.string.action_reset, (d, w) -> {
                    selectedWalletFilterId = 0L;
                    selectedCategoryFilter = "";
                    selectedTypeFilter = "";
                    refresh();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_apply, (d, w) -> {
                    int wPos = walletSpinner.getSelectedItemPosition();
                    selectedWalletFilterId = wPos == 0 ? 0L : wallets.get(wPos - 1).id;
                    int cPos = categorySpinner.getSelectedItemPosition();
                    selectedCategoryFilter = cPos == 0 ? "" : catLabels.get(cPos);
                    int tPos = typeSpinner.getSelectedItemPosition();
                    selectedTypeFilter = tPos == 1
                            ? Transaction.TYPE_EXPENSE
                            : (tPos == 2 ? Transaction.TYPE_INCOME : "");
                    refresh();
                })
                .show();
    }
}
