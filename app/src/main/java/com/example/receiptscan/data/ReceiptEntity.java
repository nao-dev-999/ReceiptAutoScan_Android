package com.example.receiptscan.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 領収書1件。日付は yyyy/MM/dd、金額は数字のみの文字列で持つ。 */
@Entity(tableName = "receipts")
public class ReceiptEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    /** 取引日 yyyy/MM/dd */
    @NonNull @ColumnInfo(defaultValue = "") public String date = "";
    /** 取引先 */
    @NonNull @ColumnInfo(defaultValue = "") public String store = "";
    /** 摘要 */
    @NonNull @ColumnInfo(defaultValue = "") public String purpose = "";
    /** 金額（円、数字のみ） */
    @NonNull @ColumnInfo(defaultValue = "") public String amount = "";
    /** 借方科目 */
    @NonNull @ColumnInfo(defaultValue = "") public String debit = "";
    /** 貸方科目 */
    @NonNull @ColumnInfo(defaultValue = "") public String credit = "";
    /** アプリ内に保存した領収書画像の絶対パス。無ければ空。 */
    @NonNull @ColumnInfo(defaultValue = "") public String imagePath = "";

    public ReceiptEntity copy() {
        ReceiptEntity r = new ReceiptEntity();
        r.id = id; r.date = date; r.store = store; r.purpose = purpose; r.amount = amount;
        r.debit = debit; r.credit = credit; r.imagePath = imagePath;
        return r;
    }
}
