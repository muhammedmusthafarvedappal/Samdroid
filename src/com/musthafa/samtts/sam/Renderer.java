package com.musthafa.samtts.sam;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the sound. A line by line port of the add-on's renderer: the same formant frequencies, the
 * same blends between phonemes, the same sampled consonants, the same glottal pulse, so the phone
 * makes the same 22050 Hz, 8-bit samples the add-on makes.
 */
public final class Renderer {

    private static final int PHONEME_PERIOD = 1;
    private static final int PHONEME_QUESTION = 2;
    private static final int RISING_INFLECTION = 255;
    private static final int FALLING_INFLECTION = 1;

    private Renderer() { }

    /** The five-line output buffer: every write lays down five samples at once. */
    private static final class OutputBuffer {
        static final int[][] TIMETABLE = {
                {162, 167, 167, 127, 128},   // formants
                {226, 60, 60, 0, 0},         // unvoiced sample 0
                {225, 60, 59, 0, 0},         // unvoiced sample 1
                {200, 0, 0, 54, 55},         // voiced sample 0
                {199, 0, 0, 54, 54}          // voiced sample 1
        };

        final byte[] buffer;
        int bufferpos = 0;
        int oldTimetableIndex = 0;

        OutputBuffer(int size) {
            buffer = new byte[Math.max(size, 1)];
        }

        void write(int index, int value) {
            int scaled = (value & 15) * 16;
            int[] five = {scaled, scaled, scaled, scaled, scaled};
            writeArray(index, five);
        }

        void writeArray(int index, int[] array) {
            bufferpos += TIMETABLE[oldTimetableIndex][index];
            int pos = bufferpos / 50;
            if (pos > buffer.length) throw new IllegalStateException("buffer overflow");
            oldTimetableIndex = index;
            for (int k = 0; k < 5; k++) {
                if (pos + k < buffer.length) buffer[pos + k] = (byte) array[k];
            }
        }

        byte[] get() {
            int n = bufferpos / 50;
            if (n > buffer.length) n = buffer.length;
            byte[] out = new byte[n];
            System.arraycopy(buffer, 0, out, 0, n);
            return out;
        }
    }

    /** The mouth and throat sliders move the first two formants, as they do in the add-on. */
    private static int[][] setMouthThroat(int mouth, int throat) {
        int[] f1 = new int[Tables.FREQUENCY_DATA.length];
        int[] f2 = new int[Tables.FREQUENCY_DATA.length];
        int[] f3 = new int[Tables.FREQUENCY_DATA.length];
        for (int i = 0; i < Tables.FREQUENCY_DATA.length; i++) {
            int v = Tables.FREQUENCY_DATA[i];
            f1[i] = v & 0xFF;
            f2[i] = (v >> 8) & 0xFF;
            f3[i] = (v >> 16) & 0xFF;
        }
        for (int pos = 5; pos < 30; pos++) {
            f1[pos] = trans(mouth, f1[pos]);
            f2[pos] = trans(throat, f2[pos]);
        }
        for (int pos = 48; pos < 54; pos++) {
            f1[pos] = trans(mouth, f1[pos]);
            f2[pos] = trans(throat, f2[pos]);
        }
        return new int[][]{f1, f2, f3};
    }

    private static int trans(int factor, int initialFrequency) {
        return ((((factor * initialFrequency) >> 8) & 0xFF)) << 1;
    }

    private static final class Frames {
        int[] pitches;
        int[][] frequency;
        int[][] amplitude;
        int[] sampledConsonantFlag;
        int frameCount;
    }

