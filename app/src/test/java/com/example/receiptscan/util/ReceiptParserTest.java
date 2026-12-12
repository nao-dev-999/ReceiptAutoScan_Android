package com.example.receiptscan.util;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ReceiptParserTest {
    private static final List<String> DEBITS = Arrays.asList("旅費交通費", "消耗品費", "会議費", "雑費");
    private static final List<String> CREDITS = Arrays.asList("現金", "未払金", "普通預金");

    private ReceiptParser.Result parse(String raw) { return ReceiptParser.parse(raw, DEBITS, CREDITS, "2026/01/01"); }

    @Test public void readsTypicalReceipt() {
        ReceiptParser.Result r = parse("領収書\n三井のリパーク\n2026年12月5日 10:21\n駐車料金\n小計 ¥91\n消費税 ¥9\n合計 ¥100\nお預り ¥1,000\nお釣り ¥900\nTEL 03-1234-5678");
        assertEquals("2026/12/05", r.date);
        assertEquals("三井のリパーク", r.store);
        assertEquals("100", r.amount);
        assertEquals("旅費交通費", r.debit);
        assertEquals("現金", r.credit);
        assertEquals("", r.purpose);
    }

    @Test public void totalOnNextLineAndCommas() {
        ReceiptParser.Result r = parse("株式会社サンプル商店\n2026/3/9\n合計\n¥12,345\nVISA");
        assertEquals("2026/03/09", r.date);
        assertEquals("12345", r.amount);
        assertEquals("未払金", r.credit);
    }

    @Test public void reiwaAndShortYear() {
        assertEquals("2026/04/01", parse("令和8年4月1日").date);
        assertEquals("2026/11/23", parse("26/11/23 12:00").date);
    }

    @Test public void fallsBackToMarkedLargestAmountAndToday() {
        ReceiptParser.Result r = parse("お店\n商品A 300円\n商品B ¥1,200\n登録番号T1234567890123");
        assertEquals("1200", r.amount);
        assertEquals("2026/01/01", r.date);
    }

    @Test public void unmarkedNumbersAreNotAmounts() {
        assertEquals("", parse("お店\n伝票 4567").amount);
    }

    @Test public void disabledAccountsAreNotChosen() {
        ReceiptParser.Result r = ReceiptParser.parse("タクシー\n現金", Arrays.asList("雑費"), Arrays.asList("普通預金"), "2026/01/01");
        assertEquals("雑費", r.debit);
        assertEquals("普通預金", r.credit);
        ReceiptParser.Result empty = ReceiptParser.parse("", Collections.emptyList(), Collections.emptyList(), "2026/01/01");
        assertEquals("", empty.debit);
        assertEquals("", empty.credit);
    }
}
