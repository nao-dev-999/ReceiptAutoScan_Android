package com.example.receiptscan.util;

import com.example.receiptscan.data.ReceiptEntity;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * CSVと領収書画像をまとめたZIP。
 * <pre>
 * receipts.csv          … 末尾の「画像ファイル」列に images/ 以下のファイル名
 * images/20261205_0012.jpg  … 取引日_領収書番号.jpg
 * </pre>
 */
public final class ZipExporter {
    private ZipExporter() {}

    public static final String CSV_NAME = "receipts.csv";
    public static final String IMAGE_DIR = "images/";

    /** 画像のZIP内パス。取引日（数字のみ）と領収書番号で一意にする。画像が無ければ空文字。 */
    public static String imagePath(ReceiptEntity r) {
        if (r.imagePath == null || r.imagePath.isEmpty() || !new File(r.imagePath).isFile()) return "";
        String day = r.date == null ? "" : r.date.replaceAll("\\D", "");
        if (day.length() != 8) day = "nodate";
        return IMAGE_DIR + day + "_" + String.format(Locale.JAPAN, "%04d", r.id) + ".jpg";
    }

    /** @return 入れた画像の枚数 */
    public static int write(OutputStream out, List<ReceiptEntity> rows) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8);
        zip.putNextEntry(new ZipEntry(CSV_NAME));
        Writer w = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
        CsvExporter.write(w, rows, ZipExporter::imagePath);
        w.flush();
        zip.closeEntry();

        int images = 0;
        byte[] buf = new byte[64 * 1024];
        for (ReceiptEntity r : rows) {
            String name = imagePath(r);
            if (name.isEmpty()) continue;
            zip.putNextEntry(new ZipEntry(name));
            try (InputStream in = new FileInputStream(r.imagePath)) {
                int n;
                while ((n = in.read(buf)) > 0) zip.write(buf, 0, n);
            }
            zip.closeEntry();
            images++;
        }
        zip.finish();
        return images;
    }
}
