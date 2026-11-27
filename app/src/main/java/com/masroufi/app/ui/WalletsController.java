package com.masroufi.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.masroufi.app.R;
import com.masroufi.app.data.MasroufiDbHelper;
import com.masroufi.app.model.SavingsGoal;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.model.Wallet;
import com.masroufi.app.util.BudgetCalculator;
import com.masroufi.app.util.CurrencyUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Controls Screen 2 (Wallets): multiple wallets, selecting a wallet to view its history,
 * adding/editing/deleting wallets, and transferring TND between wallets.
 */
public class WalletsController {

    public interface HostCallbacks {
        boolean isBalancesHidden();
        void toggleBalancesHidden();
        void onDataChanged();
        void onBackToOverview();
        void onOpenSettings();
        void onEditTransaction(Transaction tx);
    }

    private final Context context;
    private final View root;
    private final MasroufiDbHelper db;
    private final HostCallbacks host;

    private final LinearLayout walletsListContainer;
    private final LinearLayout savingsGoalsContainer;
    private final View emptyGoalsHint;
    private final TextView walletHistoryTitle;
    private final TextView btnTransfer;
    private final LinearLayout walletHistoryContainer;
    private final View emptyHistoryHint;

    private long selectedWalletId = -1L;

    public WalletsController(
            Context context,
            View root,
            MasroufiDbHelper db,
            HostCallbacks host
    ) {
        this.context = context;
        this.root = root;
        this.db = db;
        this.host = host;

        View header = root.findViewById(R.id.walletsHeader);
        ((TextView) header.findViewById(R.id.headerTitle)).setText(R.string.header_wallets);
        header.findViewById(R.id.headerBackIcon).setOnClickListener(v -> host.onBackToOverview());
        header.findViewById(R.id.headerSettingsIcon).setOnClickListener(v -> host.onOpenSettings());

        walletsListContainer = root.findViewById(R.id.walletsListContainer);
        savingsGoalsContainer = root.findViewById(R.id.savingsGoalsContainer);
        emptyGoalsHint = root.findViewById(R.id.emptyGoalsHint);
        walletHistoryTitle = root.findViewById(R.id.walletHistoryTitle);
        btnTransfer = root.findViewById(R.id.btnTransfer);
        walletHistoryContainer = root.findViewById(R.id.walletHistoryContainer);
        emptyHistoryHint = root.findViewById(R.id.emptyHistoryHint);

        root.findViewById(R.id.btnAddWallet).setOnClickListener(v -> showWalletDialog(null));
        root.findViewById(R.id.btnNewGoal).setOnClickListener(v -> showSavingsGoalDialog(null));
        btnTransfer.setOnClickListener(v -> showTransferDialog());
    }

    public void refresh() {
        List<Wallet> wallets = db.getAllWallets();
        boolean hidden = host.isBalancesHidden();

        if (wallets.isEmpty()) {
            walletsListContainer.removeAllViews();
            return;
        }

        Wallet selectedWallet = null;
        for (Wallet w : wallets) {
            if (w.id == selectedWalletId) {
                selectedWallet = w;
                break;
            }
        }
        if (selectedWallet == null) {
            selectedWallet = wallets.get(0);
            selectedWalletId = selectedWallet.id;
        }

        btnTransfer.setVisibility(wallets.size() >= 2 ? View.VISIBLE : View.GONE);
        renderWalletCards(wallets, selectedWallet.id, hidden);
        renderSavingsGoals(hidden);
        renderHistory(selectedWallet, hidden);
    }

