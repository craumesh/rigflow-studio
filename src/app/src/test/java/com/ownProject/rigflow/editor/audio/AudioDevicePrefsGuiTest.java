package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioPanel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that at startup the editor opens the audio device named in prefs.audioDevice and then, in the next
 * line, sets prefs.audioDevice to the name of the opened device, which AudioManager has not set yet (the device is opened on the AudioOpen
 * thread): the setting of the user is replaced by null at every start, and the list of devices of the Audio view, filled in the same
 * place, is the one-entry list "Default audio device" because the device list is empty until the device is open.
 * <p>
 * Expected: the chosen device stays in settings, also when it cannot be opened and the default device
 * is opened instead): with prefs.audioDevice = "No Such Device (test)" and Editor.startAudio() called on the render thread
 * <ul>
 * <li>prefs.audioDevice is that name right after the call, and after the device is open;</li>
 * <li>after prefs.save() the name is in prefs.json;</li>
 * <li>once the device is open the list of the Audio view is "Default audio device" followed by the devices OpenAL names (the null driver has
 * at least one), and the selected entry is the device that was opened (the default device, since the named one does not exist).</li>
 * </ul>
 * Runs with OpenAL Soft's null output (./build.sh gui-test sets ALSOFT_DRIVERS=null). The device that was set before is set again at the end, and
 * the audio device is opened again for it. This starts the device with an AudioManager that exists already (the branch that moves the buffers
 * and sources over and closes the old device); the first start of the editor has no earlier AudioManager.
 */
public class AudioDevicePrefsGuiTest {
    private static final String MISSING_DEVICE = "No Such Device (test)";

    private static void assertAudioEnabled() {
        assertTrue("the GUI test runs with audio (ALSOFT_DRIVERS=null, see ./build.sh gui-test)", GuiApp.audioEnabled());
    }

    private static void waitForOpenDevice() {
        GuiApp.waitFor("the audio device to open", 15000, () -> EditorGlobals.editor.audioManager != null && EditorGlobals.editor.audioManager.isReady);
    }

    /** Waits up to the time for the condition; false (instead of a failure) when it did not hold, so that the checks after it can still be made. */
    private static boolean waitQuietly(String what, long millis, GuiApp.Condition condition) {
        try {
            GuiApp.waitFor(what, millis, condition);
            return true;
        } catch (AssertionError e) {
            if (e.getMessage() != null && e.getMessage().startsWith("timed out waiting for")) return false;
            throw e;
        }
    }

    /** Sets the device the user had before the test and opens it again; the setting is saved. */
    private static void restoreDevice(String original) {
        GuiApp.ui(() -> {
            EditorGlobals.prefs.audioDevice = original;
            EditorGlobals.editor.startAudio();
            return null;
        });
        waitForOpenDevice();
        GuiApp.ui(() -> {
            EditorGlobals.prefs.save();
            return null;
        });
    }

    private static List<String> deviceList() {
        return GuiApp.ui(() -> {
            Array<String> items = EditorGlobals.ui.audioPanel.deviceSelectBox.getItems();
            List<String> list = new ArrayList<>();
            for (String item : items) list.add(item);
            return list;
        });
    }

    /** The same condition for both tests: more than the "Default audio device" entry in the list of the Audio view. */
    private static boolean listHasDevices() {
        return deviceList().size() > 1;
    }

    private static String prefsJson() throws Exception {
        GuiApp.ui(() -> {
            EditorGlobals.prefs.save();
            return null;
        });
        return new String(Files.readAllBytes(EditorGlobals.getUserDataFile("prefs.json").toPath()), StandardCharsets.UTF_8);
    }

