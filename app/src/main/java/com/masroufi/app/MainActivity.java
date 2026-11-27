package com.masroufi.app;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.masroufi.app.data.MasroufiDbHelper;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.ui.BudgetController;
import com.masroufi.app.ui.OverviewController;
import com.masroufi.app.ui.WalletsController;

/**
 * Main host Activity for Masroufi.
 * Connects the local SQLite database and coordinates the 3 screens:
 * 0 = Overview, 1 = Wallets, 2 = Budget.
 */
public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "masroufi_prefs";
    private static final String KEY_HIDE_BALANCES = "hide_balances";

    private MasroufiDbHelper db;
    private SharedPreferences prefs;

    private View screenOverview;
    private View screenWallets;
    private View screenBudget;

    private OverviewController overviewController;
    private WalletsController walletsController;
    private BudgetController budgetController;

    private int currentScreenIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new MasroufiDbHelper(this);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        screenOverview = findViewById(R.id.screenOverview);
        screenWallets = findViewById(R.id.screenWallets);
        screenBudget = findViewById(R.id.screenBudget);

        overviewController = new OverviewController(this, screenOverview, db,
                new OverviewController.HostCallbacks() {
                    @Override
                    public boolean isBalancesHidden() {
                        return MainActivity.this.isBalancesHidden();
                    }

                    @Override
                    public void toggleBalancesHidden() {
                        MainActivity.this.toggleBalancesHidden();
                    }

                    @Override
                    public void onDataChanged() {
                        refreshAllScreens();
                    }

                    @Override
                    public void onOpenSettings() {
                        showSettingsDialog();
                    }
                });

        walletsController = new WalletsController(this, screenWallets, db,
                new WalletsController.HostCallbacks() {
                    @Override
                    public boolean isBalancesHidden() {
                        return MainActivity.this.isBalancesHidden();
                    }

                    @Override
                    public void toggleBalancesHidden() {
                        MainActivity.this.toggleBalancesHidden();
                    }

                    @Override
                    public void onDataChanged() {
                        refreshAllScreens();
                    }

                    @Override
                    public void onBackToOverview() {
                        showScreen(0);
                    }

                    @Override
                    public void onOpenSettings() {
                        showSettingsDialog();
                    }

                    @Override
                    public void onEditTransaction(Transaction tx) {
                        overviewController.showTransactionDialog(tx);
                    }
                });

        budgetController = new BudgetController(this, screenBudget, db,
                new BudgetController.HostCallbacks() {
                    @Override
                    public void onBackToOverview() {
                        showScreen(0);
                    }

                    @Override
                    public void onOpenSettings() {
                        showSettingsDialog();
                    }
                });

        configureBottomNavHighlights();
        bindBottomNavigation(screenOverview.findViewById(R.id.overviewBottomNav));
        bindBottomNavigation(screenWallets.findViewById(R.id.walletsBottomNav));
        bindBottomNavigation(screenBudget.findViewById(R.id.budgetBottomNav));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentScreenIndex != 0) {
                    showScreen(0);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        refreshAllScreens();
        showScreen(0);
    }

    private void configureBottomNavHighlights() {
        highlightBottomNavItem(screenWallets.findViewById(R.id.walletsBottomNav), true, false);
        highlightBottomNavItem(screenBudget.findViewById(R.id.budgetBottomNav), false, true);
    }

    private void highlightBottomNavItem(View bottomNav, boolean walletsActive, boolean budgetActive) {
        applyNavState(
                bottomNav.findViewById(R.id.navWalletsIcon),
                bottomNav.findViewById(R.id.navWalletsLabel),
                walletsActive
        );
        applyNavState(
                bottomNav.findViewById(R.id.navBudgetIcon),
                bottomNav.findViewById(R.id.navBudgetLabel),
                budgetActive
        );
    }

    private void applyNavState(ImageView icon, TextView label, boolean active) {
        int color = ContextCompat.getColor(
                this,
                active ? R.color.brand_emerald : R.color.ink_secondary
        );
        icon.setColorFilter(color);
        label.setTextColor(color);
        label.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void bindBottomNavigation(View bottomNav) {
        bottomNav.findViewById(R.id.navWalletsContainer).setOnClickListener(v -> showScreen(1));
        bottomNav.findViewById(R.id.navBudgetContainer).setOnClickListener(v -> showScreen(2));
        bottomNav.findViewById(R.id.navCenterAdd)
                .setOnClickListener(v -> overviewController.showTransactionDialog(null));
    }

    private void showScreen(int index) {
        if (currentScreenIndex == index && getScreenView(index).getVisibility() == View.VISIBLE) {
            refreshAllScreens();
            return;
        }
        currentScreenIndex = index;
        screenOverview.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        screenWallets.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        screenBudget.setVisibility(index == 2 ? View.VISIBLE : View.GONE);

        View activeView = getScreenView(index);
        activeView.setAlpha(0f);
        activeView.setTranslationY(14f);
        activeView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(190L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
        refreshAllScreens();
    }

    private View getScreenView(int index) {
        if (index == 1) {
            return screenWallets;
        }
        if (index == 2) {
            return screenBudget;
        }
        return screenOverview;
    }

    private void refreshAllScreens() {
        overviewController.refresh();
        walletsController.refresh();
        budgetController.refresh();
    }

    private boolean isBalancesHidden() {
        return prefs.getBoolean(KEY_HIDE_BALANCES, false);
    }

    private void toggleBalancesHidden() {
        prefs.edit().putBoolean(KEY_HIDE_BALANCES, !isBalancesHidden()).apply();
        refreshAllScreens();
    }

    private void showSettingsDialog() {
        String[] options = {
                isBalancesHidden() ? "Show balances" : "Hide balances",
                "Share finance summary",
                "Reset all data to starter wallet"
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle("Masroufi Settings")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        toggleBalancesHidden();
                    } else if (which == 1) {
                        overviewController.shareFinanceSummary();
                    } else if (which == 2) {
                        confirmResetData();
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void confirmResetData() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset all data?")
                .setMessage("This removes all transactions, extra wallets, and budgets, and restores the starter Cash wallet (1,250.000 TND).")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_reset, (d, w) -> {
                    db.resetAllData();
                    refreshAllScreens();
                    Toast.makeText(this, "Data reset to starter Cash wallet", Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