    private void renderSavingsGoals(boolean hidden) {
        List<SavingsGoal> goals = db.getAllSavingsGoals();
        savingsGoalsContainer.removeAllViews();
        if (goals.isEmpty()) {
            savingsGoalsContainer.setVisibility(View.GONE);
            emptyGoalsHint.setVisibility(View.VISIBLE);
            return;
        }
        savingsGoalsContainer.setVisibility(View.VISIBLE);
        emptyGoalsHint.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(context);
        for (SavingsGoal goal : goals) {
            View row = inflater.inflate(R.layout.item_savings_goal, savingsGoalsContainer, false);
            TextView title = row.findViewById(R.id.goalTitle);
            TextView amounts = row.findViewById(R.id.goalAmounts);
            TextView percent = row.findViewById(R.id.goalPercent);
            LinearProgressIndicator progress = row.findViewById(R.id.goalProgress);
            View topUpBtn = row.findViewById(R.id.btnGoalTopUp);

            int displayPct = BudgetCalculator.computeDisplayPercent(goal.savedMillimes, goal.targetMillimes);
            int barPct = BudgetCalculator.computeProgressPercent(goal.savedMillimes, goal.targetMillimes);

            title.setText(goal.title);
            amounts.setText(CurrencyUtils.formatMaybeHidden(goal.savedMillimes, hidden)
                    + " / " + CurrencyUtils.formatMaybeHidden(goal.targetMillimes, hidden));
            percent.setText(displayPct + "%");
            progress.setProgress(barPct);

            row.setOnClickListener(v -> showSavingsGoalDialog(goal));
            topUpBtn.setOnClickListener(v -> showTopUpGoalDialog(goal));
            savingsGoalsContainer.addView(row);
        }
    }

    private void showSavingsGoalDialog(SavingsGoal existing) {
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_savings_goal, null);
        TextInputLayout titleLayout = form.findViewById(R.id.goalTitleLayout);
        TextInputEditText titleInput = form.findViewById(R.id.goalTitleInput);
        TextInputLayout targetLayout = form.findViewById(R.id.goalTargetLayout);
        TextInputEditText targetInput = form.findViewById(R.id.goalTargetInput);
        TextInputLayout savedLayout = form.findViewById(R.id.goalSavedLayout);
        TextInputEditText savedInput = form.findViewById(R.id.goalSavedInput);

