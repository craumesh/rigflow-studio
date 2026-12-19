package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioPanel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.TestFixtures;
import org.lwjgl.glfw.GLFW;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Audio: an audio folder, an event created from a WAV file, keying the event, the decoded waveform, playback
 * through OpenAL (OpenAL Soft's null output, so nothing is heard; see ./build.sh gui-test), and the waveform drawn in
 * the Audio view.
 */
public class AudioGuiTest {
    private static File wav(File dir, float seconds) throws Exception {
        File f = new File(dir, "tone.wav");
        int rate = 44100, frames = Math.round(rate * seconds); // mono 16-bit
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(f))) {
            out.writeBytes("RIFF");
            out.writeInt(Integer.reverseBytes(36 + frames * 2));
            out.writeBytes("WAVEfmt ");
            out.writeInt(Integer.reverseBytes(16));
            out.writeShort(Short.reverseBytes((short)1));
            out.writeShort(Short.reverseBytes((short)1));
            out.writeInt(Integer.reverseBytes(rate));
            out.writeInt(Integer.reverseBytes(rate * 2));
            out.writeShort(Short.reverseBytes((short)2));
            out.writeShort(Short.reverseBytes((short)16));
            out.writeBytes("data");
            out.writeInt(Integer.reverseBytes(frames * 2));
            for (int i = 0; i < frames; i++) out.writeShort(Short.reverseBytes((short)(12000 * Math.sin(2 * Math.PI * 440 * i / rate))));
        }
        return f;
    }

    /** The audio folders of the test that runs and what it opened, put away by leaveAudioTest. */
    private static final List<File> folders = new ArrayList<>();
    private static Runnable narrowAgain;
    private static AudioPanel openView;

    private static void requireAudio() {
        if (!GuiApp.audioEnabled()) throw new TestRunner.SkipException("audio needs ALSOFT_DRIVERS=null (./build.sh gui-test)");
    }

    /**
     * What a test of this class leaves, also after a failure: the widened pane, the Audio view, a running playback, animate mode, and the audio
     * folders (deleted after the project that has one as its audio path is replaced by a new one).
     */
    private static void leaveAudioTest() throws Exception {
        Cleanup.run(() -> {
            Runnable narrow = narrowAgain;
            narrowAgain = null;
            if (narrow != null) narrow.run();
        }, () -> {
            AudioPanel panel = openView;
            openView = null;
            if (panel != null) GuiApp.closeView(panel);
        }, () -> {
            if (GuiApp.ui(() -> EditorGlobals.editor.isPlayingAnimation())) {
                GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton));
                GuiApp.waitFor("playback to stop", 5000, () -> !EditorGlobals.editor.isPlayingAnimation());
            }
        }, () -> {
            if (GuiApp.ui(() -> EditorGlobals.editor.animateMode)) backToSetupMode();
        }, GuiApp::newProject, () -> {
            for (File folder : folders) TestFixtures.deleteRecursively(folder);
            folders.clear();
        });
    }

    /** A new project with an event playing a WAV of this length, keyed at frame 0 in animate mode; returns the decoded buffer. */
    private static PcmAudioBuffer eventKeyedAtFrameZero(float seconds) throws Exception {
        requireAudio();
        GuiApp.startEditing();
        GuiApp.waitFor("the audio device", 15000, () -> EditorGlobals.editor.audioManager != null && EditorGlobals.editor.audioManager.isReady);
        GuiApp.newProject();
        SkeletonModel skeleton = GuiApp.skeleton();
        File dir = Files.createTempDirectory("rigflow-audio").toFile();
        folders.add(dir);
        wav(dir, seconds);

        GuiApp.click(GuiApp.label("Audio"));
        Actor pathField = GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.audioFilesPanel, "pathField"));
        GuiApp.replaceText(pathField, dir.getAbsolutePath());
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.expand("Audio");
        GuiApp.waitFor("the WAV file in the tree", 10000, () -> GuiApp.label("tone.wav") != null);
        GuiApp.click(GuiApp.label("tone.wav"));
        GuiApp.clickButton("New Event");
        GuiApp.waitFor("the audio event", 10000, () -> skeleton.events.size == 1);
        EventModel event = GuiApp.ui(() -> (EventModel)skeleton.events.first());
        assertTrue("event plays the file: " + GuiApp.ui(() -> event.audioPath), GuiApp.ui(() -> event.audioPath).endsWith("tone.wav"));

        // Key the event at frame 0 in animate mode (the key button on its tree row).
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor("animate mode", 5000, () -> EditorGlobals.editor.animateMode);
        GuiApp.click(GuiApp.ui(() -> event.getItemTreeNode(false).keyButton));
        AudioManager audio = GuiApp.ui(() -> EditorGlobals.editor.audioManager);
        GuiApp.waitFor("the decoded audio", 20000, () -> {
            for (Object b : audio.audioBuffers.values()) if (b instanceof PcmAudioBuffer) return true;
            return false;
        });
        return GuiApp.ui(() -> {
            for (Object b : audio.audioBuffers.values()) if (b instanceof PcmAudioBuffer) return (PcmAudioBuffer)b;
            return null;
        });
    }

    private static void backToSetupMode() {
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor("setup mode", 5000, () -> !EditorGlobals.editor.animateMode);
    }

    @Test(timeout = 300000)
    public void a_eventWithAudioDecodesAndPlays() throws Exception {
        requireAudio();
        Cleanup.run(AudioGuiTest::eventWithAudioDecodesAndPlays, AudioGuiTest::leaveAudioTest);
    }

    private static void eventWithAudioDecodesAndPlays() throws Exception {
        PcmAudioBuffer buffer = eventKeyedAtFrameZero(1);
        assertEquals("one second of samples", 44100L, (long)GuiApp.ui(() -> buffer.leftData.limit() / 2));

        AudioManager audio = GuiApp.ui(() -> EditorGlobals.editor.audioManager);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton));
        GuiApp.waitFor("the event's sound to play", 10000, () -> audio.isPlaying || audio.audioSources.size > 0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton));
        GuiApp.waitFor("playback to stop", 5000, () -> !EditorGlobals.editor.isPlayingAnimation());
        backToSetupMode();
    }

    /** True for the first waveform color (0x68ff36, green) and blends of it over the dark panel. */
    private static boolean waveformGreen(int rgb) {
        int r = rgb >> 16 & 0xff, g = rgb >> 8 & 0xff, b = rgb & 0xff;
        return g > 80 && g > r + 50 && g > b + 50;
    }

    @Test(timeout = 300000)
    public void b_waveformIsDrawnInTheAudioView() throws Exception {
        requireAudio();
        Cleanup.run(AudioGuiTest::waveformIsDrawnInTheAudioView, AudioGuiTest::leaveAudioTest);
    }

    private static void waveformIsDrawnInTheAudioView() throws Exception {
        // Half a second, so the clip fits the view's timeline at its default zoom.
        PcmAudioBuffer buffer = eventKeyedAtFrameZero(0.5f);
        float seconds = GuiApp.ui(buffer::getDuration);
        assertTrue("0.5 s of audio: " + seconds, Math.abs(seconds - 0.5f) < 0.01f);

        // Open the Audio view (animate mode) from the title bar's view menu.
        GuiApp.choose(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), "Audio");
        AudioPanel panel = GuiApp.ui(() -> EditorGlobals.ui.audioPanel);
        openView = panel;
        Actor waveforms = GuiApp.ui(() -> GuiApp.getField(panel, "waveformContainer"));
        GuiApp.waitFor("the Audio view", 5000, () -> waveforms.getStage() != null);
        // It opens in the narrow inspector column: drag that column's edge left to give the timeline room.
        narrowAgain = GuiApp.widenPane(panel, 600);
        GuiApp.waitFor("room for the waveforms (" + GuiApp.ui(() -> waveforms.getWidth() + "x" + waveforms.getHeight()) + ")", 5000, () -> waveforms.getStage() != null && waveforms.getWidth() > 100 && waveforms.getHeight() > 10);
        // The view lists the audio keys it draws.
        GuiApp.waitFor("the audio key in the view", 5000, () -> panel.keyList.getItems().size == 1);

        // The waveform covers frames 0 to 15 (0.5 s at 30 fps) of the view's timeline, and only those.
        float fps = GuiApp.ui(() -> EditorGlobals.editor.project.fps);
        float startX = GuiApp.ui(() -> panel.dopesheetTimeline.frameToX(0));
        float endX = GuiApp.ui(() -> panel.dopesheetTimeline.frameToX(fps * seconds));
        float height = GuiApp.ui(waveforms::getHeight), width = GuiApp.ui(waveforms::getWidth);
        assertTrue("the clip fits in the view: " + startX + ".." + endX + " of " + width, startX >= 0 && endX < width - 5);
        GuiApp.Pixels pixels = GuiApp.renderStage();
        Vector2 origin = GuiApp.pixelOf(waveforms, 0, 0), corner = GuiApp.pixelOf(waveforms, width, height);
        int minX = Integer.MAX_VALUE, maxX = -1, green = 0;
        for (int y = Math.round(origin.y) + 1; y < Math.round(corner.y) - 1; y++)
            for (int x = Math.round(origin.x); x < Math.round(corner.x); x++)
                if (waveformGreen(pixels.rgb(x, y))) {
                    green++;
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
        float clipStart = origin.x + startX, clipEnd = origin.x + endX;
        assertTrue("waveform pixels: " + green, green > 100);
        assertTrue("waveform starts at frame 0 (" + minX + " vs " + clipStart + ")", Math.abs(minX - clipStart) <= 3);
        assertTrue("waveform ends with the clip (" + maxX + " vs " + clipEnd + ")", Math.abs(maxX - clipEnd) <= 3);
        Runnable narrow = narrowAgain;
        narrowAgain = null;
        narrow.run(); // the wide Audio view covers part of the main toolbar
        GuiApp.waitFor("the column narrow again", 5000, () -> waveforms.getWidth() < 100);
        GuiApp.closeView(panel);
        openView = null;
        GuiApp.showView("Tree"); // the Audio view took the Tree's place in the animate layout
        backToSetupMode();
    }
}
