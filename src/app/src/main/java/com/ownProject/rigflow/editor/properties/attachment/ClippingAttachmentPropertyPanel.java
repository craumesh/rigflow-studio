package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.NewSkinPlaceholderDialog;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class ClippingAttachmentPropertyPanel extends AttachmentPropertyPanel {
    public Array<AttachmentModel> items = new Array<>();

    public ClippingAttachmentPropertyPanel() {
        Actor[] actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{this.colorPreviewButton};
        propertyGroupHeader = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, propertyGroupHeader, actors);
        Array<String> skinPlaceholderIcons = Array.with("icon-new", "icon-skinPlaceholder", "icon-new-disabled");
        this.skinPlaceholderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Skin Placeholder")), skinPlaceholderIcons, "icons") {
            @Override
            public boolean isItemDisabled(int index, String str) {
                if (EditorGlobals.editor.animateMode) {
                    return true;
                }
                if (index == 0) {
                    for (AttachmentModel attachment : ClippingAttachmentPropertyPanel.this.items) {
                        if (attachment.getActiveSkeleton().skin != null && !attachment.hasSkinPlaceholder() && !attachment.isSkinPlaceholder()) continue;
                        return true;
                    }
                }
                return false;
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.setDisabled(EditorGlobals.editor.animateMode);
                super.draw(batch, parentAlpha);
            }
        };
        this.setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
        this.slotButtonsTable.clearChildren();
        this.slotButtonsTable.add(this.skinPlaceholderSelectBox).padRight(-3.0f);
        this.slotButtonsTable.add(this.setParentButton);
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(this.slotButtonsTable).row();
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginGroup();
                for (AttachmentModel item : items) {
                    UndoManager.record(item);
                    item.exportEnabled = exportCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.selectCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginGroup();
                for (AttachmentModel item : items) {
                    UndoManager.record(item);
                    item.selectable = selectCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.nameCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                UndoManager.beginGroup();
                for (AttachmentModel item : items) {
                    UndoManager.record(item);
                    item.deformEnabled = nameCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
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
                UndoManager.beginGroup();
                new NewSkinPlaceholderDialog(new Array<>(items)).show(EditorGlobals.stage);
                skinPlaceholderSelectBox.setSelectedIndex(0);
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
                InteractiveEditMode.chooseAttachmentsParent(items, setParentButton, false);
            }
        });
    }

    @Override
    public final void onRename() {
        new RenameItemsDialog(this.items).show(EditorGlobals.stage);
    }

    @Override
    public final void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.items);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.items.clear();
        Boolean exportEnabled = null;
        Boolean selectable = null;
        Boolean deformEnabled = null;
        for (ItemTreeNode itemTreeNode : selection) {
            AttachmentModel attachment = (AttachmentModel)itemTreeNode.getValue();
            this.items.add(attachment);
            if (exportEnabled == null) {
                exportEnabled = attachment.exportEnabled;
            } else if (exportEnabled != attachment.exportEnabled) {
                exportEnabled = Boolean.FALSE;
            }
            if (selectable == null) {
                selectable = attachment.selectable;
            } else if (selectable != attachment.selectable) {
                selectable = Boolean.FALSE;
            }
            if (deformEnabled == null) {
                deformEnabled = attachment.deformEnabled;
                continue;
            }
            if (deformEnabled == attachment.deformEnabled) continue;
            deformEnabled = Boolean.FALSE;
        }
        this.exportCheckBox.setChecked(exportEnabled);
        this.selectCheckBox.setChecked(selectable);
        this.nameCheckBox.setChecked(deformEnabled);
        this.label.setText(EditorGlobals.tree.propertyPanels.formatSelectionTitle(this.items));
        this.colorPreviewButton.setModels(this.items);
    }
}

