package com.example.receiptscan;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
@Entity(tableName="receipts")
public class ReceiptEntity {
 @PrimaryKey(autoGenerate=true) public long id;
 public String date="",store="",amount="",category="未分類",payment="",purpose="";
 public boolean exported=false;
}
