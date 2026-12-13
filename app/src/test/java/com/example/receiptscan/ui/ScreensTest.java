package com.example.receiptscan.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.AccountEntity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ReceiptParser;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** 各画面を実際に組み立てて操作し、確認用のスクリーンショットを build/screenshots に保存する。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-xxhdpi")
public class ScreensTest {
    /** Room は画面スレッドからの DB 操作を禁止しているので、別スレッドで実行して待つ。 */
    static <T> T bg(java.util.concurrent.Callable<T> task) throws Exception {
        java.util.concurrent.ExecutorService e = java.util.concurrent.Executors.newSingleThreadExecutor();
        try { return e.submit(task).get(); } finally { e.shutdown(); }
    }

    private ActivityController<MainActivity> controller;
    private MainActivity activity;

    @Before public void setUp() throws Exception {
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
        settle();
        File img = new File(activity.getFilesDir(), "receipts/test.jpg");
        img.getParentFile().mkdirs();
        Bitmap b = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        Paint p = new Paint();
        p.setColor(Color.DKGRAY);
        for (int y = 40; y < 380; y += 30) c.drawRect(30, y, 270, y + 10, p);
        try (FileOutputStream os = new FileOutputStream(img)) { b.compress(Bitmap.CompressFormat.JPEG, 90, os); }
        insert("2026/12/05", "三井のリパーク", "駐車料金", "100", "旅費交通費", "現金", img.getAbsolutePath());
        insert("2026/11/23", "JR東日本", "交通系ICカードへのチャージ", "1000", "旅費交通費", "未払金", "");
    }

    @After public void tearDown() throws Exception {
        controller.pause().stop().destroy();
        // テストごとに DB を作り直す（Room のシングルトンを閉じて破棄）
        java.lang.reflect.Field f = com.example.receiptscan.data.ReceiptDatabase.class.getDeclaredField("INSTANCE");
        f.setAccessible(true);
        ((com.example.receiptscan.data.ReceiptDatabase) f.get(null)).close();
        f.set(null, null);
    }

    private void insert(String date, String store, String purpose, String amount, String debit, String credit, String path) throws Exception {
        ReceiptEntity r = new ReceiptEntity();
        r.date = date; r.store = store; r.purpose = purpose; r.amount = amount; r.debit = debit; r.credit = credit; r.imagePath = path;
        bg(() -> activity.db.receipts().insert(r));
    }

    /** バックグラウンドの DB 処理と画面スレッドの処理を流し切る。 */
    private void settle() throws Exception {
        for (int i = 0; i < 20; i++) {
            Thread.sleep(30);
            ShadowLooper.idleMainLooper();
        }
    }

