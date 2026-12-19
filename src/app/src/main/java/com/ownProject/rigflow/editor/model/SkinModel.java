package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinModel extends DrawOrderModel implements DeletableModel, DuplicatableModel, HierarchyModel, EditorNodeItem, SelectableModel, PostLoadNormalizable, TooltipProvider {
    @ModelField(id=1101, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1102, group="identity")
    public String name;
    @ModelField(id=4101, group="collection")
    public Array<AttachmentModel> attachments = new Array<>();
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public boolean legacyVisible;
    @ModelField(id=1103, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=1104, group="identity")
    public TreeFolderModel folder;
    @ModelField(id=4102, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=4103, group="collection")
    public Array<ConstraintModel> constraints = new Array<>();
    @ModelField(id=9102, group="legacy")
    @Deprecated
    public int legacyId;

    public SkinModel() {
    }

    public SkinModel(SkinModel source, SkeletonModel skeleton) {
        super(source);
        this.skeleton = skeleton;
        this.name = source.name;
        this.exportEnabled = source.exportEnabled;
        skeleton.skinsRoot.addItemInFolderPath(source.folder.getPath(), this, false);
        for (BoneModel sourceBone : source.bones) {
            BoneModel bone = skeleton.findBone(sourceBone.name);
            if (bone == null) continue;
            this.bones.addAll(bone);
        }
        for (ConstraintModel sourceConstraint : source.constraints) {
            ConstraintModel constraint = null;
            if (sourceConstraint instanceof IkConstraintModel) {
                constraint = skeleton.findIkConstraint(sourceConstraint.name);
            } else if (sourceConstraint instanceof TransformConstraintModel) {
                constraint = skeleton.findTransformConstraint(sourceConstraint.name);
            } else if (sourceConstraint instanceof PathConstraintModel) {
                constraint = skeleton.findPathConstraint(sourceConstraint.name);
            }
            if (constraint == null) continue;
            this.constraints.addAll(new ConstraintModel[]{constraint});
        }
    }

    public void copyAttachments(SkinModel source, SkeletonModel skeleton, boolean copyDeformTimelines, boolean skipMeshes) {
        int attachmentCount = source.attachments.size;
        for (int j = 0; j < attachmentCount; ++j) {
            AttachmentModel attachment = source.attachments.get(j);
            if (attachment instanceof MeshAttachmentModel && (skipMeshes || ((MeshAttachmentModel)attachment).isLinkedMesh())) continue;
            if (attachment instanceof SkinPlaceholderModel) {
                throw new RuntimeException();
            }
            AttachmentModel copy = AttachmentModel.copyAttachment(attachment, skeleton);
            this.attachments.add(copy);
            copy.skin = this;
            skeleton.attachments.add(copy);
            if (!copyDeformTimelines || !(attachment instanceof VertexAttachmentModel)) continue;
            MeshAttachmentModel.copyDeformTimelines((VertexAttachmentModel)attachment, (VertexAttachmentModel)copy);
        }
        EditorGlobals.recordAndSort(skeleton.attachments);
    }

    public void copyMeshAttachments(SkinModel source, SkeletonModel skeleton, boolean copyDeformTimelines, boolean asLinkedMeshes, boolean inheritDeform) {
        int attachmentCount = source.attachments.size;
        for (int j = 0; j < attachmentCount; ++j) {
            AttachmentModel attachment = source.attachments.get(j);
            if (!(attachment instanceof MeshAttachmentModel)) continue;
            MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
            if (!asLinkedMeshes && mesh.isUnlinkedMesh()) continue;
            MeshAttachmentModel copy = (MeshAttachmentModel)AttachmentModel.copyAttachment(attachment, skeleton);
            if (asLinkedMeshes) {
                copy.inheritDeform = inheritDeform;
                copy.setParentMesh(mesh.parentMesh != null ? mesh.parentMesh : mesh);
            }
            this.attachments.add(copy);
            copy.skin = this;
            skeleton.attachments.add(copy);
            if (!copyDeformTimelines || copy.inheritDeform) continue;
            MeshAttachmentModel.copyDeformTimelines(mesh, copy);
        }
        EditorGlobals.recordAndSort(skeleton.attachments);
    }

    @Override
    public void normalizeLoaded() {
        if (this.folder == null) {
            this.skeleton.skinsRoot.addItem(this, false);
        }
    }

    @Override
    public void validateLoaded() {
        if (this.name.indexOf('/') != -1) {
            String fullPath = this.folder.getPath() + this.name.replaceAll("^[/\\s]+|[/\\s]+$", "");
            String skinName = EditorGlobals.getFileName(fullPath).trim();
            if (skinName.isEmpty()) {
                skinName = "renamed";
            }
            TreeFolderModel targetFolder = this.skeleton.skinsRoot.findFolderForPath(fullPath);
            if (targetFolder != null) {
                skinName = EditorGlobals.uniqueName(skinName, targetFolder.items, null);
            }
            this.name = skinName;
            this.skeleton.skinsRoot.addItemInFolderPath(EditorGlobals.getParentPath(fullPath), this, false);
            ProjectIO.addWarning("Moved skin to folders (forward slash disallowed): " + EditorGlobals.describeSkin(this));
        }
        if (this.legacyVisible) {
            this.skeleton.setSkinActive(this, true, false);
        }
        for (int j = this.attachments.size - 1; j >= 0; --j) {
            AttachmentModel attachmentModel = this.attachments.get(j);
            if (this.skeleton.attachments.contains(attachmentModel, true)) continue;
            ProjectIO.removeWithWarning(attachmentModel, "Removed skin attachment (invalid skeleton): " + EditorGlobals.describeAttachment(attachmentModel));
            this.attachments.removeIndex(j);
            this.skeleton.attachments.removeValue(attachmentModel, true);
            j = this.attachments.size - 1;
        }
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean resort) {
        this.name = newName;
        if (resort) {
            EditorGlobals.recordAndSort(this.skeleton.skins);
            for (BoneModel bone : this.bones) {
                EditorGlobals.recordAndSort(bone.skins);
            }
            for (ConstraintModel constraintModel : this.constraints) {
                EditorGlobals.recordAndSort(constraintModel.skins);
            }
            EditorGlobals.recordAndSort(this.folder.items);
            ModelUiBridge.markSkinTreesDirty(this.skeleton);
        }
    }

    @Override
    public Array getNameSiblings() {
        return this.folder.items;
    }

    @Override
    public void delete() {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            while (this.attachments.notEmpty()) {
                this.skeleton.deleteAttachment(this.attachments.first(), true, true);
            }
            this.skeleton.deleteSkin(this);
            EditorGlobals.editor.invalidateActiveSkinSkeleton();
            this.folder.removeItem(this);
        }
    }

    @Override
    public Object duplicate(boolean includeKeys) {
        UndoManager.record(this.skeleton.skins);
        UndoManager.record(this.skeleton.attachments);
        SkinModel copy = new SkinModel(this, this.skeleton);
        copy.copyAttachments(this, this.skeleton, false, false);
        copy.copyMeshAttachments(this, this.skeleton, false, false, false);
        copy.name = EditorGlobals.uniqueName(this.name, this.skeleton.skins, null);
        this.skeleton.skins.add(copy);
        EditorGlobals.refreshItemName(copy);
        EditorGlobals.editor.invalidateActiveSkinSkeleton();
        copy.skeleton.setSkinActive(copy, true, true);
        return copy;
    }

    public AttachmentModel findPlaceholderAttachment(SlotModel slot, String placeholderName) {
        for (AttachmentModel attachment : this.attachments) {
            if (attachment.slot != slot || !attachment.skinPlaceholder.name.equals(placeholderName)) continue;
            return attachment;
        }
        return null;
    }

    public boolean hasUnlinkedMesh() {
        for (int j = this.attachments.size - 1; j >= 0; --j) {
            AttachmentModel attachment = this.attachments.get(j);
            if (!(attachment instanceof MeshAttachmentModel) || !((MeshAttachmentModel)attachment).isUnlinkedMesh()) continue;
            return true;
        }
        return false;
    }

    public boolean hasDeformTimelines(boolean checkUnlinked, boolean ignoreUnlinked) {
        int animationCount = this.skeleton.animations.size;
        for (int j = 0; j < animationCount; ++j) {
            AnimationModel animation = this.skeleton.animations.get(j);
            int groupCount = animation.timelineGroups.size;
            for (int k = 0; k < groupCount; ++k) {
                TimelineGroupModel timelineGroupModel = animation.timelineGroups.get(k);
                int timelineCount = timelineGroupModel.timelines.size;
                for (int timelineIndex = 0; timelineIndex < timelineCount; ++timelineIndex) {
                    TimelineModel timeline = timelineGroupModel.timelines.get(timelineIndex);
                    if (timeline.targetAttachment == null || timeline.targetAttachment.skin != this || !(timeline.targetAttachment instanceof MeshAttachmentModel)) continue;
                    MeshAttachmentModel mesh = (MeshAttachmentModel)timeline.targetAttachment;
                    if (mesh.isLinkedMesh()) {
                        if (mesh.inheritDeform) continue;
                        return true;
                    }
                    if (!checkUnlinked) {
                        return true;
                    }
                    if (ignoreUnlinked) continue;
                    return true;
                }
            }
        }
        return false;
    }

    public boolean addConstraint(ConstraintModel constraintModel) {
        if (!constraintModel.skins.contains(this, true)) {
            UndoManager.record(constraintModel.skins);
            constraintModel.skins.add(this);
            EditorGlobals.recordAndSort(constraintModel.skins);
        }
        if (!this.constraints.contains(constraintModel, true)) {
            UndoManager.record(this.constraints);
            this.constraints.add(constraintModel);
            EditorGlobals.recordAndSort(this.constraints);
            return true;
        }
        return false;
    }

    public boolean addBone(BoneModel bone) {
        if (!bone.skins.contains(this, true)) {
            UndoManager.record(bone.skins);
            bone.skins.add(this);
            EditorGlobals.recordAndSort(bone.skins);
        }
        if (!this.bones.contains(bone, true)) {
            UndoManager.record(this.bones);
            this.bones.add(bone);
            EditorGlobals.recordAndSort(this.bones);
            return true;
        }
        return false;
    }

    @Override
    public TreeFolderModel getFolder() {
        return this.folder;
    }

    @Override
    public void setFolder(TreeFolderModel treeFolderModel) {
        if (treeFolderModel == null) {
            throw new IllegalArgumentException("folder cannot be null.");
        }
        this.folder = treeFolderModel;
    }

    @Override
    public String getFullPath() {
        return this.folder.getPath() + this.name;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }

    public String toString() {
        return this.name;
    }
}

