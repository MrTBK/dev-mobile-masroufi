package com.masroufi.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.masroufi.app.R;
import com.masroufi.app.model.Transaction;
import com.masroufi.app.util.Categories;
import com.masroufi.app.util.CurrencyUtils;
import com.masroufi.app.util.DateUtils;

import java.util.List;

/**
 * Shared helper that draws transaction rows inside any LinearLayout container.
 * Used by both Overview (all transactions) and Wallets (wallet history).
 */
public final class TransactionListBinder {

    public interface OnTransactionClickListener {
        void onTransactionClick(Transaction transaction);
    }

    private TransactionListBinder() {
    }

    public static void render(
            Context context,
            LinearLayout container,
            List<Transaction> items,
            boolean hideAmounts,
            OnTransactionClickListener clickListener
    ) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(context);

        for (Transaction tx : items) {
            View row = inflater.inflate(R.layout.item_transaction, container, false);
            View badge = row.findViewById(R.id.txBadge);
            ImageView catIcon = row.findViewById(R.id.txCategoryIcon);
            TextView title = row.findViewById(R.id.txTitle);
            TextView meta = row.findViewById(R.id.txMeta);
            TextView amount = row.findViewById(R.id.txAmount);

            int accentColor = ContextCompat.getColor(
                    context, Categories.getAccentColorRes(tx.category));
            int softBgColor = ContextCompat.getColor(
                    context, Categories.getSoftBgColorRes(tx.category));

            badge.setBackgroundTintList(ColorStateList.valueOf(softBgColor));
            catIcon.setImageResource(Categories.getIconRes(tx.category));
            catIcon.setColorFilter(accentColor);

            String primaryText = (tx.note != null && !tx.note.isEmpty())
                    ? tx.category + " • " + tx.note
                    : tx.category;
            title.setText(primaryText);
            meta.setText(tx.walletName + " • " + DateUtils.formatTransactionDate(tx.timestampMs));

            boolean isPositive = tx.isIncome() || Transaction.TYPE_TRANSFER_IN.equals(tx.type);
            if (hideAmounts) {
                amount.setText(CurrencyUtils.MASKED_AMOUNT);
                amount.setTextColor(ContextCompat.getColor(context, R.color.ink_secondary));
            } else {
                String prefix = isPositive ? "+ " : "− ";
                amount.setText(prefix + CurrencyUtils.formatTnd(tx.amountMillimes));
                int colorRes = isPositive ? R.color.income_positive : R.color.spent_negative;
                amount.setTextColor(ContextCompat.getColor(context, colorRes));
            }

            if (clickListener != null) {
                row.setOnClickListener(v -> clickListener.onTransactionClick(tx));
            }
            container.addView(row);
        }
    }
}