        if (existing != null) {
            titleInput.setText(existing.title);
            targetInput.setText(CurrencyUtils.formatForInput(existing.targetMillimes));
            savedInput.setText(CurrencyUtils.formatForInput(existing.savedMillimes));
        } else {
            savedInput.setText("0.000");
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "New savings goal" : "Edit savings goal")
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);

        if (existing != null) {
            builder.setNeutralButton(R.string.action_delete, (d, w) -> {
                db.deleteSavingsGoal(existing.id);
                refresh();
                Toast.makeText(context, "Goal deleted", Toast.LENGTH_SHORT).show();
            });
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String title = titleInput.getText() == null ? "" : titleInput.getText().toString().trim();
                    if (title.isEmpty()) {
                        titleLayout.setError("Enter a goal title");
                        return;
                    }
                    titleLayout.setError(null);

                    long target = CurrencyUtils.parseTndToMillimes(
                            targetInput.getText() == null ? "" : targetInput.getText().toString());
                    if (target <= 0) {
                        targetLayout.setError("Enter a valid target above 0");
                        return;
                    }
                    targetLayout.setError(null);

                    long saved = CurrencyUtils.parseTndToMillimes(
                            savedInput.getText() == null ? "" : savedInput.getText().toString());
                    if (saved < 0) {
                        savedLayout.setError("Enter a valid saved amount");
                        return;
                    }
                    savedLayout.setError(null);

                    if (existing == null) {
                        db.addSavingsGoal(title, target, saved);
                    } else {
                        db.updateSavingsGoal(existing.id, title, target, saved);
                    }
                    dialog.dismiss();
                    refresh();
                }));
        dialog.show();
    }

    private void showTopUpGoalDialog(SavingsGoal goal) {
        List<Wallet> wallets = db.getAllWallets();
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_top_up, null);
        TextInputLayout amountLayout = form.findViewById(R.id.topUpAmountLayout);
        TextInputEditText amountInput = form.findViewById(R.id.topUpAmountInput);
        Spinner walletSpinner = form.findViewById(R.id.topUpWalletSpinner);

        List<String> options = new ArrayList<>();
        options.add("External / Cash jar (don't deduct wallet)");
        for (Wallet w : wallets) {
            options.add(w.name + " (" + CurrencyUtils.formatTnd(w.balanceMillimes) + ")");
        }
        walletSpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, options));
        if (!wallets.isEmpty()) {
            walletSpinner.setSelection(1);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle("Add savings • " + goal.title)
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    long amt = CurrencyUtils.parseTndToMillimes(
                            amountInput.getText() == null ? "" : amountInput.getText().toString());
                    if (amt <= 0) {
                        amountLayout.setError("Enter a valid TND amount above 0");
                        return;
                    }
                    amountLayout.setError(null);
                    int pos = walletSpinner.getSelectedItemPosition();
                    long walletId = pos == 0 ? 0L : wallets.get(pos - 1).id;
                    db.topUpSavingsGoal(goal.id, amt, walletId);
                    dialog.dismiss();
                    host.onDataChanged();
                    Toast.makeText(context, "Added to " + goal.title, Toast.LENGTH_SHORT).show();
                }));
        dialog.show();
    }

    private void renderWalletCards(List<Wallet> wallets, long activeId, boolean hidden) {
        walletsListContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(context);

        for (Wallet wallet : wallets) {
            View item = inflater.inflate(R.layout.item_wallet_card, walletsListContainer, false);
            MaterialCardView card = item.findViewById(R.id.walletCardRoot);
            TextView name = item.findViewById(R.id.walletItemName);
            TextView balance = item.findViewById(R.id.walletItemBalance);
            TextView subtitle = item.findViewById(R.id.walletItemSubtitle);
            ImageView editBtn = item.findViewById(R.id.walletItemEditBtn);
            ImageView eyeBtn = item.findViewById(R.id.walletItemEyeBtn);

            applyWalletPalette(card, wallet.colorIndex, wallet.id == activeId);
            name.setText(wallet.name);
            balance.setText(CurrencyUtils.formatMaybeHidden(wallet.balanceMillimes, hidden));
            subtitle.setText(wallet.id == activeId
                    ? "Selected • Tap Edit to rename"
                    : "Tap card to view history");

            card.setOnClickListener(v -> {
                selectedWalletId = wallet.id;
                refresh();
            });
            editBtn.setOnClickListener(v -> showWalletDialog(wallet));
            eyeBtn.setOnClickListener(v -> host.toggleBalancesHidden());

            walletsListContainer.addView(item);
        }
    }

    private void applyWalletPalette(MaterialCardView card, int colorIndex, boolean isSelected) {
        int bgColorRes;
        int strokeColorRes;
        switch (colorIndex) {
            case 1:
                bgColorRes = R.color.surface_wallet_sky;
                strokeColorRes = R.color.stroke_wallet_sky;
                break;
            case 2:
                bgColorRes = R.color.surface_wallet_sand;
                strokeColorRes = R.color.stroke_wallet_sand;
                break;
            case 3:
                bgColorRes = R.color.surface_wallet_slate;
                strokeColorRes = R.color.stroke_wallet_slate;
                break;
            default:
                bgColorRes = R.color.surface_wallet_mint;
                strokeColorRes = R.color.stroke_wallet_mint;
                break;
        }
        card.setCardBackgroundColor(ContextCompat.getColor(context, bgColorRes));
        int strokeColor = ContextCompat.getColor(
                context, isSelected ? R.color.brand_emerald : strokeColorRes);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(isSelected ? dpToPx(2) : dpToPx(1));
    }

    private void renderHistory(Wallet wallet, boolean hidden) {
        walletHistoryTitle.setText("History • " + wallet.name);
        List<Transaction> history = db.getWalletHistory(wallet.id);
        if (history.isEmpty()) {
            walletHistoryContainer.setVisibility(View.GONE);
            emptyHistoryHint.setVisibility(View.VISIBLE);
        } else {
            walletHistoryContainer.setVisibility(View.VISIBLE);
            emptyHistoryHint.setVisibility(View.GONE);
            TransactionListBinder.render(context, walletHistoryContainer, history, hidden,
                    host::onEditTransaction);
        }
    }

    private void showWalletDialog(Wallet existing) {
        View form = LayoutInflater.from(context).inflate(R.layout.dialog_wallet, null);
        TextInputLayout nameLayout = form.findViewById(R.id.walletNameLayout);
        TextInputEditText nameInput = form.findViewById(R.id.walletNameInput);
        TextInputLayout balanceLayout = form.findViewById(R.id.walletBalanceLayout);
        TextInputEditText balanceInput = form.findViewById(R.id.walletBalanceInput);
        Spinner colorSpinner = form.findViewById(R.id.walletColorSpinner);

        String[] colorLabels = {"Mint Green", "Sky Blue", "Warm Sand", "Soft Slate"};
        colorSpinner.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, colorLabels));

        if (existing != null) {
            nameInput.setText(existing.name);
            balanceInput.setText(CurrencyUtils.formatForInput(existing.balanceMillimes));
            colorSpinner.setSelection(Math.max(0, Math.min(3, existing.colorIndex)));
        } else {
            balanceInput.setText("0.000");
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "Add wallet" : "Edit wallet")
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null);

        if (existing != null && db.getAllWallets().size() > 1) {
            builder.setNeutralButton(R.string.action_delete, (d, w) -> {
                if (db.deleteWallet(existing.id)) {
                    selectedWalletId = -1L;
                    host.onDataChanged();
                    Toast.makeText(context, "Wallet deleted", Toast.LENGTH_SHORT).show();
                }
            });
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameLayout.setError("Enter a wallet name");
                        return;
                    }
                    nameLayout.setError(null);

                    String rawBal = balanceInput.getText() == null ? "" : balanceInput.getText().toString();
                    long millimes = CurrencyUtils.parseTndToMillimes(rawBal);
                    if (millimes < 0) {
                        balanceLayout.setError("Enter a valid TND balance");
                        return;
                    }
                    balanceLayout.setError(null);

                    int colorIdx = colorSpinner.getSelectedItemPosition();
                    if (existing == null) {
                        selectedWalletId = db.addWallet(name, millimes, colorIdx);
                    } else {
                        db.updateWallet(existing.id, name, millimes, colorIdx);
                    }
                    dialog.dismiss();
                    host.onDataChanged();
                }));
        dialog.show();
    }

    private void showTransferDialog() {
        List<Wallet> wallets = db.getAllWallets();
        if (wallets.size() < 2) {
            return;
        }

        View form = LayoutInflater.from(context).inflate(R.layout.dialog_transfer, null);
        Spinner fromSpinner = form.findViewById(R.id.transferFromSpinner);
        Spinner toSpinner = form.findViewById(R.id.transferToSpinner);
        TextInputLayout amountLayout = form.findViewById(R.id.transferAmountLayout);
        TextInputEditText amountInput = form.findViewById(R.id.transferAmountInput);
        TextInputEditText noteInput = form.findViewById(R.id.transferNoteInput);

        List<String> names = new ArrayList<>();
        for (Wallet w : wallets) {
            names.add(w.name + " (" + CurrencyUtils.formatTnd(w.balanceMillimes) + ")");
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context,
                android.R.layout.simple_spinner_dropdown_item, names);
        fromSpinner.setAdapter(adapter);
        toSpinner.setAdapter(adapter);
        toSpinner.setSelection(1);

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle("Transfer between wallets")
                .setView(form)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_transfer, null)
                .create();

        dialog.setOnShowListener(dlg -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    Wallet from = wallets.get(fromSpinner.getSelectedItemPosition());
                    Wallet to = wallets.get(toSpinner.getSelectedItemPosition());
                    if (from.id == to.id) {
                        Toast.makeText(context, "Choose two different wallets", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String rawAmt = amountInput.getText() == null ? "" : amountInput.getText().toString();
                    long millimes = CurrencyUtils.parseTndToMillimes(rawAmt);
                    if (millimes <= 0) {
                        amountLayout.setError("Enter a valid TND amount above 0");
                        return;
                    }
                    amountLayout.setError(null);
                    String note = noteInput.getText() == null ? "" : noteInput.getText().toString();
                    db.transferBetweenWallets(from.id, to.id, millimes, note);
                    dialog.dismiss();
                    host.onDataChanged();
                    Toast.makeText(context, "Transfer completed", Toast.LENGTH_SHORT).show();
                }));
        dialog.show();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
