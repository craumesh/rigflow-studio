package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.ConfirmDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.util.UUID;

public final class DeleteAttachmentsConfirmDialog extends ConfirmDialog {
    private Array<ItemTreeNode> selectedNodes;
    private boolean isPlaceholderDelete;
    private EditorCheckBox keepCurrentCheckBox;
    private EditorCheckBox keepAllCheckBox;
    private ProjectActions projectActions;

    public DeleteAttachmentsConfirmDialog(ProjectActions actions, String title, Array<ItemTreeNode> nodes, boolean placeholderDelete, EditorCheckBox keepCurrent, EditorCheckBox keepAll) {
        super(title);
        this.projectActions = actions;
        this.selectedNodes = nodes;
        this.isPlaceholderDelete = placeholderDelete;
        this.keepCurrentCheckBox = keepCurrent;
        this.keepAllCheckBox = keepAll;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.selectedNodes.isEmpty()) {
            return;
        }
        UndoManager.beginGroup();
        UndoManager.setBatching(true);
        UnstableOrderedMap<AttachmentModel, String> originalNames = null;
        if (this.isPlaceholderDelete && (this.keepCurrentCheckBox.isChecked() || this.keepAllCheckBox.isChecked())) {
            originalNames = new UnstableOrderedMap<>();
            for (ItemTreeNode itemTreeNode : this.selectedNodes) {
                SkinPlaceholderModel placeholder = (SkinPlaceholderModel)itemTreeNode.getValue();
                boolean wasActive = placeholder.isCurrentAttachment();
                AttachmentModel currentAttachment = placeholder.getSkinAttachment();
                if (this.keepAllCheckBox.isChecked()) {
                    for (Object element : ((Array)placeholder.getActiveSkeleton().attachments).toArray(Object[]::new)) {
                        AttachmentModel skinAttachment = (AttachmentModel)element;
                        if (skinAttachment == currentAttachment || skinAttachment.skinPlaceholder != placeholder) continue;
                        originalNames.put(skinAttachment, skinAttachment.name);
                        UndoManager.record(skinAttachment);
                        skinAttachment.name = UUID.randomUUID().toString();
                        this.projectActions.treePanel.treeHierarchyHelper.dropItem(null, skinAttachment, placeholder.slot, false);
                        this.projectActions.treePanel.treeHierarchyHelper.finishDrop();
                        placeholder.slot.setCurrentAttachment(wasActive ? currentAttachment : null, true);
                    }
                }
                if (currentAttachment == null) continue;
                originalNames.put(currentAttachment, currentAttachment.name);
                UndoManager.record(currentAttachment);
                currentAttachment.name = UUID.randomUUID().toString();
                this.projectActions.treePanel.treeHierarchyHelper.dropItem(null, currentAttachment, placeholder.slot, false);
                this.projectActions.treePanel.treeHierarchyHelper.finishDrop();
                placeholder.slot.setCurrentAttachment(wasActive ? currentAttachment : null, true);
                Array<AnimationModel> animations = currentAttachment.getActiveSkeleton().animations;
                int animationCount = animations.size;
                for (int animationIndex = 0; animationIndex < animationCount; ++animationIndex) {
                    AnimationModel animation = animations.get(animationIndex);
                    int groupCount = animation.timelineGroups.size;
                    for (int j = 0; j < groupCount; ++j) {
                        TimelineGroupModel timelineGroupModel = animation.timelineGroups.get(j);
                        if (timelineGroupModel.bone != currentAttachment.slot.bone) continue;
                        int timelineCount = timelineGroupModel.timelines.size;
                        for (int k = 0; k < timelineCount; ++k) {
                            TimelineModel timelineModel = timelineGroupModel.timelines.get(k);
                            if (timelineModel.timelineClass != AttachmentTimeline.class || timelineModel.slot != currentAttachment.slot) continue;
                            int keyCount = timelineModel.keys.size;
                            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                                AnimationKey animationKey = timelineModel.keys.get(keyIndex);
                                if (animationKey.attachmentModel != placeholder) continue;
                                UndoManager.record(animationKey);
                                animationKey.attachmentModel = currentAttachment;
                            }
                        }
                    }
                }
            }
        }
        for (ItemTreeNode node : this.selectedNodes) {
            ((AttachmentModel)node.getValue()).delete();
        }
        if (originalNames != null) {
            ObjectMap.Entries<AttachmentModel, String> entries = originalNames.entries();
            for (Entry<AttachmentModel, String> entry : entries) {
                AttachmentModel attachment = entry.key;
                attachment.name = EditorGlobals.uniqueName(entry.value, attachment.getActiveSkeleton().attachments, attachment.slot);
            }
        }
        UndoManager.setBatching(false);
        this.projectActions.uiSelection.clear();
        this.projectActions.treePanel.rebuildAllTrees(true);
        EditorGlobals.actions.clearSelection();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.dopesheet.dopesheet.refresh();
        EditorGlobals.editor.updateAllSkeletons();
    }
}

