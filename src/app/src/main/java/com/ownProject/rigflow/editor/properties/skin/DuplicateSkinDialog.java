package com.ownProject.rigflow.editor.properties.skin;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class DuplicateSkinDialog extends NameInputDialog {
    private SkinModel sourceSkin;
    private Table table = new Table();
    private boolean hasKeysWithCopies;
    private boolean hasKeysWithLinkedMeshes;
    private boolean hasKeysWithInheritDeform;
    private EditorCheckBox linkedMeshesCheckBox;
    private EditorCheckBox inheritDeformCheckBox;
    private EditorCheckBox duplicateKeysCheckBox;
    private EditorCheckBox renameAttachmentsCheckBox;

    public DuplicateSkinDialog(SkinModel skinModel) {
        super(EditorGlobals.localize("Duplicate"), EditorGlobals.localize("Enter a name to create a new skin:"), null);
        this.sourceSkin = skinModel;
        this.hasKeysWithCopies = this.sourceSkin.hasDeformTimelines(false, false);
        if (this.sourceSkin.hasUnlinkedMesh()) {
            this.hasKeysWithLinkedMeshes = this.sourceSkin.hasDeformTimelines(true, false);
            this.hasKeysWithInheritDeform = this.sourceSkin.hasDeformTimelines(true, true);
            this.linkedMeshesCheckBox = new EditorCheckBox(EditorGlobals.localize("Linked meshes"));
            this.linkedMeshesCheckBox.setChecked(true);
            this.inheritDeformCheckBox = new EditorCheckBox(EditorGlobals.localize("Inherit deform"));
            this.inheritDeformCheckBox.setChecked(true);
            new EditorTooltip(this.linkedMeshesCheckBox, EditorGlobals.localizeTooltip("Duplicate attachments are created as linked meshes"));
            new EditorTooltip(this.inheritDeformCheckBox, EditorGlobals.localizeTooltip("The linked meshes created will inherit the deform of the source mesh"));
        }
        if (this.hasKeysWithCopies || this.hasKeysWithLinkedMeshes || this.hasKeysWithInheritDeform) {
            this.duplicateKeysCheckBox = new EditorCheckBox(EditorGlobals.localize("Duplicate keys"));
            new EditorTooltip(this.duplicateKeysCheckBox, EditorGlobals.localizeTooltip("For each duplicated attachment, the keys in each animation are also duplicated"));
        }
        this.renameAttachmentsCheckBox = new EditorCheckBox(EditorGlobals.localize("Rename attachments"));
        new EditorTooltip(this.renameAttachmentsCheckBox, EditorGlobals.localizeTooltip("Renames each duplicate attachment using the skin and skin placeholder names"));
        Table optionsTable = new Table();
        optionsTable.defaults().space(1.0f).left();
        if (this.linkedMeshesCheckBox != null) {
            optionsTable.add(this.linkedMeshesCheckBox).spaceRight(10.0f);
            optionsTable.add(this.inheritDeformCheckBox).row();
        }
        if (this.duplicateKeysCheckBox != null) {
            optionsTable.add(this.duplicateKeysCheckBox).colspan(2).row();
        }
        optionsTable.add(this.renameAttachmentsCheckBox).colspan(2).row();
        this.getContentTable().row();
        this.getContentTable().add(optionsTable);
        this.getContentTable().padBottom(6.0f).padTop(2.0f);
        EventListener eventListener = new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateCheckBoxStates();
            }
        };
        if (this.linkedMeshesCheckBox != null) {
            this.linkedMeshesCheckBox.addListener(eventListener);
            this.inheritDeformCheckBox.addListener(eventListener);
        }
        if (this.duplicateKeysCheckBox != null) {
            this.duplicateKeysCheckBox.addListener(eventListener);
        }
        this.renameAttachmentsCheckBox.addListener(eventListener);
        this.updateCheckBoxStates();
        this.textField.setText(EditorGlobals.uniqueName(skinModel.name, skinModel.skeleton.skins, null));
    }

     void updateCheckBoxStates() {
        boolean disabled;
        if (this.inheritDeformCheckBox != null) {
            disabled = !this.linkedMeshesCheckBox.isChecked();
            this.inheritDeformCheckBox.setDisabled(disabled);
        }
        if (this.duplicateKeysCheckBox != null) {
            if (this.linkedMeshesCheckBox == null || !this.linkedMeshesCheckBox.isChecked()) {
                disabled = !this.hasKeysWithCopies;
            } else {
                disabled = this.inheritDeformCheckBox.isChecked() ? !this.hasKeysWithInheritDeform : !this.hasKeysWithLinkedMeshes;
            }
            this.duplicateKeysCheckBox.setDisabled(disabled);
        }
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String skinName = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, skinName)) {
            return;
        }
        if (!DuplicateSkinDialog.validateUniqueNameIn(this, skinName, null, this.sourceSkin.folder.items, EditorGlobals.localize("A skin with this name already exists.\nPlease enter a unique skin name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    protected void applyName(String skinName) {
        boolean duplicateKeys = this.duplicateKeysCheckBox != null && !this.duplicateKeysCheckBox.isDisabled() && this.duplicateKeysCheckBox.isChecked();
        boolean linkedMeshes = this.linkedMeshesCheckBox != null && this.linkedMeshesCheckBox.isChecked();
        boolean inheritDeform = linkedMeshes && this.inheritDeformCheckBox.isChecked();
        SkeletonModel skeleton = this.sourceSkin.skeleton;
        UndoManager.beginAndRecord(skeleton.skins);
        UndoManager.record(skeleton.attachments);
        SkinModel skin = new SkinModel(this.sourceSkin, this.sourceSkin.skeleton);
        skin.copyAttachments(this.sourceSkin, skeleton, duplicateKeys, linkedMeshes);
        skin.copyMeshAttachments(this.sourceSkin, skeleton, duplicateKeys, linkedMeshes, inheritDeform);
        skin.name = skinName;
        if (this.renameAttachmentsCheckBox.isChecked()) {
            int attachmentCount = skin.attachments.size;
            for (int attachmentIndex = 0; attachmentIndex < attachmentCount; ++attachmentIndex) {
                AttachmentModel attachment = skin.attachments.get(attachmentIndex);
                attachment.name = skinName + "/" + attachment.skinPlaceholder.name;
                if (!(attachment instanceof RenamableItem)) continue;
                ((RenamableItem)attachment).setImagePath((String)null);
            }
        }
        skeleton.skins.add(skin);
        EditorGlobals.refreshItemName(skin);
        EditorGlobals.editor.invalidateActiveSkinSkeleton();
        skin.skeleton.setSkinActive(skin, true, true);
        EditorGlobals.tree.rebuildSkeletonTree(skin.skeleton);
        EditorGlobals.tree.selectItem(skin, true);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }
}

