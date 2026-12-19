package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Bone creation with the Create tool, undo/redo with Ctrl (backend key state), and the tree's text search filter:
 * filtering edits node child arrays directly, which crashed libGDX 1.14's position-based tree actor removal.
 */
public class TreeEditingGuiTest {
    private static SkeletonModel skeleton() {
        return GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.first());
    }

    private static int boneCount() {
        return GuiApp.ui(() -> skeleton().bones.size);
    }

    private static int treeRows() {
        return GuiApp.ui(() -> EditorGlobals.tree.selectionHistory.getChildren().size);
    }

    /** Selects the root bone in the tree and draws a child bone with the Create tool. */
    private static void createBone() {
        BoneModel root = GuiApp.ui(() -> (BoneModel)skeleton().bones.first());
        GuiApp.click(GuiApp.ui(() -> root.getItemTreeNode(false).getActor()));
        assertTrue("root selected", GuiApp.ui(() -> EditorGlobals.actions.selected.contains(root)));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.createButton));
        // Drag from the root bone's position in the viewport (world -> window coordinates, y down).
        Vector2 start = GuiApp.ui(() -> new Vector2(EditorGlobals.editor.worldToScreen(root.getWorldX(), root.getWorldY())));
        GuiApp.drag(start, new Vector2(start.x + 90, start.y - 70));
    }

    @Test(timeout = 180000)
    public void createUndoRedo() {
        GuiApp.startEditing();
        GuiApp.newProject(); // its own project: one root bone, Setup mode, no earlier test's skeletons or tool
        int before = boneCount();
        createBone();
        assertEquals("bone created", before + 1, boneCount());
        assertSame("child of the selected root", GuiApp.ui(() -> skeleton().bones.first()),
                GuiApp.ui(() -> ((BoneModel)skeleton().bones.peek()).parent));
        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        assertEquals("undone with Ctrl+Z", before, boneCount());
        GuiApp.key(GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL);
        assertEquals("redone with Ctrl+Y", before + 1, boneCount());
    }

    @Test(timeout = 180000)
    public void textSearchFilterFiltersAndRestoresTheTree() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject(); // one root bone; a second one is made here
        createBone();
        TreePanel panel = GuiApp.ui(() -> EditorGlobals.tree);
        String searchBefore = GuiApp.ui(() -> panel.searchField.getText());
        boolean textSearchBefore = GuiApp.ui(() -> panel.treeFilterPanel.textSearchFiltersCheckBox.isChecked());
        boolean filterBefore = GuiApp.ui(() -> panel.treeFilterPanel.filterButton.isChecked());
        // The click into the search field takes the keyboard focus; left there, the next test's hotkeys (F12) go to the field.
        com.badlogic.gdx.scenes.scene2d.Actor focusBefore = GuiApp.ui(() -> panel.getStage().getKeyboardFocus());
        Cleanup.run(() -> textSearchFilterBody(panel), () -> GuiApp.ui(() -> {
            panel.getStage().setKeyboardFocus(focusBefore);
            panel.searchField.setText(searchBefore);
            panel.treeFilterPanel.textSearchFiltersCheckBox.setChecked(textSearchBefore);
            panel.treeFilterPanel.filterButton.setChecked(filterBefore);
            return null;
        }), GuiApp::settle);
    }

    private static void textSearchFilterBody(TreePanel panel) {
        GuiApp.ui(() -> {
            panel.treeFilterPanel.filterButton.setChecked(true);
            panel.treeFilterPanel.textSearchFiltersCheckBox.setChecked(true);
            return null;
        });
        GuiApp.settle();
        assertTrue("text search filter active", GuiApp.ui(() -> panel.treeFilterPanel.isTextSearchFilterActive()));
        int all = treeRows();
        GuiApp.click(GuiApp.ui(() -> panel.searchField));
        GuiApp.type("r");
        GuiApp.type("o"); // second character: nodes removed by the first pass are restored and filtered again
        int filtered = treeRows();
        assertTrue("filtered tree is smaller (" + filtered + " of " + all + ")", filtered > 0 && filtered < all);
        GuiApp.type("zq");
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        assertEquals("search cleared", "", GuiApp.ui(() -> panel.searchField.getText()));
        assertEquals("all rows back", all, treeRows());
    }
}
