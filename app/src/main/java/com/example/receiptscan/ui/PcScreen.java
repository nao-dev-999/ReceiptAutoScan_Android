package com.example.receiptscan.ui;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.R;

/** PC連携。CSVと領収書画像のZIPをGoogleドライブに保存し、PCで開く。 */
public class PcScreen extends Screen {
    private TextView count;

    public PcScreen(MainActivity host) { super(host); }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        root.addView(Ui.header(host, "PC連携", null));
        ScrollView scroll = new ScrollView(host);
        LinearLayout body = Ui.vertical(host);
        int p = Ui.dp(host, 16);
        body.setPadding(p, 0, p, p);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout send = Ui.card(host);
        send.addView(Ui.text(host, "Googleドライブに保存", 16, Ui.TEXT, true));
        TextView desc = Ui.text(host, "全件のCSVと領収書画像を1つのZIPにまとめて、Googleドライブに保存します。", 14, Ui.SUB, false);
        desc.setPadding(0, Ui.dp(host, 6), 0, 0);
        send.addView(desc);
        count = Ui.text(host, "", 14, Ui.TEXT, false);
        count.setPadding(0, Ui.dp(host, 8), 0, 0);
        send.addView(count);
        TextView button = Ui.pillButton(host, "ZIPを作ってドライブに保存", R.drawable.ic_export, v -> Exports.zipToDrive(host));
        send.addView(button, new LinearLayout.LayoutParams(-1, Ui.dp(host, 48)) {{ topMargin = Ui.dp(host, 12); }});
        send.addView(Ui.textButton(host, "保存先を選んで保存する", Ui.PRIMARY, v -> Exports.zipToPickedFile(host)),
            new LinearLayout.LayoutParams(-1, -2) {{ topMargin = Ui.dp(host, 4); }});
        body.addView(send, Ui.matchWrap(host, 8));

        LinearLayout steps = Ui.card(host);
        steps.addView(Ui.text(host, "PCで開く", 16, Ui.TEXT, true));
        String[] lines = {
            "1. スマホでGoogleドライブの保存画面が開いたら、保存先のフォルダを選んで「保存」",
            "2. PCのブラウザでGoogleドライブを開く（パソコン版Googleドライブを入れていれば、エクスプローラーの「Google Drive」から開けます）",
            "3. ZIPをダウンロードして展開する",
            "4. receipts.csv を会計ソフトに取り込み、images フォルダの画像を証憑として保存する",
        };
        for (String s : lines) {
            TextView t = Ui.text(host, s, 14, Ui.TEXT, false);
            t.setPadding(0, Ui.dp(host, 8), 0, 0);
            steps.addView(t);
        }
        TextView note = Ui.text(host, "画像のファイル名は「取引日_取引先_金額_番号.jpg」で、CSVの行と照合できます。", 13, Ui.SUB, false);
        note.setPadding(0, Ui.dp(host, 12), 0, 0);
        steps.addView(note);
        body.addView(steps, Ui.matchWrap(host, 12));
        return root;
    }

    @Override public void onShown() {
        host.io.execute(() -> {
            int n = host.db.receipts().all().size();
            host.runOnUiThread(() -> count.setText("保存されている領収書：" + n + "件"));
        });
    }
}
