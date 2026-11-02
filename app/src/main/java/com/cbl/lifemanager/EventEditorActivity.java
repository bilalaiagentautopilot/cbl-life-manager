package com.cbl.lifemanager;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;

public class EventEditorActivity extends Activity {
    public static final String EXTRA_EVENT_ID = "extra_event_id";
    public static final String EXTRA_DATE = "extra_date";

    private static final int REQ_IMAGE = 201;
    private static final int REQ_AUDIO_PERMISSION = 202;
    private static final int REQ_NOTIFICATION_PERMISSION = 203;
    private static final int REQ_FILE = 204;
    private static final int REQ_RULE = 205;
    private static final long MAX_VOICE_MS = 120000L;
    private static final long MAX_IMAGE_BYTES = 2L * 1024L * 1024L;
    private static final long MAX_FILE_BYTES = 10L * 1024L * 1024L;

    private EditText titleInput;
    private EditText notesInput;
    private TextView dateValue;
    private TextView timeValue;
    private TextView clearTime;
    private TextView reminderHint;
    private LinearLayout reminderChips;
    private TextView repeatHint;
    private LinearLayout repeatChips;
    private TextView addPhotoButton;
    private TextView addVoiceButton;
    private TextView voiceTimer;
    private LinearLayout attachmentsList;
    private TextView attachmentsEmpty;
    private TextView notificationStatus;
    private TextView notificationDetail;
    private TextView deleteButton;

    private final ArrayList<TextView> reminderChipViews = new ArrayList<>();
    private final int[] reminderOffsets = {-1, 0, 10, 60, 1440};
    private final int[] reminderLabels = {
            R.string.event_editor_reminder_off,
            R.string.event_editor_reminder_at,
            R.string.event_editor_reminder_10,
            R.string.event_editor_reminder_60,
            R.string.event_editor_reminder_1440
    };

    private final ArrayList<TextView> repeatChipViews = new ArrayList<>();
    private final String[] repeatValues = {
            Task.REPEAT_NONE, Task.REPEAT_DAILY, Task.REPEAT_WEEKLY,
            Task.REPEAT_MONTHLY, Task.REPEAT_YEARLY
    };
    private final int[] repeatLabels = {
            R.string.repeat_none, R.string.repeat_daily, R.string.repeat_weekly,
            R.string.repeat_monthly, R.string.repeat_yearly
    };

    private Event original;
    private String eventDate = "";
    private String eventTime = "";
    private int reminderOffset = -1;
    private String repeatValue = Task.REPEAT_NONE;
    private NotificationRule rule = new NotificationRule();
    private final ArrayList<Attachment> attachments = new ArrayList<>();
    private final ArrayList<String> newFiles = new ArrayList<>();
    private final ArrayList<String> removedFiles = new ArrayList<>();
    private boolean saved = false;

    private MediaRecorder recorder;
    private boolean recording = false;
    private long recordStart = 0;
    private File recordFile;
    private final Handler handler = new Handler();
    private MediaPlayer player;
    private String playingPath = "";
    private TextView playingButton;

