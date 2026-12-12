package com.example.receiptscan.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OCR結果から取引日・取引先・金額・仕訳候補を推定する。Androidに依存しない。
 *
 * <p>OCRは文字を「ブロック」単位で返すため、「合計」と「¥670」が離れた行に出ることがある。
 * 行の位置（{@link Line}）が分かるときは、ラベルと同じ高さにある数字を金額として拾う。
 */
public final class ReceiptParser {
    private ReceiptParser() {}

    public static final class Result {
        public String date = "", store = "", amount = "", purpose = "", debit = "", credit = "";
    }

    /** OCRの1行。座標は画像のピクセル、angle は度（時計回りが正）。 */
    public static final class Line {
        public final String text;
        public final float left, top, right, bottom, angle, confidence;

        public Line(String text, float left, float top, float right, float bottom, float angle, float confidence) {
            this.text = text == null ? "" : text;
            this.left = left; this.top = top; this.right = right; this.bottom = bottom;
            this.angle = angle; this.confidence = confidence;
        }

        float cx() { return (left + right) / 2; }
        float cy() { return (top + bottom) / 2; }
    }

    private static final Pattern DATE_YMD = Pattern.compile("(20\\d{2})\\s*[年./-]\\s*(\\d{1,2})\\s*[月./-]\\s*(\\d{1,2})");
    private static final Pattern DATE_REIWA = Pattern.compile("令和\\s*(\\d{1,2}|元)\\s*年\\s*(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日");
    private static final Pattern DATE_SHORT = Pattern.compile("(?<![\\d])(\\d{2})\\s*[/.]\\s*(\\d{1,2})\\s*[/.]\\s*(\\d{1,2})(?![\\d])");

    /**
     * 金額らしい数字。¥はOCRで V・Y・W・+ などに化けやすいので、数字の直前ならマークとして扱う。
     * 円は F9 に化けることがある。
     */
    private static final Pattern MONEY = Pattern.compile(
            "(?<![\\d.,，:A-Za-z])([¥￥\\\\VYWy+*])?\\s*(\\d{1,3}(?:[,，.]\\s?\\d{3})+|\\d{1,9})(?![\\d:])\\s*(円|F9)?(\\s*[)）])?");
    private static final Pattern TOTAL_LABEL = Pattern.compile(
            "(合\\s*計|領収金額|お会計|ご請求|請求額|お買上|現\\s*計|TOTAL|Total)");
    private static final Pattern NOT_TOTAL = Pattern.compile(
            "(小\\s*計|本体|お預|預り|お釣|釣銭|おつり|消費税|税額|内税|外税|税合計|対象|点数|個数|入金|含む|含み)");
    /** 「¥1,090-」「¥420ー」のように、末尾に線を引いた手書き風の領収金額。数字の間の空白は読み違い。 */
    private static final Pattern DASH_AMOUNT = Pattern.compile(
            "[¥￥\\\\VYW*+]\\s*(\\d(?:[\\d,，\\s]*\\d)?)\\s*[-ー－—](?!\\d)");
    /** 年/月の後の「1 1」のように、1桁ずつ離れて読まれた数字。 */
    private static final Pattern SPLIT_DIGIT = Pattern.compile("(?<=[/年.\\-]\\d) (?=\\d)");
    /** 店名が入っていそうな語。 */
    private static final Pattern SHOP_WORD = Pattern.compile("(CAFE|Cafe|CAFFE|COFFEE|Coffee|カフェ|珈琲|コーヒー|喫茶|店$)");
    /** 「金1000円」「金額 ¥360」のように、金の直後に金額が書かれた形。 */
    private static final Pattern KIN_AMOUNT = Pattern.compile(
            "(?<![現入料税代預返])金\\s*[額期]?\\s*[¥￥\\\\VYW]?\\s*(\\d{1,3}(?:[,，]\\s?\\d{3})+|\\d{1,9})\\s*(円|F9|-|－)");
    /** 金額でない数字を含む行。 */
    private static final Pattern NOT_MONEY_LINE = Pattern.compile("(TEL|Tel|FAX|電話|登録番号|番号|No|担当|〒)");
    /** 「(1点)」の数字を金額と取り違えないよう消す。 */
    private static final Pattern ITEM_COUNT = Pattern.compile("\\d+\\s*点");

