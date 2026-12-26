package com.musthafa.samtts.sam;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the reciter's phoneme string into the list of phonemes the renderer draws, each with a
 * length and a stress. A line by line port of the add-on's parser: the same rules, in the same
 * order, with the same tables, so the same phonemes come out.
 */
public final class Parser {

    private static final int pR = 23;   // R*
    private static final int pD = 57;   // D*
    private static final int pT = 69;   // T*

    private static final int FLAG_DIP_YX = 0x0020;
    private static final int FLAG_0008 = 0x0008;

    // the flags the parser tables use, taken from the add-on's parser_tables
    private static final int FLAG_VOWEL = 0x0080;
    private static final int FLAG_CONSONANT = 0x0040;
    private static final int FLAG_DIPHTHONG = 0x0010;
    private static final int FLAG_VOICED = 0x0004;
    private static final int FLAG_STOPCONS = 0x0002;
    private static final int FLAG_UNVOICED_STOPCONS = 0x0001;
    private static final int FLAG_PUNCT = 0x0100;
    private static final int FLAG_FRICATIVE = 0x2000;
    private static final int FLAG_LIQUID = 0x1000;
    private static final int FLAG_NASAL = 0x0800;
    private static final int FLAG_ALVEOLAR = 0x0400;

    private Parser() { }

    /** One phoneme: its index, how many frames it lasts, and its stress. */
    public static final class Phoneme {
        public final int index;
        public final int length;
        public final int stress;

        Phoneme(int index, int length, int stress) {
            this.index = index;
            this.length = length;
            this.stress = stress;
        }
    }

    private static boolean hasFlag(int phoneme, int flag) {
        if (phoneme < 0 || phoneme >= Tables.PHONEME_FLAGS.length) return false;
        return (Tables.PHONEME_FLAGS[phoneme] & flag) != 0;
    }

    /** The whole parse: string in, phonemes out, or null when the string cannot be parsed. */
    public static List<Phoneme> parse(String input) {
        if (input == null || input.length() == 0) return null;
        Buffer b = new Buffer();
        if (!parser1(input, b)) return null;
        parser2(b);
        copyStress(b);
        setPhonemeLength(b);
        adjustLengths(b);
        prolongPlosiveStopConsonants(b);
        List<Phoneme> out = new ArrayList<Phoneme>();
        for (int i = 0; i < b.index.size(); i++) {
            int phoneme = b.index.get(i);
            if (phoneme != 0) out.add(new Phoneme(phoneme, b.length.get(i), b.stress.get(i)));
        }
        return out;
    }

    /** The three parallel lists the parser works on, with the access rules the add-on uses. */
    private static final class Buffer {
        final List<Integer> index = new ArrayList<Integer>();
        final List<Integer> length = new ArrayList<Integer>();
        final List<Integer> stress = new ArrayList<Integer>();

        Integer get(int pos) {
            if (pos < 0 || pos >= index.size()) return null;
            return index.get(pos);
        }

        int getInt(int pos) {
            Integer v = get(pos);
            return v == null ? 0 : v;
        }

        /** Python lets a negative index count back from the end; the add-on leans on that. */
        private static int py(int pos, int size) {
            return pos < 0 ? pos + size : pos;
        }

        void set(int pos, int value) {
            index.set(py(pos, index.size()), value);
        }

        void insert(int pos, int value, int stressValue, int lengthValue) {
            index.add(pos, value);
            length.add(pos, lengthValue);
            stress.add(pos, stressValue);
        }

        int stressAt(int pos) {
            return (pos >= 0 && pos < stress.size()) ? stress.get(pos) : 0;
        }

        void setStress(int pos, int value) {
            stress.set(py(pos, stress.size()), value);
        }

        int lengthAt(int pos) {
            return (pos >= 0 && pos < length.size()) ? length.get(pos) : 0;
        }

