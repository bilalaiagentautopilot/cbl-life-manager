package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** Shows what was recently deleted and lets the user put it back or drop it for good. */
public class TrashActivity extends Activity {

    private LinearLayout list;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trash);

        ((TextView) findViewById(R.id.topTitle)).setText(R.string.trash_title);
        ((TextView) findViewById(R.id.topSubtitle)).setText(R.string.trash_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        list = findViewById(R.id.trashList);
        render();
    }

    private void render() {
        list.removeAllViews();
        ArrayList<Trash.Item> items = Trash.load(this);
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.trash_empty);
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setTextSize(13f);
            empty.setLineSpacing(dp(3), 1f);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            list.addView(empty);
            return;
        }
        for (Trash.Item item : items) {
            list.addView(row(item));
        }
    }

    private View row(final Trash.Item item) {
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
        String text = Trash.title(this, item);
        title.setText(TextUtils.isEmpty(text) ? getString(Trash.typeLabel(item)) : text);
        title.setTextColor(getColor(R.color.text));
        title.setTextSize(15f);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(title);

        TextView meta = new TextView(this);
        String left = item.daysLeft() <= 1
                ? getString(R.string.trash_last_day)
                : getString(R.string.trash_days_left, item.daysLeft());
        meta.setText(getString(Trash.typeLabel(item)) + " · " + left);
        meta.setTextColor(getColor(R.color.text_secondary));
        meta.setTextSize(12f);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        metaParams.topMargin = dp(3);
        meta.setLayoutParams(metaParams);
        card.addView(meta);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = dp(12);
        buttons.setLayoutParams(buttonParams);

        TextView restore = button(R.string.trash_restore, R.color.primary);
        restore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Trash.restore(TrashActivity.this, item)) {
                    Toast.makeText(TrashActivity.this, R.string.trash_restored,
                            Toast.LENGTH_SHORT).show();
                }
                render();
            }
        });
        buttons.addView(restore, weightedParams(0));

        TextView drop = button(R.string.trash_delete_forever, R.color.danger);
        drop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(item);
            }
        });
        LinearLayout.LayoutParams dropParams = weightedParams(dp(10));
        buttons.addView(drop, dropParams);

        card.addView(buttons);
        return card;
    }

    private void confirmDelete(final Trash.Item item) {
        String name = Trash.title(this, item);
        if (TextUtils.isEmpty(name)) {
            name = getString(Trash.typeLabel(item));
        }
        Dialogs.confirm(this, getString(R.string.trash_confirm_delete_title),
                getString(R.string.trash_confirm_delete_body, name),
                getString(R.string.trash_delete_forever), new Runnable() {
                    @Override
                    public void run() {
                        Trash.deleteForever(TrashActivity.this, item);
                        Toast.makeText(TrashActivity.this, R.string.trash_deleted_forever,
                                Toast.LENGTH_SHORT).show();
                        render();
                    }
                });
    }

    private TextView button(int textRes, int colorRes) {
        TextView button = new TextView(this);
        button.setText(textRes);
        button.setTextColor(getColor(colorRes));
        button.setTextSize(13f);
        button.setTypeface(button.getTypeface(), android.graphics.Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundResource(R.drawable.btn_soft);
        button.setClickable(true);
        button.setFocusable(true);
        button.setMinHeight(dp(38));
        return button;
    }

    private LinearLayout.LayoutParams weightedParams(int startMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(startMargin);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
