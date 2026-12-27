package org.rigflow.editor.model;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.audio.ui.AudioFileItem;
import org.rigflow.editor.images.ImageFileItem;
import org.rigflow.editor.preview.PreviewAnimationState;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectIO;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.SkeletonData;
import org.rigflow.editor.runtime.Skin;
import org.rigflow.editor.runtime.Slot;
import org.rigflow.editor.runtime.attachment.Attachment;
import org.rigflow.editor.tree.SkeletonAudioTreeNode;
import org.rigflow.editor.tree.SkeletonImagesTreeNode;
import org.rigflow.editor.ui.tooltip.TooltipProvider;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.editor.utils.PathUtils;
import java.io.File;
import java.nio.file.Path;
import java.util.function.Predicate;

public final class SkeletonModel extends DrawOrderModel implements DeletableModel, DuplicatableModel, EditorNodeItem, SelectableModel, PostLoadNormalizable, TooltipProvider {
    @ModelField(id=1101, group="identity")
    public Project project;
    @ModelField(id=1102, group="identity")
    public String name;
    @ModelField(id=1103, group="identity")
    public boolean visible = true;
    @ModelField(id=1104, group="identity")
    public String imagesPath = "";
    @ModelField(id=4101, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public Array<SlotModel> legacySkins;
    @ModelField(id=4102, group="collection")
    public Array<AttachmentModel> attachments = new Array<>();
    @ModelField(id=4103, group="collection")
    public Array<AnimationModel> animations = new Array<>();
    @ModelField(id=4104, group="collection")
    public Array<SkinModel> skins = new Array<>();
    @ModelField(id=9102, group="legacy")
    @Deprecated
    public boolean legacyFlag1;
    @ModelField(id=4105, group="collection")
    public Array<EventModel> events = new Array<>();
    @ModelField(id=9103, group="legacy")
    @Deprecated
    public boolean legacyFlag2;
    @ModelField(id=9104, group="legacy")
    @Deprecated
    public boolean legacyFlag3;
    @ModelField(id=4106, group="collection")
    public Array<SlotModel> slots = new Array<>();
    @ModelField(id=4107, group="collection")
    public Array<SlotModel> drawOrder = new Array<>();
    @ModelField(id=9105, group="legacy")
    @Deprecated
    public boolean legacyFlag4;
    @ModelField(id=4108, group="collection")
    public Array<IkConstraintModel> ikConstraints = new Array<>();
    @ModelField(id=9106, group="legacy")
    @Deprecated
    public boolean legacyFlag5;
    @ModelField(id=9107, group="legacy")
    @Deprecated
    public boolean legacyFlag6;
    @ModelField(id=9108, group="legacy")
    @Deprecated
    public boolean legacyAnimateMode;
    @ModelField(id=9109, group="legacy")
    @Deprecated
    public boolean legacyFlag7;
    @ModelField(id=9110, group="legacy")
    @Deprecated
    public boolean legacyFlag8;
    @ModelField(id=4109, group="collection")
    public Array<TransformConstraintModel> transformConstraints = new Array<>();
    @ModelField(id=4110, group="collection")
    public Array<PathConstraintModel> pathConstraints = new Array<>();
    @ModelField(id=1105, group="identity")
    public float[] boundsData;
    @ModelField(id=4111, group="collection")
    public Array<ConstraintModel> constraints = new Array<>();
    @ModelField(id=1106, group="identity")
    public TreeFolderNodeModel slotsNode = new TreeFolderNodeModel();
    @ModelField(id=1107, group="identity")
    public TreeFolderNodeModel attachmentsNode = new TreeFolderNodeModel();
    @ModelField(id=1108, group="identity")
    public TreeFolderNodeModel constraintsNode = new TreeFolderNodeModel();
    @ModelField(id=1109, group="identity")
    public TreeFolderNodeModel drawOrderNode = new TreeFolderNodeModel();
    @ModelField(id=1110, group="identity")
    public TreeFolderNodeModel skinsNode = new TreeFolderNodeModel();
    @ModelField(id=1111, group="identity")
    public TreeFolderNodeModel animationsNode = new TreeFolderNodeModel();
    @ModelField(id=1112, group="identity")
    public TreeFolderNodeModel eventsNode = new TreeFolderNodeModel();
    @ModelField(id=1113, group="identity")
    public SkinModel skin;
    @ModelField(id=1114, group="identity")
    public String audioPath = "";
    @ModelField(id=1115, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=4112, group="collection")
    public Array pinnedSkins = new Array();
    @ModelField(id=1116, group="identity")
    public TreeFolderModel animationsRoot = TreeFolderModel.createRoot(this, this.animationsNode);
    @ModelField(id=1117, group="identity")
    public TreeFolderModel skinsRoot = TreeFolderModel.createRoot(this, this.skinsNode);
    @ModelField(id=1118, group="identity")
    public TreeFolderModel eventsRoot = TreeFolderModel.createRoot(this, this.eventsNode);
    @ModelField(id=9111, group="legacy")
    @Deprecated
    public int legacyId;
    public SkeletonImagesTreeNode imagesNode;
    public SkeletonAudioTreeNode audioNode;
    public final SkeletonData skeletonData = new SkeletonData();
    public final Skin defaultSkin = new Skin("default");
    public final Skeleton runtimeSkeleton = new Skeleton(this.skeletonData);
    public final Skeleton previewSkeleton = new Skeleton(this.skeletonData);
    final Array<Slot> runtimeDrawOrder = new Array<>();
    final Array<Slot> previewDrawOrder = new Array<>();
    final Array<ImageFileItem> loadedImagesSnapshot = new Array<>();
    public final Array<ImageFileItem> loadedImages = new Array<>();
    public boolean unloadingImages;
    public ImageFileItem tooltipImage;
    final Array<AudioFileItem> loadedAudioSnapshot = new Array<>();
    public final Array<AudioFileItem> loadedAudio = new Array<>();
    public SkinModel playbackSkin;
    public SkinModel previousSkin;
    public final Array<SkinModel> pinnedSkinsBackup = new Array<>();
    public AnimationModel playbackAnimation;
    public AnimationModel playbackAudioAnimation;
    public Array<TimelineGroupModel> savedTimelineGroups;
    public int boneUpdateCount;
    public boolean updatingWorldTransform;
    final Array<Attachment> tempDrawOrder = new Array<>();
    public final PreviewAnimationState animationState = new PreviewAnimationState();
    public final Array<AnimationModel> previewTracks = new Array<>();
    public final Array<Object> expandedAnimationFolders = new Array<>();
    public final Array<Object> expandedSkinFolders = new Array<>();
    public final Array<Object> expandedEventFolders = new Array<>();
    public TreeFolderModel pinnedSkinsRoot = TreeFolderModel.createRoot(this, null);

    private static boolean isInteractiveEditor() {
        try {
            return EditorGlobals.commandLine != null && !EditorGlobals.commandLine.headless;
        } catch (NoClassDefFoundError ignored) {
            return false;
        }
    }

    private static void countReadSkeletonSafe() {
        try {
            ProjectIO.countReadSkeleton();
        } catch (NoClassDefFoundError ignored) {
            // Standalone rigflow-runtime.jar omits editor-only IO helpers.
        }
    }

    public SkeletonModel() {
        this.pinnedSkinsRoot.items = this.pinnedSkins;
        if (isInteractiveEditor()) {
            this.imagesNode = new SkeletonImagesTreeNode(this);
            this.audioNode = new SkeletonAudioTreeNode(this);
        }
        countReadSkeletonSafe();
    }

    public SkeletonModel(SkeletonModel source, Project project) {
        super(source);
        this.pinnedSkinsRoot.items = this.pinnedSkins;
        if (isInteractiveEditor()) {
            this.imagesNode = new SkeletonImagesTreeNode(this);
            this.audioNode = new SkeletonAudioTreeNode(this);
        }
        this.project = project;
        this.name = source.name;
        this.visible = source.visible;
        FileHandle imagesFolder = EditorGlobals.editor.headlessFlag ? null : source.imagesNode.getFile();
        this.imagesPath = imagesFolder == null ? "" : imagesFolder.path();
        this.makeImagesPathRelative();
        FileHandle audioFolder = EditorGlobals.editor.headlessFlag ? null : source.audioNode.getFile();
        this.audioPath = audioFolder == null ? "" : audioFolder.path();
        this.makeAudioPathRelative();
        this.exportEnabled = source.exportEnabled;
        for (BoneModel sourceBone : source.bones) {
            BoneModel parent = null;
            if (sourceBone.parent != null) {
                parent = this.findBone(sourceBone.parent.name);
                if (parent == null) {
                    throw new RuntimeException("Parent bone not found: " + sourceBone.parent.name);
                }
            }
            this.addBone(new BoneModel(sourceBone, this, parent));
        }
        for (SlotModel sourceSlot : source.slots) {
            this.slots.add(new SlotModel(sourceSlot, this));
        }
        this.drawOrder.addAll(this.slots);
        for (AttachmentModel sourceAttachment : source.attachments) {
            if (sourceAttachment.hasSkinPlaceholder() || EditorGlobals.isLinkedMeshAttachment(sourceAttachment)) continue;
            this.attachments.add(AttachmentModel.copyAttachment(sourceAttachment, this));
        }
        int skinCount = source.skins.size;
        for (int j = 0; j < skinCount; ++j) {
            SkinModel sourceSkin = source.skins.get(j);
            SkinModel skinCopy = new SkinModel(sourceSkin, this);
            this.skins.add(skinCopy);
            skinCopy.copyAttachments(sourceSkin, this, false, false);
            if (source.pinnedSkins.contains(sourceSkin, true)) {
                this.pinnedSkins.add(skinCopy);
            }
            if (source.skin == sourceSkin) {
                this.skin = skinCopy;
            }
        }
        for (AttachmentModel sourceAttachment : source.attachments) {
            if (sourceAttachment.hasSkinPlaceholder() || !(sourceAttachment instanceof MeshAttachmentModel) || ((MeshAttachmentModel)sourceAttachment).isUnlinkedMesh()) continue;
            this.attachments.add(AttachmentModel.copyAttachment(sourceAttachment, this));
        }
        skinCount = source.skins.size;
        for (int j = 0; j < skinCount; ++j) {
            SkinModel sourceSkin = source.skins.get(j);
            this.skins.get(j).copyMeshAttachments(sourceSkin, this, false, false, false);
        }
        int slotCount = this.slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slotModel = this.slots.get(j);
            SlotModel sourceSlot = source.slots.get(j);
            slotModel.activeAttachment = sourceSlot.activeAttachment == null ? null : this.findAttachmentModel(slotModel, sourceSlot.activeAttachment.name);
            slotModel.animateAttachment = sourceSlot.animateAttachment == null ? null : this.findAttachmentModel(slotModel, sourceSlot.animateAttachment.name);
        }
        for (SkinModel skin : this.skins) {
            for (BoneModel bone : skin.bones) {
                bone.skins.add(skin);
            }
        }
        for (EventModel event : source.events) {
            this.events.add(new EventModel(event, this));
        }
        for (IkConstraintModel ikConstraint : source.ikConstraints) {
            this.ikConstraints.add(new IkConstraintModel(ikConstraint, this));
        }
        for (TransformConstraintModel transformConstraint : source.transformConstraints) {
            this.transformConstraints.add(new TransformConstraintModel(transformConstraint, this));
        }
        for (PathConstraintModel pathConstraint : source.pathConstraints) {
            this.pathConstraints.add(new PathConstraintModel(pathConstraint, this));
        }
        int constraintCount = source.constraints.size;
        for (int j = 0; j < constraintCount; ++j) {
            ConstraintModel constraintModel = source.constraints.get(j);
            if (constraintModel instanceof IkConstraintModel) {
                this.constraints.add(this.ikConstraints.get(source.ikConstraints.indexOf((IkConstraintModel)constraintModel, true)));
            } else if (constraintModel instanceof TransformConstraintModel) {
                this.constraints.add(this.transformConstraints.get(source.transformConstraints.indexOf((TransformConstraintModel)constraintModel, true)));
            } else if (constraintModel instanceof PathConstraintModel) {
                this.constraints.add(this.pathConstraints.get(source.pathConstraints.indexOf((PathConstraintModel)constraintModel, true)));
            }
        }
        // The skins are copied before the constraints, so their constraint lists are filled here.
        for (int j = 0; j < skinCount; ++j) {
            SkinModel skinCopy = this.skins.get(j);
            for (ConstraintModel sourceConstraint : source.skins.get(j).constraints) {
                ConstraintModel constraintCopy = this.findCopiedConstraint(source, sourceConstraint);
                if (!skinCopy.constraints.contains(constraintCopy, true)) {
                    skinCopy.constraints.add(constraintCopy);
                }
            }
        }
        for (AnimationModel animation : source.animations) {
            this.animations.add(new AnimationModel(animation, this));
        }
        if (!EditorGlobals.commandLine.headless) {
            this.imagesNode.updateWidgets();
            this.audioNode.updateWidgets();
        }
        this.setToSetupPose();
    }

