package com.cbl.lifemanager;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;

/**
 * The khata (ledger) part of My Self: totals, people rows, history and add/edit dialogs.
 * Split out of MySelfActivity; it reads and writes the shared views through the host.
 */
final class KhataSection {
    private final MySelfActivity host;

    KhataSection(MySelfActivity host) {
        this.host = host;
    }

    // ----------------------------------------------------------------- khata

    static final class Totals {
        long receive;
        long give;
    }

    Totals khataTotals() {
        Totals totals = new Totals();
        for (long balance : personBalances(Store.loadKhata(host)).values()) {
            if (balance > 0) {
                totals.receive += balance;
            } else {
                totals.give += -balance;
            }
        }
        return totals;
    }

    private LinkedHashMap<String, Long> personBalances(ArrayList<KhataEntry> entries) {
        LinkedHashMap<String, Long> balances = new LinkedHashMap<String, Long>();
        for (KhataEntry entry : entries) {
            String person = entry.person.trim();
            if (person.isEmpty()) {
                continue;
            }
            String id = person.toLowerCase(Locale.ENGLISH);
            Long current = balances.get(id);
            balances.put(id, (current == null ? 0L : current) + entry.signedAmount());
        }
        return balances;
    }

    void buildKhata() {
        ArrayList<KhataEntry> entries = Store.loadKhata(host);
        host.khataPeople.removeAllViews();

        LinkedHashMap<String, Long> balances = personBalances(entries);
        LinkedHashMap<String, String> display = new LinkedHashMap<String, String>();
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<String, Integer>();
        LinkedHashMap<String, String> lastDate = new LinkedHashMap<String, String>();
        LinkedHashMap<String, KhataEntry> lastDue = new LinkedHashMap<String, KhataEntry>();

        for (KhataEntry entry : entries) {
            String person = entry.person.trim();
            if (person.isEmpty()) {
                continue;
            }
            String id = person.toLowerCase(Locale.ENGLISH);
            display.put(id, person);
            Integer count = counts.get(id);
            counts.put(id, count == null ? 1 : count + 1);
            String previous = lastDate.get(id);
            if (previous == null || entry.date.compareTo(previous) > 0) {
                lastDate.put(id, entry.date);
            }
            // The most recent promise wins: a later "I'll pay by the 15th" replaces the old date.
            if (entry.due != null && !entry.due.isEmpty()) {
                KhataEntry previousDue = lastDue.get(id);
                if (previousDue == null
                        || entry.date.compareTo(previousDue.date) > 0
                        || (entry.date.equals(previousDue.date)
                                && entry.createdAt >= previousDue.createdAt)) {
                    lastDue.put(id, entry);
                }
            }
        }

        long receive = 0;
        long give = 0;
        for (Long balance : balances.values()) {
            if (balance > 0) {
                receive += balance;
            } else {
                give += -balance;
            }
        }
        host.khataReceiveTotal.setText(money(receive));
        host.khataGiveTotal.setText(money(give));

        ArrayList<String> ids = new ArrayList<>(balances.keySet());
        Collections.sort(ids, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return display.get(b).compareToIgnoreCase(display.get(a));
            }
        });

        host.khataEmpty.setVisibility(ids.isEmpty() ? View.VISIBLE : View.GONE);
        for (final String id : ids) {
            KhataEntry dueEntry = lastDue.get(id);
            host.khataPeople.addView(personRow(display.get(id), balances.get(id),
                    counts.get(id), lastDate.get(id), entries,
                    dueEntry == null ? "" : dueEntry.due));
        }
        Nav.refreshBadges(host);
    }

    private View personRow(final String person, long balance, int count, String latest,
                           ArrayList<KhataEntry> entries, String due) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = host.dp(6);
        row.setLayoutParams(params);
        row.setPadding(host.dp(12), host.dp(11), host.dp(12), host.dp(11));

        LinearLayout left = new LinearLayout(host);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        left.setLayoutParams(leftParams);

        TextView name = new TextView(host);
        name.setText(person);
        name.setTextColor(host.getColor(R.color.text));
        name.setTextSize(13.5f);
        name.setTypeface(null, Typeface.BOLD);
        left.addView(name);

        TextView meta = new TextView(host);
        StringBuilder metaText = new StringBuilder();
        metaText.append(count).append(count == 1 ? " entry" : " entries");
        if (!TextUtils.isEmpty(latest)) {
            metaText.append(" · last ").append(Dates.shortDate(latest));
        }
        boolean overdue = balance != 0 && !TextUtils.isEmpty(due)
                && due.compareTo(Dates.today()) < 0;
        if (!TextUtils.isEmpty(due)) {
            metaText.append(" · ").append(host.getString(
                    overdue ? R.string.khata_overdue_chip : R.string.khata_due_chip,
                    Dates.shortDate(due)));
        }
        meta.setText(metaText.toString());
        meta.setTextColor(host.getColor(overdue ? R.color.danger : R.color.text_secondary));
        meta.setTextSize(12f);
        left.addView(meta);
        row.addView(left);

        TextView amount = new TextView(host);
        if (balance == 0) {
            amount.setText(R.string.khata_settled);
            amount.setTextColor(host.getColor(R.color.text_secondary));
        } else if (balance > 0) {
            amount.setText(host.getString(R.string.khata_owed_to_you, money(balance)));
            amount.setTextColor(host.getColor(R.color.success));
        } else {
            amount.setText(host.getString(R.string.khata_owed_by_you, money(-balance)));
            amount.setTextColor(host.getColor(R.color.danger));
        }
        amount.setTextSize(12f);
        amount.setTypeface(null, Typeface.BOLD);
        row.addView(amount);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistory(person);
            }
        });
        return row;
    }

    private void showHistory(String person) {
        ArrayList<KhataEntry> entries = KhataEntry.forPerson(Store.loadKhata(host), person);
        Collections.sort(entries, new Comparator<KhataEntry>() {
            @Override
            public int compare(KhataEntry a, KhataEntry b) {
                return b.date.compareTo(a.date);
            }
        });

        final AlertDialog[] historyDialog = new AlertDialog[1];
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(host.dp(16), host.dp(10), host.dp(16), host.dp(4));
        for (final KhataEntry entry : entries) {
            TextView row = new TextView(host);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = host.dp(6);
            row.setLayoutParams(params);
            row.setBackgroundResource(R.drawable.input_bg_v2);
            row.setPadding(host.dp(11), host.dp(10), host.dp(11), host.dp(10));
            CharSequence label = TextUtils.join(" · ", new Object[]{
                    Dates.shortDate(entry.date), entry.kindLabel(), money(entry.amount)
            });
            if (!TextUtils.isEmpty(entry.note)) {
                label = TextUtils.concat(label, "\n", entry.note);
            }
            row.setText(label);
            row.setTextColor(host.getColor(R.color.text));
            row.setTextSize(12f);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    historyDialog[0].dismiss();
                    showKhataDialog(null, entry);
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    historyDialog[0].dismiss();
                    confirmEntryDelete(entry);
                    return true;
                }
            });
            list.addView(row);
        }
        if (entries.isEmpty()) {
            TextView empty = new TextView(host);
            empty.setText(R.string.khata_empty);
            empty.setTextColor(host.getColor(R.color.text_tertiary));
            empty.setTextSize(12f);
            list.addView(empty);
        }

        ScrollView scroll = new ScrollView(host);
        scroll.addView(list);

        long balance = KhataEntry.balance(entries);
        String subtitle = balance > 0 ? host.getString(R.string.khata_owed_to_you, money(balance))
                : balance < 0 ? host.getString(R.string.khata_owed_by_you, money(-balance))
                : host.getString(R.string.khata_settled);

        AlertDialog.Builder builder = new AlertDialog.Builder(host)
                .setTitle(host.getString(R.string.khata_history, person))
                .setMessage(subtitle)
                .setView(scroll)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.khata_add, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog1, int which) {
                        showKhataDialog(person, null);
                    }
                });
        if (balance != 0 && !entries.isEmpty()) {
            final long settleAmount = balance;
            builder.setNeutralButton(R.string.khata_settle,
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog1, int which) {
                            confirmSettle(person, settleAmount);
                        }
                    });
        }
        // The statement goes in as a row at the top of the list: AlertDialog has
        // only three buttons and Close / Add / Settle are all needed.
        if (!entries.isEmpty()) {
            TextView shareRow = new TextView(host);
            shareRow.setText(R.string.khata_share_pdf);
            shareRow.setTextColor(host.getColor(R.color.primary));
            shareRow.setTypeface(null, Typeface.BOLD);
            shareRow.setTextSize(12f);
            shareRow.setBackgroundResource(R.drawable.input_bg_v2);
            shareRow.setPadding(host.dp(11), host.dp(10), host.dp(11), host.dp(10));
            LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            shareParams.bottomMargin = host.dp(6);
            shareRow.setLayoutParams(shareParams);
            shareRow.setClickable(true);
            shareRow.setFocusable(true);
            final String sharePerson = person;
            shareRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    historyDialog[0].dismiss();
                    shareStatement(sharePerson);
                }
            });
            list.addView(shareRow, 0);
        }
        AlertDialog dialog = builder.create();
        historyDialog[0] = dialog;
        dialog.show();
    }

    /**
     * Printable statement for one person, split the way a khata is actually kept:
     * loan money with that person (gave / took / got back) on top, and the daily
     * expenses paid on their behalf (paid entries) below, each with its own total.
     */
    private void shareStatement(String person) {
        ArrayList<KhataEntry> entries = KhataEntry.forPerson(Store.loadKhata(host), person);
        Collections.sort(entries, new Comparator<KhataEntry>() {
            @Override
            public int compare(KhataEntry a, KhataEntry b) {
                return a.date.compareTo(b.date);
            }
        });
        PdfExport.Report report = new PdfExport.Report();
        report.title = host.getString(R.string.khata_history, person);
        report.subtitle = host.getString(R.string.app_name);
        report.columns = new String[]{"Date", "Type", "Amount", "Note"};
        report.widths = new float[]{1.4f, 1.8f, 1.5f, 3.0f};
        long loanGave = 0, loanGot = 0, expensesPaid = 0;
        for (KhataEntry entry : entries) {
            if (KhataEntry.PAID.equals(entry.kind)) {
                expensesPaid += entry.amount;
            } else if (KhataEntry.GAVE.equals(entry.kind)) {
                loanGave += entry.amount;
            } else if (KhataEntry.GOT.equals(entry.kind)) {
                loanGot += entry.amount;
            } else if (KhataEntry.TOOK.equals(entry.kind)) {
                loanGave -= entry.amount;
            }
        }
        report.row(host.getString(R.string.khata_statement_loan));
        for (KhataEntry entry : entries) {
            if (!KhataEntry.PAID.equals(entry.kind)) {
                report.row(Dates.shortDate(entry.date), entry.kindLabel(),
                        money(entry.amount), entry.note == null ? "" : entry.note);
            }
        }
        report.row(host.getString(R.string.khata_statement_expenses));
        for (KhataEntry entry : entries) {
            if (KhataEntry.PAID.equals(entry.kind)) {
                report.row(Dates.shortDate(entry.date), entry.kindLabel(),
                        money(entry.amount), entry.note == null ? "" : entry.note);
            }
        }
        long loanBalance = loanGave - loanGot;
        long totalBalance = KhataEntry.balance(entries);
        report.footer = host.getString(R.string.khata_statement_footer,
                money(loanGave), money(loanGot), money(expensesPaid),
                balanceText(loanBalance), balanceText(totalBalance));
        String name = "khata-" + person.replaceAll("[^A-Za-z0-9]", "-") + ".pdf";
        java.io.File file = PdfExport.write(host, name, report);
        android.net.Uri uri = file == null ? null : Share.stage(host, file, name);
        boolean sent = Share.send(host, uri, "application/pdf",
                host.getString(R.string.khata_history, person),
                host.getString(R.string.khata_share_pdf));
        Toast.makeText(host, sent ? R.string.khata_pdf_ready : R.string.khata_pdf_failed,
                Toast.LENGTH_SHORT).show();
    }

    private String balanceText(long balance) {
        return balance > 0 ? host.getString(R.string.khata_owed_to_you, money(balance))
                : balance < 0 ? host.getString(R.string.khata_owed_by_you, money(-balance))
                : host.getString(R.string.khata_settled);
    }

    private void confirmSettle(final String person, final long balance) {
        String message = balance > 0
                ? host.getString(R.string.khata_settle_receive, money(balance))
                : host.getString(R.string.khata_settle_pay, money(-balance));
        Dialogs.confirm(host, host.getString(R.string.khata_settle_title, person), message,
                host.getString(R.string.khata_settle), new Runnable() {
                    @Override
                    public void run() {
                        settle(person, balance);
                    }
                });
    }

    private void settle(String person, long balance) {
        String kind = balance > 0 ? KhataEntry.GOT : KhataEntry.GAVE;
        saveEntry(null, person, kind, Math.abs(balance), Dates.today(), host.getString(R.string.khata_settled), "");
    }

    private void confirmEntryDelete(final KhataEntry entry) {
        Dialogs.confirm(host, host.getString(R.string.khata_delete_entry),
                entry.kindLabel() + " " + money(entry.amount),
                host.getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        final ArrayList<KhataEntry> all = Store.loadKhata(host);
                        int foundAt = -1;
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(entry.id)) {
                                all.remove(i);
                                foundAt = i;
                            }
                        }
                        final int position = foundAt;
                        Store.saveKhata(host, all);
                        Trash.addKhata(host, entry);
                        buildKhata();
                        host.refreshHeader();
                        UndoBar.show(host,
                                host.getString(R.string.khata_entry_deleted), new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<KhataEntry> current =
                                                Store.loadKhata(host);
                                        int at = position < 0 ? current.size()
                                                : Math.min(position, current.size());
                                        current.add(at, entry);
                                        Store.saveKhata(host, current);
                                        buildKhata();
                                        host.refreshHeader();
                                    }
                                });
                    }
                });
    }

    void showKhataDialog(final String presetPerson, final KhataEntry existing) {
        View content = LayoutInflater.from(host).inflate(R.layout.dialog_khata, null, false);
        final EditText person = content.findViewById(R.id.khataPerson);
        final EditText amount = content.findViewById(R.id.khataAmount);
        final EditText note = content.findViewById(R.id.khataNote);
        final TextView dateView = content.findViewById(R.id.khataDate);
        final TextView dueView = content.findViewById(R.id.khataDue);
        final TextView dueClear = content.findViewById(R.id.khataDueClear);
        final TextView[] chips = {
                content.findViewById(R.id.khataKindGave),
                content.findViewById(R.id.khataKindTook),
                content.findViewById(R.id.khataKindGot),
                content.findViewById(R.id.khataKindPaid)
        };
        final String[] kinds = {
                KhataEntry.GAVE, KhataEntry.TOOK, KhataEntry.GOT, KhataEntry.PAID
        };
        final String[] chosenKind = {existing == null ? KhataEntry.GAVE : existing.kind};
        final String[] chosenDate = {existing == null ? Dates.today() : existing.date};

        person.setText(existing == null ? (presetPerson == null ? "" : presetPerson)
                : existing.person);
        amount.setText(existing == null ? "" : String.valueOf(existing.amount));
        note.setText(existing == null ? "" : existing.note);
        dateView.setText(Dates.medium(chosenDate[0]));

        for (int i = 0; i < chips.length; i++) {
            styleChip(chips[i], kinds[i].equals(chosenKind[0]));
            final int index = i;
            chips[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosenKind[0] = kinds[index];
                    for (int j = 0; j < chips.length; j++) {
                        styleChip(chips[j], kinds[j].equals(chosenKind[0]));
                    }
                }
            });
        }
        dateView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickDate(chosenDate[0], new MySelfActivity.DatePicked() {
                    @Override
                    public void onDate(String key) {
                        chosenDate[0] = key;
                        dateView.setText(Dates.medium(key));
                    }
                });
            }
        });
        if (presetPerson != null && existing == null) {
            person.setSelection(person.getText().length());
        }

        final String[] chosenDue = {
                existing == null || existing.due == null ? "" : existing.due
        };
        showDue(dueView, dueClear, chosenDue[0]);
        dueView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickDate(chosenDue[0].isEmpty() ? Dates.today() : chosenDue[0],
                        new MySelfActivity.DatePicked() {
                            @Override
                            public void onDate(String key) {
                                chosenDue[0] = key;
                                showDue(dueView, dueClear, key);
                            }
                        });
            }
        });
        dueClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chosenDue[0] = "";
                showDue(dueView, dueClear, "");
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(existing == null ? R.string.khata_new_entry
                        : R.string.khata_edit_entry)
                .setView(content)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.add, null)
                .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                String who = person.getText().toString().trim();
                                double value = parseAmount(amount.getText().toString());
                                if (who.isEmpty()) {
                                    person.setError(host.getString(R.string.khata_need_person));
                                    return;
                                }
                                if (value <= 0) {
                                    amount.setError(host.getString(R.string.khata_need_amount));
                                    return;
                                }
                                saveEntry(existing, who, chosenKind[0],
                                        Math.round(value), chosenDate[0],
                                        note.getText().toString().trim(), chosenDue[0]);
                                dialog.dismiss();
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
    }

    private void saveEntry(KhataEntry existing, String person, String kind, long amount,
                           String date, String note, String due) {
        ArrayList<KhataEntry> all = Store.loadKhata(host);
        if (existing == null) {
            KhataEntry entry = new KhataEntry(Store.newId(), person, kind, amount, date, note,
                    System.currentTimeMillis());
            entry.due = due;
            all.add(entry);
        } else {
            for (KhataEntry entry : all) {
                if (entry.id.equals(existing.id)) {
                    entry.person = person;
                    entry.kind = kind;
                    entry.amount = amount;
                    entry.date = date;
                    entry.note = note;
                    entry.due = due;
                }
            }
        }
        Store.saveKhata(host, all);
        buildKhata();
        host.refreshHeader();
        KhataDue.schedule(host);
    }

    private void showDue(TextView view, TextView clear, String due) {
        boolean set = due != null && !due.isEmpty();
        view.setText(set ? Dates.medium(due) : host.getString(R.string.khata_due_none));
        view.setTextColor(host.getColor(set ? R.color.text : R.color.text_tertiary));
        clear.setVisibility(set ? View.VISIBLE : View.GONE);
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        chip.setTextColor(host.getColor(selected ? R.color.on_primary : R.color.primary));
        chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private double parseAmount(String raw) {
        try {
            return Double.parseDouble(raw.replace(",", "").trim());
        } catch (Exception e) {
            return 0;
        }
    }

    String money(long value) {
        return Money.format(host, value);
    }
}
