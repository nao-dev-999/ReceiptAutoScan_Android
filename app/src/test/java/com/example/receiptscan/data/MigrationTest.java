package com.example.receiptscan.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** 旧バージョン（v1）の端末内データが v2 に引き継がれることを確認する。 */
@RunWith(RobolectricTestRunner.class)
public class MigrationTest {
    /** Room は画面スレッドからの DB 操作を禁止しているので、別スレッドで実行して待つ。 */
    static <T> T bg(java.util.concurrent.Callable<T> task) throws Exception {
        java.util.concurrent.ExecutorService e = java.util.concurrent.Executors.newSingleThreadExecutor();
        try { return e.submit(task).get(); } finally { e.shutdown(); }
    }

    @Test public void migratesV1Data() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        // v1 の Room が作っていたテーブルを再現する
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath("receipt_scan.db"), null);
        old.execSQL("CREATE TABLE IF NOT EXISTS `receipts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT, `store` TEXT, "
            + "`amount` TEXT, `category` TEXT, `payment` TEXT, `purpose` TEXT, `exported` INTEGER NOT NULL)");
        old.execSQL("INSERT INTO receipts (date, store, amount, category, payment, purpose, exported) VALUES "
            + "('2026-12-05', '三井のリパーク', '100', '旅費交通費', '現金', '駐車料金', 1), "
            + "('2026-11-23', 'JR東日本', '1000', '未分類', '', '', 0)");
        old.setVersion(1);
        old.close();

        ReceiptDatabase db = ReceiptDatabase.get(c);
        List<ReceiptEntity> rows = bg(() -> db.receipts().all());
        assertEquals(2, rows.size());
        ReceiptEntity r = rows.get(0);
        assertEquals("2026/12/05", r.date);
        assertEquals("三井のリパーク", r.store);
        assertEquals("100", r.amount);
        assertEquals("駐車料金", r.purpose);
        assertEquals("旅費交通費", r.debit);
        assertEquals("現金", r.credit);
        assertEquals("", r.imagePath);
        assertEquals("", rows.get(1).debit); // 未分類は未選択にする

        List<AccountEntity> credits = bg(() -> db.accounts().bySide(AccountEntity.CREDIT));
        assertEquals("現金", credits.get(0).name);
        assertTrue(bg(() -> db.accounts().enabledBySide(AccountEntity.DEBIT)).size() > 5);
        assertTrue(bg(() -> db.accounts().add(AccountEntity.CREDIT, "クレジットカード")));
        assertEquals(false, bg(() -> db.accounts().add(AccountEntity.CREDIT, "現金")));
        db.close();
    }
}