    private void shot(String name) throws Exception {
        settle();
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1179, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2553, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1179, 2553);
        Bitmap b = Bitmap.createBitmap(1179, 2553, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File dir = new File("build/screenshots");
        dir.mkdirs();
        try (FileOutputStream os = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, os); }
    }

    private static TextView findText(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { TextView t = findText(g.getChildAt(i), text); if (t != null) return t; }
        }
        return null;
    }

    private static ZoomImageView findZoom(View v) {
        if (v instanceof ZoomImageView) return (ZoomImageView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { ZoomImageView z = findZoom(g.getChildAt(i)); if (z != null) return z; }
        }
        return null;
    }

    private View clickableAncestor(View v) {
        while (v != null && !v.isClickable()) v = (View) v.getParent();
        return v;
    }

    @Test public void scanScreenShowsResultWindow() throws Exception {
        shot("1_scan");
        ScanScreen scan = (ScanScreen) currentScreen();
        File image = new File(activity.getFilesDir(), "receipts/scan.jpg");
        image.createNewFile();
        ReceiptParser.Result r = ReceiptParser.parse("セブン-イレブン\n2026/12/10\n文房具\n合計 ¥1,280\n現金",
            Arrays.asList("旅費交通費", "消耗品費"), Arrays.asList("現金", "未払金"), "2026/01/01");
        scan.showResult(image, r, true, Arrays.asList("旅費交通費", "消耗品費"), Arrays.asList("現金", "未払金"));
        shot("2_scan_result");
        // 同じ日付・取引先・金額が既にあれば確認ダイアログが出る（ここでは重複なし）
        assertNotNull(findText(activity.getWindow().getDecorView(), "スキャン結果"));
        clickableAncestor(findText(activity.getWindow().getDecorView(), "保存")).performClick();
        settle();
        assertEquals(3, bg(() -> activity.db.receipts().all()).size());
        ReceiptEntity saved = bg(() -> activity.db.receipts().all()).get(0);
        assertEquals("2026/12/10", saved.date);
        assertEquals("1280", saved.amount);
        assertEquals("消耗品費", saved.debit); // 結果ウィンドウの借方（推定値）がそのまま保存される
        assertEquals("現金", saved.credit);
        assertTrue(saved.imagePath.endsWith("scan.jpg"));
    }

    @Test public void listEditAndSettings() throws Exception {
        activity.selectTab(MainActivity.TAB_LIST);
        shot("3_list");
        View root = activity.getWindow().getDecorView();
        assertNotNull(findText(root, "2件"));
        clickableAncestor(findText(root, "三井のリパーク")).performClick();
        shot("4_edit");
        assertTrue(currentScreen() instanceof EditScreen);
        // 画像をタップすると全画面で開き、拡大できる
        View zoomChip = findText(activity.getWindow().getDecorView(), "タップで拡大");
        assertNotNull(zoomChip);
        clickableAncestor(zoomChip).performClick();
        settle();
        android.app.Dialog viewer = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(viewer.isShowing());
        ZoomImageView zoom = findZoom(viewer.getWindow().getDecorView());
        assertNotNull(zoom);
        viewer.getWindow().getDecorView().measure(View.MeasureSpec.makeMeasureSpec(1179, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2553, View.MeasureSpec.EXACTLY));
        viewer.getWindow().getDecorView().layout(0, 0, 1179, 2553);
        zoom.fit();
        assertEquals(1f, zoom.zoom(), 0.01f);
        zoom.zoomBy(3f, 500, 800);
        assertEquals(3f, zoom.zoom(), 0.01f);
        zoom.zoomBy(100f, 500, 800);
        assertEquals(ZoomImageView.MAX_ZOOM, zoom.zoom(), 0.01f);
        viewer.dismiss();
        settle();
        // 変更して戻ると保存するか確認し、「保存しない」で一覧に戻る（DBは変わらない）
        EditScreen edit = (EditScreen) currentScreen();
        assertTrue(!edit.changed());
        View storeLabel = findText(activity.getWindow().getDecorView(), "取引先");
        android.widget.EditText store = (android.widget.EditText) ((ViewGroup) storeLabel.getParent()).getChildAt(1);
        store.setText("三井のリパーク 2");
        assertTrue(edit.changed());
        activity.getOnBackPressedDispatcher().onBackPressed();
        settle();
        assertTrue(currentScreen() instanceof EditScreen);
        android.app.AlertDialog ask = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(ask.isShowing());
        shot("4b_edit_unsaved");
        ask.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();
        settle();
        assertTrue(currentScreen() instanceof ListScreen);
        assertEquals("三井のリパーク", bg(() -> activity.db.receipts().all()).get(0).store);

        // フッターのタブで離れるときも確認する。キャンセルは編集を続け、「保存」は保存してから切り替える
        clickableAncestor(findText(activity.getWindow().getDecorView(), "三井のリパーク")).performClick();
        settle();
        edit = (EditScreen) currentScreen();
        storeLabel = findText(activity.getWindow().getDecorView(), "取引先");
        store = (android.widget.EditText) ((ViewGroup) storeLabel.getParent()).getChildAt(1);
        store.setText("三井のリパーク 3");
        activity.requestTab(MainActivity.TAB_SETTINGS);
        settle();
        ask = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(ask.isShowing());
        ask.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick();
        settle();
        assertTrue(currentScreen() instanceof EditScreen);
        activity.requestTab(MainActivity.TAB_SETTINGS);
        settle();
        ask = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        ask.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        settle();
        assertTrue(currentScreen() instanceof SettingsScreen);
        assertEquals("三井のリパーク 3", bg(() -> activity.db.receipts().all()).get(0).store);
        // 変更が無ければ確認せずに切り替わる
        activity.selectTab(MainActivity.TAB_LIST);
        settle();
        clickableAncestor(findText(activity.getWindow().getDecorView(), "三井のリパーク 3")).performClick();
        settle();
        activity.requestTab(MainActivity.TAB_PC);
        settle();
        assertTrue(currentScreen() instanceof PcScreen);

        activity.selectTab(MainActivity.TAB_SETTINGS);
        shot("5_settings");
        clickableAncestor(findText(activity.getWindow().getDecorView(), "貸方科目を編集")).performClick();
        shot("6_credit_accounts");
        assertNotNull(findText(activity.getWindow().getDecorView(), "役員借入金"));

        activity.selectTab(MainActivity.TAB_PC);
        shot("7_pc");
        assertNotNull(findText(activity.getWindow().getDecorView(), "ZIPを作ってドライブに保存"));
        assertNotNull(findText(activity.getWindow().getDecorView(), "保存されている領収書：2件"));
        assertEquals(5, bg(() -> activity.db.accounts().bySide(AccountEntity.CREDIT)).size());
    }

    private Screen currentScreen() throws Exception {
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("stack");
        f.setAccessible(true);
        return ((java.util.ArrayDeque<Screen>) f.get(activity)).peek();
    }
}
