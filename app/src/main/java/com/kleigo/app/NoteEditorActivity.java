package com.kleigo.app;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.kleigo.app.db.DbHelper;
import com.kleigo.app.model.Note;
import com.kleigo.app.util.PasswordUtil;
import com.kleigo.app.util.Session;

/**
 * Create or edit a diary entry / note. Supports locking the note with a
 * per-note password that must be entered to open it again.
 */
public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID   = "note_id";
    public static final String EXTRA_NOTE_TYPE = "note_type";

    private DbHelper db;
    private Note note;       // null when creating
    private long userId;
    private int  noteType = Note.TYPE_NOTE;  // set in onCreate

    private EditText etTitle, etContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_editor);

        db = DbHelper.get(this);
        userId = Session.getUserId(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etTitle = findViewById(R.id.etTitle);
        etContent = findViewById(R.id.etContent);

        long id = getIntent().getLongExtra(EXTRA_NOTE_ID, -1);
        noteType = getIntent().getIntExtra(EXTRA_NOTE_TYPE, Note.TYPE_NOTE);
        if (id != -1) {
            note = db.getNote(id);
            if (note != null) {
                etTitle.setText(note.title);
                etContent.setText(note.content);
                noteType = note.type;
                setTitle(noteType == Note.TYPE_DIARY ? "Edit entry" : "Edit note");
            }
        } else {
            setTitle(noteType == Note.TYPE_DIARY ? "New diary entry" : "New note");
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_note_editor, menu);
        boolean locked = note != null && note.isLocked;
        menu.findItem(R.id.action_lock).setTitle(locked ? "Change/Remove lock" : "Lock note");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_save) {
            save();
            return true;
        } else if (id == R.id.action_lock) {
            showLockDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void save() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString().trim();

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(content)) {
            Toast.makeText(this, "Nothing to save", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(title)) title = "Untitled";

        if (note == null) {
            note = new Note(userId, noteType, title, content);
            long newId = db.insertNote(note);
            note.id = newId;
        } else {
            note.title = title;
            note.content = content;
            db.updateNote(note);
        }
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showLockDialog() {
        // Ensure the note exists first so we can salt by its id.
        if (note == null) {
            save();
            // save() finishes the activity; ask user to reopen to lock.
            Toast.makeText(this, "Saved. Reopen the note to add a lock.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        final EditText input = new EditText(this);
        input.setHint(note.isLocked ? "New password (blank = remove lock)" : "Set a password");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle(note.isLocked ? "Change lock" : "Lock note")
                .setView(input)
                .setPositiveButton("Apply", (d, w) -> {
                    String pwd = input.getText().toString();
                    if (TextUtils.isEmpty(pwd)) {
                        note.isLocked = false;
                        note.passwordHash = null;
                        Toast.makeText(this, "Lock removed", Toast.LENGTH_SHORT).show();
                    } else {
                        note.isLocked = true;
                        note.passwordHash = PasswordUtil.hash("note" + note.id, pwd);
                        Toast.makeText(this, "Note locked", Toast.LENGTH_SHORT).show();
                    }
                    db.updateNote(note);
                    invalidateOptionsMenu();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
