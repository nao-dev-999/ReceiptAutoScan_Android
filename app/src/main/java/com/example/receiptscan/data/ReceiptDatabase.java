package com.example.receiptscan.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {ReceiptEntity.class, AccountEntity.class}, version = 2, exportSchema = false)
public abstract class ReceiptDatabase extends RoomDatabase {
    public abstract ReceiptDao receipts();
    public abstract AccountDao accounts();

    /** 初期の借方候補。名前と初期ON/OFF。 */
    static final Object[][] DEFAULT_DEBITS = {
        {"旅費交通費", true}, {"消耗品費", true}, {"会議費", true}, {"接待交際費", true},
        {"通信費", true}, {"新聞図書費", true}, {"地代家賃", true}, {"水道光熱費", true},
        {"租税公課", true}, {"支払手数料", true}, {"雑費", true}, {"仕入高", false},
    };
    /** 初期の貸方候補。 */
    static final Object[][] DEFAULT_CREDITS = {
        {"現金", true}, {"未払金", true}, {"普通預金", true}, {"事業主借", false}, {"役員借入金", false},
    };

    private static volatile ReceiptDatabase INSTANCE;

    public static ReceiptDatabase get(Context c) {
        if (INSTANCE == null) synchronized (ReceiptDatabase.class) {
            if (INSTANCE == null) INSTANCE = Room.databaseBuilder(c.getApplicationContext(), ReceiptDatabase.class, "receipt_scan.db")
                .addMigrations(MIGRATION_1_2)
                .addCallback(new Callback() {
                    @Override public void onCreate(@NonNull SupportSQLiteDatabase db) { seedAccounts(db); }
                })
                .build();
        }
        return INSTANCE;
    }

    static void seedAccounts(SupportSQLiteDatabase db) {
        seed(db, AccountEntity.DEBIT, DEFAULT_DEBITS);
        seed(db, AccountEntity.CREDIT, DEFAULT_CREDITS);
    }

    private static void seed(SupportSQLiteDatabase db, String side, Object[][] items) {
        for (int i = 0; i < items.length; i++) {
            ContentValues v = new ContentValues();
            v.put("side", side); v.put("name", (String) items[i][0]);
            v.put("enabled", (Boolean) items[i][1] ? 1 : 0); v.put("sortOrder", i);
            db.insert("accounts", SQLiteDatabase.CONFLICT_IGNORE, v);
        }
    }

    /**
     * v1 → v2。勘定科目→借方、支払方法→貸方に移し、日付を yyyy/MM/dd にそろえる。
     * 出力済みフラグは使わなくなったので捨てる。v1 は画像を保存していないので imagePath は空。
     */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `receipts_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "`date` TEXT NOT NULL DEFAULT '', `store` TEXT NOT NULL DEFAULT '', `purpose` TEXT NOT NULL DEFAULT '', "
                + "`amount` TEXT NOT NULL DEFAULT '', `debit` TEXT NOT NULL DEFAULT '', `credit` TEXT NOT NULL DEFAULT '', "
                + "`imagePath` TEXT NOT NULL DEFAULT '')");
            db.execSQL("INSERT INTO receipts_new (id, date, store, purpose, amount, debit, credit, imagePath) "
                + "SELECT id, REPLACE(COALESCE(date,''), '-', '/'), COALESCE(store,''), COALESCE(purpose,''), COALESCE(amount,''), "
                + "CASE WHEN category IS NULL OR category = '未分類' THEN '' ELSE category END, COALESCE(payment,''), '' FROM receipts");
            db.execSQL("DROP TABLE receipts");
            db.execSQL("ALTER TABLE receipts_new RENAME TO receipts");
            db.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "`side` TEXT NOT NULL, `name` TEXT NOT NULL, `enabled` INTEGER NOT NULL DEFAULT 1, `sortOrder` INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_accounts_side_name` ON `accounts` (`side`, `name`)");
            seedAccounts(db);
        }
    };
}