        void setLength(int pos, int value) {
            length.set(py(pos, length.size()), value);
        }

        void addPhoneme(int value) {
            stress.add(0);
            length.add(0);
            index.add(value);
        }

        void addStress(int value) {
            if (!stress.isEmpty()) stress.set(stress.size() - 1, value);
        }
    }

    private static int fullMatch(char sign1, char sign2) {
        String target = "" + sign1 + sign2;
        for (int i = 0; i < Tables.PHONEME_NAME_TABLE.length; i++) {
            String name = Tables.PHONEME_NAME_TABLE[i];
            if (name.equals(target) && name.charAt(1) != '*') return i;
        }
        return -1;
    }

    private static int singleMatch(char sign1) {
        String target = sign1 + "*";
        for (int i = 0; i < Tables.PHONEME_NAME_TABLE.length; i++) {
            if (Tables.PHONEME_NAME_TABLE[i].equals(target)) return i;
        }
        return -1;
    }

    private static boolean parser1(String input, Buffer b) {
        int pos = 0;
        while (pos < input.length()) {
            char sign1 = input.charAt(pos);
            char sign2 = (pos + 1 < input.length()) ? input.charAt(pos + 1) : '\0';
            int match = fullMatch(sign1, sign2);
            if (match >= 0) {
                pos += 2;
                b.addPhoneme(match);
                continue;
            }
            match = singleMatch(sign1);
            if (match >= 0) {
                pos += 1;
                b.addPhoneme(match);
                continue;
            }
            int stress = Tables.STRESS_TABLE.length - 1;
            while (stress > 0 && sign1 != Tables.STRESS_TABLE[stress].charAt(0)) stress--;
            if (stress == 0) return false;
            b.addStress(stress);
            pos += 1;
        }
        return true;
    }

    private static void parser2(Buffer b) {
        int pos = -1;
        while (true) {
            pos++;
            Integer phonemeBox = b.get(pos);
            if (phonemeBox == null) break;
            int phoneme = phonemeBox;
            if (phoneme == 0) continue;
            if (hasFlag(phoneme, FLAG_DIPHTHONG)) {
                int suffix = hasFlag(phoneme, FLAG_DIP_YX) ? 21 : 20;
                b.insert(pos + 1, suffix, b.stressAt(pos), 0);
                handleUwChJ(b, phoneme, pos);
                continue;
            }
            if (phoneme == 78) { changeAx(b, pos, 24); continue; }
            if (phoneme == 79) { changeAx(b, pos, 27); continue; }
            if (phoneme == 80) { changeAx(b, pos, 28); continue; }
            if (hasFlag(phoneme, FLAG_VOWEL) && b.stressAt(pos) != 0) {
                if (b.getInt(pos + 1) == 0) {
                    Integer next = b.get(pos + 2);
                    if (next != null && hasFlag(next, FLAG_VOWEL)) {
                        if (b.stressAt(pos + 2) != 0) b.insert(pos + 2, 31, 0, 0); // Q
                    }
                }
                continue;
            }
            Integer priorBox = pos > 0 ? b.get(pos - 1) : null;
            int prior = priorBox == null ? -1 : priorBox;
            if (phoneme == pR) {
                if (prior == pT) {
                    b.set(pos - 1, 42);           // T R -> CH R
                } else if (prior == pD) {
                    b.set(pos - 1, 44);           // D R -> J R
                } else if (hasFlag(prior, FLAG_VOWEL)) {
                    b.set(pos, 18);               // <VOWEL> R -> <VOWEL> RX
                }
                continue;
            }
            if (phoneme == 24 && hasFlag(prior, FLAG_VOWEL)) {
                b.set(pos, 19);                   // <VOWEL> L -> <VOWEL> LX
                continue;
            }
            if (prior == 60 && phoneme == 32) {
                b.set(pos, 38);
                continue;
            }
            if (phoneme == 60) {
                Integer next = b.get(pos + 1);
                if (next != null && !hasFlag(next, FLAG_DIP_YX)) b.set(pos, 63); // GX
                continue;
            }
            if (phoneme == 72) {
                Integer next = b.get(pos + 1);
                if (next == null || !hasFlag(next, FLAG_DIP_YX)) {
                    b.set(pos, 75);               // KX
                    phoneme = 75;
                }
            }
            if (hasFlag(phoneme, FLAG_UNVOICED_STOPCONS) && prior == 32) {
                b.set(pos, phoneme - 12);
            } else if (!hasFlag(phoneme, FLAG_UNVOICED_STOPCONS)) {
                handleUwChJ(b, phoneme, pos);
            }
            if (phoneme == 69 || phoneme == 57) {
                if (pos > 0 && hasFlag(b.getInt(pos - 1), FLAG_VOWEL)) {
                    Integer next = b.get(pos + 1);
                    int nextInt = next == null ? 0 : next;
                    if (nextInt == 0) nextInt = b.getInt(pos + 2);
                    if (hasFlag(nextInt, FLAG_VOWEL) && b.stressAt(pos + 1) == 0) {
                        b.set(pos, 30);           // DX
                    }
                }
                continue;
            }
        }
    }

