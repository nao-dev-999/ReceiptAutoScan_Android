package com.example.receiptscan.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import com.example.receiptscan.data.ReceiptEntity;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ZipExporterTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private ReceiptEntity receipt(long id, String date, String store, String path) {
        ReceiptEntity r = new ReceiptEntity();
        r.id = id; r.date = date; r.store = store; r.amount = "100"; r.debit = "旅費交通費"; r.credit = "現金"; r.imagePath = path;
        return r;
    }

    @Test public void imagesAreNamedAfterTheirRow() throws Exception {
        File a = tmp.newFile("receipt_1.jpg");
        Files.write(a.toPath(), new byte[] {1, 2, 3});
        File b = tmp.newFile("receipt_2.jpg");
        Files.write(b.toPath(), new byte[] {4, 5});
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int images = ZipExporter.write(out, Arrays.asList(
            receipt(12, "2026/12/05", "三井のリパーク", a.getPath()),
            receipt(7, "", "A/B:店*?", b.getPath()),
            receipt(3, "2026/11/23", "画像なし", ""),
            receipt(4, "2026/11/24", "画像が消えた", new File(tmp.getRoot(), "gone.jpg").getPath())));
        assertEquals(2, images);

        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()), StandardCharsets.UTF_8)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[1024];
                int n;
                while ((n = zin.read(chunk)) > 0) buf.write(chunk, 0, n);
                entries.put(e.getName(), buf.toByteArray());
            }
        }
        assertEquals(Arrays.asList("receipts.csv", "images/20261205_三井のリパーク_100円_0012.jpg", "images/日付なし_AB店_100円_0007.jpg"),
            Arrays.asList(entries.keySet().toArray()));
        assertArrayEquals(new byte[] {1, 2, 3}, entries.get("images/20261205_三井のリパーク_100円_0012.jpg"));
        // 会計ソフトに取り込めるよう、CSVは「CSVのみ」と同じ6列のまま
        String csv = new String(entries.get("receipts.csv"), StandardCharsets.UTF_8);
        assertEquals("\uFEFF取引日,取引先,摘要,金額,借方,貸方\r\n"
            + "\"2026/12/05\",\"三井のリパーク\",\"\",\"100\",\"旅費交通費\",\"現金\"\r\n"
            + "\"\",\"A/B:店*?\",\"\",\"100\",\"旅費交通費\",\"現金\"\r\n"
            + "\"2026/11/23\",\"画像なし\",\"\",\"100\",\"旅費交通費\",\"現金\"\r\n"
            + "\"2026/11/24\",\"画像が消えた\",\"\",\"100\",\"旅費交通費\",\"現金\"\r\n", csv);
    }
}
