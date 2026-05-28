package com.kleigo.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.kleigo.app.db.DbHelper;
import com.kleigo.app.model.Task;
import com.kleigo.app.util.ReminderScheduler;
import com.kleigo.app.util.Session;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Create or edit a to-do task / scheduled event. Lets the user set a due
 * date and time and enable a reminder notification.
 */
public class TaskEditorActivity extends AppCompatActivity {

    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_DEFAULT_DAY = "default_day";

    private DbHelper db;
    private Task task;       // null when creating
    private long userId;

    private EditText etTitle, etDetails;
    private TextView tvDate, tvTime;
    private CheckBox cbDone, cbReminder;

    private final Calendar due = Calendar.getInstance();
    private boolean hasDate = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_editor);

        db = DbHelper.get(this);
        userId = Session.getUserId(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etTitle = findViewById(R.id.etTitle);
        etDetails = findViewById(R.id.etDetails);
        tvDate = findViewById(R.id.tvDate);
        tvTime = findViewById(R.id.tvTime);
        cbDone = findViewById(R.id.cbDone);
        cbReminder = findViewById(R.id.cbReminder);
        Button btnDate = findViewById(R.id.btnPickDate);
        Button btnTime = findViewById(R.id.btnPickTime);
        Button btnClearDate = findViewById(R.id.btnClearDate);

        // Default due time = top of next hour.
        due.add(Calendar.HOUR_OF_DAY, 1);
        due.set(Calendar.MINUTE, 0);
        due.set(Calendar.SECOND, 0);

        long taskId = getIntent().getLongExtra(EXTRA_TASK_ID, -1);
        long defaultDay = getIntent().getLongExtra(EXTRA_DEFAULT_DAY, -1);

        if (taskId != -1) {
            task = db.getTask(taskId);
            if (task != null) {
                etTitle.setText(task.title);
                etDetails.setText(task.details);
                cbDone.setChecked(task.isDone);
                cbReminder.setChecked(task.hasReminder);
                if (task.dueAt > 0) {
                    due.setTimeInMillis(task.dueAt);
                    hasDate = true;
                }
                setTitle("Edit task");
            }
        } else {
            setTitle("New task");
            if (defaultDay != -1) {
                Calendar dd = Calendar.getInstance();
                dd.setTimeInMillis(defaultDay);
                due.set(Calendar.YEAR, dd.get(Calendar.YEAR));
                due.set(Calendar.MONTH, dd.get(Calendar.MONTH));
                due.set(Calendar.DAY_OF_MONTH, dd.get(Calendar.DAY_OF_MONTH));
                hasDate = true;
            }
        }

        updateDateTimeLabels();

        btnDate.setOnClickListener(v -> new DatePickerDialog(this, (view, y, m, d) -> {
            due.set(Calendar.YEAR, y);
            due.set(Calendar.MONTH, m);
            due.set(Calendar.DAY_OF_MONTH, d);
            hasDate = true;
            updateDateTimeLabels();
        }, due.get(Calendar.YEAR), due.get(Calendar.MONTH), due.get(Calendar.DAY_OF_MONTH)).show());

        btnTime.setOnClickListener(v -> new TimePickerDialog(this, (view, h, min) -> {
            due.set(Calendar.HOUR_OF_DAY, h);
            due.set(Calendar.MINUTE, min);
            hasDate = true;
            updateDateTimeLabels();
        }, due.get(Calendar.HOUR_OF_DAY), due.get(Calendar.MINUTE), false).show());

        btnClearDate.setOnClickListener(v -> {
            hasDate = false;
            cbReminder.setChecked(false);
            updateDateTimeLabels();
        });
    }

    private void updateDateTimeLabels() {
        if (hasDate) {
            tvDate.setText(new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
                    .format(due.getTime()));
            tvTime.setText(new SimpleDateFormat("h:mm a", Locale.getDefault())
                    .format(due.getTime()));
            cbReminder.setEnabled(true);
        } else {
            tvDate.setText("No date set");
            tvTime.setText("—");
            cbReminder.setEnabled(false);
            cbReminder.setChecked(false);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_task_editor, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_save) {
            save();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void save() {
        String title = etTitle.getText().toString().trim();
        String details = etDetails.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            Toast.makeText(this, "Enter a task title", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isNew = (task == null);
        if (isNew) task = new Task(userId, title, details);

        // Cancel any old alarm before rescheduling.
        if (!isNew) ReminderScheduler.cancel(this, task);

        task.title = title;
        task.details = details;
        task.isDone = cbDone.isChecked();
        task.dueAt = hasDate ? due.getTimeInMillis() : 0;
        task.hasReminder = hasDate && cbReminder.isChecked();

        if (isNew) {
            long id = db.insertTask(task);
            task.id = id;
        } else {
            db.updateTask(task);
        }

        if (task.hasReminder && !task.isDone) {
            if (task.dueAt > System.currentTimeMillis()) {
                ReminderScheduler.schedule(this, task);
            } else {
                Toast.makeText(this, "Saved (reminder time already passed)",
                        Toast.LENGTH_SHORT).show();
            }
        }

        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        finish();
    }
}