    private static void handleUwChJ(Buffer b, int phoneme, int pos) {
        if (phoneme == 53) {                       // UW
            if (hasFlag(b.getInt(pos - 1), FLAG_ALVEOLAR)) b.set(pos, 16); // UX
        } else if (phoneme == 42) {                // CH
            b.insert(pos + 1, 43, b.stressAt(pos), 0);
        } else if (phoneme == 44) {                // J*
            b.insert(pos + 1, 45, b.stressAt(pos), 0);
        }
    }

    private static void changeAx(Buffer b, int pos, int suffix) {
        b.set(pos, 13);                            // AX
        b.insert(pos + 1, suffix, b.stressAt(pos), 0);
    }

    private static void copyStress(Buffer b) {
        int position = 0;
        while (true) {
            Integer phoneme = b.get(position);
            if (phoneme == null) break;
            if (hasFlag(phoneme, FLAG_CONSONANT)) {
                Integer next = b.get(position + 1);
                if (next != null && hasFlag(next, FLAG_VOWEL)) {
                    int stress = b.stressAt(position + 1);
                    if (stress != 0 && stress < 0x80) b.setStress(position, stress + 1);
                }
            }
            position++;
        }
    }

    private static void setPhonemeLength(Buffer b) {
        int position = 0;
        while (true) {
            Integer phonemeBox = b.get(position);
            if (phonemeBox == null) break;
            int phoneme = phonemeBox;
            int stress = b.stressAt(position);
            int table = (phoneme >= 0 && phoneme < Tables.COMBINED_PHONEME_LENGTH_TABLE.length)
                    ? Tables.COMBINED_PHONEME_LENGTH_TABLE[phoneme] : 0;
            int length = (stress == 0 || stress > 0x7F) ? (table & 0xFF) : ((table >> 8) & 0xFF);
            b.setLength(position, length);
            position++;
        }
    }

