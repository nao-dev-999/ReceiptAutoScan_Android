package com.example.receiptscan.ui;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.R;
import com.example.receiptscan.data.AccountEntity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ImageStore;
import java.util.ArrayList;
import java.util.List;

/** 編集画面。ヘッダ（戻る・この1件を削除・保存）、サムネイル、取引項目、仕訳（借方・貸方）。 */
public class EditScreen extends Screen {
    private final long id;
    private ReceiptEntity receipt;
    private LinearLayout body;
    private EditText dateField, storeField, purposeField, amountField;
    private Spinner debitSpinner, creditSpinner;

    public EditScreen(MainActivity host, long id) { super(host); this.id = id; }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        View trash = Ui.iconButton(host, R.drawable.ic_delete, Ui.DANGER, "この領収書を削除", v -> delete());
        TextView save = Ui.pillButton(host, "保存", 0, v -> save());
        save.setLayoutParams(new LinearLayout.LayoutParams(-2, Ui.dp(host, 36)));
        root.addView(Ui.header(host, "編集", () -> confirmLeave(host::pop), trash, save));
        ScrollView scroll = new ScrollView(host);
        body = Ui.vertical(host);
        int p = Ui.dp(host, 16);
        body.setPadding(p, 0, p, p);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        load();
        return root;
    }

    private void load() {
        host.io.execute(() -> {
            ReceiptEntity r = host.db.receipts().find(id);
            List<String> debits = names(host.db.accounts().enabledBySide(AccountEntity.DEBIT));
            List<String> credits = names(host.db.accounts().enabledBySide(AccountEntity.CREDIT));
            Bitmap image = r == null ? null : ImageStore.decode(r.imagePath, 1200);
            host.runOnUiThread(() -> {
                if (r == null) { host.toast("この領収書は削除されています"); host.pop(); return; }
                receipt = r;
                render(image, debits, credits);
            });
        });
    }

    private void render(Bitmap image, List<String> debits, List<String> credits) {
        FrameLayout imageBox = new FrameLayout(host);
        imageBox.setBackground(Ui.round(host, 0xFFE3E5E9, 12, 0));
        imageBox.setClipToOutline(true);
        if (image != null) {
            ImageView iv = new ImageView(host);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(image);
            imageBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            // タップで全画面にして拡大できる
            TextView zoom = Ui.text(host, "タップで拡大", 12, Color.WHITE, false);
            zoom.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_zoom, 0, 0, 0);
            zoom.setCompoundDrawableTintList(ColorStateList.valueOf(Color.WHITE));
            zoom.setCompoundDrawablePadding(Ui.dp(host, 4));
            zoom.setGravity(Gravity.CENTER_VERTICAL);
            zoom.setBackground(Ui.round(host, 0x99000000, 14, 0));
            zoom.setPadding(Ui.dp(host, 8), Ui.dp(host, 4), Ui.dp(host, 10), Ui.dp(host, 4));
            FrameLayout.LayoutParams zp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            zp.setMargins(0, 0, Ui.dp(host, 8), Ui.dp(host, 8));
            imageBox.addView(zoom, zp);
            imageBox.setContentDescription("領収書画像（タップで拡大）");
            imageBox.setOnClickListener(v -> ImageViewer.show(host, receipt.imagePath));
            Ui.rippleForeground(imageBox);
        } else {
            TextView none = Ui.text(host, "画像なし", 14, Ui.SUB, false);
            none.setGravity(Gravity.CENTER);
            imageBox.addView(none, new FrameLayout.LayoutParams(-1, -1));
        }
        body.addView(imageBox, new LinearLayout.LayoutParams(-1, Ui.dp(host, image != null ? 240 : 80)));

        body.addView(section("取引"));
        dateField = Ui.field(host, body, "日付", receipt.date, 0);
        ReceiptActions.attachDatePicker(dateField);
        storeField = Ui.field(host, body, "取引先", receipt.store, 0);
        purposeField = Ui.field(host, body, "摘要", receipt.purpose, 0);
        amountField = Ui.field(host, body, "金額（円）", receipt.amount, InputType.TYPE_CLASS_NUMBER);

        body.addView(section("仕訳"));
        LinearLayout card = Ui.card(host);
        card.setBackground(Ui.round(host, Ui.CARD, 6, Ui.LINE));
        debitSpinner = ReceiptActions.accountRow(host, card, "借方", debits, receipt.debit);
        creditSpinner = ReceiptActions.accountRow(host, card, "貸方", credits, receipt.credit);
        body.addView(card, Ui.matchWrap(host, 12));
    }

    private TextView section(String title) {
        TextView t = Ui.text(host, title, 13, Ui.SUB, true);
        t.setPadding(0, Ui.dp(host, 20), 0, 0);
        return t;
    }

    /** 画面の入力内容。 */
    private ReceiptEntity edited() {
        ReceiptEntity r = receipt.copy();
        r.date = dateField.getText().toString().trim();
        r.store = storeField.getText().toString().trim();
        r.purpose = purposeField.getText().toString().trim();
        r.amount = amountField.getText().toString().trim().replace(",", "");
        r.debit = ReceiptActions.selected(debitSpinner);
        r.credit = ReceiptActions.selected(creditSpinner);
        return r;
    }

    /** 読み込んだときから変わったか。 */
    boolean changed() {
        if (receipt == null || dateField == null) return false;
        ReceiptEntity r = edited();
        return !(r.date.equals(receipt.date) && r.store.equals(receipt.store) && r.purpose.equals(receipt.purpose)
            && r.amount.equals(receipt.amount) && r.debit.equals(receipt.debit) && r.credit.equals(receipt.credit));
    }

    private void save() { save(host::pop); }

    private void save(Runnable after) {
        if (receipt == null) return;
        ReceiptActions.save(host, edited(), after);
    }

    /**
     * 編集画面を離れる（←・端末の戻る・フッターのタブ）。変更があれば保存するか確認する。
     * leave は離れる処理（一覧に戻る、タブを切り替える）。保存したときは保存後に実行する。
     */
    private void confirmLeave(Runnable leave) {
        if (!changed()) { leave.run(); return; }
        new AlertDialog.Builder(host).setTitle("変更を保存しますか？")
            .setMessage("保存しないで戻ると、変更した内容は失われます。")
            .setPositiveButton("保存", (d, w) -> save(leave))
            .setNegativeButton("保存しない", (d, w) -> leave.run())
            .setNeutralButton("キャンセル", null)
            .show();
    }

    @Override public boolean onBackRequested() {
        confirmLeave(host::pop);
        return true;
    }

    @Override public boolean onLeaveRequested(Runnable leave) {
        if (!changed()) return false;
        confirmLeave(leave);
        return true;
    }

    private void delete() {
        if (receipt == null) return;
        Ui.confirm(host, "削除", "この領収書を削除しますか？", "削除", () -> ReceiptActions.delete(host, receipt, host::pop));
    }

    private static List<String> names(List<AccountEntity> list) {
        List<String> out = new ArrayList<>();
        for (AccountEntity a : list) out.add(a.name);
        return out;
    }
}
