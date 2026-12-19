package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.skin.NewSkinPlaceholderOptionsChangeListener;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import java.util.Iterator;

public final class NewSkinPlaceholderDialog extends NameInputDialog {
    private Array<AttachmentModel> items;
    private EditorCheckBox duplicateCheckBox;
    private EditorCheckBox linkedMeshesCheckBox;
    private EditorCheckBox inheritDeformCheckBox;
    private EditorCheckBox duplicateKeysCheckBox;
    private EditorCheckBox renameAttachmentsCheckBox;
    private boolean hasMeshes;
    private boolean hasKeyedAttachments;

    public NewSkinPlaceholderDialog(Array<AttachmentModel> attachments) {
        super(EditorGlobals.localize("New Skin Placeholder"), EditorGlobals.localize("Enter a name to create a new skin placeholder:"), null);
        this.items = (Array)attachments;
        this.getContentTable().padBottom(6.0f);
        if (attachments.size == 1) {
            this.getContentTable().padTop(2.0f);
            AttachmentModel optionsTable = attachments.first();
            this.textField.setText(EditorGlobals.uniqueName(new FileHandle(optionsTable.name).name(), this.getSiblingAttachments(optionsTable), optionsTable.slot));
        } else {
            this.getContentTable().padTop(4.0f).clearChildren();
        }
        for (AttachmentModel attachmentModel : attachments) {
            if (attachmentModel instanceof MeshAttachmentModel) {
                this.hasMeshes = true;
            }
            if (!attachmentModel.isKeyedInAnimations()) continue;
            this.hasKeyedAttachments = true;
        }
        this.duplicateCheckBox = new EditorCheckBox(EditorGlobals.localize("Duplicate attachment for each skin"));
        this.linkedMeshesCheckBox = new EditorCheckBox(EditorGlobals.localize("Linked meshes"));
        if (this.hasMeshes) {
            linkedMeshesCheckBox.setChecked(true);
        }
        this.inheritDeformCheckBox = new EditorCheckBox(EditorGlobals.localize("Inherit deform"));
        this.inheritDeformCheckBox.setChecked(true);
        if (this.hasKeyedAttachments) {
            duplicateKeysCheckBox = new EditorCheckBox(EditorGlobals.localize("Duplicate keys"));
        }
        this.renameAttachmentsCheckBox = new EditorCheckBox(EditorGlobals.localize("Rename attachments"));
        new EditorTooltip(this.duplicateCheckBox, EditorGlobals.localizeTooltip("Creates a duplicate of the attachment and places it in the new skin placeholder for each skin"));
        new EditorTooltip(this.linkedMeshesCheckBox, EditorGlobals.localizeTooltip("Duplicate attachments are created as linked meshes"));
        new EditorTooltip(this.inheritDeformCheckBox, EditorGlobals.localizeTooltip("The linked meshes created will inherit the deform of the source mesh"));
        if (this.duplicateKeysCheckBox != null) {
            new EditorTooltip(duplicateKeysCheckBox, EditorGlobals.localizeTooltip("For each duplicated attachment, the keys in each animation are also duplicated"));
        }
        new EditorTooltip(this.renameAttachmentsCheckBox, EditorGlobals.localizeTooltip("Renames each duplicate attachment using the skin and skin placeholder names"));
        Table table = new Table();
        table.padBottom(1.0f).defaults().space(1.0f).left();
        table.add(this.duplicateCheckBox).colspan(2).row();
        if (this.hasMeshes) {
            table.add(this.linkedMeshesCheckBox).spaceRight(10.0f);
            table.add(this.inheritDeformCheckBox).row();
        }
        if (this.duplicateKeysCheckBox != null) {
            table.add(this.duplicateKeysCheckBox).colspan(2).row();
        }
        table.add(this.renameAttachmentsCheckBox).colspan(2).row();
        this.getContentTable().row();
        this.getContentTable().add(table);
        EventListener optionsListener = new NewSkinPlaceholderOptionsChangeListener(this);
        this.duplicateCheckBox.addListener(optionsListener);
        this.linkedMeshesCheckBox.addListener(optionsListener);
        this.inheritDeformCheckBox.addListener(optionsListener);
        if (this.duplicateKeysCheckBox != null) {
            duplicateKeysCheckBox.addListener(optionsListener);
        }
        this.renameAttachmentsCheckBox.addListener(optionsListener);
        this.updateCheckBoxStates();
    }

    public void updateCheckBoxStates() {
        this.linkedMeshesCheckBox.setDisabled(!this.duplicateCheckBox.isChecked());
        this.inheritDeformCheckBox.setDisabled(!this.duplicateCheckBox.isChecked() || !this.linkedMeshesCheckBox.isChecked());
        if (this.duplicateKeysCheckBox != null) {
            this.duplicateKeysCheckBox.setDisabled(!this.duplicateCheckBox.isChecked() || this.linkedMeshesCheckBox.isChecked() && this.inheritDeformCheckBox.isChecked());
        }
        this.renameAttachmentsCheckBox.setDisabled(!this.duplicateCheckBox.isChecked());
    }

