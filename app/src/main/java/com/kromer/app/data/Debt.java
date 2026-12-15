package com.kromer.app.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "debts")
public class Debt {
    @PrimaryKey(autoGenerate = true) public long id;
    public String kind;
    public String alias;
    public String name;
    public String bank;
    public String cardType;
    public String cardNetwork;
    public String loyaltyProgram;
    public String artworkKey;
    public Long parentCardId;
    public int cutDay;
    public String paymentDueDate;
    public long openingBalanceCents;
    public long limitOrOriginalCents;
    public long monthlyPaymentCents;
    public int termMonths;
    public int capitalRateBps = 300;
    public int annualInterestRateBps;
    public long interestAtCutCents = -1;
    public long feesCents;
    public long installmentsCents;
    public long overdueCents;
    public long committedPaymentCents;
    public int fuelDiscountBps;
    public long fuelDiscountCapCents;
    public long updatedAt;
}
