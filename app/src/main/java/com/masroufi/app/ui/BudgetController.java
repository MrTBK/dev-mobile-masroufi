package com.masroufi.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.masroufi.app.R;
import com.masroufi.app.data.MasroufiDbHelper;
import com.masroufi.app.model.CategoryBudget;
import com.masroufi.app.model.MonthlyBudgetSummary;
import com.masroufi.app.util.BudgetCalculator;
import com.masroufi.app.util.Categories;
import com.masroufi.app.util.CurrencyUtils;
import com.masroufi.app.util.DateUtils;
import com.masroufi.app.util.InsightsCalculator;

import java.util.List;

/**
 * Controls Screen 3 (Budget / Mizania): monthly spending limit, unused budget rollover switch,
 * copying last month's budgets, and per-category budgets synced with expenses.
 */
public class BudgetController {

    public interface HostCallbacks {
        void onBackToOverview();
        void onOpenSettings();
    }

    private final Context context;
    private final View root;
    private final MasroufiDbHelper db;
    private final HostCallbacks host;

    private final TextView headerTitle;
    private final TextView monthlyBudgetAmount;
    private final TextView btnSetMonthlyBudget;
    private final View monthlyBudgetProgressCard;
    private final TextView monthlyBudgetSpentText;
    private final TextView monthlyBudgetRemainingText;
    private final LinearProgressIndicator monthlyBudgetProgressBar;
    private final TextView monthlySafePerDayText;
    private final TextView monthlyRolloverNote;
    private final MaterialSwitch rolloverSwitch;
    private final LinearLayout categoryBudgetsList;
    private final View emptyCategoryBudgetsCard;

    private String currentMonthKey;
    private boolean updatingSwitch = false;

