package com.example.receiptscan.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** 領収書画像をアプリ専用領域（filesDir/receipts）に保存・読込する。 */
public final class ImageStore {
    private static final int MAX_SIDE = 1600;
    private ImageStore() {}

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "receipts");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** カメラの一時ファイルを向きを補正・縮小して保存し、保存先を返す。 */
    public static File saveFromCapture(Context c, File captured) throws IOException {
        Bitmap bmp = decode(captured.getAbsolutePath(), MAX_SIDE);
        if (bmp == null) throw new IOException("画像を読み込めませんでした");
        File out = new File(dir(c), "receipt_" + System.currentTimeMillis() + ".jpg");
        try (OutputStream os = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, os);
        } finally {
            bmp.recycle();
        }
        return out;
    }

    /** 長辺が maxSide 程度になるよう縮小し、EXIFの向きを反映して読み込む。失敗時は null。 */
    public static Bitmap decode(String path, int maxSide) {
        if (path == null || path.isEmpty() || !new File(path).exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(path, o);
        if (bmp == null) return null;
        int deg = rotation(path);
        float scale = Math.min(1f, (float) maxSide / Math.max(bmp.getWidth(), bmp.getHeight()));
        if (deg == 0 && scale >= 1f) return bmp;
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postRotate(deg);
        Bitmap out = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
        if (out != bmp) bmp.recycle();
        return out;
    }

    private static int rotation(String path) {
        try {
            int o = new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (IOException ignored) { }
        return 0;
    }

    public static void delete(String path) {
        if (path == null || path.isEmpty()) return;
        new File(path).delete();
        new File(path + ".ocr.json").delete(); // 開発用のOCR生テキスト（OcrDump）
    }
}
