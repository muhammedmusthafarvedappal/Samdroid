package com.musthafa.samtts.sam;

import java.io.FileOutputStream;

/** Desktop harness: prints the phoneme string and writes the raw samples, for comparing with the add-on. */
public final class SamTest {
    public static void main(String[] args) throws Exception {
        String text = args[0];
        int pitch = Integer.parseInt(args[1]);
        int speed = Integer.parseInt(args[2]);
        int mouth = Integer.parseInt(args[3]);
        int throat = Integer.parseInt(args[4]);
        int inflection = Integer.parseInt(args[5]);
        String out = args[6];

        String expanded = Text.expandNumbers(text);
        System.out.println("EXPANDED:" + expanded);
        String phonemes = Sam.textToPhonemes(expanded);
        System.out.println("PHONEMES:" + phonemes);
        byte[] pcm = Sam.textToAudio(expanded, pitch, speed, mouth, throat, false, false, inflection);
        if (pcm == null) {
            System.out.println("AUDIO:null");
            return;
        }
        FileOutputStream f = new FileOutputStream(out);
        f.write(pcm);
        f.close();
        System.out.println("AUDIO:" + pcm.length);
    }
}
