package com.example.receiptscan.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;
import java.util.List;

@Dao
public abstract class AccountDao {
    @Query("SELECT * FROM accounts WHERE side = :side ORDER BY sortOrder, id") public abstract List<AccountEntity> bySide(String side);
    @Query("SELECT * FROM accounts WHERE side = :side AND enabled = 1 ORDER BY sortOrder, id") public abstract List<AccountEntity> enabledBySide(String side);
    @Query("SELECT COUNT(*) FROM accounts WHERE side = :side AND name = :name") public abstract int countByName(String side, String name);
    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM accounts WHERE side = :side") public abstract int maxOrder(String side);
    @Insert public abstract long insert(AccountEntity a);
    @Update public abstract void update(AccountEntity a);
    @Update public abstract void updateAll(List<AccountEntity> list);

    /** 末尾に追加する。同じ名前があれば false。 */
    @Transaction
    public boolean add(String side, String name) {
        if (countByName(side, name) > 0) return false;
        AccountEntity a = new AccountEntity();
        a.side = side; a.name = name; a.enabled = true; a.sortOrder = maxOrder(side) + 1;
        insert(a);
        return true;
    }
}