    /** The copy in this skeleton of a constraint of the skeleton it was copied from: same kind, same index. */
    private ConstraintModel findCopiedConstraint(SkeletonModel source, ConstraintModel sourceConstraint) {
        if (sourceConstraint instanceof IkConstraintModel) {
            return this.ikConstraints.get(source.ikConstraints.indexOf((IkConstraintModel)sourceConstraint, true));
        }
        if (sourceConstraint instanceof TransformConstraintModel) {
            return this.transformConstraints.get(source.transformConstraints.indexOf((TransformConstraintModel)sourceConstraint, true));
        }
        return this.pathConstraints.get(source.pathConstraints.indexOf((PathConstraintModel)sourceConstraint, true));
    }

    public void addBone(BoneModel bone) {
        bone.index = this.bones.size;
        this.bones.add(bone);
    }

    @Override
    public void normalizeLoaded() {
        SkeletonNormalizer.normalizeLoaded(this);
    }

    @Override
    public void validateLoaded() {
        SkeletonNormalizer.validateLoaded(this);
    }

    public void updateBoundsInSetupMode() {
        if (!EditorGlobals.editor.headlessFlag && !EditorGlobals.editor.animateMode) {
            this.updateBounds();
        }
    }

    public void updateBounds() {
        this.boundsData = EditorGlobals.editor.computeSelectionBounds(Array.with(this), false, true, true, false, false, true);
    }

