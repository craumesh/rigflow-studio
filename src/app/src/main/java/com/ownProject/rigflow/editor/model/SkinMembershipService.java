package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.mode.BindBonesMode;
import com.ownProject.rigflow.editor.ui.widget.LazyOverlayDrawable;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.viewport.BoneSkinWarningDrawable;

public final class SkinMembershipService {
    public static void removeBonesFromSkins(Array<BoneModel> bones, Array<SkinModel> skins) {
        UndoManager.beginGroup();
        int count = bones.size;
        for (int j = 0; j < count; ++j) {
            BoneModel bone = bones.get(j);
            SkinModel skinModel = skins.get(j);
            UndoManager.record(bone.skins);
            UndoManager.record(skinModel.bones);
            bone.skins.removeValue(skinModel, true);
            skinModel.bones.removeValue(bone, true);
        }
        SkinMembershipService.commitAndRebuildTrees(skins);
    }

    public static void removeConstraintsFromSkins(Array<? extends ConstraintModel> constraints, Array<SkinModel> skins) {
        UndoManager.beginGroup();
        int count = constraints.size;
        for (int j = 0; j < count; ++j) {
            ConstraintModel constraintModel = (ConstraintModel)constraints.get(j);
            SkinModel skinModel = skins.get(j);
            UndoManager.record(constraintModel.skins);
            UndoManager.record(skinModel.constraints);
            constraintModel.skins.removeValue(skinModel, true);
            skinModel.constraints.removeValue(constraintModel, true);
        }
        SkinMembershipService.commitAndRebuildTrees(skins);
    }

    public static void beginAddToSkins(Array<SkinModel> skins, ImageTextButton button) {
        Array<SkinModel> targetSkins = new Array<>(skins);
        Table toast = targetSkins.size == 1 ? EditorGlobals.ui.showToast(EditorGlobals.localize("Choose bones or constraints to add to the skin.")) : EditorGlobals.ui.showToast(EditorGlobals.localize("Choose bones or constraints to add to the skins."));
        EditorGlobals.editor.setMode(new BindBonesMode(targetSkins, toast, button));
    }

    public static void commitAndRebuildTrees(Array<SkinModel> skins) {
        UndoManager.commitGroup();
        UnstableOrderedSet<SkeletonModel> skeletonSet = new UnstableOrderedSet<>();
        for (SkinModel skin : skins) {
            skeletonSet.add(skin.skeleton);
        }
        OrderedSetIterator<SkeletonModel> skeletonIterator = skeletonSet.iterator();
        while (skeletonIterator.hasNext()) {
            SkeletonModel skeleton = skeletonIterator.next();
            ModelUiBridge.rebuildSkeletonTree(skeleton, true, true);
        }
    }

    public static void propagateBoneToSkins(BoneModel bone, Array<SkinModel> skins) {
        OrderedSet<AttachmentModel> affectedAttachments = new UnstableOrderedSet();
        nextAttachment: for (AttachmentModel attachmentModel : bone.skeleton.attachments) {
            if (!attachmentModel.hasSkinPlaceholder()) continue;
            if (attachmentModel instanceof VertexAttachmentModel) {
                VertexAttachmentModel attachment = (VertexAttachmentModel)attachmentModel;
                for (BoneModel weightBone : attachment.weights.bones) {
                    if (!bone.isAncestorOf(weightBone)) continue;
                    affectedAttachments.add(EditorGlobals.getSourceAttachment(attachment));
                    continue nextAttachment;
                }
                continue;
            }
            if (!bone.isAncestorOf(attachmentModel.slot.bone)) continue;
            affectedAttachments.add(attachmentModel);
        }
        boolean addedToOtherSkins = false;
        OrderedSetIterator<AttachmentModel> attachmentIterator = affectedAttachments.iterator();
        while (attachmentIterator.hasNext()) {
            AttachmentModel attachmentModel = attachmentIterator.next();
            if (!attachmentModel.skin.addBone(bone)) continue;
            addedToOtherSkins = true;
            EditorGlobals.logWarning("Bone " + EditorGlobals.describeBone(bone) + " added to additional skin: " + EditorGlobals.describeSkin(attachmentModel.skin));
        }
        boolean addedConstraints = false;
        for (ConstraintModel constraint : bone.skeleton.constraints) {
            if (!bone.isAncestorOf(constraint.getTargetBone())) continue;
            for (SkinModel skin : skins) {
                if (skin.constraints.contains(constraint, true)) continue;
                addedConstraints = true;
                skin.addConstraint(constraint);
                EditorGlobals.logWarning("Constraint " + EditorGlobals.describeConstraint(constraint) + " added to skin: " + EditorGlobals.describeSkin(skin));
            }
        }
        if (addedConstraints) {
            ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints were also added to the skin."));
        }
        if (addedToOtherSkins) {
            ModelUiBridge.showStickyToast(EditorGlobals.localize("A bone was also added to other skins."));
        }
    }

    public static Drawable createConstraintSkinWarningDrawable(ConstraintModel constraintModel, Drawable drawable) {
        return new LazyOverlayDrawable(drawable) {
            @Override
            public String computeOverlayIconName() {
                BoneModel targetBone = constraintModel.getTargetBone();
                if (targetBone.skinDependent && !targetBone.skins.equals(constraintModel.skins)) {
                    return "icon-overlay-warning";
                }
                Array<BoneModel> constrainedBones = constraintModel.getBones();
                for (BoneModel bone : constrainedBones) {
                    if (!bone.skinDependent) {
                        return null;
                    }
                    do {
                        Array<SkinModel> boneSkins = bone.skins;
                        Array constraintSkins = constraintModel.skins;
                        Object[] boneSkinItems = boneSkins.items;
                        int skinCount = boneSkins.size;
                        boolean sharesSkin = false;
                        for (int j = 0; j < skinCount; ++j) {
                            if (constraintSkins.contains(boneSkinItems[j], true)) {
                                sharesSkin = true;
                                break;
                            }
                        }
                        if (sharesSkin) {
                            return null;
                        }
                        bone = bone.parent;
                    } while (bone.skinDependent);
                }
                return "icon-overlay-warning";
            }
        };
    }

    public static Drawable createBoneSkinWarningDrawable(BoneModel bone, Drawable drawable) {
        return new BoneSkinWarningDrawable(drawable, bone);
    }
}

