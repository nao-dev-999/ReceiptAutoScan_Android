package com.example.receiptscan;
import androidx.room.*;
import java.util.List;
@Dao public interface ReceiptDao {
 @Query("SELECT * FROM receipts ORDER BY id DESC") List<ReceiptEntity> all();
 @Insert long insert(ReceiptEntity r);
 @Update void update(ReceiptEntity r);
 @Update void updateAll(List<ReceiptEntity> rows);
 @Query("DELETE FROM receipts WHERE id=:id") void deleteById(long id);
}
