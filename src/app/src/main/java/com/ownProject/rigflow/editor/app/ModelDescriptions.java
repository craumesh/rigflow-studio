package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EditorNodeItem;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

/** Model naming, uniqueness, tree lookups, and human-readable warning/log descriptions. */
public final class ModelDescriptions {
    private ModelDescriptions() {
    }

    public static String uniqueName(String name, Array<? extends SelectableModel> existing, SlotModel slot) {
        name = name.trim();
        if (isNameUnique(name, existing, slot)) {
            return name;
        }
        int digitsStart = -1;
        for (int i = name.length() - 1; i >= 0; i--) {
            char ch = name.charAt(i);
            if (ch < '0' || ch > '9') {
                break;
            }
            digitsStart = i;
        }
        long suffix = 2L;
        if (digitsStart != -1) {
            try {
                suffix = Long.parseLong(name.substring(digitsStart));
                name = name.substring(0, digitsStart);
            }
            catch (NumberFormatException ignored) {
                // too many digits for a long: keep them in the name and count from 2
            }
        }
        String candidate;
        do {
            candidate = name + suffix;
            ++suffix;
        } while (!isNameUnique(candidate, existing, slot));
        return candidate;
    }

    private static boolean isNameUnique(String name, Array<? extends NamedItem> existing, SlotModel slot) {
        for (NamedItem item : existing) {
            if (item instanceof AttachmentModel) {
                AttachmentModel attachment = (AttachmentModel)item;
                if (attachment.slot != slot || attachment.hasSkinPlaceholder()) continue;
            }
            if (!item.getItemName().equals(name)) continue;
            return false;
        }
        return true;
    }

    public static void recordAndSort(Array<? extends NamedItem> array) {
        UndoManager.record(array);
        EditorGlobals.sort.sort(array, ModelComparator.naturalNameComparator);
    }

    public static void refreshItemName(SelectableModel selectableModel) {
        selectableModel.setItemName(selectableModel.getItemName(), true);
    }

    public static SkeletonModel findParentSkeleton(ItemTreeNode itemTreeNode) {
        while (itemTreeNode != null) {
            Object value = itemTreeNode.getValue();
            if (value instanceof SkeletonModel) {
                return (SkeletonModel)value;
            }
            itemTreeNode = (ItemTreeNode)itemTreeNode.getParent();
        }
        return null;
    }

    public static SkeletonModel getActiveSkeleton(Object item) {
        return item instanceof EditorNodeItem ? ((EditorNodeItem)item).getActiveSkeleton() : null;
    }

    public static boolean isLinkedMeshAttachment(AttachmentModel attachment) {
        return attachment instanceof MeshAttachmentModel && ((MeshAttachmentModel)attachment).isLinkedMesh();
    }

