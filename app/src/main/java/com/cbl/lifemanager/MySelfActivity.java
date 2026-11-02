package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;

/** My Self - personal details plus the udhaar-deen (khata) ledger. */
public class MySelfActivity extends Activity {
    public static final String EXTRA_VIEW = "extra_view";
    public static final String EXTRA_FIELD = "extra_field";
    public static final String VIEW_DETAILS_NAME = "details";
    public static final String VIEW_KHATA_NAME = "khata";

    private static final int VIEW_HUB = 0;
    private static final int VIEW_DETAILS = 1;
    private static final int VIEW_KHATA = 2;

    private static final String[] BLOOD_GROUPS = {
            "A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-"
    };

    /** Shared with the global search so the two never drift apart. */
    static final String[] FIELD_KEYS = {
            "name", "dob", "bloodGroup", "phone", "email", "address", "profession",
            "education", "allergies", "medicines", "doctorName", "doctorPhone",
            "emergencyName", "emergencyPhone"
    };

    private TextView myselfName;
    private TextView myselfSub;
    private TextView myselfMoney;
    private TextView segOverview;
    private TextView segDetails;
    private TextView segKhata;
    private TextView focusLink;
    private TextView meterCount;
    private View meterTrack;
    private View meterFill;
    private ScrollView selfScroll;
    private EditText selfSearch;
    private TextView selfSearchEmpty;
    private View focusRow;
    private View addDetail;
    private View meterCard;
    private MyProfile lastProfile;
    private String tileFilter = "";
    private LinearLayout panelHub;
    private LinearLayout panelDetails;
    private LinearLayout panelKhata;
    private LinearLayout detailsForm;
    private LinearLayout detailTiles;
    private LinearLayout khataPeople;
    private TextView khataReceiveTotal;
    private TextView khataGiveTotal;
    private TextView khataEmpty;

    /** Profile fields shown as tiles on the overview. Short labels: the column is ~72dp. */
    private static final String[] TILE_KEYS = {
            "name", "dob", "bloodGroup", "phone", "email", "address",
            "profession", "education", "allergies", "medicines",
            "doctorName", "doctorPhone", "emergencyName", "emergencyPhone"
    };
    private static final int[] TILE_LABELS = {
            R.string.myself_tile_name, R.string.myself_tile_dob,
            R.string.myself_tile_blood, R.string.myself_tile_phone,
            R.string.myself_tile_email, R.string.myself_tile_address,
            R.string.myself_tile_profession, R.string.myself_tile_education,
            R.string.myself_tile_allergies, R.string.myself_tile_medicines,
            R.string.myself_tile_doctor, R.string.myself_tile_doctor_phone,
            R.string.myself_tile_emergency, R.string.myself_tile_emergency_phone
    };
    private static final int[] TILE_ICONS = {
            R.drawable.ic_profile, R.drawable.ic_events,
            R.drawable.ic_cat_heart, R.drawable.ic_cat_mobile,
            R.drawable.ic_notes, R.drawable.ic_cat_place,
            R.drawable.ic_cat_business, R.drawable.ic_cat_book,
            R.drawable.ic_notification, R.drawable.ic_attachment_file,
            R.drawable.ic_cat_star, R.drawable.ic_cat_mobile,
            R.drawable.ic_cat_home, R.drawable.ic_profile
    };

    private final LinkedHashMap<String, EditText> textFields =
            new LinkedHashMap<String, EditText>();
    private TextView pickerDob;
    private TextView pickerBlood;
    private String dobValue = "";
    private String bloodValue = "";
    private float meterFraction;
    private int meterApplied = -1;