    public BudgetController(
            Context context,
            View root,
            MasroufiDbHelper db,
            HostCallbacks host
    ) {
        this.context = context;
        this.root = root;
        this.db = db;
        this.host = host;
        this.currentMonthKey = DateUtils.getCurrentMonthKey();

        View header = root.findViewById(R.id.budgetHeader);
        headerTitle = header.findViewById(R.id.headerTitle);
        View prevBtn = header.findViewById(R.id.headerPrevBtn);
        View nextBtn = header.findViewById(R.id.headerNextBtn);
        prevBtn.setVisibility(View.VISIBLE);
        nextBtn.setVisibility(View.VISIBLE);

        header.findViewById(R.id.headerBackIcon).setOnClickListener(v -> host.onBackToOverview());
        header.findViewById(R.id.headerSettingsIcon).setOnClickListener(v -> host.onOpenSettings());
        prevBtn.setOnClickListener(v -> {
            currentMonthKey = DateUtils.shiftMonthKey(currentMonthKey, -1);
            refresh();
        });
        nextBtn.setOnClickListener(v -> {
            currentMonthKey = DateUtils.shiftMonthKey(currentMonthKey, 1);
            refresh();
        });

        monthlyBudgetAmount = root.findViewById(R.id.monthlyBudgetAmount);
        btnSetMonthlyBudget = root.findViewById(R.id.btnSetMonthlyBudget);
        monthlyBudgetProgressCard = root.findViewById(R.id.monthlyBudgetProgressCard);
        monthlyBudgetSpentText = root.findViewById(R.id.monthlyBudgetSpentText);
        monthlyBudgetRemainingText = root.findViewById(R.id.monthlyBudgetRemainingText);
        monthlyBudgetProgressBar = root.findViewById(R.id.monthlyBudgetProgressBar);
        monthlySafePerDayText = root.findViewById(R.id.monthlySafePerDayText);
        monthlyRolloverNote = root.findViewById(R.id.monthlyRolloverNote);
        rolloverSwitch = root.findViewById(R.id.rolloverSwitch);
        categoryBudgetsList = root.findViewById(R.id.categoryBudgetsList);
        emptyCategoryBudgetsCard = root.findViewById(R.id.emptyCategoryBudgetsCard);

        btnSetMonthlyBudget.setOnClickListener(v -> showMonthlyBudgetDialog());
        root.findViewById(R.id.fabEditBudget).setOnClickListener(v -> showMonthlyBudgetDialog());
        root.findViewById(R.id.btnAddCategoryBudget).setOnClickListener(v -> showCategoryBudgetDialog(null));
        root.findViewById(R.id.btnCopyLastMonth).setOnClickListener(v -> copyFromPreviousMonth());

        rolloverSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!updatingSwitch) {
                db.setRolloverEnabled(currentMonthKey, isChecked);
                refresh();
            }
        });
    }

    public void refresh() {
        headerTitle.setText("Budget • " + DateUtils.formatMonthLabel(currentMonthKey));
        MonthlyBudgetSummary summary = db.getMonthlyBudgetSummary(currentMonthKey);

        updatingSwitch = true;
        rolloverSwitch.setChecked(summary.rolloverEnabled);
        updatingSwitch = false;

        long effectiveLimit = summary.getEffectiveLimitMillimes();
        if (effectiveLimit > 0) {
            monthlyBudgetAmount.setVisibility(View.VISIBLE);
            monthlyBudgetAmount.setText(CurrencyUtils.formatTnd(effectiveLimit));
            btnSetMonthlyBudget.setText(R.string.action_edit_budget);

            monthlyBudgetProgressCard.setVisibility(View.VISIBLE);
            monthlyBudgetSpentText.setText("Spent: " + CurrencyUtils.formatTnd(summary.spentMillimes));
            long remaining = summary.getRemainingMillimes();
            if (remaining >= 0) {
                monthlyBudgetRemainingText.setText("Left: " + CurrencyUtils.formatTnd(remaining));
                monthlyBudgetRemainingText.setTextColor(
                        ContextCompat.getColor(context, R.color.brand_emerald));
            } else {
                monthlyBudgetRemainingText.setText("Over by " + CurrencyUtils.formatTnd(Math.abs(remaining)));
                monthlyBudgetRemainingText.setTextColor(
                        ContextCompat.getColor(context, R.color.spent_negative));
            }

            int barPct = BudgetCalculator.computeProgressPercent(summary.spentMillimes, effectiveLimit);
            monthlyBudgetProgressBar.setProgress(barPct);
            int indicatorColor = getProgressColor(BudgetCalculator.computeDisplayPercent(
                    summary.spentMillimes, effectiveLimit));
            monthlyBudgetProgressBar.setIndicatorColor(indicatorColor);

            if (DateUtils.getCurrentMonthKey().equals(currentMonthKey) && remaining > 0) {
                int daysLeft = DateUtils.getDaysRemainingInMonth(System.currentTimeMillis());
                long perDay = InsightsCalculator.computeDailySafeToSpendMillimes(remaining, daysLeft);
                monthlySafePerDayText.setVisibility(View.VISIBLE);
                monthlySafePerDayText.setText("Safe to spend: "
                        + CurrencyUtils.formatTnd(perDay) + "/day (" + daysLeft + " days left)");
            } else {
                monthlySafePerDayText.setVisibility(View.GONE);
            }

            if (summary.rolloverEnabled && summary.rolloverAddedMillimes > 0) {
                monthlyRolloverNote.setVisibility(View.VISIBLE);
                monthlyRolloverNote.setText("+ " + CurrencyUtils.formatTnd(summary.rolloverAddedMillimes)
                        + " rolled over from " + DateUtils.formatMonthLabel(
                        DateUtils.shiftMonthKey(currentMonthKey, -1)));
            } else {
                monthlyRolloverNote.setVisibility(View.GONE);
            }
        } else {
            monthlyBudgetAmount.setVisibility(View.GONE);
            monthlyBudgetProgressCard.setVisibility(View.GONE);
            btnSetMonthlyBudget.setText(R.string.action_set_budget);
        }

        renderCategoryBudgets();
    }

    private void renderCategoryBudgets() {
        List<CategoryBudget> items = db.getCategoryBudgets(currentMonthKey);
        categoryBudgetsList.removeAllViews();

        if (items.isEmpty()) {
            categoryBudgetsList.setVisibility(View.GONE);
            emptyCategoryBudgetsCard.setVisibility(View.VISIBLE);
            return;
        }

        categoryBudgetsList.setVisibility(View.VISIBLE);
        emptyCategoryBudgetsCard.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(context);

        for (CategoryBudget cb : items) {
            View row = inflater.inflate(R.layout.item_category_budget, categoryBudgetsList, false);
            View badge = row.findViewById(R.id.catBudgetBadge);
            android.widget.ImageView icon = row.findViewById(R.id.catBudgetIcon);
            TextView name = row.findViewById(R.id.catBudgetName);
            TextView percentText = row.findViewById(R.id.catBudgetPercent);
            TextView amounts = row.findViewById(R.id.catBudgetAmounts);
            LinearProgressIndicator progress = row.findViewById(R.id.catBudgetProgress);

            int catAccent = ContextCompat.getColor(context, Categories.getAccentColorRes(cb.category));
            int catSoftBg = ContextCompat.getColor(context, Categories.getSoftBgColorRes(cb.category));
            badge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(catSoftBg));
            icon.setImageResource(Categories.getIconRes(cb.category));
            icon.setColorFilter(catAccent);

            int displayPct = BudgetCalculator.computeDisplayPercent(cb.spentMillimes, cb.limitMillimes);
            int barPct = BudgetCalculator.computeProgressPercent(cb.spentMillimes, cb.limitMillimes);
            int statusColor = getProgressColor(displayPct);

            name.setText(cb.category);
            percentText.setText(displayPct + "%");
            percentText.setTextColor(statusColor);
            amounts.setText(CurrencyUtils.formatTnd(cb.spentMillimes)
                    + " of " + CurrencyUtils.formatTnd(cb.limitMillimes));
            progress.setProgress(barPct);
            progress.setIndicatorColor(statusColor);

            row.setOnClickListener(v -> showCategoryBudgetDialog(cb));
            categoryBudgetsList.addView(row);
        }
    }

    private int getProgressColor(int displayPercent) {
        if (displayPercent >= 100) {
            return ContextCompat.getColor(context, R.color.spent_negative);
        } else if (displayPercent >= 80) {
            return ContextCompat.getColor(context, R.color.warning_amber);
        }
        return ContextCompat.getColor(context, R.color.brand_emerald);
    }

    private void showMonthlyBudgetDialog() {
        MonthlyBudgetSummary current = db.getMonthlyBudgetSummary(currentMonthKey);
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_budget_limit, null);
        form.findViewById(R.id.budgetCategoryLabel).setVisibility(View.GONE);
        form.findViewById(R.id.budgetCategorySpinner).setVisibility(View.GONE);
        TextInputLayout limitLayout = form.findViewById(R.id.budgetLimitLayout);
        TextInputEditText limitInput = form.findViewById(R.id.budgetLimitInput);

        if (current.baseLimitMillimes > 0) {
            limitInput.setText(CurrencyUtils.formatForInput(current.baseLimitMillimes));
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle("Monthly budget • " + DateUtils.formatMonthLabel(currentMonthKey))
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String raw = limitInput.getText() == null ? "" : limitInput.getText().toString();
                    long millimes = CurrencyUtils.parseTndToMillimes(raw);
                    if (millimes < 0) {
                        limitLayout.setError("Enter a valid TND budget (0 to clear)");
                        return;
                    }
                    limitLayout.setError(null);
                    db.setMonthlyBudget(currentMonthKey, millimes);
                    dialog.dismiss();
                    refresh();
                }));
        dialog.show();
    }

    private void showCategoryBudgetDialog(CategoryBudget existing) {
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_budget_limit, null);
        Spinner categorySpinner = form.findViewById(R.id.budgetCategorySpinner);
        TextInputLayout limitLayout = form.findViewById(R.id.budgetLimitLayout);
        TextInputEditText limitInput = form.findViewById(R.id.budgetLimitInput);

        categorySpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, Categories.EXPENSE_CATEGORIES));

        if (existing != null) {
            limitInput.setText(CurrencyUtils.formatForInput(existing.limitMillimes));
            for (int i = 0; i < Categories.EXPENSE_CATEGORIES.length; i++) {
                if (Categories.EXPENSE_CATEGORIES[i].equals(existing.category)) {
                    categorySpinner.setSelection(i);
                    break;
                }
            }
            categorySpinner.setEnabled(false);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "Set category budget" : "Edit " + existing.category + " budget")
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);

        if (existing != null) {
            builder.setNeutralButton(R.string.action_delete, (d, w) -> {
                db.deleteCategoryBudget(existing.id);
                refresh();
                Toast.makeText(context, "Category budget removed", Toast.LENGTH_SHORT).show();
            });
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String raw = limitInput.getText() == null ? "" : limitInput.getText().toString();
                    long millimes = CurrencyUtils.parseTndToMillimes(raw);
                    if (millimes <= 0) {
                        limitLayout.setError("Enter a valid TND limit above 0");
                        return;
                    }
                    limitLayout.setError(null);
                    String category = existing != null
                            ? existing.category
                            : String.valueOf(categorySpinner.getSelectedItem());
                    db.upsertCategoryBudget(currentMonthKey, category, millimes);
                    dialog.dismiss();
                    refresh();
                }));
        dialog.show();
    }

    private void copyFromPreviousMonth() {
        int copied = db.copyBudgetsFromPreviousMonth(currentMonthKey);
        if (copied == 0) {
            String prevLabel = DateUtils.formatMonthLabel(
                    DateUtils.shiftMonthKey(currentMonthKey, -1));
            Toast.makeText(context, "No budgets found in " + prevLabel, Toast.LENGTH_SHORT).show();
        } else {
            refresh();
            Toast.makeText(context, "Copied budgets from last month", Toast.LENGTH_SHORT).show();
        }
    }
}
