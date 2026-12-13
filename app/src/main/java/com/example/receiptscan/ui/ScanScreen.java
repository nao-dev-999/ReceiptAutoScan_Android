package com.example.receiptscan.ui;

import android.graphics.Color;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.example.receiptscan.MainActivity;
import com.example.receiptscan.data.AccountEntity;
import com.example.receiptscan.data.ReceiptEntity;
import com.example.receiptscan.util.ImageStore;
import com.example.receiptscan.util.OcrDump;
import com.example.receiptscan.util.OcrLines;
import com.example.receiptscan.util.ReceiptParser;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * スキャン画面。撮影中の映像・スキャンボタン・スキャン結果表示ウィンドウ（初期は非表示）。
 * スキャンボタンで撮影→画像保存→OCR→結果ウィンドウ。保存ボタンで確定、撮り直すで破棄。
 */
public class ScanScreen extends Screen {
    private PreviewView preview;
    private ImageCapture imageCapture;
    private ProcessCameraProvider provider;
    private TextRecognizer recognizer;

    private View scanButton;
    private ProgressBar progress;
    private TextView message;
    private LinearLayout resultWindow;
    private EditText storeField, amountField, dateField, purposeField;
    private LinearLayout journal;
    private Spinner debitSpinner, creditSpinner;

    /** 結果ウィンドウ表示中の、まだ保存していないデータ。画像は保存済みのファイル。 */
    private ReceiptEntity pending;
    private boolean busy;
    /** 画面が表示中か。読取中に別タブへ移ったら結果を捨てるために使う。 */
    private boolean shown;

    public ScanScreen(MainActivity host) { super(host); }