    public void makeImagesPathRelative() {
        if (this.project.filePath == null) {
            return;
        }
        String projectDir = EditorGlobals.canonicalPath(new File(this.project.filePath).getParentFile());
        FileHandle file = new FileHandle(projectDir).child(this.imagesPath);
        if (!file.exists() && !(file = new FileHandle(EditorGlobals.canonicalPath(new File(this.imagesPath)))).exists()) {
            return;
        }
        this.imagesPath = PathUtils.toRelativePath(projectDir, EditorGlobals.canonicalPath(file.file()), true);
    }

    /**
     * The folder that attachment pictures are in, or null when none is known. An opened project keeps {@link #imagesPath}
     * relative to the project file, so the folder does not depend on where the program was started from.
     */
    public Path imagesFolder() {
        Path named = this.imagesPath != null && !this.imagesPath.isBlank() ? Path.of(this.imagesPath) : null;
        if (this.project == null || this.project.filePath == null) {
            return named;
        }
        Path projectFolder = Path.of(this.project.filePath).getParent();
        return named != null ? projectFolder.resolve(named) : projectFolder;
    }

    public void makeAudioPathRelative() {
        if (this.project.filePath == null) {
            return;
        }
        String projectDir = new File(this.project.filePath).getParentFile().getAbsolutePath();
        FileHandle file = new FileHandle(projectDir).child(this.audioPath);
        if (!file.exists() && !(file = new FileHandle(new File(this.audioPath).getAbsolutePath())).exists()) {
            return;
        }
        this.audioPath = PathUtils.toRelativePath(projectDir, file.file().getAbsolutePath(), true);
    }

