package com.ownProject.rigflow.editor.graph;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DopesheetKeyCanvas;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The Graph view: a rotation keyed at frames 0 (0 degrees) and 30 (90 degrees), the first key selected in the
 * dopesheet, then the Graph view's curve buttons. Stepped holds 0 until frame 30, Linear gives 45 at frame 15, the
 * graph is drawn differently for each, and undo restores the curve.
 */
public class GraphGuiTest {
    private static void setFrame(int frame) {
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.dopesheet, "currentFrameField")), String.valueOf(frame));
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("frame " + frame, 5000, () -> (int)EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame == frame);
    }

    private static void setAnimateMode(boolean animate) {
        if (GuiApp.ui(() -> EditorGlobals.editor.animateMode) != animate) GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor(animate ? "animate mode" : "setup mode", 5000, () -> EditorGlobals.editor.animateMode == animate);
        GuiApp.settle();
    }

    /** The graph canvas as drawn on screen: its pixels in a row-major array. */
    private static int[] graphPixels(Actor canvas) {
        GuiApp.settle();
        GuiApp.Pixels pixels = GuiApp.renderStage();
        float w = GuiApp.ui(canvas::getWidth), h = GuiApp.ui(canvas::getHeight);
        Vector2 a = GuiApp.pixelOf(canvas, 0, 0), b = GuiApp.pixelOf(canvas, w, h);
        int x0 = Math.round(a.x), y0 = Math.round(a.y), x1 = Math.round(b.x), y1 = Math.round(b.y);
        int[] out = new int[Math.max(0, (x1 - x0) * (y1 - y0))];
        int i = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) out[i++] = pixels.rgb(x, y);
        return out;
    }

    private static int differing(int[] a, int[] b) {
        int n = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) if (a[i] != b[i]) n++;
        return n;
    }

    @Test(timeout = 300000)
    public void curveButtonsChangeTheInterpolation() throws Exception {
        GuiApp.startEditing();
        Actor[] opened = new Actor[1]; // the Graph view once it is open, so a failure closes it
        Cleanup.run(() -> curveButtonsBody(opened), () -> {
            if (opened[0] != null) GuiApp.closeView(opened[0]);
        }, () -> setAnimateMode(false));
    }

    private static void curveButtonsBody(Actor[] opened) {
        setAnimateMode(false);
        GuiApp.newProject();
        BoneModel root = GuiApp.ui(() -> (BoneModel)GuiApp.skeleton().bones.first());
        setAnimateMode(true);
        GuiApp.showView("Tree"); // the animate layout may show another view in the Tree's place
        GuiApp.click(GuiApp.ui(() -> root.getItemTreeNode(false).getActor()));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton)); // the rotation field belongs to the Rotate tool
        setFrame(0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateKeyButton));
        setFrame(30);
        GuiApp.replaceText(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateField), "90");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateKeyButton));
        setFrame(15);
        assertTrue("linear by default: 45 at frame 15 (" + GuiApp.ui(() -> {
            com.badlogic.gdx.math.Vector2 c = EditorGlobals.ui.mainToolbar.rotateField.localToStageCoordinates(new com.badlogic.gdx.math.Vector2(5, 5));
            com.badlogic.gdx.scenes.scene2d.Actor hit = EditorGlobals.stage.hit(c.x, c.y, true);
            return "rot=" + root.getActiveRotation() + " sel=" + EditorGlobals.editor.selectionMgr.selected + " tool="
                + EditorGlobals.editor.selectionMgr.selectionBox.getClass().getSimpleName() + " field=" + EditorGlobals.ui.mainToolbar.rotateField.getText()
                + " onStage=" + (EditorGlobals.ui.mainToolbar.rotateField.getStage() != null) + " hitAtField=" + (hit == null ? null : hit.getClass().getSimpleName())
                + " keys=" + GuiApp.skeleton().animations.size;
        }) + ")" + com.ownProject.rigflow.test.GuiApp.breadcrumbsForTests(), Math.abs(GuiApp.ui(root::getActiveRotation) - 45) < 0.5f);

        // Click the rotation key at frame 0 in the dopesheet (where the canvas last drew it).
        DopesheetKeyCanvas canvas = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.keyCanvas);
        GuiApp.settle();
        AnimationKey first = GuiApp.ui(() -> {
            for (Object o : (com.badlogic.gdx.utils.Array<?>)GuiApp.getField(canvas, "visibleKeys")) {
                AnimationKey k = (AnimationKey)o;
                if (k.time == 0 && k.timeline != null && k.timeline.keys.size == 2 && k.timeline.keys.first() == k) return k;
            }
            return null;
        });
        assertNotNull("the frame 0 key in the dopesheet", first);
        float rowHeight = GuiApp.ui(() -> EditorGlobals.advancedPrefs.dopesheetItemHeight);
        GuiApp.click(GuiApp.screen(canvas, GuiApp.ui(() -> first.canvasX), GuiApp.ui(() -> first.canvasY) + rowHeight / 2));
        GuiApp.waitFor("the key selected", 5000, () -> canvas.selectedKeys.contains(first));
        float clickedFrame = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame);
        // Clicking in the dopesheet also moves the playhead to the click; go back to frame 15 (the key stays selected).
        setFrame(15);
        assertTrue("key still selected (playhead had moved to " + clickedFrame + ")", GuiApp.ui(() -> canvas.selectedKeys.contains(first)));

        // Open the Graph view; the curve buttons act on the selected key.
        GuiApp.choose(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), "Graph");
        GraphControlsPanel graph = GuiApp.ui(() -> EditorGlobals.ui.graphControlsPanel);
        opened[0] = graph;
        GuiApp.waitFor("the Graph view", 5000, () -> graph.getStage() != null && graph.graphCanvas.getWidth() > 20 && graph.graphCanvas.getHeight() > 20);
        GuiApp.waitFor("the key in the graph", 5000, () -> graph.graphCanvas.selectedKeys.contains(first, true));
        assertTrue("Linear shown", GuiApp.ui(() -> graph.curveLinearButton.isChecked()));
        int[] linearGraph = graphPixels(graph.graphCanvas);

        GuiApp.click(GuiApp.ui(() -> graph.curveSteppedButton));
        GuiApp.waitFor("a stepped curve", 5000, () -> first.curveType == CurveType.stepped);
        GuiApp.settle();
        float stepped = GuiApp.ui(root::getActiveRotation);
        assertTrue("stepped: still 0 at frame 15 (" + stepped + ")", Math.abs(stepped) < 0.5f);
        int[] steppedGraph = graphPixels(graph.graphCanvas);
        assertTrue("the graph shows the stepped curve: " + differing(linearGraph, steppedGraph) + " pixels changed",
                differing(linearGraph, steppedGraph) > 50);

        GuiApp.click(GuiApp.ui(() -> graph.curveLinearButton));
        GuiApp.waitFor("a linear curve again", 5000, () -> first.curveType == CurveType.linear);
        GuiApp.settle();
        float linear = GuiApp.ui(root::getActiveRotation);
        assertTrue("linear: 45 at frame 15 (" + linear + ") " + GuiApp.ui(() -> "key=" + first.curveType
                + " playbackStepped=" + EditorGlobals.ui.playbackPanel.steppedButton.isChecked()
                + " runtime=" + ((com.ownProject.rigflow.editor.runtime.animation.CurveTimeline)first.timeline.runtimeTimeline).getCurveType(0)), Math.abs(linear - 45) < 0.5f);
        assertEquals("the same graph as before", 0L, (long)differing(linearGraph, graphPixels(graph.graphCanvas)));

        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("undo back to stepped", 5000, () -> first.curveType == CurveType.stepped);
        GuiApp.closeView(graph);
        opened[0] = null;
        setAnimateMode(false);
    }
}
