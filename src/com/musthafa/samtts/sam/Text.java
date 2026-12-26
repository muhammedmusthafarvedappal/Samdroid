package com.musthafa.samtts.sam;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prepares text for the engine: numbers said as words, and a long passage cut into pieces SAM can
 * speak. A port of the add-on's text module, so "1982" is said the same way on the phone.
 */
public final class Text {

    private static final String[] ONES = ("zero one two three four five six seven eight nine ten eleven twelve "
            + "thirteen fourteen fifteen sixteen seventeen eighteen nineteen").split(" ");
    private static final String[] TENS = "x x twenty thirty forty fifty sixty seventy eighty ninety".split(" ");
    private static final int[] BIG_SIZE = {1000000000, 1000000, 1000};
    private static final String[] BIG_NAME = {"billion", "million", "thousand"};

    private static final Pattern COMMA_IN_NUMBER = Pattern.compile("(?<=\\d),(?=\\d{3}\\b)");
    private static final Pattern DECIMAL = Pattern.compile("(\\d+)\\.(\\d+)");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private Text() { }

    public static String numberWords(long n) {
        if (n < 0) return "minus " + numberWords(-n);
        if (n < 20) return ONES[(int) n];
        if (n < 100) {
            return TENS[(int) (n / 10)] + (n % 10 == 0 ? "" : " " + ONES[(int) (n % 10)]);
        }
        if (n < 1000) {
            return ONES[(int) (n / 100)] + " hundred" + (n % 100 == 0 ? "" : " " + numberWords(n % 100));
        }
        for (int i = 0; i < BIG_SIZE.length; i++) {
            if (n >= BIG_SIZE[i]) {
                long rest = n % BIG_SIZE[i];
                return numberWords(n / BIG_SIZE[i]) + " " + BIG_NAME[i] + (rest == 0 ? "" : " " + numberWords(rest));
            }
        }
        return Long.toString(n);
    }

    /** Digits become the words SAM says them as: 1,000 and 3.14 included. */
    public static String expandNumbers(String text) {
        if (text == null) return "";
        String out = COMMA_IN_NUMBER.matcher(text).replaceAll("");
        Matcher dec = DECIMAL.matcher(out);
        StringBuffer sb = new StringBuffer();
        while (dec.find()) {
            StringBuilder digits = new StringBuilder();
            String fraction = dec.group(2);
            for (int i = 0; i < fraction.length(); i++) {
                if (i > 0) digits.append(' ');
                digits.append(ONES[fraction.charAt(i) - '0']);
            }
            dec.appendReplacement(sb, Matcher.quoteReplacement(dec.group(1) + " point " + digits));
        }
        dec.appendTail(sb);
        out = sb.toString();

        Matcher digits = DIGITS.matcher(out);
        StringBuffer sb2 = new StringBuffer();
        while (digits.find()) {
            String s = digits.group(0);
            String words;
            if (s.length() > 12) {
                StringBuilder one = new StringBuilder();
                for (int i = 0; i < s.length(); i++) {
                    if (i > 0) one.append(' ');
                    one.append(ONES[s.charAt(i) - '0']);
                }
                words = one.toString();
            } else {
                words = numberWords(Long.parseLong(s));
            }
            digits.appendReplacement(sb2, Matcher.quoteReplacement(words));
        }
        digits.appendTail(sb2);
        return sb2.toString();
    }

    /** The next piece to speak, cut at a sentence end, then a comma, then a space. */
    public static String[] take(String text, int maxChars) {
        String t = text == null ? "" : text.trim();
        if (t.length() <= maxChars) return new String[]{t, ""};
        String window = t.substring(0, Math.min(maxChars + 1, t.length()));
        int cut = -1;
        for (int pos = window.length() - 1; pos > 20; pos--) {
            if (".!?;:\n".indexOf(window.charAt(pos - 1)) >= 0) {
                cut = pos;
                break;
            }
        }
        if (cut < 0) {
            for (int pos = window.length() - 1; pos > 20; pos--) {
                if (window.charAt(pos - 1) == ',') {
                    cut = pos;
                    break;
                }
            }
        }
        if (cut < 0) {
            int sp = window.lastIndexOf(' ');
            cut = sp > 20 ? sp : Math.min(maxChars, t.length());
        }
        if (cut > t.length()) cut = t.length();
        return new String[]{t.substring(0, cut).trim(), t.substring(cut).trim()};
    }
}