    /** よく使う店。見つかれば表記ゆれのない名前にする。 */
    private static final String[][] STORES = {
        {"タリーズ|TULLY", "タリーズコーヒー"},
        {"スターバックス|STARBUCKS", "スターバックス"},
        {"ドトール|DOUTOR", "ドトールコーヒー"},
        {"サンマルク", "サンマルクカフェ"},
        {"ルノアール", "喫茶室ルノアール"},
        {"コメダ", "コメダ珈琲店"},
        {"ベローチェ|VELOCE", "カフェ・ベローチェ"},
        {"エクセルシオール", "エクセルシオールカフェ"},
        {"イタリアン.?トマト|ITALIAN TOMATO", "イタリアントマト"},
        {"JAPAN RAIL CAFE", "JAPAN RAIL CAFE"},
        {"三井のリ[パバ]|リ[パバ][ー-]ク", "三井のリパーク"},
        {"タイムズ", "タイムズ"},
        {"JR東日本|ＪＲ東日本", "JR東日本"},
        {"東武鉄道", "東武鉄道"},
        {"東京メトロ", "東京メトロ"},
        {"セブン-イレブン|セブンイレブン", "セブン-イレブン"},
        {"ファミリーマート", "ファミリーマート"},
        {"ローソン", "ローソン"},
    };
    private static final Pattern COMPANY = Pattern.compile("(株式会社|有限会社|\\(株\\)|（株）)");
    private static final Pattern NOT_STORE = Pattern.compile(
            "(領収|レシート|合計|小計|税|様|上記|但し|TEL|Tel|電話|〒|No\\.|ありがとう|いらっしゃい|毎度|お預|お釣|現金|カード|発行|番号"
                    + "|場合|保管|下さい|ください|お願い|正に|として|時刻|日付|取引|内容|担当)");
    private static final Pattern HAS_JAPANESE = Pattern.compile("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}]");

    /** 借方の推定キーワード。上から順に、有効な科目だけ採用する。取引先名→全文の順で当てる。 */
    private static final String[][] DEBIT_RULES = {
        {"旅費交通費", "電車|バス|タクシー|交通|乗車|運賃|駐車|パーキング|リパーク|高速|Suica|PASMO|ICカード|JR|鉄道|メトロ|チャージ"},
        {"会議費", "カフェ|CAFE|Cafe|CAFFE|COFFEE|Coffee|喫茶|珈琲|コーヒー|会議室|ドトール|スターバックス|タリーズ|サンマルク|ルノアール|コメダ|ベローチェ"},
        {"接待交際費", "居酒屋|レストラン|御食事|お食事|飲食|ダイニング|酒場"},
        {"新聞図書費", "書籍|書店|新聞|雑誌|ブックス"},
        {"通信費", "切手|郵便|はがき|レターパック|通信"},
        {"租税公課", "収入印紙|印紙"},
        {"支払手数料", "手数料|振込"},
        {"消耗品費", "文具|文房具|事務用品|消耗品|ホームセンター|電池|コピー"},
    };
    private static final Pattern CASH = Pattern.compile("(現金|お預り|お預かり|預り|お釣|釣銭|おつり)");
    private static final Pattern CARD = Pattern.compile("(クレジット|VISA|Visa|Mastercard|MasterCard|JCB|AMEX|American Express|カード払)");

    /**
     * 位置の分からない文字列から読む（1行ずつ上から並んでいるとみなす）。
     * @param raw OCR全文
     * @param enabledDebits ONの借方科目（並び順）
     * @param enabledCredits ONの貸方科目（並び順）
     * @param today 日付が読めなかったときの値（yyyy/MM/dd）
     */
    public static Result parse(String raw, List<String> enabledDebits, List<String> enabledCredits, String today) {
        String text = raw == null ? "" : raw.replace('\r', '\n');
        List<Line> lines = new ArrayList<>();
        String[] split = text.split("\n");
        for (int i = 0; i < split.length; i++) lines.add(new Line(split[i], 0, i * 10f, 100, i * 10f + 8, 0, 1));
        return parse(lines, false, enabledDebits, enabledCredits, today);
    }

