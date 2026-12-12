package com.example.receiptscan.ui;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;

/** まだ中身を作っていない画面の枠（PC連携、CSVフォーマットカスタマイズ）。 */
public class PlaceholderScreen extends Screen {
    private final String title;
    private final boolean withBack;

    public PlaceholderScreen(MainActivity host, String title, boolean withBack) {
        super(host);
        this.title = title;
        this.withBack = withBack;
    }

    @Override protected View onCreateView() {
        LinearLayout root = Ui.vertical(host);
        root.addView(Ui.header(host, title, withBack ? host::pop : null));
        TextView t = Ui.text(host, "準備中です", 16, Ui.SUB, false);
        t.setGravity(Gravity.CENTER);
        root.addView(t, new LinearLayout.LayoutParams(-1, 0, 1f));
        return root;
    }
}
