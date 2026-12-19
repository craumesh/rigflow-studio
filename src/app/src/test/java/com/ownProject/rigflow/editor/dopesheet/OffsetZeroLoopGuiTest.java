package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that, with the loop start and end on the same frame,
 * finishing an Offset drag in the dopesheet never returns (DopesheetKeyCanvas.wrapOffsetKeys looping forever on the editor's
 * render thread). Starting starting the drag keeps only the selected
 * keys inside the loop range (DopesheetKeyCanvas:296-306) and, when the start and the end are the same, the remaining keys all have
 * the same time, so Offset is switched off (:316-327) and wrapOffsetKeys is never reached. The code was not changed and this test
 * also passed before; it is a regression test that keeps that behaviour (the drag finishes, Offset is over) and not the test of a fixed defect.
 * <p>
 * The root has translate keys at frames 0, 10 and 20 (first and last the same, as Offset requires). The loop start and
 * end are both frame 10, Offset is on, the keys at 10 and 20 are selected, and the summary key at frame 10 is dragged
 * 3 frames to the right with the same mouse events a user's drag sends (GuiApp.drag, through the key canvas's own
 * listener). The drag runs on a helper thread that is given 20 s: if it does not finish, the render thread is hung and
 * the test fails with that thread's stack. (This hangs the render thread of this JVM, so run this class alone when the
 * result is red.) Expected: the drag finishes, Offset mode is over, and a key sits at frame 13 where it was dropped.
 */
public class OffsetZeroLoopGuiTest {
    private static void setFrame(int frame) {
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.dopesheet, "currentFrameField")), String.valueOf(frame));
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("frame " + frame, 5000, () -> (int)EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame == frame);
    }

    private static void keyTranslateX(int frame, String x) {
        setFrame(frame);
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.mainToolbar, "translateXField")), x);
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateKeyButton));
    }

    private static void setAnimateMode(boolean animate) {
        if (GuiApp.ui(() -> EditorGlobals.editor.animateMode) != animate) GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor(animate ? "animate mode" : "setup mode", 5000, () -> EditorGlobals.editor.animateMode == animate);
        GuiApp.settle();
    }

    /** The translate timeline of the root in the animation the dopesheet shows. */
    private static TimelineModel translateTimeline() {
        return GuiApp.ui(() -> {
            for (TimelineGroupModel group : EditorGlobals.ui.dopesheet.dopesheet.itemList.timelineGroups)
                for (TimelineModel timeline : group.timelines)
                    if (timeline.keys.size > 0 && timeline.timelineClass == com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline.class) return timeline;
            return null;
        });
    }

    private static List<Float> times(TimelineModel timeline) {
        return GuiApp.ui(() -> {
            List<Float> out = new ArrayList<>();
            for (AnimationKey key : timeline.keys) out.add(key.time);
            return out;
        });
    }

    @Test(timeout = 180000)
    public void offsetDragWithAZeroLengthLoopFinishes() throws Exception {
        GuiApp.startEditing();
        setAnimateMode(false);
        GuiApp.newProject();
        BoneModel root = GuiApp.ui(() -> (BoneModel)GuiApp.skeleton().bones.first());
        GuiApp.selectInTree(root);
        setAnimateMode(true);
        GuiApp.showView("Tree");
        GuiApp.click(GuiApp.ui(() -> root.getItemTreeNode(false).getActor()));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateButton));
        keyTranslateX(0, "10");
        keyTranslateX(10, "50");
        keyTranslateX(20, "10");
        setFrame(0);
        TimelineModel timeline = translateTimeline();
        assertNotNull("the root's translate timeline", timeline);
        assertEquals("keys before the drag", "[0.0, 10.0, 20.0]", times(timeline).toString());

        DopesheetKeyCanvas canvas = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.keyCanvas);
        boolean offsetWasOn = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.offsetButton.isChecked());
        float loopStartWas = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.loopStartFrame);
        float loopEndWas = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.loopEndFrame);
        Cleanup.run(() -> {
            GuiApp.ui(() -> {
                EditorGlobals.ui.dopesheet.loopStartFrame = 10;
                EditorGlobals.ui.dopesheet.loopEndFrame = 10;
                EditorGlobals.ui.dopesheet.updateTimelines();
                EditorGlobals.ui.dopesheet.updateFrameFields();
                return null;
            });
            if (!offsetWasOn) GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.offsetButton));
            assertTrue("Offset is on", GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.offsetButton.isChecked()));
            GuiApp.waitFor("the summary key at frame 10 on screen", 5000, () -> summaryKeyAt(canvas, 10) != null);
            // The keys at 10 and 20 are selected; the press on the summary key at 10 keeps that selection.
            GuiApp.ui(() -> {
                canvas.clearSelection();
                canvas.selectKey(timeline.keys.get(1));
                canvas.selectKey(timeline.keys.get(2));
                return null;
            });
            Vector2 from = GuiApp.ui(() -> {
                AnimationKey summary = summaryKeyAt(canvas, 10);
                return GuiApp.screen(canvas, summary.canvasX, summary.canvasY - canvas.getY() + EditorGlobals.advancedPrefs.dopesheetItemHeight / 2);
            });
            float frameWidth = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.frameWidth);
            Vector2 to = new Vector2(from.x + 3 * frameWidth, from.y);

            Throwable[] failure = new Throwable[1];
            Thread dragger = new Thread(() -> {
                try {
                    GuiApp.drag(from, to);
                } catch (Throwable t) {
                    failure[0] = t;
                }
            }, "loop-offset-drag");
            dragger.setDaemon(true);
            dragger.start();
            dragger.join(20000);
            if (dragger.isAlive()) {
                StringBuilder stack = new StringBuilder();
                for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                    if (!e.getKey().getName().startsWith("AWT-EventQueue") && !e.getKey().getName().equals("Rigflow")) continue; // the editor renames its render thread
                    for (int i = 0; i < Math.min(6, e.getValue().length); i++) stack.append("\n    at ").append(e.getValue()[i]);
                }
                fail("the Offset drag did not finish within 20 s (render thread hung); the render thread is at:" + stack);
            }
            if (failure[0] != null) throw new AssertionError("the drag failed: " + failure[0], failure[0]);
            GuiApp.checkErrors();
            assertFalse("Offset mode is over after the drop", GuiApp.ui(() -> canvas.isOffsetting));
            assertTrue("a key sits at frame 13 where it was dropped, keys: " + times(timeline), times(timeline).contains(13f));
        }, () -> GuiApp.ui(() -> {
            EditorGlobals.ui.dopesheet.loopStartFrame = loopStartWas;
            EditorGlobals.ui.dopesheet.loopEndFrame = loopEndWas;
            EditorGlobals.ui.dopesheet.updateTimelines();
            EditorGlobals.ui.dopesheet.updateFrameFields();
            return null;
        }), () -> {
            if (!offsetWasOn && GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.offsetButton.isChecked()))
                GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.offsetButton));
        }, () -> setAnimateMode(false));
    }

    private static AnimationKey summaryKeyAt(DopesheetKeyCanvas canvas, float time) {
        for (AnimationKey key : canvas.visibleKeys) if (key.isSummaryKey() && key.time == time) return key;
        return null;
    }
}
