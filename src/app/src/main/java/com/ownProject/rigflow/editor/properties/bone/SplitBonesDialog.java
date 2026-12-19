package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.project.SplitBoneNameState;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class SplitBonesDialog extends EditorDialog {
    private NumericSlider slider;
    private EditorCheckBox nestedCheckBox;
    private EditorCheckBox fibonacciCheckBox;
    private Array<BoneModel> bones;
    private ProjectActions projectActions;

    public SplitBonesDialog(ProjectActions actions, String title, NumericSlider countSlider, EditorCheckBox nestedBox, EditorCheckBox fibonacciBox, Array<BoneModel> selectedBones) {
        super(title);
        this.projectActions = actions;
        this.slider = countSlider;
        this.nestedCheckBox = nestedBox;
        this.fibonacciCheckBox = fibonacciBox;
        this.bones = selectedBones;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        UndoManager.beginGroup();
        this.projectActions.splitBoneCount = this.slider.value;
        this.projectActions.splitNested = this.nestedCheckBox.isChecked();
        this.projectActions.splitFibonacci = this.fibonacciCheckBox.isChecked();
        boolean selectNewBones = EditorGlobals.editor.selectionMgr.selected.size + this.slider.value * this.bones.size < 100.0f;
        EditorGlobals.editor.selectionMgr.clearSelection();
        UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
        SplitBoneNameState nameGenerator = new SplitBoneNameState();
        int boneCount = this.bones.size;
        for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
            BoneModel bone = this.bones.get(boneIndex);
            UndoManager.record(bone);
            UndoManager.record(bone.skeleton.bones);
            int splitCount = (int)this.slider.value;
            int segmentCount = splitCount;
            float[] lengthRatios;
            if (splitCount <= 1) {
                lengthRatios = new float[] {1.0f};
            } else {
                int fib = 1;
                int prevFib = 1;
                int fibSum = 0;
                int fibCount = Math.min(splitCount + 1, 15);
                for (int step = 1; step < fibCount; ++step) {
                    fibSum += fib;
                    int oldFib = fib;
                    fib += prevFib;
                    prevFib = oldFib;
                }
                float[] fibRatios = new float[splitCount];
                fib = 1;
                prevFib = 1;
                float ratioSum = 0.0f;
                for (int ratioIndex = fibCount - 2; ratioIndex >= 0; --ratioIndex) {
                    float ratio = (float)fib / (float)fibSum;
                    ratioSum += ratio;
                    fibRatios[ratioIndex] = ratio;
                    int savedFib = fib;
                    fib += prevFib;
                    prevFib = savedFib;
                }
                if (fibCount - 1 < splitCount) {
                    float lastRatio = fibRatios[fibCount - 2];
                    for (int fillIndex = fibCount - 1; fillIndex < splitCount; ++fillIndex) {
                        fibRatios[fillIndex] = lastRatio;
                    }
                    ratioSum += (splitCount - (fibCount - 1)) * lastRatio;
                    for (int i = 0; i < splitCount; ++i) {
                        fibRatios[i] /= ratioSum;
                    }
                }
                lengthRatios = fibRatios;
            }
            float totalLength = bone.length;
            float segmentLength = this.fibonacciCheckBox.isChecked() ? lengthRatios[0] * totalLength : totalLength / segmentCount;
            float segmentOffset = segmentLength;
            bone.length = segmentLength;
            --segmentCount;
            if (selectNewBones) {
                EditorGlobals.editor.selectionMgr.selected.add(bone, 0);
            }
            String baseName = bone.name;
            Array<BoneModel> skeletonBones = bone.skeleton.bones;
            SlotModel slot = null;
            baseName = baseName.trim();
            int digitStart = -1;
            for (int charIndex = baseName.length() - 1; charIndex >= 0; --charIndex) {
                char ch = baseName.charAt(charIndex);
                if (ch < '0' || ch > '9') break;
                digitStart = charIndex;
            }
            if (digitStart != -1) {
                String numberSuffix = baseName.substring(digitStart);
                try {
                    nameGenerator.nextNumber = Integer.parseInt(numberSuffix);
                    baseName = baseName.substring(0, digitStart);
                }
                catch (NumberFormatException ignored) {
                    // the digits do not fit in an int: keep them as part of the base name
                }
            }
            if (!baseName.equals(nameGenerator.baseName) || skeletonBones != nameGenerator.namedItems || slot != nameGenerator.slot) {
                nameGenerator.namedItems = skeletonBones;
                nameGenerator.slot = slot;
                nameGenerator.baseName = baseName;
                nameGenerator.existingNames = new ObjectSet<>(skeletonBones.size << 1);
                for (BoneModel item : skeletonBones) {
                    NamedItem namedItem = (NamedItem)item;
                    if (namedItem instanceof AttachmentModel) {
                        AttachmentModel attachment = (AttachmentModel)namedItem;
                        if (attachment.slot != slot || attachment.hasSkinPlaceholder()) continue;
                    }
                    nameGenerator.existingNames.add(namedItem.getItemName());
                }
            }
            for (int segmentIndex = 0; segmentIndex < segmentCount; ++segmentIndex) {
                BoneModel newBone = new BoneModel(bone, bone.skeleton, bone.parent);
                newBone.name = SplitBonesDialog.nextUniqueName(nameGenerator);
                float nextLength = this.fibonacciCheckBox.isChecked() ? lengthRatios[segmentIndex + 1] * totalLength : segmentLength;
                newBone.length = nextLength;
                if (this.nestedCheckBox.isChecked()) {
                    newBone.parent = bone;
                    newBone.setupX = segmentLength;
                    newBone.setupY = 0.0f;
                    newBone.setupRotation = 0.0f;
                    newBone.setupScaleX = 1.0f;
                    newBone.setupScaleY = 1.0f;
                    newBone.setupShearX = 0.0f;
                    newBone.setupShearY = 0.0f;
                    bone = newBone;
                } else {
                    Editor.localToWorld(bone, EditorGlobals.tempVec2A.set(segmentOffset, 0.0f));
                    Editor.worldToLocal(bone.parent, EditorGlobals.tempVec2A);
                    newBone.setupX = EditorGlobals.tempVec2A.x;
                    newBone.setupY = EditorGlobals.tempVec2A.y;
                }
                segmentLength = nextLength;
                segmentOffset += nextLength;
                bone.skeleton.addBone(newBone);
                newBone.updateRuntimeBones();
                if (!selectNewBones) continue;
                EditorGlobals.editor.selectionMgr.selected.add(newBone, 0);
            }
            skeletons.add(bone.skeleton);
        }
        for (SkeletonModel skeleton : skeletons) {
            this.projectActions.treePanel.rebuildSkeletonTree(skeleton);
        }
        EditorGlobals.editor.selectionMgr.onSelectionChanged();
        this.projectActions.treePanel.selectOnly(null);
    }

    private static String nextUniqueName(SplitBoneNameState nextGenerator) {
        if (nextGenerator.nextNumber == 0) {
            nextGenerator.nextNumber = 2;
            if (!nextGenerator.existingNames.contains(nextGenerator.baseName)) {
                nextGenerator.existingNames.add(nextGenerator.baseName);
                return nextGenerator.baseName;
            }
        }
        String candidate;
        do {
            candidate = nextGenerator.baseName + nextGenerator.nextNumber;
            ++nextGenerator.nextNumber;
        } while (nextGenerator.existingNames.contains(candidate));
        nextGenerator.existingNames.add(candidate);
        return candidate;
    }
}

