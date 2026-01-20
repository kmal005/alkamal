package com.example.myapplication;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity implements PopupMenu.OnMenuItemClickListener {

    private TextView textViewAppTitle;
    private ImageView imageViewCompanyLogo;
    private Button buttonCreateTask;
    private ListView listViewPendingTasks;
    private Button buttonCompletedTasks;
    private Button buttonIncompleteTasks;
    private Button buttonAdminPanel;

    private AppDatabase db;
    private ExecutorService executorService;
    private Handler handler;

    private ArrayAdapter<String> pendingTasksAdapter;
    private List<Task> pendingTasksList = new ArrayList<>();
    private Task selectedTask;
    private String currentUsername;
    private String teamId;
    private boolean isAdmin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        if (!prefs.getBoolean("isLoggedIn", false)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        db = AppDatabase.getDatabase(this);
        executorService = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        initializeUI();
        loadUserDetails(prefs);
        setupAdapter();
        setListeners();
        applyPermissions();
        checkSubscription(prefs);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasks();
    }

    private void initializeUI() {
        textViewAppTitle = findViewById(R.id.textViewAppTitle);
        imageViewCompanyLogo = findViewById(R.id.imageViewCompanyLogo);
        buttonCreateTask = findViewById(R.id.buttonCreateTask);
        listViewPendingTasks = findViewById(R.id.listViewPendingTasks);
        buttonCompletedTasks = findViewById(R.id.buttonCompletedTasks);
        buttonIncompleteTasks = findViewById(R.id.buttonIncompleteTasks);
        buttonAdminPanel = findViewById(R.id.buttonAdminPanel);
    }

    private void loadUserDetails(SharedPreferences prefs) {
        teamId = prefs.getString("teamId", "");
        currentUsername = prefs.getString("username", "");
        isAdmin = prefs.getBoolean("isAdmin", false);

        String companyName = prefs.getString("companyName", "الكمال للمهام المجدولة");
        String logoUriString = prefs.getString("logoUri", null);

        textViewAppTitle.setText(companyName);
        if (logoUriString != null) {
            imageViewCompanyLogo.setImageURI(Uri.parse(logoUriString));
            imageViewCompanyLogo.setVisibility(View.VISIBLE);
        }
    }

    private void setupAdapter() {
        pendingTasksAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        listViewPendingTasks.setAdapter(pendingTasksAdapter);
    }

    private void setListeners() {
        buttonCreateTask.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, CreateTaskActivity.class)));
        buttonCompletedTasks.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, CompletedTasksActivity.class)));
        buttonIncompleteTasks.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, IncompleteTasksActivity.class)));
        buttonAdminPanel.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, AdminActivity.class)));
        listViewPendingTasks.setOnItemClickListener((parent, view, position, id) -> {
            selectedTask = pendingTasksList.get(position);
            showPopupMenu(view);
        });
    }

    private void applyPermissions() {
        if (isAdmin) {
            buttonAdminPanel.setVisibility(View.VISIBLE);
            buttonCreateTask.setVisibility(View.VISIBLE);
        } else {
            buttonAdminPanel.setVisibility(View.GONE);
            buttonCreateTask.setVisibility(View.GONE);
        }
    }

    private void checkSubscription(SharedPreferences prefs) {
        String companyName = prefs.getString("companyName", "");
        if (companyName.isEmpty()) return;

        executorService.execute(() -> {
            Company company = db.companyDao().findByName(companyName);
            if (company != null) {
                long daysLeft = TimeUnit.MILLISECONDS.toDays(company.subscriptionExpiryDate - System.currentTimeMillis());
                if (daysLeft <= 7 && daysLeft > 0) {
                    runOnUiThread(() -> Toast.makeText(this, "الاشتراك ينتهي خلال " + daysLeft + " أيام", Toast.LENGTH_LONG).show());
                } else if (daysLeft <= 0) {
                    // Handle expired subscription
                }
            }
        });
    }


    private void showPopupMenu(View view) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.setOnMenuItemClickListener(this);
        popup.inflate(R.menu.task_options_menu);
        Menu menu = popup.getMenu();

        boolean isForPublicReservation = selectedTask.assignedTo.equals("للحجز العام");
        boolean isAssignedToCurrentUser = selectedTask.assignedTo.equals(currentUsername);

        menu.findItem(R.id.option_details).setVisible(true);
        menu.findItem(R.id.option_reserve).setVisible(false);
        menu.findItem(R.id.option_notify).setVisible(false);
        menu.findItem(R.id.option_complete).setVisible(false);
        menu.findItem(R.id.option_incomplete).setVisible(false);

        if (isAdmin) {
            menu.findItem(R.id.option_reserve).setVisible(isForPublicReservation);
            menu.findItem(R.id.option_notify).setVisible(!isForPublicReservation);
            menu.findItem(R.id.option_complete).setVisible(true);
            menu.findItem(R.id.option_incomplete).setVisible(true);
        } else {
            if (isAssignedToCurrentUser) {
                menu.findItem(R.id.option_complete).setVisible(true);
                menu.findItem(R.id.option_incomplete).setVisible(true);
            } else if (isForPublicReservation) {
                menu.findItem(R.id.option_reserve).setVisible(true);
            }
        }

        popup.show();
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.option_details) {
            showTaskDetails();
        } else if (itemId == R.id.option_reserve) {
            reserveTaskForCurrentUser();
        } else if (itemId == R.id.option_notify) {
            Toast.makeText(this, "سيتم تفعيل الإشعارات مع النظام السحابي", Toast.LENGTH_SHORT).show();
        } else if (itemId == R.id.option_complete) {
            showCompletionDialog(1);
        } else if (itemId == R.id.option_incomplete) {
            showCompletionDialog(2);
        }
        return true;
    }

    private void showCompletionDialog(final int newStatus) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle((newStatus == 1) ? "تقرير إنجاز المهمة" : "سبب عدم إكمال المهمة");
        final EditText input = new EditText(this);
        builder.setView(input);
        builder.setPositiveButton("حفظ", (dialog, which) -> updateTaskStatus(selectedTask, newStatus, input.getText().toString()));
        builder.setNegativeButton("إلغاء", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void showTaskDetails() {
        new AlertDialog.Builder(this)
                .setTitle("تفاصيل المهمة: " + selectedTask.title)
                .setMessage(selectedTask.details != null && !selectedTask.details.isEmpty() ? selectedTask.details : "لا توجد تفاصيل.")
                .setPositiveButton("إغلاق", null)
                .show();
    }

    private void reserveTaskForCurrentUser() {
        selectedTask.assignedTo = currentUsername;
        updateTaskStatus(selectedTask, 0, null);
    }

    private void updateTaskStatus(Task task, int newStatus, String notes) {
        task.status = newStatus;
        if (notes != null) {
            task.completionNotes = notes;
        }
        executorService.execute(() -> {
            db.taskDao().update(task);
            handler.post(this::loadTasks);
        });
    }

    private void loadTasks() {
        if (teamId.isEmpty()) return;
        executorService.execute(() -> {
            pendingTasksList = db.taskDao().getPendingTasks(teamId);
            handler.post(this::updatePendingTasksAdapter);
        });
    }

    private void updatePendingTasksAdapter() {
        List<String> pendingTaskStrings = new ArrayList<>();
        for (Task task : pendingTasksList) {
            String taskString = task.title + " (-> " + task.assignedTo + ")";
            if (task.reminderTimestamp > 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm yyyy-MM-dd", Locale.getDefault());
                taskString += " \n\u23F0 " + sdf.format(task.reminderTimestamp);
            }
            pendingTaskStrings.add(taskString);
        }
        pendingTasksAdapter.clear();
        pendingTasksAdapter.addAll(pendingTaskStrings);
        pendingTasksAdapter.notifyDataSetChanged();
    }
}