    private static Frames createFrames(int pitch, List<Parser.Phoneme> tuples, int[][] frequencyData,
                                       int inflectionAmount) {
        double scale = inflectionAmount / 50.0;
        int risingInflection = scale > 0 ? (int) (RISING_INFLECTION * scale) : 0;
        int fallingInflection = scale > 0 ? (int) (FALLING_INFLECTION * scale) : 0;
        risingInflection = Math.max(0, Math.min(255, risingInflection));
        fallingInflection = Math.max(0, Math.min(255, fallingInflection));

        List<Integer> pitches = new ArrayList<Integer>();
        List<Integer> f0 = new ArrayList<Integer>();
        List<Integer> f1 = new ArrayList<Integer>();
        List<Integer> f2 = new ArrayList<Integer>();
        List<Integer> a0 = new ArrayList<Integer>();
        List<Integer> a1 = new ArrayList<Integer>();
        List<Integer> a2 = new ArrayList<Integer>();
        List<Integer> scf = new ArrayList<Integer>();

        for (Parser.Phoneme t : tuples) {
            int phoneme = t.index;
            if (phoneme == PHONEME_PERIOD) addInflection(fallingInflection, pitches.size(), pitches);
            else if (phoneme == PHONEME_QUESTION) addInflection(risingInflection, pitches.size(), pitches);
            int phase1 = t.stress < Tables.STRESS_PITCH_TABLE.length ? Tables.STRESS_PITCH_TABLE[t.stress] : 0;
            phase1 = (int) (phase1 * scale);
            int frames = t.length;
            for (int i = 0; i < frames; i++) {
                f0.add(frequencyData[0][phoneme]);
                f1.add(frequencyData[1][phoneme]);
                f2.add(frequencyData[2][phoneme]);
                int amp = phoneme < Tables.AMPLITUDE_DATA.length ? Tables.AMPLITUDE_DATA[phoneme] : 0;
                a0.add(amp & 0xFF);
                a1.add((amp >> 8) & 0xFF);
                a2.add((amp >> 16) & 0xFF);
                scf.add(phoneme < Tables.SAMPLED_CONSONANT_FLAGS.length
                        ? Tables.SAMPLED_CONSONANT_FLAGS[phoneme] : 0);
                pitches.add((pitch + phase1) & 0xFF);
            }
        }

        Frames f = new Frames();
        f.pitches = toArray(pitches);
        f.frequency = new int[][]{toArray(f0), toArray(f1), toArray(f2)};
        f.amplitude = new int[][]{toArray(a0), toArray(a1), toArray(a2)};
        f.sampledConsonantFlag = toArray(scf);
        return f;
    }

    private static void addInflection(int inflection, int pos, List<Integer> pitches) {
        int end = pos;
        if (pos < 30) {
            pos = 0;
        } else {
            pos -= 30;
        }
        while (pos < pitches.size() && pitches.get(pos) == 127) pos++;
        while (pos != end && pos < pitches.size()) {
            int a = pitches.get(pos);
            a += inflection;
            pitches.set(pos, a & 0xFF);
            pos++;
            while (pos != end && pos < pitches.size() && pitches.get(pos) == 255) pos++;
        }
    }

    private static int[] toArray(List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }

    /** Smooths the join between two phonemes by spreading a linear change across the blend frames. */
    private static int createTransitions(int[] pitches, int[][] frequency, int[][] amplitude,
                                         List<Parser.Phoneme> tuples) {
        int[][] tables = {pitches, frequency[0], frequency[1], frequency[2],
                amplitude[0], amplitude[1], amplitude[2]};
        int boundary = 0;
        for (int pos = 0; pos < tuples.size() - 1; pos++) {
            int phoneme = tuples.get(pos).index;
            int nextPhoneme = tuples.get(pos + 1).index;
            int nextRank = nextPhoneme < Tables.BLEND_RANK.length ? Tables.BLEND_RANK[nextPhoneme] : 0;
            int rank = phoneme < Tables.BLEND_RANK.length ? Tables.BLEND_RANK[phoneme] : 0;
            int outBlendFrames;
            int inBlendFrames;
            if (rank == nextRank) {
                outBlendFrames = phoneme < Tables.OUT_BLEND_LENGTH.length ? Tables.OUT_BLEND_LENGTH[phoneme] : 0;
                inBlendFrames = nextPhoneme < Tables.OUT_BLEND_LENGTH.length
                        ? Tables.OUT_BLEND_LENGTH[nextPhoneme] : 0;
            } else if (rank < nextRank) {
                outBlendFrames = nextPhoneme < Tables.IN_BLEND_LENGTH.length
                        ? Tables.IN_BLEND_LENGTH[nextPhoneme] : 0;
                inBlendFrames = nextPhoneme < Tables.OUT_BLEND_LENGTH.length
                        ? Tables.OUT_BLEND_LENGTH[nextPhoneme] : 0;
            } else {
                outBlendFrames = phoneme < Tables.OUT_BLEND_LENGTH.length ? Tables.OUT_BLEND_LENGTH[phoneme] : 0;
                inBlendFrames = phoneme < Tables.IN_BLEND_LENGTH.length ? Tables.IN_BLEND_LENGTH[phoneme] : 0;
            }
            boundary += tuples.get(pos).length;
            int transEnd = boundary + inBlendFrames;
            int transStart = boundary - outBlendFrames;
            int transLength = outBlendFrames + inBlendFrames;
            if (((transLength - 2) & 128) == 0) {
                int curWidth = tuples.get(pos).length >> 1;
                int nextWidth = tuples.get(pos + 1).length >> 1;
                int pitchEnd = boundary + nextWidth;
                int pitchStart = boundary - curWidth;
                if (pitchEnd < pitches.length && pitchStart >= 0) {
                    int pitchDiff = pitches[pitchEnd] - pitches[pitchStart];
                    interpolate(tables, curWidth + nextWidth, 0, transStart, pitchDiff);
                }
                for (int table = 1; table < 7; table++) {
                    int value = read(tables, table, transEnd) - read(tables, table, transStart);
                    interpolate(tables, transLength, table, transStart, value);
                }
            }
        }
        if (!tuples.isEmpty()) return boundary + tuples.get(tuples.size() - 1).length;
        return boundary;
    }

