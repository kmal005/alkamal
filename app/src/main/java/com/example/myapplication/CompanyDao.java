package com.example.myapplication;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

@Dao
public interface CompanyDao {
    @Insert
    long insert(Company company);

    @Query("SELECT * FROM companies WHERE name = :name")
    Company findByName(String name);
}
