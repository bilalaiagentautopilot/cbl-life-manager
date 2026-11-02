package com.cbl.lifemanager;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

final class UndoBar {
    private static View current;
    private static Runnable currentExpire;

    private UndoBar() {
    }

    static void show(Activity activity, String message, Runnable undo) {
        show(activity, message, undo, null);
    }

    static void show(final Activity activity, String message, final Runnable undo,
                     final Runnable onExpire) {
        final ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) {
            undo.run();
            return;
        }
        dismiss(true);

        final LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundResource(R.drawable.undo_bg);
        bar.setElevation(dp(activity, 10));
        int pad = dp(activity, 14);
        bar.setPadding(pad, dp(activity, 10), pad, dp(activity, 10));

        TextView text = new TextView(activity);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        text.setLayoutParams(textParams);
        text.setText(message);
        text.setTextColor(activity.getColor(R.color.on_inverse));
        text.setTextSize(12f);
        bar.addView(text);

        TextView action = new TextView(activity);
        action.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(activity, 34)));
        action.setGravity(Gravity.CENTER);
        action.setPadding(dp(activity, 10), 0, dp(activity, 4), 0);
        action.setText(R.string.undo_action);
        action.setTextColor(activity.getColor(R.color.accent2));
        action.setTextSize(12f);
        action.setTypeface(null, android.graphics.Typeface.BOLD);
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss(false);
                undo.run();
            }
        });
        bar.addView(action);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.BOTTOM;
        params.leftMargin = dp(activity, 16);
        params.rightMargin = dp(activity, 16);
        params.bottomMargin = dp(activity, 78);
        bar.setLayoutParams(params);
        root.addView(bar);
        current = bar;
        currentExpire = onExpire;

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (current == bar) {
                    dismiss(true);
                }
            }
        }, 4500);
    }

    private static void dismiss(boolean expired) {
        View bar = current;
        Runnable expire = currentExpire;
        current = null;
        currentExpire = null;
        if (bar != null && bar.getParent() instanceof ViewGroup) {
            ((ViewGroup) bar.getParent()).removeView(bar);
        }
        if (expired && expire != null) {
            expire.run();
        }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
