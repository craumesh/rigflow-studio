package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/** Stage coordinates and window resizing with a real GL viewport. */
public class EditorStageGuiTest {
    @Test(timeout = 180000)
    public void screenToStageKeepsTheOldOnePixelOffset() {
        GuiApp.startEditing();
        // The editor's older libGDX unprojected y one pixel lower; app code compensates with (height - 1) - y.
        float[] r = GuiApp.ui(() -> {
            float h = EditorGlobals.stage.getHeight();
            Vector2 top = EditorGlobals.stage.screenToStageCoordinates(new Vector2(10, 0));
            Vector2 bottom = EditorGlobals.stage.screenToStageCoordinates(new Vector2(10, Gdx.graphics.getHeight() - 1));
            return new float[]{h, top.y, bottom.y};
        });
        assertEquals("top row", (long)(r[0] - 1), (long)r[1]);
        assertEquals("bottom row", 0L, (long)r[2]);
    }

    @Test(timeout = 180000)
    public void maximizeResizesTheStageAndLayout() {
        GuiApp.startEditing();
        int[] before = GuiApp.ui(() -> new int[]{Gdx.graphics.getWidth(), Gdx.graphics.getHeight()});
        GuiApp.ui(() -> {
            Editor.window.toggleMaximize();
            return null;
        });
        try {
            GuiApp.waitFor("the window to resize", 10000, () -> Gdx.graphics.getWidth() != before[0] || Gdx.graphics.getHeight() != before[1]);
            GuiApp.settle();
            GuiApp.ui(() -> {
                float w = EditorGlobals.stage.getWidth(), h = EditorGlobals.stage.getHeight();
                assertEquals("stage width follows the framebuffer", (long)Gdx.graphics.getWidth(), (long)w);
                for (Actor a : EditorGlobals.stage.getRoot().getChildren()) {
                    if (a instanceof com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup && Boolean.TRUE.equals(GuiApp.getField(a, "fillParent"))) {
                        assertEquals(a.getClass().getSimpleName() + " width", (long)w, (long)a.getWidth());
                        assertEquals(a.getClass().getSimpleName() + " height", (long)h, (long)a.getHeight());
                    }
                }
                return null;
            });
        } finally {
            GuiApp.ui(() -> {
                Editor.window.toggleMaximize();
                return null;
            });
            GuiApp.waitFor("the window to restore", 10000, () -> Gdx.graphics.getWidth() == before[0] && Gdx.graphics.getHeight() == before[1]);
            GuiApp.settle();
        }
    }
}
