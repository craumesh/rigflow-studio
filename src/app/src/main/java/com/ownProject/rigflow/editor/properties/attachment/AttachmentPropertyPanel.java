package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.dialog.NewSkinPlaceholderDialog;
import com.ownProject.rigflow.editor.ui.dialog.RenameAttachmentDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public abstract class AttachmentPropertyPanel extends PropertyPanelBase {
    public AttachmentModel attachmentModel;
    public PropertyGroupBox attachmentPropertyBox = new PropertyGroupBox();
    public CheckBox exportCheckBox;
    public CheckBox selectCheckBox = new EditorCheckBox(EditorGlobals.localize("Select"));
    public CheckBox nameCheckBox;
    public ColorPreviewButton colorPreviewButton;
    public ImageTextButton setParentButton;
    public IconSelectBox skinPlaceholderSelectBox;
    public Table slotButtonsTable;

    public AttachmentPropertyPanel() {
        Cell<Label> selectCell = (Cell)this.selectCheckBox.getLabelCell().fillX().minWidth(0.0f);
        selectCell.getActor().setEllipsis(true);
        this.exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));
        Cell<Label> exportCell = (Cell)this.exportCheckBox.getLabelCell().fillX().minWidth(0.0f);
        exportCell.getActor().setEllipsis(true);
        this.nameCheckBox = new EditorCheckBox(EditorGlobals.localize("Name"));
        Cell<Label> nameCell = (Cell)this.nameCheckBox.getLabelCell().fillX().minWidth(0.0f);
        nameCell.getActor().setEllipsis(true);
        this.colorPreviewButton = new ColorPreviewButton(EditorGlobals.localize("Set attachment color"), "default");
        this.setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
        Array<String> iconNames = (Array)Array.with("icon-new", "icon-skinPlaceholder", "icon-new-disabled");
        this.skinPlaceholderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Skin Placeholder")), iconNames, "icons") {
            @Override
            public boolean isItemDisabled(int index, String item) {
                if (index == 0) {
                    return EditorGlobals.editor.animateMode || attachmentModel.getActiveSkeleton().skin == null || attachmentModel.hasSkinPlaceholder() || attachmentModel.isSkinPlaceholder();
                }
                return false;
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.setDisabled(EditorGlobals.editor.animateMode);
                super.draw(batch, parentAlpha);
            }
        };
        this.slotButtonsTable = new Table();
        this.slotButtonsTable.add(this.skinPlaceholderSelectBox).padRight(-3.0f);
        this.slotButtonsTable.add(this.setParentButton);
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (attachmentModel == null) {
                    return;
                }
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginAndRecord(attachmentModel);
                attachmentModel.exportEnabled = exportCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.selectCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (attachmentModel == null) {
                    return;
                }
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginAndRecord(attachmentModel);
                attachmentModel.selectable = selectCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.nameCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (attachmentModel == null) {
                    return;
                }
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginAndRecord(attachmentModel);
                attachmentModel.deformEnabled = nameCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.setParentButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!setParentButton.isChecked()) {
                    setParentButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                InteractiveEditMode.chooseAttachmentsParent(Array.with(attachmentModel), setParentButton, false);
            }
        });
        this.skinPlaceholderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (skinPlaceholderSelectBox.getSelectedIndex() == 0) {
                    return;
                }
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                if (skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Skin Placeholder"))) {
                    UndoManager.beginGroup();
                    new NewSkinPlaceholderDialog(Array.with(attachmentModel)).show(EditorGlobals.stage);
                }
                skinPlaceholderSelectBox.setSelectedIndex(0);
            }
        });
        new EditorTooltip(this.selectCheckBox, EditorGlobals.localizeTooltip("When unchecked, the attachment won't be selectable in the viewport"));
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the attachment won't be exported unless keyed in an animation"));
        new EditorTooltip(this.nameCheckBox, EditorGlobals.localizeTooltip("When checked, the attachment's name is always shown in the viewport"));
        new EditorTooltip(this.setParentButton, EditorGlobals.localizeTooltip("Sets the attachment's parent slot"), "Set Parent");
    }

    @Override
    public void onRename() {
        AttachmentModel target = this.attachmentModel;
        new RenameAttachmentDialog(EditorGlobals.localize("Rename Attachment#startcaps"), EditorGlobals.localize("Enter a new name for the attachment:"), target, target).show(EditorGlobals.stage);
    }

    @Override
    public final void onDelete() {
        ProjectActions projectActions = EditorGlobals.projectActions;
        if (projectActions.uiSelection.isEmpty()) {
            return;
        }
        Array<ItemTreeNode> selectedNodes = projectActions.uiSelection.toArray();
        boolean hasNonPlaceholder = false;
        boolean hasCurrentAttachment = false;
        boolean hasOtherSkinAttachments = false;
        for (ItemTreeNode node : selectedNodes) {
            if (!(node.getValue() instanceof SkinPlaceholderModel)) {
                hasNonPlaceholder = true;
                continue;
            }
            SkinPlaceholderModel placeholderModel = (SkinPlaceholderModel)node.getValue();
            if (!hasCurrentAttachment) {
                hasCurrentAttachment = placeholderModel.getSkinAttachment() != null;
            }
            if (hasOtherSkinAttachments) continue;
            for (AttachmentModel attachment : placeholderModel.getActiveSkeleton().attachments) {
                if (attachment.skinPlaceholder == placeholderModel && attachment.skin != placeholderModel.getActiveSkeleton().skin) {
                    hasOtherSkinAttachments = true;
                    break;
                }
            }
        }
        boolean isPlaceholderDelete = !hasNonPlaceholder;
        String message;
        if (isPlaceholderDelete) {
            message = projectActions.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this skin placeholder?") : EditorGlobals.localize("Are you sure you want to delete these skin placeholders?");
        } else {
            message = projectActions.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this attachment?") : EditorGlobals.localize("Are you sure you want to delete these attachments?");
        }
        EditorCheckBox keepCurrentCheckBox = new EditorCheckBox(projectActions.uiSelection.items().size == 1 ? EditorGlobals.localize("Keep current attachment") : EditorGlobals.localize("Keep current attachments"));
        EditorCheckBox keepAllCheckBox = new EditorCheckBox(EditorGlobals.localize("Keep all attachments"));
        EditorButtonGroup<EditorCheckBox> editorButtonGroup = new EditorButtonGroup<>(keepCurrentCheckBox, keepAllCheckBox);
        editorButtonGroup.setMinCheckCount(0);
        new EditorTooltip(keepCurrentCheckBox, EditorGlobals.localizeTooltip("Moves the current attachment for the skin placeholder to the slot, keeping any attachment keys"));
        new EditorTooltip(keepAllCheckBox, EditorGlobals.localizeTooltip("Moves all attachments for the skin placeholder to the slot, changing any attachment keys to the current attachment"));
        Dialog deleteDialog = new DeleteAttachmentsConfirmDialog(projectActions, EditorGlobals.localize("Confirm Delete"), selectedNodes, isPlaceholderDelete, keepCurrentCheckBox, keepAllCheckBox).text(message);
        if (isPlaceholderDelete && (hasCurrentAttachment || hasOtherSkinAttachments)) {
            Table table = new Table();
            table.padBottom(1.0f).defaults().space(1.0f).left();
            if (hasCurrentAttachment) {
                table.add(keepCurrentCheckBox).row();
            }
            if (hasOtherSkinAttachments) {
                table.add(keepAllCheckBox).row();
            }
            deleteDialog.getContentTable().row();
            deleteDialog.getContentTable().add(table).padTop(-4.0f).left();
        }
        deleteDialog.show(EditorGlobals.stage);
    }

    @Override
    public void onDuplicate() {
        DuplicateAttachmentDialog dialog = new DuplicateAttachmentDialog(this, EditorGlobals.localize("Duplicate"));
        dialog.text(EditorGlobals.localize("This attachment has been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
        dialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        if (!this.attachmentModel.isKeyedInAnimations()) {
            dialog.result(Boolean.FALSE);
        } else {
            dialog.show(EditorGlobals.stage);
        }
    }
}

