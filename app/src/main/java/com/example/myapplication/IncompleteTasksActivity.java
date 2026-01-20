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

public class IncompleteTasksActivity extends AppCompatActivity {

    private ListView listViewIncompleteTasks;
    private ArrayAdapter<String> incompleteTasksAdapter;
    private String teamId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incomplete_tasks);

        SharedPreferences prefs = getSharedPreferences("loginPrefs", MODE_PRIVATE);
        teamId = prefs.getString("teamId", "");

        listViewIncompleteTasks = findViewById(R.id.listViewIncompleteTasks);

        AppDatabase db = AppDatabase.getDatabase(this);
        TaskDao taskDao = db.taskDao();
        ExecutorService executorService = Executors.newSingleThreadExecutor();

        if (!teamId.isEmpty()) {
            executorService.execute(() -> {
                List<Task> incompleteTasksList = taskDao.getIncompleteTasks(teamId);
                runOnUiThread(() -> {
                    List<String> incompleteTaskStrings = new ArrayList<>();
                    for (Task task : incompleteTasksList) {
                        String taskString = task.title + " (X)";
                        if (task.completionNotes != null && !task.completionNotes.isEmpty()) {
                            taskString += "\nالسبب: " + task.completionNotes;
                        }
                        incompleteTaskStrings.add(taskString);
                    }
                    incompleteTasksAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, incompleteTaskStrings);
                    listViewIncompleteTasks.setAdapter(incompleteTasksAdapter);
                });
            });
        }
    }
}