    @Test(timeout = 180000)
    public void a_deviceNameThatCannotBeOpenedStaysInThePrefsAndTheListIsFilled() throws Exception {
        assertAudioEnabled();
        GuiApp.startEditing();
        waitForOpenDevice();
        String original = GuiApp.ui(() -> EditorGlobals.prefs.audioDevice);
        List<String> problems = new ArrayList<>();
        Cleanup.run(() -> {
            String right = GuiApp.ui(() -> {
                EditorGlobals.prefs.audioDevice = MISSING_DEVICE;
                EditorGlobals.editor.startAudio();
                return EditorGlobals.prefs.audioDevice;
            });
            if (!MISSING_DEVICE.equals(right)) problems.add("prefs.audioDevice right after startAudio() is <" + right + ">, expected <" + MISSING_DEVICE + ">");

            waitForOpenDevice();
            boolean listFilled = waitQuietly("the device list of the Audio view to be filled after the device is open", 5000, () -> listHasDevices());
            String after = GuiApp.ui(() -> EditorGlobals.prefs.audioDevice);
            if (!MISSING_DEVICE.equals(after)) problems.add("prefs.audioDevice after the device is open is <" + after + ">, expected <" + MISSING_DEVICE + ">");

            String json = prefsJson();
            if (!json.contains(MISSING_DEVICE)) problems.add("prefs.json has no \"" + MISSING_DEVICE + "\" after prefs.save(): " + json.replaceAll("\\s+", " "));

            List<String> items = deviceList();
            String selected = GuiApp.ui(() -> EditorGlobals.ui.audioPanel.deviceSelectBox.getSelected());
            String openedDevice = GuiApp.ui(() -> EditorGlobals.editor.audioManager.deviceName);
            String defaultEntry = EditorGlobals.localize("Default audio device");
            String expectedSelected = openedDevice == null ? defaultEntry : openedDevice;
            if (items.isEmpty() || !defaultEntry.equals(items.get(0))) problems.add("the list of the Audio view does not start with <" + defaultEntry + ">: " + items);
            if (!listFilled || items.size() < 2) problems.add("the list of the Audio view has no device after the device is open (" + (listFilled ? "" : "not filled within 5 s: ") + items + ")");
            if (!expectedSelected.equals(selected)) problems.add("the selected entry of the Audio view is <" + selected + ">, expected the opened device <" + expectedSelected + "> (list " + items + ")");
        }, () -> restoreDevice(original));
        assertTrue("audio device setting " + MISSING_DEVICE + ": " + String.join("; ", problems), problems.isEmpty());
    }

    /** Looks at the list (the Audio view of the animate layout, the device box opened) in build/screenshots/audio-devices.png. */
    @Test(timeout = 180000)
    public void b_audioViewShowsTheDeviceList() throws Exception {
        assertAudioEnabled();
        GuiApp.startEditing();
        waitForOpenDevice();
        String original = GuiApp.ui(() -> EditorGlobals.prefs.audioDevice);
        boolean[] animate = new boolean[1]; // set once the test has switched to animate mode, so the cleanup switches back
        AudioPanel[] openView = new AudioPanel[1];
        Runnable[] narrow = new Runnable[1];
        Cleanup.run(() -> {
            GuiApp.ui(() -> {
                EditorGlobals.prefs.audioDevice = MISSING_DEVICE;
                EditorGlobals.editor.startAudio();
                return null;
            });
            waitForOpenDevice();
            boolean listFilled = waitQuietly("the device list of the Audio view to be filled after the device is open", 5000, () -> listHasDevices());

            GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
            animate[0] = true;
            GuiApp.waitFor("animate mode", 5000, () -> EditorGlobals.editor.animateMode);
            GuiApp.choose(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), "Audio");
            AudioPanel panel = GuiApp.ui(() -> EditorGlobals.ui.audioPanel);
            openView[0] = panel;
            GuiApp.waitFor("the Audio view", 5000, () -> panel.deviceSelectBox.getStage() != null);
            narrow[0] = GuiApp.widenPane(panel, 400);
            GuiApp.settle();
            GuiApp.ui(() -> {
                panel.deviceSelectBox.showList();
                return null;
            });
            GuiApp.settle();
            File shot = GuiApp.screenshot("audio-devices");
            System.out.println("AUDIO-DEVICES screenshot " + shot.getAbsolutePath() + ", list " + deviceList() + ", selected "
                    + GuiApp.ui(() -> panel.deviceSelectBox.getSelected()) + ", filled " + listFilled);
            GuiApp.ui(() -> {
                panel.deviceSelectBox.hideList();
                return null;
            });
            Runnable narrowAgain = narrow[0];
            narrow[0] = null;
            narrowAgain.run();
            openView[0] = null;
            GuiApp.closeView(panel);
            GuiApp.showView("Tree");
            assertTrue("the device list of the Audio view was filled: " + deviceList(), listFilled);
        }, () -> {
            if (GuiApp.ui(() -> openView[0] != null && openView[0].deviceSelectBox.getStage() != null)) {
                GuiApp.ui(() -> {
                    openView[0].deviceSelectBox.hideList();
                    return null;
                });
            }
        }, () -> {
            if (narrow[0] != null) narrow[0].run();
        }, () -> {
            if (openView[0] != null) GuiApp.closeView(openView[0]);
        }, () -> {
            if (animate[0]) {
                GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
                GuiApp.waitFor("setup mode", 5000, () -> !EditorGlobals.editor.animateMode);
            }
        }, () -> restoreDevice(original));
    }
}
