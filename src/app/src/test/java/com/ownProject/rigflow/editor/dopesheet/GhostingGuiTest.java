package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Ghosting (onion skin): a 60-wide white image on the root, keyed moving from x = -60 (frame 0) to x = 60 (frame 30),
 * near the middle of the viewport. At frame 30 with "Before" frames on (default: a copy every 3 frames), a red-tinted
 * copy of the image from frame 27 (x = 48) shows where only empty viewport was before; turning it off removes it.
 */
public class GhostingGuiTest {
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

    /** Rendered color at a world point of the viewport (0xRRGGBB). */
    private static int colorAt(float worldX, float worldY) {
        // Mouse to an empty part of the viewport (no tooltip, no hover highlight), and make sure no UI covers the point.
        Vector2 away = GuiApp.ui(() -> GuiApp.world(-60, -120));
        GuiApp.moveTo(away.x, away.y);
        GuiApp.settle();
        GuiApp.settle();
        String hit = GuiApp.ui(() -> {
            Vector2 stagePoint = EditorGlobals.stage.screenToStageCoordinates(GuiApp.world(worldX, worldY));
            com.badlogic.gdx.scenes.scene2d.Actor a = EditorGlobals.stage.hit(stagePoint.x, stagePoint.y, true);
            if (a == null) return "nothing";
            StringBuilder chain = new StringBuilder(a.getClass().getName());
            if (a instanceof com.badlogic.gdx.scenes.scene2d.ui.Label) chain.append(" \"").append(((com.badlogic.gdx.scenes.scene2d.ui.Label)a).getText()).append('"');
            for (com.badlogic.gdx.scenes.scene2d.Actor p = a.getParent(); p != null; p = p.getParent()) chain.append(" < ").append(p.getClass().getSimpleName());
            return chain.toString();
        });
        assertFalse("the viewport is not covered at (" + worldX + ", " + worldY + "): " + hit,
                hit.contains("EditorPane") || hit.contains("Dialog") || hit.contains("Window")); // the bare layout root is the viewport
        GuiApp.Pixels pixels = GuiApp.renderStage();
        Vector2 pixel = GuiApp.ui(() -> EditorGlobals.stage.getViewport().project(
                EditorGlobals.stage.screenToStageCoordinates(GuiApp.world(worldX, worldY))));
        return pixels.rgb(Math.round(pixel.x), Math.round(pixel.y));
    }

    private static boolean reddish(int rgb) {
        int r = rgb >> 16 & 0xff, g = rgb >> 8 & 0xff, b = rgb & 0xff;
        return r > g + 20 && r > b + 20; // a red tint; how strong depends on how many copies overlap there
    }

    private static String hex(int rgb) {
        return String.format("%06x", rgb);
    }

    @Test(timeout = 300000)
    public void framesBeforeShowTintedCopies() throws Exception {
        GuiApp.startEditing();
        boolean framesBeforeAtStart = GuiApp.ui(() -> EditorGlobals.prefs.ghosting.showFramesBefore);
        Button[] opened = new Button[1]; // the Ghosting view's checkbox once the view is open, so a failure closes the view
        Cleanup.run(() -> framesBeforeBody(opened), () -> {
            if (opened[0] != null) GuiApp.closeView(opened[0]);
        }, () -> GuiApp.ui(() -> {
            EditorGlobals.prefs.ghosting.showFramesBefore = framesBeforeAtStart;
            return null;
        }), () -> setAnimateMode(false), GuiApp::newProject, GuiApp::deleteImageFolders);
    }

    private static void framesBeforeBody(Button[] opened) throws Exception {
        setAnimateMode(false);
        GuiApp.newProject();
        BoneModel root = GuiApp.ui(() -> (BoneModel)GuiApp.skeleton().bones.first());
        GuiApp.selectInTree(root);
        GuiApp.imageInViewport("ghost", 60, 60, Color.WHITE, 0, 100);

        // Key the root's translation: x -60 at frame 0, x 60 at frame 30.
        setAnimateMode(true);
        GuiApp.showView("Tree"); // the animate layout may show another view in the Tree's place
        GuiApp.click(GuiApp.ui(() -> root.getItemTreeNode(false).getActor()));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateButton));
        setFrame(0);
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.mainToolbar, "translateXField")), "-60");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the root at x -60", 5000, () -> Math.abs(root.getWorldX() + 60) < 0.5f);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateKeyButton));
        setFrame(30);
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.mainToolbar, "translateXField")), "60");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the root at x 60", 5000, () -> Math.abs(root.getWorldX() - 60) < 0.5f);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateKeyButton));
        setFrame(15);
        assertTrue("halfway at frame 15", Math.abs(GuiApp.ui(root::getWorldX)) < 0.5f);
        setFrame(30);

        GuiApp.choose(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), "Ghosting");
        Button before = GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.dopesheetHeaderBar, "beforeCheckBox"));
        opened[0] = before;
        GuiApp.waitFor("the Ghosting view", 5000, () -> before.getStage() != null);
        boolean wasOn = GuiApp.ui(() -> EditorGlobals.prefs.ghosting.showFramesBefore);
        if (wasOn) GuiApp.click(before);
        // Zoom to fit, so the whole scene is in the (now smaller) viewport.
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.viewportZoomPanel.zoomFitButton));
        GuiApp.settle();
        GuiApp.settle();
        // The Ghosting view takes room from the viewport, so look only after it is open. Left of the image at frame 30
        // (it covers x 30..90) but inside the copy from frame 27 (x 18..78); and a point only the image covers.
        float probeX = 24, probeY = 100, imageX = 85;
        int without = colorAt(probeX, probeY);
        int image = colorAt(imageX, probeY);
        assertFalse("nothing there without ghosting: " + hex(without) + " (the image itself: " + hex(image) + ")", reddish(without));
        GuiApp.click(before);
        GuiApp.waitFor("frames before on", 5000, () -> EditorGlobals.prefs.ghosting.showFramesBefore);
        int with = colorAt(probeX, probeY);
        assertTrue("a red-tinted earlier copy: " + hex(with) + " (before: " + hex(without) + ", image " + hex(image) + ")", reddish(with));
        int current = colorAt(imageX, probeY);
        assertFalse("the current image stays white: " + hex(current), reddish(current));

        GuiApp.click(before);
        GuiApp.waitFor("frames before off", 5000, () -> !EditorGlobals.prefs.ghosting.showFramesBefore);
        int off = colorAt(probeX, probeY);
        assertEquals("gone again", hex(without), hex(off));
        GuiApp.closeView(before); // a docked Ghosting view covers part of the main toolbar
        opened[0] = null;
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
        setAnimateMode(false);
    }
}
