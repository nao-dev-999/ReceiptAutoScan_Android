package com.example.receiptscan.util;

import android.graphics.Rect;
import com.google.mlkit.vision.text.Text;
import java.util.ArrayList;
import java.util.List;

/** ML Kit の読み取り結果を、位置付きの行（{@link ReceiptParser.Line}）に変換する。 */
public final class OcrLines {
    private OcrLines() {}

    public static List<ReceiptParser.Line> from(Text text) {
        List<ReceiptParser.Line> out = new ArrayList<>();
        if (text == null) return out;
        for (Text.TextBlock b : text.getTextBlocks()) {
            for (Text.Line l : b.getLines()) {
                Rect r = l.getBoundingBox();
                if (r == null) continue;
                out.add(new ReceiptParser.Line(l.getText(), r.left, r.top, r.right, r.bottom, l.getAngle(), l.getConfidence()));
            }
        }
        return out;
    }
}
