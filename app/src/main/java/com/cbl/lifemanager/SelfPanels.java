package com.cbl.lifemanager;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * The expiry, family rescue and letters panels of My Self, split out of MySelfActivity.
 * The views are read through the host activity.
 */
final class SelfPanels {
    private final MySelfActivity host;

    SelfPanels(MySelfActivity host) {
        this.host = host;
    }

    // ---------------------------------------------------------------------- expiry

    private static final String GROUP_GONE = "gone";
    private static final String GROUP_SOON = "soon";
    private static final String GROUP_LATER = "later";
    private static final String GROUP_READY = "ready";
    private static final String GROUP_SEALED = "sealed";

    void buildExpiry() {
        ArrayList<Expiry> expiries = Store.loadExpiries(host);
        int[] counts = Expiry.countUp(expiries);
        host.expirySummary.setText(Expiry.summary(host, counts[0], counts[1]));
        host.expirySummary.setTextColor(host.getColor(counts[1] > 0 ? R.color.danger
                : counts[0] > 0 ? R.color.waiting : R.color.text));
        // Only worth a line when the OS will not let us say anything at all.
        host.expiryStatus.setVisibility(Reminders.canPost(host) ? View.GONE : View.VISIBLE);
        host.expiryList.removeAllViews();
        host.expiryEmpty.setVisibility(expiries.isEmpty() ? View.VISIBLE : View.GONE);
        String group = "";
        for (Expiry expiry : expiries) {
            String next = expiryGroup(expiry);
            if (!next.equals(group)) {
                group = next;
                host.expiryList.addView(host.groupHeading(host.getString(expiryGroupLabel(next))));
            }
            host.expiryList.addView(expiryRow(expiry));
        }
    }

    private String expiryGroup(Expiry expiry) {
        int away = expiry.daysAway();
        if (away < 0) {
            return GROUP_GONE;
        }
        return away <= Expiry.ALERT_DAYS[0] ? GROUP_SOON : GROUP_LATER;
    }

    private int expiryGroupLabel(String group) {
        if (GROUP_GONE.equals(group)) {
            return R.string.expiry_group_gone;
        }
        return GROUP_SOON.equals(group) ? R.string.expiry_group_soon : R.string.expiry_group_later;
    }

