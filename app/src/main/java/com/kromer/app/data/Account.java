package com.kromer.app.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "accounts")
public class Account {
    @PrimaryKey(autoGenerate = true) public long id;
    public String name;
    public String bank;
    public String type;
    public long openingBalanceCents;
}
