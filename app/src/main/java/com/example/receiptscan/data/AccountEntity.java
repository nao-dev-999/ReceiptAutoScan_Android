package com.example.receiptscan.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** 勘定科目の候補。side は {@link #DEBIT} か {@link #CREDIT}。enabled=true の科目だけ仕訳の選択肢に出す。 */
@Entity(tableName = "accounts", indices = {@Index(value = {"side", "name"}, unique = true)})
public class AccountEntity {
    public static final String DEBIT = "debit";
    public static final String CREDIT = "credit";

    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public String side = DEBIT;
    @NonNull public String name = "";
    @ColumnInfo(defaultValue = "1") public boolean enabled = true;
    @ColumnInfo(defaultValue = "0") public int sortOrder;
}
