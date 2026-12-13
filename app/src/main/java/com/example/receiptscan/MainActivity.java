package com.example.receiptscan;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.receiptscan.data.ReceiptDatabase;
import com.example.receiptscan.ui.ListScreen;
import com.example.receiptscan.ui.PcScreen;
import com.example.receiptscan.ui.PlaceholderScreen;
import com.example.receiptscan.ui.ScanScreen;
import com.example.receiptscan.ui.Screen;
import com.example.receiptscan.ui.SettingsScreen;
import com.example.receiptscan.ui.Ui;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 画面構成：上がメインウィンドウ、下がフッター（スキャン／PC連携／一覧／設定）。
 * フッターで切り替えると、そのタブの最初の画面に戻る。編集画面などはタブの上に積む。
 */
public class MainActivity extends AppCompatActivity {
    public static final int TAB_SCAN = 0, TAB_PC = 1, TAB_LIST = 2, TAB_SETTINGS = 3;
    private static final String[] TAB_LABELS = {"スキャン", "PC連携", "一覧", "設定"};
    private static final int[] TAB_ICONS = {R.drawable.ic_camera, R.drawable.ic_laptop, R.drawable.ic_list, R.drawable.ic_settings};

    /** minSdk 23 では java.util.function が使えないので自前のコールバック。 */
    public interface Callback<T> { void call(T value); }

    public final ExecutorService io = Executors.newSingleThreadExecutor();
    public ReceiptDatabase db;

    private FrameLayout content;
    private final Screen[] tabRoots = new Screen[4];
    private final ArrayDeque<Screen> stack = new ArrayDeque<>();
    private final ImageView[] tabIcons = new ImageView[4];
    private final TextView[] tabTexts = new TextView[4];
    private int currentTab = -1;

    private Callback<Boolean> cameraCallback;
    private Callback<Uri> csvCallback;
    private ActivityResultLauncher<String> cameraPermission;
    private ActivityResultLauncher<String> createCsv;
    private ActivityResultLauncher<String> createZip;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = ReceiptDatabase.get(this);
        cameraPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Callback<Boolean> cb = cameraCallback; cameraCallback = null;
            if (cb != null) cb.call(granted);
        });
        createCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            Callback<Uri> cb = csvCallback; csvCallback = null;
            if (cb != null && uri != null) cb.call(uri);
        });
        createZip = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), uri -> {
            Callback<Uri> cb = csvCallback; csvCallback = null;
            if (cb != null && uri != null) cb.call(uri);
        });

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(buildFooter(), new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        // targetSdk 35 では端まで描画されるので、システムバーの分だけ余白を入れる
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!stack.isEmpty() && stack.peek().onBackRequested()) return;
                if (stack.size() > 1) pop();
                else { setEnabled(false); getOnBackPressedDispatcher().onBackPressed(); setEnabled(true); }
            }
        });
        selectTab(state == null ? TAB_SCAN : state.getInt("tab", TAB_SCAN));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", currentTab);
    }

    private View buildFooter() {
        LinearLayout f = Ui.horizontal(this);
        f.setBackgroundColor(Ui.CARD);
        f.setElevation(Ui.dp(this, 4));
        for (int i = 0; i < 4; i++) {
            final int tab = i;
            LinearLayout item = Ui.vertical(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
            Ui.ripple(item, false);
            ImageView icon = new ImageView(this);
            icon.setImageResource(TAB_ICONS[i]);
            item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
            TextView label = Ui.text(this, TAB_LABELS[i], 11, Ui.SUB, false);
            label.setGravity(Gravity.CENTER);
            item.addView(label, new LinearLayout.LayoutParams(-1, -2));
            item.setContentDescription(TAB_LABELS[i]);
            item.setOnClickListener(v -> requestTab(tab));
            tabIcons[i] = icon; tabTexts[i] = label;
            f.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return f;
    }

    private Screen tabRoot(int tab) {
        if (tabRoots[tab] == null) {
            switch (tab) {
                case TAB_SCAN: tabRoots[tab] = new ScanScreen(this); break;
                case TAB_PC: tabRoots[tab] = new PcScreen(this); break;
                case TAB_LIST: tabRoots[tab] = new ListScreen(this); break;
                default: tabRoots[tab] = new SettingsScreen(this); break;
            }
        }
        return tabRoots[tab];
    }

    /** フッターのタブを選ぶ。積んでいた画面は閉じてタブの最初の画面を出す。 */
    /** フッターのタブを押したとき。表示中の画面に未保存の変更があれば確認してから切り替える。 */
    public void requestTab(int tab) {
        if (!stack.isEmpty() && stack.peek().onLeaveRequested(() -> selectTab(tab))) return;
        selectTab(tab);
    }

    public void selectTab(int tab) {
        if (!stack.isEmpty()) stack.peek().onHidden();
        stack.clear();
        currentTab = tab;
        for (int i = 0; i < 4; i++) {
            int color = i == tab ? Ui.PRIMARY : Ui.SUB;
            tabIcons[i].setImageTintList(ColorStateList.valueOf(color));
            tabTexts[i].setTextColor(color);
        }
        show(tabRoot(tab));
    }

    /** 今のタブの上に画面を積む（一覧→編集など）。 */
    public void push(Screen s) {
        if (!stack.isEmpty()) stack.peek().onHidden();
        show(s);
    }

    /** 積んだ画面を閉じて1つ前に戻る。 */
    public void pop() {
        if (stack.size() <= 1) return;
        stack.pop().onHidden();
        Screen prev = stack.peek();
        content.removeAllViews();
        content.addView(prev.view(), new FrameLayout.LayoutParams(-1, -1));
        prev.onShown();
    }

    private void show(Screen s) {
        stack.push(s);
        content.removeAllViews();
        View v = s.view();
        if (v.getParent() != null) ((android.view.ViewGroup) v.getParent()).removeView(v);
        content.addView(v, new FrameLayout.LayoutParams(-1, -1));
        s.onShown();
    }

    public void requestCamera(Callback<Boolean> callback) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            callback.call(true);
            return;
        }
        cameraCallback = callback;
        cameraPermission.launch(Manifest.permission.CAMERA);
    }

    /** SAFで保存先を選んでもらい、選ばれた Uri を返す。 */
    public void createCsvFile(String fileName, Callback<Uri> callback) {
        csvCallback = callback;
        createCsv.launch(fileName);
    }

    /** 保存先を選んでもらい、ZIPファイルのUriを返す。 */
    public void createZipFile(String fileName, Callback<Uri> callback) {
        csvCallback = callback;
        createZip.launch(fileName);
    }

    public void toast(String s) {
        runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show());
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (!stack.isEmpty()) stack.peek().onHidden();
        io.shutdown();
    }
}
