package com.cbl.lifemanager;

import android.content.Context;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class NotesActivity extends Activity {
    private LinearLayout notesList;
    private TextView notesEmpty;
    private TextView notesCount;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes);

        notesList = findViewById(R.id.notesList);
        notesEmpty = findViewById(R.id.notesEmpty);
        notesCount = findViewById(R.id.notesCount);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.notes_title);
        subtitle.setText(R.string.notes_subtitle);

        Nav.setup(this, Nav.TAB_NOTES);
        Nav.setupProfile(this);

        findViewById(R.id.addNoteButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.note(NotesActivity.this, null, new Runnable() {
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
        Nav.refreshBadges(this);
        refresh();
    }

    private void refresh() {
        ArrayList<Note> notes = Store.loadNotes(this);
        Collections.sort(notes, new Comparator<Note>() {
            @Override
            public int compare(Note a, Note b) {
                return Note.compareDisplayOrder(a, b);
            }
        });

        if (notes.isEmpty()) {
            notesCount.setText(R.string.notes_none);
        } else {
            notesCount.setText(getResources().getQuantityString(R.plurals.notes_count,
                    notes.size(), notes.size()));
        }

        notesList.removeAllViews();
        notesEmpty.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
        for (Note note : notes) {
            notesList.addView(Rows.note(this, note, new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            }));
        }
    }
}
