package com.example.myapplication;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "companies", indices = {@Index(value = {"name"}, unique = true)})
public class Company {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String name;
    public String logoUri; // URI of the company logo
    public long subscriptionExpiryDate; // Timestamp for when the subscription expires
}
