package com.example.myapplication;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TaskDao {
    @Insert
    void insert(Task task);

    @Update
    void update(Task task);

    @Query("SELECT * FROM tasks WHERE status = 0 AND teamId = :teamId ORDER BY id DESC")
    List<Task> getPendingTasks(String teamId);

    @Query("SELECT * FROM tasks WHERE status = 1 AND teamId = :teamId ORDER BY id DESC")
    List<Task> getCompletedTasks(String teamId);

    @Query("SELECT * FROM tasks WHERE status = 2 AND teamId = :teamId ORDER BY id DESC")
    List<Task> getIncompleteTasks(String teamId);
}