    /** OCRの各行の位置を使って読む。 */
    public static Result parse(List<Line> lines, List<String> enabledDebits, List<String> enabledCredits, String today) {
        return parse(lines, true, enabledDebits, enabledCredits, today);
    }

    private static Result parse(List<Line> in, boolean geometry, List<String> debits, List<String> credits, String today) {
        Layout lay = new Layout(in == null ? Collections.emptyList() : in, geometry);
        StringBuilder sb = new StringBuilder();
        for (Line l : lay.lines) sb.append(l.text).append('\n');
        String text = sb.toString();

        Result r = new Result();
        String d = findDate(text);
        r.date = d != null ? d : today;
        long amount = findAmount(lay);
        r.amount = amount < 0 ? "" : String.valueOf(amount);
        r.store = findStore(lay, text);
        r.debit = guessDebit(r.store, text, debits);
        r.credit = guessCredit(text, credits);
        return r;
    }

    // ---- 行の並び ----

    /** 傾きを補正した座標で、行を読む順（上→下、左→右）に並べたもの。 */
    static final class Layout {
        final List<Line> lines;
        final boolean geometry;
        private final double angle, sin, cos;

        Layout(List<Line> in, boolean geometry) {
            this.geometry = geometry;
            angle = geometry ? dominantAngle(in) : 0;
            double a = Math.toRadians(angle);
            sin = Math.sin(a);
            cos = Math.cos(a);
            lines = new ArrayList<>(in);
            if (geometry) Collections.sort(lines, (p, q) -> Double.compare(row(p), row(q)));
        }

        /** 文字の並ぶ向きに直交する座標（同じ行なら近い値になる）。 */
        double row(Line l) { return -sin * l.cx() + cos * l.cy(); }
        /**
         * 2行が同じ行に並んでいるか。折れた領収書では部分ごとに向きが違うので、
         * 4文字以上ある行はその行自身の傾きで比べる（短い行の傾きは当てにならないので全体の向き）。
         * @return 同じ行で b が a より右にあれば、行のずれ（小さいほど近い）。そうでなければ -1
         */
        double sameRow(Line a, Line b, double tolerance) {
            double deg = a.text.trim().length() >= 4 ? a.angle : angle;
            double r = Math.toRadians(deg), s = Math.sin(r), c = Math.cos(r);
            if (c * b.cx() + s * b.cy() <= c * a.cx() + s * a.cy()) return -1;
            double dist = Math.abs((-s * b.cx() + c * b.cy()) - (-s * a.cx() + c * a.cy()));
            boolean sideways = Math.abs(s) > Math.abs(c);
            double ta = sideways ? a.right - a.left : a.bottom - a.top;
            double tb = sideways ? b.right - b.left : b.bottom - b.top;
            return dist < Math.max(ta, tb) * tolerance ? dist : -1;
        }

        /** 文字数で重みを付けた角度の中央値。写真が横向きでも行をそろえられるようにする。 */
        private static double dominantAngle(List<Line> in) {
            List<float[]> a = new ArrayList<>();
            int total = 0;
            for (Line l : in) {
                int w = l.text.trim().length();
                if (w == 0) continue;
                a.add(new float[] {l.angle, w});
                total += w;
            }
            if (a.isEmpty()) return 0;
            Collections.sort(a, (p, q) -> Float.compare(p[0], q[0]));
            int acc = 0;
            for (float[] p : a) { acc += (int) p[1]; if (acc * 2 >= total) return p[0]; }
            return 0;
        }
    }

    // ---- 日付 ----

    static String findDate(String text) {
        text = SPLIT_DIGIT.matcher(text).replaceAll("");
        Matcher m = DATE_YMD.matcher(text);
        while (m.find()) { String s = ymd(m.group(1), m.group(2), m.group(3)); if (s != null) return s; }
        m = DATE_REIWA.matcher(text);
        while (m.find()) {
            int y = "元".equals(m.group(1)) ? 1 : Integer.parseInt(m.group(1));
            String s = ymd(String.valueOf(2018 + y), m.group(2), m.group(3)); if (s != null) return s;
        }
        m = DATE_SHORT.matcher(text);
        while (m.find()) { String s = ymd("20" + m.group(1), m.group(2), m.group(3)); if (s != null) return s; }
        return null;
    }

