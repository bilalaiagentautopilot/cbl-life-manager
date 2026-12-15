package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Date;

final class Rows {
    private static String openEventId;
    private static WeakReference<View> openEventBody = new WeakReference<>(null);
    private static WeakReference<TextView> openEventChevron = new WeakReference<>(null);
    private static MediaPlayer previewPlayer;
    private static TextView previewPlayButton;
    private static String previewPlayingPath;

    private Rows() {
    }

    static View task(Activity activity, Task task, boolean card, Runnable after) {
        return task(activity, task, card, 0, after);
    }

    static View task(final Activity activity, final Task task, boolean card, int index,
                     final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.item_task, null, false);
        styleRow(activity, view, card);

        final CheckBox check = view.findViewById(R.id.taskCheck);
        final TextView text = view.findViewById(R.id.taskText);
        TextView date = view.findViewById(R.id.taskDate);
        TextView priority = view.findViewById(R.id.taskPriority);
        TextView indexView = view.findViewById(R.id.taskIndex);

        indexView.setVisibility(index > 0 ? View.VISIBLE : View.GONE);
        if (index > 0) {
            indexView.setText(String.valueOf(index));
        }

        check.setChecked(task.done);
        text.setText(task.text);
        int overdue = task.done ? 0 : task.daysOverdue();
        boolean aged = overdue >= Task.AGED_DAYS;
        if (task.done) {
            text.setPaintFlags(text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            text.setTextColor(activity.getColor(R.color.text_tertiary));
        } else {
            text.setPaintFlags(text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            text.setTextColor(activity.getColor(aged ? R.color.waiting : R.color.text));
        }

        boolean hasDate = task.date != null && !task.date.isEmpty();
        boolean hasTime = task.time != null && !task.time.isEmpty();
        String repeatLabel = task.repeatLabel();
        long ringAt = task.done ? 0 : task.reminderAt();
        if (hasDate || hasTime || ringAt > 0 || !repeatLabel.isEmpty()) {
            StringBuilder label = new StringBuilder();
            if (hasDate) {
                if (aged) {
                    label.append(activity.getResources().getQuantityString(
                            R.plurals.task_waiting, overdue, overdue));
                } else {
                    label.append(Dates.today().equals(task.date)
                            ? "Due today"
                            : "Due " + Dates.shortDate(task.date));
                }
            }
            if (hasTime) {
                if (label.length() > 0) {
                    label.append(" · ");
                }
                label.append(task.time);
            }
            if (ringAt > 0) {
                if (label.length() > 0) {
                    label.append(" · ");
                }
                // "At time" rings on the hour already shown, so only the word is new.
                if (task.reminderMinutes == 0) {
                    label.append(activity.getString(R.string.dialog_reminder));
                } else {
                    label.append(activity.getString(R.string.event_reminder_at,
                            Dates.time(ringAt)));
                }
            }
            if (!repeatLabel.isEmpty()) {
                if (label.length() > 0) {
                    label.append(" · ");
                }
                label.append("Repeats " + repeatLabel.toLowerCase());
            }
            date.setVisibility(View.VISIBLE);
            date.setText(label.toString());
            if (aged) {
                date.setTextColor(activity.getColor(R.color.waiting));
            }
        } else {
            date.setVisibility(View.GONE);
        }

        if (!task.done && !task.priorityLabel().isEmpty()) {
            priority.setVisibility(View.VISIBLE);
            priority.setText(task.priorityLabel());
            if (Task.PRIORITY_HIGH.equals(task.priority)) {
                priority.setBackgroundResource(R.drawable.badge_high);
                priority.setTextColor(Color.parseColor("#C0392B"));
            } else if (Task.PRIORITY_MEDIUM.equals(task.priority)) {
                priority.setBackgroundResource(R.drawable.badge_medium);
                priority.setTextColor(Color.parseColor("#A16207"));
            } else {
                priority.setBackgroundResource(R.drawable.badge_low);
                priority.setTextColor(Color.parseColor("#1F7A4D"));
            }
        } else {
            priority.setVisibility(View.GONE);
        }

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrayList<Task> tasks = Store.loadTasks(activity);
                for (Task item : tasks) {
                    if (item.id.equals(task.id)) {
                        if (item.isRepeating() && !item.done) {
                            item.date = item.nextDate();
                            Toast.makeText(activity, activity.getString(
                                            R.string.task_repeat_next, Dates.shortDate(item.date)),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            item.done = !item.done;
                        }
                    }
                }
                Store.saveTasks(activity, tasks);
                for (Task armed : tasks) {
                    if (armed.id.equals(task.id)) {
                        if (armed.done) {
                            Reminders.cancelTask(activity, armed);
                        } else {
                            Reminders.scheduleTask(activity, armed);
                        }
                    }
                }
                after.run();
            }
        });

