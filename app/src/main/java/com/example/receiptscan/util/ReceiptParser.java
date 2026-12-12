package com.example.receiptscan.util;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** OCRの生テキストから取引日・取引先・金額・仕訳候補を推定する。Androidに依存しない。 */
public final class ReceiptParser {
    private ReceiptParser() {}

    public static final class Result {
        public String date = "", store = "", amount = "", purpose = "", debit = "", credit = "";
    }

    private static final Pattern DATE_YMD = Pattern.compile("(20\\d{2})\\s*[年./-]\\s*(\\d{1,2})\\s*[月./-]\\s*(\\d{1,2})");
    private static final Pattern DATE_REIWA = Pattern.compile("令和\\s*(\\d{1,2}|元)\\s*年\\s*(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日");
    private static final Pattern DATE_SHORT = Pattern.compile("(?<![\\d])(\\d{2})\\s*[/.]\\s*(\\d{1,2})\\s*[/.]\\s*(\\d{1,2})(?![\\d])");
    /** 金額らしい数字。¥/円が付いていればマーク付きとして扱う。 */
    private static final Pattern MONEY = Pattern.compile("([¥￥\\\\])?\\s*(\\d{1,3}(?:[,，]\\d{3})+|\\d{1,9})(?![\\d,，])\\s*(円)?");
    private static final Pattern TOTAL_LINE = Pattern.compile("(合\\s*計|お会計|領収金額|ご請求|お支払|請求額|TOTAL|Total)");
    private static final Pattern NOT_TOTAL = Pattern.compile("(小計|お預|預り|お釣|釣銭|おつり|消費税|税額|内税|外税|対象|点数|個数)");
    private static final Pattern NOT_STORE = Pattern.compile("(領収|レシート|合計|小計|税|様|上記|但し|TEL|Tel|電話|〒|No\\.|ありがとう|いらっしゃい|毎度|お預|お釣|現金|カード|発行|登録番号)");

    /** 借方の推定キーワード。上から順に、有効な科目だけ採用する。 */
    private static final String[][] DEBIT_RULES = {
        {"旅費交通費", "電車|バス|タクシー|交通|乗車|運賃|駐車|パーキング|高速|Suica|PASMO|ICカード|JR"},
        {"接待交際費", "居酒屋|レストラン|御食事|お食事|飲食|ダイニング|酒場"},
        {"会議費", "カフェ|喫茶|珈琲|コーヒー|会議室|ドトール|スターバックス"},
        {"新聞図書費", "書籍|書店|新聞|雑誌|ブックス"},
        {"通信費", "切手|郵便|はがき|レターパック|通信"},
        {"租税公課", "収入印紙|印紙"},
        {"支払手数料", "手数料|振込"},
        {"消耗品費", "文具|文房具|事務用品|消耗品|ホームセンター|電池|コピー"},
    };
    private static final Pattern CASH = Pattern.compile("(現金|お預り|お預かり|預り|お釣|釣銭|おつり)");
    private static final Pattern CARD = Pattern.compile("(クレジット|VISA|Visa|Mastercard|MasterCard|JCB|AMEX|American Express|カード払)");

    /**
     * @param raw OCR全文
     * @param enabledDebits ONの借方科目（並び順）
     * @param enabledCredits ONの貸方科目（並び順）
     * @param today 日付が読めなかったときの値（yyyy/MM/dd）
     */
    public static Result parse(String raw, List<String> enabledDebits, List<String> enabledCredits, String today) {
        String text = raw == null ? "" : raw.replace('\r', '\n');
        String[] lines = text.split("\n");
        Result r = new Result();
        String d = findDate(text);
        r.date = d != null ? d : today;
        r.amount = findAmount(lines);
        r.store = findStore(lines);
        r.debit = guessDebit(text, enabledDebits);
        r.credit = guessCredit(text, enabledCredits);
        return r;
    }

    static String findDate(String text) {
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

    /** 「合計」等の行（数字が次の行に分かれていればその行）を優先し、無ければ¥/円付きの最大額。 */
    static String findAmount(String[] lines) {
        long best = -1;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!TOTAL_LINE.matcher(line).find() || NOT_TOTAL.matcher(line).find()) continue;
            long v = lastMoney(line, false);
            if (v < 0 && i + 1 < lines.length && !NOT_TOTAL.matcher(lines[i + 1]).find()) v = lastMoney(lines[i + 1], false);
            if (v > best) best = v;
        }
        if (best < 0) for (String line : lines) {
            if (NOT_TOTAL.matcher(line).find()) continue;
            long v = lastMoney(line, true);
            if (v > best) best = v;
        }
        return best < 0 ? "" : String.valueOf(best);
    }

    private static long lastMoney(String line, boolean markedOnly) {
        Matcher m = MONEY.matcher(line);
        long v = -1;
        while (m.find()) {
            boolean marked = m.group(1) != null || m.group(3) != null;
            if (markedOnly && !marked) continue;
            String digits = m.group(2).replace(",", "").replace("，", "");
            if (digits.length() > 9) continue;
            long n = Long.parseLong(digits);
            if (n > 0) v = n;
        }
        return v;
    }

    static String findStore(String[] lines) {
        for (String line : lines) {
            String t = line.trim();
            if (t.length() < 2 || t.length() > 40) continue;
            if (t.matches(".*\\d{2,}.*") || NOT_STORE.matcher(t).find()) continue;
            if (t.matches(".*[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z].*")) return t;
        }
        return "";
    }

    static String guessDebit(String text, List<String> enabled) {
        for (String[] rule : DEBIT_RULES) {
            if (enabled.contains(rule[0]) && Pattern.compile(rule[1]).matcher(text).find()) return rule[0];
        }
        return enabled.isEmpty() ? "" : enabled.get(0);
    }

    static String guessCredit(String text, List<String> enabled) {
        if (CARD.matcher(text).find() && enabled.contains("未払金")) return "未払金";
        if (CASH.matcher(text).find() && enabled.contains("現金")) return "現金";
        return enabled.isEmpty() ? "" : enabled.get(0);
    }
}
