package org.rigflow.editor.action.tool;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.attachment.ClippingAttachmentPropertyPanel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.tree.TreePanel;

public final class ColorEditorAction extends EditorAction {

    public ColorEditorAction(int rgba) {
        super(rgba);
    }

    @Override
    public boolean execute() {
        Table table = EditorGlobals.tree;
        table = ((TreePanel)table).treePropertyContainer;
        if (table instanceof ClippingAttachmentPropertyPanel) {
            ((ClippingAttachmentPropertyPanel)table).colorPreviewButton.toggle();
            return true;
        }
        if (table instanceof SlotEditPanel) {
            ((SlotEditPanel)table).slotColorButton.toggle();
            return true;
        }
        return false;
    }
}

