package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import java.util.concurrent.Callable;

import static com.ownProject.rigflow.test.Assert.*;

/** Clicking a tool button selects the tool (libGDX 1.14's ButtonGroup refused it; EditorButtonGroup restores it). */
public class ToolButtonsGuiTest {
    private static void select(Callable<ImageTextButton> button, Callable<SelectionBox> tool, String name) {
        ImageTextButton b = GuiApp.ui(button);
        GuiApp.click(b);
        assertTrue(name + " button checked", GuiApp.ui(b::isChecked));
        SelectionBox expected = GuiApp.ui(tool);
        assertSame(name + " tool active", expected, GuiApp.ui(() -> EditorGlobals.actions.selectionBox));
    }

    /**
     * The toolbar's own buttons change their style in isChecked(), which libGDX also calls from the button
     * constructor, while the style is still the skin's shared one: that call must leave it alone.
     */
    @Test(timeout = 180000)
    public void toolbarButtonsLeaveSharedSkinStylesAlone() {
        GuiApp.startEditing();
        ImageTextButton.ImageTextButtonStyle def = GuiApp.ui(() -> EditorGlobals.skin.get("default", ImageTextButton.ImageTextButtonStyle.class));
        ImageTextButton.ImageTextButtonStyle toggle = GuiApp.ui(() -> EditorGlobals.skin.get("toggle", ImageTextButton.ImageTextButtonStyle.class));
        assertNull("shared default style has no checked drawable (skin.json)", GuiApp.ui(() -> def.checked));
        assertSame("shared toggle style keeps its up drawable", GuiApp.ui(() -> EditorGlobals.skin.getDrawable("button-default-up")), GuiApp.ui(() -> toggle.up));
    }

    @Test(timeout = 180000)
    public void clickingToolButtonsSwitchesTools() {
        GuiApp.startEditing();
        // A button picks the tool for the selected item (EditorActionManager.getToolForTarget: Translate with a mesh selected
        // is the mesh's translate tool), and clicking the button of the active tool goes back to the previous tool
        // (MainToolbar's previousToolListener). An earlier test may leave an item selected or Translate active: this test
        // starts with nothing selected and the Rotate tool (the editor's first tool, EditorActionManager).
        GuiApp.ui(() -> {
            EditorGlobals.editor.selectionMgr.clearSelection();
            EditorGlobals.actions.setTool(EditorGlobals.actions.rotateTool);
            return null;
        });
        MainToolbar t = GuiApp.ui(() -> EditorGlobals.ui.mainToolbar);
        select(() -> t.translateButton, () -> EditorGlobals.actions.translateTool, "translate");
        select(() -> t.createButton, () -> EditorGlobals.actions.createTool, "create");
        select(() -> t.rotateButton, () -> EditorGlobals.actions.rotateTool, "rotate");
        assertFalse("create unchecked again", GuiApp.ui(t.createButton::isChecked));
    }
}