    private static void adjustLengths(Buffer b) {
        int position = 0;
        while (b.get(position) != null) {
            if (!hasFlag(b.getInt(position), FLAG_PUNCT)) {
                position++;
                continue;
            }
            int loopIndex = position;
            position -= 1;
            while (position > 1 && !hasFlag(b.getInt(position), FLAG_VOWEL)) position--;
            if (position == 0) break;
            while (position < loopIndex) {
                int phoneme = b.getInt(position);
                if (!hasFlag(phoneme, FLAG_FRICATIVE) || hasFlag(phoneme, FLAG_VOICED)) {
                    int length = b.lengthAt(position);
                    b.setLength(position, (length >> 1) + length + 1);
                }
                position++;
            }
            position = loopIndex + 1;
        }

        int loopIndex = -1;
        while (true) {
            loopIndex++;
            Integer phonemeBox = b.get(loopIndex);
            if (phonemeBox == null) break;
            int phoneme = phonemeBox;
            position = loopIndex;
            if (hasFlag(phoneme, FLAG_VOWEL)) {
                position++;
                Integer nextBox = b.get(position);
                if (!hasFlag(nextBox == null ? -1 : nextBox, FLAG_CONSONANT)) {
                    if (nextBox != null && (nextBox == 18 || nextBox == 19)) {
                        position++;
                        if (hasFlag(b.getInt(position), FLAG_CONSONANT)) {
                            b.setLength(loopIndex, b.lengthAt(loopIndex) - 1);
                        }
                    }
                    continue;
                }
                int flags = nextBox == null ? (FLAG_CONSONANT | FLAG_UNVOICED_STOPCONS)
                        : Tables.PHONEME_FLAGS[nextBox];
                if ((flags & FLAG_VOICED) == 0) {
                    if ((flags & FLAG_UNVOICED_STOPCONS) != 0) {
                        int length = b.lengthAt(loopIndex);
                        b.setLength(loopIndex, length - (length >> 3));
                    }
                    continue;
                }
                int length = b.lengthAt(loopIndex);
                b.setLength(loopIndex, (length >> 2) + length + 1);
                continue;
            }
            if (hasFlag(phoneme, FLAG_NASAL)) {
                position++;
                Integer next = b.get(position);
                if (next != null && hasFlag(next, FLAG_STOPCONS)) {
                    b.setLength(position, 6);
                    b.setLength(position - 1, 5);
                }
                continue;
            }
            if (hasFlag(phoneme, FLAG_STOPCONS)) {
                position++;
                while (b.get(position) != null && b.get(position) == 0) position++;
                Integer next = b.get(position);
                if (next != null && hasFlag(next, FLAG_STOPCONS)) {
                    b.setLength(position, (b.lengthAt(position) >> 1) + 1);
                    b.setLength(loopIndex, (b.lengthAt(loopIndex) >> 1) + 1);
                }
                continue;
            }
            if (position > 0 && hasFlag(phoneme, FLAG_LIQUID)) {
                if (hasFlag(b.getInt(position - 1), FLAG_STOPCONS)) {
                    b.setLength(position, b.lengthAt(position) - 2);
                }
            }
        }
    }

    private static void prolongPlosiveStopConsonants(Buffer b) {
        int pos = -1;
        while (true) {
            pos++;
            Integer indexBox = b.get(pos);
            if (indexBox == null) break;
            int index = indexBox;
            if (!hasFlag(index, FLAG_STOPCONS)) continue;
            if (hasFlag(index, FLAG_UNVOICED_STOPCONS)) {
                int x = pos;
                Integer nextNonEmpty;
                while (true) {
                    x++;
                    nextNonEmpty = b.get(x);
                    if (nextNonEmpty != null && nextNonEmpty != 0) break;
                    if (nextNonEmpty == null) break;
                }
                if (nextNonEmpty != null) {
                    if (hasFlag(nextNonEmpty, FLAG_0008) || nextNonEmpty == 36 || nextNonEmpty == 37) continue;
                }
            }
            int len1 = (index + 1 < Tables.COMBINED_PHONEME_LENGTH_TABLE.length)
                    ? (Tables.COMBINED_PHONEME_LENGTH_TABLE[index + 1] & 0xFF) : 0;
            int len2 = (index + 2 < Tables.COMBINED_PHONEME_LENGTH_TABLE.length)
                    ? (Tables.COMBINED_PHONEME_LENGTH_TABLE[index + 2] & 0xFF) : 0;
            b.insert(pos + 1, index + 1, b.stressAt(pos), len1);
            b.insert(pos + 2, index + 2, b.stressAt(pos), len2);
            pos += 2;
        }
    }
}
