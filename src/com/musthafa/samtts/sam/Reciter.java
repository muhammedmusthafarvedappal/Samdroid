package com.musthafa.samtts.sam;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns English text into SAM's phoneme string. A line by line port of the add-on's reciter: the
 * same two rule sets, the same character flags, the same order of tests, so the same phonemes come
 * out for the same words.
 *
 * The add-on ships no CMU dictionary file, so every word takes the rule path here too. That is what
 * makes the phone sound like the add-on rather than like a dictionary lookup.
 */
public final class Reciter {

    private static final int FLAG_NUMERIC = 0x01;
    private static final int FLAG_RULESET2 = 0x02;
    private static final int FLAG_VOICED = 0x04;
    private static final int FLAG_0X08 = 0x08;
    private static final int FLAG_DIPHTHONG = 0x10;
    private static final int FLAG_CONSONANT = 0x20;
    private static final int FLAG_VOWEL_OR_Y = 0x40;
    private static final int FLAG_ALPHA_OR_QUOT = 0x80;

    private static final String TCS = "TCS";
    private static final String EIY = "EIY";

    private Reciter() { }

    private static boolean flags(char c, int flg) {
        int code = c;
        int value = (code >= 0 && code < Tables.CHAR_FLAGS.length) ? Tables.CHAR_FLAGS[code] : 0;
        return (value & flg) != 0;
    }

    private static boolean flagsAt(String text, int pos, int flg) {
        if (pos < 0 || pos >= text.length()) return false;
        return flags(text.charAt(pos), flg);
    }

    /** One reciter rule, written as the add-on writes it: prefix(match)suffix=phonemes. */
    private static final class Rule {
        final String pre;
        final String match;
        final String post;
        final String target;
        final char c;

        Rule(String ruleString) {
            int eq = ruleString.indexOf('=');
            if (eq >= 0) {
                target = ruleString.substring(eq + 1);
                ruleString = ruleString.substring(0, eq);
            } else {
                target = "";
            }
            String source = ruleString;
            int open = source.indexOf('(');
            int close = source.indexOf(')');
            if (open >= 0 && close > open) {
                pre = source.substring(0, open);
                match = source.substring(open + 1, close);
                post = source.substring(close + 1);
            } else {
                pre = "";
                match = source;
                post = "";
            }
            c = match.isEmpty() ? ' ' : match.charAt(0);
        }

        private boolean checkPrefix(String text, int pos) {
            for (int rulePos = pre.length() - 1; rulePos >= 0; rulePos--) {
                char ruleByte = pre.charAt(rulePos);
                if (!flags(ruleByte, FLAG_ALPHA_OR_QUOT)) {
                    if (ruleByte == ' ') {
                        pos--;
                        if (flagsAt(text, pos, FLAG_ALPHA_OR_QUOT)) return false;
                    } else if (ruleByte == '#') {
                        pos--;
                        if (!flagsAt(text, pos, FLAG_VOWEL_OR_Y)) return false;
                    } else if (ruleByte == '.') {
                        pos--;
                        if (!flagsAt(text, pos, FLAG_0X08)) return false;
                    } else if (ruleByte == '&') {
                        pos--;
                        if (flagsAt(text, pos, FLAG_DIPHTHONG)) {
                            // matched
                        } else {
                            pos--;
                            if (pos >= 0 && pos + 2 <= text.length()) {
                                String pair = text.substring(pos, pos + 2);
                                if (!pair.equals("CH") && !pair.equals("SH")) return false;
                            } else {
                                return false;
                            }
                        }
                    } else if (ruleByte == '@') {
                        pos--;
                        if (flagsAt(text, pos, FLAG_VOICED)) {
                            // matched
                        } else if (pos >= 0 && pos < text.length() && text.charAt(pos) == 'H') {
                            if (TCS.indexOf(text.charAt(pos)) < 0) return false;
                        } else {
                            return false;
                        }
                    } else if (ruleByte == '^') {
                        pos--;
                        if (!flagsAt(text, pos, FLAG_CONSONANT)) return false;
                    } else if (ruleByte == '+') {
                        pos--;
                        if (pos < 0 || pos >= text.length() || EIY.indexOf(text.charAt(pos)) < 0) return false;
                    } else if (ruleByte == ':') {
                        while (pos >= 0 && flagsAt(text, pos - 1, FLAG_CONSONANT)) pos--;
                    } else {
                        return false;
                    }
                } else {
                    pos--;
                    if (pos < 0 || pos >= text.length() || text.charAt(pos) != ruleByte) return false;
                }
            }
            return true;
        }