    private static int read(int[][] tables, int table, int pos) {
        if (pos < 0 || pos >= tables[table].length) return 0;
        return tables[table][pos];
    }

    private static void interpolate(int[][] tables, int width, int table, int frame, int change) {
        if (width == 0) return;
        boolean sign = change < 0;
        int remainder = Math.abs(change) % width;
        int div = change / width;
        int error = 0;
        int pos = width;
        while (pos > 1) {
            pos--;
            int val = read(tables, table, frame) + div;
            error += remainder;
            if (error >= width) {
                error -= width;
                if (sign) {
                    val -= 1;
                } else if (val != 0) {
                    val += 1;
                }
            }
            frame += 1;
            if (frame < tables[table].length) tables[table][frame] = val;
        }
    }

    private static Frames prepareFrames(List<Parser.Phoneme> phonemes, int pitch, int mouth, int throat,
                                        boolean singmode, int inflection) {
        int[][] freqData = setMouthThroat(mouth, throat);
        Frames frames = createFrames(pitch, phonemes, freqData, inflection);
        frames.frameCount = createTransitions(frames.pitches, frames.frequency, frames.amplitude, phonemes);
        if (!singmode) {
            double scale = inflection / 50.0;
            for (int i = 0; i < frames.pitches.length; i++) {
                if (i < frames.frequency[0].length) {
                    int f1Adjust = (int) ((frames.frequency[0][i] >> 1) * scale);
                    frames.pitches[i] = (frames.pitches[i] - f1Adjust) & 0xFF;
                }
            }
        }
        for (int i = frames.amplitude[0].length - 1; i >= 0; i--) {
            if (frames.amplitude[0][i] < Tables.AMPLITUDE_RESCALE.length) {
                frames.amplitude[0][i] = Tables.AMPLITUDE_RESCALE[frames.amplitude[0][i]];
            }
            if (frames.amplitude[1][i] < Tables.AMPLITUDE_RESCALE.length) {
                frames.amplitude[1][i] = Tables.AMPLITUDE_RESCALE[frames.amplitude[1][i]];
            }
            if (frames.amplitude[2][i] < Tables.AMPLITUDE_RESCALE.length) {
                frames.amplitude[2][i] = Tables.AMPLITUDE_RESCALE[frames.amplitude[2][i]];
            }
        }
        return frames;
    }

    private static int renderSample(OutputBuffer output, int lastSampleOffset, int consonantFlag, int pitch) {
        int kind = (consonantFlag & 7) - 1;
        int samplePage = (kind * 256) & 0xFFFF;
        int off = consonantFlag & 248;

        if (off == 0) {
            int phase1 = ((pitch >> 4) ^ 255) & 0xFF;
            off = lastSampleOffset & 0xFF;
            while (true) {
                off = renderSampleInner(output, samplePage, off, 3, 26, 4, 6);
                off = (off + 1) & 0xFF;
                phase1 = (phase1 + 1) & 0xFF;
                if (phase1 == 0) break;
            }
            return off;
        }
        off = (off ^ 255) & 0xFF;
        int value0 = kind < Tables.SAMPLED_CONSONANT_VALUES0.length
                ? (Tables.SAMPLED_CONSONANT_VALUES0[kind] & 0xFF) : 0;
        while (true) {
            off = renderSampleInner(output, samplePage, off, 2, 5, 1, value0);
            off = (off + 1) & 0xFF;
            if (off == 0) break;
        }
        return lastSampleOffset;
    }

    private static int renderSampleInner(OutputBuffer output, int samplePage, int off,
                                         int index1, int value1, int index0, int value0) {
        int sampleIdx = samplePage + off;
        if (sampleIdx >= Tables.SAMPLE_TABLE.length) return off;
        int sample = Tables.SAMPLE_TABLE[sampleIdx];
        int bit = 8;
        while (bit > 0) {
            if ((sample & 128) != 0) {
                output.write(index1, value1);
            } else {
                output.write(index0, value0);
            }
            sample = (sample << 1) & 0xFF;
            bit--;
        }
        return off;
    }

