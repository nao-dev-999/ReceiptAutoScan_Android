package com.example.receiptscan.ui;

import android.app.DatePickerDialog;
import android.widget.EditText;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ImageStore;
import java.util.Calendar;
import java.util.Locale;

/** スキャン画面・編集画面で共通の保存/削除処理。 */
public final class ReceiptActions {
    private ReceiptActions() {}

    /** 入力チェック。問題があればメッセージ、なければ null。 */
    public static String validate(ReceiptEntity r) {
        if (!r.date.matches("\\d{4}/\\d{2}/\\d{2}")) return "日付を選択してください";
        if (r.amount.isEmpty()) return "金額を入力してください";
        if (!r.amount.matches("\\d{1,9}")) return "金額は数字で入力してください";
        return null;
    }

    /** 入力チェック→重複確認→保存。保存できたら onSaved を画面スレッドで呼ぶ。 */
    public static void save(MainActivity host, ReceiptEntity r, Runnable onSaved) {
        String error = validate(r);
        if (error != null) { host.toast(error); return; }
        host.io.execute(() -> {
            ReceiptEntity dup = host.db.receipts().findDuplicate(r.id, r.date, r.store, r.amount);
            host.runOnUiThread(() -> {
                if (dup == null) { persist(host, r, onSaved); return; }
                Ui.confirm(host, "重複の可能性", "同じ日付・取引先・金額の領収書があります。それでも保存しますか？", "保存",
                    () -> persist(host, r, onSaved));
            });
        });
    }

    private static void persist(MainActivity host, ReceiptEntity r, Runnable onSaved) {
        host.io.execute(() -> {
            if (r.id == 0) r.id = host.db.receipts().insert(r);
            else host.db.receipts().update(r);
            host.runOnUiThread(() -> { host.toast("保存しました"); onSaved.run(); });
        });
    }

    /** 1件削除（画像も消す）。 */
    public static void delete(MainActivity host, ReceiptEntity r, Runnable onDeleted) {
        host.io.execute(() -> {
            host.db.receipts().deleteById(r.id);
            ImageStore.delete(r.imagePath);
            host.runOnUiThread(onDeleted);
        });
    }

    /** 金額を 1,234 の形にする。数字でなければそのまま。 */
    public static String yen(String amount) {
        try { return String.format(Locale.JAPAN, "%,d", Long.parseLong(amount)); }
        catch (NumberFormatException e) { return amount; }
    }

    /** 日付欄をタップでカレンダーから選ぶ形にする。値は yyyy/MM/dd。 */
    public static void attachDatePicker(EditText e) {
        e.setFocusable(false);
        e.setCursorVisible(false);
        e.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            String s = e.getText().toString();
            if (s.matches("\\d{4}/\\d{2}/\\d{2}")) {
                cal.set(Integer.parseInt(s.substring(0, 4)), Integer.parseInt(s.substring(5, 7)) - 1, Integer.parseInt(s.substring(8, 10)));
            }
            new DatePickerDialog(e.getContext(), (p, y, m, d) -> e.setText(String.format(Locale.JAPAN, "%04d/%02d/%02d", y, m + 1, d)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
    }
}