        private boolean checkSuffix(String text, int pos) {
            for (int rulePos = 0; rulePos < post.length(); rulePos++) {
                char ruleByte = post.charAt(rulePos);
                if (!flags(ruleByte, FLAG_ALPHA_OR_QUOT)) {
                    if (ruleByte == ' ') {
                        pos++;
                        if (flagsAt(text, pos, FLAG_ALPHA_OR_QUOT)) return false;
                    } else if (ruleByte == '#') {
                        pos++;
                        if (!flagsAt(text, pos, FLAG_VOWEL_OR_Y)) return false;
                    } else if (ruleByte == '.') {
                        pos++;
                        if (!flagsAt(text, pos, FLAG_0X08)) return false;
                    } else if (ruleByte == '&') {
                        pos++;
                        if (flagsAt(text, pos, FLAG_DIPHTHONG)) {
                            // matched
                        } else {
                            pos++;
                            if (pos >= 2 && pos + 1 <= text.length()) {
                                String pair = text.substring(pos - 1, pos + 1);
                                if (!pair.equals("HC") && !pair.equals("HS")) return false;
                            } else {
                                return false;
                            }
                        }
                    } else if (ruleByte == '@') {
                        pos++;
                        if (flagsAt(text, pos, FLAG_VOICED)) {
                            // matched
                        } else if (pos < text.length() && text.charAt(pos) == 'H') {
                            if (TCS.indexOf(text.charAt(pos)) < 0) return false;
                        } else {
                            return false;
                        }
                    } else if (ruleByte == '^') {
                        pos++;
                        if (!flagsAt(text, pos, FLAG_CONSONANT)) return false;
                    } else if (ruleByte == '+') {
                        pos++;
                        if (pos >= text.length() || EIY.indexOf(text.charAt(pos)) < 0) return false;
                    } else if (ruleByte == ':') {
                        while (flagsAt(text, pos + 1, FLAG_CONSONANT)) pos++;
                    } else if (ruleByte == '%') {
                        if (pos + 1 >= text.length()) return false;
                        char next = text.charAt(pos + 1);
                        if (next != 'E') {
                            if (pos + 4 <= text.length() && text.substring(pos + 1, pos + 4).equals("ING")) {
                                pos += 3;
                            } else {
                                return false;
                            }
                        } else {
                            if (!flagsAt(text, pos + 2, FLAG_ALPHA_OR_QUOT)) {
                                pos += 1;
                            } else if (pos + 2 < text.length() && "RSD".indexOf(text.charAt(pos + 2)) >= 0) {
                                pos += 2;
                            } else if (pos + 2 < text.length() && text.charAt(pos + 2) == 'L') {
                                if (pos + 3 < text.length() && text.charAt(pos + 3) == 'Y') {
                                    pos += 3;
                                } else {
                                    return false;
                                }
                            } else if (pos + 5 <= text.length() && text.substring(pos + 2, pos + 5).equals("FUL")) {
                                pos += 4;
                            } else {
                                return false;
                            }
                        }
                    } else {
                        return false;
                    }
                } else {
                    pos++;
                    if (pos >= text.length() || text.charAt(pos) != ruleByte) return false;
                }
            }
            return true;
        }

        boolean matches(String text, int pos) {
            if (pos < 0 || pos + match.length() > text.length()) return false;
            if (!text.startsWith(match, pos)) return false;
            if (!checkPrefix(text, pos)) return false;
            return checkSuffix(text, pos + match.length() - 1);
        }
    }

    private static final Map<Character, List<Rule>> RULES = new HashMap<Character, List<Rule>>();
    private static final List<Rule> RULES2 = new ArrayList<Rule>();

    static {
        for (String ruleString : Tables.RULES.split("\\|")) {
            if (ruleString.isEmpty()) continue;
            Rule rule = new Rule(ruleString);
            List<Rule> list = RULES.get(rule.c);
            if (list == null) {
                list = new ArrayList<Rule>();
                RULES.put(rule.c, list);
            }
            list.add(rule);
        }
        for (String ruleString : Tables.RULES2.split("\\|")) {
            if (ruleString.isEmpty()) continue;
            RULES2.add(new Rule(ruleString));
        }
    }

    /** The rule-based pass: one character at a time, the first matching rule wins. */
    private static String ruleBasedPhonemes(String inputText) {
        String text = " " + inputText.toUpperCase();
        int inputPos = 0;
        StringBuilder output = new StringBuilder();
        int iterations = 0;
        while (inputPos < text.length() && iterations < 10000) {
            iterations++;
            char current = text.charAt(inputPos);
            if (current != '.' || flagsAt(text, inputPos + 1, FLAG_NUMERIC)) {
                if (flags(current, FLAG_RULESET2)) {
                    for (Rule rule : RULES2) {
                        if (rule.matches(text, inputPos)) {
                            output.append(rule.target);
                            inputPos += rule.match.length();
                            break;
                        }
                    }
                    continue;
                }
                if (charFlags(current) != 0) {
                    if (!flags(current, FLAG_ALPHA_OR_QUOT)) return null;
                    List<Rule> list = RULES.get(current);
                    if (list != null) {
                        for (Rule rule : list) {
                            if (rule.matches(text, inputPos)) {
                                output.append(rule.target);
                                inputPos += rule.match.length();
                                break;
                            }
                        }
                    }
                    continue;
                }
                output.append(' ');
                inputPos++;
                continue;
            }
            output.append('.');
            inputPos++;
        }
        return output.toString();
    }

    private static int charFlags(char c) {
        int code = c;
        return (code >= 0 && code < Tables.CHAR_FLAGS.length) ? Tables.CHAR_FLAGS[code] : 0;
    }

    /** The whole reciter: text in, SAM's phoneme string out. */
    public static String textToPhonemes(String inputText) {
        if (inputText == null || inputText.isEmpty()) return "";
        List<String> tokens = new ArrayList<String>();
        StringBuilder word = new StringBuilder();
        StringBuilder other = new StringBuilder();
        for (int i = 0; i < inputText.length(); i++) {
            char c = inputText.charAt(i);
            boolean alpha = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || c == '\'';
            if (alpha) {
                if (other.length() > 0) {
                    tokens.add(other.toString());
                    other.setLength(0);
                }
                word.append(c);
            } else {
                if (word.length() > 0) {
                    tokens.add(word.toString());
                    word.setLength(0);
                }
                other.append(c);
            }
        }
        if (word.length() > 0) tokens.add(word.toString());
        if (other.length() > 0) tokens.add(other.toString());

        List<String> parts = new ArrayList<String>();
        for (String token : tokens) {
            if (token.isEmpty()) continue;
            // No dictionary is shipped with the add-on, so every token takes the rule path.
            String result = ruleBasedPhonemes(token);
            if (result != null) parts.add(result.trim());
        }
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) joined.append(' ');
            joined.append(parts.get(i));
        }
        return joined.toString();
    }
}