    @Override protected View onCreateView() {
        FrameLayout root = new FrameLayout(host);
        root.setBackgroundColor(Color.BLACK);
        preview = new PreviewView(host);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        message = Ui.text(host, "", 15, Color.WHITE, false);
        message.setGravity(Gravity.CENTER);
        message.setShadowLayer(4, 1, 1, Color.BLACK);
        message.setPadding(Ui.dp(host, 24), 0, Ui.dp(host, 24), 0);
        root.addView(message, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        // 横向き・背景入り・折れの写真は読み取りが大きく落ちるため、撮り方を常に表示する
        TextView tip = Ui.text(host, "領収書を縦向きにして、文字がまっすぐ・画面いっぱいになるように撮ってください", 13, Color.WHITE, false);
        tip.setGravity(Gravity.CENTER);
        tip.setBackgroundColor(0x99000000);
        tip.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        root.addView(tip, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        LinearLayout bottom = Ui.vertical(host);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(Ui.dp(host, 12), 0, Ui.dp(host, 12), Ui.dp(host, 20));
        resultWindow = buildResultWindow();
        resultWindow.setVisibility(View.GONE);
        bottom.addView(resultWindow, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout buttonBox = new FrameLayout(host);
        scanButton = buildScanButton();
        buttonBox.addView(scanButton, new FrameLayout.LayoutParams(Ui.dp(host, 76), Ui.dp(host, 76), Gravity.CENTER));
        progress = new ProgressBar(host);
        progress.setVisibility(View.GONE);
        buttonBox.addView(progress, new FrameLayout.LayoutParams(Ui.dp(host, 48), Ui.dp(host, 48), Gravity.CENTER));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, Ui.dp(host, 80));
        bp.topMargin = Ui.dp(host, 12);
        bottom.addView(buttonBox, bp);
        root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return root;
    }

    private View buildScanButton() {
        FrameLayout ring = new FrameLayout(host);
        ring.setBackground(Ui.round(host, Color.WHITE, 38, 0));
        View inner = new View(host);
        inner.setBackground(Ui.round(host, Ui.PRIMARY, 32, 0));
        ring.addView(inner, new FrameLayout.LayoutParams(Ui.dp(host, 64), Ui.dp(host, 64), Gravity.CENTER));
        ring.setContentDescription("スキャン");
        ring.setClickable(true);
        ring.setFocusable(true);
        ring.setOnClickListener(v -> scan());
        return ring;
    }

    private LinearLayout buildResultWindow() {
        LinearLayout card = Ui.card(host);
        card.setElevation(Ui.dp(host, 6));
        card.addView(Ui.text(host, "スキャン結果", 16, Ui.TEXT, true));
        ScrollView scroll = new ScrollView(host);
        LinearLayout fields = Ui.vertical(host);
        scroll.addView(fields);
        storeField = Ui.field(host, fields, "取引先", "", 0);
        LinearLayout row = Ui.horizontal(host);
        LinearLayout left = Ui.vertical(host), right = Ui.vertical(host);
        amountField = Ui.field(host, left, "金額（円）", "", InputType.TYPE_CLASS_NUMBER);
        dateField = Ui.field(host, right, "日付", "", 0);
        ReceiptActions.attachDatePicker(dateField);
        LinearLayout.LayoutParams lp = Ui.weight1();
        lp.setMarginEnd(Ui.dp(host, 8));
        row.addView(left, lp);
        row.addView(right, Ui.weight1());
        fields.addView(row);
        purposeField = Ui.field(host, fields, "摘要", "", 0);
        journal = Ui.vertical(host);
        journal.setBackground(Ui.round(host, Ui.CARD, 6, Ui.LINE));
        journal.setPadding(Ui.dp(host, 12), 0, Ui.dp(host, 4), 0);
        fields.addView(journal, Ui.matchWrap(host, 12));
        card.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout buttons = Ui.horizontal(host);
        buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        buttons.addView(Ui.textButton(host, "撮り直す", Ui.SUB, v -> discard()));
        TextView save = Ui.pillButton(host, "保存", 0, v -> save());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, Ui.dp(host, 40));
        sp.setMarginStart(Ui.dp(host, 8));
        buttons.addView(save, sp);
        card.addView(buttons, Ui.matchWrap(host, 12));
        return card;
    }

    @Override public void onShown() {
        shown = true;
        host.requestCamera(granted -> {
            if (granted) { message.setText(""); bindCamera(); }
            else message.setText("カメラの権限がありません。\n端末の設定でカメラを許可してください。");
        });
    }

    @Override public void onHidden() {
        shown = false;
        if (provider != null) provider.unbindAll();
        imageCapture = null;
        discard();
    }

    private void bindCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(host);
        future.addListener(() -> {
            try {
                provider = future.get();
                Preview p = new Preview.Builder().build();
                p.setSurfaceProvider(preview.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build();
                provider.unbindAll();
                provider.bindToLifecycle(host, CameraSelector.DEFAULT_BACK_CAMERA, p, imageCapture);
            } catch (Exception e) {
                message.setText("カメラを起動できませんでした: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(host));
    }

    private void setBusy(boolean b) {
        busy = b;
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
        scanButton.setAlpha(b ? 0.4f : 1f);
    }

    private void scan() {
        if (busy || pending != null) return;
        if (imageCapture == null) { host.toast("カメラの準備中です"); return; }
        setBusy(true);
        File temp = new File(host.getCacheDir(), "capture_" + System.currentTimeMillis() + ".jpg");
        imageCapture.takePicture(new ImageCapture.OutputFileOptions.Builder(temp).build(), ContextCompat.getMainExecutor(host),
            new ImageCapture.OnImageSavedCallback() {
                @Override public void onImageSaved(@NonNull ImageCapture.OutputFileResults r) { processCapture(temp); }
                @Override public void onError(@NonNull ImageCaptureException e) {
                    temp.delete();
                    setBusy(false);
                    host.toast("撮影に失敗しました: " + e.getMessage());
                }
            });
    }

    /** 画像を保存してからOCRにかける。OCRに失敗しても結果ウィンドウは出し、手入力できるようにする。 */
    private void processCapture(File temp) {
        host.io.execute(() -> {
            File saved;
            try { saved = ImageStore.saveFromCapture(host, temp); }
            catch (Exception e) {
                host.runOnUiThread(() -> { setBusy(false); host.toast("画像の保存に失敗しました: " + e.getMessage()); });
                return;
            } finally { temp.delete(); }
            List<String> debits = names(host.db.accounts().enabledBySide(AccountEntity.DEBIT));
            List<String> credits = names(host.db.accounts().enabledBySide(AccountEntity.CREDIT));
            host.runOnUiThread(() -> {
                try {
                    if (recognizer == null) recognizer = TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build());
                    InputImage image = InputImage.fromFilePath(host, Uri.fromFile(saved));
                    recognizer.process(image)
                        .addOnSuccessListener(text -> {
                            ReceiptParser.Result r = ReceiptParser.parse(OcrLines.from(text), debits, credits, today());
                            if (OcrDump.enabled(host)) host.io.execute(() -> OcrDump.save(host, saved, text, r));
                            showResult(saved, r, true, debits, credits);
                        })
                        .addOnFailureListener(e -> showResult(saved, ReceiptParser.parse("", debits, credits, today()), false, debits, credits));
                } catch (Exception e) {
                    showResult(saved, ReceiptParser.parse("", debits, credits, today()), false, debits, credits);
                }
            });
        });
    }

    /**
     * 読み取り結果を出す。仕訳（借方・貸方）は推定値を選んだ状態で、ONの科目から選び直せる。
     * @param debits ONの借方科目 @param credits ONの貸方科目
     */
    void showResult(File image, ReceiptParser.Result r, boolean ok, List<String> debits, List<String> credits) {
        setBusy(false);
        if (!shown) { host.io.execute(() -> ImageStore.delete(image.getAbsolutePath())); return; } // 読取中に画面を離れた
        pending = new ReceiptEntity();
        pending.imagePath = image.getAbsolutePath();
        pending.debit = r.debit;
        pending.credit = r.credit;
        storeField.setText(r.store);
        amountField.setText(r.amount);
        dateField.setText(r.date);
        purposeField.setText(r.purpose);
        journal.removeAllViews();
        debitSpinner = ReceiptActions.accountRow(host, journal, "借方", debits, r.debit);
        creditSpinner = ReceiptActions.accountRow(host, journal, "貸方", credits, r.credit);
        resultWindow.setVisibility(View.VISIBLE);
        scanButton.setVisibility(View.GONE);
        if (!ok) host.toast("文字を読み取れませんでした。手入力してください");
    }

    private void save() {
        if (pending == null) return;
        pending.store = storeField.getText().toString().trim();
        pending.amount = amountField.getText().toString().trim().replace(",", "");
        pending.date = dateField.getText().toString().trim();
        pending.purpose = purposeField.getText().toString().trim();
        pending.debit = ReceiptActions.selected(debitSpinner);
        pending.credit = ReceiptActions.selected(creditSpinner);
        ReceiptEntity r = pending;
        ReceiptActions.save(host, r, () -> { if (pending == r) { pending = null; closeResult(); } });
    }

    /** 未保存の結果を捨てる（画像も消す）。 */
    private void discard() {
        if (pending != null) {
            String path = pending.imagePath;
            pending = null;
            host.io.execute(() -> ImageStore.delete(path));
        }
        if (resultWindow != null) closeResult();
    }

    private void closeResult() {
        resultWindow.setVisibility(View.GONE);
        scanButton.setVisibility(View.VISIBLE);
        storeField.setText(""); amountField.setText(""); dateField.setText(""); purposeField.setText("");
    }

    static List<String> names(List<AccountEntity> list) {
        List<String> out = new ArrayList<>();
        for (AccountEntity a : list) out.add(a.name);
        return out;
    }

    static String today() {
        return new SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN).format(new Date());
    }
}