    private static String ymd(String y, String mo, String d) {
        int yy = Integer.parseInt(y), mm = Integer.parseInt(mo), dd = Integer.parseInt(d);
        if (yy < 2000 || yy > 2099 || mm < 1 || mm > 12 || dd < 1 || dd > 31) return null;
        return String.format(Locale.JAPAN, "%04d/%02d/%02d", yy, mm, dd);
    }

    // ---- 金額 ----

    /** 金額の候補になる数字。 */
    static final class Money {
        final long value;
        final boolean marked;
        final String digits;
        /** 「(10%対象 ¥670)」のように閉じかっこが付いた内訳の数字。 */
        final boolean inParen;

        Money(long value, boolean marked, String digits, boolean inParen) {
            this.value = value; this.marked = marked; this.digits = digits; this.inParen = inParen;
        }
    }

    static List<Money> moneys(String line) {
        List<Money> out = new ArrayList<>();
        Matcher m = MONEY.matcher(ITEM_COUNT.matcher(line).replaceAll(" "));
        while (m.find()) {
            String raw = m.group(2);
            String digits = raw.replaceAll("[,，.\\s]", "");
            if (digits.isEmpty() || digits.length() > 9) continue;
            long n = Long.parseLong(digits);
            if (n <= 0) continue;
            out.add(new Money(n, m.group(1) != null || m.group(3) != null, raw.matches("\\d+") ? digits : "," + digits, m.group(4) != null));
        }
        return out;
    }

    /**
     * 1. 「合計」「領収金額」などのラベルと同じ行にある数字（位置が無ければ同じ行か次の行）。
     * 2. 「金1000円」の形。
     * 3. 見つからなければ、¥/円付きの数字のうち最も多く出てくるもの（同数なら大きい方）。
     */
    static long findAmount(Layout lay) {
        List<Line> lines = lay.lines;
        Map<Long, Integer> seen = new HashMap<>();
        for (Line l : lines) for (Money m : moneys(l.text)) seen.merge(m.value, 1, Integer::sum);

        List<Long> found = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Line label = lines.get(i);
            Matcher lm = TOTAL_LABEL.matcher(label.text);
            if (!lm.find() || NOT_TOTAL.matcher(label.text).find()) continue;
            long v = last(moneys(label.text.substring(lm.end())), seen);
            if (v < 0) v = valueBeside(lay, i, seen);
            if (v > 0) found.add(v);
        }
        for (Line l : lines) {
            Matcher d = DASH_AMOUNT.matcher(l.text);
            while (d.find()) {
                String digits = d.group(1).replaceAll("[,，\\s]", "");
                if (digits.length() <= 9 && Long.parseLong(digits) > 0) found.add(Long.parseLong(digits));
            }
            Matcher m = KIN_AMOUNT.matcher(l.text);
            while (m.find()) {
                long n = Long.parseLong(m.group(1).replaceAll("[,，\\s]", ""));
                if (n > 0) found.add(n);
            }
        }
        if (!found.isEmpty()) return mostCommon(found);