    private Array<AttachmentModel> getSiblingAttachments(AttachmentModel attachment) {
        Array<AttachmentModel> siblings = new Array<>();
        for (AttachmentModel other : attachment.getActiveSkeleton().attachments) {
            if (other == attachment || other.slot != attachment.slot) continue;
            siblings.add(other);
        }
        return siblings;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.items.size == 1) {
            String name = this.textField.getText().trim();
            if (!this.validateNameNotEmpty(this, name)) {
                return;
            }
            AttachmentModel attachment = this.items.first();
            if (!NewSkinPlaceholderDialog.validateUniqueNameIn(this, name, attachment, this.getSiblingAttachments(attachment), EditorGlobals.localize("An attachment with this name already exists.\nPlease enter a unique attachment name."))) {
                return;
            }
            super.onResult(result);
        } else {
            this.applyName((String)null);
        }
    }

    @Override
    protected void applyName(String name) {
        // The attachment each slot shows: a selected one becomes its placeholder, any other stays shown.
        Array<SlotModel> slots = new Array<>();
        Array<AttachmentModel> shownAttachments = new Array<>();
        UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
        for (AttachmentModel selected : this.items) {
            if (!slots.contains(selected.slot, true)) {
                slots.add(selected.slot);
                shownAttachments.add(selected.slot.getCurrentAttachment());
            }
            skeletons.add(selected.getActiveSkeleton());
        }
        UndoManager.setBatching(true);
        Array<SkinPlaceholderModel> placeholders = new Array<>();
        int count = this.items.size;
        for (int i = 0; i < count; ++i) {
            AttachmentModel source = this.items.get(i);
            String placeholderName = name;
            if (placeholderName == null) {
                placeholderName = EditorGlobals.uniqueName(source.name, this.getSiblingAttachments(source), source.slot);
            }
            SkinPlaceholderModel skinPlaceholderModel = EditorGlobals.projectActions.createSkinPlaceholder(placeholderName, source.slot);
            placeholders.add(skinPlaceholderModel);
            if (this.duplicateCheckBox.isChecked()) {
                boolean duplicateKeys = this.duplicateKeysCheckBox != null && !this.duplicateKeysCheckBox.isDisabled() && this.duplicateKeysCheckBox.isChecked();
                boolean linkMeshes = this.linkedMeshesCheckBox.isChecked() && source instanceof MeshAttachmentModel;
                if (linkMeshes) {
                    UndoManager.record(((MeshAttachmentModel)source).linkedMeshes);
                }
                SkeletonModel skeleton = skinPlaceholderModel.getActiveSkeleton();
                SkinModel originalSkin = skeleton.skin;
                int skinCount = skeleton.skins.size;
                for (int j = 0; j < skinCount; ++j) {
                    SkinModel otherSkin = skeleton.skins.get(j);
                    if (otherSkin == originalSkin) continue;
                    skeleton.skin = otherSkin;
                    AttachmentModel duplicate = EditorGlobals.projectActions.duplicateAttachment(source, skinPlaceholderModel.slot, false, duplicateKeys, null);
                    if (linkMeshes) {
                        MeshAttachmentModel mesh = (MeshAttachmentModel)duplicate;
                        mesh.inheritDeform = this.inheritDeformCheckBox.isChecked();
                        mesh.setParentMesh((MeshAttachmentModel)source);
                        mesh.updateAttachment();
                    }
                    EditorGlobals.tree.treeHierarchyHelper.dropItem(null, duplicate, skinPlaceholderModel, true);
                    if (this.renameAttachmentsCheckBox.isChecked()) {
                        duplicate.name = otherSkin.name + "/" + skinPlaceholderModel.name;
                        if (!(duplicate instanceof RenamableItem)) continue;
                        ((RenamableItem)duplicate).setImagePath((String)null);
                        continue;
                    }
                    duplicate.name = source.name;
                    if (!(duplicate instanceof RenamableItem)) continue;
                    ((RenamableItem)duplicate).setImagePath(((RenamableItem)source).getResolvedImagePath());
                }
                skeleton.skin = originalSkin;
            }
            EditorGlobals.tree.treeHierarchyHelper.dropItem(null, source, skinPlaceholderModel, true);
        }
        // Each drop above made the dropped attachment current. An attachment moved into a placeholder resolves to it.
        for (int i = 0; i < slots.size; ++i) {
            slots.get(i).setCurrentAttachment(shownAttachments.get(i), true);
        }
        EditorGlobals.tree.treeHierarchyHelper.finishDrop();
        UndoManager.setBatching(false);
        EditorGlobals.tree.saveAndSyncSelection();
        Iterator<SkeletonModel> skeletonIterator = skeletons.iterator();
        while (skeletonIterator.hasNext()) {
            SkeletonModel affectedSkeleton = skeletonIterator.next();
            EditorGlobals.tree.rebuildSkeletonTree(affectedSkeleton);
        }
        for (SkinPlaceholderModel placeholder : placeholders) {
            EditorGlobals.tree.addSelectedItem(placeholder);
        }
        EditorGlobals.editor.selectionMgr.onSelectionChanged();
        EditorGlobals.ui.updateToolbar();
    }
}

