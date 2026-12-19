package com.ownProject.rigflow.editor.lipsync;

import com.ownProject.rigflow.editor.audio.PcmAudioBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java audio-driven auto lip-sync analyzer and onset/beat marker detector.
 * Computes window RMS energy and zero-crossing rate (ZCR) directly from 16-bit PCM samples
 * without mutating the source {@link PcmAudioBuffer} cursor position.
 */
public final class AudioLipSyncAnalyzer {
    private static final float MIN_BEAT_INTERVAL_SEC = 0.12f;

    private AudioLipSyncAnalyzer() {}

    public static List<MouthCue> analyzeBuffer(PcmAudioBuffer buffer, int windowMs, float silenceThreshold) {
        if (buffer == null || buffer.leftData == null || buffer.sampleRate <= 0) {
            return List.of();
        }
        return analyzePcm16(readMonoSamples(buffer), buffer.sampleRate, windowMs, silenceThreshold);
    }

    public static float[] detectBeats(PcmAudioBuffer buffer, float hopMs, float sensitivity) {
        if (buffer == null || buffer.leftData == null || buffer.sampleRate <= 0) {
            return new float[0];
        }
        return detectBeats(readMonoSamples(buffer), buffer.sampleRate, hopMs, sensitivity);
    }

    public static List<MouthCue> analyzePcm16(
            short[] samples, int sampleRate, int windowMs, float silenceThreshold) {
        if (samples == null || samples.length == 0 || sampleRate <= 0) {
            return List.of();
        }
        int clampedWindowMs = Math.max(10, windowMs);
        int windowSamples = Math.max(1, (int) ((sampleRate * (long) clampedWindowMs) / 1000L));
        float threshold = Math.max(0.005f, silenceThreshold);

        List<MouthCue> merged = new ArrayList<>();
        for (int offset = 0; offset < samples.length; offset += windowSamples) {
            int end = Math.min(samples.length, offset + windowSamples);
            int count = end - offset;
            if (count <= 0) {
                break;
            }
            double sumSq = 0.0;
            int zeroCrossings = 0;
            int prev = samples[offset];
            for (int i = offset; i < end; i++) {
                float norm = samples[i] / 32768.0f;
                sumSq += norm * norm;
                if ((samples[i] >= 0 && prev < 0) || (samples[i] < 0 && prev >= 0)) {
                    zeroCrossings++;
                }
                prev = samples[i];
            }
            float rms = (float) Math.sqrt(sumSq / count);
            float zcr = count > 1 ? (float) zeroCrossings / (count - 1) : 0.0f;
            String viseme = classifyViseme(rms, zcr, threshold);

            float startSec = (float) offset / sampleRate;
            float endSec = (float) end / sampleRate;
            if (!merged.isEmpty() && merged.get(merged.size() - 1).viseme().equals(viseme)) {
                MouthCue prevCue = merged.get(merged.size() - 1);
                merged.set(merged.size() - 1, new MouthCue(prevCue.startSec(), endSec, viseme));
            } else {
                merged.add(new MouthCue(startSec, endSec, viseme));
            }
        }
        return merged;
    }

    /**
     * Detects rhythmic audio onset/beat timestamps (in seconds) using half-wave rectified
     * RMS energy flux against an adaptive local mean threshold.
     */
    public static float[] detectBeats(short[] samples, int sampleRate, float hopMs, float sensitivity) {
        if (samples == null || samples.length == 0 || sampleRate <= 0) {
            return new float[0];
        }
        float clampedHopMs = Math.max(5.0f, hopMs);
        int hopSamples = Math.max(1, (int) Math.round(sampleRate * (clampedHopMs / 1000.0)));
        int frames = (samples.length + hopSamples - 1) / hopSamples;
        if (frames < 2) {
            return new float[0];
        }

        float[] rms = new float[frames];
        for (int f = 0; f < frames; f++) {
            int start = f * hopSamples;
            int end = Math.min(samples.length, start + hopSamples);
            double sumSq = 0.0;
            for (int i = start; i < end; i++) {
                float norm = samples[i] / 32768.0f;
                sumSq += norm * norm;
            }
            rms[f] = (float) Math.sqrt(sumSq / Math.max(1, end - start));
        }

        float[] flux = new float[frames];
        for (int f = 1; f < frames; f++) {
            flux[f] = Math.max(0.0f, rms[f] - rms[f - 1]);
        }

        int contextRadius = 8;
        float sens = Math.max(1.05f, sensitivity);
        float energyFloor = 0.04f;
        List<Float> beats = new ArrayList<>();
        float lastBeatSec = -10.0f;

        for (int f = 1; f < frames; f++) {
            int lo = Math.max(1, f - contextRadius);
            int hi = Math.min(frames - 1, f + contextRadius);
            float mean = 0.0f;
            int cnt = 0;
            for (int k = lo; k <= hi; k++) {
                mean += flux[k];
                cnt++;
            }
            mean /= Math.max(1, cnt);
            float adaptiveThresh = Math.max(energyFloor, mean * sens);
            boolean isLocalMax = flux[f] >= flux[f - 1]
                    && (f + 1 >= frames || flux[f] >= flux[f + 1]);
            if (isLocalMax && flux[f] > adaptiveThresh) {
                float timeSec = (float) (f * hopSamples) / sampleRate;
                if (timeSec - lastBeatSec >= MIN_BEAT_INTERVAL_SEC) {
                    beats.add(timeSec);
                    lastBeatSec = timeSec;
                }
            }
        }

        float[] out = new float[beats.size()];
        for (int i = 0; i < beats.size(); i++) {
            out[i] = beats.get(i);
        }
        return out;
    }

    public static float[] toMouthOpenSamples(List<MouthCue> cues, float durationSec, float fps) {
        float safeFps = Math.max(1.0f, fps);
        float safeDur = Math.max(0.0f, durationSec);
        int count = Math.max(1, (int) Math.floor(safeDur * safeFps) + 1);
        float[] values = new float[count];
        for (int i = 0; i < count; i++) {
            float t = Math.min(safeDur, i / safeFps);
            values[i] = RhubarbLipSyncImporter.sampleAt(cues, t).mouthOpenAmount();
        }
        return values;
    }

    private static String classifyViseme(float rms, float zcr, float silenceThreshold) {
        if (rms < silenceThreshold) {
            return "X";
        }
        if (rms < silenceThreshold * 1.8f) {
            return zcr > 0.25f ? "B" : "A";
        }
        if (rms < 0.22f) {
            if (zcr > 0.22f) {
                return "B";
            }
            return zcr > 0.1f ? "C" : "F";
        }
        if (rms < 0.36f) {
            return zcr > 0.16f ? "C" : "E";
        }
        return "D";
    }

    private static short[] readMonoSamples(PcmAudioBuffer buffer) {
        ShortBuffer sb = buffer.leftData.duplicate().asShortBuffer();
        int count = sb.remaining();
        short[] samples = new short[count];
        sb.get(samples);
        return samples;
    }
}
