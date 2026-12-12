package com.example.receiptscan.util;

import static org.junit.Assert.assertEquals;

import com.example.receiptscan.data.ReceiptEntity;
import java.io.StringWriter;
import java.util.Collections;
import org.junit.Test;

public class CsvExporterTest {
    @Test public void writesBomHeaderAndQuotedRows() throws Exception {
        ReceiptEntity r = new ReceiptEntity();
        r.date = "2026/12/05"; r.store = "三井の\"リパーク\""; r.purpose = "駐車料金, 2時間"; r.amount = "100";
        r.debit = "旅費交通費"; r.credit = "現金";
        StringWriter w = new StringWriter();
        CsvExporter.write(w, Collections.singletonList(r));
        assertEquals("﻿取引日,取引先,摘要,金額,借方,貸方\r\n"
            + "\"2026/12/05\",\"三井の\"\"リパーク\"\"\",\"駐車料金, 2時間\",\"100\",\"旅費交通費\",\"現金\"\r\n", w.toString());
    }
}
