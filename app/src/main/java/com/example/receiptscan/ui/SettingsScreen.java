package com.example.receiptscan.ui;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.AccountEntity;
import com.example.receiptscan.util.OcrDump;
import java.util.List;

/** 設定画面。勘定科目編集（借方・貸方）とエクスポート設定。 */
public class SettingsScreen extends Screen {
    public SettingsScreen(MainActivity host) { super(host); }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        root.addView(Ui.header(host, "設定", null));
        ScrollView scroll = new ScrollView(host);
        LinearLayout body = Ui.vertical(host);
        int p = Ui.dp(host, 12);
        body.setPadding(p, 0, p, p);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout accounts = Ui.card(host);
        accounts.addView(Ui.text(host, "勘定科目編集", 13, Ui.SUB, true));
        accounts.addView(Ui.text(host, "仕訳で選べる勘定科目の候補を編集します。ONの科目だけが選択肢に表示されます。", 13, Ui.SUB, false), Ui.matchWrap(host, 4));
        LinearLayout buttons = Ui.horizontal(host);
        buttons.addView(Ui.textButton(host, "借方科目を編集", Ui.PRIMARY, v -> host.push(new AccountListScreen(host, AccountEntity.DEBIT))));
        buttons.addView(Ui.textButton(host, "貸方科目を編集", Ui.PRIMARY, v -> host.push(new AccountListScreen(host, AccountEntity.CREDIT))));
        accounts.addView(buttons, Ui.matchWrap(host, 4));
        body.addView(accounts, Ui.matchWrap(host, 0));

        LinearLayout export = Ui.card(host);
        export.addView(Ui.text(host, "エクスポート設定", 13, Ui.SUB, true));
        export.addView(Ui.textButton(host, "CSVフォーマットをカスタマイズ", Ui.PRIMARY,
            v -> host.push(new PlaceholderScreen(host, "CSVフォーマット", true))), Ui.matchWrap(host, 4));
        body.addView(export, Ui.matchWrap(host, 12));

        if (OcrDump.enabled(host)) body.addView(debugCard(), Ui.matchWrap(host, 12));
        return root;
    }

    /** 開発用（デバッグビルドだけに出る）。読み取りルールの調査用にOCRの生テキストを保存する。 */
    private View debugCard() {
        LinearLayout card = Ui.card(host);
        card.addView(Ui.text(host, "開発者向け", 13, Ui.SUB, true));
        card.addView(Ui.text(host, "スキャン時に、読み取った生テキストを画像と同じ場所（files/receipts）に保存しています。"
            + "下のボタンで、保存済みの画像をすべて読み取り直して作り直します。", 13, Ui.SUB, false), Ui.matchWrap(host, 4));
        card.addView(Ui.textButton(host, "保存済み画像を再OCRして生テキストを保存", Ui.PRIMARY, v -> redump(v)), Ui.matchWrap(host, 4));
        return card;
    }

    private void redump(View button) {
        button.setEnabled(false);
        host.toast("読み取り中です…");
        host.io.execute(() -> {
            List<String> debits = ScanScreen.names(host.db.accounts().enabledBySide(AccountEntity.DEBIT));
            List<String> credits = ScanScreen.names(host.db.accounts().enabledBySide(AccountEntity.CREDIT));
            int n = OcrDump.redumpAll(host, debits, credits, ScanScreen.today());
            host.runOnUiThread(() -> {
                button.setEnabled(true);
                host.toast(n + "件の生テキストを保存しました");
            });
        });
    }
}