        List<Long> marked = new ArrayList<>();
        for (Line l : lines) {
            if (NOT_TOTAL.matcher(l.text).find() || NOT_MONEY_LINE.matcher(l.text).find()) continue;
            for (Money m : moneys(l.text)) if (m.marked) marked.add(m.value);
        }
        return marked.isEmpty() ? -1 : mostCommon(marked);
    }

    /** ラベル行の右、同じ高さにある数字。位置が無いときは次の行。 */
    private static long valueBeside(Layout lay, int i, Map<Long, Integer> seen) {
        Line label = lay.lines.get(i);
        if (!lay.geometry) {
            if (i + 1 >= lay.lines.size()) return -1;
            String next = lay.lines.get(i + 1).text;
            return NOT_TOTAL.matcher(next).find() ? -1 : last(moneys(next), seen);
        }
        long best = -1;
        double bestDist = Double.MAX_VALUE;
        for (Line l : lay.lines) {
            if (l == label) continue;
            if (NOT_TOTAL.matcher(l.text).find() || NOT_MONEY_LINE.matcher(l.text).find()) continue;
            double dist = lay.sameRow(label, l, 0.75);
            if (dist < 0 || dist >= bestDist) continue;
            long v = last(moneys(l.text), seen);
            if (v > 0) { best = v; bestDist = dist; }
        }
        return best;
    }

    /** 行の最後の数字。印の無い「4670」が他の場所の「670」と合うなら、先頭の4は¥の読み違いとみなす。 */
    private static long last(List<Money> ms, Map<Long, Integer> seen) {
        if (ms.isEmpty()) return -1;
        Money m = ms.get(ms.size() - 1);
        if (m.inParen) return -1;
        // カンマ無しの4桁以上で先頭が4なら、¥の読み違いとみなす（4,670円のような額はふつうカンマ付きで印字される）
        if (!m.marked && m.digits.length() >= 4 && m.digits.charAt(0) == '4') {
            long rest = Long.parseLong(m.digits.substring(1));
            if (rest > 0) return rest;
        }
        return m.value;
    }

    private static long mostCommon(List<Long> values) {
        Map<Long, Integer> count = new HashMap<>();
        for (long v : values) count.merge(v, 1, Integer::sum);
        long best = -1;
        int bestCount = 0;
        for (Map.Entry<Long, Integer> e : count.entrySet()) {
            if (e.getValue() > bestCount || (e.getValue() == bestCount && e.getKey() > best)) {
                best = e.getKey();
                bestCount = e.getValue();
            }
        }
        return best;
    }

    // ---- 取引先 ----

    /** よく使う店 → 「株式会社」の行 → 上の方にある店名らしい行。 */
    static String findStore(Layout lay, String text) {
        for (String[] s : STORES) if (Pattern.compile(s[0]).matcher(text).find()) return s[1];
        for (Line l : lay.lines) {
            if (COMPANY.matcher(l.text).find()) return l.text.trim().replaceAll("[、。,.，．\\s]+$", "");
        }
        List<Line> candidates = new ArrayList<>();
        for (Line l : lay.lines) {
            String t = l.text.trim();
            if (t.length() < 2 || t.length() > 40) continue;
            if (t.matches(".*\\d{2,}.*") || NOT_STORE.matcher(t.replaceAll("\\s", "")).find()) continue;
            if (l.confidence < 0.3f || hasPriceBeside(lay, l)) continue;
            candidates.add(l);
        }
        for (Line l : candidates) if (SHOP_WORD.matcher(l.text.trim()).find()) return l.text.trim();
        for (Line l : candidates) {
            String t = l.text.trim();
            if (HAS_JAPANESE.matcher(t).find() || (t.matches(".*[A-Za-z]{3,}.*") && l.confidence >= 0.6f)) return t;
        }
        return "";
    }

    /** 同じ行の右に値段がある行（商品名）か。 */
    private static boolean hasPriceBeside(Layout lay, Line line) {
        if (!lay.geometry) return false;
        for (Line l : lay.lines) {
            if (l == line || lay.sameRow(line, l, 0.5) < 0) continue;
            for (Money m : moneys(l.text)) if (m.marked) return true;
        }
        return false;
    }

    // ---- 仕訳 ----

    static String guessDebit(String store, String text, List<String> enabled) {
        for (String target : new String[] {store, text}) {
            if (target == null || target.isEmpty()) continue;
            for (String[] rule : DEBIT_RULES) {
                if (enabled.contains(rule[0]) && Pattern.compile(rule[1]).matcher(target).find()) return rule[0];
            }
        }
        return enabled.isEmpty() ? "" : enabled.get(0);
    }

    static String guessCredit(String text, List<String> enabled) {
        if (CARD.matcher(text).find() && enabled.contains("未払金")) return "未払金";
        if (CASH.matcher(text).find() && enabled.contains("現金")) return "現金";
        return enabled.isEmpty() ? "" : enabled.get(0);
    }
}
