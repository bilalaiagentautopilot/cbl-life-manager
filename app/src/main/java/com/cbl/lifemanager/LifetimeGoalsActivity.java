package com.cbl.lifemanager;

import android.content.Context;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

public class LifetimeGoalsActivity extends Activity {
    private LinearLayout lifetimeList;
    private TextView lifetimeEmpty;
    private TextView lifetimeCount;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lifetime_goals);

        lifetimeList = findViewById(R.id.lifetimeList);
        lifetimeEmpty = findViewById(R.id.lifetimeEmpty);
        lifetimeCount = findViewById(R.id.lifetimeCount);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.lifetime_title);
        subtitle.setText(R.string.lifetime_subtitle);

        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        Nav.setup(this, Nav.TAB_TASKS);
        Nav.setupProfile(this);

        findViewById(R.id.addLifetimeButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.goal(LifetimeGoalsActivity.this, "lifetime", null, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        ArrayList<Goal> goals = Store.loadGoals(this, "lifetime");
        int done = 0;
        for (Goal goal : goals) {
            if (goal.done) {
                done++;
            }
        }
        if (goals.isEmpty()) {
            lifetimeCount.setText(R.string.lifetime_nothing);
        } else {
            lifetimeCount.setText(getString(R.string.lifetime_counts, done, goals.size()));
        }

        lifetimeList.removeAllViews();
        lifetimeEmpty.setVisibility(goals.isEmpty() ? View.VISIBLE : View.GONE);
        for (Goal goal : goals) {
            lifetimeList.addView(Rows.goal(this, goal, "lifetime", false, new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            }));
        }
    }
}
