package com.example.receiptscan.util;

import com.example.receiptscan.data.ReceiptEntity;
import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** 一覧の全件CSV。UTF-8（BOM付き）、CRLF。列は 取引日,取引先,摘要,金額,借方,貸方（画像付きなら末尾に 画像ファイル）。 */
public final class CsvExporter {
    private CsvExporter() {}

    public static final String HEADER = "取引日,取引先,摘要,金額,借方,貸方";
    public static final String IMAGE_COLUMN = "画像ファイル";

    /** 行ごとの画像ファイル名。画像が無ければ空文字。 */
    public interface ImageNamer { String name(ReceiptEntity r); }

    public static void write(Writer w, List<ReceiptEntity> rows) throws IOException {
        write(w, rows, null);
    }

    /** @param images null なら画像ファイル列を出さない */
    public static void write(Writer w, List<ReceiptEntity> rows, ImageNamer images) throws IOException {
        w.write('\uFEFF');
        w.write(HEADER);
        if (images != null) w.write("," + IMAGE_COLUMN);
        w.write("\r\n");
        for (ReceiptEntity r : rows) {
            w.write(String.join(",", cell(r.date), cell(r.store), cell(r.purpose), cell(r.amount), cell(r.debit), cell(r.credit)));
            if (images != null) w.write("," + cell(images.name(r)));
            w.write("\r\n");
        }
    }

    static String cell(String s) {
        return "\"" + (s == null ? "" : s).replace("\"", "\"\"") + "\"";
    }
}
