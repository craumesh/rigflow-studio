package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that the skeleton attachment panel (class SkinPlaceholderPropertyPanel) builds its list as
 * "&lt;None&gt;" followed by the skeletons and then reverses it, so "&lt;None&gt;" is last, but the change listener treats index 0 as "none". Choosing
 * "&lt;None&gt;" throws a ClassCastException (a String cast to a skeleton), and choosing the skeleton at the top of the list stores null. The change is not
 * recorded for undo either.
 * <p>
 * The project (three skeletons imported through Import Data: alpha, beta, gamma, in this order) has a skeleton attachment "sk" in alpha's slot, attached
 * to beta. The panel shows it. Expected list: "&lt;None&gt;" first, then the other skeletons in the order the list shows them today (the project order
 * reversed: gamma, beta; alpha, the owner, is not offered). Choosing "&lt;None&gt;" stores null and throws nothing; choosing gamma stores gamma; one undo after
 * a choice gives beta back.
 */
public class SkeletonAttachmentListGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"skel_attach_list\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": {} } ]\n"
            + "}\n";

    private SkeletonModel alpha, beta, gamma;
    private SkeletonAttachmentModel attachment;
    private SelectBox<Object> selectBox;

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        alpha = GuiJsonImport.intoNewProject(JSON, "alpha");
        beta = GuiJsonImport.intoCurrentProject(JSON, "beta");
        gamma = GuiJsonImport.intoCurrentProject(JSON, "gamma");
        assertEquals("the project's skeletons", "alpha,beta,gamma", GuiApp.ui(() -> {
            StringBuilder names = new StringBuilder();
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) names.append(names.length() > 0 ? "," : "").append(skeleton.name);
            return names.toString();
        }));
        attachment = GuiApp.ui(() -> {
            SlotModel slot = alpha.slots.first();
            SkeletonAttachmentModel created = new SkeletonAttachmentModel();
            created.name = "sk";
            created.slot = slot;
            created.attachedSkeleton = beta;
            alpha.attachments.add(created);
            EditorGlobals.refreshItemName(created);
            return created;
        });
        SkinPlaceholderPropertyPanel panel = GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.skeletonAttachmentPanel);
        GuiApp.ui(() -> {
            panel.showSkeletonAttachment(attachment);
            UndoManager.clearHistory();
            return null;
        });
        selectBox = GuiApp.getField(panel, "selectBox");
    }

    private String noneText() {
        return GuiApp.ui(() -> "<" + EditorGlobals.localize("None") + ">");
    }

    private String items() {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            for (Object item : selectBox.getItems()) text.append(text.length() > 0 ? " | " : "").append(item);
            return text.toString();
        });
    }

    private int indexOfItem(Object item) {
        return GuiApp.ui(() -> {
            Array<Object> list = selectBox.getItems();
            for (int i = 0; i < list.size; i++) if (list.get(i) == item || item instanceof String && item.equals(list.get(i))) return i;
            return -1;
        });
    }

    /** Chooses the item in the list (the select box's own change event runs the panel's listener); returns the exception text or null. */
    private String choose(Object item) {
        int index = indexOfItem(item);
        assertTrue("the list " + items() + " has " + item, index >= 0);
        return GuiApp.ui(() -> {
            try {
                UndoManager.beginGroup();
                selectBox.setSelectedIndex(index);
                return null;
            } catch (Throwable t) {
                return t + (t.getCause() == null ? "" : " caused by " + t.getCause());
            }
        });
    }

    @Test(timeout = 300000)
    public void theListStartsWithNoneThenTheOtherSkeletonsNewestFirst() throws Exception {
        build();
        assertEquals("the list", noneText() + " | gamma | beta", items());
        assertSame("the attached skeleton is the selected item", beta, GuiApp.ui(() -> selectBox.getSelected()));
    }

    @Test(timeout = 300000)
    public void choosingNoneStoresNullAndThrowsNothing() throws Exception {
        build();
        assertNull("choosing <None> threw", choose(noneText()));
        GuiApp.settle();
        GuiApp.checkErrors();
        assertNull("the attached skeleton after choosing <None>", GuiApp.ui(() -> attachment.attachedSkeleton));
    }

    @Test(timeout = 300000)
    public void choosingASkeletonStoresIt() throws Exception {
        build();
        assertNull("choosing gamma threw", choose(gamma));
        GuiApp.settle();
        GuiApp.checkErrors();
        assertSame("the attached skeleton after choosing gamma", gamma, GuiApp.ui(() -> attachment.attachedSkeleton));
    }

    @Test(timeout = 300000)
    public void undoAfterChoosingGivesTheEarlierSkeletonBack() throws Exception {
        build();
        assertNull("choosing gamma threw", choose(gamma));
        assertSame("the attached skeleton after choosing gamma", gamma, GuiApp.ui(() -> attachment.attachedSkeleton));
        GuiApp.ui(() -> {
            UndoManager.undo();
            return null;
        });
        GuiApp.settle();
        assertSame("the attached skeleton after one undo", beta, GuiApp.ui(() -> attachment.attachedSkeleton));
    }
}
