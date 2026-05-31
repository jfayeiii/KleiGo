package com.kleigo.app;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.kleigo.app.adapter.NoteAdapter;
import com.kleigo.app.adapter.TaskAdapter;
import com.kleigo.app.db.DbHelper;
import com.kleigo.app.model.Note;
import com.kleigo.app.model.Task;
import com.kleigo.app.util.PasswordUtil;
import com.kleigo.app.util.ReminderScheduler;
import com.kleigo.app.util.Session;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // Section indices -- match the bottom_nav item order.
    private static final int SEC_HOME     = 0;
    private static final int SEC_NOTES    = 1;
    private static final int SEC_DIARY    = 2;
    private static final int SEC_TASKS    = 3;
    private static final int SEC_CALENDAR = 4;

    private DbHelper db;
    private long userId;

    // Sections
    private View sectionHome, sectionNotes, sectionDiary, sectionTasks, sectionCalendar;

    // Home dashboard
    private TextView tvStatNotes, tvStatDiary, tvStatTasks, tvStatTasksDone;
    private CircularProgressIndicator progNotes, progDiary, progTasks;

    // Notes
    private RecyclerView rvNotes;
    private TextView tvEmptyNotes;
    private NoteAdapter noteAdapter;

    // Diary
    private RecyclerView rvDiary;
    private TextView tvEmptyDiary;
    private NoteAdapter diaryAdapter;

    // Tasks
    private RecyclerView rvTasks;
    private TextView tvEmptyTasks;
    private TaskAdapter taskAdapter;

    // Calendar
    private RecyclerView rvCalendar;
    private TextView tvEmptyCalendar, tvCalendarDate, tvMonthLabel;
    private LinearLayout weekdayRow;
    private GridLayout calendarGrid;
    private TaskAdapter calendarAdapter;

    // Common
    private TextView tvGreeting;
    private FloatingActionButton fab;

    private int currentSection = SEC_HOME;
    private long selectedDay = System.currentTimeMillis();
    private final Calendar displayedMonth = Calendar.getInstance();

    // =========================================================
    //  Lifecycle
    // =========================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db     = DbHelper.get(this);
        userId = Session.getUserId(this);

        if (userId == -1) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        requestNotificationPermissionIfNeeded();
        bindViews();
        setupAdapters();
        setupNavigation();
        showSection(SEC_HOME);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // =========================================================
    //  View binding
    // =========================================================

    private void bindViews() {
        // Sections
        sectionHome     = findViewById(R.id.sectionHome);
        sectionNotes    = findViewById(R.id.sectionNotes);
        sectionDiary    = findViewById(R.id.sectionDiary);
        sectionTasks    = findViewById(R.id.sectionTasks);
        sectionCalendar = findViewById(R.id.sectionCalendar);

        // Header
        tvGreeting = findViewById(R.id.tvGreeting);
        tvGreeting.setText("Hi, " + Session.getUsername(this));

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            Session.logout(this);
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        // Home / stats
        tvStatNotes     = findViewById(R.id.tvStatNotes);
        tvStatDiary     = findViewById(R.id.tvStatDiary);
        tvStatTasks     = findViewById(R.id.tvStatTasks);
        tvStatTasksDone = findViewById(R.id.tvStatTasksDone);
        progNotes       = findViewById(R.id.progNotes);
        progDiary       = findViewById(R.id.progDiary);
        progTasks       = findViewById(R.id.progTasks);

        // Tap a dashboard card to jump into its section. We drive the bottom
        // nav (rather than calling showSection directly) so its selected item
        // updates -- the listener then routes through to showSection.
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        findViewById(R.id.cardGoNotes).setOnClickListener(v -> nav.setSelectedItemId(R.id.nav_notes));
        findViewById(R.id.cardGoDiary).setOnClickListener(v -> nav.setSelectedItemId(R.id.nav_diary));
        findViewById(R.id.cardGoTasks).setOnClickListener(v -> nav.setSelectedItemId(R.id.nav_tasks));

        // Notes
        rvNotes      = findViewById(R.id.rvNotes);
        tvEmptyNotes = findViewById(R.id.tvEmptyNotes);

        // Diary
        rvDiary      = findViewById(R.id.rvDiary);
        tvEmptyDiary = findViewById(R.id.tvEmptyDiary);

        // Tasks
        rvTasks      = findViewById(R.id.rvTasks);
        tvEmptyTasks = findViewById(R.id.tvEmptyTasks);

        // Calendar
        rvCalendar      = findViewById(R.id.rvCalendar);
        tvEmptyCalendar = findViewById(R.id.tvEmptyCalendar);
        tvCalendarDate  = findViewById(R.id.tvCalendarDate);
        tvMonthLabel    = findViewById(R.id.tvMonthLabel);
        weekdayRow      = findViewById(R.id.weekdayRow);
        calendarGrid    = findViewById(R.id.calendarGrid);

        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, -1);
            renderCalendar();
        });
        findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, 1);
            renderCalendar();
        });

        displayedMonth.setTimeInMillis(selectedDay);
        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);
        buildWeekdayHeader();

        // FAB
        fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> {
            switch (currentSection) {
                case SEC_NOTES:
                    startNoteEditor(-1, Note.TYPE_NOTE);
                    break;
                case SEC_DIARY:
                    startNoteEditor(-1, Note.TYPE_DIARY);
                    break;
                case SEC_TASKS:
                    startActivity(new Intent(this, TaskEditorActivity.class));
                    break;
                case SEC_CALENDAR: {
                    Intent i = new Intent(this, TaskEditorActivity.class);
                    i.putExtra(TaskEditorActivity.EXTRA_DEFAULT_DAY, selectedDay);
                    startActivity(i);
                    break;
                }
                default:
                    break; // Home -- FAB is hidden
            }
        });
    }

    // =========================================================
    //  Adapters
    // =========================================================

    private void setupAdapters() {
        rvNotes.setLayoutManager(new LinearLayoutManager(this));
        rvDiary.setLayoutManager(new LinearLayoutManager(this));
        rvTasks.setLayoutManager(new LinearLayoutManager(this));
        rvCalendar.setLayoutManager(new LinearLayoutManager(this));

        NoteAdapter.Listener noteListener = new NoteAdapter.Listener() {
            @Override public void onClick(Note n)     { openNote(n); }
            @Override public void onLongClick(Note n) { confirmDeleteNote(n); }
        };

        noteAdapter  = new NoteAdapter(noteListener);
        diaryAdapter = new NoteAdapter(noteListener);
        rvNotes.setAdapter(noteAdapter);
        rvDiary.setAdapter(diaryAdapter);

        TaskAdapter.Listener taskListener = new TaskAdapter.Listener() {
            @Override public void onClick(Task t) {
                Intent i = new Intent(MainActivity.this, TaskEditorActivity.class);
                i.putExtra(TaskEditorActivity.EXTRA_TASK_ID, t.id);
                startActivity(i);
            }
            @Override public void onToggle(Task t, boolean done) {
                db.setTaskDone(t.id, done);
                refresh();
            }
            @Override public void onLongClick(Task t) { confirmDeleteTask(t); }
        };
        taskAdapter     = new TaskAdapter(taskListener);
        calendarAdapter = new TaskAdapter(taskListener);
        rvTasks.setAdapter(taskAdapter);
        rvCalendar.setAdapter(calendarAdapter);
    }

    // =========================================================
    //  Navigation
    // =========================================================

    private void setupNavigation() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home)     { showSection(SEC_HOME);     return true; }
            if (id == R.id.nav_notes)    { showSection(SEC_NOTES);    return true; }
            if (id == R.id.nav_diary)    { showSection(SEC_DIARY);    return true; }
            if (id == R.id.nav_tasks)    { showSection(SEC_TASKS);    return true; }
            if (id == R.id.nav_calendar) { showSection(SEC_CALENDAR); return true; }
            return false;
        });
    }

    private void showSection(int section) {
        currentSection = section;
        sectionHome    .setVisibility(section == SEC_HOME     ? View.VISIBLE : View.GONE);
        sectionNotes   .setVisibility(section == SEC_NOTES    ? View.VISIBLE : View.GONE);
        sectionDiary   .setVisibility(section == SEC_DIARY    ? View.VISIBLE : View.GONE);
        sectionTasks   .setVisibility(section == SEC_TASKS    ? View.VISIBLE : View.GONE);
        sectionCalendar.setVisibility(section == SEC_CALENDAR ? View.VISIBLE : View.GONE);

        // Hide FAB on Home (nothing to add from the dashboard).
        fab.setVisibility(section == SEC_HOME ? View.GONE : View.VISIBLE);

        refresh();
    }

    // =========================================================
    //  Refresh
    // =========================================================

    private void refresh() {
        switch (currentSection) {
            case SEC_HOME:     refreshHome();     break;
            case SEC_NOTES:    refreshNotes();    break;
            case SEC_DIARY:    refreshDiary();    break;
            case SEC_TASKS:    refreshTasks();    break;
            case SEC_CALENDAR: renderCalendar();  break;
        }
    }

    private void refreshHome() {
        int notesCount = db.countNotes(userId, Note.TYPE_NOTE);
        int diaryCount = db.countNotes(userId, Note.TYPE_DIARY);
        int tasksTotal = db.countTasks(userId);
        int tasksDone  = db.countTasksDone(userId);

        tvStatNotes.setText(String.valueOf(notesCount));
        tvStatDiary.setText(String.valueOf(diaryCount));
        tvStatTasks.setText(tasksTotal + " total");
        tvStatTasksDone.setText(tasksDone + " done");

        // Notes and Diary fill the ring at 20 entries (encourages building a habit).
        // Tasks ring shows completion proportion.
        progNotes.setMax(20);
        progNotes.setProgressCompat(Math.min(notesCount, 20), true);

        progDiary.setMax(20);
        progDiary.setProgressCompat(Math.min(diaryCount, 20), true);

        progTasks.setMax(Math.max(tasksTotal, 1));
        progTasks.setProgressCompat(tasksDone, true);
    }

    private void refreshNotes() {
        List<Note> notes = db.getNotes(userId, Note.TYPE_NOTE);
        noteAdapter.setItems(notes);
        tvEmptyNotes.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshDiary() {
        List<Note> entries = db.getNotes(userId, Note.TYPE_DIARY);
        diaryAdapter.setItems(entries);
        tvEmptyDiary.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshTasks() {
        List<Task> tasks = db.getTasks(userId);
        taskAdapter.setItems(tasks);
        tvEmptyTasks.setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // =========================================================
    //  Calendar helpers
    // =========================================================

    private void buildWeekdayHeader() {
        weekdayRow.removeAllViews();
        String[] labels = {"S", "M", "T", "W", "T", "F", "S"};
        for (String label : labels) {
            TextView tv = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(lp);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setText(label);
            tv.setTextSize(12f);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.ink_soft));
            weekdayRow.addView(tv);
        }
    }

    private void renderCalendar() {
        SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
        tvMonthLabel.setText(monthFmt.format(displayedMonth.getTime()));

        calendarGrid.removeAllViews();

        Calendar month = (Calendar) displayedMonth.clone();
        month.set(Calendar.DAY_OF_MONTH, 1);
        int firstWeekday  = month.get(Calendar.DAY_OF_WEEK);
        int daysInMonth   = month.getActualMaximum(Calendar.DAY_OF_MONTH);
        int leadingBlanks = firstWeekday - Calendar.SUNDAY;

        LayoutInflater inflater = LayoutInflater.from(this);
        int totalCells = leadingBlanks + daysInMonth;
        int trailing   = (7 - (totalCells % 7)) % 7;
        int cellCount  = totalCells + trailing;

        for (int i = 0; i < cellCount; i++) {
            View cell = inflater.inflate(R.layout.cell_day, calendarGrid, false);

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width      = 0;
            params.height     = ViewGroup.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(i % 7, 1f);
            params.rowSpec    = GridLayout.spec(i / 7);
            cell.setLayoutParams(params);

            TextView dayNum = cell.findViewById(R.id.tvDayNum);
            View dot        = cell.findViewById(R.id.eventDot);

            int dayOfMonth = i - leadingBlanks + 1;
            if (dayOfMonth < 1 || dayOfMonth > daysInMonth) {
                dayNum.setText("");
                dot.setVisibility(View.INVISIBLE);
                calendarGrid.addView(cell);
                continue;
            }

            dayNum.setText(String.valueOf(dayOfMonth));

            Calendar cellDay = (Calendar) month.clone();
            cellDay.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            final long cellMillis = cellDay.getTimeInMillis();

            boolean isToday    = isSameDay(cellMillis, System.currentTimeMillis());
            boolean isSelected = isSameDay(cellMillis, selectedDay);

            if (isSelected) {
                dayNum.setBackgroundResource(R.drawable.bg_day_selected);
                dayNum.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.white));
            } else if (isToday) {
                dayNum.setBackgroundResource(R.drawable.bg_day_today);
                dayNum.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.ink));
            } else {
                dayNum.setBackground(null);
                dayNum.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.ink));
            }

            dot.setVisibility(dayHasTasks(cellMillis) ? View.VISIBLE : View.INVISIBLE);
            cell.setOnClickListener(v -> onCalendarDayTapped(cellMillis));
            calendarGrid.addView(cell);
        }

        showDayTasks();
    }

    private void onCalendarDayTapped(long dayMillis) {
        if (isSameDay(dayMillis, selectedDay)) {
            Intent i = new Intent(this, TaskEditorActivity.class);
            i.putExtra(TaskEditorActivity.EXTRA_DEFAULT_DAY, dayMillis);
            startActivity(i);
        } else {
            selectedDay = dayMillis;
            renderCalendar();
        }
    }

    private void showDayTasks() {
        long[] bounds = dayBounds(selectedDay);
        SimpleDateFormat fmt = new SimpleDateFormat("EEEE, MMM d", Locale.getDefault());
        tvCalendarDate.setText(fmt.format(bounds[0]));

        List<Task> dayTasks = db.getTasksForDay(userId, bounds[0], bounds[1]);
        calendarAdapter.setItems(dayTasks);
        tvEmptyCalendar.setVisibility(dayTasks.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean dayHasTasks(long dayMillis) {
        long[] bounds = dayBounds(dayMillis);
        return !db.getTasksForDay(userId, bounds[0], bounds[1]).isEmpty();
    }

    private long[] dayBounds(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis();
        c.add(Calendar.DAY_OF_MONTH, 1);
        long end = c.getTimeInMillis() - 1;
        return new long[]{start, end};
    }

    private boolean isSameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR)       == cb.get(Calendar.YEAR)
            && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    // =========================================================
    //  Note helpers
    // =========================================================

    private void startNoteEditor(long noteId, int type) {
        Intent i = new Intent(this, NoteEditorActivity.class);
        if (noteId != -1) i.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        i.putExtra(NoteEditorActivity.EXTRA_NOTE_TYPE, type);
        startActivity(i);
    }

    private void openNote(Note n) {
        if (n.isLocked) {
            promptNotePassword(n);
        } else {
            startNoteEditor(n.id, n.type);
        }
    }

    private void promptNotePassword(Note n) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Enter password");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        String label = (n.type == Note.TYPE_DIARY) ? "diary entry" : "note";
        new AlertDialog.Builder(this)
                .setTitle("Locked " + label)
                .setMessage("This " + label + " is password protected.")
                .setView(input)
                .setPositiveButton("Unlock", (d, w) -> {
                    String entered = input.getText().toString();
                    if (PasswordUtil.matches("note" + n.id, entered, n.passwordHash)) {
                        startNoteEditor(n.id, n.type);
                    } else {
                        android.widget.Toast.makeText(this, "Wrong password",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteNote(Note n) {
        String label = (n.type == Note.TYPE_DIARY) ? "entry" : "note";
        new AlertDialog.Builder(this)
                .setTitle("Delete " + label + "?")
                .setMessage("This cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> { db.deleteNote(n.id); refresh(); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteTask(Task t) {
        new AlertDialog.Builder(this)
                .setTitle("Delete task?")
                .setMessage("This cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> {
                    ReminderScheduler.cancel(this, t);
                    db.deleteTask(t.id);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // =========================================================
    //  Permissions
    // =========================================================

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