    private int view = VIEW_HUB;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_self);

        myselfName = findViewById(R.id.myselfName);
        myselfSub = findViewById(R.id.myselfSub);
        myselfMoney = findViewById(R.id.myselfMoney);
        segOverview = findViewById(R.id.segOverview);
        segDetails = findViewById(R.id.segDetails);
        segKhata = findViewById(R.id.segKhata);
        focusLink = findViewById(R.id.focusLink);
        meterCount = findViewById(R.id.meterCount);
        meterTrack = findViewById(R.id.meterTrack);
        meterFill = findViewById(R.id.meterFill);
        selfScroll = findViewById(R.id.selfScroll);
        selfSearch = findViewById(R.id.selfSearch);
        selfSearchEmpty = findViewById(R.id.selfSearchEmpty);
        focusRow = findViewById(R.id.focusRow);
        addDetail = findViewById(R.id.addDetail);
        meterCard = findViewById(R.id.meterCard);
        panelHub = findViewById(R.id.panelHub);
        panelDetails = findViewById(R.id.panelDetails);
        panelKhata = findViewById(R.id.panelKhata);
        detailsForm = findViewById(R.id.detailsForm);
        detailTiles = findViewById(R.id.detailTiles);
        khataPeople = findViewById(R.id.khataPeople);
        khataReceiveTotal = findViewById(R.id.khataReceiveTotal);
        khataGiveTotal = findViewById(R.id.khataGiveTotal);
        khataEmpty = findViewById(R.id.khataEmpty);

        meterTrack.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                applyMeterWidth(right - left);
            }
        });

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.myself_title);
        subtitle.setText(R.string.myself_subtitle);

        Nav.setup(this, Nav.TAB_SELF);
        Nav.setupProfile(this);
        Nav.showSearch(this);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (view == VIEW_HUB) {
                    finish();
                } else {
                    show(VIEW_HUB);
                }
            }
        });

        buildForm();

        findViewById(R.id.segOverview).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_HUB);
            }
        });
        findViewById(R.id.segDetails).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_DETAILS);
            }
        });
        findViewById(R.id.segKhata).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_KHATA);
            }
        });
        focusRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_DETAILS);
            }
        });
        addDetail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_DETAILS);
            }
        });
        selfSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                tileFilter = s.toString().trim().toLowerCase(Locale.ENGLISH);
                applyFilter();
            }
        });
        findViewById(R.id.saveDetails).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveDetails();
            }
        });
        findViewById(R.id.khataAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showKhataDialog(null, null);
            }
        });
        findViewById(R.id.khataStatementRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MySelfActivity.this, KhataStatementActivity.class));
            }
        });
        findViewById(R.id.documentsRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MySelfActivity.this, DocumentsActivity.class));
            }
        });

        String wanted = getIntent().getStringExtra(EXTRA_VIEW);
        show(VIEW_DETAILS_NAME.equals(wanted) ? VIEW_DETAILS
                : VIEW_KHATA_NAME.equals(wanted) ? VIEW_KHATA : VIEW_HUB);
        String field = getIntent().getStringExtra(EXTRA_FIELD);
        if (field != null) {
            openDetail(field);
        }
        KhataDue.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refreshBadges(this);
        fillForm();
        buildKhata();
        refreshHeader();
    }

    private void show(int target) {
        view = target;
        panelHub.setVisibility(target == VIEW_HUB ? View.VISIBLE : View.GONE);
        panelDetails.setVisibility(target == VIEW_DETAILS ? View.VISIBLE : View.GONE);
        panelKhata.setVisibility(target == VIEW_KHATA ? View.VISIBLE : View.GONE);
        styleSegment(segOverview, target == VIEW_HUB);
        styleSegment(segDetails, target == VIEW_DETAILS);
        styleSegment(segKhata, target == VIEW_KHATA);
        selfScroll.scrollTo(0, 0);
        if (target == VIEW_DETAILS) {
            fillForm();
        }
        if (target == VIEW_KHATA) {
            buildKhata();
        }
        refreshHeader();
    }

    private void styleSegment(TextView segment, boolean on) {
        segment.setBackgroundResource(on ? R.drawable.segment_on : 0);
        segment.setTextColor(getColor(on ? R.color.on_primary : R.color.text_secondary));
    }

    private void refreshHeader() {
        MyProfile profile = Store.loadMyProfile(this);
        String name = TextUtils.isEmpty(profile.name) ? Store.getProfileName(this)
                : profile.name;
        myselfName.setText(name);

        ArrayList<String> parts = new ArrayList<>();
        int age = ageFrom(dobValueOf(profile));
        if (age > 0) {
            parts.add(getString(R.string.myself_summary_age, String.valueOf(age)));
        }
        if (!TextUtils.isEmpty(profile.bloodGroup)) {
            parts.add(profile.bloodGroup);
        }
        if (!TextUtils.isEmpty(profile.profession)) {
            parts.add(profile.profession);
        }
        if (!TextUtils.isEmpty(profile.phone)) {
            parts.add(profile.phone);
        }
        myselfSub.setText(parts.isEmpty() ? getString(R.string.myself_summary_empty)
                : TextUtils.join("  ·  ", parts));

        KhataTotals totals = khataTotals();
        if (totals.receive == 0 && totals.give == 0) {
            myselfMoney.setVisibility(View.GONE);
        } else {
            myselfMoney.setVisibility(View.VISIBLE);
            myselfMoney.setText(getString(R.string.khata_receive) + " "
                    + money(totals.receive) + "  ·  "
                    + getString(R.string.khata_give) + " " + money(totals.give));
        }

        int filled = 0;
        for (String key : FIELD_KEYS) {
            if (!valueOf(profile, key).trim().isEmpty()) {
                filled++;
            }
        }
        lastProfile = profile;
        buildTiles();
        updateMeter(filled, FIELD_KEYS.length);
        focusLink.setText(filled == FIELD_KEYS.length
                ? getString(R.string.myself_focus_done)
                : getString(R.string.myself_focus_link));
    }

    /** Tiles on the overview, four to a row, each one a shortcut into that field. */
    private void buildTiles() {
        detailTiles.removeAllViews();
        if (lastProfile == null) {
            return;
        }
        int shown = 0;
        int inRow = 0;
        LinearLayout row = null;
        for (int i = 0; i < TILE_KEYS.length; i++) {
            String value = valueOf(lastProfile, TILE_KEYS[i]).trim();
            if (!tileFilter.isEmpty()
                    && !value.toLowerCase(Locale.ENGLISH).contains(tileFilter)
                    && !getString(TILE_LABELS[i]).toLowerCase(Locale.ENGLISH)
                            .contains(tileFilter)) {
                continue;
            }
            if (inRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                detailTiles.addView(row);
            }
            row.addView(buildTile(TILE_KEYS[i], TILE_LABELS[i], TILE_ICONS[i], lastProfile));
            shown++;
            inRow = (inRow + 1) % 4;
        }
        // Keep the last row's columns the same width as the rows above it.
        if (row != null && inRow != 0) {
            for (int i = inRow; i < 4; i++) {
                View filler = new View(this);
                filler.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(filler);
            }
        }
        boolean nothing = shown == 0 && !tileFilter.isEmpty();
        selfSearchEmpty.setVisibility(nothing ? View.VISIBLE : View.GONE);
        if (nothing) {
            selfSearchEmpty.setText(getString(R.string.myself_search_empty,
                    selfSearch.getText().toString().trim()));
        }
    }

    /** Searching hides the overview furniture and leaves only the matching tiles. */
    private void applyFilter() {
        boolean searching = !tileFilter.isEmpty();
        int visibility = searching ? View.GONE : View.VISIBLE;
        focusRow.setVisibility(visibility);
        addDetail.setVisibility(visibility);
        meterCard.setVisibility(visibility);
        buildTiles();
    }

    private View buildTile(final String key, int labelRes, int iconRes, MyProfile profile) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cell.setPadding(0, dp(4), 0, dp(10));
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDetail(key);
            }
        });

        ImageView icon = new ImageView(this);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        icon.setBackgroundResource(R.drawable.tile_circle);
        icon.setPadding(dp(15), dp(15), dp(15), dp(15));
        icon.setImageResource(iconRes);
        icon.setColorFilter(getColor(R.color.primary));
        cell.addView(icon);

        TextView label = new TextView(this);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(6);
        label.setLayoutParams(labelParams);
        label.setGravity(Gravity.CENTER);
        label.setText(labelRes);
        label.setTextColor(getColor(R.color.text));
        label.setTextSize(11.5f);
        cell.addView(label);

        String value = valueOf(profile, key).trim();
        TextView valueView = new TextView(this);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        valueParams.topMargin = dp(1);
        valueView.setLayoutParams(valueParams);
        valueView.setGravity(Gravity.CENTER);
        valueView.setMaxLines(1);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        valueView.setText(value.isEmpty() ? getString(R.string.myself_not_set) : value);
        valueView.setTextColor(getColor(value.isEmpty()
                ? R.color.text_tertiary : R.color.primary));
        valueView.setTextSize(10.5f);
        cell.addView(valueView);
        return cell;
    }

    private void openDetail(String key) {
        show(VIEW_DETAILS);
        EditText field = textFields.get(key);
        if (field != null) {
            field.requestFocus();
        }
    }

    private void updateMeter(int filled, int total) {
        meterCount.setText(getString(R.string.myself_meter_count, filled, total));
        meterFraction = total == 0 ? 0f : (float) filled / total;
        applyMeterWidth(meterTrack.getWidth());
    }

    /** Runs on every layout of the track, so the bar is right on the first frame. */
    private void applyMeterWidth(int trackWidth) {
        if (trackWidth <= 0) {
            return;
        }
        int width = meterFraction <= 0 ? 0
                : Math.max(dp(8), Math.round(trackWidth * meterFraction));
        if (width == meterApplied) {
            return;
        }
        meterApplied = width;
        android.view.ViewGroup.LayoutParams params = meterFill.getLayoutParams();
        params.width = width;
        meterFill.setLayoutParams(params);
    }

    private String dobValueOf(MyProfile profile) {
        return profile.dob == null ? "" : profile.dob;
    }

    // ---------------------------------------------------------------- details

    private void buildForm() {
        detailsForm.removeAllViews();
        textFields.clear();

        for (String key : FIELD_KEYS) {
            int section = sectionTitle(key);
            if (section != 0) {
                addSection(getString(section));
            }
            if ("dob".equals(key)) {
                pickerDob = addPicker(keyLabel(key), getString(R.string.myself_not_set));
                pickerDob.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickDate(dobValue, new DatePicked() {
                            @Override
                            public void onDate(String key) {
                                dobValue = key;
                                pickerDob.setText(Dates.medium(key));
                                pickerDob.setTextColor(getColor(R.color.text));
                            }
                        });
                    }
                });
                continue;
            }
            if ("bloodGroup".equals(key)) {
                pickerBlood = addPicker(keyLabel(key), getString(R.string.myself_not_set));
                pickerBlood.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new AlertDialog.Builder(MySelfActivity.this)
                                .setTitle(R.string.myself_choose_blood)
                                .setItems(BLOOD_GROUPS, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        bloodValue = BLOOD_GROUPS[which];
                                        pickerBlood.setText(bloodValue);
                                        pickerBlood.setTextColor(getColor(R.color.text));
                                    }
                                })
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                    }
                });
                continue;
            }
            addField(key, keyLabel(key), inputTypeFor(key), isMultiline(key));
        }
    }

    private void addField(String key, String label, int inputType, boolean multiline) {
        TextView caption = new TextView(this);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = dp(12);
        caption.setLayoutParams(captionParams);
        caption.setText(label);
        caption.setTextColor(getColor(R.color.text_secondary));
        caption.setTextSize(11f);
        caption.setTypeface(null, Typeface.BOLD);
        detailsForm.addView(caption);

        EditText input = new EditText(this);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(5);
        input.setLayoutParams(inputParams);
        input.setBackgroundResource(R.drawable.input_bg_v2);
        input.setPadding(dp(12), dp(11), dp(12), dp(11));
        input.setTextColor(getColor(R.color.text));
        input.setHintTextColor(getColor(R.color.text_tertiary));
        input.setTextSize(13.5f);
        input.setInputType(inputType);
        if (multiline) {
            input.setMinLines(2);
            input.setMaxLines(4);
            input.setGravity(Gravity.TOP | Gravity.START);
        } else {
            input.setMaxLines(1);
        }
        detailsForm.addView(input);
        textFields.put(key, input);
    }

    private TextView addPicker(String label, String hint) {
        TextView caption = new TextView(this);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = dp(12);
        caption.setLayoutParams(captionParams);
        caption.setText(label);
        caption.setTextColor(getColor(R.color.text_secondary));
        caption.setTextSize(11f);
        caption.setTypeface(null, Typeface.BOLD);
        detailsForm.addView(caption);

        TextView picker = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(5);
        picker.setLayoutParams(params);
        picker.setBackgroundResource(R.drawable.input_bg_v2);
        picker.setPadding(dp(12), dp(14), dp(12), dp(14));
        picker.setText(hint);
        picker.setTextColor(getColor(R.color.text_tertiary));
        picker.setTextSize(13.5f);
        picker.setClickable(true);
        picker.setFocusable(true);
        detailsForm.addView(picker);
        return picker;
    }

    private void fillForm() {
        MyProfile profile = Store.loadMyProfile(this);
        for (String key : FIELD_KEYS) {
            if ("dob".equals(key)) {
                dobValue = profile.dob;
                boolean set = !dobValue.isEmpty();
                pickerDob.setText(set ? Dates.medium(dobValue)
                        : getString(R.string.myself_not_set));
                pickerDob.setTextColor(getColor(set ? R.color.text : R.color.text_tertiary));
                continue;
            }
            if ("bloodGroup".equals(key)) {
                bloodValue = profile.bloodGroup;
                boolean set = !bloodValue.isEmpty();
                pickerBlood.setText(set ? bloodValue : getString(R.string.myself_not_set));
                pickerBlood.setTextColor(getColor(set ? R.color.text : R.color.text_tertiary));
                continue;
            }
            EditText input = textFields.get(key);
            if (input != null) {
                input.setText(valueOf(profile, key));
            }
        }
    }

    private void saveDetails() {
        MyProfile profile = Store.loadMyProfile(this);
        for (String key : FIELD_KEYS) {
            if ("dob".equals(key)) {
                profile.dob = dobValue;
            } else if ("bloodGroup".equals(key)) {
                profile.bloodGroup = bloodValue;
            } else {
                EditText input = textFields.get(key);
                if (input != null) {
                    setValue(profile, key, input.getText().toString().trim());
                }
            }
        }
        Store.saveMyProfile(this, profile);
        if (!profile.name.isEmpty()) {
            Store.setProfileName(this, profile.name);
        }
        Toast.makeText(this, R.string.myself_saved, Toast.LENGTH_SHORT).show();
        show(VIEW_HUB);
    }

    /** Heading to print before a field, or 0 when the field does not start a section. */
    private int sectionTitle(String key) {
        if ("name".equals(key)) {
            return R.string.myself_section_personal;
        }
        if ("allergies".equals(key)) {
            return R.string.myself_section_health;
        }
        if ("emergencyName".equals(key)) {
            return R.string.myself_section_emergency;
        }
        return 0;
    }

    private void addSection(String title) {
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(18);
        params.bottomMargin = dp(2);
        header.setLayoutParams(params);
        header.setText(title);
        header.setTextColor(getColor(R.color.primary));
        header.setTextSize(11f);
        header.setTypeface(null, Typeface.BOLD);
        header.setLetterSpacing(0.08f);
        detailsForm.addView(header);
    }

    private String keyLabel(String key) {        if ("name".equals(key)) {
            return getString(R.string.myself_field_name);
        }
        if ("dob".equals(key)) {
            return getString(R.string.myself_field_dob);
        }
        if ("bloodGroup".equals(key)) {
            return getString(R.string.myself_field_blood);
        }
        if ("phone".equals(key)) {
            return getString(R.string.myself_field_phone);
        }
        if ("email".equals(key)) {
            return getString(R.string.myself_field_email);
        }
        if ("address".equals(key)) {
            return getString(R.string.myself_field_address);
        }
        if ("profession".equals(key)) {
            return getString(R.string.myself_field_profession);
        }
        if ("education".equals(key)) {
            return getString(R.string.myself_field_education);
        }
        if ("allergies".equals(key)) {
            return getString(R.string.myself_field_allergies);
        }
        if ("medicines".equals(key)) {
            return getString(R.string.myself_field_medicines);
        }
        if ("doctorName".equals(key)) {
            return getString(R.string.myself_field_doctor);
        }
        if ("doctorPhone".equals(key)) {
            return getString(R.string.myself_field_doctor_phone);
        }
        if ("emergencyName".equals(key)) {
            return getString(R.string.myself_field_emergency_name);
        }
        return getString(R.string.myself_field_emergency_phone);
    }

    private int inputTypeFor(String key) {
        if ("phone".equals(key) || "doctorPhone".equals(key)
                || "emergencyPhone".equals(key)) {
            return InputType.TYPE_CLASS_PHONE;
        }
        if ("email".equals(key)) {
            return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
        }
        if ("name".equals(key) || "bloodGroup".equals(key)) {
            return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
        }
        return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    }

    private boolean isMultiline(String key) {
        return "address".equals(key) || "allergies".equals(key)
                || "medicines".equals(key) || "education".equals(key);
    }

    private String valueOf(MyProfile profile, String key) {
        if ("name".equals(key)) {
            return profile.name;
        }
        if ("dob".equals(key)) {
            return profile.dob;
        }
        if ("bloodGroup".equals(key)) {
            return profile.bloodGroup;
        }
        if ("phone".equals(key)) {
            return profile.phone;
        }
        if ("email".equals(key)) {
            return profile.email;
        }
        if ("address".equals(key)) {
            return profile.address;
        }
        if ("profession".equals(key)) {
            return profile.profession;
        }
        if ("education".equals(key)) {
            return profile.education;
        }
        if ("allergies".equals(key)) {
            return profile.allergies;
        }
        if ("medicines".equals(key)) {
            return profile.medicines;
        }
        if ("doctorName".equals(key)) {
            return profile.doctorName;
        }
        if ("doctorPhone".equals(key)) {
            return profile.doctorPhone;
        }
        if ("emergencyName".equals(key)) {
            return profile.emergencyName;
        }
        return profile.emergencyPhone;
    }

    private void setValue(MyProfile profile, String key, String value) {
        if ("name".equals(key)) {
            profile.name = value;
        } else if ("dob".equals(key)) {
            profile.dob = value;
        } else if ("bloodGroup".equals(key)) {
            profile.bloodGroup = value;
        } else if ("phone".equals(key)) {
            profile.phone = value;
        } else if ("email".equals(key)) {
            profile.email = value;
        } else if ("address".equals(key)) {
            profile.address = value;
        } else if ("profession".equals(key)) {
            profile.profession = value;
        } else if ("education".equals(key)) {
            profile.education = value;
        } else if ("allergies".equals(key)) {
            profile.allergies = value;
        } else if ("medicines".equals(key)) {
            profile.medicines = value;
        } else if ("doctorName".equals(key)) {
            profile.doctorName = value;
        } else if ("doctorPhone".equals(key)) {
            profile.doctorPhone = value;
        } else if ("emergencyName".equals(key)) {
            profile.emergencyName = value;
        } else {
            profile.emergencyPhone = value;
        }
    }

    private int ageFrom(String dateKey) {
        if (TextUtils.isEmpty(dateKey)) {
            return 0;
        }
        Calendar birth = Dates.calendar(dateKey);
        Calendar now = Calendar.getInstance();
        int age = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR);
        if (now.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) {
            age--;
        }
        return age < 0 || age > 130 ? 0 : age;
    }

    // ----------------------------------------------------------------- khata

    private static final class KhataTotals {
        long receive;
        long give;
    }

    private KhataTotals khataTotals() {
        KhataTotals totals = new KhataTotals();
        for (long balance : personBalances(Store.loadKhata(this)).values()) {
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

    private void buildKhata() {
        ArrayList<KhataEntry> entries = Store.loadKhata(this);
        khataPeople.removeAllViews();

        LinkedHashMap<String, Long> balances = new LinkedHashMap<String, Long>();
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
            Long balance = balances.get(id);
            balances.put(id, (balance == null ? 0L : balance) + entry.signedAmount());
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
        khataReceiveTotal.setText(money(receive));
        khataGiveTotal.setText(money(give));

        ArrayList<String> ids = new ArrayList<>(balances.keySet());
        Collections.sort(ids, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return display.get(b).compareToIgnoreCase(display.get(a));
            }
        });

        khataEmpty.setVisibility(ids.isEmpty() ? View.VISIBLE : View.GONE);
        for (final String id : ids) {
            KhataEntry dueEntry = lastDue.get(id);
            khataPeople.addView(personRow(display.get(id), balances.get(id),
                    counts.get(id), lastDate.get(id), entries,
                    dueEntry == null ? "" : dueEntry.due));
        }
        Nav.refreshBadges(this);
    }

    private View personRow(final String person, long balance, int count, String latest,
                           ArrayList<KhataEntry> entries, String due) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(6);
        row.setLayoutParams(params);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        left.setLayoutParams(leftParams);

        TextView name = new TextView(this);
        name.setText(person);
        name.setTextColor(getColor(R.color.text));
        name.setTextSize(13.5f);
        name.setTypeface(null, Typeface.BOLD);
        left.addView(name);

        TextView meta = new TextView(this);
        StringBuilder metaText = new StringBuilder();
        metaText.append(count).append(count == 1 ? " entry" : " entries");
        if (!TextUtils.isEmpty(latest)) {
            metaText.append(" · last ").append(Dates.shortDate(latest));
        }
        boolean overdue = balance != 0 && !TextUtils.isEmpty(due)
                && due.compareTo(Dates.today()) < 0;
        if (!TextUtils.isEmpty(due)) {
            metaText.append(" · ").append(getString(
                    overdue ? R.string.khata_overdue_chip : R.string.khata_due_chip,
                    Dates.shortDate(due)));
        }
        meta.setText(metaText.toString());
        meta.setTextColor(getColor(overdue ? R.color.danger : R.color.text_secondary));
        meta.setTextSize(12f);
        left.addView(meta);
        row.addView(left);

        TextView amount = new TextView(this);
        if (balance == 0) {
            amount.setText(R.string.khata_settled);
            amount.setTextColor(getColor(R.color.text_secondary));
        } else if (balance > 0) {
            amount.setText(getString(R.string.khata_owed_to_you, money(balance)));
            amount.setTextColor(getColor(R.color.success));
        } else {
            amount.setText(getString(R.string.khata_owed_by_you, money(-balance)));
            amount.setTextColor(getColor(R.color.danger));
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
        ArrayList<KhataEntry> entries = KhataEntry.forPerson(Store.loadKhata(this), person);
        Collections.sort(entries, new Comparator<KhataEntry>() {
            @Override
            public int compare(KhataEntry a, KhataEntry b) {
                return b.date.compareTo(a.date);
            }
        });

        final AlertDialog[] historyDialog = new AlertDialog[1];
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(10), dp(16), dp(4));
        for (final KhataEntry entry : entries) {
            TextView row = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(6);
            row.setLayoutParams(params);
            row.setBackgroundResource(R.drawable.input_bg_v2);
            row.setPadding(dp(11), dp(10), dp(11), dp(10));
            CharSequence label = TextUtils.join(" · ", new Object[]{
                    Dates.shortDate(entry.date), entry.kindLabel(), money(entry.amount)
            });
            if (!TextUtils.isEmpty(entry.note)) {
                label = TextUtils.concat(label, "\n", entry.note);
            }
            row.setText(label);
            row.setTextColor(getColor(R.color.text));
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
            TextView empty = new TextView(this);
            empty.setText(R.string.khata_empty);
            empty.setTextColor(getColor(R.color.text_tertiary));
            empty.setTextSize(12f);
            list.addView(empty);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);

        long balance = KhataEntry.balance(entries);
        String subtitle = balance > 0 ? getString(R.string.khata_owed_to_you, money(balance))
                : balance < 0 ? getString(R.string.khata_owed_by_you, money(-balance))
                : getString(R.string.khata_settled);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.khata_history, person))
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
        AlertDialog dialog = builder.create();
        historyDialog[0] = dialog;
        dialog.show();
    }

    private void confirmSettle(final String person, final long balance) {
        String message = balance > 0
                ? getString(R.string.khata_settle_receive, money(balance))
                : getString(R.string.khata_settle_pay, money(-balance));
        Dialogs.confirm(this, getString(R.string.khata_settle_title, person), message,
                getString(R.string.khata_settle), new Runnable() {
                    @Override
                    public void run() {
                        settle(person, balance);
                    }
                });
    }

    /**
     * Zeros the balance with one offsetting entry rather than deleting history, so the
     * per-person list stays a true log of what happened.
     */
    private void settle(String person, long balance) {
        ArrayList<KhataEntry> entries = Store.loadKhata(this);
        entries.add(new KhataEntry(Store.newId(), person,
                balance > 0 ? KhataEntry.GOT : KhataEntry.PAID,
                Math.abs(balance), Dates.today(),
                getString(R.string.khata_settle_note), System.currentTimeMillis()));
        Store.saveKhata(this, entries);
        buildKhata();
        refreshHeader();
        Toast.makeText(this, R.string.khata_settled_done, Toast.LENGTH_SHORT).show();
    }

    private void confirmEntryDelete(final KhataEntry entry) {
        Dialogs.confirm(this, getString(R.string.khata_delete_entry),
                entry.kindLabel() + " " + money(entry.amount),
                getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        final ArrayList<KhataEntry> all = Store.loadKhata(MySelfActivity.this);
                        final int position = all.indexOf(entry);
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(entry.id)) {
                                all.remove(i);
                            }
                        }
                        Store.saveKhata(MySelfActivity.this, all);
                        buildKhata();
                        refreshHeader();
                        UndoBar.show(MySelfActivity.this,
                                getString(R.string.khata_entry_deleted), new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<KhataEntry> current =
                                                Store.loadKhata(MySelfActivity.this);
                                        int at = position < 0 ? current.size()
                                                : Math.min(position, current.size());
                                        current.add(at, entry);
                                        Store.saveKhata(MySelfActivity.this, current);
                                        buildKhata();
                                        refreshHeader();
                                    }
                                });
                    }
                });
    }

    private void showKhataDialog(final String presetPerson, final KhataEntry existing) {
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_khata, null, false);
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
                pickDate(chosenDate[0], new DatePicked() {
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
                pickDate(chosenDue[0].isEmpty() ? Dates.today() : chosenDue[0],
                        new DatePicked() {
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

        final AlertDialog dialog = new AlertDialog.Builder(this)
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
                                    person.setError(getString(R.string.khata_need_person));
                                    return;
                                }
                                if (value <= 0) {
                                    amount.setError(getString(R.string.khata_need_amount));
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
        ArrayList<KhataEntry> all = Store.loadKhata(this);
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
        Store.saveKhata(this, all);
        buildKhata();
        refreshHeader();
        KhataDue.schedule(this);
    }

    private void showDue(TextView view, TextView clear, String due) {
        boolean set = due != null && !due.isEmpty();
        view.setText(set ? Dates.medium(due) : getString(R.string.khata_due_none));
        view.setTextColor(getColor(set ? R.color.text : R.color.text_tertiary));
        clear.setVisibility(set ? View.VISIBLE : View.GONE);
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        chip.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
        chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private double parseAmount(String raw) {
        try {
            return Double.parseDouble(raw.replace(",", "").trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private String money(long value) {
        return "Rs " + String.format(Locale.ENGLISH, "%,d", value);
    }

    private interface DatePicked {
        void onDate(String key);
    }

    private void pickDate(String current, final DatePicked callback) {
        Calendar chosen = Dates.calendar(TextUtils.isEmpty(current)
                ? Dates.today() : current);
        final DatePickerDialog picker = new DatePickerDialog(this,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(android.widget.DatePicker view, int year,
                                          int month, int dayOfMonth) {
                        Calendar picked = Calendar.getInstance();
                        picked.set(year, month, dayOfMonth, 12, 0, 0);
                        picked.set(Calendar.MILLISECOND, 0);
                        callback.onDate(Dates.key(picked.getTime()));
                    }
                },
                chosen.get(Calendar.YEAR),
                chosen.get(Calendar.MONTH),
                chosen.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
