package com.masroufi.app.util;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;

import com.masroufi.app.R;

/**
 * Standard spending and income categories available across Masroufi,
 * along with each category's matching icon and badge color.
 */
public final class Categories {

    public static final String[] EXPENSE_CATEGORIES = {
            "Food",
            "Transport",
            "Bills",
            "Shopping",
            "Health",
            "Entertainment",
            "Education",
            "Other"
    };

    public static final String[] INCOME_CATEGORIES = {
            "Allowance",
            "Salary",
            "Gift",
            "Refund",
            "Other"
    };

    public static final String CATEGORY_TRANSFER = "Transfer";

    private Categories() {
    }

    @DrawableRes
    public static int getIconRes(String category) {
        if (category == null) {
            return R.drawable.ic_cat_other;
        }
        switch (category) {
            case "Food":
                return R.drawable.ic_cat_food;
            case "Transport":
                return R.drawable.ic_cat_transport;
            case "Bills":
                return R.drawable.ic_cat_bills;
            case "Shopping":
                return R.drawable.ic_cat_shopping;
            case "Health":
                return R.drawable.ic_cat_health;
            case "Entertainment":
                return R.drawable.ic_cat_entertainment;
            case "Education":
                return R.drawable.ic_cat_education;
            case "Allowance":
            case "Salary":
            case "Gift":
            case "Refund":
                return R.drawable.ic_cat_income;
            case CATEGORY_TRANSFER:
                return R.drawable.ic_cat_transfer;
            default:
                return R.drawable.ic_cat_other;
        }
    }

    @ColorRes
    public static int getAccentColorRes(String category) {
        if (category == null) {
            return R.color.cat_other;
        }
        switch (category) {
            case "Food":
                return R.color.cat_food;
            case "Transport":
                return R.color.cat_transport;
            case "Bills":
                return R.color.cat_bills;
            case "Shopping":
                return R.color.cat_shopping;
            case "Health":
                return R.color.cat_health;
            case "Entertainment":
                return R.color.cat_entertainment;
            case "Education":
                return R.color.cat_education;
            case "Allowance":
            case "Salary":
            case "Gift":
            case "Refund":
                return R.color.cat_income;
            case CATEGORY_TRANSFER:
                return R.color.cat_transfer;
            default:
                return R.color.cat_other;
        }
    }

    @ColorRes
    public static int getSoftBgColorRes(String category) {
        if (category == null) {
            return R.color.cat_other_bg;
        }
        switch (category) {
            case "Food":
                return R.color.cat_food_bg;
            case "Transport":
                return R.color.cat_transport_bg;
            case "Bills":
                return R.color.cat_bills_bg;
            case "Shopping":
                return R.color.cat_shopping_bg;
            case "Health":
                return R.color.cat_health_bg;
            case "Entertainment":
                return R.color.cat_entertainment_bg;
            case "Education":
                return R.color.cat_education_bg;
            case "Allowance":
            case "Salary":
            case "Gift":
            case "Refund":
                return R.color.cat_income_bg;
            case CATEGORY_TRANSFER:
                return R.color.cat_transfer_bg;
            default:
                return R.color.cat_other_bg;
        }
    }
}
