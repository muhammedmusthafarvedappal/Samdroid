package com.musthafa.samtts;

import android.media.AudioFormat;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;

import com.musthafa.samtts.sam.Sam;
import com.musthafa.samtts.sam.Text;

import java.util.Locale;

/**
 * The Android text to speech engine. Any screen reader or app that speaks through Android comes
 * here, and the words are spoken by SAM: the same engine, the same voices, the same sliders as the
 * add-on. The voice and the sliders come from the app's own screen; the rate and pitch the calling
 * app asks for are applied on top of them.
 */
public class TtsService extends TextToSpeechService {

    private static final int SAMPLE_RATE = 22050;

    @Override
    protected int onIsLanguageAvailable(String lang, String country, String variant) {
        if (lang == null) return TextToSpeech.LANG_NOT_SUPPORTED;
        String l = lang.toLowerCase(Locale.US);
        if (l.equals("eng") || l.equals("en")) {
            return TextToSpeech.LANG_COUNTRY_AVAILABLE;
        }
        return TextToSpeech.LANG_NOT_SUPPORTED;
    }

    @Override
    protected String[] onGetLanguage() {
        return new String[]{"eng", "USA", ""};
    }

    @Override
    protected int onLoadLanguage(String lang, String country, String variant) {
        return onIsLanguageAvailable(lang, country, variant);
    }

    @Override
    protected void onStop() {
        // each utterance is synthesized in one go, so there is nothing held open to stop
    }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        if (request == null || callback == null) return;
        int[] params = Prefs.engineParams(this);
        int inflection = Prefs.inflection(this);

        // What the calling app asked for, on top of the app's own sliders: 100 is normal for both.
        int askedRate = request.getSpeechRate();
        if (askedRate <= 0) askedRate = 100;
        int askedPitch = request.getPitch();
        if (askedPitch <= 0) askedPitch = 100;
        int speed = clamp((int) Math.round(params[1] * 100.0 / askedRate), 20, 200);
        int pitch = clamp((int) Math.round(params[0] * askedPitch / 100.0), 10, 200);
        int mouth = params[2];
        int throat = params[3];

        String rest = Text.expandNumbers(request.getText());
        if (callback.start(SAMPLE_RATE, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) {
            return;
        }
        try {
            while (rest != null && rest.trim().length() > 0) {
                String[] piece = Text.take(rest, 190);
                rest = piece[1];
                if (piece[0].length() == 0) continue;
                byte[] pcm = Sam.textToAudio(piece[0], pitch, speed, mouth, throat, false, false, inflection);
                if (pcm == null || pcm.length == 0) continue;
                short[] samples = Speaker.to16Bit(pcm);
                int offset = 0;
                while (offset < samples.length) {
                    int n = Math.min(4000, samples.length - offset);
                    byte[] bytes = new byte[n * 2];
                    for (int i = 0; i < n; i++) {
                        short s = samples[offset + i];
                        bytes[i * 2] = (byte) (s & 0xFF);
                        bytes[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                    }
                    if (callback.audioAvailable(bytes, 0, bytes.length) != TextToSpeech.SUCCESS) {
                        return;
                    }
                    offset += n;
                }
            }
        } catch (Exception e) {
            // a word the engine could not say; the rest of the sentence still gets through
        } finally {
            callback.done();
        }
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
