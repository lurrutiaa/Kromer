package com.kromer.app.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.annotation.NonNull;

@Database(entities = {Transaction.class, Debt.class, Account.class}, version = 18, exportSchema = false)
public abstract class FinanceDatabase extends RoomDatabase {
    private static volatile FinanceDatabase instance;
    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN alias TEXT");
            db.execSQL("ALTER TABLE debts ADD COLUMN bank TEXT");
            db.execSQL("ALTER TABLE debts ADD COLUMN cardType TEXT");
        }
    };
    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN cardNetwork TEXT");
            db.execSQL("ALTER TABLE debts ADD COLUMN artworkKey TEXT");
        }
    };
    private static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN applyLegalDeductions INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE transactions SET applyLegalDeductions = 1 WHERE type = 'Ingreso' AND category = 'Salario'");
        }
    };
    private static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN sourceKey TEXT");
        }
    };
    private static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN capitalRateBps INTEGER NOT NULL DEFAULT 300");
            db.execSQL("ALTER TABLE debts ADD COLUMN annualInterestRateBps INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE debts ADD COLUMN interestAtCutCents INTEGER NOT NULL DEFAULT -1");
            db.execSQL("ALTER TABLE debts ADD COLUMN feesCents INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE debts ADD COLUMN installmentsCents INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE debts ADD COLUMN overdueCents INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE debts ADD COLUMN committedPaymentCents INTEGER NOT NULL DEFAULT 0");
        }
    };
    private static final Migration MIGRATION_6_7 = new Migration(6, 7) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT, bank TEXT, type TEXT, openingBalanceCents INTEGER NOT NULL)");
        }
    };
    private static final Migration MIGRATION_7_8 = new Migration(7, 8) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN termMonths INTEGER NOT NULL DEFAULT 0");
        }
    };
    private static final Migration MIGRATION_8_9 = new Migration(8, 9) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN cutDay INTEGER NOT NULL DEFAULT 0");
        }
    };
    private static final Migration MIGRATION_9_10 = new Migration(9, 10) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN parentCardId INTEGER");
        }
    };
    private static final Migration MIGRATION_10_11 = new Migration(10, 11) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN note TEXT");
        }
    };
    private static final Migration MIGRATION_11_12 = new Migration(11, 12) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN loyaltyProgram TEXT");
        }
    };
    private static final Migration MIGRATION_12_13 = new Migration(12, 13) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("UPDATE transactions SET category = 'Otros' WHERE trim(category) = 'Servicios electrónicos' COLLATE NOCASE");
        }
    };
    private static final Migration MIGRATION_13_14 = new Migration(13, 14) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN installmentMonths INTEGER NOT NULL DEFAULT 0");
        }
    };
    private static final Migration MIGRATION_14_15 = new Migration(14, 15) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN transferToAccount TEXT");
            db.execSQL("UPDATE transactions SET category = 'Supermercado' WHERE category = 'Alimentación'");
            db.execSQL("UPDATE transactions SET category = 'Vivienda y hogar' WHERE category = 'Servicios del hogar'");
            db.execSQL("UPDATE transactions SET category = 'Telefonía' WHERE category = 'Comunicaciones'");
            db.execSQL("UPDATE transactions SET category = 'Compras' WHERE category = 'Compras y entretenimiento'");
            db.execSQL("UPDATE transactions SET category = 'Otros' WHERE category = 'Servicios electrónicos'");
        }
    };
    private static final Migration MIGRATION_15_16 = new Migration(15, 16) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN paymentDueDate TEXT");
        }
    };
    private static final Migration MIGRATION_16_17 = new Migration(16, 17) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE debts ADD COLUMN fuelDiscountBps INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE debts ADD COLUMN fuelDiscountCapCents INTEGER NOT NULL DEFAULT 0");
        }
    };
    private static final Migration MIGRATION_17_18 = new Migration(17, 18) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("UPDATE transactions SET category = 'Transporte' WHERE category = 'Gasolina'");
        }
    };
    public abstract FinanceDao financeDao();
    public static FinanceDatabase get(Context context) {
        if (instance == null) synchronized (FinanceDatabase.class) {
            if (instance == null) instance = Room.databaseBuilder(context.getApplicationContext(), FinanceDatabase.class, "kromer.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18).build();
        }
        return instance;
    }
}
