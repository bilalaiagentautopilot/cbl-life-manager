package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;

/** Daily spending for one month, with a category split, an optional limit and a PDF report. */
public class ExpensesActivity extends Activity {

    private TextView monthLabel;
    private TextView countLabel;
    private TextView totalLabel;
    private TextView budgetLabel;
    private TextView emptyLabel;
    private LinearLayout list;

    private int year;
    private int month;
    private final ArrayList<Expense> monthItems = new ArrayList<>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expenses);

        ((TextView) findViewById(R.id.topTitle)).setText(R.string.expenses_title);
        ((TextView) findViewById(R.id.topSubtitle)).setText(R.string.expenses_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        monthLabel = findViewById(R.id.expenseMonth);
        countLabel = findViewById(R.id.expenseCount);
        totalLabel = findViewById(R.id.expenseTotal);
        budgetLabel = findViewById(R.id.expenseBudgetState);
        emptyLabel = findViewById(R.id.expenseEmpty);
        list = findViewById(R.id.expenseList);

        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH);

        findViewById(R.id.expensePrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(-1);
            }
        });
        findViewById(R.id.expenseNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(1);
            }
        });
        findViewById(R.id.expenseAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addExpense();
            }
        });
        findViewById(R.id.expenseBudgetButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editBudget();
            }
        });
        findViewById(R.id.expensePdf).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sharePdf();
            }
        });

        render();
    }

    private void shiftMonth(int delta) {
        month += delta;
        if (month < 0) {
            month = 11;
            year--;
        } else if (month > 11) {
            month = 0;
            year++;
        }
        render();
    }

    private String monthKey() {
        return Dates.monthKey(year, month);
    }

    private void render() {
        String key = monthKey();
        monthItems.clear();
        for (Expense item : Expenses.load(this)) {
            if (item.date != null && item.date.startsWith(key)) {
                monthItems.add(item);
            }
        }

        monthLabel.setText(Dates.monthYear(year, month));
        countLabel.setText(getResources().getQuantityString(
                R.plurals.expenses_count, monthItems.size(), monthItems.size()));

        long total = 0;
        for (Expense item : monthItems) {
            total += item.amount;
        }
        totalLabel.setText(Money.format(this, total));

        long budget = Expenses.budget(this);
        if (budget <= 0) {
            budgetLabel.setText(R.string.expenses_budget_none);
            budgetLabel.setTextColor(getColor(R.color.text_secondary));
        } else if (total > budget) {
            budgetLabel.setText(getString(R.string.expenses_budget_over,
                    Money.format(this, total - budget)));
            budgetLabel.setTextColor(getColor(R.color.danger));
        } else {
            budgetLabel.setText(getString(R.string.expenses_budget_left,
                    Money.format(this, budget - total)));
            budgetLabel.setTextColor(getColor(R.color.text_secondary));
        }

        list.removeAllViews();
        emptyLabel.setVisibility(monthItems.isEmpty() ? View.VISIBLE : View.GONE);

        if (!monthItems.isEmpty()) {
            list.addView(splitCard());
        }
        String lastDate = null;
        for (Expense item : monthItems) {
            if (!item.date.equals(lastDate)) {
                list.addView(dateHeader(item.date));
                lastDate = item.date;
            }
            list.addView(row(item));
        }
    }

    /** One compact line per category used this month, biggest first. */
    private View splitCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card_bg_v2);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(12);
        card.setLayoutParams(params);

        TextView title = new TextView(this);
        title.setText(R.string.expenses_split);
        title.setTextColor(getColor(R.color.text_secondary));
        title.setTextSize(11f);
        title.setTypeface(null, Typeface.BOLD);
        title.setLetterSpacing(0.06f);
        card.addView(title);

        String key = monthKey();
        ArrayList<String> used = Expenses.categoriesUsed(this, key);
        for (String category : used) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lineParams.topMargin = dp(8);
            line.setLayoutParams(lineParams);

            TextView name = new TextView(this);
            name.setText(category);
            name.setTextColor(getColor(R.color.text));
            name.setTextSize(13f);
            name.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            TextView amount = new TextView(this);
            amount.setText(Money.format(this, Expenses.categoryTotal(this, key, category)));
            amount.setTextColor(getColor(R.color.text_secondary));
            amount.setTextSize(13f);
            amount.setTypeface(null, Typeface.BOLD);
            line.addView(amount);

            card.addView(line);
        }
        return card;
    }

    private TextView dateHeader(String dateKey) {
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(12);
        params.bottomMargin = dp(6);
        header.setLayoutParams(params);
        header.setText(Dates.medium(dateKey));
        header.setTextColor(getColor(R.color.text_secondary));
        header.setTextSize(11f);
        header.setTypeface(null, Typeface.BOLD);
        header.setLetterSpacing(0.06f);
        return header;
    }

    private View row(final Expense item) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(6);
        row.setLayoutParams(params);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView category = new TextView(this);
        category.setText(item.category);
        category.setTextColor(getColor(R.color.text));
        category.setTextSize(13.5f);
        category.setTypeface(null, Typeface.BOLD);
        left.addView(category);

        TextView note = new TextView(this);
        note.setText(TextUtils.isEmpty(item.note) ? Dates.shortDate(item.date) : item.note);
        note.setTextColor(getColor(R.color.text_secondary));
        note.setTextSize(12f);
        note.setMaxLines(1);
        note.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(note);
        row.addView(left);

        TextView amount = new TextView(this);
        amount.setText("−" + Money.format(this, item.amount));
        amount.setTextColor(getColor(R.color.danger));
        amount.setTextSize(13f);
        amount.setTypeface(null, Typeface.BOLD);
        row.addView(amount);

        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                confirmDelete(item);
                return true;
            }
        });
        return row;
    }

    private void addExpense() {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), dp(4));

        final EditText amount = new EditText(this);
        amount.setHint(R.string.expenses_amount_hint);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);
        amount.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(12)});
        box.addView(amount);

        // A past day is the normal case: fuel is logged in the evening, bills after they are paid.
        final String[] chosenDate = {Dates.today()};
        final TextView dateRow = new TextView(this);
        dateRow.setText(getString(R.string.expenses_date, Dates.display(chosenDate[0])));
        dateRow.setTextSize(14f);
        dateRow.setTextColor(getColor(R.color.primary));
        dateRow.setPadding(0, dp(12), 0, dp(12));
        dateRow.setClickable(true);
        dateRow.setFocusable(true);
        dateRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Calendar day = Dates.calendar(chosenDate[0]);
                new DatePickerDialog(ExpensesActivity.this,
                        new DatePickerDialog.OnDateSetListener() {
                            @Override
                            public void onDateSet(DatePicker view, int y, int m, int d) {
                                Calendar picked = Calendar.getInstance();
                                picked.set(y, m, d, 12, 0, 0);
                                chosenDate[0] = Dates.key(picked.getTime());
                                dateRow.setText(getString(R.string.expenses_date,
                                        Dates.display(chosenDate[0])));
                            }
                        }, day.get(Calendar.YEAR), day.get(Calendar.MONTH),
                        day.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        box.addView(dateRow);

        final Spinner category = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Expenses.CATEGORIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        category.setAdapter(adapter);
        LinearLayout.LayoutParams spinnerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        spinnerParams.topMargin = dp(10);
        category.setLayoutParams(spinnerParams);
        box.addView(category);

        final EditText note = new EditText(this);
        note.setHint(R.string.expenses_note_hint);
        note.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setMaxLines(2);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = dp(10);
        note.setLayoutParams(noteParams);
        box.addView(note);

        new AlertDialog.Builder(this)
                .setTitle(R.string.expenses_add)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.expenses_save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        saveNew(amount.getText().toString(),
                                (String) category.getSelectedItem(),
                                note.getText().toString(), chosenDate[0]);
                    }
                })
                .show();
    }

    private void saveNew(String amountText, String category, String note, String dateKey) {
        long value = parseAmount(amountText);
        if (value <= 0) {
            Toast.makeText(this, R.string.expenses_amount_needed, Toast.LENGTH_SHORT).show();
            return;
        }
        String day = TextUtils.isEmpty(dateKey) ? Dates.today() : dateKey;
        Expense item = new Expense(Store.newId(), value, category, note, day,
                System.currentTimeMillis());
        Expenses.add(this, item);
        // Show the month the money was spent in, so a back-dated entry is never invisible.
        Calendar on = Dates.calendar(day);
        year = on.get(Calendar.YEAR);
        month = on.get(Calendar.MONTH);
        render();

        String key = monthKey();
        long budget = Expenses.budget(this);
        long total = Expenses.monthTotal(this, key);
        if (budget > 0 && total > budget) {
            Toast.makeText(this, getString(R.string.expenses_budget_alert,
                    Money.format(this, total - budget)), Toast.LENGTH_LONG).show();
        }
    }

    private void editBudget() {
        final EditText input = new EditText(this);
        input.setHint(R.string.expenses_budget_hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(12)});
        long current = Expenses.budget(this);
        if (current > 0) {
            input.setText(String.valueOf(current));
        }
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(4), dp(20), dp(4));
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(R.string.expenses_budget_title)
                .setMessage(R.string.expenses_budget_sub)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.expenses_save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Expenses.setBudget(ExpensesActivity.this,
                                parseAmount(input.getText().toString()));
                        Toast.makeText(ExpensesActivity.this, R.string.expenses_budget_saved,
                                Toast.LENGTH_SHORT).show();
                        render();
                    }
                })
                .show();
    }

    private void confirmDelete(final Expense item) {
        Dialogs.confirm(this, getString(R.string.expenses_delete_title),
                getString(R.string.expenses_delete_body, Money.format(this, item.amount)),
                getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        Trash.addExpense(ExpensesActivity.this, item);
                        Expenses.remove(ExpensesActivity.this, item.id);
                        render();
                    }
                });
    }

    private void sharePdf() {
        if (monthItems.isEmpty()) {
            Toast.makeText(this, R.string.expenses_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        PdfExport.Report report = new PdfExport.Report();
        String range = Dates.monthYear(year, month);
        report.title = getString(R.string.expenses_title);
        report.subtitle = range + " · " + getString(R.string.app_name);
        report.columns = new String[]{"Date", "Category", "Note", "Amount"};
        report.widths = new float[]{1.6f, 1.8f, 3f, 1.8f};
        for (Expense item : monthItems) {
            report.row(item.date, item.category, item.note, Money.format(this, item.amount));
        }
        long budget = Expenses.budget(this);
        String footer = getString(R.string.expenses_pdf_total,
                Money.format(this, Expenses.monthTotal(this, monthKey())));
        if (budget > 0) {
            footer += "  ·  " + getString(R.string.expenses_pdf_budget, Money.format(this, budget));
        }
        report.footer = footer;

        File file = PdfExport.write(this, "expenses-" + monthKey() + ".pdf", report);
        Uri uri = file == null ? null : Share.stage(this, file, file.getName());
        boolean sent = Share.send(this, uri, "application/pdf", report.subtitle,
                getString(R.string.expenses_pdf));
        Toast.makeText(this, sent ? R.string.expenses_pdf_ready : R.string.expenses_pdf_failed,
                Toast.LENGTH_SHORT).show();
    }

    private long parseAmount(String text) {
        if (text == null) {
            return 0;
        }
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.isEmpty() || digits.length() > 12) {
            return 0;
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException failure) {
            return 0;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
