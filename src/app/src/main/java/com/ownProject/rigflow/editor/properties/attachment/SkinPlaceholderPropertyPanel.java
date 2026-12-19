package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinPlaceholderPropertyPanel extends AttachmentPropertyPanel {
    SelectBox<Object> selectBox;
    boolean isUpdating;
    private Array<Object> items = new Array<>();

    public SkinPlaceholderPropertyPanel() {
        this.selectBox = new EditorSelectBox(false);
        this.contentTable.add(EditorGlobals.localize("Skeleton") + ":");
        this.contentTable.add(this.selectBox);
        this.selectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                SkeletonModel skeletonModel;
                if (selectBox.getSelectedIndex() == 0) {
                    skeletonModel = null;
                } else {
                    skeletonModel = (SkeletonModel)selectBox.getSelection().first();
                }
                UndoManager.beginAndRecord(attachmentModel);
                ((SkeletonAttachmentModel)attachmentModel).attachedSkeleton = skeletonModel;
                UndoManager.commitGroup();
                EditorGlobals.ui.updateToolbar();
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.showSkeletonAttachment((SkeletonAttachmentModel)treeNode.getValue());
    }

    public void showSkeletonAttachment(SkeletonAttachmentModel skeletonAttachmentModel) {
        this.attachmentModel = skeletonAttachmentModel;
        this.label.setText(EditorGlobals.localize("Skeleton Attachment") + ": " + skeletonAttachmentModel.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.selectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        // <None> first, then the other skeletons in reverse project order.
        this.items.clear();
        this.items.addAll(EditorGlobals.editor.project.skeletons);
        this.items.removeValue(skeletonAttachmentModel.getActiveSkeleton(), true);
        this.items.reverse();
        this.items.insert(0, "<" + EditorGlobals.localize("None") + ">");
        this.isUpdating = true;
        this.selectBox.setItems(this.items.toArray(Object[]::new));
        this.selectBox.setSelectedIndex(skeletonAttachmentModel.attachedSkeleton == null ? 0 : this.items.indexOf(skeletonAttachmentModel.attachedSkeleton, true));
        this.isUpdating = false;
    }
}