    private View expiryRow(final Expiry expiry) {
        int away = expiry.daysAway();
        String meta = expiry.whenText(host) + " · " + Dates.medium(expiry.dateKey);
        if (!expiry.note.isEmpty()) {
            meta = meta + " · " + expiry.note;
        }
        MySelfActivity.Row row = host.new Row(expiry.name, meta);
        row.metaColor(away < 0 ? R.color.danger
                : away <= Expiry.ALERT_DAYS[1] ? R.color.waiting : R.color.text_secondary);
        row.trailing(Dates.shortDate(expiry.dateKey));
        row.shell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showExpiryDialog(expiry);
            }
        });
        row.shell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                host.confirmRemove(host.getString(R.string.self_delete_confirm, expiry.name),
                        host.getString(R.string.self_delete_body), new Runnable() {
                            @Override
                            public void run() {
                                Trash.addExpiry(host, expiry);
                                Reminders.cancelExpiry(host, expiry);
                                Reminders.dismissExpiry(host, expiry.id);
                                Store.removeExpiry(host, expiry.id);
                                buildExpiry();
                                Toast.makeText(host, R.string.expiry_deleted,
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                return true;
            }
        });
        return row.shell;
    }

    void showExpiryDialog(final Expiry existing) {
        MySelfActivity.Form form = host.new Form();
        final EditText name = form.field(R.string.expiry_field_name, R.string.expiry_hint_name,
                InputType.TYPE_CLASS_TEXT, false);
        final String[] chosenKind = {existing == null
                ? Expiry.KIND_DOCUMENT : existing.kind};
        final String[] chosenDate = {existing == null ? "" : existing.dateKey};
        final TextView kind = form.choice(R.string.expiry_field_kind,
                Expiry.kindLabel(host, chosenKind[0]));
        final TextView date = form.choice(R.string.expiry_field_date,
                expiryDateLabel(chosenDate[0]));
        final EditText note = form.field(R.string.expiry_field_note, R.string.expiry_hint_note,
                InputType.TYPE_CLASS_TEXT, true);
        if (existing != null) {
            name.setText(existing.name);
            note.setText(existing.note);
        }
        kind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickKind(Expiry.KINDS, kind, new MySelfActivity.KindPicked() {
                    @Override
                    public void onKind(int index) {
                        chosenKind[0] = Expiry.KINDS[index];
                    }
                });
            }
        });
        date.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickDate(chosenDate[0].isEmpty() ? Dates.today() : chosenDate[0],
                        new MySelfActivity.DatePicked() {
                            @Override
                            public void onDate(String key) {
                                chosenDate[0] = key;
                                date.setText(expiryDateLabel(key));
                            }
                        });
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(existing == null ? R.string.expiry_new_title : R.string.expiry_edit_title)
                .setView(form.shell)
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
                                String what = name.getText().toString().trim();
                                if (what.isEmpty()) {
                                    name.setError(host.getString(R.string.expiry_need_name));
                                    return;
                                }
                                if (!Expiry.isDay(chosenDate[0])) {
                                    Toast.makeText(host,
                                            R.string.expiry_need_date, Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                saveExpiry(existing, what, chosenKind[0], chosenDate[0],
                                        note.getText().toString().trim());
                                dialog.dismiss();
                            }
                        });
            }
        });
        dialog.show();
        host.focusDialog(dialog, name);
    }

    private String expiryDateLabel(String key) {
        return Expiry.isDay(key) ? Dates.medium(key) : host.getString(R.string.expiry_need_date);
    }

    private void saveExpiry(Expiry existing, String name, String kind, String dateKey, String note) {
        String previous = existing == null ? "" : existing.dateKey;
        Expiry expiry = existing == null ? new Expiry() : existing;
        expiry.name = name;
        expiry.kind = kind;
        expiry.dateKey = dateKey;
        expiry.note = note;
        if (existing == null || !previous.equals(dateKey)) {
            expiry.rungDays = 0;
            expiry.softRung = false;
        }
        Store.saveExpiry(host, expiry);
        Reminders.scheduleExpiry(host, expiry);
        buildExpiry();
        Toast.makeText(host, R.string.expiry_saved, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------- family rescue info

    void buildFamily() {
        ArrayList<RescueItem> items = Store.loadRescueItems(host);
        host.familyList.removeAllViews();
        host.familyEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        String group = "";
        for (RescueItem item : items) {
            if (!item.kind.equals(group)) {
                group = item.kind;
                host.familyList.addView(host.groupHeading(host.getString(RescueItem.groupLabelRes(group))));
            }
            host.familyList.addView(familyRow(item));
        }
    }

    private View familyRow(final RescueItem item) {
        MySelfActivity.Row row = host.new Row(item.name,
                item.bodyText().isEmpty() ? RescueItem.kindLabel(host, item.kind)
                        : item.bodyText());
        if (!item.phone.isEmpty()) {
            row.trailingAction(host.getString(R.string.family_call), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dial(item.phone);
                }
            });
        }
        if (!item.link.isEmpty()) {
            row.trailingAction(host.getString(R.string.family_link_open), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openLink(item.link);
                }
            });
        }
        row.shell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFamilyDialog(item);
            }
        });
        row.shell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                host.confirmRemove(host.getString(R.string.self_delete_confirm, item.name),
                        host.getString(R.string.self_delete_body), new Runnable() {
                            @Override
                            public void run() {
                                Store.removeRescueItem(host, item.id);
                                buildFamily();
                                Toast.makeText(host, R.string.family_deleted,
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                return true;
            }
        });
        return row.shell;
    }

    void showFamilyDialog(final RescueItem existing) {
        MySelfActivity.Form form = host.new Form();
        final String[] chosenKind = {existing == null
                ? RescueItem.KIND_CONTACT : existing.kind};
        final TextView kind = form.choice(R.string.family_field_kind,
                RescueItem.kindLabel(host, chosenKind[0]));
        final EditText name = form.field(R.string.family_field_name,
                R.string.family_hint_contact, InputType.TYPE_CLASS_TEXT, false);
        final EditText detail = form.field(R.string.family_field_detail,
                R.string.family_hint_detail, InputType.TYPE_CLASS_TEXT, true);
        final EditText phone = form.field(R.string.family_field_phone,
                R.string.family_hint_phone, InputType.TYPE_CLASS_PHONE, false);
        final EditText link = form.field(R.string.family_field_link,
                R.string.family_hint_link,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, false);
        if (existing != null) {
            name.setText(existing.name);
            detail.setText(existing.detail);
            phone.setText(existing.phone);
            link.setText(existing.link);
        }
        kind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.pickKind(RescueItem.KINDS, kind, new MySelfActivity.KindPicked() {
                    @Override
                    public void onKind(int index) {
                        chosenKind[0] = RescueItem.KINDS[index];
                    }
                });
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(existing == null ? R.string.family_new_title
                        : R.string.family_edit_title)
                .setView(form.shell)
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
                                String what = name.getText().toString().trim();
                                if (what.isEmpty()) {
                                    name.setError(host.getString(R.string.family_need_name));
                                    return;
                                }
                                RescueItem item = existing == null
                                        ? new RescueItem() : existing;
                                item.kind = chosenKind[0];
                                item.name = what;
                                item.detail = detail.getText().toString().trim();
                                item.phone = phone.getText().toString().trim();
                                item.link = link.getText().toString().trim();
                                Store.saveRescueItem(host, item);
                                buildFamily();
                                Toast.makeText(host, R.string.family_saved,
                                        Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            }
                        });
            }
        });
        dialog.show();
        host.focusDialog(dialog, name);
    }

    private void dial(String phone) {
        Intent intent = new Intent(Intent.ACTION_DIAL,
                android.net.Uri.parse("tel:" + phone));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            host.startActivity(intent);
        } catch (android.content.ActivityNotFoundException missing) {
            Toast.makeText(host, R.string.family_no_dialer, Toast.LENGTH_SHORT).show();
        }
    }

    private void openLink(String link) {
        Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            host.startActivity(intent);
        } catch (android.content.ActivityNotFoundException missing) {
            Toast.makeText(host, R.string.family_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    // --------------------------------------------------------------------- letters

    void buildLetters() {
        ArrayList<Letter> letters = Store.loadLetters(host);
        long now = System.currentTimeMillis();
        host.letterList.removeAllViews();
        host.letterEmpty.setVisibility(letters.isEmpty() ? View.VISIBLE : View.GONE);
        String group = "";
        for (Letter letter : letters) {
            String next = letter.isOpen(now) ? GROUP_READY : GROUP_SEALED;
            if (!next.equals(group)) {
                group = next;
                host.letterList.addView(host.groupHeading(host.getString(GROUP_READY.equals(group)
                        ? R.string.letter_group_ready : R.string.letter_group_sealed)));
            }
            host.letterList.addView(letterRow(letter, now));
        }
    }

    private View letterRow(final Letter letter, long now) {
        boolean open = letter.isOpen(now);
        MySelfActivity.Row row = host.new Row(host.firstLine(letter.body),
                open ? letter.agoText(host)
                        : letter.statusText(host, now) + " · " + letter.writtenText(host));
        row.metaColor(open ? R.color.primary : R.color.text_secondary);
        if (open) {
            row.trailingAction(host.getString(R.string.letter_open_now), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    readLetter(letter);
                }
            });
        }
        row.shell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                readLetter(letter);
            }
        });
        row.shell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                host.confirmRemove(host.getString(R.string.letter_delete_confirm),
                        host.getString(R.string.letter_delete_body), new Runnable() {
                            @Override
                            public void run() {
                                Reminders.cancelLetter(host, letter);
                                Reminders.dismissLetter(host, letter.id);
                                Store.removeLetter(host, letter.id);
                                buildLetters();
                                Toast.makeText(host, R.string.letter_deleted,
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                return true;
            }
        });
        return row.shell;
    }

    private void readLetter(Letter letter) {
        long now = System.currentTimeMillis();
        if (!letter.isOpen(now)) {
            new AlertDialog.Builder(host)
                    .setTitle(R.string.letter_locked_title)
                    .setMessage(host.getString(R.string.letter_locked_body,
                            Dates.medium(letter.openDateKey())))
                    .setNegativeButton(R.string.close, null)
                    .show();
            return;
        }
        new AlertDialog.Builder(host)
                .setTitle(letter.agoText(host))
                .setMessage(letter.body)
                .setNegativeButton(R.string.close, null)
                .show();
    }

    void showLetterDialog() {
        MySelfActivity.Form form = host.new Form();
        final EditText body = form.field(R.string.letter_field_body, R.string.letter_hint_body,
                InputType.TYPE_CLASS_TEXT, true);
        body.setMinLines(5);
        body.setMaxLines(7);
        final Calendar today = Calendar.getInstance();
        final long[] chosenOpen = {Letter.openingMorning(today, Letter.OPEN_MONTHS[0])};
        final TextView open = form.choice(R.string.letter_field_open,
                letterOpenLabel(chosenOpen[0]));
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] labels = {host.getString(R.string.letter_open_3),
                        host.getString(R.string.letter_open_6), host.getString(R.string.letter_open_12),
                        host.getString(R.string.letter_open_custom)};
                new AlertDialog.Builder(host)
                        .setItems(labels, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                if (which < Letter.OPEN_MONTHS.length) {
                                    chosenOpen[0] = Letter.openingMorning(today,
                                            Letter.OPEN_MONTHS[which]);
                                    open.setText(letterOpenLabel(chosenOpen[0]));
                                    return;
                                }
                                host.pickDate(Dates.today(), new MySelfActivity.DatePicked() {
                                    @Override
                                    public void onDate(String key) {
                                        chosenOpen[0] = morningOf(key);
                                        open.setText(letterOpenLabel(chosenOpen[0]));
                                    }
                                });
                            }
                        })
                        .show();
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(R.string.letter_field_body)
                .setView(form.shell)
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
                                String text = body.getText().toString().trim();
                                if (text.isEmpty()) {
                                    body.setError(host.getString(R.string.letter_need_body));
                                    return;
                                }
                                Letter letter = new Letter();
                                letter.body = text;
                                letter.writtenAt = System.currentTimeMillis();
                                letter.openAt = chosenOpen[0];
                                Store.saveLetter(host, letter);
                                Reminders.scheduleLetter(host, letter);
                                buildLetters();
                                Toast.makeText(host, R.string.letter_saved,
                                        Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            }
                        });
            }
        });
        dialog.show();
        host.focusDialog(dialog, body);
    }

    private String letterOpenLabel(long openAt) {
        return Dates.medium(Dates.key(new java.util.Date(openAt))) + " · 09:00";
    }

    private long morningOf(String dateKey) {
        Calendar cal = Dates.calendar(dateKey);
        return Letter.nineOn(cal);
    }
}