    private long pendingReminderAt = 0;
    private boolean pendingReminderPast = false;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!recording) {
                return;
            }
            long elapsed = System.currentTimeMillis() - recordStart;
            voiceTimer.setText(getString(R.string.event_recording_timer,
                    formatDuration(elapsed), formatDuration(MAX_VOICE_MS)));
            if (elapsed >= MAX_VOICE_MS) {
                stopRecording(true);
            } else {
                handler.postDelayed(this, 250);
            }
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_editor);

        titleInput = findViewById(R.id.eventTitleInput);
        notesInput = findViewById(R.id.eventNotesInput);
        dateValue = findViewById(R.id.eventDateValue);
        timeValue = findViewById(R.id.eventTimeValue);
        clearTime = findViewById(R.id.clearEventTime);
        reminderHint = findViewById(R.id.reminderHint);
        reminderChips = findViewById(R.id.reminderChips);
        repeatHint = findViewById(R.id.repeatHint);
        repeatChips = findViewById(R.id.repeatChips);
        addPhotoButton = findViewById(R.id.addPhotoButton);
        addVoiceButton = findViewById(R.id.addVoiceButton);
        voiceTimer = findViewById(R.id.voiceTimer);
        attachmentsList = findViewById(R.id.attachmentsList);
        attachmentsEmpty = findViewById(R.id.attachmentsEmpty);
        notificationStatus = findViewById(R.id.notificationStatus);
        notificationDetail = findViewById(R.id.notificationDetail);
        deleteButton = findViewById(R.id.deleteEventButton);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        View profile = findViewById(R.id.profileButton);
        if (profile != null) {
            profile.setVisibility(View.GONE);
        }

        String id = getIntent().getStringExtra(EXTRA_EVENT_ID);
        if (!TextUtils.isEmpty(id)) {
            for (Event event : Store.loadEvents(this)) {
                if (event.id.equals(id)) {
                    original = event;
                    break;
                }
            }
        }

        if (original == null) {
            String extraDate = getIntent().getStringExtra(EXTRA_DATE);
            eventDate = TextUtils.isEmpty(extraDate) ? Dates.today() : extraDate;
            title.setText(R.string.event_editor_new);
        } else {
            eventDate = original.date;
            eventTime = original.time;
            title.setText(R.string.event_editor_edit);
            titleInput.setText(original.title);
            titleInput.setSelection(titleInput.getText().length());
            notesInput.setText(original.notes);
            reminderOffset = deriveReminderOffset(original);
            repeatValue = Event.safeRepeat(original.repeat);
            rule = original.rule == null ? new NotificationRule() : original.rule.copy();
            if (original.attachments != null) {
                attachments.addAll(original.attachments);
            }
            deleteButton.setVisibility(View.VISIBLE);
        }
        subtitle.setText(R.string.event_editor_title);

        buildReminderChips();
        buildRepeatChips();
        bindListeners();
        updateDateUi();
        updateTimeUi();
        updateReminderUi();
        updateAttachmentsUi();
        updateNotificationUi();
    }

    private void bindListeners() {
        findViewById(R.id.eventDateRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(null);
            }
        });
        findViewById(R.id.eventTimeRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime(null);
            }
        });
        clearTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                eventTime = "";
                updateTimeUi();
                updateReminderUi();
                updateNotificationUi();
            }
        });
        addPhotoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPhoto();
            }
        });
        addVoiceButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (recording) {
                    stopRecording(false);
                    return;
                }
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                            REQ_AUDIO_PERMISSION);
                    return;
                }
                beginRecording();
            }
        });
        findViewById(R.id.addFileButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFile();
            }
        });
        findViewById(R.id.editRuleButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRuleEditor();
            }
        });
        findViewById(R.id.saveEventButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptSave();
            }
        });
        deleteButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });
    }

    private void buildReminderChips() {
        reminderChips.removeAllViews();
        reminderChipViews.clear();
        for (int i = 0; i < reminderOffsets.length; i++) {
            final int offset = reminderOffsets[i];
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            params.rightMargin = dp(6);
            chip.setLayoutParams(params);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), 0, dp(12), 0);
            chip.setText(reminderLabels[i]);
            chip.setTextSize(12f);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectReminder(offset);
                }
            });
            reminderChipViews.add(chip);
            reminderChips.addView(chip);
        }
    }

    private void selectReminder(final int offset) {
        if (offset >= 0 && TextUtils.isEmpty(eventTime)) {
            Toast.makeText(this, R.string.event_editor_reminder_needs_time,
                    Toast.LENGTH_SHORT).show();
            pickTime(new Runnable() {
                @Override
                public void run() {
                    reminderOffset = offset;
                    updateReminderUi();
                }
            });
            return;
        }
        reminderOffset = offset;
        updateReminderUi();
    }

    private void updateReminderUi() {
        for (int i = 0; i < reminderChipViews.size(); i++) {
            TextView chip = reminderChipViews.get(i);
            boolean selected = reminderOffsets[i] == reminderOffset;
            chip.setBackgroundResource(selected
                    ? R.drawable.chip_selected
                    : R.drawable.chip_unselected);
            chip.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
            chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }

        if (TextUtils.isEmpty(eventTime)) {
            reminderHint.setText(R.string.event_editor_reminder_needs_time);
            return;
        }
        if (reminderOffset < 0) {
            reminderHint.setText(R.string.event_reminder_off);
            return;
        }
        long start = startMillis();
        long target = reminderRing(start);
        String when = Dates.dateTime(target);
        if (target <= System.currentTimeMillis()) {
            reminderHint.setText(getString(R.string.event_reminder_passed, when));
        } else {
            reminderHint.setText(getString(R.string.event_reminder_at, when));
        }
    }

    private void buildRepeatChips() {
        repeatChips.removeAllViews();
        repeatChipViews.clear();
        for (int i = 0; i < repeatValues.length; i++) {
            final String value = repeatValues[i];
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            params.rightMargin = dp(6);
            chip.setLayoutParams(params);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), 0, dp(12), 0);
            chip.setText(repeatLabels[i]);
            chip.setTextSize(12f);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    repeatValue = value;
                    updateRepeatUi();
                }
            });
            repeatChipViews.add(chip);
            repeatChips.addView(chip);
        }
        updateRepeatUi();
    }

    private void updateRepeatUi() {
        for (int i = 0; i < repeatChipViews.size(); i++) {
            TextView chip = repeatChipViews.get(i);
            boolean selected = repeatValues[i].equals(repeatValue);
            chip.setBackgroundResource(selected
                    ? R.drawable.chip_selected
                    : R.drawable.chip_unselected);
            chip.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
            chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        if (Task.REPEAT_NONE.equals(repeatValue)) {
            repeatHint.setText(R.string.event_repeat_none);
            return;
        }
        Event shape = draft();
        String next = shape.occurrenceOnOrAfter(Dates.today());
        repeatHint.setText(getString(R.string.event_repeat_next, shape.repeatLabel(),
                Dates.medium(next.isEmpty() ? eventDate : next)));
        updateReminderUi();
    }

    /** A throwaway event carrying the editor's current values, used to derive repeats. */
    private Event draft() {
        Event event = new Event("draft", "", eventDate, eventTime);
        event.repeat = repeatValue;
        return event;
    }

    /**
     * When the reminder will actually ring. A repeating event steps over the occurrences
     * that have already gone by instead of reporting the first one as late.
     */
    private long reminderRing(long start) {
        long target = start - reminderOffset * 60000L;
        if (target > System.currentTimeMillis() || Task.REPEAT_NONE.equals(repeatValue)) {
            return target;
        }
        Event shape = draft();
        shape.reminderAt = target;
        return shape.nextReminderAt();
    }

    private void updateDateUi() {
        dateValue.setText(Dates.medium(eventDate));
        updateRepeatUi();
    }

    private void updateTimeUi() {
        boolean hasTime = !TextUtils.isEmpty(eventTime);
        timeValue.setText(hasTime ? eventTime : getString(R.string.event_editor_no_time));
        timeValue.setTextColor(getColor(hasTime ? R.color.primary : R.color.text_tertiary));
        clearTime.setVisibility(hasTime ? View.VISIBLE : View.INVISIBLE);
    }

    private void updateNotificationUi() {
        if (rule == null) {
            rule = new NotificationRule();
        }
        if (rule.enabled) {
            notificationStatus.setText(getString(R.string.event_alerts_on, rule.typesLabel()));
            StringBuilder detail = new StringBuilder(rule.summary());
            long next = rule.nextTrigger(eventDate, System.currentTimeMillis());
            if (next > 0) {
                detail.append('\n').append(getString(R.string.event_alerts_next,
                        Dates.dateTime(next)));
            } else {
                detail.append('\n').append(getString(R.string.event_alerts_no_upcoming));
            }
            notificationDetail.setText(detail.toString());
        } else {
            notificationStatus.setText(R.string.common_off);
            notificationDetail.setText(R.string.event_alerts_off_detail);
        }
    }

    private void openRuleEditor() {
        if (recording) {
            stopRecording(false);
        }
        stopPlayback();
        Intent intent = new Intent(this, AlertRuleActivity.class);
        String title = titleInput.getText().toString().trim();
        intent.putExtra(AlertRuleActivity.EXTRA_EVENT_TITLE,
                title.isEmpty() ? "Event" : title);
        intent.putExtra(AlertRuleActivity.EXTRA_EVENT_DATE, eventDate);
        intent.putExtra(AlertRuleActivity.EXTRA_EVENT_TIME, eventTime);
        intent.putExtra(AlertRuleActivity.EXTRA_RULE_JSON, rule.toJson().toString());
        intent.putExtra(AlertRuleActivity.EXTRA_RETURN_ONLY, true);
        startActivityForResult(intent, REQ_RULE);
    }

    private void updateAttachmentsUi() {
        attachmentsList.removeAllViews();
        attachmentsEmpty.setVisibility(attachments.isEmpty() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < attachments.size(); i++) {
            attachmentsList.addView(attachmentRow(attachments.get(i)));
        }
        addVoiceButton.setText(recording ? "Stop" : "+ Voice");
        voiceTimer.setVisibility(recording ? View.VISIBLE : View.GONE);
    }

    private View attachmentRow(final Attachment attachment) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.input_bg_v2);
        row.setPadding(dp(8), dp(7), dp(6), dp(7));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(5);
        row.setLayoutParams(rowParams);

        if (attachment.isImage()) {
            ImageView thumb = new ImageView(this);
            LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(dp(44), dp(44));
            thumb.setLayoutParams(thumbParams);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackgroundResource(R.drawable.row_card_bg);
            Bitmap bitmap = decodeSampled(attachment.path, 160);
            if (bitmap != null) {
                thumb.setImageBitmap(bitmap);
            }
            row.addView(thumb);
        } else {
            ImageView icon = new ImageView(this);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(36), dp(36));
            icon.setLayoutParams(iconParams);
            icon.setBackgroundResource(R.drawable.profile_bg);
            icon.setPadding(dp(9), dp(9), dp(9), dp(9));
            icon.setImageResource(attachment.isAudio()
                    ? R.drawable.ic_attachment_voice
                    : R.drawable.ic_attachment_file);
            icon.setColorFilter(getColor(R.color.primary));
            row.addView(icon);
        }

        LinearLayout textWrap = new LinearLayout(this);
        textWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        wrapParams.leftMargin = dp(9);
        wrapParams.rightMargin = dp(4);
        textWrap.setLayoutParams(wrapParams);

        TextView name = new TextView(this);
        name.setText(attachment.name == null || attachment.name.isEmpty()
                ? Attachments.typeLabel(attachment) : attachment.name);
        name.setTextColor(getColor(R.color.text));
        name.setTextSize(12f);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        textWrap.addView(name);

        TextView meta = new TextView(this);
        meta.setText(attachmentMeta(attachment));
        meta.setTextColor(getColor(R.color.text_secondary));
        meta.setTextSize(11f);
        meta.setPadding(0, dp(1), 0, 0);
        textWrap.addView(meta);
        row.addView(textWrap);

        if (attachment.isAudio()) {
            final TextView play = new TextView(this);
            play.setText(playingPath.equals(attachment.path) ? "Stop" : "Play");
            play.setTextColor(getColor(R.color.primary));
            play.setTextSize(11f);
            play.setTypeface(null, Typeface.BOLD);
            play.setGravity(Gravity.CENTER);
            play.setPadding(dp(8), 0, dp(8), 0);
            play.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(44)));
            play.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    togglePlayback(attachment.path, play);
                }
            });
            row.addView(play);
            if (playingPath.equals(attachment.path)) {
                playingButton = play;
            }
        }

        TextView remove = new TextView(this);
        remove.setText("×");
        remove.setContentDescription(getString(R.string.delete));
        remove.setTextColor(getColor(R.color.text_tertiary));
        remove.setTextSize(19f);
        remove.setGravity(Gravity.CENTER);
        remove.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(44)));
        remove.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeAttachment(attachment);
            }
        });
        row.addView(remove);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (attachment.isAudio()) {
                    togglePlayback(attachment.path, null);
                } else {
                    Attachments.open(EventEditorActivity.this, attachment);
                }
            }
        });
        return row;
    }

    private String attachmentMeta(Attachment attachment) {
        String label = Attachments.typeLabel(attachment);
        if (attachment.isAudio()) {
            String duration = voiceDurationLabel(attachment.path);
            return duration.isEmpty() ? "Voice note" : "Voice note · " + duration;
        }
        String size = Attachments.sizeLabel(attachment.size > 0
                ? attachment.size : new File(attachment.path).length());
        return size.isEmpty() ? label : label + " · " + size;
    }

    private void removeAttachment(Attachment attachment) {
        if (playingPath.equals(attachment.path)) {
            stopPlayback();
        }
        attachments.remove(attachment);
        if (newFiles.contains(attachment.path)) {
            newFiles.remove(attachment.path);
            Store.deleteAttachment(attachment.path);
        } else if (!TextUtils.isEmpty(attachment.path)) {
            removedFiles.add(attachment.path);
        }
        updateAttachmentsUi();
    }

    private void pickPhoto() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQ_IMAGE);
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_RULE) {
            if (resultCode == RESULT_OK && data != null) {
                String json = data.getStringExtra(AlertRuleActivity.RESULT_RULE_JSON);
                if (!TextUtils.isEmpty(json)) {
                    try {
                        rule = NotificationRule.fromJson(new JSONObject(json));
                    } catch (Exception failure) {
                        Warn.log("EventEditorActivity.onActivityResult", failure);
                    }
                }
            }
            updateNotificationUi();
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode == REQ_IMAGE) {
            String path = copyToAttachment(data.getData(), MAX_IMAGE_BYTES, "img",
                    R.string.event_editor_image_too_big);
            if (path != null) {
                Attachment attachment = new Attachment(Store.newId(), Attachment.IMAGE, path,
                        "Photo " + (countType(Attachment.IMAGE) + 1), "image/jpeg",
                        new File(path).length());
                attachments.add(attachment);
                newFiles.add(path);
                updateAttachmentsUi();
            }
        } else if (requestCode == REQ_FILE) {
            String path = copyToAttachment(data.getData(), MAX_FILE_BYTES, "file", 0);
            if (path != null) {
                String mime = getContentResolver().getType(data.getData());
                String displayName = queryDisplayName(data.getData());
                if (mime == null || mime.isEmpty()) {
                    mime = mimeFromName(displayName);
                }
                Attachment attachment = new Attachment(Store.newId(),
                        Attachment.typeForMime(mime), path,
                        displayName == null || displayName.isEmpty() ? "File" : displayName,
                        mime, new File(path).length());
                attachments.add(attachment);
                newFiles.add(path);
                updateAttachmentsUi();
            }
        }
    }

    private int countType(String type) {
        int count = 0;
        for (Attachment attachment : attachments) {
            if (type.equals(attachment.type)) {
                count++;
            }
        }
        return count;
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (Exception failure) {
            Warn.log("EventEditorActivity.queryDisplayName", failure);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return null;
    }

    private String mimeFromName(String name) {
        if (name == null) {
            return "application/octet-stream";
        }
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String extension = name.substring(dot + 1).toLowerCase(Locale.ENGLISH);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
            if (mime != null) {
                return mime;
            }
        }
        return "application/octet-stream";
    }

    private String copyToAttachment(Uri uri, long maxBytes, String prefix, int tooBigMessage) {
        String displayName = queryDisplayName(uri);
        String mime = getContentResolver().getType(uri);
        String extension = extensionFor(displayName, mime);
        File out = new File(Store.attachmentsDir(this),
                prefix + "_" + UUID.randomUUID().toString() + "." + extension);
        InputStream input = null;
        FileOutputStream output = null;
        try {
            input = getContentResolver().openInputStream(uri);
            if (input == null) {
                throw new Exception("no stream");
            }
            output = new FileOutputStream(out);
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new TooBigException();
                }
                output.write(buffer, 0, read);
            }
            output.close();
            output = null;
            input.close();
            input = null;
            if (out.length() == 0) {
                throw new Exception("empty");
            }
            return out.getAbsolutePath();
        } catch (TooBigException e) {
            if (tooBigMessage != 0) {
                Toast.makeText(this, tooBigMessage, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.event_file_too_big, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, tooBigMessage != 0
                    ? getString(R.string.event_editor_image_failed)
                    : getString(R.string.event_file_add_failed), Toast.LENGTH_SHORT).show();
        } finally {
            try {
                if (output != null) {
                    output.close();
                }
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.copyToAttachment", failure);
            }
            try {
                if (input != null) {
                    input.close();
                }
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.copyToAttachment", failure);
            }
        }
        Store.deleteAttachment(out.getAbsolutePath());
        return null;
    }

    private String extensionFor(String displayName, String mime) {
        if (displayName != null) {
            int dot = displayName.lastIndexOf('.');
            if (dot >= 0 && dot < displayName.length() - 1) {
                String candidate = displayName.substring(dot + 1).toLowerCase(Locale.ENGLISH);
                if (candidate.length() <= 8 && candidate.matches("[a-z0-9]+")) {
                    return candidate;
                }
            }
        }
        if (mime != null) {
            String fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (!TextUtils.isEmpty(fromMime) && fromMime.length() <= 8) {
                return fromMime;
            }
        }
        return "bin";
    }

    private void beginRecording() {
        if (recording) {
            return;
        }
        stopPlayback();
        File out = new File(Store.attachmentsDir(this),
                "voice_" + UUID.randomUUID().toString() + ".m4a");
        recordFile = out;
        recorder = new MediaRecorder();
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(64000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(out.getAbsolutePath());
            recorder.prepare();
            recorder.start();
        } catch (Exception e) {
            try {
                recorder.release();
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.beginRecording", failure);
            }
            recorder = null;
            Store.deleteAttachment(out.getAbsolutePath());
            Toast.makeText(this, R.string.event_record_start_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        recording = true;
        recordStart = System.currentTimeMillis();
        updateAttachmentsUi();
        handler.post(timerTick);
    }

    private void stopRecording(boolean autoStopped) {
        if (!recording) {
            return;
        }
        recording = false;
        handler.removeCallbacks(timerTick);
        boolean stoppedOk = true;
        try {
            if (recorder != null) {
                try {
                    recorder.stop();
                } catch (RuntimeException e) {
                    stoppedOk = false;
                }
            }
        } finally {
            if (recorder != null) {
                try {
                    recorder.release();
                } catch (Exception failure) {
                    Warn.log("EventEditorActivity.stopRecording", failure);
                }
            }
            recorder = null;
        }
        if (recordFile != null) {
            if (stoppedOk && recordFile.length() > 0) {
                String path = recordFile.getAbsolutePath();
                Attachment attachment = new Attachment(Store.newId(), Attachment.AUDIO, path,
                        "Voice note " + (countType(Attachment.AUDIO) + 1), "audio/mp4",
                        recordFile.length());
                attachments.add(attachment);
                newFiles.add(path);
            } else {
                Store.deleteAttachment(recordFile.getAbsolutePath());
            }
            recordFile = null;
        }
        updateAttachmentsUi();
        if (autoStopped) {
            Toast.makeText(this, R.string.event_editor_voice_limit, Toast.LENGTH_SHORT).show();
        }
    }

    private void togglePlayback(String path, TextView button) {
        if (playingPath.equals(path) && player != null) {
            stopPlayback();
            updateAttachmentsUi();
            return;
        }
        stopPlayback();
        if (TextUtils.isEmpty(path)) {
            return;
        }
        try {
            player = new MediaPlayer();
            player.setDataSource(path);
            player.prepare();
            player.start();
            playingPath = path;
            playingButton = button;
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    stopPlayback();
                    updateAttachmentsUi();
                }
            });
            updateAttachmentsUi();
        } catch (Exception e) {
            stopPlayback();
            Toast.makeText(this, R.string.event_voice_play_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void stopPlayback() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.stopPlayback", failure);
            }
            try {
                player.release();
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.stopPlayback", failure);
            }
            player = null;
        }
        playingPath = "";
        playingButton = null;
    }

    private void pickDate(final Runnable after) {
        Calendar current = Dates.calendar(eventDate);
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, dayOfMonth, 12, 0, 0);
                chosen.set(Calendar.MILLISECOND, 0);
                eventDate = Dates.key(chosen.getTime());
                updateDateUi();
                updateReminderUi();
                updateNotificationUi();
                if (after != null) {
                    after.run();
                }
            }
        }, current.get(Calendar.YEAR), current.get(Calendar.MONTH),
                current.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickTime(final Runnable after) {
        Calendar current = Calendar.getInstance();
        if (!TextUtils.isEmpty(eventTime)) {
            try {
                current.setTime(new SimpleDateFormat("h:mm a", Locale.ENGLISH)
                        .parse(eventTime));
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.pickTime", failure);
            }
        }
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                Calendar chosen = Calendar.getInstance();
                chosen.set(Calendar.HOUR_OF_DAY, hourOfDay);
                chosen.set(Calendar.MINUTE, minute);
                chosen.set(Calendar.SECOND, 0);
                eventTime = new SimpleDateFormat("h:mm a", Locale.ENGLISH)
                        .format(chosen.getTime());
                updateTimeUi();
                updateReminderUi();
                updateNotificationUi();
                if (after != null) {
                    after.run();
                }
            }
        }, current.get(Calendar.HOUR_OF_DAY), current.get(Calendar.MINUTE), false).show();
    }

    private long startMillis() {
        try {
            return new SimpleDateFormat("yyyy-MM-dd h:mm a", Locale.ENGLISH)
                    .parse(eventDate + " " + eventTime).getTime();
        } catch (Exception e) {
            return Dates.calendar(eventDate).getTimeInMillis();
        }
    }

    private int deriveReminderOffset(Event event) {
        if (event.reminderAt <= 0 || TextUtils.isEmpty(event.time)) {
            return -1;
        }
        long start = startMillisFor(event.date, event.time);
        if (start <= 0) {
            return -1;
        }
        long diffMinutes = Math.round((start - event.reminderAt) / 60000.0);
        for (int offset : reminderOffsets) {
            if (offset >= 0 && Math.abs(diffMinutes - offset) <= 1) {
                return offset;
            }
        }
        return -1;
    }

    private long startMillisFor(String date, String time) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd h:mm a", Locale.ENGLISH)
                    .parse(date + " " + time).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    private void attemptSave() {
        String title = titleInput.getText().toString().trim();
        if (TextUtils.isEmpty(title)) {
            titleInput.setError(getString(R.string.event_editor_no_title));
            titleInput.requestFocus();
            return;
        }
        if (recording) {
            stopRecording(false);
        }
        stopPlayback();

        pendingReminderAt = 0;
        pendingReminderPast = false;
        if (reminderOffset >= 0 && !TextUtils.isEmpty(eventTime)) {
            long target = startMillis() - reminderOffset * 60000L;
            // A repeating event stores its first ring; scheduling is what steps it forward.
            if (target > System.currentTimeMillis() || !Task.REPEAT_NONE.equals(repeatValue)) {
                pendingReminderAt = target;
            } else {
                pendingReminderPast = true;
            }
        }

        boolean alertNeedsPermission = rule.enabled && rule.hasType();
        boolean needsPermission = pendingReminderAt > 0 || alertNeedsPermission;
        if (needsPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATION_PERMISSION);
            return;
        }
        commitSave();
    }

    private void commitSave() {
        String title = titleInput.getText().toString().trim();
        String id = original == null ? Store.newId() : original.id;
        Event event = new Event(id, title, eventDate, eventTime, "", "", pendingReminderAt);
        event.notes = notesInput.getText().toString().trim();
        event.repeat = Event.safeRepeat(repeatValue);
        event.attachments = new ArrayList<>(attachments);
        event.rule = rule;
        event.syncLegacyPaths();

        ArrayList<Event> events = Store.loadEvents(this);
        int index = -1;
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).id.equals(id)) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            events.set(index, event);
        } else {
            events.add(0, event);
        }
        Store.saveEvents(this, events);

        if (original != null) {
            Reminders.cancel(this, original);
            Reminders.cancelRule(this, original);
            Reminders.clearEventNotifications(this, original.id);
        }
        for (String path : removedFiles) {
            Store.deleteAttachment(path);
        }
        removedFiles.clear();
        newFiles.clear();

        if (pendingReminderAt > 0) {
            Reminders.ensureChannels(this);
            Reminders.schedule(this, event);
        }
        if (rule.enabled && rule.hasType()) {
            Reminders.ensureChannels(this);
            Reminders.scheduleRule(this, event);
        }

        saved = true;
        Toast.makeText(this, pendingReminderPast
                        ? R.string.event_editor_saved_past_reminder
                        : R.string.event_editor_saved,
                Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        if (original == null) {
            finish();
            return;
        }
        Dialogs.confirm(this, getString(R.string.delete_event), original.title,
                getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        if (recording) {
                            stopRecording(false);
                        }
                        stopPlayback();
                        Reminders.cancel(EventEditorActivity.this, original);
                        Reminders.cancelRule(EventEditorActivity.this, original);
                        Reminders.clearEventNotifications(EventEditorActivity.this, original.id);
                        for (Attachment attachment : attachments) {
                            Store.deleteAttachment(attachment.path);
                        }
                        for (String path : newFiles) {
                            Store.deleteAttachment(path);
                        }
                        ArrayList<Event> events = Store.loadEvents(EventEditorActivity.this);
                        for (int i = events.size() - 1; i >= 0; i--) {
                            if (events.get(i).id.equals(original.id)) {
                                events.remove(i);
                            }
                        }
                        Store.saveEvents(EventEditorActivity.this, events);
                        saved = true;
                        newFiles.clear();
                        finish();
                    }
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO_PERMISSION) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                beginRecording();
            } else {
                Toast.makeText(this, R.string.event_editor_audio_permission,
                        Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_NOTIFICATION_PERMISSION) {
            if (grantResults.length == 0
                    || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.event_editor_notification_permission,
                        Toast.LENGTH_SHORT).show();
            }
            commitSave();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (recording) {
            stopRecording(false);
        }
        stopPlayback();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(timerTick);
        if (recording) {
            stopRecording(false);
        }
        stopPlayback();
        if (!saved) {
            for (String path : newFiles) {
                Store.deleteAttachment(path);
            }
        }
    }

    private String voiceDurationLabel(String path) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(path);
            String value = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (!TextUtils.isEmpty(value)) {
                return formatDuration(Long.parseLong(value));
            }
        } catch (Exception failure) {
            Warn.log("EventEditorActivity.voiceDurationLabel", failure);
        } finally {
            try {
                retriever.release();
            } catch (Exception failure) {
                Warn.log("EventEditorActivity.voiceDurationLabel", failure);
            }
        }
        return "";
    }

    private String formatDuration(long milliseconds) {
        long totalSeconds = Math.max(0, milliseconds / 1000);
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format(Locale.ENGLISH, "%d:%02d", minutes, seconds);
    }

    private Bitmap decodeSampled(String path, int maxDimension) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        while (bounds.outWidth / sample > maxDimension
                || bounds.outHeight / sample > maxDimension) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(path, options);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class TooBigException extends Exception {
    }
}
