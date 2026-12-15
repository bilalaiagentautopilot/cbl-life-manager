package com.cbl.lifemanager;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;

public class MySelfActivity extends Activity {
    public static final String EXTRA_VIEW = "extra_view";
    public static final String EXTRA_FIELD = "extra_field";
    public static final String VIEW_DETAILS_NAME = "details";
    public static final String VIEW_KHATA_NAME = "khata";
    public static final String VIEW_EXPIRY_NAME = "expiry";
    public static final String VIEW_FAMILY_NAME = "family";
    public static final String VIEW_LETTER_NAME = "letter";

    private static final int VIEW_HUB = 0;
    private static final int VIEW_DETAILS = 1;
    private static final int VIEW_KHATA = 2;
    private static final int VIEW_EXPIRY = 3;
    private static final int VIEW_FAMILY = 4;
    private static final int VIEW_LETTER = 5;
    private static final int VIEW_SECOND_LIFE = 6;
    private static final int VIEW_FILE_MANAGER = 7;

    public static final String[] FIELD_KEYS = {
            "name", "dob", "bloodGroup", "phone", "email", "address",
            "profession", "education", "allergies", "medicines",
            "doctorName", "doctorPhone", "emergencyName", "emergencyPhone"
    };

    private static final String[] BLOOD_GROUPS = {"A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"};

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
    private TextView notesCaption;
    private LinearLayout notesColumn;
    private TextView notesEmpty;
    LinearLayout khataPeople;
    TextView khataReceiveTotal;
    TextView khataGiveTotal;
    TextView khataEmpty;
    private TextView segExpiry;
    private TextView segFamily;
    private TextView segLetter;
    private LinearLayout panelExpiry;
    private LinearLayout panelFamily;
    private LinearLayout panelLetter;
    TextView expirySummary;
    TextView expiryStatus;
    LinearLayout expiryList;
    TextView expiryEmpty;
    LinearLayout familyList;
    TextView familyEmpty;
    LinearLayout letterList;
    TextView letterEmpty;
    private LinearLayout medicalRow;
    private TextView medicalState;
    private TextView medicalPreview;
    private TextView medicalAlerts;
    private TextView medicalCopy;
    private TextView medicalOpen;

    private TextView btnProfileDashboard;
    private TextView txtAvatarInitials;
    private TextView myselfMeta;
    private View btnEditProfile;
    private View btnOpenSettings;

    private View btnToolScan;
    private View btnToolVoice;
    private View btnToolFile;
    private View btnToolSos;

    private View hubCardDocuments;
    private TextView hubCountDocuments;
    private View hubCardNotes;
    private TextView hubCountNotes;
    private View hubCardKhata;
    private TextView hubCountKhata;
    private View hubCardExpiry;
    private TextView hubCountExpiry;
    private View hubCardRescue;
    private TextView hubCountRescue;
    private View hubCardLetter;
    private TextView hubCountLetter;

    private View accordionMainHeader;
    private TextView txtAccordionMainChevron;
    private View accordionMainBody;
    private TextView txtProfilePercent;
    private View meterFillProgress;
    private TextView txtProfileRatio;
    private LinearLayout accordionCardsContainer;

    private View importantReminderCard;
    private TextView importantReminderTitle;
    private TextView importantReminderSub;

    private View avatarContainer;
    private ImageView imgAvatarPhoto;
    private View btnPickAvatar;

    private EditText editQrInput;
    private View btnGenerateQr;
    private View panelQrPreview;
    private ImageView imgQrCode;
    private View btnCopyQrLink;
    private View btnShareQr;
    private String currentQrLink = "";

    private View btnBackFromDetails;
    private View btnBackFromKhata;
    private View btnBackFromExpiry;
    private View btnBackFromFamily;
    private View btnBackFromLetter;

    private TextView segSecondLife;
    private TextView segFileManager;
    private View panelSecondLife;
    private View panelFileManager;
    private View btnBackFromSecondLife;
    private View btnBackFromFileManager;
    private View btnHeaderQrCode;
    private View btnHeaderThreeDot;
    private View vaultStatusPill;
    private TextView txtVaultSyncStatus;
    private TextView txtVaultStatusBadge;
    private TextView txtHubExpirySub;
    private View prefSecurityRow;
    private TextView prefSecuritySub;
    private LinearLayout prefSecurityToggle;
    private View prefSecurityThumb;
    private View prefSyncRow;
    private TextView prefSyncSub;
    private View btnPrefSyncNow;
    private View prefNotificationsRow;
    private TextView prefNotifSub;
    private View prefThemeRow;
    private TextView prefThemeSub;
    private View btnSelfQuickAdd;

    private static final int REQ_CAMERA_OCR = 303;
    private static final int REQ_GALLERY_OCR = 304;
    private static final int REQ_CAMERA_PERMISSION = 305;

    private EditText editFmSearch;
    private LinearLayout containerFmList;
    private TextView txtFmEmpty;
    private TextView fmFilterAll, fmFilterDocs, fmFilterNotes, fmFilterVoice, fmFilterImages;
    private int fmCurrentCategory = 0; // 0=All, 1=Docs, 2=Notes, 3=Voice, 4=Images

    private static final int REQ_PICK_AVATAR = 301;
    private static final int REQ_RECORD_VOICE = 302;
    private android.media.MediaRecorder voiceRecorder;
    private android.media.MediaPlayer voicePlayer;
    private boolean isVoiceRecording = false;
    private long voiceRecordStart = 0;
    private java.io.File voiceRecordFile;

    private int expandedAccordionIndex = -1; // By default all collapsed ("yes 1 waqt ma 1")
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
        notesColumn = findViewById(R.id.notesColumn);
        notesEmpty = findViewById(R.id.notesEmpty);
        notesCaption = findViewById(R.id.notesCaption);
        khataPeople = findViewById(R.id.khataPeople);
        khataReceiveTotal = findViewById(R.id.khataReceiveTotal);
        khataGiveTotal = findViewById(R.id.khataGiveTotal);
        khataEmpty = findViewById(R.id.khataEmpty);
        segExpiry = findViewById(R.id.segExpiry);
        segFamily = null;
        segLetter = null;
        panelExpiry = findViewById(R.id.panelExpiry);
        panelFamily = findViewById(R.id.panelFamily);
        panelLetter = findViewById(R.id.panelLetter);
        expirySummary = findViewById(R.id.expirySummary);
        expiryStatus = findViewById(R.id.expiryStatus);
        expiryList = findViewById(R.id.expiryList);
        expiryEmpty = findViewById(R.id.expiryEmpty);
        familyList = findViewById(R.id.familyList);
        familyEmpty = findViewById(R.id.familyEmpty);
        letterList = findViewById(R.id.letterList);
        letterEmpty = findViewById(R.id.letterEmpty);
        medicalRow = findViewById(R.id.medicalRow);
        medicalState = findViewById(R.id.medicalState);
        medicalPreview = findViewById(R.id.medicalPreview);
        medicalAlerts = findViewById(R.id.medicalAlerts);
        medicalCopy = findViewById(R.id.medicalCopy);
        medicalOpen = findViewById(R.id.medicalOpen);

        medicalRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setMedicalCard(!Store.isMedicalCardOn(MySelfActivity.this));
            }
        });
        medicalCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyMedicalText();
            }
        });
        medicalOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openMedicalSettings();
            }
        });

        btnProfileDashboard = findViewById(R.id.btnProfileDashboard);
        txtAvatarInitials = findViewById(R.id.txtAvatarInitials);
        myselfMeta = findViewById(R.id.myselfMeta);
        btnEditProfile = findViewById(R.id.btnEditProfile);
        btnOpenSettings = findViewById(R.id.btnOpenSettings);

        btnToolScan = findViewById(R.id.btnToolScan);
        btnToolVoice = findViewById(R.id.btnToolVoice);
        btnToolFile = findViewById(R.id.btnToolFile);
        btnToolSos = findViewById(R.id.btnToolSos);

        hubCardDocuments = findViewById(R.id.hubCardDocuments);
        hubCountDocuments = findViewById(R.id.hubCountDocuments);
        hubCardNotes = findViewById(R.id.hubCardNotes);
        hubCountNotes = findViewById(R.id.hubCountNotes);
        hubCardKhata = findViewById(R.id.hubCardKhata);
        hubCountKhata = findViewById(R.id.hubCountKhata);
        hubCardExpiry = findViewById(R.id.hubCardExpiry);
        hubCountExpiry = findViewById(R.id.hubCountExpiry);
        hubCardRescue = findViewById(R.id.hubCardRescue);
        hubCountRescue = findViewById(R.id.hubCountRescue);
        hubCardLetter = findViewById(R.id.hubCardLetter);
        hubCountLetter = findViewById(R.id.hubCountLetter);

        accordionMainHeader = findViewById(R.id.accordionMainHeader);
        txtAccordionMainChevron = findViewById(R.id.txtAccordionMainChevron);
        accordionMainBody = findViewById(R.id.accordionMainBody);
        txtProfilePercent = findViewById(R.id.txtProfilePercent);
        meterFillProgress = findViewById(R.id.meterFillProgress);
        txtProfileRatio = findViewById(R.id.txtProfileRatio);
        accordionCardsContainer = findViewById(R.id.accordionCardsContainer);

        importantReminderCard = findViewById(R.id.importantReminderCard);
        importantReminderTitle = findViewById(R.id.importantReminderTitle);
        importantReminderSub = findViewById(R.id.importantReminderSub);

        if (btnProfileDashboard != null) {
            btnProfileDashboard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, DailyTrackerActivity.class));
                }
            });
        }
        if (btnEditProfile != null) {
            btnEditProfile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditFieldDialog("name");
                }
            });
        }
        avatarContainer = findViewById(R.id.avatarContainer);
        imgAvatarPhoto = findViewById(R.id.imgAvatarPhoto);
        btnPickAvatar = findViewById(R.id.btnPickAvatar);

        View.OnClickListener avatarClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAvatarOptionsDialog();
            }
        };
        if (avatarContainer != null) avatarContainer.setOnClickListener(avatarClick);
        if (btnPickAvatar != null) btnPickAvatar.setOnClickListener(avatarClick);
        if (txtAvatarInitials != null) txtAvatarInitials.setOnClickListener(avatarClick);

        editQrInput = findViewById(R.id.editQrInput);
        btnGenerateQr = findViewById(R.id.btnGenerateQr);
        panelQrPreview = findViewById(R.id.panelQrPreview);
        imgQrCode = findViewById(R.id.imgQrCode);
        btnCopyQrLink = findViewById(R.id.btnCopyQrLink);
        btnShareQr = findViewById(R.id.btnShareQr);

        if (btnGenerateQr != null) {
            btnGenerateQr.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    generateQrFromInput();
                }
            });
        }
        if (btnCopyQrLink != null) {
            btnCopyQrLink.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    copyQrLinkToClipboard();
                }
            });
        }
        if (btnShareQr != null) {
            btnShareQr.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shareQrLink();
                }
            });
        }

        btnBackFromDetails = findViewById(R.id.btnBackFromDetails);
        btnBackFromKhata = findViewById(R.id.btnBackFromKhata);
        btnBackFromExpiry = findViewById(R.id.btnBackFromExpiry);
        btnBackFromFamily = findViewById(R.id.btnBackFromFamily);
        btnBackFromLetter = findViewById(R.id.btnBackFromLetter);

        View.OnClickListener backToHub = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(VIEW_HUB);
            }
        };
        if (btnBackFromDetails != null) btnBackFromDetails.setOnClickListener(backToHub);
        if (btnBackFromKhata != null) btnBackFromKhata.setOnClickListener(backToHub);
        if (btnBackFromExpiry != null) btnBackFromExpiry.setOnClickListener(backToHub);
        if (btnBackFromFamily != null) btnBackFromFamily.setOnClickListener(backToHub);
        if (btnBackFromLetter != null) btnBackFromLetter.setOnClickListener(backToHub);

        btnHeaderQrCode = findViewById(R.id.btnHeaderQrCode);
        btnHeaderThreeDot = findViewById(R.id.btnHeaderThreeDot);
        if (btnHeaderQrCode != null) {
            btnHeaderQrCode.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openQrCenterDialog(); }
            });
        }
        if (btnHeaderThreeDot != null) {
            btnHeaderThreeDot.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openThreeDotMenuDialog(); }
            });
        }

        vaultStatusPill = findViewById(R.id.vaultStatusPill);
        txtVaultSyncStatus = findViewById(R.id.txtVaultSyncStatus);
        txtVaultStatusBadge = findViewById(R.id.txtVaultStatusBadge);
        txtHubExpirySub = findViewById(R.id.txtHubExpirySub);
        prefSecurityRow = findViewById(R.id.prefSecurityRow);
        prefSecuritySub = findViewById(R.id.prefSecuritySub);
        prefSecurityToggle = findViewById(R.id.prefSecurityToggle);
        prefSecurityThumb = findViewById(R.id.prefSecurityThumb);
        prefSyncRow = findViewById(R.id.prefSyncRow);
        prefSyncSub = findViewById(R.id.prefSyncSub);
        btnPrefSyncNow = findViewById(R.id.btnPrefSyncNow);
        prefNotificationsRow = findViewById(R.id.prefNotificationsRow);
        prefNotifSub = findViewById(R.id.prefNotifSub);
        prefThemeRow = findViewById(R.id.prefThemeRow);
        prefThemeSub = findViewById(R.id.prefThemeSub);
        btnSelfQuickAdd = findViewById(R.id.btnSelfQuickAdd);

        if (vaultStatusPill != null) {
            vaultStatusPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                }
            });
        }
        if (prefSecurityRow != null) {
            prefSecurityRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                }
            });
        }
        if (prefSyncRow != null) {
            prefSyncRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                }
            });
        }
        if (btnPrefSyncNow != null) {
            btnPrefSyncNow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Store.loadAccount(MySelfActivity.this) != null) {
                        Toast.makeText(MySelfActivity.this, "Syncing to Google Drive...", Toast.LENGTH_SHORT).show();
                        DriveSync.syncNow(MySelfActivity.this, new DriveSync.SyncCallback() {
                            @Override
                            public void onComplete(boolean success, String msg) {
                                Toast.makeText(MySelfActivity.this, msg, Toast.LENGTH_SHORT).show();
                                refreshHeader();
                            }
                        });
                    } else {
                        startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                    }
                }
            });
        }
        if (prefNotificationsRow != null) {
            prefNotificationsRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                }
            });
        }
        if (prefThemeRow != null) {
            prefThemeRow.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showThemeChooserDialog();
                }
            });
        }
        if (btnSelfQuickAdd != null) {
            btnSelfQuickAdd.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    openSelfQuickAddMenu();
                }
            });
        }

        segSecondLife = findViewById(R.id.segSecondLife);
        segFileManager = findViewById(R.id.segFileManager);
        panelSecondLife = findViewById(R.id.panelSecondLife);
        panelFileManager = findViewById(R.id.panelFileManager);
        btnBackFromSecondLife = findViewById(R.id.btnBackFromSecondLife);
        btnBackFromFileManager = findViewById(R.id.btnBackFromFileManager);

        if (segSecondLife != null) {
            segSecondLife.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(VIEW_SECOND_LIFE); }
            });
        }
        if (segFileManager != null) {
            segFileManager.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(VIEW_FILE_MANAGER); }
            });
        }
        if (btnBackFromSecondLife != null) btnBackFromSecondLife.setOnClickListener(backToHub);
        if (btnBackFromFileManager != null) btnBackFromFileManager.setOnClickListener(backToHub);

        editFmSearch = findViewById(R.id.editFmSearch);
        containerFmList = findViewById(R.id.containerFmList);
        txtFmEmpty = findViewById(R.id.txtFmEmpty);
        fmFilterAll = findViewById(R.id.fmFilterAll);
        fmFilterDocs = findViewById(R.id.fmFilterDocs);
        fmFilterNotes = findViewById(R.id.fmFilterNotes);
        fmFilterVoice = findViewById(R.id.fmFilterVoice);
        fmFilterImages = findViewById(R.id.fmFilterImages);

        if (fmFilterAll != null) fmFilterAll.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFmCategory(0); } });
        if (fmFilterDocs != null) fmFilterDocs.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFmCategory(1); } });
        if (fmFilterNotes != null) fmFilterNotes.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFmCategory(2); } });
        if (fmFilterVoice != null) fmFilterVoice.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFmCategory(3); } });
        if (fmFilterImages != null) fmFilterImages.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { setFmCategory(4); } });

        if (editFmSearch != null) {
            editFmSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) { refreshFileManager(); }
            });
        }

        if (btnOpenSettings != null) {
            btnOpenSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                }
            });
        }

        // 4 Quick Tools: Scan OCR opens proper camera OCR flow
        if (btnToolScan != null) {
            btnToolScan.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openOcrScannerFlow();
                }
            });
        }
        if (btnToolVoice != null) {
            btnToolVoice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openVoiceNotesDialog();
                }
            });
        }
        if (btnToolFile != null) {
            btnToolFile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, DocumentsActivity.class));
                }
            });
        }
        if (btnToolSos != null) {
            btnToolSos.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_FAMILY);
                }
            });
        }

        // Quick Access 2-Column Cards
        if (hubCardDocuments != null) {
            hubCardDocuments.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MySelfActivity.this, DocumentsActivity.class));
                }
            });
        }
        if (hubCardNotes != null) {
            hubCardNotes.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_DETAILS);
                }
            });
        }
        if (hubCardKhata != null) {
            hubCardKhata.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_KHATA);
                }
            });
        }
        if (hubCardExpiry != null) {
            hubCardExpiry.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_EXPIRY);
                }
            });
        }
        if (hubCardRescue != null) {
            hubCardRescue.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_FAMILY);
                }
            });
        }
        if (hubCardLetter != null) {
            hubCardLetter.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_LETTER);
                }
            });
        }

        // Main Accordion Header Toggle
        if (accordionMainHeader != null) {
            accordionMainHeader.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (accordionMainBody != null) {
                        if (accordionMainBody.getVisibility() == View.VISIBLE) {
                            accordionMainBody.setVisibility(View.GONE);
                            if (txtAccordionMainChevron != null) txtAccordionMainChevron.setText("v");
                        } else {
                            accordionMainBody.setVisibility(View.VISIBLE);
                            if (txtAccordionMainChevron != null) txtAccordionMainChevron.setText("^");
                        }
                    }
                }
            });
        }

        if (importantReminderCard != null) {
            importantReminderCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(VIEW_EXPIRY);
                }
            });
        }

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

        View addNoteBtn = findViewById(R.id.addNoteBtn);
        if (addNoteBtn != null) {
            addNoteBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Dialogs.note(MySelfActivity.this, null, new Runnable() {
                        @Override
                        public void run() {
                            refreshNotes();
                        }
                    });
                }
            });
        }
        findViewById(R.id.expiryAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showExpiryDialog(null);
            }
        });
        findViewById(R.id.familyAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFamilyDialog(null);
            }
        });
        findViewById(R.id.letterAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLetterDialog();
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
                buildTiles();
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

        show(viewNamed(getIntent().getStringExtra(EXTRA_VIEW)));
        String field = getIntent().getStringExtra(EXTRA_FIELD);
        if (field != null) {
            openDetail(field);
        }
        KhataDue.schedule(this);
    }

    private int viewNamed(String wanted) {
        if (VIEW_DETAILS_NAME.equals(wanted)) {
            return VIEW_DETAILS;
        }
        if (VIEW_KHATA_NAME.equals(wanted)) {
            return VIEW_KHATA;
        }
        if (VIEW_EXPIRY_NAME.equals(wanted)) {
            return VIEW_EXPIRY;
        }
        if (VIEW_FAMILY_NAME.equals(wanted)) {
            return VIEW_FAMILY;
        }
        if (VIEW_LETTER_NAME.equals(wanted)) {
            return VIEW_LETTER;
        }
        return VIEW_HUB;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refreshBadges(this);
        fillForm();
        refreshNotes();
        buildKhata();
        buildExpiry();
        buildFamily();
        buildLetters();
        buildMedical();
        refreshHeader();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        show(viewNamed(intent.getStringExtra(EXTRA_VIEW)));
        String field = intent.getStringExtra(EXTRA_FIELD);
        if (field != null) {
            openDetail(field);
        }
    }

    @Override
    public void onBackPressed() {
        if (view != VIEW_HUB) {
            show(VIEW_HUB);
        } else {
            super.onBackPressed();
        }
    }

    private void show(int target) {
        view = target;
        panelHub.setVisibility(target == VIEW_HUB ? View.VISIBLE : View.GONE);
        panelDetails.setVisibility(target == VIEW_DETAILS ? View.VISIBLE : View.GONE);
        panelKhata.setVisibility(target == VIEW_KHATA ? View.VISIBLE : View.GONE);
        panelExpiry.setVisibility(target == VIEW_EXPIRY ? View.VISIBLE : View.GONE);
        panelFamily.setVisibility(target == VIEW_FAMILY ? View.VISIBLE : View.GONE);
        panelLetter.setVisibility(target == VIEW_LETTER ? View.VISIBLE : View.GONE);
        if (panelSecondLife != null) panelSecondLife.setVisibility(target == VIEW_SECOND_LIFE ? View.VISIBLE : View.GONE);
        if (panelFileManager != null) panelFileManager.setVisibility(target == VIEW_FILE_MANAGER ? View.VISIBLE : View.GONE);

        styleSegment(segOverview, target == VIEW_HUB);
        styleSegment(segSecondLife, target == VIEW_SECOND_LIFE);
        styleSegment(segFileManager, target == VIEW_FILE_MANAGER);
        styleSegment(segDetails, target == VIEW_DETAILS);
        styleSegment(segKhata, target == VIEW_KHATA);
        styleSegment(segExpiry, target == VIEW_EXPIRY);
        styleSegment(segFamily, target == VIEW_FAMILY);
        styleSegment(segLetter, target == VIEW_LETTER);
        selfScroll.scrollTo(0, 0);
        if (target == VIEW_DETAILS) {
            refreshNotes();
            buildMedical();
        }
        if (target == VIEW_KHATA) {
            buildKhata();
        }
        if (target == VIEW_EXPIRY) {
            buildExpiry();
        }
        if (target == VIEW_FAMILY) {
            buildFamily();
        }
        if (target == VIEW_LETTER) {
            buildLetters();
        }
        if (target == VIEW_FILE_MANAGER) {
            refreshFileManager();
        }
        refreshHeader();
    }

    private void styleSegment(TextView segment, boolean on) {
        if (segment == null) return;
        segment.setBackgroundResource(on ? R.drawable.stitch_tab_active : 0);
        segment.setTextColor(getColor(on ? R.color.on_primary : R.color.text_secondary));
    }

    void refreshHeader() {
        MyProfile profile = Store.loadMyProfile(this);
        String name = TextUtils.isEmpty(profile.name) ? Store.getProfileName(this)
                : profile.name;
        if (name == null || name.trim().isEmpty()) name = "Guest User";
        myselfName.setText(name);

        Account acc = Store.loadAccount(this);
        boolean pinLocked = Vault.enabled(this);
        if (myselfSub != null) {
            myselfSub.setVisibility(View.VISIBLE);
            myselfSub.setText(acc != null ? "CBL MEMBER • GOOGLE SYNCED" : "CBL MEMBER • LOCAL VAULT");
        }
        if (txtVaultSyncStatus != null && txtVaultStatusBadge != null) {
            if (acc != null && pinLocked) {
                txtVaultSyncStatus.setText("Vault Synced • PIN Lock Active");
            } else if (acc != null) {
                txtVaultSyncStatus.setText("Google Drive Connected • Auto Backup On");
            } else if (pinLocked) {
                txtVaultSyncStatus.setText("Local Vault • PIN Lock Active");
            } else {
                txtVaultSyncStatus.setText("Local Vault • AES-256 Protected");
            }
            txtVaultStatusBadge.setText(pinLocked ? "LOCKED" : "ENCRYPTED");
        }
        if (myselfMeta != null) {
            myselfMeta.setVisibility(View.GONE);
        }
        if (myselfMoney != null) {
            myselfMoney.setVisibility(View.GONE);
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

        // Update Initials Avatar
        String initials = "GU";
        if (!TextUtils.isEmpty(name)) {
            String[] words = name.trim().split("\\s+");
            if (words.length >= 2) {
                initials = ("" + words[0].charAt(0) + words[1].charAt(0)).toUpperCase();
            } else if (words.length == 1 && words[0].length() > 0) {
                initials = ("" + words[0].charAt(0)).toUpperCase();
            }
        }
        if (txtAvatarInitials != null) {
            txtAvatarInitials.setText(initials);
        }

        // Profile Completion Bar
        int percent = (filled * 100) / FIELD_KEYS.length;
        if (txtProfilePercent != null) {
            txtProfilePercent.setText(percent + "% Completed");
        }
        if (txtProfileRatio != null) {
            txtProfileRatio.setText(filled + " of " + FIELD_KEYS.length + " fields");
        }
        refreshAvatarView();

        // Quick Access Hub Counts (Stitch Module Pills)
        if (hubCountDocuments != null) {
            File docDir = new File(getFilesDir(), "documents");
            File[] files = docDir.listFiles();
            int docCount = files == null ? 0 : files.length;
            hubCountDocuments.setText(docCount + (docCount == 1 ? " Doc" : " Docs"));
        }
        if (hubCountNotes != null) {
            int nc = Store.loadNotes(this).size();
            hubCountNotes.setText(nc + (nc == 1 ? " Note" : " Notes"));
        }
        if (hubCountKhata != null) {
            KhataSection.Totals totals = khataTotals();
            long net = totals.receive - totals.give;
            hubCountKhata.setText(money(net));
        }

        ArrayList<Expiry> expiries = Store.loadExpiries(this);
        Expiry nearest = null;
        long minDiff = Long.MAX_VALUE;
        long now = System.currentTimeMillis();
        for (Expiry x : expiries) {
            Date parsed = Dates.parse(x.dateKey);
            if (parsed != null) {
                long d = parsed.getTime();
                if (d >= now - 86400000L && d < minDiff) {
                    minDiff = d;
                    nearest = x;
                }
            }
        }

        if (hubCountExpiry != null) {
            int ec = expiries.size();
            hubCountExpiry.setText(ec + (ec == 1 ? " Alert" : " Alerts"));
            hubCountExpiry.setBackgroundResource(ec > 0 ? R.drawable.tag_error_soft : R.drawable.tag_soft_mint);
            hubCountExpiry.setTextColor(getColor(ec > 0 ? R.color.on_error_container : R.color.primary));
        }
        if (txtHubExpirySub != null) {
            if (nearest != null) {
                long days = (minDiff - now) / (1000 * 60 * 60 * 24);
                txtHubExpirySub.setText(nearest.name + (days <= 0 ? " today" : " in " + days + "d"));
            } else {
                txtHubExpirySub.setText("Renewals & due deadlines");
            }
        }
        if (hubCountRescue != null) {
            int rc = Store.loadRescueItems(this).size();
            hubCountRescue.setText(rc + (rc == 1 ? " Member" : " Members"));
        }
        if (hubCountLetter != null) {
            int lc = Store.loadLetters(this).size();
            hubCountLetter.setText(lc + " Sealed");
        }

        // Dynamic Important Reminder Card
        if (importantReminderTitle != null && importantReminderSub != null) {
            if (nearest != null) {
                long days = (minDiff - now) / (1000 * 60 * 60 * 24);
                importantReminderTitle.setText(nearest.name + " expiry coming up");
                importantReminderSub.setText(days <= 0 ? "Expires today!" : days + " days remaining");
            } else {
                importantReminderTitle.setText("Add document & card expiries");
                importantReminderSub.setText("Stay ahead of renewals & deadlines");
            }
        }

        refreshPreferencesSection(acc, pinLocked);
        renderPersonalAccordions();
    }

    private void refreshPreferencesSection(Account acc, boolean pinLocked) {
        if (prefSecurityToggle != null) {
            prefSecurityToggle.setBackgroundResource(pinLocked ? R.drawable.switch_track_on : R.drawable.switch_track_off);
            prefSecurityToggle.setGravity(Gravity.CENTER_VERTICAL | (pinLocked ? Gravity.END : Gravity.START));
        }
        if (prefSecuritySub != null) {
            prefSecuritySub.setText(pinLocked ? "PIN Lock enabled (" + Vault.timeoutLabel(this) + ")" : "Tap to configure app PIN lock");
        }
        if (prefSyncSub != null) {
            String newest = Snapshots.newestLabel(this);
            if (acc != null) {
                long last = DriveSync.getLastSyncTime(this);
                prefSyncSub.setText(last > 0
                        ? "Synced " + Dates.display(Dates.key(new Date(last)))
                        : (newest.isEmpty() ? "Google Drive ready" : "Snapshot: " + newest));
            } else {
                prefSyncSub.setText(newest.isEmpty() ? "Local backups in Settings" : "Local snapshot: " + newest);
            }
        }
        if (prefNotifSub != null) {
            boolean canPost = Reminders.canPost(this);
            prefNotifSub.setText(canPost ? "Push & reminder alerts active" : "Notification permission disabled");
        }
        if (prefThemeSub != null) {
            prefThemeSub.setText(Theme.stateLabel(this) + " (" + Theme.subLabel(this) + ")");
        }
    }

    private void showAvatarOptionsDialog() {
        String existing = Store.getProfileAvatarPath(this);
        boolean hasCustom = !existing.isEmpty() && new File(existing).exists();
        String[] options = hasCustom ? new String[]{"Choose new picture from Gallery", "Remove profile picture", "Cancel"}
                : new String[]{"Choose picture from Gallery", "Cancel"};

        new AlertDialog.Builder(this)
                .setTitle("Profile Picture")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                            intent.setType("image/*");
                            startActivityForResult(intent, REQ_PICK_AVATAR);
                        } else if (hasCustom && which == 1) {
                            Store.setProfileAvatarPath(MySelfActivity.this, "");
                            refreshAvatarView();
                            Toast.makeText(MySelfActivity.this, "Profile picture removed", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private void refreshAvatarView() {
        String avatarPath = Store.getProfileAvatarPath(this);
        if (!avatarPath.isEmpty() && new File(avatarPath).exists()) {
            try {
                Bitmap bitmap = BitmapFactory.decodeFile(avatarPath);
                if (bitmap != null) {
                    Bitmap circleBmp = getCircularBitmap(bitmap);
                    if (imgAvatarPhoto != null) {
                        imgAvatarPhoto.setImageBitmap(circleBmp);
                        imgAvatarPhoto.setVisibility(View.VISIBLE);
                    }
                    if (txtAvatarInitials != null) {
                        txtAvatarInitials.setVisibility(View.GONE);
                    }
                    return;
                }
            } catch (Exception e) {
                Warn.log("refreshAvatarView", e);
            }
        }
        if (imgAvatarPhoto != null) imgAvatarPhoto.setVisibility(View.GONE);
        if (txtAvatarInitials != null) txtAvatarInitials.setVisibility(View.VISIBLE);
    }

    private Bitmap getCircularBitmap(Bitmap bitmap) {
        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        Rect rect = new Rect((bitmap.getWidth() - size) / 2,
                (bitmap.getHeight() - size) / 2,
                (bitmap.getWidth() + size) / 2,
                (bitmap.getHeight() + size) / 2);
        Rect dest = new Rect(0, 0, size, size);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, rect, dest, paint);
        return output;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_AVATAR && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri imageUri = data.getData();
                InputStream is = getContentResolver().openInputStream(imageUri);
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                if (is != null) is.close();

                if (bitmap != null) {
                    File avatarFile = new File(getFilesDir(), "profile_avatar.png");
                    FileOutputStream fos = new FileOutputStream(avatarFile);
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, fos);
                    fos.flush();
                    fos.close();

                    Store.setProfileAvatarPath(this, avatarFile.getAbsolutePath());
                    refreshAvatarView();
                    Toast.makeText(this, "Profile picture updated!", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Warn.log("MySelfActivity.onActivityResult", e);
                Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_CAMERA_OCR && resultCode == RESULT_OK && data != null) {
            Bitmap bp = (Bitmap) (data.getExtras() != null ? data.getExtras().get("data") : null);
            if (bp != null) {
                processOcrBitmap(bp);
            } else if (data.getData() != null) {
                try {
                    InputStream is = getContentResolver().openInputStream(data.getData());
                    Bitmap b = BitmapFactory.decodeStream(is);
                    if (is != null) is.close();
                    if (b != null) processOcrBitmap(b);
                } catch (Exception e) {
                    Warn.log("REQ_CAMERA_OCR", e);
                    Toast.makeText(this, "Failed to load camera photo", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQ_GALLERY_OCR && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                InputStream is = getContentResolver().openInputStream(data.getData());
                Bitmap b = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
                if (b != null) processOcrBitmap(b);
            } catch (Exception e) {
                Warn.log("REQ_GALLERY_OCR", e);
                Toast.makeText(this, "Failed to load gallery photo", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // =========================================================================
    // DUAL QR CODE SYSTEM
    // =========================================================================
    private void openQrCenterDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_qr_modal, null, false);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        final TextView tabQrDefault = dialogView.findViewById(R.id.tabQrDefault);
        final TextView tabQrCustom = dialogView.findViewById(R.id.tabQrCustom);
        final ImageView imgModalQrCode = dialogView.findViewById(R.id.imgModalQrCode);
        final TextView txtQrClickableLink = dialogView.findViewById(R.id.txtQrClickableLink);
        final TextView txtQrSubtitleHint = dialogView.findViewById(R.id.txtQrSubtitleHint);
        final LinearLayout panelCustomQrControls = dialogView.findViewById(R.id.panelCustomQrControls);
        final EditText editCustomQrInput = dialogView.findViewById(R.id.editCustomQrInput);
        final TextView btnResetCustomQr = dialogView.findViewById(R.id.btnResetCustomQr);
        final TextView btnSaveCustomQr = dialogView.findViewById(R.id.btnSaveCustomQr);
        final TextView btnCopyQrLink = dialogView.findViewById(R.id.btnCopyQrLink);
        final TextView btnShareQrLink = dialogView.findViewById(R.id.btnShareQrLink);
        final TextView btnQrClose = dialogView.findViewById(R.id.btnQrClose);

        final String defaultUrl = Store.getDefaultAppQrUrl();
        final String savedCustomUrl = Store.getCustomQrUrl(this);

        final boolean[] isCustomTab = {false};

        final Runnable updateQrDisplay = new Runnable() {
            @Override
            public void run() {
                String activeUrl = isCustomTab[0]
                        ? editCustomQrInput.getText().toString().trim()
                        : defaultUrl;

                if (activeUrl.isEmpty()) {
                    activeUrl = isCustomTab[0] ? "https://cbl.app" : defaultUrl;
                }

                Bitmap qr = QrGenerator.encode(activeUrl, dp(180));
                if (qr != null) {
                    imgModalQrCode.setImageBitmap(qr);
                }
                txtQrClickableLink.setText(activeUrl);
                txtQrSubtitleHint.setText(isCustomTab[0]
                        ? "Tap link to test in browser. Anyone scanning opens your custom URL."
                        : "Official CBL Life Manager Play Store download link.");
            }
        };

        if (savedCustomUrl != null && !savedCustomUrl.isEmpty()) {
            editCustomQrInput.setText(savedCustomUrl);
        }

        tabQrDefault.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isCustomTab[0] = false;
                tabQrDefault.setBackgroundResource(R.drawable.segment_on);
                tabQrDefault.setTextColor(getColor(R.color.on_primary));
                tabQrCustom.setBackgroundResource(0);
                tabQrCustom.setTextColor(getColor(R.color.text_secondary));
                panelCustomQrControls.setVisibility(View.GONE);
                updateQrDisplay.run();
            }
        });

        tabQrCustom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isCustomTab[0] = true;
                tabQrCustom.setBackgroundResource(R.drawable.segment_on);
                tabQrCustom.setTextColor(getColor(R.color.on_primary));
                tabQrDefault.setBackgroundResource(0);
                tabQrDefault.setTextColor(getColor(R.color.text_secondary));
                panelCustomQrControls.setVisibility(View.VISIBLE);
                updateQrDisplay.run();
            }
        });

        editCustomQrInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (isCustomTab[0]) updateQrDisplay.run();
            }
        });

        txtQrClickableLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = txtQrClickableLink.getText().toString().trim();
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://" + url;
                }
                try {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(browserIntent);
                } catch (Exception e) {
                    Toast.makeText(MySelfActivity.this, "Cannot open URL", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnSaveCustomQr.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = editCustomQrInput.getText().toString().trim();
                Store.setCustomQrUrl(MySelfActivity.this, url);
                Toast.makeText(MySelfActivity.this, "Custom QR Code saved permanently!", Toast.LENGTH_SHORT).show();
            }
        });

        btnResetCustomQr.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.setCustomQrUrl(MySelfActivity.this, "");
                editCustomQrInput.setText("");
                Toast.makeText(MySelfActivity.this, "Custom QR reset to default", Toast.LENGTH_SHORT).show();
                updateQrDisplay.run();
            }
        });

        btnCopyQrLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = txtQrClickableLink.getText().toString().trim();
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("QR_Link", url));
                    Toast.makeText(MySelfActivity.this, "Link copied to clipboard!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnShareQrLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = txtQrClickableLink.getText().toString().trim();
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, url);
                startActivity(Intent.createChooser(share, "Share QR Link"));
            }
        });

        btnQrClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        updateQrDisplay.run();
        dialog.show();
    }

    // =========================================================================
    // THREE-DOT PROFILE MANAGEMENT MENU & STITCH EDIT SHEET
    // =========================================================================
    private void openThreeDotMenuDialog() {
        final CharSequence[] options = {
                "✨ Edit Personal Information (Quick Form)",
                "📷 Update Profile Picture",
                "🩺 Edit Medical Information",
                "📞 Edit Emergency Contacts",
                "🎓 Professional & Education",
                "⚙️ Security & Sync Settings"
        };
        new AlertDialog.Builder(this)
                .setTitle("Manage Profile Details")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                openStitchEditProfileSheet();
                                break;
                            case 1:
                                showAvatarOptionsDialog();
                                break;
                            case 2:
                                showEditFieldDialog("allergies");
                                break;
                            case 3:
                                showEditFieldDialog("emergencyName");
                                break;
                            case 4:
                                showEditFieldDialog("profession");
                                break;
                            case 5:
                                startActivity(new Intent(MySelfActivity.this, SettingsActivity.class));
                                break;
                        }
                    }
                })
                .show();
    }

    private void openStitchEditProfileSheet() {
        final MyProfile profile = Store.loadMyProfile(this);
        View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_personal_stitch, null, false);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(sheetView)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        final EditText editName = sheetView.findViewById(R.id.editSheetName);
        final EditText editPhone = sheetView.findViewById(R.id.editSheetPhone);
        final EditText editEmail = sheetView.findViewById(R.id.editSheetEmail);
        final TextView editDob = sheetView.findViewById(R.id.editSheetDob);
        final EditText editEmergency = sheetView.findViewById(R.id.editSheetEmergency);
        View btnClose = sheetView.findViewById(R.id.btnCloseEditSheet);
        View btnSave = sheetView.findViewById(R.id.btnSaveEditSheet);

        String curName = TextUtils.isEmpty(profile.name) ? Store.getProfileName(this) : profile.name;
        editName.setText(curName);
        editPhone.setText(profile.phone);
        editEmail.setText(profile.email);
        final String[] selectedDob = {profile.dob == null ? "" : profile.dob};
        editDob.setText(selectedDob[0].isEmpty() ? "Tap to pick date" : selectedDob[0]);
        editEmergency.setText(profile.emergencyPhone);

        editDob.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(selectedDob[0], new DatePicked() {
                    @Override
                    public void onDate(String dateKey) {
                        selectedDob[0] = dateKey;
                        editDob.setText(dateKey);
                    }
                });
            }
        });

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String n = editName.getText().toString().trim();
                profile.name = n;
                profile.phone = editPhone.getText().toString().trim();
                profile.email = editEmail.getText().toString().trim();
                profile.dob = selectedDob[0];
                profile.emergencyPhone = editEmergency.getText().toString().trim();
                Store.saveMyProfile(MySelfActivity.this, profile);
                if (!n.isEmpty()) {
                    Store.setProfileName(MySelfActivity.this, n);
                }
                lastProfile = profile;
                Reminders.refreshMedicalCard(MySelfActivity.this);
                refreshHeader();
                dialog.dismiss();
                Toast.makeText(MySelfActivity.this, "Personal details updated!", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    private void openSelfQuickAddMenu() {
        final CharSequence[] items = {
                "📝 Add Personal Note",
                "💰 Add Khata Transaction",
                "⏱ Add Expiry Reminder",
                "🛡 Add Family Contact",
                "✉ Write Future Letter"
        };
        new AlertDialog.Builder(this)
                .setTitle("Quick Create")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                Dialogs.note(MySelfActivity.this, null, new Runnable() {
                                    @Override public void run() { refreshHeader(); }
                                });
                                break;
                            case 1:
                                showKhataDialog(null, null);
                                break;
                            case 2:
                                showExpiryDialog(null);
                                break;
                            case 3:
                                showFamilyDialog(null);
                                break;
                            case 4:
                                showLetterDialog();
                                break;
                        }
                    }
                })
                .show();
    }

    private void showThemeChooserDialog() {
        final String[] labels = {"Light Porcelain", "Dark Emerald", "Follow System"};
        final int[] modes = {Theme.LIGHT, Theme.DARK, Theme.SYSTEM};
        new AlertDialog.Builder(this)
                .setTitle("Appearance Mode")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Theme.setMode(MySelfActivity.this, modes[which]);
                        recreate();
                    }
                })
                .show();
    }

    // =========================================================================
    // OCR SCANNER (CAMERA & OCR.SPACE API)
    // =========================================================================
    /**
     * The scanner uploads the photo to a public web service, so it says so once, plainly,
     * before the first scan. The old screen implied everything stayed on the phone.
     */
    private void openOcrScannerFlow() {
        final android.content.SharedPreferences notices =
                getSharedPreferences("cbl_notices", MODE_PRIVATE);
        if (notices.getBoolean("ocr_notice_v1", false)) {
            openOcrPicker();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.ocr_notice_title)
                .setMessage(R.string.ocr_notice_body)
                .setPositiveButton(R.string.ocr_notice_ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        notices.edit().putBoolean("ocr_notice_v1", true).apply();
                        openOcrPicker();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openOcrPicker() {
        final CharSequence[] options = {"📷 Take Photo with Camera", "🖼 Choose from Gallery", "Cancel"};
        new AlertDialog.Builder(this)
                .setTitle("Scan text (online)")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                                    && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERMISSION);
                                return;
                            }
                            launchCameraForOcr();
                        } else if (which == 1) {
                            Intent intent = new Intent(Intent.ACTION_PICK);
                            intent.setType("image/*");
                            startActivityForResult(intent, REQ_GALLERY_OCR);
                        }
                    }
                })
                .show();
    }

    private void launchCameraForOcr() {
        try {
            Intent intent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            startActivityForResult(intent, REQ_CAMERA_OCR);
        } catch (Exception e) {
            Toast.makeText(MySelfActivity.this, "Camera not available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchCameraForOcr();
            } else {
                Toast.makeText(this, "Camera permission needed to scan documents", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void processOcrBitmap(Bitmap bitmap) {
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("OCR Scanner")
                .setMessage("Scanning document & extracting text...\nPlease wait.")
                .setCancelable(false)
                .show();

        OcrHelper.extractText(bitmap, new OcrHelper.OcrCallback() {
            @Override
            public void onSuccess(final String text) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        showOcrResultDialog(text);
                    }
                });
            }

            @Override
            public void onError(final String err) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        new AlertDialog.Builder(MySelfActivity.this)
                                .setTitle("OCR Extraction Error")
                                .setMessage(err)
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
            }
        });
    }

    private void showOcrResultDialog(final String initialText) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_ocr_result, null, false);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        final EditText editOcrText = dialogView.findViewById(R.id.editOcrText);
        final TextView btnOcrCopy = dialogView.findViewById(R.id.btnOcrCopy);
        final TextView btnOcrSaveToNotes = dialogView.findViewById(R.id.btnOcrSaveToNotes);
        final TextView btnOcrSaveAsDoc = dialogView.findViewById(R.id.btnOcrSaveAsDoc);
        final TextView btnOcrScanAnother = dialogView.findViewById(R.id.btnOcrScanAnother);

        editOcrText.setText(initialText);

        btnOcrCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = editOcrText.getText().toString().trim();
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("OCR_Text", text));
                    Toast.makeText(MySelfActivity.this, "Text copied to clipboard!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnOcrSaveToNotes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = editOcrText.getText().toString().trim();
                if (text.isEmpty()) {
                    Toast.makeText(MySelfActivity.this, "Nothing to save", Toast.LENGTH_SHORT).show();
                    return;
                }
                ArrayList<Note> notes = Store.loadNotes(MySelfActivity.this);
                Note n = new Note(Store.newId(), text, System.currentTimeMillis(), System.currentTimeMillis(), false);
                notes.add(0, n);
                Store.saveNotes(MySelfActivity.this, notes);
                DriveSync.scheduleAutoSync(MySelfActivity.this);
                Toast.makeText(MySelfActivity.this, "Saved to My Notes!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                refreshNotes();
            }
        });

        btnOcrSaveAsDoc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = editOcrText.getText().toString().trim();
                if (text.isEmpty()) return;
                try {
                    File docsDir = new File(getFilesDir(), "documents");
                    if (!docsDir.isDirectory()) docsDir.mkdirs();
                    File target = new File(docsDir, "OCR_Doc_" + System.currentTimeMillis() + ".txt");
                    FileOutputStream fos = new FileOutputStream(target);
                    fos.write(text.getBytes());
                    fos.flush();
                    fos.close();
                    Toast.makeText(MySelfActivity.this, "Saved as Document: " + target.getName(), Toast.LENGTH_LONG).show();
                    dialog.dismiss();
                } catch (Exception e) {
                    Toast.makeText(MySelfActivity.this, "Failed to save file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnOcrScanAnother.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openOcrScannerFlow();
            }
        });

        dialog.show();
    }

    // =========================================================================
    // FILE MANAGER (CENTRALIZED ZERO-COPY VIRTUAL STORAGE)
    // =========================================================================
    private void setFmCategory(int cat) {
        fmCurrentCategory = cat;
        if (fmFilterAll != null) fmFilterAll.setBackgroundResource(cat == 0 ? R.drawable.segment_on : R.drawable.pill_outline);
        if (fmFilterDocs != null) fmFilterDocs.setBackgroundResource(cat == 1 ? R.drawable.segment_on : R.drawable.pill_outline);
        if (fmFilterNotes != null) fmFilterNotes.setBackgroundResource(cat == 2 ? R.drawable.segment_on : R.drawable.pill_outline);
        if (fmFilterVoice != null) fmFilterVoice.setBackgroundResource(cat == 3 ? R.drawable.segment_on : R.drawable.pill_outline);
        if (fmFilterImages != null) fmFilterImages.setBackgroundResource(cat == 4 ? R.drawable.segment_on : R.drawable.pill_outline);

        if (fmFilterAll != null) fmFilterAll.setTextColor(getColor(cat == 0 ? R.color.on_primary : R.color.text_secondary));
        if (fmFilterDocs != null) fmFilterDocs.setTextColor(getColor(cat == 1 ? R.color.on_primary : R.color.text_secondary));
        if (fmFilterNotes != null) fmFilterNotes.setTextColor(getColor(cat == 2 ? R.color.on_primary : R.color.text_secondary));
        if (fmFilterVoice != null) fmFilterVoice.setTextColor(getColor(cat == 3 ? R.color.on_primary : R.color.text_secondary));
        if (fmFilterImages != null) fmFilterImages.setTextColor(getColor(cat == 4 ? R.color.on_primary : R.color.text_secondary));

        refreshFileManager();
    }

    private void refreshFileManager() {
        if (containerFmList == null) return;
        containerFmList.removeAllViews();

        String q = (editFmSearch != null ? editFmSearch.getText().toString().trim().toLowerCase(Locale.ENGLISH) : "");
        int totalShown = 0;

        // 1. Documents (cat == 0 || cat == 1)
        if (fmCurrentCategory == 0 || fmCurrentCategory == 1) {
            File docsDir = new File(getFilesDir(), "documents");
            if (docsDir.isDirectory()) {
                File[] files = docsDir.listFiles();
                if (files != null) {
                    for (final File f : files) {
                        if (f.isFile() && (q.isEmpty() || f.getName().toLowerCase(Locale.ENGLISH).contains(q))) {
                            totalShown++;
                            addFmItemView("📁", f.getName(), (f.length() / 1024) + " KB • Document", new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    startActivity(new Intent(MySelfActivity.this, DocumentsActivity.class));
                                }
                            }, new Runnable() {
                                @Override public void run() {
                                    f.delete();
                                    refreshFileManager();
                                }
                            });
                        }
                    }
                }
            }
        }

        // 2. Notes (cat == 0 || cat == 2)
        if (fmCurrentCategory == 0 || fmCurrentCategory == 2) {
            final ArrayList<Note> notes = Store.loadNotes(this);
            for (int i = 0; i < notes.size(); i++) {
                final Note n = notes.get(i);
                final int pos = i;
                if (q.isEmpty() || n.text.toLowerCase(Locale.ENGLISH).contains(q)) {
                    totalShown++;
                    String title = n.text.split("\n")[0];
                    if (title.length() > 40) title = title.substring(0, 40) + "...";
                    String date = Dates.display(Dates.key(new Date(n.updatedAt)));
                    addFmItemView("📝", title, date + " • Written Note", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Dialogs.note(MySelfActivity.this, n, new Runnable() {
                                @Override public void run() { refreshFileManager(); }
                            });
                        }
                    }, new Runnable() {
                        @Override public void run() {
                            notes.remove(pos);
                            Store.saveNotes(MySelfActivity.this, notes);
                            refreshFileManager();
                        }
                    });
                }
            }
        }

        // 3. Voice Memos (cat == 0 || cat == 3)
        if (fmCurrentCategory == 0 || fmCurrentCategory == 3) {
            final ArrayList<Store.VoiceNote> vns = Store.loadVoiceNotes(this);
            for (int i = 0; i < vns.size(); i++) {
                final Store.VoiceNote vn = vns.get(i);
                final int pos = i;
                if (q.isEmpty() || vn.title.toLowerCase(Locale.ENGLISH).contains(q)) {
                    totalShown++;
                    String date = Dates.display(Dates.key(new Date(vn.createdAt)));
                    addFmItemView("🎙", vn.title, vn.durationSec + "s • " + date + " • Audio Memo", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            openVoiceNotesDialog();
                        }
                    }, new Runnable() {
                        @Override public void run() {
                            vns.remove(pos);
                            Store.saveVoiceNotes(MySelfActivity.this, vns);
                            refreshFileManager();
                        }
                    });
                }
            }
        }

        // 4. Media / Photos (cat == 0 || cat == 4)
        if (fmCurrentCategory == 0 || fmCurrentCategory == 4) {
            String avPath = Store.getProfileAvatarPath(this);
            if (!avPath.isEmpty()) {
                final File avFile = new File(avPath);
                if (avFile.exists() && (q.isEmpty() || avFile.getName().toLowerCase(Locale.ENGLISH).contains(q))) {
                    totalShown++;
                    addFmItemView("🖼", "Profile Avatar Image", (avFile.length() / 1024) + " KB • Photo", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            showAvatarOptionsDialog();
                        }
                    }, new Runnable() {
                        @Override public void run() {
                            avFile.delete();
                            Store.setProfileAvatarPath(MySelfActivity.this, "");
                            refreshFileManager();
                        }
                    });
                }
            }
        }

        if (txtFmEmpty != null) {
            txtFmEmpty.setVisibility(totalShown == 0 ? View.VISIBLE : View.GONE);
            if (totalShown == 0) containerFmList.addView(txtFmEmpty);
        }
    }

    private void addFmItemView(String icon, String title, String sub, View.OnClickListener click, final Runnable onDelete) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        if (click != null) row.setOnClickListener(click);

        TextView ic = new TextView(this);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        ic.setBackgroundResource(R.drawable.quick_tool_badge);
        ic.setGravity(Gravity.CENTER);
        ic.setText(icon);
        ic.setTextSize(16);
        row.addView(ic);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        textCol.setLayoutParams(tlp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(getColor(R.color.text));
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(t);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(getColor(R.color.text_secondary));
        s.setTextSize(11.5f);
        textCol.addView(s);

        row.addView(textCol);

        if (onDelete != null) {
            TextView del = new TextView(this);
            del.setText("✕");
            del.setTextColor(getColor(R.color.danger));
            del.setTextSize(15);
            del.setPadding(dp(8), dp(4), dp(8), dp(4));
            del.setClickable(true);
            del.setFocusable(true);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(MySelfActivity.this)
                            .setTitle("Delete Record")
                            .setMessage("Are you sure you want to delete this file?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface dialog, int which) {
                                    onDelete.run();
                                }
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            });
            row.addView(del);
        }

        containerFmList.addView(row);
    }

    private void generateQrFromInput() {
        if (editQrInput == null) return;
        String text = editQrInput.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "Please enter a URL or text", Toast.LENGTH_SHORT).show();
            return;
        }
        currentQrLink = text;
        Bitmap qrBitmap = QrGenerator.encode(text, dp(200));
        if (qrBitmap != null) {
            imgQrCode.setImageBitmap(qrBitmap);
            panelQrPreview.setVisibility(View.VISIBLE);
        } else {
            Toast.makeText(this, "Unable to generate QR Code", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyQrLinkToClipboard() {
        if (currentQrLink.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Link", currentQrLink));
            Toast.makeText(this, "Link copied to clipboard!", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareQrLink() {
        if (currentQrLink.isEmpty()) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, currentQrLink);
        startActivity(Intent.createChooser(send, "Share Link"));
    }

    private void openVoiceNotesDialog() {
        final ArrayList<Store.VoiceNote> voiceNotes = Store.loadVoiceNotes(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_voice_notes, null, false);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        final TextView txtTimer = dialogView.findViewById(R.id.txtVoiceRecordTimer);
        final TextView btnRecord = dialogView.findViewById(R.id.btnRecordVoice);
        final LinearLayout listContainer = dialogView.findViewById(R.id.voiceNotesListContainer);
        final TextView txtEmpty = dialogView.findViewById(R.id.txtVoiceNotesEmpty);
        final View closeBtn = dialogView.findViewById(R.id.btnCloseVoiceDialog);

        final Handler timerHandler = new Handler(Looper.getMainLooper());
        final Runnable timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isVoiceRecording) {
                    long elapsed = (System.currentTimeMillis() - voiceRecordStart) / 1000;
                    long min = elapsed / 60;
                    long sec = elapsed % 60;
                    txtTimer.setText(String.format(Locale.US, "%02d:%02d", min, sec));
                    timerHandler.postDelayed(this, 500);
                }
            }
        };

        final Runnable renderList = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                if (voiceNotes.isEmpty()) {
                    txtEmpty.setVisibility(View.VISIBLE);
                } else {
                    txtEmpty.setVisibility(View.GONE);
                    for (final Store.VoiceNote vn : voiceNotes) {
                        LinearLayout row = new LinearLayout(MySelfActivity.this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, dp(6), 0, dp(6));

                        final TextView playBtn = new TextView(MySelfActivity.this);
                        playBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
                        playBtn.setBackgroundResource(R.drawable.quick_tool_badge);
                        playBtn.setGravity(Gravity.CENTER);
                        playBtn.setText("▶");
                        playBtn.setTextColor(getColor(R.color.primary));
                        playBtn.setTextSize(12);
                        playBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                playVoiceNote(vn.path, playBtn);
                            }
                        });
                        row.addView(playBtn);

                        LinearLayout infoCol = new LinearLayout(MySelfActivity.this);
                        infoCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        ip.leftMargin = dp(8);
                        infoCol.setLayoutParams(ip);

                        TextView title = new TextView(MySelfActivity.this);
                        title.setText(vn.title);
                        title.setTextColor(getColor(R.color.text));
                        title.setTextSize(13);
                        title.setTypeface(null, Typeface.BOLD);
                        infoCol.addView(title);

                        TextView sub = new TextView(MySelfActivity.this);
                        sub.setText(Dates.display(Dates.key(new Date(vn.createdAt))) + " • " + vn.durationSec + "s");
                        sub.setTextColor(getColor(R.color.text_secondary));
                        sub.setTextSize(11);
                        infoCol.addView(sub);

                        row.addView(infoCol);

                        TextView renameBtn = new TextView(MySelfActivity.this);
                        renameBtn.setText("Rename");
                        renameBtn.setTextColor(getColor(R.color.primary));
                        renameBtn.setTextSize(11.5f);
                        renameBtn.setPadding(dp(6), dp(4), dp(6), dp(4));
                        final Runnable selfRefresh = this;
                        renameBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                showRenameVoiceDialog(vn, selfRefresh);
                            }
                        });
                        row.addView(renameBtn);

                        TextView delBtn = new TextView(MySelfActivity.this);
                        delBtn.setText("✕");
                        delBtn.setTextColor(getColor(R.color.danger));
                        delBtn.setTextSize(13);
                        delBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
                        delBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                voiceNotes.remove(vn);
                                Store.saveVoiceNotes(MySelfActivity.this, voiceNotes);
                                if (voicePlayer != null) {
                                    try { voicePlayer.stop(); voicePlayer.release(); } catch(Exception ignored) {}
                                    voicePlayer = null;
                                }
                                selfRefresh.run();
                            }
                        });
                        row.addView(delBtn);

                        listContainer.addView(row);
                    }
                }
            }
        };

        btnRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_RECORD_VOICE);
                    return;
                }
                if (!isVoiceRecording) {
                    // Start Recording
                    try {
                        File dir = new File(getFilesDir(), "voice_notes");
                        if (!dir.exists()) dir.mkdirs();
                        voiceRecordFile = new File(dir, "vn_" + System.currentTimeMillis() + ".m4a");
                        voiceRecorder = new android.media.MediaRecorder();
                        voiceRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
                        voiceRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                        voiceRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                        voiceRecorder.setOutputFile(voiceRecordFile.getAbsolutePath());
                        voiceRecorder.prepare();
                        voiceRecorder.start();
                        isVoiceRecording = true;
                        voiceRecordStart = System.currentTimeMillis();
                        btnRecord.setText("■ Stop Recording");
                        btnRecord.setBackgroundResource(R.drawable.card_warning_soft);
                        timerHandler.post(timerRunnable);
                    } catch (Exception e) {
                        Warn.log("startVoiceRecording", e);
                        Toast.makeText(MySelfActivity.this, "Failed to start recording", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // Stop Recording
                    try {
                        voiceRecorder.stop();
                        voiceRecorder.release();
                        voiceRecorder = null;
                    } catch (Exception ignored) {}
                    isVoiceRecording = false;
                    btnRecord.setText("● Record Voice Note");
                    btnRecord.setBackgroundResource(R.drawable.btn_primary);
                    final int duration = (int) Math.max(1, (System.currentTimeMillis() - voiceRecordStart) / 1000);
                    txtTimer.setText("00:00");

                    // Prompt title to save
                    final EditText input = new EditText(MySelfActivity.this);
                    input.setText("Voice Note " + Dates.display(Dates.today()));
                    new AlertDialog.Builder(MySelfActivity.this)
                            .setTitle("Save Voice Note")
                            .setView(input)
                            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int which) {
                                    String title = input.getText().toString().trim();
                                    if (title.isEmpty()) title = "Voice Note " + Dates.today();
                                    Store.VoiceNote vn = new Store.VoiceNote(Store.newId(), title, voiceRecordFile.getAbsolutePath(), duration, System.currentTimeMillis());
                                    voiceNotes.add(0, vn);
                                    Store.saveVoiceNotes(MySelfActivity.this, voiceNotes);
                                    renderList.run();
                                }
                            })
                            .setNegativeButton("Discard", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int which) {
                                    if (voiceRecordFile != null && voiceRecordFile.exists()) voiceRecordFile.delete();
                                }
                            })
                            .show();
                }
            }
        });

        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isVoiceRecording && voiceRecorder != null) {
                    try { voiceRecorder.stop(); voiceRecorder.release(); } catch(Exception ignored) {}
                    isVoiceRecording = false;
                }
                if (voicePlayer != null) {
                    try { voicePlayer.stop(); voicePlayer.release(); } catch(Exception ignored) {}
                    voicePlayer = null;
                }
                dialog.dismiss();
            }
        });

        renderList.run();
        dialog.show();
    }

    private void playVoiceNote(String path, final TextView playBtn) {
        try {
            if (voicePlayer != null) {
                voicePlayer.stop();
                voicePlayer.release();
                voicePlayer = null;
                playBtn.setText("▶");
                return;
            }
            voicePlayer = new android.media.MediaPlayer();
            voicePlayer.setDataSource(path);
            voicePlayer.prepare();
            voicePlayer.start();
            playBtn.setText("■");
            voicePlayer.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(android.media.MediaPlayer mp) {
                    playBtn.setText("▶");
                    try { mp.release(); } catch(Exception ignored) {}
                    voicePlayer = null;
                }
            });
        } catch (Exception e) {
            Warn.log("playVoiceNote", e);
            playBtn.setText("▶");
            Toast.makeText(this, "Unable to play audio", Toast.LENGTH_SHORT).show();
        }
    }

    private void showRenameVoiceDialog(final Store.VoiceNote vn, final Runnable onRenamed) {
        final EditText input = new EditText(this);
        input.setText(vn.title);
        new AlertDialog.Builder(this)
                .setTitle("Rename Voice Note")
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String t = input.getText().toString().trim();
                        if (!t.isEmpty()) {
                            vn.title = t;
                            Store.saveVoiceNotes(MySelfActivity.this, Store.loadVoiceNotes(MySelfActivity.this));
                            if (onRenamed != null) onRenamed.run();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Renders the 4 modern collapsible sub-accordions (Basic, Medical, Emergency, Professional).
     * Strictly enforces the user rule "yes 1 waqt ma 1":
     * expanding one accordion automatically collapses all other 3.
     */
    private void renderPersonalAccordions() {
        if (accordionCardsContainer == null) return;
        accordionCardsContainer.removeAllViews();
        final MyProfile profile = Store.loadMyProfile(this);

        final String[][] groups = {
                {"name", "dob", "bloodGroup", "phone", "email", "address"},
                {"doctorName", "doctorPhone", "allergies", "medicines"},
                {"emergencyName", "emergencyPhone"},
                {"profession", "education"}
        };
        final String[] groupTitles = {
                "Basic Information",
                "Medical Information",
                "Emergency Contacts",
                "Professional & Education"
        };
        final String[] groupSubs = {
                "Personal details and contact information",
                "Health information and medical records",
                "People to contact in an emergency",
                "Career and education details"
        };
        final int[] groupIcons = {
                R.drawable.ic_profile,
                R.drawable.ic_cat_heart,
                R.drawable.ic_cat_mobile,
                R.drawable.ic_cat_book
        };

        for (int i = 0; i < groups.length; i++) {
            final int index = i;
            final boolean isExpanded = (expandedAccordionIndex == index);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.card_accordion);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            card.setLayoutParams(lp);

            // Header Row
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setClickable(true);
            header.setFocusable(true);

            ImageView icon = new ImageView(this);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
            icon.setBackgroundResource(R.drawable.avatar_initials_bg);
            icon.setPadding(dp(7), dp(7), dp(7), dp(7));
            icon.setImageResource(groupIcons[i]);
            icon.setColorFilter(getColor(R.color.primary));
            header.addView(icon);

            LinearLayout titleBox = new LinearLayout(this);
            titleBox.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(10);
            titleBox.setLayoutParams(tlp);

            TextView tTitle = new TextView(this);
            tTitle.setText(groupTitles[i]);
            tTitle.setTextColor(getColor(R.color.text));
            tTitle.setTextSize(13f);
            tTitle.setTypeface(Typeface.DEFAULT_BOLD);
            titleBox.addView(tTitle);

            TextView tSub = new TextView(this);
            tSub.setText(groupSubs[i]);
            tSub.setTextColor(getColor(R.color.text_secondary));
            tSub.setTextSize(10.5f);
            titleBox.addView(tSub);

            header.addView(titleBox);

            TextView chevron = new TextView(this);
            chevron.setText(isExpanded ? "^" : "v");
            chevron.setTextColor(getColor(R.color.text_tertiary));
            chevron.setTextSize(13f);
            chevron.setTypeface(Typeface.DEFAULT_BOLD);
            header.addView(chevron);

            card.addView(header);

            header.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // "yes 1 waqt ma 1"
                    if (expandedAccordionIndex == index) {
                        expandedAccordionIndex = -1;
                    } else {
                        expandedAccordionIndex = index;
                    }
                    renderPersonalAccordions();
                }
            });

            // Expanded Body: key-value rows
            if (isExpanded) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
                div.setBackgroundColor(getColor(R.color.divider));
                div.setAlpha(0.6f);
                LinearLayout.LayoutParams dlp = (LinearLayout.LayoutParams) div.getLayoutParams();
                dlp.topMargin = dp(10);
                dlp.bottomMargin = dp(6);
                card.addView(div);

                for (final String key : groups[i]) {
                    final String val = valueOf(profile, key).trim();
                    final String label = keyLabel(key);

                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, dp(6), 0, dp(6));
                    row.setClickable(true);
                    row.setFocusable(true);

                    TextView lblView = new TextView(this);
                    lblView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    lblView.setText(label);
                    lblView.setTextColor(getColor(R.color.text_secondary));
                    lblView.setTextSize(12f);
                    row.addView(lblView);

                    TextView valView = new TextView(this);
                    valView.setText(val.isEmpty() ? "+ Add" : val);
                    valView.setTextColor(getColor(val.isEmpty() ? R.color.primary : R.color.text));
                    valView.setTextSize(12f);
                    if (!val.isEmpty()) {
                        valView.setTypeface(Typeface.DEFAULT_BOLD);
                    }
                    row.addView(valView);

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showEditFieldDialog(key);
                        }
                    });

                    card.addView(row);
                }
            }

            accordionCardsContainer.addView(card);
        }
    }

    /** Consolidated modern cards: Personal, Medical & Emergency, and Professional. */
    private void buildTiles() {
        detailTiles.removeAllViews();
        if (lastProfile == null) {
            return;
        }

        // Section 1: Personal Profile
        String[] personalKeys = {"name", "dob", "bloodGroup", "phone", "email", "address"};
        View personalCard = buildGroupCard(
                "Personal Information",
                "Manage your basic identity & contact details",
                personalKeys,
                lastProfile);
        if (personalCard != null) {
            detailTiles.addView(personalCard);
        }

        // Section 2: Medical & Emergency
        String[] medicalKeys = {"emergencyName", "emergencyPhone", "doctorName", "doctorPhone", "allergies", "medicines"};
        View medicalCard = buildGroupCard(
                "Medical & Emergency",
                "Lifesaving details for urgent medical care",
                medicalKeys,
                lastProfile);
        if (medicalCard != null) {
            detailTiles.addView(medicalCard);
        }

        // Section 3: Professional & Background
        String[] profKeys = {"profession", "education"};
        View profCard = buildGroupCard(
                "Professional & Education",
                "Career and educational background",
                profKeys,
                lastProfile);
        if (profCard != null) {
            detailTiles.addView(profCard);
        }

        boolean nothing = (personalCard == null && medicalCard == null && profCard == null) && !tileFilter.isEmpty();
        selfSearchEmpty.setVisibility(nothing ? View.VISIBLE : View.GONE);
        if (nothing) {
            selfSearchEmpty.setText(getString(R.string.myself_search_empty,
                    selfSearch.getText().toString().trim()));
        }
    }

    private View buildGroupCard(String title, String subtitle, String[] keys, final MyProfile profile) {
        ArrayList<String> matchingKeys = new ArrayList<>();
        for (String k : keys) {
            String val = valueOf(profile, k).trim();
            String lbl = keyLabel(k);
            if (tileFilter.isEmpty()
                    || val.toLowerCase(Locale.ENGLISH).contains(tileFilter)
                    || lbl.toLowerCase(Locale.ENGLISH).contains(tileFilter)) {
                matchingKeys.add(k);
            }
        }
        if (matchingKeys.isEmpty()) {
            return null;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card_bg_v2);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dp(12);
        card.setLayoutParams(cardParams);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView headerTitle = new TextView(this);
        headerTitle.setText(title);
        headerTitle.setTextColor(getColor(R.color.text));
        headerTitle.setTextSize(15f);
        headerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(headerTitle);

        TextView headerSub = new TextView(this);
        headerSub.setText(subtitle);
        headerSub.setTextColor(getColor(R.color.text_secondary));
        headerSub.setTextSize(11.5f);
        card.addView(headerSub);

        View divider = new View(this);
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divParams.topMargin = dp(10);
        divParams.bottomMargin = dp(4);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(getColor(R.color.divider));
        card.addView(divider);

        for (int i = 0; i < matchingKeys.size(); i++) {
            final String k = matchingKeys.get(i);
            String val = valueOf(profile, k).trim();
            String lbl = keyLabel(k);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(9), dp(4), dp(9));
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackgroundResource(R.drawable.btn_soft);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(5);
            row.setLayoutParams(rowParams);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colParams.leftMargin = dp(8);
            textCol.setLayoutParams(colParams);

            TextView labelView = new TextView(this);
            labelView.setText(lbl);
            labelView.setTextColor(getColor(R.color.text_secondary));
            labelView.setTextSize(11.5f);
            textCol.addView(labelView);

            TextView valView = new TextView(this);
            boolean empty = val.isEmpty();
            valView.setText(empty ? "Tap to add" : val);
            valView.setTextColor(getColor(empty ? R.color.text_tertiary : R.color.text));
            valView.setTextSize(14f);
            valView.setTypeface(null, empty ? Typeface.NORMAL : Typeface.BOLD);
            textCol.addView(valView);

            row.addView(textCol);

            TextView chevron = new TextView(this);
            chevron.setText("›");
            chevron.setTextColor(getColor(R.color.primary));
            chevron.setTextSize(18f);
            chevron.setPadding(dp(8), 0, dp(12), 0);
            row.addView(chevron);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEditFieldDialog(k);
                }
            });

            card.addView(row);
        }

        return card;
    }

    private void showEditFieldDialog(final String key) {
        final MyProfile profile = Store.loadMyProfile(this);
        if ("dob".equals(key)) {
            pickDate(profile.dob, new DatePicked() {
                @Override
                public void onDate(String dateKey) {
                    profile.dob = dateKey;
                    Store.saveMyProfile(MySelfActivity.this, profile);
                    lastProfile = profile;
                    refreshHeader();
                    buildTiles();
                }
            });
            return;
        }
        if ("bloodGroup".equals(key)) {
            boolean canClear = !TextUtils.isEmpty(profile.bloodGroup);
            String[] choices = canClear
                    ? Arrays.copyOf(BLOOD_GROUPS, BLOOD_GROUPS.length + 1)
                    : BLOOD_GROUPS;
            if (canClear) {
                choices[BLOOD_GROUPS.length] = getString(R.string.myself_not_set);
            }
            final int clearAt = canClear ? BLOOD_GROUPS.length : -1;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.myself_choose_blood)
                    .setItems(choices, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            profile.bloodGroup = which == clearAt ? "" : BLOOD_GROUPS[which];
                            Store.saveMyProfile(MySelfActivity.this, profile);
                            lastProfile = profile;
                            refreshHeader();
                            buildTiles();
                        }
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            return;
        }

        final EditText input = new EditText(this);
        input.setInputType(inputTypeFor(key));
        input.setText(valueOf(profile, key));
        input.setSelection(input.getText().length());
        input.setHint("Enter " + keyLabel(key));

        FrameLayout container = new FrameLayout(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(20);
        params.rightMargin = dp(20);
        params.topMargin = dp(8);
        input.setLayoutParams(params);
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Edit " + keyLabel(key))
                .setView(container)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        setValue(profile, key, input.getText().toString().trim());
                        Store.saveMyProfile(MySelfActivity.this, profile);
                        if ("name".equals(key) && !profile.name.isEmpty()) {
                            Store.setProfileName(MySelfActivity.this, profile.name);
                        }
                        lastProfile = profile;
                        Reminders.refreshMedicalCard(MySelfActivity.this);
                        refreshHeader();
                        buildTiles();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openDetail(String key) {
        showEditFieldDialog(key);
    }

    private void updateMeter(int filled, int total) {
        meterCount.setText(getString(R.string.myself_meter_count, filled, total));
        meterFraction = total == 0 ? 0f : (float) filled / total;
        applyMeterWidth(meterTrack.getWidth());
    }

    private void applyMeterWidth(int trackWidth) {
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
                addNotesBlock();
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
                        // "Not set" is offered only once a group is chosen, so the list never leads
                        // with a row that changes nothing.
                        boolean canClear = !bloodValue.isEmpty();
                        String[] choices = canClear
                                ? Arrays.copyOf(BLOOD_GROUPS, BLOOD_GROUPS.length + 1)
                                : BLOOD_GROUPS;
                        if (canClear) {
                            choices[BLOOD_GROUPS.length] = getString(R.string.myself_not_set);
                        }
                        final int clearAt = canClear ? BLOOD_GROUPS.length : -1;
                        new AlertDialog.Builder(MySelfActivity.this)
                                .setTitle(R.string.myself_choose_blood)
                                .setItems(choices, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        showBlood(which == clearAt ? "" : BLOOD_GROUPS[which]);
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

    private void addNotesBlock() {
        LinearLayout header = new LinearLayout(this);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.topMargin = dp(12);
        header.setLayoutParams(headerParams);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        notesCaption = new TextView(this);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        notesCaption.setLayoutParams(captionParams);
        notesCaption.setTextColor(getColor(R.color.text_secondary));
        notesCaption.setTextSize(11f);
        notesCaption.setTypeface(null, Typeface.BOLD);
        header.addView(notesCaption);

        TextView add = new TextView(this);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        add.setLayoutParams(addParams);
        add.setBackgroundResource(R.drawable.btn_soft);
        add.setPadding(dp(12), 0, dp(12), 0);
        add.setGravity(Gravity.CENTER);
        add.setText(R.string.notes_add);
        add.setTextColor(getColor(R.color.primary));
        add.setTextSize(11f);
        add.setTypeface(null, Typeface.BOLD);
        add.setClickable(true);
        add.setFocusable(true);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.note(MySelfActivity.this, null, new Runnable() {
                    @Override
                    public void run() {
                        refreshNotes();
                    }
                });
            }
        });
        header.addView(add);
        detailsForm.addView(header);

        notesColumn = new LinearLayout(this);
        LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        columnParams.topMargin = dp(5);
        notesColumn.setLayoutParams(columnParams);
        notesColumn.setOrientation(LinearLayout.VERTICAL);
        detailsForm.addView(notesColumn);

        notesEmpty = new TextView(this);
        LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        emptyParams.topMargin = dp(5);
        notesEmpty.setLayoutParams(emptyParams);
        notesEmpty.setText(R.string.notes_empty);
        notesEmpty.setTextColor(getColor(R.color.text_tertiary));
        notesEmpty.setTextSize(12f);
        detailsForm.addView(notesEmpty);

        refreshNotes();
    }

    private void refreshNotes() {
        if (notesColumn == null) {
            return;
        }
        ArrayList<Note> notes = Store.loadNotes(this);
        Collections.sort(notes, new Comparator<Note>() {
            @Override
            public int compare(Note a, Note b) {
                return Note.compareDisplayOrder(a, b);
            }
        });
        notesCaption.setText(notes.isEmpty() ? getString(R.string.notes_title)
                : getString(R.string.myself_notes_caption,
                        getResources().getQuantityString(R.plurals.notes_count,
                                notes.size(), notes.size())));
        notesColumn.removeAllViews();
        notesEmpty.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
        for (Note note : notes) {
            notesColumn.addView(Rows.note(this, note, new Runnable() {
                @Override
                public void run() {
                    refreshNotes();
                }
            }));
        }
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
                showBlood(profile.bloodGroup);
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
        // A card that is already showing has to follow the fields it was built from.
        Reminders.refreshMedicalCard(this);
        Toast.makeText(this, R.string.myself_saved, Toast.LENGTH_SHORT).show();
        show(VIEW_HUB);
    }

    private void showBlood(String group) {
        bloodValue = group == null ? "" : group;
        if (pickerBlood != null) {
            pickerBlood.setText(bloodValue.isEmpty() ? getString(R.string.myself_not_set) : bloodValue);
            pickerBlood.setTextColor(getColor(bloodValue.isEmpty() ? R.color.text_tertiary : R.color.text));
        }
    }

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

    // ------------------------------------------------------ lock screen medical card

    private void buildMedical() {
        boolean on = Store.isMedicalCardOn(this);
        medicalState.setText(on ? R.string.settings_alerts_on : R.string.settings_alerts_off);
        medicalState.setTextColor(getColor(on ? R.color.primary : R.color.text_secondary));
        String body = Reminders.medicalText(this, Store.loadMyProfile(this));
        medicalPreview.setText(body.isEmpty() ? getString(R.string.medical_nothing) : body);
        medicalPreview.setTextColor(getColor(body.isEmpty() ? R.color.text_secondary : R.color.text));
        medicalAlerts.setVisibility(Reminders.canPost(this) ? View.GONE : View.VISIBLE);
    }

    private void setMedicalCard(boolean on) {
        Store.setMedicalCardOn(this, on);
        Reminders.refreshMedicalCard(this);
        buildMedical();
    }

    private void copyMedicalText() {
        String body = Reminders.medicalText(this, Store.loadMyProfile(this));
        if (body.isEmpty()) {
            Toast.makeText(this, R.string.medical_nothing, Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Warn.log("MySelfActivity.copyMedicalText", new IllegalStateException("no clipboard"));
            return;
        }
        clipboard.setPrimaryClip(
                ClipData.newPlainText(getString(R.string.medical_notify_title), body));
        Toast.makeText(this, R.string.medical_copied, Toast.LENGTH_SHORT).show();
    }

    private void openMedicalSettings() {
        Intent settings = new Intent(Settings.ACTION_SETTINGS);
        settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(settings);
            Toast.makeText(this, R.string.medical_open_settings, Toast.LENGTH_LONG).show();
        } catch (Exception failure) {
            Warn.log("MySelfActivity.openMedicalSettings.settings", failure);
            Toast.makeText(this, R.string.event_alert_no_screen, Toast.LENGTH_SHORT).show();
        }
    }
    // ----------------------------------------------------------------- khata

    private void buildKhata() {
        new KhataSection(this).buildKhata();
    }

    private void showKhataDialog(String presetPerson, KhataEntry existing) {
        new KhataSection(this).showKhataDialog(presetPerson, existing);
    }

    private KhataSection.Totals khataTotals() {
        return new KhataSection(this).khataTotals();
    }

    private String money(long value) {
        return new KhataSection(this).money(value);
    }
    // ------------------------------------------------------- expiry, family, letters

    private void buildExpiry() {
        new SelfPanels(this).buildExpiry();
    }

    private void buildFamily() {
        new SelfPanels(this).buildFamily();
    }

    private void buildLetters() {
        new SelfPanels(this).buildLetters();
    }

    private void showExpiryDialog(Expiry existing) {
        new SelfPanels(this).showExpiryDialog(existing);
    }

    private void showFamilyDialog(RescueItem existing) {
        new SelfPanels(this).showFamilyDialog(existing);
    }

    private void showLetterDialog() {
        new SelfPanels(this).showLetterDialog();
    }

    // ------------------------------------------------- parts the three panels share

    void confirmRemove(String title, String message, Runnable action) {
        Dialogs.confirm(this, title, message, getString(R.string.delete), action);
    }

    final class Row {
        final LinearLayout shell;
        final TextView title;
        final TextView meta;

        Row(String titleText, String metaText) {
            shell = new LinearLayout(MySelfActivity.this);
            shell.setOrientation(LinearLayout.HORIZONTAL);
            shell.setGravity(Gravity.CENTER_VERTICAL);
            shell.setBackgroundResource(R.drawable.row_card_bg);
            shell.setPadding(dp(12), dp(11), dp(12), dp(11));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            shell.setLayoutParams(lp);

            LinearLayout col = new LinearLayout(MySelfActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            col.setLayoutParams(clp);

            title = new TextView(MySelfActivity.this);
            title.setText(titleText);
            title.setTextSize(13.5f);
            title.setTextColor(getColor(R.color.text));
            title.setTypeface(null, Typeface.BOLD);
            col.addView(title);

            meta = new TextView(MySelfActivity.this);
            meta.setText(metaText);
            meta.setTextSize(11.5f);
            meta.setTextColor(getColor(R.color.text_secondary));
            col.addView(meta);

            shell.addView(col);
        }

        void metaColor(int colorRes) {
            meta.setTextColor(getColor(colorRes));
        }

        void trailing(String text) {
            addTrailing(text, false, null);
        }

        void trailingAction(String text, View.OnClickListener onClick) {
            addTrailing(text, true, onClick);
        }

        private void addTrailing(String text, boolean action, View.OnClickListener onClick) {
            TextView trailing = new TextView(MySelfActivity.this);
            trailing.setText(text);
            trailing.setTextSize(12f);
            trailing.setTextColor(getColor(action ? R.color.primary : R.color.text_tertiary));
            trailing.setTypeface(null, Typeface.BOLD);
            trailing.setPadding(dp(10), dp(6), dp(2), dp(6));
            if (onClick != null) {
                trailing.setClickable(true);
                trailing.setFocusable(true);
                trailing.setOnClickListener(onClick);
            }
            shell.addView(trailing);
        }
    }

    final class Form {
        final LinearLayout shell;

        Form() {
            shell = new LinearLayout(MySelfActivity.this);
            shell.setOrientation(LinearLayout.VERTICAL);
            shell.setPadding(dp(20), dp(10), dp(20), dp(10));
        }

        EditText field(int labelRes, int hintRes, int inputType, boolean multiline) {
            caption(labelRes);
            EditText input = new EditText(MySelfActivity.this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(4);
            input.setLayoutParams(params);
            input.setBackgroundResource(R.drawable.input_bg_v2);
            input.setPadding(dp(12), dp(11), dp(12), dp(11));
            input.setTextColor(getColor(R.color.text));
            input.setHintTextColor(getColor(R.color.text_tertiary));
            input.setHint(hintRes);
            input.setTextSize(13.5f);
            input.setInputType(inputType);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            if (multiline) {
                input.setMinLines(2);
                input.setMaxLines(4);
                input.setGravity(Gravity.TOP | Gravity.START);
            } else {
                input.setMaxLines(1);
                input.setSingleLine(true);
            }
            shell.addView(input);
            return input;
        }

        TextView choice(int labelRes, String value) {
            caption(labelRes);
            TextView choice = new TextView(MySelfActivity.this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(4);
            choice.setLayoutParams(params);
            choice.setBackgroundResource(R.drawable.input_bg_v2);
            choice.setPadding(dp(12), dp(14), dp(12), dp(14));
            choice.setText(value);
            choice.setTextColor(getColor(R.color.text));
            choice.setTextSize(13.5f);
            choice.setClickable(true);
            choice.setFocusable(true);
            shell.addView(choice);
            return choice;
        }

        private void caption(int labelRes) {
            TextView caption = new TextView(MySelfActivity.this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(10);
            caption.setLayoutParams(params);
            caption.setText(labelRes);
            caption.setTextColor(getColor(R.color.text_secondary));
            caption.setTextSize(11f);
            caption.setTypeface(null, Typeface.BOLD);
            shell.addView(caption);
        }
    }

    View groupHeading(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(11f);
        v.setTextColor(getColor(R.color.primary));
        v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, dp(12), 0, dp(4));
        return v;
    }

    static String firstLine(String text) {
        if (text == null) return "";
        int i = text.indexOf('\n');
        return i >= 0 ? text.substring(0, i).trim() : text.trim();
    }

    interface KindPicked {
        void onKind(int index);
    }

    void pickKind(String[] kinds, final TextView show, final KindPicked picked) {
        final String[] labels = new String[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            labels[i] = rescueKindLabel(kinds[i]);
        }
        new AlertDialog.Builder(this)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        picked.onKind(which);
                        show.setText(labels[which]);
                    }
                })
                .show();
    }

    private String rescueKindLabel(String kind) {
        return RescueItem.kindLabel(this, kind);
    }

    void focusDialog(AlertDialog dialog, EditText first) {
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        first.requestFocus();
    }

    interface DatePicked {
        void onDate(String key);
    }

    void pickDate(String current, final DatePicked callback) {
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

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
