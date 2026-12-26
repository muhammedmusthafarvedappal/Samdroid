package com.musthafa.samtts;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/**
 * Plays SAM's samples: 22050 Hz, 8-bit unsigned, mono. The bytes are turned into 16-bit samples,
 * which is what every Android device plays without complaint.
 */
public final class Speaker {

    public static final int RATE = 22050;

    private AudioTrack track;
    private Thread thread;

    /** Turns the engine's unsigned bytes into the signed 16-bit samples a track wants. */
    public static short[] to16Bit(byte[] pcm) {
        short[] out = new short[pcm.length];
        for (int i = 0; i < pcm.length; i++) {
            out[i] = (short) (((pcm[i] & 0xFF) - 128) << 8);
        }
        return out;
    }

    /** Plays the samples and returns at once; stop() ends it early. */
    public void play(final byte[] pcm) {
        stop();
        final short[] samples = to16Bit(pcm);
        thread = new Thread(new Runnable() {
            public void run() {
                int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                int size = Math.max(min, 8192);
                AudioTrack t;
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    t = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build())
                            .setBufferSizeInBytes(size)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .build();
                } else {
                    t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM);
                }
                synchronized (Speaker.this) {
                    track = t;
                }
                try {
                    t.play();
                    int chunk = 4096;
                    for (int i = 0; i < samples.length; i += chunk) {
                        int n = Math.min(chunk, samples.length - i);
                        t.write(samples, i, n);
                        if (Thread.currentThread().isInterrupted()) break;
                    }
                    t.stop();
                } catch (Exception ignored) {
                    // the track was stopped from under us, or the phone refused it
                } finally {
                    try {
                        t.release();
                    } catch (Exception ignored) {
                    }
                    synchronized (Speaker.this) {
                        if (track == t) track = null;
                    }
                }
            }
        }, "sam-play");
        thread.start();
    }

    public void stop() {
        Thread t = thread;
        thread = null;
        if (t != null) t.interrupt();
        synchronized (this) {
            if (track != null) {
                try {
                    track.pause();
                    track.flush();
                    track.stop();
                } catch (Exception ignored) {
                }
                try {
                    track.release();
                } catch (Exception ignored) {
                }
                track = null;
            }
        }
    }
}
