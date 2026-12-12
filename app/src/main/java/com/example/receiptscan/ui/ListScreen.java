package com.example.receiptscan.ui;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.R;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.CsvExporter;
import com.example.receiptscan.util.ImageStore;
import com.example.receiptscan.util.ZipExporter;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 一覧画面。ヘッダ（件数・エクスポート・全件削除）と、領収書の一覧。行をタップで編集画面へ。 */
public class ListScreen extends Screen {
    private TextView count;
    private LinearLayout rows;
    private List<ReceiptEntity> data;

    public ListScreen(MainActivity host) { super(host); }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        LinearLayout header = Ui.horizontal(host);
        header.setBackground(Ui.round(host, Ui.CARD, 12, 0));
        header.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 4), Ui.dp(host, 8));
        count = Ui.text(host, "", 20, Ui.TEXT, true);
        header.addView(count, Ui.weight1());
        header.addView(Ui.pillButton(host, "エクスポート", R.drawable.ic_export, v -> export()), new LinearLayout.LayoutParams(-2, Ui.dp(host, 36)));
        header.addView(Ui.iconButton(host, R.drawable.ic_delete, Ui.TEXT, "全件削除", v -> deleteAll()));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        int m = Ui.dp(host, 12);
        hp.setMargins(m, m, m, 0);
        root.addView(header, hp);

        ScrollView scroll = new ScrollView(host);
        rows = Ui.vertical(host);
        rows.setPadding(m, 0, m, m);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        return root;
    }

    @Override public void onShown() { reload(); }

    private void reload() {
        host.io.execute(() -> {
            List<ReceiptEntity> list = host.db.receipts().all();
            host.runOnUiThread(() -> render(list));
        });
    }

    private void render(List<ReceiptEntity> list) {
        data = list;
        count.setText(list.size() + "件");
        rows.removeAllViews();
        if (list.isEmpty()) {
            TextView empty = Ui.text(host, "保存された領収書はありません", 15, Ui.SUB, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(host, 48), 0, 0);
            rows.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        for (ReceiptEntity r : list) rows.addView(row(r), Ui.matchWrap(host, 8));
    }

    private View row(ReceiptEntity r) {
        LinearLayout row = Ui.horizontal(host);
        row.setBackground(Ui.round(host, Ui.CARD, 12, 0));
        row.setPadding(Ui.dp(host, 10), Ui.dp(host, 10), 0, Ui.dp(host, 10));
        row.addView(thumbnail(r.imagePath, 56));

        LinearLayout mid = Ui.vertical(host);
        mid.setPadding(Ui.dp(host, 12), 0, Ui.dp(host, 8), 0);
        mid.addView(Ui.text(host, r.date, 12, Ui.SUB, false));
        TextView store = Ui.text(host, r.store.isEmpty() ? "（取引先なし）" : r.store, 16, Ui.TEXT, true);
        store.setMaxLines(2);
        store.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(store);
        if (!r.purpose.isEmpty()) {
            TextView purpose = Ui.text(host, r.purpose, 12, Ui.SUB, false);
            purpose.setSingleLine(true);
            purpose.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(purpose);
        }
        row.addView(mid, Ui.weight1());
        row.addView(Ui.text(host, ReceiptActions.yen(r.amount) + " 円", 15, Ui.TEXT, false));
        row.addView(Ui.iconButton(host, R.drawable.ic_delete, Ui.TEXT, "削除", v ->
            Ui.confirm(host, "削除", "この領収書を削除しますか？", "削除", () -> ReceiptActions.delete(host, r, this::reload))));
        Ui.rippleForeground(row);
        row.setClickable(true);
        row.setOnClickListener(v -> host.push(new EditScreen(host, r.id)));
        return row;
    }

    /** 角丸の枠に画像を非同期で読み込む。画像が無ければ「画像なし」。 */
    View thumbnail(String path, int sizeDp) {
        FrameLayout box = new FrameLayout(host);
        box.setBackground(Ui.round(host, 0xFFE3E5E9, 6, 0));
        box.setClipToOutline(true);
        int px = Ui.dp(host, sizeDp);
        box.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        ImageView iv = new ImageView(host);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        if (path.isEmpty()) {
            TextView none = Ui.text(host, "画像\nなし", 10, Ui.SUB, false);
            none.setGravity(Gravity.CENTER);
            box.addView(none, new FrameLayout.LayoutParams(-1, -1));
            return box;
        }
        String key = path + "@" + px;
        Bitmap cached = Ui.THUMBS.get(key);
        if (cached != null) { iv.setImageBitmap(cached); return box; }
        host.io.execute(() -> {
            Bitmap b = ImageStore.decode(path, px * 2);
            if (b == null) return;
            Ui.THUMBS.put(key, b);
            host.runOnUiThread(() -> iv.setImageBitmap(b));
        });
        return box;
    }

    /** CSVだけか、CSVと画像をまとめたZIPかを選んでもらう。 */
    private void export() {
        if (data == null || data.isEmpty()) { host.toast("出力する領収書がありません"); return; }
        new AlertDialog.Builder(host).setTitle("エクスポート")
            .setItems(new String[] {"CSV＋領収書画像（ZIP）", "CSVのみ"}, (d, which) -> {
                if (which == 0) exportZip(); else exportCsv();
            })
            .setNegativeButton("キャンセル", null)
            .show();
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.JAPAN).format(new Date());
    }

    private void exportCsv() {
        host.createCsvFile("receipts_" + stamp() + ".csv", uri -> host.io.execute(() -> {
            List<ReceiptEntity> all = host.db.receipts().all();
            try (OutputStream os = host.getContentResolver().openOutputStream(uri);
                 Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
                CsvExporter.write(w, all);
                host.toast(all.size() + "件をCSVに出力しました");
            } catch (Exception e) {
                host.toast("CSV出力に失敗しました: " + e.getMessage());
            }
        }));
    }

    private void exportZip() {
        host.createZipFile("receipts_" + stamp() + ".zip", uri -> host.io.execute(() -> {
            List<ReceiptEntity> all = host.db.receipts().all();
            try (OutputStream os = host.getContentResolver().openOutputStream(uri)) {
                int images = ZipExporter.write(os, all);
                host.toast(all.size() + "件（画像" + images + "枚）をZIPに出力しました");
            } catch (Exception e) {
                host.toast("出力に失敗しました: " + e.getMessage());
            }
        }));
    }

    private void deleteAll() {
        if (data == null || data.isEmpty()) { host.toast("削除する領収書がありません"); return; }
        Ui.confirm(host, "全件削除", "全" + data.size() + "件の領収書を削除しますか？\n画像も削除され、元に戻せません。", "全件削除", () ->
            host.io.execute(() -> {
                for (ReceiptEntity r : host.db.receipts().all()) ImageStore.delete(r.imagePath);
                host.db.receipts().deleteAll();
                Ui.THUMBS.evictAll();
                host.runOnUiThread(this::reload);
            }));
    }
}
