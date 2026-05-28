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

/**
 * Home screen. Single activity that switches between three sections via the
 * bottom navigation bar: Notes/Diary, To-Do tasks, and a Calendar day view.
 */
public class MainActivity extends AppCompatActivity {

    private DbHelper db;
    private long userId;

    private View sectionNotes, sectionTasks, sectionCalendar;
    private RecyclerView rvNotes, rvTasks, rvCalendar;
    private TextView tvEmptyNotes, tvEmptyTasks, tvEmptyCalendar, tvCalendarDate, tvGreeting;
    private TextView tvMonthLabel;
    private LinearLayout weekdayRow;
    private GridLayout calendarGrid;
    private FloatingActionButton fab;

    private NoteAdapter noteAdapter;
    private TaskAdapter taskAdapter;
    private TaskAdapter calendarAdapter;

    private int currentSection = 0; // 0 notes, 1 tasks, 2 calendar
    private long selectedDay = System.currentTimeMillis();
    // First day of the month currently shown in the grid.
    private final Calendar displayedMonth = Calendar.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = DbHelper.get(this);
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
        showSection(0);
    }

    private void bindViews() {
        sectionNotes = findViewById(R.id.sectionNotes);
        sectionTasks = findViewById(R.id.sectionTasks);
        sectionCalendar = findViewById(R.id.sectionCalendar);

        rvNotes = findViewById(R.id.rvNotes);
        rvTasks = findViewById(R.id.rvTasks);
        rvCalendar = findViewById(R.id.rvCalendar);

        tvEmptyNotes = findViewById(R.id.tvEmptyNotes);
        tvEmptyTasks = findViewById(R.id.tvEmptyTasks);
        tvEmptyCalendar = findViewById(R.id.tvEmptyCalendar);
        tvCalendarDate = findViewById(R.id.tvCalendarDate);
        tvGreeting = findViewById(R.id.tvGreeting);

        tvMonthLabel = findViewById(R.id.tvMonthLabel);
        weekdayRow = findViewById(R.id.weekdayRow);
        calendarGrid = findViewById(R.id.calendarGrid);

        fab = findViewById(R.id.fab);

        tvGreeting.setText("Hi, " + Session.getUsername(this));

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            Session.logout(this);
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, -1);
            renderCalendar();
        });
        findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, 1);
            renderCalendar();
        });

        // Initialise displayed month to the month of the selected day.
        displayedMonth.setTimeInMillis(selectedDay);
        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);
        buildWeekdayHeader();

        fab.setOnClickListener(v -> {
            if (currentSection == 0) {
                startActivity(new Intent(this, NoteEditorActivity.class));
            } else {
                Intent i = new Intent(this, TaskEditorActivity.class);
                if (currentSection == 2) {
                    i.putExtra(TaskEditorActivity.EXTRA_DEFAULT_DAY, selectedDay);
                }
                startActivity(i);
            }
        });
    }

    private void setupAdapters() {
        rvNotes.setLayoutManager(new LinearLayoutManager(this));
        rvTasks.setLayoutManager(new LinearLayoutManager(this));
        rvCalendar.setLayoutManager(new LinearLayoutManager(this));

        noteAdapter = new NoteAdapter(new NoteAdapter.Listener() {
            @Override public void onClick(Note n) { openNote(n); }
            @Override public void onLongClick(Note n) { confirmDeleteNote(n); }
        });
        rvNotes.setAdapter(noteAdapter);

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
        taskAdapter = new TaskAdapter(taskListener);
        calendarAdapter = new TaskAdapter(taskListener);
        rvTasks.setAdapter(taskAdapter);
        rvCalendar.setAdapter(calendarAdapter);
    }

    private void setupNavigation() {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_notes) { showSection(0); return true; }
            if (id == R.id.nav_tasks) { showSection(1); return true; }
            if (id == R.id.nav_calendar) { showSection(2); return true; }
            return false;
        });
    }

    private void showSection(int section) {
        currentSection = section;
        sectionNotes.setVisibility(section == 0 ? View.VISIBLE : View.GONE);
        sectionTasks.setVisibility(section == 1 ? View.VISIBLE : View.GONE);
        sectionCalendar.setVisibility(section == 2 ? View.VISIBLE : View.GONE);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (currentSection == 0) {
            List<Note> notes = db.getNotes(userId);
            noteAdapter.setItems(notes);
            tvEmptyNotes.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
        } else if (currentSection == 1) {
            List<Task> tasks = db.getTasks(userId);
            taskAdapter.setItems(tasks);
            tvEmptyTasks.setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);
        } else {
            renderCalendar();
        }
    }

    // ---- calendar: weekday header (Sun..Sat) ----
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

    /** Draws the whole month grid plus the selected day's task list. */
    private void renderCalendar() {
        // Month title.
        SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
        tvMonthLabel.setText(monthFmt.format(displayedMonth.getTime()));

        calendarGrid.removeAllViews();

        Calendar month = (Calendar) displayedMonth.clone();
        month.set(Calendar.DAY_OF_MONTH, 1);
        int firstWeekday = month.get(Calendar.DAY_OF_WEEK); // 1 = Sunday
        int daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH);
        int leadingBlanks = firstWeekday - Calendar.SUNDAY; // 0..6

        LayoutInflater inflater = LayoutInflater.from(this);
        int totalCells = leadingBlanks + daysInMonth;
        // Pad to complete the final week row.
        int trailing = (7 - (totalCells % 7)) % 7;
        int cellCount = totalCells + trailing;

        for (int i = 0; i < cellCount; i++) {
            View cell = inflater.inflate(R.layout.cell_day, calendarGrid, false);

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(i % 7, 1f);
            params.rowSpec = GridLayout.spec(i / 7);
            cell.setLayoutParams(params);

            TextView dayNum = cell.findViewById(R.id.tvDayNum);
            View dot = cell.findViewById(R.id.eventDot);

            int dayOfMonth = i - leadingBlanks + 1;
            if (dayOfMonth < 1 || dayOfMonth > daysInMonth) {
                // Blank padding cell.
                dayNum.setText("");
                dot.setVisibility(View.INVISIBLE);
                calendarGrid.addView(cell);
                continue;
            }

            dayNum.setText(String.valueOf(dayOfMonth));

            Calendar cellDay = (Calendar) month.clone();
            cellDay.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            final long cellMillis = cellDay.getTimeInMillis();

            // Highlight today (ring) and the selected day (filled).
            boolean isToday = isSameDay(cellMillis, System.currentTimeMillis());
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

            // Dot if this day has any scheduled task.
            dot.setVisibility(dayHasTasks(cellMillis) ? View.VISIBLE : View.INVISIBLE);

            cell.setOnClickListener(v -> onCalendarDayTapped(cellMillis));

            calendarGrid.addView(cell);
        }

        showDayTasks();
    }

    /**
     * Tapping a date selects it and shows its tasks. Tapping the already
     * selected date opens the Task editor pre-filled with that day.
     */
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

    /** Loads + displays the task list for the currently selected day. */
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

    /** Returns {startOfDay, endOfDay} epoch millis for a given time. */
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
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    // ---- notes: handle locked entries ----
    private void openNote(Note n) {
        if (n.isLocked) {
            promptNotePassword(n);
        } else {
            launchNoteEditor(n.id);
        }
    }

    private void promptNotePassword(Note n) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Enter note password");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("Locked note")
                .setMessage("This note is password protected.")
                .setView(input)
                .setPositiveButton("Unlock", (d, w) -> {
                    String entered = input.getText().toString();
                    if (PasswordUtil.matches("note" + n.id, entered, n.passwordHash)) {
                        launchNoteEditor(n.id);
                    } else {
                        android.widget.Toast.makeText(this, "Wrong password",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void launchNoteEditor(long noteId) {
        Intent i = new Intent(this, NoteEditorActivity.class);
        i.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        startActivity(i);
    }

    private void confirmDeleteNote(Note n) {
        new AlertDialog.Builder(this)
                .setTitle("Delete note?")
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
        // Permission optional; reminders still scheduled, just won't show if denied.
    }
}
