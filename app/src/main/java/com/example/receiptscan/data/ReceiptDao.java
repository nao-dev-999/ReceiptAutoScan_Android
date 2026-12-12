package com.example.receiptscan.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface ReceiptDao {
    @Query("SELECT * FROM receipts ORDER BY date DESC, id DESC") List<ReceiptEntity> all();
    @Query("SELECT * FROM receipts WHERE id = :id") ReceiptEntity find(long id);
    @Query("SELECT * FROM receipts WHERE id != :exceptId AND date = :date AND store = :store AND amount = :amount LIMIT 1")
    ReceiptEntity findDuplicate(long exceptId, String date, String store, String amount);
    @Insert long insert(ReceiptEntity r);
    @Update void update(ReceiptEntity r);
    @Query("DELETE FROM receipts WHERE id = :id") void deleteById(long id);
    @Query("DELETE FROM receipts") void deleteAll();
}
