package com.example.receiptscan.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.R;
import com.example.receiptscan.data.AccountEntity;
import java.util.List;

/** 借方・貸方の勘定科目候補の編集。ON/OFF、上下の並び替え、＋で追加。 */
public class AccountListScreen extends Screen {
    private final String side;
    private LinearLayout rows;
    private List<AccountEntity> items;

    public AccountListScreen(MainActivity host, String side) { super(host); this.side = side; }

    private String sideName() { return AccountEntity.DEBIT.equals(side) ? "借方" : "貸方"; }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        root.addView(Ui.header(host, sideName() + "の勘定科目候補", host::pop,
            Ui.iconButton(host, R.drawable.ic_add, Ui.TEXT, "科目を追加", v -> showAddDialog())));
        ScrollView scroll = new ScrollView(host);
        LinearLayout body = Ui.vertical(host);
        int p = Ui.dp(host, 16);
        body.setPadding(p, 0, p, p);
        body.addView(Ui.text(host, "ONの科目だけが仕訳の選択肢に表示されます。∧∨で選択肢に表示する順番を変えられます。", 13, Ui.SUB, false));
        rows = Ui.vertical(host);
        body.addView(rows, Ui.matchWrap(host, 8));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        return root;
    }

    @Override public void onShown() { reload(); }

    private void reload() {
        host.io.execute(() -> {
            List<AccountEntity> list = host.db.accounts().bySide(side);
            host.runOnUiThread(() -> { items = list; render(); });
        });
    }

    private void render() {
        rows.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            AccountEntity a = items.get(i);
            LinearLayout row = Ui.horizontal(host);
            row.setPadding(0, 0, 0, 0);
            row.addView(Ui.text(host, a.name, 16, Ui.TEXT, false), Ui.weight1());
            row.addView(arrow(R.drawable.ic_up, "上へ", index > 0, () -> move(index, -1)));
            row.addView(arrow(R.drawable.ic_down, "下へ", index < items.size() - 1, () -> move(index, 1)));
            Switch sw = new Switch(host);
            sw.setChecked(a.enabled);
            sw.setContentDescription(a.name + "を選択肢に表示");
            sw.setOnCheckedChangeListener((b, checked) -> {
                a.enabled = checked;
                host.io.execute(() -> host.db.accounts().update(a));
            });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
            sp.setMarginStart(Ui.dp(host, 4));
            row.addView(sw, sp);
            rows.addView(row, new LinearLayout.LayoutParams(-1, Ui.dp(host, 52)));
        }
    }

    private ImageButton arrow(int icon, String label, boolean enabled, Runnable action) {
        ImageButton b = Ui.iconButton(host, icon, Ui.TEXT, label, v -> action.run());
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.25f);
        return b;
    }

    /** 隣と入れ替えて、並び順を0から振り直して保存する。 */
    private void move(int index, int delta) {
        int to = index + delta;
        if (to < 0 || to >= items.size()) return;
        AccountEntity a = items.remove(index);
        items.add(to, a);
        for (int i = 0; i < items.size(); i++) items.get(i).sortOrder = i;
        render();
        List<AccountEntity> snapshot = items;
        host.io.execute(() -> host.db.accounts().updateAll(snapshot));
    }

    private void showAddDialog() {
        EditText name = new EditText(host);
        name.setHint("科目名");
        name.setSingleLine(true);
        FrameLayout box = new FrameLayout(host);
        int p = Ui.dp(host, 20);
        box.setPadding(p, Ui.dp(host, 8), p, 0);
        box.addView(name);
        AlertDialog d = new AlertDialog.Builder(host).setTitle("科目を追加").setView(box)
            .setNegativeButton("キャンセル", null)
            .setPositiveButton("追加", null)
            .create();
        d.setOnShowListener(x -> d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("科目名を入力してください"); return; }
            host.io.execute(() -> {
                boolean added = host.db.accounts().add(side, n);
                host.runOnUiThread(() -> {
                    if (!added) { name.setError("同じ名前の科目があります"); return; }
                    d.dismiss();
                    reload();
                });
            });
        }));
        d.show();
    }
}
