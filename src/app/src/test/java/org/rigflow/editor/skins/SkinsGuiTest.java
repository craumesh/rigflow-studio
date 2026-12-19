package org.rigflow.editor.skins;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.ui.widget.IconSelectBox;
import org.rigflow.test.GuiApp;
import org.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static org.rigflow.test.Assert.*;

/** Skins: New... > Skin with its name dialog, the skin in the tree, undo and redo. */
public class SkinsGuiTest {
    @Test(timeout = 300000)
    public void createSkinUndoRedo() {
        GuiApp.startEditing();
        GuiApp.newProject();
        SkeletonModel skeleton = GuiApp.skeleton();
        GuiApp.click(GuiApp.label("Skins"));
        IconSelectBox newMenu = GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.skinsPanel, "skinSelectBox"));
        GuiApp.choose(newMenu, "Skin");
        GuiApp.waitFor("the skin name dialog", 5000, () -> EditorGlobals.ui.getTopDialog() != null);
        GuiApp.key(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL);
        GuiApp.typeFast("outfit");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the new skin", 5000, () -> skeleton.skins.size == 1 && EditorGlobals.ui.getTopDialog() == null);
        SkinModel skin = GuiApp.ui(() -> (SkinModel)skeleton.skins.first());
        assertEquals("skin name", "outfit", GuiApp.ui(() -> skin.name));
        GuiApp.settle();
        assertNotNull("skin row in the tree", GuiApp.label("outfit"));

        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("undo to remove the skin", 5000, () -> skeleton.skins.size == 0);
        GuiApp.key(GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("redo to restore the skin", 5000, () -> skeleton.skins.size == 1);
        GuiApp.settle();
        assertNotNull("skin row back in the tree", GuiApp.label("outfit"));
    }
}
