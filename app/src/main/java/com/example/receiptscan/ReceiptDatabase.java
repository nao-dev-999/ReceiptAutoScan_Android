package com.example.receiptscan;
import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
@Database(entities={ReceiptEntity.class},version=1,exportSchema=false)
public abstract class ReceiptDatabase extends RoomDatabase {
 public abstract ReceiptDao dao();
 private static volatile ReceiptDatabase INSTANCE;
 public static ReceiptDatabase get(Context c){
  if(INSTANCE==null)synchronized(ReceiptDatabase.class){
   if(INSTANCE==null)INSTANCE=Room.databaseBuilder(c.getApplicationContext(),ReceiptDatabase.class,"receipt_scan.db").build();
  }
  return INSTANCE;
 }
}