    public void unloadResources() {
        SkeletonRuntimeSynchronizer.unloadResources(this);
    }

    public void unloadFileItems() {
        SkeletonRuntimeSynchronizer.unloadFileItems(this);
    }

    public void setToSetupPose() {
        SkeletonRuntimeSynchronizer.setToSetupPose(this);
    }

    public Array<SlotModel> getActiveDrawOrder() {
        return EditorGlobals.editor.animateMode ? this.drawOrder : this.slots;
    }

    public void sortBones() {
        SkeletonRuntimeSynchronizer.sortBones(this);
    }

    public void updateWorldTransform() {
        SkeletonRuntimeSynchronizer.updateWorldTransform(this);
    }

    public void updateRuntimeSkeleton(boolean updateAllAttachments, boolean resortBones) {
        SkeletonRuntimeSynchronizer.updateRuntimeSkeleton(this, updateAllAttachments, resortBones);
    }

    public void updateAudioSources(AnimationModel animation) {
        SkeletonRuntimeSynchronizer.updateAudioSources(this, animation);
    }

    public BoneModel findBone(String name) {
        Object[] items = this.bones.items;
        int count = this.bones.size;
        for (int j = 0; j < count; ++j) {
            BoneModel bone = (BoneModel)items[j];
            if (!bone.name.equals(name)) continue;
            return bone;
        }
        return null;
    }

