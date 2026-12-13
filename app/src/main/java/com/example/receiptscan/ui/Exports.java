package com.example.receiptscan.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ZipExporter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** CSV＋画像のZIPを書き出す（保存先を選ぶ／Googleドライブへ送る）。 */
public final class Exports {
    private Exports() {}

    static final String DRIVE_PACKAGE = "com.google.android.apps.docs";

    static String zipName() {
        return "receipts_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.JAPAN).format(new Date()) + ".zip";
    }

    /** 保存先（端末・Googleドライブなど）を選んでもらい、そこにZIPを書く。 */
    public static void zipToPickedFile(MainActivity host) {
        host.createZipFile(zipName(), uri -> host.io.execute(() -> {
            List<ReceiptEntity> all = host.db.receipts().all();
            try (OutputStream os = host.getContentResolver().openOutputStream(uri)) {
                int images = ZipExporter.write(os, all);
                host.toast(all.size() + "件（画像" + images + "枚）をZIPに出力しました");
            } catch (Exception e) {
                host.toast("出力に失敗しました: " + e.getMessage());
            }
        }));
    }

    /** ZIPを作ってGoogleドライブアプリに渡す。ドライブが無ければ共有先を選んでもらう。 */
    public static void zipToDrive(MainActivity host) {
        host.io.execute(() -> {
            List<ReceiptEntity> all = host.db.receipts().all();
            if (all.isEmpty()) { host.toast("出力する領収書がありません"); return; }
            File dir = new File(host.getCacheDir(), "export");
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) f.delete(); // 前回送ったファイルは残さない
            dir.mkdirs();
            File zip = new File(dir, zipName());
            try (OutputStream os = new FileOutputStream(zip)) {
                ZipExporter.write(os, all);
            } catch (Exception e) {
                host.toast("ZIPを作れませんでした: " + e.getMessage());
                return;
            }
            Uri uri = FileProvider.getUriForFile(host, host.getPackageName() + ".files", zip);
            host.runOnUiThread(() -> send(host, uri, zip.getName()));
        });
    }

    private static void send(MainActivity host, Uri uri, String name) {
        Intent send = new Intent(Intent.ACTION_SEND)
            .setType("application/zip")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TITLE, name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            host.startActivity(new Intent(send).setPackage(DRIVE_PACKAGE));
        } catch (ActivityNotFoundException e) {
            host.toast("Googleドライブアプリが見つからないため、送り先を選んでください");
            host.startActivity(Intent.createChooser(send, "ZIPを送る"));
        }
    }
}
