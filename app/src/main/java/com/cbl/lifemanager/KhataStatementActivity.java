package com.cbl.lifemanager;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

/** One month of khata entries: what went out, what came in, and a CSV of it. */
public class KhataStatementActivity extends Activity {
    private TextView statementMonth;
    private TextView statementCount;
    private TextView statementOut;
    private TextView statementIn;
    private TextView statementNet;
    private TextView statementEmpty;
    private TextView shareCsv;
    private LinearLayout statementList;

    private int year;
    private int month;
    private final ArrayList<KhataEntry> monthEntries = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_khata_statement);

        statementMonth = findViewById(R.id.statementMonth);
        statementCount = findViewById(R.id.statementCount);
        statementOut = findViewById(R.id.statementOut);
        statementIn = findViewById(R.id.statementIn);
        statementNet = findViewById(R.id.statementNet);
        statementEmpty = findViewById(R.id.statementEmpty);
        shareCsv = findViewById(R.id.shareCsv);
        statementList = findViewById(R.id.statementList);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.khata_statement);
        subtitle.setText(R.string.khata_statement_sub);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH);

        findViewById(R.id.prevMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(-1);
            }
        });
        findViewById(R.id.nextMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(1);
            }
        });
        shareCsv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareCsv();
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

    private void render() {
        String key = Dates.monthKey(year, month);
        monthEntries.clear();
        for (KhataEntry entry : Store.loadKhata(this)) {
            if (entry.date != null && entry.date.startsWith(key)) {
                monthEntries.add(entry);
            }
        }
        Collections.sort(monthEntries, new Comparator<KhataEntry>() {
            @Override
            public int compare(KhataEntry a, KhataEntry b) {
                int byDate = a.date.compareTo(b.date);
                if (byDate != 0) {
                    return byDate;
                }
                return a.createdAt < b.createdAt ? -1 : a.createdAt > b.createdAt ? 1 : 0;
            }
        });

        long out = 0;
        long in = 0;
        for (KhataEntry entry : monthEntries) {
            if (isOutgoing(entry.kind)) {
                out += entry.amount;
            } else {
                in += entry.amount;
            }
        }

        statementMonth.setText(Dates.monthYear(year, month));
        statementCount.setText(getString(R.string.khata_entry_count, monthEntries.size()));
        statementOut.setText(money(out));
        statementIn.setText(money(in));
        long net = in - out;
        if (net == 0) {
            statementNet.setText(R.string.khata_net_even);
        } else if (net > 0) {
            statementNet.setText(getString(R.string.khata_net_in, money(net)));
        } else {
            statementNet.setText(getString(R.string.khata_net_out, money(-net)));
        }

        statementList.removeAllViews();
        boolean empty = monthEntries.isEmpty();
        statementEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        shareCsv.setAlpha(empty ? 0.4f : 1f);
        shareCsv.setEnabled(!empty);

        String lastDate = null;
        for (KhataEntry entry : monthEntries) {
            if (!entry.date.equals(lastDate)) {
                statementList.addView(dateHeader(entry.date));
                lastDate = entry.date;
            }
            statementList.addView(entryRow(entry));
        }
    }

    /** Money leaving your hands: what you lent, and what you paid back. */
    private boolean isOutgoing(String kind) {
        return KhataEntry.GAVE.equals(kind) || KhataEntry.PAID.equals(kind);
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

    private View entryRow(KhataEntry entry) {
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

        TextView person = new TextView(this);
        person.setText(TextUtils.isEmpty(entry.person) ? "—" : entry.person);
        person.setTextColor(getColor(R.color.text));
        person.setTextSize(13.5f);
        person.setTypeface(null, Typeface.BOLD);
        left.addView(person);

        StringBuilder meta = new StringBuilder(entry.kindLabel());
        if (!TextUtils.isEmpty(entry.note)) {
            meta.append(" · ").append(entry.note);
        }
        TextView sub = new TextView(this);
        sub.setText(meta.toString());
        sub.setTextColor(getColor(R.color.text_secondary));
        sub.setTextSize(12f);
        sub.setMaxLines(2);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(sub);
        row.addView(left);

        TextView amount = new TextView(this);
        amount.setText((isOutgoing(entry.kind) ? "−" : "+") + money(entry.amount));
        amount.setTextColor(getColor(isOutgoing(entry.kind) ? R.color.danger : R.color.success));
        amount.setTextSize(13f);
        amount.setTypeface(null, Typeface.BOLD);
        row.addView(amount);
        return row;
    }

    private void shareCsv() {
        if (monthEntries.isEmpty()) {
            return;
        }
        String fileName = "khata-" + Dates.monthKey(year, month) + ".csv";
        File dir = new File(getCacheDir(), "share");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Toast.makeText(this, R.string.khata_csv_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir, fileName));
            out.write(toCsv().getBytes("UTF-8"));
            out.flush();
        } catch (Exception e) {
            Toast.makeText(this, R.string.khata_csv_failed, Toast.LENGTH_SHORT).show();
            return;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                }
            }
        }

        Uri uri = Uri.parse("content://" + getPackageName() + ".files/" + fileName);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT,
                getString(R.string.khata_statement) + " — " + Dates.monthYear(year, month));
        send.setClipData(ClipData.newRawUri(fileName, uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, getString(R.string.khata_share_csv)));
        Toast.makeText(this, R.string.khata_csv_ready, Toast.LENGTH_SHORT).show();
    }

    private String toCsv() {
        StringBuilder csv = new StringBuilder("Date,Person,Type,Amount,Note\n");
        long out = 0;
        long in = 0;
        for (KhataEntry entry : monthEntries) {
            if (isOutgoing(entry.kind)) {
                out += entry.amount;
            } else {
                in += entry.amount;
            }
            csv.append(escape(entry.date)).append(',')
                    .append(escape(entry.person)).append(',')
                    .append(escape(entry.kindLabel())).append(',')
                    .append(entry.amount).append(',')
                    .append(escape(entry.note)).append('\n');
        }
        csv.append('\n');
        csv.append("Total out,,,").append(out).append(",\n");
        csv.append("Total in,,,").append(in).append(",\n");
        return csv.toString();
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0 && value.indexOf('\n') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private String money(long value) {
        return "Rs " + String.format(Locale.ENGLISH, "%,d", value);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
