package com.example.receiptscan.util;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Rect;
import android.net.Uri;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * 開発用：OCRの生テキストと各行の位置を、画像と同じフォルダに「画像名.ocr.json」で保存する。
 * 読み取りルールの調査・テスト用。デバッグビルドでだけ動く。
 */
public final class OcrDump {
    private OcrDump() {}

    /** Android Studio から入れたデバッグビルドなら true。 */
    public static boolean enabled(Context c) {
        return (c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    public static File fileFor(File image) {
        return new File(image.getParentFile(), image.getName() + ".ocr.json");
    }

    /** 失敗しても例外は投げない（読み取り本体の邪魔をしない）。 */
    public static void save(Context c, File image, Text text, ReceiptParser.Result parsed) {
        if (!enabled(c) || image == null || text == null) return;
        try (OutputStream os = new FileOutputStream(fileFor(image))) {
            os.write(toJson(image, text, parsed).toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | JSONException ignored) { }
    }

    /**
     * 保存済みの領収書画像をすべてOCRし直し、ocr.json を作り直す。メインスレッド以外で呼ぶこと。
     * @return 保存できた件数
     */
    public static int redumpAll(Context c, List<String> debits, List<String> credits, String today) {
        File[] files = ImageStore.dir(c).listFiles((d, name) -> name.endsWith(".jpg"));
        if (files == null) return 0;
        TextRecognizer recognizer = TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build());
        int ok = 0;
        try {
            for (File f : files) {
                try {
                    fileFor(f).delete();
                    Text text = Tasks.await(recognizer.process(InputImage.fromFilePath(c, Uri.fromFile(f))));
                    save(c, f, text, ReceiptParser.parse(OcrLines.from(text), debits, credits, today));
                    if (fileFor(f).exists()) ok++;
                } catch (Exception ignored) { } // 1枚失敗しても残りは続ける
            }
        } finally {
            recognizer.close();
        }
        return ok;
    }

    static JSONObject toJson(File image, Text text, ReceiptParser.Result parsed) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("image", image.getName());
        root.put("rawText", text.getText());
        JSONArray blocks = new JSONArray();
        for (Text.TextBlock b : text.getTextBlocks()) {
            JSONObject jb = new JSONObject();
            jb.put("box", box(b.getBoundingBox()));
            JSONArray lines = new JSONArray();
            for (Text.Line l : b.getLines()) {
                JSONObject jl = new JSONObject();
                jl.put("text", l.getText());
                jl.put("box", box(l.getBoundingBox()));
                jl.put("angle", (double) l.getAngle());
                jl.put("confidence", (double) l.getConfidence());
                lines.put(jl);
            }
            jb.put("lines", lines);
            blocks.put(jb);
        }
        root.put("blocks", blocks);
        if (parsed != null) {
            JSONObject p = new JSONObject();
            p.put("date", parsed.date);
            p.put("store", parsed.store);
            p.put("amount", parsed.amount);
            p.put("debit", parsed.debit);
            p.put("credit", parsed.credit);
            root.put("parsed", p);
        }
        return root;
    }

    /** [left, top, right, bottom]。位置が無ければ null。 */
    private static Object box(Rect r) {
        if (r == null) return JSONObject.NULL;
        JSONArray a = new JSONArray();
        a.put(r.left); a.put(r.top); a.put(r.right); a.put(r.bottom);
        return a;
    }
}
