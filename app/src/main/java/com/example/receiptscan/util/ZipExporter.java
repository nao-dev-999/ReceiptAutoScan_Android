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
 * receipts.csv                            … 「CSVのみ」と同じ6列（会計ソフトに取り込めるよう列は足さない）
 * images/20261205_三井のリパーク_100円_0012.jpg … 取引日_取引先_金額_領収書番号.jpg
 * </pre>
 * CSVの行とは、ファイル名の取引日・取引先・金額で照合する。番号は同じ内容の行を区別するため。
 */
public final class ZipExporter {
    private ZipExporter() {}

    public static final String CSV_NAME = "receipts.csv";
    public static final String IMAGE_DIR = "images/";

    /** ファイル名に使えない文字（Windows基準）と制御文字。 */
    private static final String BAD_CHARS = "[\\\\/:*?\"<>|\\p{Cntrl}]";
    private static final int MAX_STORE = 30;

    /** 画像のZIP内パス。画像が無ければ空文字。 */
    public static String imagePath(ReceiptEntity r) {
        if (r.imagePath == null || r.imagePath.isEmpty() || !new File(r.imagePath).isFile()) return "";
        String day = r.date == null ? "" : r.date.replaceAll("\\D", "");
        StringBuilder name = new StringBuilder(day.length() == 8 ? day : "日付なし");
        String store = r.store == null ? "" : r.store.replaceAll(BAD_CHARS, "").replaceAll("\\s+", " ").trim();
        if (store.length() > MAX_STORE) store = store.substring(0, MAX_STORE).trim();
        if (!store.isEmpty()) name.append('_').append(store);
        String amount = r.amount == null ? "" : r.amount.replaceAll("\\D", "");
        if (!amount.isEmpty()) name.append('_').append(amount).append('円');
        name.append('_').append(String.format(Locale.JAPAN, "%04d", r.id));
        return IMAGE_DIR + name.toString().replaceAll("[. ]+$", "") + ".jpg";
    }

    /** @return 入れた画像の枚数 */
    public static int write(OutputStream out, List<ReceiptEntity> rows) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8);
        zip.putNextEntry(new ZipEntry(CSV_NAME));
        Writer w = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
        CsvExporter.write(w, rows);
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
