package com.musthafa.samtts;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The voice and the five sliders, kept between runs, and the sums that turn the sliders into the
 * numbers the engine takes. The sums are the add-on's own: the same bases, the same curves, so a
 * slider in the same place sounds the same here as it does in NVDA.
 */
public final class Prefs {

    private static final String FILE = "sam_settings";

    public static final String[] VOICE_KEYS = {
            "sam", "elf", "little_robot", "stuffy_guy", "little_old_lady", "extra_terrestrial"
    };

    public static final String[] VOICE_LABELS = {
            "SAM", "Elf", "Little robot", "Stuffy guy", "Little old lady", "Extra terrestrial"
    };

    /** pitch, speed, mouth, throat, the add-on's own numbers for each voice. */
    private static final int[][] VOICE_VALUES = {
            {64, 72, 128, 128},
            {64, 72, 110, 160},
            {60, 92, 190, 190},
            {72, 82, 110, 105},
            {32, 72, 145, 145},
            {64, 100, 150, 200}
    };

    private Prefs() { }

    private static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int voiceIndex(Context c) {
        String key = get(c).getString("voice", "sam");
        for (int i = 0; i < VOICE_KEYS.length; i++) {
            if (VOICE_KEYS[i].equals(key)) return i;
        }
        return 0;
    }

    public static void setVoiceIndex(Context c, int index) {
        if (index < 0 || index >= VOICE_KEYS.length) index = 0;
        get(c).edit().putString("voice", VOICE_KEYS[index]).commit();
    }

    /** A slider, 0 to 100. Medium is 50 and is the voice exactly as the add-on ships it. */
    public static int slider(Context c, String name) {
        int v = get(c).getInt(name, 50);
        if (v < 0) v = 0;
        if (v > 100) v = 100;
        return v;
    }

    public static void setSlider(Context c, String name, int value) {
        if (value < 0) value = 0;
        if (value > 100) value = 100;
        get(c).edit().putInt(name, value).commit();
    }

    public static final String RATE = "rate";
    public static final String PITCH = "pitch";
    public static final String INFLECTION = "inflection";
    public static final String MOUTH = "mouth";
    public static final String THROAT = "throat";

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    /**
     * The engine's four numbers for the voice and the sliders as they stand.
     * pitch, speed, mouth, throat - the add-on's mapping, curve for curve.
     */
    public static int[] engineParams(Context c) {
        int[] preset = VOICE_VALUES[voiceIndex(c)];
        int rate = slider(c, RATE);
        int pitchSlider = slider(c, PITCH);
        int mouthSlider = slider(c, MOUTH);
        int throatSlider = slider(c, THROAT);
        int speed = clamp((int) (preset[1] / Math.pow(2.0, (rate - 50) / 35.0)), 20, 200);
        int pitch = clamp((int) (preset[0] / Math.pow(2.0, (pitchSlider - 50) / 50.0)), 10, 200);
        int mouth = clamp((int) (preset[2] * Math.pow(2.0, (mouthSlider - 50) / 50.0)), 20, 255);
        int throat = clamp((int) (preset[3] * Math.pow(2.0, (throatSlider - 50) / 50.0)), 20, 255);
        return new int[]{pitch, speed, mouth, throat};
    }

    public static int inflection(Context c) {
        return clamp(slider(c, INFLECTION), 0, 100);
    }
}
