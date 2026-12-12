package com.example.receiptscan.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 画面部品の共通処理。レイアウトXMLを使わずコードで組み立てる。 */
public final class Ui {
    private Ui() {}

    public static final int PRIMARY = 0xFF1F5F8B;
    public static final int BG = 0xFFF2F3F6;
    public static final int CARD = 0xFFFFFFFF;
    public static final int TEXT = 0xFF1C1B1F;
    public static final int SUB = 0xFF6B6F76;
    public static final int LINE = 0xFFC9CDD3;
    public static final int DANGER = 0xFFB3261E;

    /** サムネイルのメモリキャッシュ（キーは パス@サイズ）。 */
    public static final LruCache<String, Bitmap> THUMBS = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable round(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0) g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** 白い角丸のカード。 */
    public static LinearLayout card(Context c) {
        LinearLayout l = vertical(c);
        l.setBackground(round(c, CARD, 12, 0));
        int p = dp(c, 16);
        l.setPadding(p, dp(c, 12), p, dp(c, 12));
        return l;
    }

    public static LinearLayout.LayoutParams matchWrap(Context c, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(c, topMarginDp);
        return lp;
    }

    public static LinearLayout.LayoutParams weight1() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    public static void ripple(View v, boolean borderless) {
        TypedValue tv = new TypedValue();
        int attr = borderless ? android.R.attr.selectableItemBackgroundBorderless : android.R.attr.selectableItemBackground;
        v.getContext().getTheme().resolveAttribute(attr, tv, true);
        v.setBackgroundResource(tv.resourceId);
    }

    /** 背景（角丸など）はそのままで、押したときの波紋を前面に出す。 */
    public static void rippleForeground(View v) {
        TypedValue tv = new TypedValue();
        v.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        v.setForeground(v.getContext().getDrawable(tv.resourceId));
    }

    public static ImageButton iconButton(Context c, int icon, int tint, String description, View.OnClickListener click) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setImageTintList(ColorStateList.valueOf(tint));
        b.setContentDescription(description);
        ripple(b, true);
        int p = dp(c, 12);
        b.setPadding(p, p, p, p);
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return b;
    }

    /** 青い角丸ボタン（保存・エクスポートなど）。 */
    public static TextView pillButton(Context c, String label, int icon, View.OnClickListener click) {
        TextView b = text(c, label, 14, 0xFFFFFFFF, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(c, PRIMARY, 20, 0));
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setMinHeight(dp(c, 36));
        if (icon != 0) {
            b.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
            b.setCompoundDrawableTintList(ColorStateList.valueOf(0xFFFFFFFF));
            b.setCompoundDrawablePadding(dp(c, 6));
        }
        b.setOnClickListener(click);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** 文字だけのボタン（設定画面のリンク風など）。 */
    public static TextView textButton(Context c, String label, int color, View.OnClickListener click) {
        TextView b = text(c, label, 15, color, true);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setMinHeight(dp(c, 44));
        b.setPadding(dp(c, 4), 0, dp(c, 12), 0);
        ripple(b, false);
        b.setOnClickListener(click);
        return b;
    }

    /** 小さいラベル付きの枠線入力欄。戻り値の EditText に値が入る。 */
    public static EditText field(Context c, LinearLayout parent, String label, String value, int inputType) {
        LinearLayout box = vertical(c);
        box.setBackground(round(c, CARD, 6, LINE));
        box.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 2));
        box.addView(text(c, label, 12, SUB, false));
        EditText e = new EditText(c);
        e.setText(value == null ? "" : value);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setTextColor(TEXT);
        e.setBackground(null);
        e.setPadding(0, dp(c, 2), 0, dp(c, 8));
        e.setInputType(inputType == 0 ? InputType.TYPE_CLASS_TEXT : inputType);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(box, matchWrap(c, 12));
        return e;
    }

    public static void confirm(Context c, String title, String message, String positive, Runnable onOk) {
        new AlertDialog.Builder(c).setTitle(title).setMessage(message)
            .setNegativeButton("キャンセル", null)
            .setPositiveButton(positive, (d, w) -> onOk.run())
            .show();
    }

    /** 戻る矢印・タイトル・右側の部品を並べた画面上部のヘッダ。 */
    public static LinearLayout header(Context c, String title, Runnable back, View... actions) {
        LinearLayout h = horizontal(c);
        h.setBackgroundColor(BG);
        h.setPadding(dp(c, back == null ? 16 : 4), dp(c, 4), dp(c, 8), dp(c, 4));
        h.setMinimumHeight(dp(c, 56));
        if (back != null) h.addView(iconButton(c, com.example.receiptscan.R.drawable.ic_back, TEXT, "戻る", v -> back.run()));
        TextView t = text(c, title, 20, TEXT, true);
        h.addView(t, weight1());
        for (View a : actions) {
            if (a.getLayoutParams() == null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMarginStart(dp(c, 4));
                a.setLayoutParams(lp);
            }
            h.addView(a);
        }
        return h;
    }
}
