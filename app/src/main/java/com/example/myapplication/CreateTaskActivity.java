package com.example.myapplication;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CreateTaskActivity extends AppCompatActivity {

    private EditText editTextTaskTitle;
    private Spinner spinnerAssignedTo;
    private EditText editTextTaskDetails;
    private Button buttonSetReminder;
    private TextView textViewReminderTime;
    private Button buttonSaveTask;

    private long reminderTimestamp = 0;
    private final Calendar calendar = Calendar.getInstance();
    private String teamId;
    private UserDao userDao;
    private ExecutorService executorService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_task);

        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        teamId = prefs.getString("teamId", "");

        AppDatabase db = AppDatabase.getDatabase(this);
        userDao = db.userDao();
        executorService = Executors.newSingleThreadExecutor();

        initializeUI();
        populateUsersSpinner();

        buttonSetReminder.setOnClickListener(v -> showDateTimePicker());
        buttonSaveTask.setOnClickListener(v -> saveTask());
    }

    private void initializeUI() {
        editTextTaskTitle = findViewById(R.id.editTextTaskTitle);
        spinnerAssignedTo = findViewById(R.id.spinnerAssignedTo);
        editTextTaskDetails = findViewById(R.id.editTextTaskDetails);
        buttonSetReminder = findViewById(R.id.buttonSetReminder);
        textViewReminderTime = findViewById(R.id.textViewReminderTime);
        buttonSaveTask = findViewById(R.id.buttonSaveTask);
    }

    private void populateUsersSpinner() {
        executorService.execute(() -> {
            List<User> users = userDao.getAllUsers(); // In a real multi-tenant app, this would be filtered by teamId
            List<String> userNames = new ArrayList<>();
            userNames.add("للحجز العام"); // Add public reservation option
            for (User user : users) {
                userNames.add(user.username);
            }
            runOnUiThread(() -> {
                ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, userNames);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerAssignedTo.setAdapter(adapter);
            });
        });
    }

    private void showDateTimePicker() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            calendar.set(Calendar.YEAR, year);
            calendar.set(Calendar.MONTH, month);
            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

            TimePickerDialog timePickerDialog = new TimePickerDialog(this, (timeView, hourOfDay, minute) -> {
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                calendar.set(Calendar.MINUTE, minute);
                calendar.set(Calendar.SECOND, 0);
                reminderTimestamp = calendar.getTimeInMillis();
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
                textViewReminderTime.setText(sdf.format(calendar.getTime()));
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false);
            timePickerDialog.show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        datePickerDialog.show();
    }

    private void saveTask() {
        String title = editTextTaskTitle.getText().toString().trim();
        String details = editTextTaskDetails.getText().toString().trim();
        String assignedTo = spinnerAssignedTo.getSelectedItem().toString();

        if (title.isEmpty() || teamId.isEmpty()) return;

        Task task = new Task();
        task.title = title;
        task.details = details;
        task.assignedTo = assignedTo;
        task.status = 0; // Pending
        task.reminderTimestamp = this.reminderTimestamp;
        task.teamId = this.teamId;

        AppDatabase db = AppDatabase.getDatabase(this);
        TaskDao taskDao = db.taskDao();

        executorService.execute(() -> {
            taskDao.insert(task);
            if (task.reminderTimestamp > System.currentTimeMillis()) {
                scheduleReminder(task.reminderTimestamp - System.currentTimeMillis(), task.title);
            }
            finish();
        });
    }

    private void scheduleReminder(long delay, String taskTitle) {
        Data data = new Data.Builder().putString(ReminderWorker.TASK_TITLE_KEY, taskTitle).build();
        OneTimeWorkRequest reminderRequest = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build();
        WorkManager.getInstance(this).enqueue(reminderRequest);
    }
}
