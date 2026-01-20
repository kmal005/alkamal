package com.example.myapplication;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CompletedTasksActivity extends AppCompatActivity {

    private ListView listViewCompletedTasks;
    private ArrayAdapter<String> completedTasksAdapter;
    private String teamId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_completed_tasks);

        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        teamId = prefs.getString("teamId", "");

        listViewCompletedTasks = findViewById(R.id.listViewCompletedTasks);

        AppDatabase db = AppDatabase.getDatabase(this);
        TaskDao taskDao = db.taskDao();
        ExecutorService executorService = Executors.newSingleThreadExecutor();

        if (!teamId.isEmpty()) {
            executorService.execute(() -> {
                List<Task> completedTasksList = taskDao.getCompletedTasks(teamId);
                runOnUiThread(() -> {
                    List<String> completedTaskStrings = new ArrayList<>();
                    for (Task task : completedTasksList) {
                        String taskString = task.title + " (\u2713)";
                        if (task.completionNotes != null && !task.completionNotes.isEmpty()) {
                            taskString += "\nتقرير: " + task.completionNotes;
                        }
                        completedTaskStrings.add(taskString);
                    }
                    completedTasksAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, completedTaskStrings);
                    listViewCompletedTasks.setAdapter(completedTasksAdapter);
                });
            });
        }
    }
}
