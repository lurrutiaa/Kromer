package com.kromer.app.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "transactions")
public class Transaction {
    @PrimaryKey(autoGenerate = true) public long id;
    public long occurredAt;
    public long amountCents;
    public String type;
    public String category;
    public String description;
    public String note;
    public String account;
    public String transferToAccount;
    public String source;
    public String sourceKey;
    public String status;
    public Long debtId;
    public boolean applyLegalDeductions;
    public int installmentMonths;
}
