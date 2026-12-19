package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorList;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class ImportAnimationDialog extends EditorDialog {
    SelectBox<SkeletonModel> sourceSkeletonSelectBox;
    private SelectBox<SkeletonModel> targetSkeletonSelectBox;
    EditorList animationList;
    private EditorScrollPane scrollPane;

    public ImportAnimationDialog(Project project) {
        super(EditorGlobals.localize("Import Animation#startcaps"));
        this.setResizable(true);
        this.sourceSkeletonSelectBox = new EditorSelectBox<>(false);
        this.sourceSkeletonSelectBox.setItems(project.skeletons);
        this.sourceSkeletonSelectBox.getItems().reverse();
        this.sourceSkeletonSelectBox.setItems(this.sourceSkeletonSelectBox.getItems());
        this.animationList = new EditorList() {
            @Override
            public String toString(Object item) {
                AnimationModel animation = (AnimationModel)item;
                return animation.getFullPath();
            }
        };
        this.animationList.getSelection().setMultiple(true);
        this.animationList.getSelection().setRequired(true);
        this.scrollPane = new EditorScrollPane(new Container(this.animationList).padRight(5.0f).fill(), "list");
        this.scrollPane.setFlickScroll(false);
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.reserveScrollBarWidth = true;
        this.targetSkeletonSelectBox = new EditorSelectBox<>(false);
        this.targetSkeletonSelectBox.setItems(EditorGlobals.editor.project.skeletons);
        this.targetSkeletonSelectBox.getItems().reverse();
        this.targetSkeletonSelectBox.setItems(this.targetSkeletonSelectBox.getItems());
        Table table = new Table(EditorGlobals.skin);
        table.columnDefaults(0).right().padTop(-1.0f).padBottom(1.0f);
        table.defaults().space(5.0f).left();
        table.add(EditorGlobals.localize("From skeleton:"));
        table.add(this.sourceSkeletonSelectBox);
        table.row();
        table.add(EditorGlobals.localize("Import animation:")).top();
        table.add(this.scrollPane).minHeight(EditorGlobals.buttonHeight);
        table.row();
        table.add(EditorGlobals.localize("To skeleton:"));
        table.add(this.targetSkeletonSelectBox);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padTop(10.0f).padBottom(10.0f);
        this.getContentTable().add(table);
        this.sourceSkeletonSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ImportAnimationDialog.this.animationList.setItems(ImportAnimationDialog.this.sourceSkeletonSelectBox.getSelection().first().animations);
            }
        });
        if (project.skeletons.notEmpty()) {
            this.animationList.setItems(project.skeletons.first().animations);
        }
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.sourceSkeletonSelectBox.getSelectedIndex() == -1) {
            return;
        }
        if (this.animationList.getSelectedIndex() == -1) {
            return;
        }
        if (this.targetSkeletonSelectBox.getSelectedIndex() == -1) {
            return;
        }
        SkeletonModel skeletonModel = this.targetSkeletonSelectBox.getSelection().first();
        UndoManager.beginGroup();
        StringBuilder warnings = new StringBuilder(256);
        ArraySelection<AnimationModel> selection = this.animationList.getSelection();
        for (AnimationModel animation : selection.items()) {
            this.importAnimation(animation, skeletonModel, warnings);
        }
        EditorGlobals.tree.rebuildAllTrees();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
        Object selected = this.animationList.getSelected();
        EditorGlobals.tree.selectItem(selected, true);
        if (warnings.length() == 0) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Animation import complete."));
        } else {
            EditorGlobals.logWarning("Animation imported with warnings:\n" + warnings.toString().trim());
            new MessageDetailsDialog(EditorGlobals.localize("Import warnings"), EditorGlobals.localize("The animation was imported with the following warnings:"), warnings.toString().trim(), true, true).show(EditorGlobals.stage);
        }
    }

    private void importAnimation(AnimationModel source, SkeletonModel target, StringBuilder warnings) {
        String name = source.getFullPath();
        TreeFolderModel folder = target.animationsRoot.findFolderForPath(name);
        if (folder != null) {
            String originalName = name;
            name = folder.getPath() + EditorGlobals.uniqueName(source.name, folder.items, null);
            if (!name.equals(originalName)) {
                warnings.append("An animation with this name already exists: " + originalName + " -> " + name + "\n");
            }
        }
        AnimationModel animationModel = new AnimationModel();
        animationModel.skeleton = target;
        target.animationsRoot.addItemAtPath(name, animationModel, false);
        for (TimelineGroupModel sourceGroup : source.timelineGroups) {
            TimelineGroupModel timelineGroupModel = new TimelineGroupModel();
            timelineGroupModel.animation = animationModel;
            timelineGroupModel.expanded = sourceGroup.expanded;
            if (sourceGroup.bone != null) {
                timelineGroupModel.bone = target.findBone(sourceGroup.bone.name);
                if (timelineGroupModel.bone == null) {
                    warnings.append("Bone not found: " + EditorGlobals.describeTimelineGroup(sourceGroup) + "\n");
                    continue;
                }
            }
            for (TimelineModel sourceTimeline : sourceGroup.timelines) {
                TimelineModel newTimeline = new TimelineModel();
                newTimeline.timelineGroup = timelineGroupModel;
                newTimeline.timelineClass = sourceTimeline.timelineClass;
                if (sourceTimeline.event != null) {
                    newTimeline.event = (EventModel)target.eventsRoot.findItemByPath(sourceTimeline.event.getFullPath());
                    if (newTimeline.event == null) {
                        warnings.append("Event not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                if (sourceTimeline.slot != null) {
                    newTimeline.slot = target.findSlot(sourceTimeline.slot.name);
                    if (newTimeline.slot == null) {
                        warnings.append("Slot not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                if (sourceTimeline.targetAttachment != null) {
                    SkinModel sourceSkin = sourceTimeline.targetAttachment.skin;
                    if (sourceSkin == null) {
                        AttachmentModel targetAttachment = target.findAttachmentModel(newTimeline.slot, sourceTimeline.targetAttachment.name);
                        if (targetAttachment instanceof VertexAttachmentModel) {
                            newTimeline.targetAttachment = (VertexAttachmentModel)targetAttachment;
                        } else {
                            warnings.append("Attachment does not support deform: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                            continue;
                        }
                    } else {
                        SkinModel skinModel = (SkinModel)target.skinsRoot.findItemByPath(sourceSkin.getFullPath());
                        if (skinModel == null) {
                            warnings.append("Skin for deform attachment not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                            continue;
                        }
                        AttachmentModel targetItem = skinModel.findPlaceholderAttachment(newTimeline.slot, sourceTimeline.targetAttachment.skinPlaceholder.name);
                        if (targetItem instanceof VertexAttachmentModel) {
                            newTimeline.targetAttachment = (VertexAttachmentModel)targetItem;
                        } else {
                            warnings.append("Attachment does not support deform: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                            continue;
                        }
                    }
                    if (newTimeline.targetAttachment == null) {
                        warnings.append("Deform attachment not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                    if (newTimeline.targetAttachment.vertices.size != sourceTimeline.targetAttachment.vertices.size) {
                        warnings.append("Deform key has wrong number of mesh vertices: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                if (sourceTimeline.ikConstraint != null) {
                    newTimeline.ikConstraint = target.findIkConstraint(sourceTimeline.ikConstraint.name);
                    if (newTimeline.ikConstraint == null) {
                        warnings.append("IK constraint not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                if (sourceTimeline.transformConstraint != null) {
                    newTimeline.transformConstraint = target.findTransformConstraint(sourceTimeline.transformConstraint.name);
                    if (newTimeline.transformConstraint == null) {
                        warnings.append("Transform constraint not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                if (sourceTimeline.pathConstraint != null) {
                    newTimeline.pathConstraint = target.findPathConstraint(sourceTimeline.pathConstraint.name);
                    if (newTimeline.pathConstraint == null) {
                        warnings.append("Path constraint not found: " + EditorGlobals.describeTimeline(sourceTimeline) + "\n");
                        continue;
                    }
                }
                for (AnimationKey animationKey : sourceTimeline.keys) {
                    if (animationKey.drawOrderOffsets != null) {
                        boolean hasMissingSlot = false;
                        for (SkeletonSlotLookup skeletonSlotLookup : animationKey.drawOrderOffsets) {
                            if (timelineGroupModel.animation.skeleton.findSlot(skeletonSlotLookup.slotModel.name) != null) continue;
                            warnings.append("Draw order key in " + EditorGlobals.describeTimeline(sourceTimeline) + ", slot not found: " + EditorGlobals.describeSlot(skeletonSlotLookup.slotModel) + "\n");
                            hasMissingSlot = true;
                        }
                        if (hasMissingSlot) continue;
                    }
                    if (animationKey.attachmentModel != null) {
                        SlotModel slotModel = target.findSlot(animationKey.attachmentModel.slot.name);
                        if (slotModel == null) {
                            warnings.append("Attachment key in " + EditorGlobals.describeTimeline(sourceTimeline) + ", slot not found: " + EditorGlobals.describeSlot(animationKey.attachmentModel.slot) + "\n");
                            continue;
                        }
                        if (target.findAttachmentModel(slotModel, animationKey.attachmentModel.name) == null) {
                            warnings.append("Attachment key in " + EditorGlobals.describeTimeline(sourceTimeline) + ", attachment not found: " + EditorGlobals.describeAttachment(animationKey.attachmentModel) + "\n");
                            continue;
                        }
                    }
                    AnimationKey copiedKey = new AnimationKey(animationKey, timelineGroupModel, newTimeline);
                    newTimeline.insertKey(copiedKey, false);
                }
                if (!newTimeline.keys.notEmpty()) continue;
                timelineGroupModel.timelines.add(newTimeline);
                timelineGroupModel.rebuildSummaryKeys();
            }
            if (!timelineGroupModel.timelines.notEmpty()) continue;
            animationModel.timelineGroups.add(timelineGroupModel);
        }
        animationModel.summaryGroup.rebuildAllSummaryKeys();
        animationModel.setSelected(true);
        UndoManager.record(target.animations);
        target.animations.add(animationModel);
        EditorGlobals.refreshItemName(animationModel);
        EditorGlobals.ui.markAnimationTreesDirty(target);
        EditorGlobals.ui.markSkinTreesDirty(target);
    }
}

