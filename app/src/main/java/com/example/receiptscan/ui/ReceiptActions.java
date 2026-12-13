package com.example.receiptscan.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import java.util.ArrayList;
import java.util.List;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ImageStore;
import java.util.Calendar;
import java.util.Locale;

/** スキャン画面・編集画面で共通の保存/削除処理。 */
public final class ReceiptActions {
    private ReceiptActions() {}

    static final String NONE = "（未選択）";

    /** 「借方 [科目▼]」の1行。ONの科目を選択肢にし、今の値がOFF・削除済みでも消えないよう残す。 */
    public static Spinner accountRow(Context c, LinearLayout parent, String label, List<String> options, String current) {
        if (current == null) current = "";
        List<String> items = new ArrayList<>(options);
        if (current.isEmpty()) items.add(0, NONE);
        else if (!items.contains(current)) items.add(0, current);
        LinearLayout row = Ui.horizontal(c);
        row.addView(Ui.text(c, label, 15, Ui.TEXT, false), new LinearLayout.LayoutParams(Ui.dp(c, 56), -2));
        Spinner s = new Spinner(c);
        ArrayAdapter<String> a = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(Math.max(0, items.indexOf(current.isEmpty() ? NONE : current)));
        row.addView(s, Ui.weight1());
        parent.addView(row, new LinearLayout.LayoutParams(-1, Ui.dp(c, 52)));
        return s;
    }

    /** 選ばれている科目。未選択なら空文字。 */
    public static String selected(Spinner s) {
        Object v = s == null ? null : s.getSelectedItem();
        return v == null || NONE.equals(v) ? "" : v.toString();
    }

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
