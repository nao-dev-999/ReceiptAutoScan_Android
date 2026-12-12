package com.example.receiptscan.util;

import com.example.receiptscan.data.ReceiptEntity;
import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** 一覧の全件CSV。UTF-8（BOM付き）、CRLF。列は 取引日,取引先,摘要,金額,借方,貸方。 */
public final class CsvExporter {
    private CsvExporter() {}

    public static final String HEADER = "取引日,取引先,摘要,金額,借方,貸方";
    public static void write(Writer w, List<ReceiptEntity> rows) throws IOException {
        w.write('\uFEFF');
        w.write(HEADER);
        w.write("\r\n");
        for (ReceiptEntity r : rows) {
            w.write(String.join(",", cell(r.date), cell(r.store), cell(r.purpose), cell(r.amount), cell(r.debit), cell(r.credit)));
            w.write("\r\n");
        }
    }

    static String cell(String s) {
        return "\"" + (s == null ? "" : s).replace("\"", "\"\"") + "\"";
    }
}
