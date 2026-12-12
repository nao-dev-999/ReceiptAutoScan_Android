package com.example.receiptscan.util;

import static org.junit.Assert.assertEquals;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * 実機で撮った領収書のOCR結果（行の文字・位置・傾き）から読めるかを確かめる。
 * データは src/test/resources/receipts/*.tsv（カード番号・担当者の行は除いてある）。
 */
public class RealReceiptsTest {
    private static final String TODAY = "2026/12/13";
    private static final List<String> DEBITS = Arrays.asList("旅費交通費", "消耗品費", "会議費", "接待交際費", "雑費");
    private static final List<String> CREDITS = Arrays.asList("現金", "未払金", "普通預金");

    private static final String[] FILES = {
        "tullys_1115_a", "tullys_1115_b", "tullys_1205", "starbucks", "sanmarc",
        "doutor_rotated", "renoir_rotated", "repark", "jr_charge", "tobu_charge",
    };

    @Test public void tullys1115a() { check("tullys_1115_a"); }
    @Test public void tullys1115b() { check("tullys_1115_b"); }
    @Test public void tullys1205() { check("tullys_1205"); }
    @Test public void starbucks() { check("starbucks"); }
    @Test public void sanmarc() { check("sanmarc"); }
    @Test public void doutorRotated() { check("doutor_rotated"); }
    @Test public void renoirRotated() { check("renoir_rotated"); }
    @Test public void repark() { check("repark"); }
    @Test public void jrCharge() { check("jr_charge"); }
    @Test public void tobuCharge() { check("tobu_charge"); }

    @Test public void allFilesAreCovered() { assertEquals(10, FILES.length); }

    private void check(String name) {
        Map<String, String> expect = new HashMap<>();
        List<ReceiptParser.Line> lines = new ArrayList<>();
        load(name, expect, lines);
        ReceiptParser.Result r = ReceiptParser.parse(lines, DEBITS, CREDITS, TODAY);
        String date = expect.get("date");
        assertEquals(name + " date", "TODAY".equals(date) ? TODAY : date, r.date);
        assertEquals(name + " store", expect.get("store"), r.store);
        assertEquals(name + " amount", expect.get("amount"), r.amount);
        assertEquals(name + " debit", expect.get("debit"), r.debit);
        assertEquals(name + " credit", "現金", r.credit);
    }

    private static void load(String name, Map<String, String> expect, List<ReceiptParser.Line> lines) {
        try (InputStream in = RealReceiptsTest.class.getResourceAsStream("/receipts/" + name + ".tsv");
             BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String s;
            while ((s = br.readLine()) != null) {
                if (s.isEmpty()) continue;
                String[] c = s.split("\t", -1);
                if (s.startsWith("#")) { expect.put(c[0].substring(1), c.length > 1 ? c[1] : ""); continue; }
                lines.add(new ReceiptParser.Line(c[0], Float.parseFloat(c[1]), Float.parseFloat(c[2]),
                        Float.parseFloat(c[3]), Float.parseFloat(c[4]), Float.parseFloat(c[5]), Float.parseFloat(c[6])));
            }
        } catch (Exception e) {
            throw new AssertionError(name, e);
        }
    }
}