    public IkConstraintModel findIkConstraint(String name) {
        Object[] items = this.ikConstraints.items;
        int count = this.ikConstraints.size;
        for (int j = 0; j < count; ++j) {
            IkConstraintModel ikConstraint = (IkConstraintModel)items[j];
            if (!ikConstraint.name.equals(name)) continue;
            return ikConstraint;
        }
        return null;
    }

    public TransformConstraintModel findTransformConstraint(String name) {
        Object[] items = this.transformConstraints.items;
        int count = this.transformConstraints.size;
        for (int j = 0; j < count; ++j) {
            TransformConstraintModel transformConstraint = (TransformConstraintModel)items[j];
            if (!transformConstraint.name.equals(name)) continue;
            return transformConstraint;
        }
        return null;
    }

    public PathConstraintModel findPathConstraint(String name) {
        Object[] items = this.pathConstraints.items;
        int count = this.pathConstraints.size;
        for (int j = 0; j < count; ++j) {
            PathConstraintModel pathConstraint = (PathConstraintModel)items[j];
            if (!pathConstraint.name.equals(name)) continue;
            return pathConstraint;
        }
        return null;
    }

    public SlotModel findSlot(String name) {
        Object[] items = this.slots.items;
        int count = this.slots.size;
        for (int j = 0; j < count; ++j) {
            SlotModel slot = (SlotModel)items[j];
            if (!slot.name.equals(name)) continue;
            return slot;
        }
        return null;
    }

    public int findSlotIndex(String name) {
        Object[] items = this.slots.items;
        int count = this.slots.size;
        for (int j = 0; j < count; ++j) {
            SlotModel slot = (SlotModel)items[j];
            if (!slot.name.equals(name)) continue;
            return j;
        }
        return -1;
    }

