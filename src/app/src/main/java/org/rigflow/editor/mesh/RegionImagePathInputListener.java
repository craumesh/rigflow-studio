package org.rigflow.editor.mesh;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.properties.attachment.RegionPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

public final class RegionImagePathInputListener extends InputListener {
    private RegionPropertyPanel panel;

    public RegionImagePathInputListener(RegionPropertyPanel regionPanel) {
        this.panel = regionPanel;
    }

    @Override
    public boolean keyDown(InputEvent inputEvent, int keycode) {
        if (keycode == Keys.ENTER || keycode == Keys.TAB) {
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)this.panel.attachmentModel;
            UndoManager.beginAndRecord(regionAttachmentModel);
            if (regionAttachmentModel.imageFileItem != null) {
                regionAttachmentModel.imageFileItem.isUsed = false;
            }
            regionAttachmentModel.setImagePath(this.panel.imagePathField.getText());
            regionAttachmentModel.updateAttachment();
            if (keycode == Keys.ENTER) {
                EditorGlobals.stage.setKeyboardFocus((Actor)null);
            }
        }
        return true;
    }
}

