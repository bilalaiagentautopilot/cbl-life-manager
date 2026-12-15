package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

final class CategoryDialogs {
    private CategoryDialogs() {
    }

    static void edit(final Activity activity, final Category existing, final Runnable after) {
        final ArrayList<Category> all = Store.loadCategories(activity);
        final String[] color = {existing != null ? existing.color
                : Categories.defaultColor(all.size())};
        final String[] icon = {existing != null ? existing.icon
                : Categories.defaultIcon(all.size())};
        final String oldName = existing == null ? "" : existing.name;

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 18);
        content.setPadding(pad, dp(activity, 12), pad, dp(activity, 8));

        EditText name = new EditText(activity);
        name.setHint(R.string.dialog_category_name);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setTextColor(activity.getColor(R.color.text));
        name.setHintTextColor(activity.getColor(R.color.text_tertiary));
        name.setTextSize(14f);
        name.setBackgroundResource(R.drawable.input_bg_v2);
        name.setPadding(dp(activity, 14), dp(activity, 12),
                dp(activity, 14), dp(activity, 12));
        if (existing != null) {
            name.setText(existing.name);
            name.setSelection(name.getText().length());
        }
        content.addView(name, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 48)));

        TextView colorLabel = label(activity, activity.getString(R.string.category_colour));
        content.addView(colorLabel);

        final LinearLayout colorRow = new LinearLayout(activity);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(colorRow);
        renderColors(activity, colorRow, color);

        TextView iconLabel = label(activity, activity.getString(R.string.category_icon));
        content.addView(iconLabel);

        final LinearLayout iconRow = new LinearLayout(activity);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(iconRow);
        renderIcons(activity, iconRow, icon);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(existing == null ? R.string.category_new : R.string.category_edit)
                .setView(scroll)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                String value = name.getText().toString().trim();
                                if (TextUtils.isEmpty(value)) {
                                    name.setError(activity.getString(R.string.need_category));
                                    return;
                                }
                                boolean duplicate = false;
                                for (Category category : all) {
                                    if (category.name.equalsIgnoreCase(value)
                                            && !category.name.equalsIgnoreCase(oldName)) {
                                        duplicate = true;
                                        break;
                                    }
                                }
                                if (duplicate) {
                                    name.setError(activity.getString(R.string.category_exists));
                                    return;
                                }
                                if (existing == null) {
                                    ArrayList<Category> categories = Store.loadCategories(activity);
                                    categories.add(new Category(value, color[0], icon[0]));
                                    Store.saveCategories(activity, categories);
                                } else {
                                    if (!value.equals(oldName)) {
                                        Store.renameCategory(activity, oldName, value);
                                    }
                                    ArrayList<Category> categories = Store.loadCategories(activity);
                                    for (Category category : categories) {
                                        if (category.name.equals(value)) {
                                            category.color = color[0];
                                            category.icon = icon[0];
                                        }
                                    }
                                    Store.saveCategories(activity, categories);
                                }
                                dialog.dismiss();
                                after.run();
                            }
                        });
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        name.requestFocus();
    }

    static void manage(final Activity activity, final Runnable after) {
        final ArrayList<Category> categories = Store.loadCategories(activity);
        ArrayList<Task> tasks = Store.loadTasks(activity);

        final AlertDialog[] holder = new AlertDialog[1];
        final Runnable reopen = new Runnable() {
            @Override
            public void run() {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                after.run();
                manage(activity, after);
            }
        };

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 16);
        content.setPadding(pad, dp(activity, 6), pad, dp(activity, 4));

        TextView add = new TextView(activity);
        add.setText(R.string.category_add);
        add.setTextSize(12f);
        add.setTextColor(activity.getColor(R.color.primary));
        add.setTypeface(null, Typeface.BOLD);
        add.setGravity(Gravity.CENTER);
        add.setBackgroundResource(R.drawable.btn_soft);
        add.setClickable(true);
        add.setFocusable(true);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 42));
        addParams.bottomMargin = dp(activity, 10);
        content.addView(add, addParams);

        for (int i = 0; i < categories.size(); i++) {
            final Category category = categories.get(i);
            final int index = i;
            int count = 0;
            for (Task task : tasks) {
                if (category.name.equals(task.category)) {
                    count++;
                }
            }

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(activity, 7), 0, dp(activity, 7));

            ImageView icon = new ImageView(activity);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    dp(activity, 34), dp(activity, 34));
            icon.setLayoutParams(iconParams);
            icon.setBackgroundResource(R.drawable.profile_bg);
            icon.setPadding(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 8));
            icon.setImageResource(Categories.iconRes(category.icon));
            icon.setColorFilter(Categories.colorInt(category.color,
                    activity.getColor(R.color.primary)));
            row.addView(icon);

            LinearLayout textWrap = new LinearLayout(activity);
            textWrap.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            wrapParams.leftMargin = dp(activity, 10);
            textWrap.setLayoutParams(wrapParams);
            TextView title = new TextView(activity);
            title.setText(category.name);
            title.setTextColor(activity.getColor(R.color.text));
            title.setTextSize(13.5f);
            title.setTypeface(null, Typeface.BOLD);
            textWrap.addView(title);
            TextView sub = new TextView(activity);
            sub.setText(activity.getResources().getQuantityString(
                    R.plurals.category_task_count, count, count));
            sub.setTextColor(activity.getColor(R.color.text_secondary));
            sub.setTextSize(13f);
            textWrap.addView(sub);
            row.addView(textWrap);

            row.addView(iconButton(activity, "↑", activity.getString(R.string.category_move_up),
                    index > 0, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ArrayList<Category> current = Store.loadCategories(activity);
                    Category moved = current.remove(index);
                    current.add(index - 1, moved);
                    Store.saveCategories(activity, current);
                    reopen.run();
                }
            }));
            row.addView(iconButton(activity, "↓", activity.getString(R.string.category_move_down),
                    index < categories.size() - 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            ArrayList<Category> current = Store.loadCategories(activity);
                            Category moved = current.remove(index);
                            current.add(index + 1, moved);
                            Store.saveCategories(activity, current);
                            reopen.run();
                        }
                    }));
            row.addView(iconButton(activity, "✎", activity.getString(R.string.category_rename),
                    true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    edit(activity, category, reopen);
                }
            }));
            row.addView(iconButton(activity, "×", activity.getString(R.string.delete),
                    true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    requestDelete(activity, category, reopen);
                }
            }));

            content.addView(row);

            View divider = new View(activity);
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 1));
            divider.setLayoutParams(dividerParams);
            divider.setBackgroundColor(activity.getColor(R.color.divider));
            content.addView(divider);
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.categories_title)
                .setView(scroll)
                .setNegativeButton(R.string.close, null)
                .create();
        holder[0] = dialog;
        dialog.show();

        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                edit(activity, null, reopen);
            }
        });
    }

    private static void requestDelete(final Activity activity, final Category category,
                                      final Runnable after) {
        ArrayList<Category> categories = Store.loadCategories(activity);
        if (categories.size() <= 1) {
            Toast.makeText(activity, R.string.categories_last,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<Task> tasks = Store.loadTasks(activity);
        int count = 0;
        for (Task task : tasks) {
            if (category.name.equals(task.category)) {
                count++;
            }
        }
        if (count == 0) {
            Dialogs.confirm(activity, activity.getString(R.string.category_delete_confirm), category.name,
                    activity.getString(R.string.delete), new Runnable() {
                        @Override
                        public void run() {
                            Store.deleteCategory(activity, category.name, null);
                            after.run();
                        }
                    });
            return;
        }

        final ArrayList<String> targets = new ArrayList<>();
        for (Category item : categories) {
            if (!item.name.equals(category.name)) {
                targets.add(item.name);
            }
        }
        String[] names = targets.toArray(new String[0]);
        new AlertDialog.Builder(activity)
                .setTitle(activity.getResources().getQuantityString(R.plurals.categories_move,
                        count, count))
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Store.deleteCategory(activity, category.name, targets.get(which));
                        after.run();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static void renderColors(final Activity activity, final LinearLayout row,
                                     final String[] selected) {
        row.removeAllViews();
        for (String value : Categories.COLORS) {
            final String color = value;
            TextView swatch = new TextView(activity);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(activity, 30), dp(activity, 30));
            params.rightMargin = dp(activity, 6);
            swatch.setLayoutParams(params);
            swatch.setGravity(Gravity.CENTER);
            swatch.setText(color.equals(selected[0]) ? "✓" : "");
            swatch.setTextColor(activity.getColor(R.color.white));
            swatch.setTextSize(12f);
            swatch.setTypeface(null, Typeface.BOLD);

            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(Categories.colorInt(color, activity.getColor(R.color.primary)));
            shape.setStroke(dp(activity, 2), color.equals(selected[0])
                    ? activity.getColor(R.color.text)
                    : activity.getColor(R.color.white));
            swatch.setBackground(shape);
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selected[0] = color;
                    renderColors(activity, row, selected);
                }
            });
            row.addView(swatch);
        }
    }

    private static void renderIcons(final Activity activity, final LinearLayout row,
                                    final String[] selected) {
        row.removeAllViews();
        for (String value : Categories.ICONS) {
            final String icon = value;
            ImageView image = new ImageView(activity);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(activity, 38), dp(activity, 38));
            params.rightMargin = dp(activity, 4);
            image.setLayoutParams(params);
            image.setPadding(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 8));
            image.setImageResource(Categories.iconRes(icon));
            boolean isSelected = icon.equals(selected[0]);
            image.setBackgroundResource(isSelected ? R.drawable.profile_bg : 0);
            image.setColorFilter(activity.getColor(isSelected
                    ? R.color.primary : R.color.text_secondary));
            image.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selected[0] = icon;
                    renderIcons(activity, row, selected);
                }
            });
            row.addView(image);
        }
    }

    private static TextView label(Activity activity, String text) {
        TextView view = new TextView(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(activity, 12);
        params.bottomMargin = dp(activity, 6);
        view.setLayoutParams(params);
        view.setText(text);
        view.setTextColor(activity.getColor(R.color.text_secondary));
        view.setTextSize(12f);
        view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private static TextView iconButton(Activity activity, String text, String description,
                                       boolean enabled, View.OnClickListener click) {
        TextView view = new TextView(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dp(activity, 30), dp(activity, 34));
        view.setLayoutParams(params);
        view.setGravity(Gravity.CENTER);
        view.setText(text);
        // The glyph is decoration; a screen reader would say "times" instead of the action.
        view.setContentDescription(description);
        view.setTextSize(15f);
        view.setTextColor(activity.getColor(enabled ? R.color.text_secondary
                : R.color.divider));
        view.setEnabled(enabled);
        if (enabled) {
            view.setOnClickListener(click);
        }
        return view;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