    public int getSlotIndex(SlotModel slot) {
        int index = this.slots.indexOf(slot, true);
        if (index == -1) {
            throw new RuntimeException("Slot " + EditorGlobals.describeSlot(slot) + " not found in skeleton: " + this.name);
        }
        return index;
    }

    public AttachmentModel findAttachmentModel(SlotModel slot, String name) {
        Object[] items = this.attachments.items;
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)items[j];
            if (attachment.slot != slot || !attachment.name.equals(name) || attachment.hasSkinPlaceholder()) continue;
            return attachment;
        }
        return null;
    }

    /**
     * The skin placeholder of the slot with this name. A slot can also hold an attachment of the same name outside any
     * placeholder (an attachment of the default skin and a placeholder for the other skins), which findAttachmentModel
     * may return first.
     */
    public SkinPlaceholderModel findSkinPlaceholder(SlotModel slot, String name) {
        Object[] items = this.attachments.items;
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)items[j];
            if (attachment.slot == slot && attachment instanceof SkinPlaceholderModel && attachment.name.equals(name)) return (SkinPlaceholderModel)attachment;
        }
        return null;
    }

    /** The attachment of the slot with this name that is neither a skin placeholder nor in one (see findSkinPlaceholder). */
    public AttachmentModel findPlainAttachment(SlotModel slot, String name) {
        Object[] items = this.attachments.items;
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)items[j];
            if (attachment.slot == slot && !attachment.isSkinPlaceholder() && !attachment.hasSkinPlaceholder() && attachment.name.equals(name)) return attachment;
        }
        return null;
    }

    public AttachmentModel findAttachmentModel(SlotModel slot, String name, SkinPlaceholderModel skinPlaceholderModel, SkinModel skinModel) {
        String placeholderName = skinPlaceholderModel != null ? skinPlaceholderModel.name : null;
        Object[] items = this.attachments.items;
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)items[j];
            if (attachment.slot != slot || !attachment.name.equals(name) || (placeholderName == null ? attachment.skinPlaceholder != null : attachment.skinPlaceholder == null || !attachment.skinPlaceholder.name.equals(placeholderName) || attachment.skin != skinModel)) continue;
            return attachment;
        }
        return null;
    }

    public AnimationModel getSelectedAnimation(boolean onlyIfVisible) {
        if (onlyIfVisible && !this.visible) {
            return null;
        }
        Object[] items = this.animations.items;
        int count = this.animations.size;
        for (int j = 0; j < count; ++j) {
            AnimationModel animation = (AnimationModel)items[j];
            if (!animation.selected) continue;
            return animation;
        }
        return null;
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String name, boolean sort) {
        this.name = name;
        if (sort) {
            EditorGlobals.recordAndSort(this.project.skeletons);
        }
    }

    @Override
    public Array getNameSiblings() {
        return this.project.skeletons;
    }

    @Override
    public void delete() {
        this.unloadResources();
        UndoManager.record(EditorGlobals.editor.project.skeletons);
        EditorGlobals.editor.project.skeletons.removeValue(this, true);
        Array[] nodeArrays = EditorGlobals.editor.project.storedSelections;
        for (int idx = 0; idx < nodeArrays.length; ++idx) {
            Array<?> nodes = nodeArrays[idx];
            if (nodes == null) continue;
            for (Object node : nodes) {
                if (!(node instanceof EditorNodeItem) || ((EditorNodeItem)node).getActiveSkeleton() != this) continue;
                nodeArrays[idx] = null;
            }
        }
        EditorGlobals.editor.invalidateActiveSkeleton();
        EditorGlobals.editor.invalidateActiveSkinSkeleton();
    }

    @Override
    public Object duplicate(boolean includeChildren) {
        SkeletonModel copy = new SkeletonModel(this, this.project);
        copy.name = EditorGlobals.uniqueName(this.name, this.project.skeletons, null);
        UndoManager.record(this.project.skeletons);
        int index = this.project.skeletons.indexOf(this, true);
        if (index == -1) {
            throw new RuntimeException("Skeleton not found: " + this.name);
        }
        this.project.skeletons.insert(index, copy);
        return copy;
    }

    public String toString() {
        return this.name;
    }

    public void deleteAttachment(AttachmentModel attachment, boolean deleteLinkedMeshes, boolean warnLinkedMeshes) {
        SkeletonDeletionService.deleteAttachment(this, attachment, deleteLinkedMeshes, warnLinkedMeshes);
    }

    public boolean removeAttachmentKeys(AttachmentModel attachment, boolean removeTargetTimelines) {
        return SkeletonDeletionService.removeAttachmentKeys(this, attachment, removeTargetTimelines);
    }

    public void deleteSkin(SkinModel skin) {
        SkeletonDeletionService.deleteSkin(this, skin);
    }

    public void deleteIkConstraint(IkConstraintModel ikConstraint) {
        SkeletonDeletionService.deleteIkConstraint(this, ikConstraint);
    }

    public boolean removeTimelinesMatching(Predicate<TimelineModel> predicate, boolean rebuildDopesheet) {
        return SkeletonDeletionService.removeTimelinesMatching(this, predicate, rebuildDopesheet);
    }

    public void removeIkConstraintTimelines(IkConstraintModel ikConstraint) {
        SkeletonDeletionService.removeIkConstraintTimelines(this, ikConstraint);
    }

    public void deleteTransformConstraint(TransformConstraintModel transformConstraint) {
        SkeletonDeletionService.deleteTransformConstraint(this, transformConstraint);
    }

    public void removeTransformConstraintTimelines(TransformConstraintModel transformConstraint) {
        SkeletonDeletionService.removeTransformConstraintTimelines(this, transformConstraint);
    }

    public void deletePathConstraint(PathConstraintModel pathConstraint) {
        SkeletonDeletionService.deletePathConstraint(this, pathConstraint);
    }

    public void removePathConstraintTimelines(PathConstraintModel pathConstraint) {
        SkeletonDeletionService.removePathConstraintTimelines(this, pathConstraint);
    }

    public void replaceAttachment(AttachmentModel oldAttachment, AttachmentModel newAttachment) {
        SkeletonDeletionService.replaceAttachment(this, oldAttachment, newAttachment);
    }

    public int deleteBone(BoneModel bone, int deletedCount) {
        return SkeletonDeletionService.deleteBone(this, bone, deletedCount);
    }

    public int deleteBoneRecursive(BoneModel bone, int deletedCount, ObjectSet<AnimationModel> affectedAnimations) {
        return SkeletonDeletionService.deleteBoneRecursive(this, bone, deletedCount, affectedAnimations);
    }

    public void deleteSlot(SlotModel slot, boolean deleteLinkedMeshes) {
        SkeletonDeletionService.deleteSlot(this, slot, deleteLinkedMeshes);
    }

    public void updateDrawOrderKeys(Array<SlotModel> previousSlots, Array<SlotModel> movedSlots) {
        SkeletonDeletionService.updateDrawOrderKeys(this, previousSlots, movedSlots);
    }

    public void computeConstraintOrder(Array<ConstraintModel> order) {
        ConstraintOrderSolver.computeConstraintOrder(this, order);
    }

    public int getActiveConstraintIndex(ConstraintModel constraint) {
        return ConstraintOrderSolver.getActiveConstraintIndex(this, constraint);
    }

    public void insertConstraint(ConstraintModel constraint) {
        ConstraintOrderSolver.insertConstraint(this, constraint);
    }

    public void setSkinActive(SkinModel skin, boolean active, boolean recordUndo) {
        if (recordUndo) {
            UndoManager.record(this);
        }
        if (active) {
            this.skin = skin;
        } else if (this.skin == skin) {
            this.skin = null;
        }
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this;
    }

    public void syncFromRuntime() {
        SkeletonRuntimeSynchronizer.syncFromRuntime(this);
    }
}

