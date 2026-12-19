package com.ownProject.rigflow.editor.nla;

import com.ownProject.rigflow.editor.audio.PcmAudioBuffer;
import com.ownProject.rigflow.editor.graph.modifiers.CurveModifier;
import com.ownProject.rigflow.editor.graph.modifiers.CurveModifierStack;
import com.ownProject.rigflow.editor.lipsync.AudioLipSyncAnalyzer;
import com.ownProject.rigflow.editor.lipsync.MouthCue;
import com.ownProject.rigflow.editor.lipsync.RhubarbLipSyncImporter;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.test.Test;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for NLA sequencer, curve modifiers, and lip-sync:
 * multi-track NLA sequencing (mute/solo/crossfade/additive/JSON), procedural curve modifiers,
 * Rhubarb JSON/TSV lip-sync import & round-trip, PCM RMS/ZCR lip-sync + onset beat detection,
 * and MotionStudioPanel state/mouth-sync integration.
 */
public final class NlaCurveModsAndLipSyncTest {

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected <" + expected + "> +/- " + eps + " but was <" + actual + ">",
                Math.abs(expected - actual) <= eps);
    }

    @Test(timeout = 120000)
    public void nlaSequencerSupportsMuteSoloCrossfadeAdditiveAndJsonRoundTrip() {
        NlaSequencer seq = new NlaSequencer();
        NlaTrack base = new NlaTrack("base", "Base Motion");
        base.addClip(new NlaClip("c1", "walk", 0.0f, 2.0f, 1.0f, 0.5f, 0.5f, 1.0f, true, NlaClip.MixMode.OVERRIDE));
        NlaTrack add = new NlaTrack("add", "Additive Breath");
        add.addClip(new NlaClip("c2", "breath", 0.0f, 2.0f, 2.0f, 0.0f, 0.0f, 0.5f, true, NlaClip.MixMode.ADDITIVE));
        seq.addTrack(base);
        seq.addTrack(add);

        Map<String, Float> durs = Map.of("walk", 1.0f, "breath", 1.0f);
        // At t=0.25s: base clip blend-in = 0.5 -> override 0 -> 10 => 5.0; additive breath = 4.0 * 0.5 => +2.0 => 7.0
        float val = seq.evaluateScalar(0.25f, 0.0f, durs, (anim, local) -> "walk".equals(anim) ? 10.0f : 4.0f);
        assertNear("crossfade + additive layering", 7.0f, val, 1.0E-3f);

        // Looping time scale check on additive clip (scale=2.0, dur=1.0, t=0.75 -> 0.5)
        List<NlaSequencer.EvaluatedClipSample> samples = seq.evaluateAt(0.75f, durs);
        assertEquals("two active clip samples", 2, samples.size());
        assertNear("additive clip scaled loop local time", 0.5f, samples.get(1).localTimeSec(), 1.0E-3f);

        // Solo isolates additive track
        add.solo = true;
        float soloVal = seq.evaluateScalar(0.25f, 1.0f, durs, (anim, local) -> "walk".equals(anim) ? 10.0f : 4.0f);
        assertNear("solo suppresses base track", 3.0f, soloVal, 1.0E-3f);

        // Mute suppresses even soloed track
        add.muted = true;
        float muteVal = seq.evaluateScalar(0.25f, 1.0f, durs, (anim, local) -> "walk".equals(anim) ? 10.0f : 4.0f);
        assertNear("mute returns base value", 1.0f, muteVal, 1.0E-3f);

        // JSON round-trip preserves structure and duration
        add.muted = false;
        add.solo = false;
        NlaSequencer restored = NlaSequencer.fromJson(seq.toJson());
        assertEquals("round-trip track count", 2, restored.tracks().size());
        assertNear("round-trip total duration", 2.0f, restored.totalDurationSec(), 1.0E-3f);
        assertEquals("round-trip mix mode", NlaClip.MixMode.ADDITIVE, restored.tracks().get(1).clips.get(0).mixMode());
    }

    @Test(timeout = 120000)
    public void curveModifierStackAppliesCycleSineNoiseAndSpringDeterministically() {
        CurveModifierStack stack = new CurveModifierStack();
        stack.add(new CurveModifier("cyc", CurveModifier.Type.CYCLE, true, 0.0f, 1.0f, 0.0f, 1.0f, 2.0f, 0, 1.0f));
        assertNear("cycle wraps t=2.5 to t=0.5", 5.0f, stack.evaluate(2.5f, t -> t * 10.0), 1.0E-3f);

        // Sine wave at quarter period = +amplitude
        stack.clear();
        stack.add(new CurveModifier("sin", CurveModifier.Type.SINE_WAVE, true, 4.0f, 1.0f, 0.0f, 1.0f, 1.0f, 0, 1.0f));
        assertNear("sine quarter-period peak", 14.0f, stack.evaluate(0.25f, t -> 10.0), 1.0E-3f);

        // Spring overshoot decays toward 0
        stack.clear();
        stack.add(new CurveModifier("spr", CurveModifier.Type.SPRING_OVERSHOOT, true, 10.0f, 1.0f, 0.0f, 2.0f, 1.0f, 0, 1.0f));
        float early = Math.abs(stack.evaluate(0.25f, t -> 0.0));
        float late = Math.abs(stack.evaluate(2.25f, t -> 0.0));
        assertTrue("spring overshoot decays over time", early > late && late < 0.2f);

        // Noise is deterministic per seed and changes smoothly with seed
        stack.clear();
        stack.add(new CurveModifier("ns1", CurveModifier.Type.NOISE, true, 5.0f, 2.0f, 0.1f, 1.0f, 1.0f, 42, 1.0f));
        float a = stack.evaluate(0.37f, t -> 0.0);
        float b = stack.evaluate(0.37f, t -> 0.0);
        assertNear("noise deterministic", a, b, 1.0E-6f);
        assertTrue("noise bounded by amplitude", Math.abs(a) <= 5.001f);

        float[] baked = stack.bakeSamples(0.0f, 1.0f, 0.25f, t -> 1.0);
        assertEquals("bake sample count", 5, baked.length);
    }

    @Test(timeout = 120000)
    public void rhubarbImporterParsesJsonTsvAndRoundTrips() {
        String json = """
                {
                  "metadata": { "soundFile": "hello.wav", "duration": 0.9 },
                  "mouthCues": [
                    { "start": 0.00, "end": 0.20, "value": "X" },
                    { "start": 0.20, "end": 0.55, "value": "D" },
                    { "start": 0.55, "end": 0.90, "value": "F" }
                  ]
                }
                """;
        List<MouthCue> fromJson = RhubarbLipSyncImporter.parseAuto(json);
        assertEquals("json cue count", 3, fromJson.size());
        assertEquals("mid cue viseme", "D", RhubarbLipSyncImporter.sampleAt(fromJson, 0.35f).viseme());
        assertNear("D mouth openness", 1.0f, RhubarbLipSyncImporter.sampleAt(fromJson, 0.35f).mouthOpenAmount(), 1.0E-3f);
        assertTrue("F mouth form is puckered (<0)", RhubarbLipSyncImporter.sampleAt(fromJson, 0.7f).mouthFormAmount() < -0.5f);

        String serialized = RhubarbLipSyncImporter.toJson(fromJson);
        List<MouthCue> roundTrip = RhubarbLipSyncImporter.parseJson(serialized);
        assertEquals("round-trip count", 3, roundTrip.size());
        assertEquals("round-trip tail viseme", "F", roundTrip.get(2).viseme());

        String tsv = "# rhubarb export\n0.00\tX\n0.15\tC\n0.40\t0.65\tB\n";
        List<MouthCue> fromTsv = RhubarbLipSyncImporter.parseAuto(tsv);
        assertEquals("tsv cue count", 3, fromTsv.size());
        assertNear("2-col tsv end inferred from next row", 0.40f, fromTsv.get(1).endSec(), 1.0E-3f);
        assertNear("3-col tsv explicit end", 0.65f, fromTsv.get(2).endSec(), 1.0E-3f);
        assertEquals("invalid viseme normalized to X", "X", MouthCue.normalizeViseme("Z9"));
    }

    @Test(timeout = 120000)
    public void audioLipSyncAnalyzerDetectsSpeechVisemesAndBeatsWithoutMutatingBuffer() {
        int sr = 16000;
        int totalSamples = sr * 2; // 2.0 seconds
        short[] pcm = new short[totalSamples];

        // 0.0 - 0.5s silence
        // 0.5 - 1.0s loud 220Hz tone (wide open vowel)
        for (int i = sr / 2; i < sr; i++) {
            pcm[i] = (short) (Math.sin(2.0 * Math.PI * 220.0 * i / sr) * 20000.0);
        }
        // 1.0 - 1.3s silence
        // 1.3 - 1.7s crisp higher-frequency burst (consonant/beat onset)
        for (int i = (int) (sr * 1.3f); i < (int) (sr * 1.7f); i++) {
            pcm[i] = (short) (Math.sin(2.0 * Math.PI * 2600.0 * i / sr) * 14000.0);
        }

        ByteBuffer buf = ByteBuffer.allocateDirect(totalSamples * 2).order(ByteOrder.nativeOrder());
        for (short s : pcm) {
            buf.putShort(s);
        }
        buf.flip();
        int initialPos = buf.position();

        PcmAudioBuffer audio = new PcmAudioBuffer(sr, buf, null);
        List<MouthCue> cues = AudioLipSyncAnalyzer.analyzeBuffer(audio, 50, 0.03f);
        assertFalse("detected non-empty cues", cues.isEmpty());
        assertEquals("initial buffer position preserved", initialPos, buf.position());
        assertEquals("silence at 0.1s", "X", RhubarbLipSyncImporter.sampleAt(cues, 0.1f).viseme());
        assertTrue("vowel at 0.75s opens mouth", RhubarbLipSyncImporter.sampleAt(cues, 0.75f).mouthOpenAmount() >= 0.6f);

        float[] beats = AudioLipSyncAnalyzer.detectBeats(audio, 20.0f, 1.5f);
        assertTrue("detects at least 2 beat onsets (0.5s & 1.3s)", beats.length >= 2);
        assertNear("first onset near 0.5s", 0.5f, beats[0], 0.08f);

        float[] openCurve = AudioLipSyncAnalyzer.toMouthOpenSamples(cues, 1.0f, 10.0f);
        assertEquals("mouth open sample count", 11, openCurve.length);
    }

    @Test(timeout = 120000)
    public void motionStudioPanelSyncsLipSyncCuesToPuppetMouthParameters() {
        MotionStudioPanel.clearAll();
        PuppetRigManager.initializeStandardVtuberRig();

        MotionStudioPanel.setMouthCues(List.of(
                new MouthCue(0.0f, 0.3f, "X"),
                new MouthCue(0.3f, 0.8f, "D"),
                new MouthCue(0.8f, 1.2f, "F")));
        MotionStudioPanel.setBeatMarkers(new float[] { 0.3f, 0.8f });
        MotionStudioPanel.setPlayheadSec(0.5f);

        int updated = MotionStudioPanel.syncPuppetMouthAtPlayhead();
        assertEquals("updated both mouth params", 2, updated);
        assertNear("ParamMouthOpenY synced to D (1.0)", 1.0f, PuppetRigManager.getParameterValue("ParamMouthOpenY"), 1.0E-3f);
        assertEquals("2 beat markers stored", 2, MotionStudioPanel.beatMarkers().size());

        MotionStudioPanel.setPlayheadSec(1.0f);
        MotionStudioPanel.syncPuppetMouthAtPlayhead();
        assertNear("ParamMouthForm synced to F (-0.9)", -0.9f, PuppetRigManager.getParameterValue("ParamMouthForm"), 1.0E-3f);

        MotionStudioPanel.clearAll();
        assertTrue("clearAll resets tracks/cues/beats", MotionStudioPanel.mouthCues().isEmpty()
                && MotionStudioPanel.beatMarkers().isEmpty()
                && MotionStudioPanel.sequencer().tracks().isEmpty());
    }
}
