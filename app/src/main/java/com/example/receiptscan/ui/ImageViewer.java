package com.example.receiptscan.ui;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.R;
import com.example.receiptscan.util.ImageStore;

/** 領収書画像を全画面で開き、拡大して確認する。 */
public final class ImageViewer {
    private ImageViewer() {}

    public static Dialog show(MainActivity host, String path) {
        Dialog dialog = new Dialog(host, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout root = new FrameLayout(host);
        root.setBackgroundColor(Color.BLACK);

        ZoomImageView image = new ZoomImageView(host);
        image.setContentDescription("領収書画像");
        root.addView(image, new FrameLayout.LayoutParams(-1, -1));

        TextView tip = Ui.text(host, "2本指で拡大・縮小、ダブルタップで拡大／元に戻す", 13, Color.WHITE, false);
        tip.setGravity(Gravity.CENTER);
        tip.setBackgroundColor(0x99000000);
        int p = Ui.dp(host, 8);
        tip.setPadding(p * 2, p, p * 2, p);
        root.addView(tip, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(host, 48), Ui.dp(host, 48), Gravity.TOP | Gravity.END);
        lp.setMargins(p, p, p, p);
        android.widget.ImageButton close = Ui.iconButton(host, R.drawable.ic_close, Color.WHITE, "閉じる", v -> dialog.dismiss());
        close.setBackground(Ui.round(host, 0x66000000, 24, 0));
        root.addView(close, lp);

        dialog.setContentView(root, new ViewGroup.LayoutParams(-1, -1));
        dialog.show();
        // 保存画像は長辺1600px。拡大しても粗くならないよう元の大きさで読む
        host.io.execute(() -> {
            Bitmap b = ImageStore.decode(path, 4000);
            host.runOnUiThread(() -> {
                if (b == null) { host.toast("画像を開けませんでした"); dialog.dismiss(); }
                else if (dialog.isShowing()) image.setImageBitmap(b);
            });
        });
        return dialog;
    }
}
