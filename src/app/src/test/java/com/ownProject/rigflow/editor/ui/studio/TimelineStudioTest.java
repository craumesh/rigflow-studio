package com.ownProject.rigflow.editor.ui.studio;

import com.ownProject.rigflow.editor.graph.EasingPreset;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.ui.command.CommandRegistry;
import com.ownProject.rigflow.editor.ui.command.StudioCommand;
import com.ownProject.rigflow.test.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless verification for Timeline Studio: {@link EasingPreset} Bezier curve solver,
 * {@link StudioEvent.KeySelectionChanged} pub/sub, Command Palette easing queries,
 * bottom Timeline studio docking contracts, and Inspector Motion & Easing registration.
 */
public class TimelineStudioTest {

    @Test(timeout = 120000)
    public void easingPresetMathEvaluatesLinearSteppedAndCubicBezierAccurately() {
        assertEquals("linear(0)", 0.0f, EasingPreset.LINEAR.evaluate(0.0f));
        assertTrue("linear(0.5) near 0.5", Math.abs(EasingPreset.LINEAR.evaluate(0.5f) - 0.5f) < 0.001f);
        assertEquals("linear(1)", 1.0f, EasingPreset.LINEAR.evaluate(1.0f));

        assertEquals("stepped(0.5) holds 0", 0.0f, EasingPreset.STEPPED.evaluate(0.5f));
        assertEquals("stepped(1.0) reaches 1", 1.0f, EasingPreset.STEPPED.evaluate(1.0f));

        float easeOutMid = EasingPreset.EASE_OUT.evaluate(0.5f);
        assertTrue("easeOut(0.5) is front-loaded > 0.7 (" + easeOutMid + ")", easeOutMid > 0.7f);

        float easeInOutMid = EasingPreset.EASE_IN_OUT.evaluate(0.5f);
        assertTrue("easeInOut(0.5) is symmetric near 0.5 (" + easeInOutMid + ")", Math.abs(easeInOutMid - 0.5f) < 0.02f);

        float snappyMid = EasingPreset.SNAPPY.evaluate(0.6f);
        assertTrue("snappy overshoots > 1.0 (" + snappyMid + ")", snappyMid > 1.0f);

        assertSame("matchKey finds LINEAR", EasingPreset.LINEAR, EasingPreset.matchKey(CurveType.linear, 0, 0, 1, 1));
        assertSame("matchKey finds STEPPED", EasingPreset.STEPPED, EasingPreset.matchKey(CurveType.stepped, 0, 0, 1, 1));
        assertSame("matchKey finds EASE_OUT", EasingPreset.EASE_OUT, EasingPreset.matchKey(CurveType.curve, 0.0f, 0.0f, 0.25f, 1.0f));
        assertNull("matchKey returns null for custom curve handles", EasingPreset.matchKey(CurveType.curve, 0.1f, 0.4f, 0.9f, 0.2f));
    }

    @Test(timeout = 120000)
    public void studioEventBusDeliversKeySelectionChangedEvents() {
        try {
            StudioEventBus.clear();
            AtomicInteger deliveries = new AtomicInteger();
            AtomicReference<StudioEvent.KeySelectionChanged> last = new AtomicReference<>();

            StudioEventBus.Subscription sub = StudioEventBus.subscribe(
                    StudioEvent.KeySelectionChanged.class,
                    ev -> {
                        deliveries.incrementAndGet();
                        last.set(ev);
                    });

            StudioEventBus.publish(new StudioEvent.KeySelectionChanged(2, CurveType.curve, 0.0f, 0.0f, 0.25f, 1.0f));
            assertEquals("event received once", 1, deliveries.get());
            assertNotNull("event payload captured", last.get());
            assertEquals("keyCount preserved", 2, last.get().keyCount());
            assertSame("curveType preserved", CurveType.curve, last.get().curveType());
            sub.close();
        } finally {
            StudioEventBus.clear();
        }
    }

    @Test(timeout = 120000)
    public void fuzzyMatcherFindsEasingAndTimelineCommands() {
        List<StudioCommand> cmds = new ArrayList<>();
        cmds.add(new StudioCommand("timeline.keys", StudioCommand.CAT_ANIMATION, "Timeline: Keys (Dopesheet)", "Bottom Timeline Studio", "", "dopesheet keyframes", () -> {}));
        cmds.add(new StudioCommand("timeline.curves", StudioCommand.CAT_ANIMATION, "Timeline: Curves (Graph)", "Bottom Timeline Studio", "", "graph curve editor", () -> {}));
        for (EasingPreset preset : EasingPreset.values()) {
            cmds.add(new StudioCommand("easing." + preset.name().toLowerCase(), StudioCommand.CAT_ANIMATION,
                    "Easing: " + preset.displayName, "Apply curve to selected keys", "", "curve easing", () -> {}));
        }

        List<StudioCommand> curvesRes = CommandRegistry.search(cmds, "curves", 5);
        assertEquals("curves search hits Timeline: Curves", "timeline.curves", curvesRes.get(0).id());

        List<StudioCommand> snappyRes = CommandRegistry.search(cmds, "snappy", 5);
        assertEquals("snappy search hits Easing: Snappy", "easing.snappy", snappyRes.get(0).id());
    }

    @Test(timeout = 120000)
    public void unifiedTimelineAndEasingContractsHold() throws Exception {
        File vmFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/pane/EditorViewManager.java");
        assertNotNull("EditorViewManager.java present", vmFile);
        String vmSrc = Files.readString(vmFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("EditorViewManager docks Graph into bottomTimeline (Dopesheet pane)",
                vmSrc.contains("findPaneWithTab(EditorView.dopesheet.itemName)"));

        File dopesheetPanelFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/dopesheet/DopesheetPanel.java");
        assertNotNull("DopesheetPanel.java present", dopesheetPanelFile);
        String dpSrc = Files.readString(dopesheetPanelFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("DopesheetPanel embeds TimelineModeSwitch", dpSrc.contains("TimelineModeSwitch.create(false)"));
        assertTrue("DopesheetPanel retains graphButton field", dpSrc.contains("private ImageTextButton graphButton;"));

        File graphPanelFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/graph/GraphControlsPanel.java");
        assertNotNull("GraphControlsPanel.java present", graphPanelFile);
        String gpSrc = Files.readString(graphPanelFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("GraphControlsPanel embeds TimelineModeSwitch", gpSrc.contains("TimelineModeSwitch.create(true)"));
        assertTrue("GraphControlsPanel provides applyEasingPreset", gpSrc.contains("applyEasingPreset("));

        File uiFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/EditorUi.java");
        assertNotNull("EditorUi.java present", uiFile);
        String uiSrc = Files.readString(uiFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("EditorUi registers rigflow.motion.easing inspector section", uiSrc.contains("\"rigflow.motion.easing\""));

        File hotkeysFile = findRepoFile("src/app/src/main/resources/input/hotkeys.txt");
        assertNotNull("hotkeys.txt present", hotkeysFile);
        String hotkeys = Files.readString(hotkeysFile.toPath(), StandardCharsets.UTF_8);
        assertFalse("hotkeys.txt untouched", hotkeys.contains("TimelineModeSwitch"));
    }

    private static File findRepoFile(String relativePath) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 6 && dir != null; i++) {
            File candidate = new File(dir, relativePath);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        return null;
    }
}