    public static VertexAttachmentModel getSourceAttachment(VertexAttachmentModel attachment) {
        if (attachment instanceof MeshAttachmentModel) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
            return mesh.isLinkedMesh() ? mesh.parentMesh : attachment;
        }
        return attachment;
    }

    private static boolean shouldShowSkeletonName(EditorNodeItem item) {
        SkeletonModel skeleton = item.getActiveSkeleton();
        if (skeleton == null) {
            return false;
        }
        if (skeleton.project == null) {
            return false;
        }
        if (skeleton.project.skeletons == null) {
            return false;
        }
        return skeleton.project.skeletons.size > 1 || skeleton.project == EditorGlobals.editor.project || ProjectIO.readsProjectOfSkeletons(skeleton.project);
    }

    private static String getDisplayName(NamedItem namedItem) {
        if (namedItem == null) {
            return "<null>";
        }
        return namedItem instanceof HierarchyModel ? ((HierarchyModel)namedItem).getFullPath() : namedItem.getItemName();
    }

    public static String describeFolder(TreeFolderModel treeFolderModel) {
        if (treeFolderModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (shouldShowSkeletonName(treeFolderModel)) {
            builder.append("folder: ");
            builder.append(getDisplayName(treeFolderModel));
            builder.append(", skeleton: ");
            builder.append(getDisplayName(treeFolderModel.skeleton));
        } else {
            builder.append(getDisplayName(treeFolderModel));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeBone(BoneModel bone) {
        if (bone == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (shouldShowSkeletonName(bone)) {
            builder.append("bone: ");
            builder.append(getDisplayName(bone));
            builder.append(", skeleton: ");
            builder.append(getDisplayName(bone.skeleton));
        } else {
            builder.append(getDisplayName(bone));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeSlot(SlotModel slotModel) {
        if (slotModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (slotModel.bone == null) {
            if (shouldShowSkeletonName(slotModel)) {
                builder.append("slot: ");
                builder.append(getDisplayName(slotModel));
                builder.append(", skeleton: ");
                builder.append(getDisplayName(slotModel.skeleton));
            } else {
                builder.append(getDisplayName(slotModel));
            }
        } else {
            builder.append("slot: ");
            builder.append(getDisplayName(slotModel));
            builder.append(", bone: ");
            builder.append(getDisplayName(slotModel.bone));
            if (shouldShowSkeletonName(slotModel)) {
                builder.append(", skeleton: ");
                builder.append(getDisplayName(slotModel.skeleton));
            }
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeAttachment(AttachmentModel attachment) {
        if (attachment == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        builder.append(attachment.getTypeName());
        builder.append(": ");
        builder.append(getDisplayName(attachment));
        if (isLinkedMeshAttachment(attachment)) {
            builder.append(", source: ");
            builder.append(getDisplayName(((MeshAttachmentModel)attachment).parentMesh));
        }
        if (attachment.getActiveSkeleton() == null) {
            builder.append(", skeleton: <null>");
        } else if (shouldShowSkeletonName(attachment)) {
            builder.append(", skeleton: ");
            builder.append(getDisplayName(attachment.getActiveSkeleton()));
        }
        builder.append(", slot: ");
        builder.append(getDisplayName(attachment.slot));
        if (attachment.hasSkinPlaceholder()) {
            builder.append(", placeholder: ");
            builder.append(getDisplayName(attachment.skinPlaceholder));
            builder.append(", skin: ");
            builder.append(getDisplayName(attachment.skin));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeConstraint(ConstraintModel constraintModel) {
        if (constraintModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        builder.append(constraintModel.getTypeName());
        builder.append(": ");
        builder.append(getDisplayName(constraintModel));
        if (shouldShowSkeletonName(constraintModel)) {
            builder.append(", skeleton: ");
            builder.append(getDisplayName(constraintModel.skeleton));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeSkin(SkinModel skinModel) {
        if (skinModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (shouldShowSkeletonName(skinModel)) {
            builder.append("skin: ");
            builder.append(getDisplayName(skinModel));
            builder.append(", skeleton: ");
            builder.append(getDisplayName(skinModel.skeleton));
        } else {
            builder.append(getDisplayName(skinModel));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeTimeline(TimelineModel timelineModel) {
        if (timelineModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (timelineModel.timelineClass == AttachmentTimeline.class) {
            builder.append("timeline: attach, slot: ");
            builder.append(getDisplayName(timelineModel.slot));
        } else if (timelineModel.timelineClass == DeformTimeline.class) {
            builder.append("timeline: deform, ");
            builder.append(timelineModel.targetAttachment.getTypeName());
            builder.append(": ");
            VertexAttachmentModel attachment = timelineModel.targetAttachment;
            CharArray attachmentBuilder = new CharArray();
            attachmentBuilder.append('[');
            attachmentBuilder.append(attachment.getTypeName());
            attachmentBuilder.append(": ");
            attachmentBuilder.append(getDisplayName(attachment));
            attachmentBuilder.append(", slot: ");
            attachmentBuilder.append(getDisplayName(attachment.slot));
            if (attachment.hasSkinPlaceholder()) {
                attachmentBuilder.append(", placeholder: ");
                attachmentBuilder.append(getDisplayName(attachment.skinPlaceholder));
                attachmentBuilder.append(", skin: ");
                attachmentBuilder.append(getDisplayName(attachment.skin));
            }
            attachmentBuilder.append(']');
            builder.append(attachmentBuilder.toString());
        } else if (timelineModel.timelineClass == IkConstraintTimeline.class) {
            builder.append("timeline: IK constraint, constraint: ");
            builder.append(getDisplayName(timelineModel.ikConstraint));
        } else if (timelineModel.timelineClass == PathConstraintMixTimeline.class) {
            builder.append("timeline: path constraint mix, constraint: ");
            builder.append(getDisplayName(timelineModel.pathConstraint));
        } else if (timelineModel.timelineClass == PathConstraintPositionTimeline.class) {
            builder.append("timeline: path constraint position, constraint: ");
            builder.append(getDisplayName(timelineModel.pathConstraint));
        } else if (timelineModel.timelineClass == PathConstraintSpacingTimeline.class) {
            builder.append("timeline: path constraint spacing, constraint: ");
            builder.append(getDisplayName(timelineModel.pathConstraint));
        } else if (timelineModel.timelineClass == RotateTimeline.class) {
            builder.append("timeline: rotate, bone: ");
            builder.append(getDisplayName(timelineModel.timelineGroup.bone));
        } else if (timelineModel.timelineClass == PathConstraintSpacingTimeline.class) {
            builder.append("timeline: transform constraint, constraint: ");
            builder.append(getDisplayName(timelineModel.transformConstraint));
        } else if (timelineModel.timelineClass == TranslateTimeline.class) {
            builder.append("timeline: translate, bone: ");
            builder.append(getDisplayName(timelineModel.timelineGroup.bone));
        } else if (timelineModel.timelineClass == ScaleTimeline.class) {
            builder.append("timeline: scale, bone: ");
            builder.append(getDisplayName(timelineModel.timelineGroup.bone));
        } else if (timelineModel.timelineClass == ShearTimeline.class) {
            builder.append("timeline: shear, bone: ");
            builder.append(getDisplayName(timelineModel.timelineGroup.bone));
        } else if (timelineModel.timelineClass == TwoColorTimeline.class) {
            builder.append("timeline: color, slot: ");
            builder.append(getDisplayName(timelineModel.slot));
        } else if (timelineModel.timelineClass == DrawOrderTimeline.class) {
            builder.append("timeline: draw order");
        } else if (timelineModel.timelineClass == EventTimeline.class) {
            builder.append("timeline: event, event: ");
            builder.append(getDisplayName(timelineModel.event));
        }
        builder.append(", animation: ");
        builder.append(getDisplayName(timelineModel.timelineGroup.animation));
        if (shouldShowSkeletonName(timelineModel.timelineGroup.animation)) {
            builder.append(", skeleton: ");
            builder.append(getDisplayName(timelineModel.timelineGroup.animation.skeleton));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeTimelineGroup(TimelineGroupModel timelineGroupModel) {
        if (timelineGroupModel == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (timelineGroupModel.isTimelineType(DrawOrderTimeline.class)) {
            builder.append("group: draw order");
        } else if (timelineGroupModel.isTimelineType(EventTimeline.class)) {
            builder.append("group: events");
        } else {
            builder.append("bone: ");
            builder.append(getDisplayName(timelineGroupModel.bone));
        }
        builder.append(", animation: ");
        builder.append(getDisplayName(timelineGroupModel.animation));
        if (shouldShowSkeletonName(timelineGroupModel.animation)) {
            builder.append(", skeleton: ");
            builder.append(getDisplayName(timelineGroupModel.animation.skeleton));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeAnimation(AnimationModel animation) {
        if (animation == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (shouldShowSkeletonName(animation)) {
            builder.append("animation: ");
            builder.append(getDisplayName(animation));
            builder.append(", skeleton: ");
            builder.append(getDisplayName(animation.skeleton));
        } else {
            builder.append(getDisplayName(animation));
        }
        builder.append(']');
        return builder.toString();
    }

    public static String describeEvent(EventModel event) {
        if (event == null) {
            return "null";
        }
        CharArray builder = new CharArray();
        builder.append('[');
        if (shouldShowSkeletonName(event)) {
            builder.append("event: ");
            builder.append(getDisplayName(event));
            builder.append(", skeleton: ");
            builder.append(getDisplayName(event.skeleton));
        } else {
            builder.append(getDisplayName(event));
        }
        builder.append(']');
        return builder.toString();
    }
}