    private static void processFrames(OutputBuffer output, int frameCount, int speed, int[][] frequency,
                                      int[] pitches, int[][] amplitude, int[] sampledConsonantFlag) {
        int speedcounter = speed;
        int phase1 = 0, phase2 = 0, phase3 = 0;
        int lastSampleOffset = 0;
        int pos = 0;
        if (pitches.length == 0) return;
        int glottalPulse = pitches[0];
        int mem38 = (int) (glottalPulse * 0.75);

        int[] amp0Tab = amplitude[0], amp1Tab = amplitude[1], amp2Tab = amplitude[2];
        int[] freq0Tab = frequency[0], freq1Tab = frequency[1], freq2Tab = frequency[2];

        while (frameCount > 0) {
            if (pos >= sampledConsonantFlag.length) break;
            int flags = sampledConsonantFlag[pos];
            if ((flags & 248) != 0) {
                int pitchVal = (pos & 0xFF) < pitches.length ? pitches[pos & 0xFF] : 0;
                lastSampleOffset = renderSample(output, lastSampleOffset, flags, pitchVal);
                pos += 2;
                frameCount -= 2;
                speedcounter = speed;
            } else {
                int p1 = phase1 * 256;
                int p2 = phase2 * 256;
                int p3 = phase3 * 256;
                int amp0 = pos < amp0Tab.length ? (amp0Tab[pos] & 0x0F) : 0;
                int amp1 = pos < amp1Tab.length ? (amp1Tab[pos] & 0x0F) : 0;
                int amp2 = pos < amp2Tab.length ? (amp2Tab[pos] & 0x0F) : 0;
                int freq0 = pos < freq0Tab.length ? freq0Tab[pos] : 0;
                int freq1 = pos < freq1Tab.length ? freq1Tab[pos] : 0;
                int freq2 = pos < freq2Tab.length ? freq2Tab[pos] : 0;
                int step1 = (freq0 * 256) / 4;
                int step2 = (freq1 * 256) / 4;
                int step3 = (freq2 * 256) / 4;
                int[] ary = new int[5];
                for (int k = 0; k < 5; k++) {
                    int sp1 = Tables.SINUS[(p1 >> 8) & 0xFF];
                    int sp2 = Tables.SINUS[(p2 >> 8) & 0xFF];
                    int rp3 = ((p3 >> 8) & 0xFF) < 129 ? -0x70 : 0x70;
                    int mux = (sp1 * amp0 + sp2 * amp1 + rp3 * amp2) / 32;
                    mux = mux + 128;
                    if (mux < 0) mux = 0;
                    else if (mux > 255) mux = 255;
                    ary[k] = mux;
                    p1 += step1;
                    p2 += step2;
                    p3 += step3;
                }
                output.writeArray(0, ary);
                speedcounter--;
                if (speedcounter == 0) {
                    pos++;
                    frameCount--;
                    if (frameCount == 0) return;
                    speedcounter = speed;
                }
                glottalPulse--;
                if (glottalPulse != 0) {
                    mem38--;
                    if (mem38 != 0 || flags == 0) {
                        freq0 = pos < frequency[0].length ? frequency[0][pos] : 0;
                        freq1 = pos < frequency[1].length ? frequency[1][pos] : 0;
                        freq2 = pos < frequency[2].length ? frequency[2][pos] : 0;
                        phase1 = phase1 + freq0;
                        phase2 = phase2 + freq1;
                        phase3 = phase3 + freq2;
                        continue;
                    }
                    int pitchVal = (pos & 0xFF) < pitches.length ? pitches[pos & 0xFF] : 0;
                    lastSampleOffset = renderSample(output, lastSampleOffset, flags, pitchVal);
                }
                if (pos < pitches.length) {
                    glottalPulse = pitches[pos];
                } else {
                    glottalPulse = 0;
                }
                mem38 = (int) (glottalPulse * 0.75);
                phase1 = 0;
                phase2 = 0;
                phase3 = 0;
            }
        }
    }

    /** The whole renderer: phonemes in, 8-bit unsigned samples out at 22050 Hz. */
    public static byte[] render(List<Parser.Phoneme> phonemes, int pitch, int mouth, int throat,
                                int speed, boolean singmode, int inflection) {
        pitch = pitch & 0xFF;
        mouth = mouth & 0xFF;
        throat = throat & 0xFF;
        speed = (speed == 0 ? 72 : speed) & 0xFF;
        Frames frames = prepareFrames(phonemes, pitch, mouth, throat, singmode, inflection);
        int totalFrames = 0;
        for (Parser.Phoneme p : phonemes) totalFrames += p.length;
        int bufferSize = (int) (176.4 * totalFrames * speed);
        if (bufferSize == 0) return new byte[0];
        OutputBuffer output = new OutputBuffer(bufferSize);
        processFrames(output, frames.frameCount, speed, frames.frequency, frames.pitches,
                frames.amplitude, frames.sampledConsonantFlag);
        return output.get();
    }
}
