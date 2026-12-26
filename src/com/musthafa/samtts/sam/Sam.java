package com.musthafa.samtts.sam;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SAM, the Software Automatic Mouth of 1982, as the add-on has it: text in, 22050 Hz 8-bit unsigned
 * samples out, with the same six voices and the same five controls.
 */
public final class Sam {

    /** The six voices, with the numbers the add-on's manifest gives them. */
    public static final Map<String, int[]> VOICE_PRESETS = new LinkedHashMap<String, int[]>();

    static {
        // pitch, speed, mouth, throat
        VOICE_PRESETS.put("sam", new int[]{64, 72, 128, 128});
        VOICE_PRESETS.put("elf", new int[]{64, 72, 110, 160});
        VOICE_PRESETS.put("little_robot", new int[]{60, 92, 190, 190});
        VOICE_PRESETS.put("stuffy_guy", new int[]{72, 82, 110, 105});
        VOICE_PRESETS.put("little_old_lady", new int[]{32, 72, 145, 145});
        VOICE_PRESETS.put("extra_terrestrial", new int[]{64, 100, 150, 200});
    }

    public static final String[] VOICE_ORDER = {
            "sam", "elf", "little_robot", "stuffy_guy", "little_old_lady", "extra_terrestrial"
    };

    private Sam() { }

    /** The whole chain: text to phonemes to samples. Null when the text cannot be spoken. */
    public static byte[] textToAudio(String text, int pitch, int speed, int mouth, int throat,
                                     boolean singmode, boolean phonetic, int inflection) {
        String phonemeString;
        if (phonetic) {
            phonemeString = text == null ? "" : text.toUpperCase();
        } else {
            phonemeString = Reciter.textToPhonemes(text);
            if (phonemeString == null) return null;
        }
        List<Parser.Phoneme> phonemes = Parser.parse(phonemeString);
        if (phonemes == null || phonemes.isEmpty()) return null;
        return Renderer.render(phonemes, pitch, mouth, throat, speed, singmode, inflection);
    }

    public static String textToPhonemes(String text) {
        return Reciter.textToPhonemes(text);
    }
}