        text.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.task(activity, task.category, task, after);
            }
        });

        view.findViewById(R.id.taskDelete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.confirm(activity, activity.getString(R.string.delete_task), task.text,
                        activity.getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                ArrayList<Task> tasks = Store.loadTasks(activity);
                                int position = -1;
                                for (int i = tasks.size() - 1; i >= 0; i--) {
                                    if (tasks.get(i).id.equals(task.id)) {
                                        position = i;
                                        tasks.remove(i);
                                    }
                                }
                                Store.saveTasks(activity, tasks);
                                Trash.addTask(activity, task);
                                Reminders.cancelTask(activity, task);
                                Reminders.dismissTask(activity, task.id);
                                after.run();
                                final int restoreAt = position;
                                UndoBar.show(activity, "Task deleted", new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<Task> current = Store.loadTasks(activity);
                                        int at = restoreAt < 0 ? 0
                                                : Math.min(restoreAt, current.size());
                                        current.add(at, task);
                                        Store.saveTasks(activity, current);
                                        Reminders.scheduleTask(activity, task);
                                        after.run();
                                    }
                                });
                            }
                        });
            }
        });
        return view;
    }

    static View goal(final Activity activity, final Goal goal, final String bucket,
                     boolean card, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.item_goal, null, false);
        styleRow(activity, view, card);

        final CheckBox check = view.findViewById(R.id.goalCheck);
        TextView text = view.findViewById(R.id.goalText);
        check.setChecked(goal.done);
        text.setText(goal.text);
        text.setTextSize(card ? 14f : 12.5f);
        if (goal.done) {
            text.setPaintFlags(text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            text.setTextColor(activity.getColor(R.color.text_tertiary));
        } else {
            text.setPaintFlags(text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            text.setTextColor(activity.getColor(R.color.text));
        }

        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrayList<Goal> goals = Store.loadGoals(activity, bucket);
                for (Goal item : goals) {
                    if (item.id.equals(goal.id)) {
                        item.done = !item.done;
                    }
                }
                Store.saveGoals(activity, bucket, goals);
                after.run();
            }
        });

        text.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.goal(activity, bucket, goal, after);
            }
        });

        view.findViewById(R.id.goalDelete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.confirm(activity, activity.getString(R.string.delete_goal), goal.text,
                        activity.getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                ArrayList<Goal> goals = Store.loadGoals(activity, bucket);
                                int position = -1;
                                for (int i = goals.size() - 1; i >= 0; i--) {
                                    if (goals.get(i).id.equals(goal.id)) {
                                        position = i;
                                        goals.remove(i);
                                    }
                                }
                                Store.saveGoals(activity, bucket, goals);
                                after.run();
                                final int restoreAt = position;
                                UndoBar.show(activity, "Goal deleted", new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<Goal> current = Store.loadGoals(activity, bucket);
                                        int at = restoreAt < 0 ? 0
                                                : Math.min(restoreAt, current.size());
                                        current.add(at, goal);
                                        Store.saveGoals(activity, bucket, current);
                                        after.run();
                                    }
                                });
                            }
                        });
            }
        });
        return view;
    }

    static View note(final Activity activity, final Note note, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.item_note, null, false);
        styleRow(activity, view, true);

        TextView text = view.findViewById(R.id.noteText);
        text.setText(note.text);

        TextView meta = view.findViewById(R.id.noteMeta);
        long touched = note.lastTouched();
        if (touched > 0) {
            String day = Dates.key(new Date(touched));
            String when = Dates.today().equals(day)
                    ? Dates.time(touched)
                    : Dates.shortDate(day);
            boolean edited = note.updatedAt > note.createdAt;
            meta.setText(activity.getString(
                    edited ? R.string.note_edited : R.string.note_added, when));
            meta.setVisibility(View.VISIBLE);
        } else {
            meta.setVisibility(View.GONE);
        }

        final TextView pin = view.findViewById(R.id.notePin);
        stylePin(pin, note.pinned, activity);
        pin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrayList<Note> notes = Store.loadNotes(activity);
                for (Note item : notes) {
                    if (item.id.equals(note.id)) {
                        item.pinned = !item.pinned;
                    }
                }
                Store.saveNotes(activity, notes);
                after.run();
            }
        });

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.note(activity, note, after);
            }
        });

        view.findViewById(R.id.noteDelete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.confirm(activity, activity.getString(R.string.delete_note), note.text,
                        activity.getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                ArrayList<Note> notes = Store.loadNotes(activity);
                                int position = -1;
                                for (int i = notes.size() - 1; i >= 0; i--) {
                                    if (notes.get(i).id.equals(note.id)) {
                                        position = i;
                                        notes.remove(i);
                                    }
                                }
                                Store.saveNotes(activity, notes);
                                Trash.addNote(activity, note);
                                after.run();
                                final int restoreAt = position;
                                UndoBar.show(activity, "Note deleted", new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<Note> current = Store.loadNotes(activity);
                                        int at = restoreAt < 0 ? 0
                                                : Math.min(restoreAt, current.size());
                                        current.add(at, note);
                                        Store.saveNotes(activity, current);
                                        after.run();
                                    }
                                });
                            }
                        });
            }
        });
        return view;
    }

    static View event(final Activity activity, final Event event, boolean card,
                      final Runnable after) {
        return event(activity, event, card, false, after);
    }

    static View event(final Activity activity, final Event event, boolean card, boolean compact,
                      final Runnable after) {
        return event(activity, event, card, compact, null, after);
    }

    static View event(final Activity activity, final Event event, boolean card, boolean compact,
                      String dateLabel, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.item_event, null, false);
        styleRow(activity, view, card);

        final TextView title = view.findViewById(R.id.eventTitle);
        TextView date = view.findViewById(R.id.eventDate);
        TextView time = view.findViewById(R.id.eventTime);
        TextView meta = view.findViewById(R.id.eventMeta);
        final View header = view.findViewById(R.id.eventHeader);
        final View body = view.findViewById(R.id.eventBody);
        final TextView chevron = view.findViewById(R.id.eventExpandIcon);

        title.setText(event.title);
        if (TextUtils.isEmpty(dateLabel)) {
            date.setVisibility(View.GONE);
        } else {
            date.setText(dateLabel);
            date.setVisibility(View.VISIBLE);
        }
        if (TextUtils.isEmpty(event.time)) {
            time.setVisibility(View.GONE);
        } else {
            time.setVisibility(View.VISIBLE);
            time.setText(event.time);
        }
        if (compact) {
            view.findViewById(R.id.eventDelete).setVisibility(View.GONE);
            view.findViewById(R.id.eventAlertButton).setVisibility(View.GONE);
            ((TextView) view.findViewById(R.id.eventEditButton))
                    .setText(R.string.event_open_details);
            header.setContentDescription(event.title + ", tap to expand");
        }

        boolean ruleOn = event.rule != null && event.rule.enabled;
        boolean reminderOn = event.reminderAt > 0;
        view.findViewById(R.id.eventAlertBadge)
                .setVisibility(ruleOn || reminderOn ? View.VISIBLE : View.GONE);
        String metaText = "";
        if (ruleOn) {
            metaText = "Alerts · " + event.rule.frequencyLabel();
        } else if (reminderOn) {
            long ring = event.reminderAt > System.currentTimeMillis()
                    ? event.reminderAt : event.nextReminderAt();
            metaText = "Reminder " + Dates.dateTime(ring > 0 ? ring : event.reminderAt);
        }
        if (!Task.REPEAT_NONE.equals(event.repeat)) {
            String repeats = activity.getString(R.string.event_repeats, event.repeatLabel());
            metaText = metaText.isEmpty() ? repeats : metaText + " · " + repeats;
        }
        if (metaText.isEmpty()) {
            meta.setVisibility(View.GONE);
        } else {
            meta.setVisibility(View.VISIBLE);
            meta.setText(metaText);
        }

        int imageCount = 0;
        int voiceCount = 0;
        int fileCount = 0;
        if (event.attachments != null) {
            for (Attachment attachment : event.attachments) {
                if (attachment.isImage()) {
                    imageCount++;
                } else if (attachment.isAudio()) {
                    voiceCount++;
                } else {
                    fileCount++;
                }
            }
        }
        bindPreviewBadge(view, R.id.eventImageBadge, R.id.eventImageCount, imageCount);
        bindPreviewBadge(view, R.id.eventVoiceBadge, R.id.eventVoiceCount, voiceCount);
        bindPreviewBadge(view, R.id.eventFileBadge, R.id.eventFileCount, fileCount);

        TextView notes = view.findViewById(R.id.eventNotes);
        if (!TextUtils.isEmpty(event.notes) && !event.notes.trim().isEmpty()) {
            notes.setText(event.notes.trim());
            notes.setVisibility(View.VISIBLE);
        }
        LinearLayout images = view.findViewById(R.id.eventImages);
        LinearLayout voices = view.findViewById(R.id.eventVoices);
        LinearLayout files = view.findViewById(R.id.eventFiles);
        View imagesScroll = view.findViewById(R.id.eventImagesScroll);
        if (event.attachments != null) {
            for (Attachment attachment : event.attachments) {
                if (attachment.isImage()) {
                    addPreviewImage(activity, images, attachment);
                } else if (attachment.isAudio()) {
                    addPreviewVoice(activity, voices, attachment);
                } else {
                    addPreviewFile(activity, files, attachment);
                }
            }
        }
        imagesScroll.setVisibility(images.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        voices.setVisibility(voices.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        files.setVisibility(files.getChildCount() > 0 ? View.VISIBLE : View.GONE);

        if (event.id.equals(openEventId)) {
            body.setVisibility(View.VISIBLE);
            chevron.setText("▾");
            openEventBody = new WeakReference<>(body);
            openEventChevron = new WeakReference<>(chevron);
        }

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleEventBody(event.id, body, chevron);
            }
        };
        header.setOnClickListener(toggle);
        chevron.setOnClickListener(toggle);

        view.findViewById(R.id.eventEditButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(activity, EventEditorActivity.class);
                intent.putExtra(EventEditorActivity.EXTRA_EVENT_ID, event.id);
                activity.startActivity(intent);
            }
        });
        view.findViewById(R.id.eventAlertButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(activity, AlertRuleActivity.class);
                intent.putExtra(AlertRuleActivity.EXTRA_EVENT_ID, event.id);
                activity.startActivity(intent);
            }
        });

        view.findViewById(R.id.eventDelete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.confirm(activity, activity.getString(R.string.delete_event), event.title,
                        activity.getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                if (event.id.equals(openEventId)) {
                                    clearEventExpansion();
                                }
                                stopEventAudio();
                                Reminders.cancel(activity, event);
                                Reminders.cancelRule(activity, event);
                                Reminders.clearEventNotifications(activity, event.id);
                                ArrayList<Event> events = Store.loadEvents(activity);
                                int position = -1;
                                for (int i = events.size() - 1; i >= 0; i--) {
                                    if (events.get(i).id.equals(event.id)) {
                                        position = i;
                                        events.remove(i);
                                    }
                                }
                                Store.saveEvents(activity, events);
                                after.run();
                                final int restoreAt = position;
                                final ArrayList<String> paths = attachmentPaths(event);
                                UndoBar.show(activity, "Event deleted", new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<Event> current = Store.loadEvents(activity);
                                        int at = restoreAt < 0 ? 0
                                                : Math.min(restoreAt, current.size());
                                        current.add(at, event);
                                        Store.saveEvents(activity, current);
                                        if (event.reminderAt > 0) {
                                            Reminders.ensureChannels(activity);
                                            Reminders.schedule(activity, event);
                                        }
                                        if (event.rule != null && event.rule.enabled
                                                && event.rule.hasType()) {
                                            Reminders.ensureChannels(activity);
                                            Reminders.scheduleRule(activity, event);
                                        }
                                        after.run();
                                    }
                                }, new Runnable() {
                                    @Override
                                    public void run() {
                                        for (String path : paths) {
                                            Store.deleteAttachment(path);
                                        }
                                    }
                                });
                            }
                        });
            }
        });
        return view;
    }

    private static void toggleEventBody(String eventId, View body, TextView chevron) {
        if (body.getVisibility() == View.VISIBLE) {
            body.setVisibility(View.GONE);
            chevron.setText("›");
            if (eventId.equals(openEventId)) {
                openEventId = null;
            }
            if (openEventBody.get() == body) {
                openEventBody.clear();
                openEventChevron.clear();
            }
            stopEventAudio();
            return;
        }
        stopEventAudio();
        closeOpenEventBody();
        openEventId = eventId;
        openEventBody = new WeakReference<>(body);
        openEventChevron = new WeakReference<>(chevron);
        body.setVisibility(View.VISIBLE);
        chevron.setText("▾");
    }

    static void clearEventExpansion() {
        closeOpenEventBody();
        openEventId = null;
        stopEventAudio();
    }

    static void stopEventAudio() {
        MediaPlayer player = previewPlayer;
        previewPlayer = null;
        previewPlayingPath = null;
        TextView button = previewPlayButton;
        previewPlayButton = null;
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.stop();
                }
            } catch (Exception failure) {
                Warn.log("Rows.stopEventAudio", failure);
            }
            try {
                player.release();
            } catch (Exception failure) {
                Warn.log("Rows.stopEventAudio", failure);
            }
        }
        if (button != null) {
            button.setText(R.string.event_editor_play);
        }
    }

    private static void closeOpenEventBody() {
        View body = openEventBody.get();
        if (body != null) {
            body.setVisibility(View.GONE);
        }
        TextView chevron = openEventChevron.get();
        if (chevron != null) {
            chevron.setText("›");
        }
        openEventBody.clear();
        openEventChevron.clear();
    }

    private static void bindPreviewBadge(View view, int groupId, int countId, int count) {
        View group = view.findViewById(groupId);
        if (count <= 0) {
            group.setVisibility(View.GONE);
            return;
        }
        group.setVisibility(View.VISIBLE);
        TextView label = view.findViewById(countId);
        label.setText(String.valueOf(count));
    }

    private static void addPreviewImage(Activity activity, LinearLayout container,
                                        final Attachment attachment) {
        int size = dp(activity, 62);
        if (!new File(attachment.path).exists()) {
            TextView missing = new TextView(activity);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.rightMargin = dp(activity, 8);
            missing.setLayoutParams(params);
            missing.setBackgroundResource(R.drawable.input_bg_v2);
            missing.setGravity(Gravity.CENTER);
            missing.setText(R.string.event_preview_missing);
            missing.setTextColor(activity.getColor(R.color.text_tertiary));
            missing.setTextSize(10f);
            container.addView(missing);
            return;
        }
        ImageView image = new ImageView(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
        params.rightMargin = dp(activity, 8);
        image.setLayoutParams(params);
        image.setBackgroundResource(R.drawable.input_bg_v2);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bitmap = decodeThumb(attachment.path, size);
        if (bitmap != null) {
            image.setImageBitmap(bitmap);
        } else {
            image.setImageResource(R.drawable.ic_attachment_image);
        }
        image.setContentDescription(activity.getString(R.string.event_preview_photo));
        image.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Attachments.open(activity, attachment);
            }
        });
        container.addView(image);
    }

    private static void addPreviewVoice(final Activity activity, LinearLayout container,
                                        final Attachment attachment) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.input_bg_v2);
        row.setPadding(dp(activity, 8), dp(activity, 7),
                dp(activity, 8), dp(activity, 7));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(activity, 6);
        row.setLayoutParams(rowParams);

        ImageView icon = new ImageView(activity);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 16), dp(activity, 16)));
        icon.setImageResource(R.drawable.ic_attachment_voice);
        icon.setColorFilter(activity.getColor(R.color.primary));
        row.addView(icon);

        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.leftMargin = dp(activity, 8);
        labelParams.rightMargin = dp(activity, 8);
        labels.setLayoutParams(labelParams);

        TextView name = new TextView(activity);
        name.setText(TextUtils.isEmpty(attachment.name)
                ? activity.getString(R.string.event_preview_voice) : attachment.name);
        name.setTextColor(activity.getColor(R.color.text));
        name.setTextSize(12f);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(name);

        TextView meta = new TextView(activity);
        String size = Attachments.sizeLabel(attachment.size);
        String voiceLabel = activity.getString(R.string.event_preview_voice);
        meta.setText(size.isEmpty() ? voiceLabel : voiceLabel + " · " + size);
        meta.setTextColor(activity.getColor(R.color.text_secondary));
        meta.setTextSize(12f);
        labels.addView(meta);
        row.addView(labels);

        final TextView play = new TextView(activity);
        play.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 58), dp(activity, 30)));
        play.setGravity(Gravity.CENTER);
        play.setBackgroundResource(R.drawable.btn_soft);
        play.setTextColor(activity.getColor(R.color.primary));
        play.setTextSize(11f);
        play.setTypeface(null, Typeface.BOLD);
        play.setText(R.string.event_editor_play);
        if (!new File(attachment.path).exists()) {
            play.setText(R.string.event_preview_missing);
            play.setTextColor(activity.getColor(R.color.text_tertiary));
            play.setEnabled(false);
        }
        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!new File(attachment.path).exists()) {
                    return;
                }
                if (attachment.path.equals(previewPlayingPath)) {
                    stopEventAudio();
                    return;
                }
                stopEventAudio();
                try {
                    MediaPlayer player = new MediaPlayer();
                    player.setDataSource(attachment.path);
                    player.prepare();
                    player.start();
                    previewPlayer = player;
                    previewPlayingPath = attachment.path;
                    previewPlayButton = play;
                    play.setText(R.string.event_editor_stop_play);
                    player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                        @Override
                        public void onCompletion(MediaPlayer mp) {
                            if (previewPlayer == mp) {
                                stopEventAudio();
                            }
                        }
                    });
                    player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                        @Override
                        public boolean onError(MediaPlayer mp, int what, int extra) {
                            if (previewPlayer == mp) {
                                stopEventAudio();
                            }
                            Toast.makeText(activity, R.string.event_preview_play_fail,
                                    Toast.LENGTH_SHORT).show();
                            return true;
                        }
                    });
                } catch (Exception e) {
                    stopEventAudio();
                    Toast.makeText(activity, R.string.event_preview_play_fail,
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        row.addView(play);
        container.addView(row);
    }

    private static void addPreviewFile(final Activity activity, LinearLayout container,
                                       final Attachment attachment) {
        boolean exists = new File(attachment.path).exists();
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.input_bg_v2);
        row.setPadding(dp(activity, 8), dp(activity, 7),
                dp(activity, 8), dp(activity, 7));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(activity, 6);
        row.setLayoutParams(rowParams);

        ImageView icon = new ImageView(activity);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 16), dp(activity, 16)));
        icon.setImageResource(R.drawable.ic_attachment_file);
        icon.setColorFilter(activity.getColor(R.color.primary));
        row.addView(icon);

        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.leftMargin = dp(activity, 8);
        labels.setLayoutParams(labelParams);

        TextView name = new TextView(activity);
        name.setText(TextUtils.isEmpty(attachment.name) ? "File" : attachment.name);
        name.setTextColor(activity.getColor(R.color.text));
        name.setTextSize(12f);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(name);

        TextView meta = new TextView(activity);
        String size = Attachments.sizeLabel(attachment.size);
        meta.setText(exists ? size : activity.getString(R.string.event_preview_missing));
        meta.setTextColor(activity.getColor(exists ? R.color.text_secondary : R.color.danger));
        meta.setTextSize(12f);
        labels.addView(meta);
        row.addView(labels);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Attachments.open(activity, attachment);
            }
        });
        container.addView(row);
    }

    private static Bitmap decodeThumb(String path, int target) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= target
                    && bounds.outHeight / (sample * 2) >= target) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, options);
        } catch (Exception e) {
            return null;
        }
    }

    private static ArrayList<String> attachmentPaths(Event event) {
        ArrayList<String> paths = new ArrayList<>();
        if (event.attachments != null) {
            for (Attachment attachment : event.attachments) {
                addPath(paths, attachment.path);
            }
        }
        addPath(paths, event.voicePath);
        addPath(paths, event.imagePath);
        return paths;
    }

    private static void addPath(ArrayList<String> paths, String path) {
        if (!TextUtils.isEmpty(path) && !paths.contains(path)) {
            paths.add(path);
        }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static void styleRow(Activity activity, View view, boolean card) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        if (card) {
            view.setBackgroundResource(R.drawable.row_card_bg);
            params.bottomMargin = Math.round(8 * activity.getResources().getDisplayMetrics().density);
        } else {
            view.setBackgroundColor(Color.TRANSPARENT);
        }
        view.setLayoutParams(params);
    }

    /** A pinned note leads the list, so its star takes the ink colour; others stay faint. */
    private static void stylePin(TextView pin, boolean pinned, Activity activity) {
        pin.setTextColor(activity.getColor(pinned ? R.color.primary : R.color.text_tertiary));
        pin.setContentDescription(activity.getString(
                pinned ? R.string.note_unpin : R.string.note_pin));
    }
}
