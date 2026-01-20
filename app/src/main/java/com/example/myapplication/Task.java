package com.example.myapplication;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "tasks")
public class Task {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String title;
    public String assignedTo;
    public String details; // Task details/notes
    public String completionNotes; // Notes on completion or incompletion
    public long reminderTimestamp;
    public String teamId;

    /**
     * Task status:
     * 0: Pending
     * 1: Completed
     * 2: Incomplete
     */
    public int status;
}
