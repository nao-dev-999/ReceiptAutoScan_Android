package com.example.receiptscan.ui;

import android.view.View;
import com.example.receiptscan.MainActivity;

/** メインウィンドウに表示する1画面。View は最初の表示時に1回だけ作る。 */
public abstract class Screen {
    protected final MainActivity host;
    private View view;

    protected Screen(MainActivity host) { this.host = host; }

    public final View view() {
        if (view == null) view = onCreateView();
        return view;
    }

    protected abstract View onCreateView();

    /** 表示されるたびに呼ばれる（データの再読込など）。 */
    public void onShown() {}

    /** 非表示になるときに呼ばれる（カメラ停止・未保存画像の破棄など）。 */
    public void onHidden() {}

    /** 戻る操作を画面で引き受けるなら true（未保存の確認など）。 */
    public boolean onBackRequested() { return false; }

    /**
     * フッターのタブでこの画面を離れようとしたときに呼ばれる。
     * 確認などで引き受けるなら true を返し、離れてよくなったら leave を実行する。
     */
    public boolean onLeaveRequested(Runnable leave) { return false; }
}
