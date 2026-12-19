package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoneTransformHelper {
    private static final FloatArray vertexPositions = new FloatArray();
    private static final Array<Vector2> childPositions = new Array<>();
    private static final Pool<Vector2> vectorPool = Pools.get(Vector2.class);
    private static final Vector2 rotateTemp = new Vector2();
    private static final Vector2 vertexBefore = new Vector2();
    private static final Vector2 vertexAfter = new Vector2();

    public static void compensateTranslation(BoneModel bone, Vector2 delta) {
        boolean compensateBones = EditorGlobals.ui.mainToolbar.bonesButton.isChecked() && !EditorGlobals.ui.mainToolbar.bonesButton.isDisabled();
        bone.updateRuntimeBones();
        if (compensateBones && bone.isFullyConstrained(false, false, false, true, false)) {
            compensateBones = false;
        }
        if (compensateBones) {
            Array<BoneModel> bones = bone.skeleton.bones;
            int boneCount = bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel child = bones.get(boneIndex);
                if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                BoneTransformHelper.childPositions.add(BoneTransformHelper.vectorPool.obtain().set(child.getWorldX(), child.getWorldY()));
            }
        }
        boolean compensateAttachments = EditorGlobals.editor.compensateAttachments;
        boolean isAnimateMode = EditorGlobals.editor.animateMode;
        if (compensateAttachments) {
            Vector2 localDelta = BoneTransformHelper.rotateTemp.set(delta);
            EditorGlobals.rotateVector(localDelta, -bone.getActiveRotation());
            if (!MathUtils.isZero(bone.getActiveScaleX()) && !MathUtils.isZero(bone.getActiveScaleY())) {
                localDelta.scl(1.0f / bone.getActiveScaleX(), 1.0f / bone.getActiveScaleY());
            }
            Array<AttachmentModel> attachments = bone.skeleton.attachments;
            int attachmentCount = attachments.size;
            for (int attachmentIndex = 0; attachmentIndex < attachmentCount; ++attachmentIndex) {
                AttachmentModel attachment = attachments.get(attachmentIndex);
                if (attachment instanceof VertexAttachmentModel) {
                    VertexAttachmentModel vertexAttachment = (VertexAttachmentModel)attachment;
                    if (EditorGlobals.isLinkedMeshAttachment(vertexAttachment) || !vertexAttachment.weights.hasBone(bone)) continue;
                    BoneTransformHelper.compensateVertices(bone, vertexAttachment, delta.x, delta.y, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, compensateAttachments);
                    continue;
                }
                if (!compensateAttachments || isAnimateMode) continue;
                if (attachment instanceof RegionAttachmentModel) {
                    if (attachment.slot.bone != bone) continue;
                    RegionAttachmentModel region = (RegionAttachmentModel)attachment;
                    UndoManager.record(region);
                    region.x -= localDelta.x;
                    region.y -= localDelta.y;
                    EditorUi.imageCompFlashTime = 0.1f;
                    continue;
                }
                if (!(attachment instanceof PointAttachmentModel) || attachment.slot.bone != bone) continue;
                PointAttachmentModel point = (PointAttachmentModel)attachment;
                UndoManager.record(point);
                point.x -= localDelta.x;
                point.y -= localDelta.y;
                EditorUi.imageCompFlashTime = 0.1f;
            }
        }
        if (compensateBones) {
            Array<BoneModel> bones = bone.skeleton.bones;
            int positionIndex = 0;
            int boneCount = bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel child = bones.get(boneIndex);
                if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                Vector2 position = BoneTransformHelper.childPositions.get(positionIndex++);
                child.updateRuntimeBones();
                Editor.worldToLocal(bone, position);
                UndoManager.record(child);
                delta = position.sub(child.getActiveX(), child.getActiveY());
                child.setActiveX(child.getActiveX() + delta.x);
                child.setActiveY(child.getActiveY() + delta.y);
                if (compensateAttachments) {
                    Array<AttachmentModel> childAttachments = child.skeleton.attachments;
                    int attachmentCount = childAttachments.size;
                    for (int attachmentIndex = 0; attachmentIndex < attachmentCount; ++attachmentIndex) {
                        AttachmentModel attachment = childAttachments.get(attachmentIndex);
                        if (!(attachment instanceof VertexAttachmentModel)) continue;
                        VertexAttachmentModel childVertexAttachment = (VertexAttachmentModel)attachment;
                        if (!childVertexAttachment.weights.hasBone(bone) || !childVertexAttachment.weights.hasBone(child)) continue;
                        BoneTransformHelper.compensateVertices(child, childVertexAttachment, delta.x, delta.y, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, true);
                    }
                }
                EditorUi.boneCompFlashTime = 0.1f;
            }
            BoneTransformHelper.vectorPool.freeAll(BoneTransformHelper.childPositions);
            BoneTransformHelper.childPositions.clear();
        }
    }

    public static void compensateScale(BoneModel bone, float newScaleX, float newScaleY) {
        boolean compensateAttachments = EditorGlobals.editor.compensateAttachments;
        if (MathUtils.isZero(bone.getActiveScaleX()) || MathUtils.isZero(bone.getActiveScaleY())) {
            return;
        }
        if (EditorGlobals.ui.mainToolbar.bonesButton.isChecked()) {
            if (!EditorGlobals.ui.mainToolbar.bonesButton.isDisabled()) {
                bone.updateRuntimeBones();
                float ratioX = newScaleX / bone.getActiveScaleX();
                float ratioY = newScaleY / bone.getActiveScaleY();
                Array<BoneModel> bones = bone.skeleton.bones;
                int boneCount = bones.size;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel child = bones.get(boneIndex);
                    if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                    Vector2 item = vectorPool.obtain().set(child.getWorldX(), child.getWorldY());
                    child.updateRuntimeBones();
                    Editor.worldToLocal(bone, item);
                    childPositions.add(item);
                }
                int positionIndex = 0;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel child = bones.get(boneIndex);
                    if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                    Vector2 childPosition = childPositions.get(positionIndex++);
                    UndoManager.record(child);
                    Vector2 offset = childPosition.sub(child.getActiveX(), child.getActiveY());
                    child.setActiveX(child.getActiveX() + offset.x);
                    child.setActiveY(child.getActiveY() + offset.y);
                    child.setActiveScaleX(child.getActiveScaleX() * ratioX);
                    child.setActiveScaleY(child.getActiveScaleY() * ratioY);
                    if (compensateAttachments) {
                        Array<AttachmentModel> childAttachments = child.skeleton.attachments;
                        int attachmentCount = childAttachments.size;
                        for (int j = 0; j < attachmentCount; ++j) {
                            AttachmentModel attachment = childAttachments.get(j);
                            if (!(attachment instanceof VertexAttachmentModel)) continue;
                            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                            if (!vertexAttachmentModel.weights.hasBone(bone) || !vertexAttachmentModel.weights.hasBone(child)) continue;
                            BoneTransformHelper.compensateVertices(child, vertexAttachmentModel, offset.x, offset.y, 0.0f, 1.0f / ratioX, 1.0f / ratioY, 0.0f, 0.0f, true);
                        }
                    }
                    EditorUi.boneCompFlashTime = 0.1f;
                }
                vectorPool.freeAll(childPositions);
                childPositions.clear();
            }
        }
        boolean isAnimateMode = EditorGlobals.editor.animateMode;
        if (compensateAttachments) {
            float ratioX = newScaleX / bone.getActiveScaleX();
            float ratioY = newScaleY / bone.getActiveScaleY();
            Array<AttachmentModel> attachments = bone.skeleton.attachments;
            int attachmentCount = attachments.size;
            for (int index = 0; index < attachmentCount; ++index) {
                AttachmentModel attachment = attachments.get(index);
                if (attachment instanceof VertexAttachmentModel) {
                    VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                    if (EditorGlobals.isLinkedMeshAttachment(vertexAttachmentModel) || !vertexAttachmentModel.weights.hasBone(bone)) continue;
                    BoneTransformHelper.compensateVertices(bone, vertexAttachmentModel, 0.0f, 0.0f, 0.0f, ratioX, ratioY, 0.0f, 0.0f, compensateAttachments);
                    if (!compensateAttachments || vertexAttachmentModel.weighted) continue;
                    vertexAttachmentModel.setScaleX(vertexAttachmentModel.getScaleX() * ratioX);
                    vertexAttachmentModel.setScaleY(vertexAttachmentModel.getScaleY() * ratioY);
                    continue;
                }
                if (!compensateAttachments || isAnimateMode || !(attachment instanceof RegionAttachmentModel) || attachment.slot.bone != bone) continue;
                RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)attachment;
                UndoManager.record(regionAttachmentModel);
                regionAttachmentModel.x *= ratioX;
                regionAttachmentModel.y *= ratioY;
                regionAttachmentModel.scaleX *= ratioX;
                regionAttachmentModel.scaleY *= ratioY;
                EditorUi.imageCompFlashTime = 0.1f;
            }
        }
    }

    public static void compensateRotation(BoneModel bone, float rotationDelta) {
        boolean compensateAttachments = EditorGlobals.editor.compensateAttachments;
        if (EditorGlobals.ui.mainToolbar.bonesButton.isChecked()) {
            if (!EditorGlobals.ui.mainToolbar.bonesButton.isDisabled()) {
                bone.updateRuntimeBones();
                Array<BoneModel> bones = bone.skeleton.bones;
                int boneCount = bones.size;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel child = bones.get(boneIndex);
                    if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                    Vector2 item = vectorPool.obtain().set(child.getWorldX(), child.getWorldY());
                    child.updateRuntimeBones();
                    Editor.worldToLocal(bone, item);
                    childPositions.add(item);
                }
                int positionIndex = 0;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel child = bones.get(boneIndex);
                    if (child.parent != bone || child.isFullyConstrained(false, false, false, true, false) && !child.isFirstIkBone()) continue;
                    Vector2 childPosition = childPositions.get(positionIndex++);
                    UndoManager.record(child);
                    Vector2 delta = childPosition.sub(child.getActiveX(), child.getActiveY());
                    child.setActiveX(child.getActiveX() + delta.x);
                    child.setActiveY(child.getActiveY() + delta.y);
                    child.setActiveRotation(EditorGlobals.normalizeAngle(child.getActiveRotation() - rotationDelta));
                    child.updateRuntimeBones();
                    BoneRotateTool.adjustSelectedRotateKeys(child, -rotationDelta);
                    if (compensateAttachments) {
                        Array<AttachmentModel> attachments = child.skeleton.attachments;
                        int attachmentCount = attachments.size;
                        for (int j = 0; j < attachmentCount; ++j) {
                            AttachmentModel attachment = attachments.get(j);
                            if (!(attachment instanceof VertexAttachmentModel)) continue;
                            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                            if (!vertexAttachmentModel.weights.hasBone(bone) || !vertexAttachmentModel.weights.hasBone(child)) continue;
                            BoneTransformHelper.compensateVertices(child, vertexAttachmentModel, delta.x, delta.y, -rotationDelta, 0.0f, 0.0f, 0.0f, 0.0f, true);
                        }
                    }
                    EditorUi.boneCompFlashTime = 0.1f;
                }
                vectorPool.freeAll(childPositions);
                childPositions.clear();
            }
        }
        boolean isAnimateMode = EditorGlobals.editor.animateMode;
        if (compensateAttachments) {
            Array<AttachmentModel> attachments = bone.skeleton.attachments;
            int attachmentCount = attachments.size;
            for (int index = 0; index < attachmentCount; ++index) {
                AttachmentModel attachment = attachments.get(index);
                if (attachment instanceof VertexAttachmentModel) {
                    VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                    if (EditorGlobals.isLinkedMeshAttachment(vertexAttachmentModel) || !vertexAttachmentModel.weights.hasBone(bone)) continue;
                    BoneTransformHelper.compensateVertices(bone, vertexAttachmentModel, 0.0f, 0.0f, rotationDelta, 0.0f, 0.0f, 0.0f, 0.0f, compensateAttachments);
                    if (!compensateAttachments || vertexAttachmentModel.weighted) continue;
                    vertexAttachmentModel.setRotation(EditorGlobals.normalizeAngle(vertexAttachmentModel.getActiveRotation() - rotationDelta));
                    continue;
                }
                if (!compensateAttachments || isAnimateMode) continue;
                if (attachment instanceof RegionAttachmentModel) {
                    if (attachment.slot.bone != bone) continue;
                    RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)attachment;
                    UndoManager.record(regionAttachmentModel);
                    Vector2 rotated = EditorGlobals.rotateVector(rotateTemp.set(regionAttachmentModel.x, regionAttachmentModel.y), -rotationDelta);
                    regionAttachmentModel.x = rotated.x;
                    regionAttachmentModel.y = rotated.y;
                    regionAttachmentModel.rotation = EditorGlobals.normalizeAngle(regionAttachmentModel.rotation - rotationDelta);
                    EditorUi.imageCompFlashTime = 0.1f;
                    continue;
                }
                if (!(attachment instanceof PointAttachmentModel) || attachment.slot.bone != bone) continue;
                PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)attachment;
                UndoManager.record(pointAttachmentModel);
                Vector2 rotated = EditorGlobals.rotateVector(rotateTemp.set(pointAttachmentModel.x, pointAttachmentModel.y), -rotationDelta);
                pointAttachmentModel.x = rotated.x;
                pointAttachmentModel.y = rotated.y;
                pointAttachmentModel.rotation = EditorGlobals.normalizeAngle(pointAttachmentModel.rotation - rotationDelta);
                EditorUi.imageCompFlashTime = 0.1f;
            }
        }
    }

    public static void compensateShear(BoneModel bone, float shearX, float shearY) {
        boolean compensateAttachments = EditorGlobals.editor.compensateAttachments;
        if (compensateAttachments) {
            Array<AttachmentModel> attachments = bone.skeleton.attachments;
            int count = attachments.size;
            for (int j = 0; j < count; ++j) {
                AttachmentModel attachment = attachments.get(j);
                if (!(attachment instanceof VertexAttachmentModel)) continue;
                VertexAttachmentModel vertexAttachment = (VertexAttachmentModel)attachment;
                if (EditorGlobals.isLinkedMeshAttachment(vertexAttachment) || !vertexAttachment.weights.hasBone(bone)) continue;
                BoneTransformHelper.compensateVertices(bone, vertexAttachment, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, shearX, shearY, compensateAttachments);
            }
        }
    }

    private static void compensateVertices(BoneModel bone, VertexAttachmentModel vertexAttachment, float translateX, float translateY, float rotation, float scaleX, float scaleY, float shearX, float shearY, boolean keepVertices) {
        if (EditorGlobals.isLinkedMeshAttachment(vertexAttachment)) {
            return;
        }
        Vector2 before = vertexBefore;
        Vector2 after = vertexAfter;
        bone.setActiveX(bone.getActiveX() - translateX);
        bone.setActiveY(bone.getActiveY() - translateY);
        bone.setActiveRotation(bone.getActiveRotation() - rotation);
        if (scaleX != 0.0f) {
            bone.setActiveScaleX(bone.getActiveScaleX() * scaleX);
        }
        if (scaleY != 0.0f) {
            bone.setActiveScaleY(bone.getActiveScaleY() * scaleY);
        }
        bone.setActiveShearX(bone.getActiveShearX() - shearX);
        bone.setActiveShearY(bone.getActiveShearY() - shearY);
        vertexAttachment.getActiveSkeleton().updateWorldTransform();
        vertexAttachment.updateAttachment();
        if (keepVertices) {
            vertexPositions.size = 0;
            vertexPositions.addAll(vertexAttachment.worldVertices);
        }
        bone.setActiveX(bone.getActiveX() + translateX);
        bone.setActiveY(bone.getActiveY() + translateY);
        bone.setActiveRotation(bone.getActiveRotation() + rotation);
        if (scaleX != 0.0f) {
            bone.setActiveScaleX(bone.getActiveScaleX() / scaleX);
        }
        if (scaleY != 0.0f) {
            bone.setActiveScaleY(bone.getActiveScaleY() / scaleY);
        }
        bone.setActiveShearX(bone.getActiveShearX() + shearX);
        bone.setActiveShearY(bone.getActiveShearY() + shearY);
        vertexAttachment.getActiveSkeleton().updateWorldTransform();
        vertexAttachment.updateAttachment();
        if (keepVertices) {
            int count = vertexAttachment.worldVertices.size;
            for (int j = 0; j < count; j += 2) {
                before.set(vertexPositions.get(j), vertexPositions.get(j + 1));
                after.set(vertexAttachment.worldVertices.get(j), vertexAttachment.worldVertices.get(j + 1));
                before.sub(after).add(bone.getWorldX(), bone.getWorldY());
                Editor.worldToLocal(bone, before);
                if (!EditorGlobals.editor.animateMode) {
                    vertexAttachment.weights.translateSetupVertex(j, before.x, before.y, bone);
                    continue;
                }
                bone.localToBoneLocal(vertexAttachment.slot.bone, before);
                vertexAttachment.moveVertex(j, before.x, before.y);
            }
        }
        vertexAttachment.updateAttachment();
        if (keepVertices) {
            EditorUi.imageCompFlashTime = 0.1f;
        }
    }
}

