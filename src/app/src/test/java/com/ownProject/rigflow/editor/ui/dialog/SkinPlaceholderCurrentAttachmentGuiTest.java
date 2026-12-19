package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies New Skin Placeholder behavior: New Skin Placeholder puts null in the slot's current attachment for every
 * attachment it was run on that was not the visible one, so the attachment that is visible in the slot (setup mode: activeAttachment) disappears
 * when the placeholder is made from a hidden attachment of the same slot, and with several attachments chosen the result depends on their order.
 * <p>
 * The skeleton (imported through Import Data) has the slot s1 with the meshes "a" (the slot's visible attachment in setup mode) and "b" (not
 * visible). The dialog is opened with the attachments (the constructor the attachment panels use), the name is typed, and OK is pressed (the dialog's
 * own result, which runs onResult and applyName).
 * <ul>
 * <li>[b]: the slot's current attachment is still "a" (b was not visible, the visible one is not touched);</li>
 * <li>[a, b]: the slot's current attachment is the placeholder that was made from "a";</li>
 * <li>[b, a]: the same (a control: this order gives the right answer today).</li>
 * </ul>
 */
public class SkinPlaceholderCurrentAttachmentGuiTest {
    private static final String MESH = "{ \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ],\n"
            + "      \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ], \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 }";
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"skin_placeholder_cur\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s1\", \"bone\": \"root\", \"attachment\": \"a\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": { \"s1\": { \"a\": " + MESH + ",\n  \"b\": " + MESH + " } } } ]\n"
            + "}\n";

    private SkeletonModel skeleton;
    private SlotModel slot;
    private AttachmentModel a, b;

    private static void setAnimateMode(boolean animate) {
        if (GuiApp.ui(() -> EditorGlobals.editor.animateMode) != animate) GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor(animate ? "animate mode" : "setup mode", 5000, () -> EditorGlobals.editor.animateMode == animate);
        GuiApp.settle();
    }

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        setAnimateMode(false);
        skeleton = GuiJsonImport.intoNewProject(JSON, "skin_placeholder_cur");
        slot = GuiApp.ui(() -> skeleton.findSlot("s1"));
        a = GuiApp.ui(() -> skeleton.findAttachmentModel(slot, "a"));
        b = GuiApp.ui(() -> skeleton.findAttachmentModel(slot, "b"));
        assertNotNull("slot s1", slot);
        assertNotNull("attachment a", a);
        assertNotNull("attachment b", b);
        assertSame("a is the slot's visible attachment", a, GuiApp.ui(() -> slot.getCurrentAttachment()));
        assertFalse("setup mode", GuiApp.ui(() -> EditorGlobals.editor.animateMode));
    }

    /** Opens New Skin Placeholder for these attachments and presses OK (with the name ph when one attachment is chosen). */
    private void runDialog(AttachmentModel... attachments) {
        NewSkinPlaceholderDialog dialog = GuiApp.ui(() -> {
            Array<AttachmentModel> items = new Array<>();
            for (AttachmentModel attachment : attachments) items.add(attachment);
            return (NewSkinPlaceholderDialog)new NewSkinPlaceholderDialog(items).show(EditorGlobals.stage);
        });
        try {
            GuiApp.waitFor("the New Skin Placeholder dialog", 10000, () -> EditorGlobals.ui.getTopDialog() == dialog && !dialog.hasActions());
            GuiApp.ui(() -> {
                if (attachments.length == 1) dialog.textField.setText("ph");
                dialog.result(Boolean.TRUE);
                dialog.hide();
                return null;
            });
            GuiApp.waitFor("the dialog to close", 10000, () -> EditorGlobals.ui.getTopDialog() != dialog);
            GuiApp.settle();
            GuiApp.checkErrors();
        } finally {
            GuiApp.ui(() -> {
                UndoManager.setBatching(false);
                for (int i = 0; i < 4 && EditorGlobals.ui.getTopDialog() != null; ++i) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.settle();
        }
    }

    private String describeCurrent() {
        return GuiApp.ui(() -> {
            AttachmentModel current = slot.getCurrentAttachment();
            return current == null ? "null" : current.getClass().getSimpleName() + " " + current.name;
        });
    }

    @Test(timeout = 300000)
    public void placeholderFromAHiddenAttachmentKeepsTheVisibleOne() throws Exception {
        build();
        runDialog(b);
        assertSame("the slot's current attachment after New Skin Placeholder on the hidden b (now " + describeCurrent() + ")", a, GuiApp.ui(() -> slot.getCurrentAttachment()));
        assertNotNull("b went into a skin placeholder", GuiApp.ui(() -> b.skinPlaceholder));
    }

    @Test(timeout = 300000)
    public void placeholdersFromVisibleThenHiddenAttachmentShowThePlaceholderOfTheVisibleOne() throws Exception {
        build();
        runDialog(a, b);
        AttachmentModel current = GuiApp.ui(() -> slot.getCurrentAttachment());
        assertTrue("the slot's current attachment after [a, b] is a skin placeholder (now " + describeCurrent() + ")", current instanceof SkinPlaceholderModel);
        assertSame("the current placeholder is the one made from a", GuiApp.ui(() -> a.skinPlaceholder), current);
    }

    @Test(timeout = 300000)
    public void placeholdersFromHiddenThenVisibleAttachmentShowThePlaceholderOfTheVisibleOne() throws Exception {
        build();
        runDialog(b, a);
        AttachmentModel current = GuiApp.ui(() -> slot.getCurrentAttachment());
        assertTrue("the slot's current attachment after [b, a] is a skin placeholder (now " + describeCurrent() + ")", current instanceof SkinPlaceholderModel);
        assertSame("the current placeholder is the one made from a", GuiApp.ui(() -> a.skinPlaceholder), current);
    }

    @Test(timeout = 300000)
    public void placeholderFromAHiddenAttachmentInAnimateModeKeepsTheVisibleOne() throws Exception {
        build();
        Cleanup.run(() -> {
            setAnimateMode(true);
            assertSame("a is the slot's visible attachment in animate mode", a, GuiApp.ui(() -> slot.getCurrentAttachment()));
            runDialog(b);
            assertSame("the slot's current attachment in animate mode after New Skin Placeholder on the hidden b (now " + describeCurrent() + ")",
                    a, GuiApp.ui(() -> slot.getCurrentAttachment()));
            assertNotNull("b went into a skin placeholder", GuiApp.ui(() -> b.skinPlaceholder));
        }, () -> setAnimateMode(false));
    }
}
