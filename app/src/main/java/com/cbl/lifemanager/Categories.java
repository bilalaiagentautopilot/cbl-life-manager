package com.cbl.lifemanager;

final class Categories {
    static final String HOME = "Home";
    static final String LAPTOP = "Laptop";
    static final String MOBILE = "Mobile";
    static final String OUTSIDE = "Outside";
    static final String BUSINESS = "Business";

    static final String[] DEFAULT_NAMES = {HOME, LAPTOP, MOBILE, OUTSIDE, BUSINESS};
    static final String[] COLORS = {
            "#0F766E", "#3B82F6", "#10B981", "#F59E0B",
            "#EC4899", "#06B6D4", "#C2410C", "#EF4444"
    };
    static final String[] ICONS = {
            "home", "laptop", "mobile", "place",
            "business", "book", "heart", "star"
    };

    private Categories() {
    }

    static String defaultColor(int index) {
        return COLORS[index % COLORS.length];
    }

    static String defaultIcon(int index) {
        return ICONS[index % ICONS.length];
    }

    static int colorInt(String color, int fallback) {
        try {
            return android.graphics.Color.parseColor(color);
        } catch (Exception failure) {
            Warn.log("Categories.colorInt", failure);
            return fallback;
        }
    }

    static int iconRes(String icon) {
        if ("home".equals(icon)) {
            return R.drawable.ic_cat_home;
        }
        if ("laptop".equals(icon)) {
            return R.drawable.ic_cat_laptop;
        }
        if ("mobile".equals(icon)) {
            return R.drawable.ic_cat_mobile;
        }
        if ("place".equals(icon)) {
            return R.drawable.ic_cat_place;
        }
        if ("business".equals(icon)) {
            return R.drawable.ic_cat_business;
        }
        if ("heart".equals(icon)) {
            return R.drawable.ic_cat_heart;
        }
        if ("star".equals(icon)) {
            return R.drawable.ic_cat_star;
        }
        return R.drawable.ic_cat_book;
    }
}
