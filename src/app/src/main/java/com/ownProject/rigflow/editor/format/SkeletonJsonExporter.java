package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.JsonWriter.OutputType;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entries;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.utils.IndexedMultiMap;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

public final class SkeletonJsonExporter {
    private final Json gdxJson = new Json();

    public void exportSkeleton(SkeletonModel skeleton, FileHandle fileHandle, OutputType outputType, boolean prettyPrint, boolean nonessential, boolean cleanUp, StringBuilder report) {
        try {
            SkeletonExportPlan plan = SkeletonExportPlanner.plan(skeleton, nonessential, cleanUp);
            report.append(plan.warnings);
            String hash = RfbExporter.INSTANCE.hashOf(plan);
            StringWriter stringWriter = new StringWriter();
            JsonWriter jsonWriter = new JsonWriter(stringWriter);
            jsonWriter.setOutputType(outputType);
            this.gdxJson.setOutputType(outputType);
            jsonWriter.object();
            jsonWriter.object("skeleton");
            jsonWriter.set("hash", (Object)hash);
            jsonWriter.set("rigflow", RfbFormat.FORMAT_VERSION_STRING);
            float[] bounds = skeleton.boundsData;
            if (skeleton.boundsData == null) {
                bounds = new float[]{0.0f, 0.0f, 0.0f, 0.0f};
            }
            this.writeNonZero(jsonWriter, "x", bounds[0], 2);
            this.writeNonZero(jsonWriter, "y", bounds[1], 2);
            this.writeNonZero(jsonWriter, "width", bounds[2], 2);
            this.writeNonZero(jsonWriter, "height", bounds[3], 2);
            if (nonessential) {
                if (skeleton.project.fps != 30.0f) {
                    jsonWriter.set("fps", SkeletonJsonExporter.roundNumber(skeleton.project.fps, 2));
                }
                jsonWriter.set("images", skeleton.imagesPath);
                jsonWriter.set("audio", skeleton.audioPath);
            }
            jsonWriter.pop();
            this.writeSkeleton(plan, jsonWriter);
            String outputText;
            if (prettyPrint) {
                StringWriter prettyWriter = new StringWriter();
                JsonValue jsonValue = new JsonReader().parse(stringWriter.toString());
                jsonValue.prettyPrint(outputType, prettyWriter);
                outputText = prettyWriter.toString();
            } else {
                outputText = stringWriter.toString();
            }
            AtomicFiles.write(fileHandle.file(), outputText.getBytes(StandardCharsets.UTF_8));
        }
        catch (IOException e) {
            throw new RuntimeException("Error writing skeleton JSON file: " + fileHandle, e);
        }
    }

    private void writeSkeleton(SkeletonExportPlan plan, JsonWriter jsonWriter) throws IOException {
        boolean nonessential = plan.nonessential;
        jsonWriter.array("bones");
        for (BoneModel boneModel : plan.bones) {
            jsonWriter.object();
            jsonWriter.set("name", boneModel.name.trim());
            if (boneModel.parent != null) {
                jsonWriter.set("parent", boneModel.parent.name.trim());
            }
            this.writeNonZero(jsonWriter, "length", boneModel.length, 2);
            this.writeNonZero(jsonWriter, "rotation", boneModel.setupRotation, 2);
            this.writeNonZero(jsonWriter, "x", boneModel.setupX, 2);
            this.writeNonZero(jsonWriter, "y", boneModel.setupY, 2);
            this.writeNonOne(jsonWriter, "scaleX", boneModel.setupScaleX, 4);
            this.writeNonOne(jsonWriter, "scaleY", boneModel.setupScaleY, 4);
            this.writeNonZero(jsonWriter, "shearX", boneModel.setupShearX, 2);
            this.writeNonZero(jsonWriter, "shearY", boneModel.setupShearY, 2);
            if (boneModel.transformMode != TransformMode.normal) {
                jsonWriter.set("transform", boneModel.transformMode.name());
            }
            this.writeIfTrue(jsonWriter, "skin", boneModel.skinDependent);
            if (nonessential && !boneModel.color.equals(BoneModel.defaultColor)) {
                jsonWriter.set("color", boneModel.color.toString());
            }
            jsonWriter.pop();
        }
        jsonWriter.pop();
        if (plan.slots.notEmpty()) {
            jsonWriter.array("slots");
            for (SlotModel slot : plan.slots) {
                jsonWriter.object();
                jsonWriter.set("name", slot.name.trim());
                jsonWriter.set("bone", slot.bone.name.trim());
                if (!slot.setupColor.equals(Color.WHITE)) {
                    jsonWriter.set("color", slot.setupColor.toString());
                }
                if (slot.hasDarkColor) {
                    jsonWriter.set("dark", slot.setupDarkColor.toString().substring(0, 6));
                }
                AttachmentModel setupAttachment = SkeletonExportPlan.exportedSetupAttachment(slot);
                if (setupAttachment != null) {
                    jsonWriter.set("attachment", setupAttachment.name.trim());
                }
                if (slot.blendMode != BlendMode.normal) {
                    jsonWriter.set("blend", slot.blendMode.name());
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.ikConstraints.notEmpty()) {
            jsonWriter.array("ik");
            for (IkConstraintModel ikConstraintModel : plan.ikConstraints) {
                jsonWriter.object();
                jsonWriter.set("name", ikConstraintModel.name.trim());
                this.writeNonZero(jsonWriter, "order", plan.orderOf(ikConstraintModel), 0);
                this.writeIfTrue(jsonWriter, "skin", ikConstraintModel.skins.notEmpty());
                this.writeNames(jsonWriter, ikConstraintModel.bones, "bones");
                jsonWriter.set("target", ikConstraintModel.targetBone.name.trim());
                this.writeNonOne(jsonWriter, "mix", ikConstraintModel.setupMix, 4);
                this.writeNonZero(jsonWriter, "softness", ikConstraintModel.setupSoftness, 2);
                if (ikConstraintModel.setupBendDirection != 1) {
                    jsonWriter.set("bendPositive", Boolean.FALSE);
                }
                this.writeIfTrue(jsonWriter, "compress", SkeletonExportPlan.ikCompress(ikConstraintModel, ikConstraintModel.setupCompress));
                this.writeIfTrue(jsonWriter, "stretch", ikConstraintModel.setupStretch);
                if (ikConstraintModel.uniform && ikConstraintModel.bones.size == 1) {
                    jsonWriter.set("uniform", Boolean.TRUE);
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.transformConstraints.notEmpty()) {
            jsonWriter.array("transform");
            for (TransformConstraintModel transformConstraint : plan.transformConstraints) {
                jsonWriter.object();
                jsonWriter.set("name", transformConstraint.name.trim());
                this.writeNonZero(jsonWriter, "order", plan.orderOf(transformConstraint), 0);
                this.writeIfTrue(jsonWriter, "skin", transformConstraint.skins.notEmpty());
                this.writeNames(jsonWriter, transformConstraint.bones, "bones");
                jsonWriter.set("target", transformConstraint.targetBone.name.trim());
                this.writeNonZero(jsonWriter, "rotation", transformConstraint.offsetRotation, 2);
                this.writeIfTrue(jsonWriter, "local", transformConstraint.local);
                this.writeIfTrue(jsonWriter, "relative", transformConstraint.relative);
                this.writeNonZero(jsonWriter, "x", transformConstraint.offsetX, 2);
                this.writeNonZero(jsonWriter, "y", transformConstraint.offsetY, 2);
                this.writeNonZero(jsonWriter, "scaleX", transformConstraint.offsetScaleX, 4);
                this.writeNonZero(jsonWriter, "scaleY", transformConstraint.offsetScaleY, 4);
                this.writeNonZero(jsonWriter, "shearY", transformConstraint.offsetShearY, 2);
                this.writeNonOne(jsonWriter, "rotateMix", transformConstraint.setupRotateMix, 4);
                this.writeNonOne(jsonWriter, "translateMix", transformConstraint.setupTranslateMix, 4);
                this.writeNonOne(jsonWriter, "scaleMix", transformConstraint.setupScaleMix, 4);
                this.writeNonOne(jsonWriter, "shearMix", transformConstraint.setupShearMix, 4);
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.pathConstraints.notEmpty()) {
            jsonWriter.array("path");
            for (PathConstraintModel pathConstraint : plan.pathConstraints) {
                jsonWriter.object();
                jsonWriter.set("name", pathConstraint.name.trim());
                this.writeNonZero(jsonWriter, "order", plan.orderOf(pathConstraint), 0);
                this.writeIfTrue(jsonWriter, "skin", pathConstraint.skins.notEmpty());
                this.writeNames(jsonWriter, pathConstraint.bones, "bones");
                jsonWriter.set("target", pathConstraint.targetSlot.name.trim());
                if (pathConstraint.positionMode != PositionMode.percent) {
                    jsonWriter.set("positionMode", pathConstraint.positionMode.name());
                }
                if (pathConstraint.spacingMode != SpacingMode.length) {
                    jsonWriter.set("spacingMode", pathConstraint.spacingMode.name());
                }
                if (pathConstraint.rotateMode != RotateMode.tangent) {
                    jsonWriter.set("rotateMode", pathConstraint.rotateMode.name());
                }
                this.writeNonZero(jsonWriter, "rotation", pathConstraint.offsetRotation, 2);
                this.writeNonZero(jsonWriter, "position", pathConstraint.setupPosition, 4);
                this.writeNonZero(jsonWriter, "spacing", pathConstraint.setupSpacing, 4);
                this.writeNonOne(jsonWriter, "rotateMix", pathConstraint.setupRotateMix, 4);
                this.writeNonOne(jsonWriter, "translateMix", pathConstraint.setupTranslateMix, 4);
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.hasAttachments || plan.exportedSkins.notEmpty()) {
            jsonWriter.array("skins");
            if (plan.defaultSkin.entryMap.notEmpty()) {
                jsonWriter.object();
                jsonWriter.set("name", "default");
                jsonWriter.object("attachments");
                for (Entry<SlotModel, Array<AttachmentModel>> entry : plan.defaultSkin) {
                    jsonWriter.object(entry.key.name.trim());
                    for (AttachmentModel attachment : entry.value) {
                        this.writeAttachment(jsonWriter, attachment.name.trim(), attachment, nonessential);
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
                jsonWriter.pop();
            }
            for (int i = 0; i < plan.exportedSkins.size; ++i) {
                SkinModel exportedSkin = plan.exportedSkins.get(i);
                IndexedMultiMap<SlotModel, AttachmentModel> skinAttachments = plan.skinAttachments.get(i);
                jsonWriter.object();
                jsonWriter.set("name", exportedSkin.getFullPath());
                this.writeNames(jsonWriter, exportedSkin.bones, "bones");
                this.writeNames(jsonWriter, SkeletonExportPlan.skinConstraints(exportedSkin, IkConstraintModel.class), "ik");
                this.writeNames(jsonWriter, SkeletonExportPlan.skinConstraints(exportedSkin, TransformConstraintModel.class), "transform");
                this.writeNames(jsonWriter, SkeletonExportPlan.skinConstraints(exportedSkin, PathConstraintModel.class), "path");
                if (skinAttachments.entryMap.notEmpty()) {
                    jsonWriter.object("attachments");
                    for (Entry<SlotModel, Array<AttachmentModel>> attachmentEntry : skinAttachments) {
                        jsonWriter.object(attachmentEntry.key.name.trim());
                        for (AttachmentModel attachment : attachmentEntry.value) {
                            this.writeAttachment(jsonWriter, attachment.skinPlaceholder.name.trim(), attachment, nonessential);
                        }
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.events.notEmpty()) {
            jsonWriter.object("events");
            for (EventModel event : plan.events) {
                jsonWriter.object(event.getFullPath());
                if (event.intValue != 0) {
                    jsonWriter.set("int", event.intValue);
                }
                if (event.floatValue != 0.0f) {
                    jsonWriter.set("float", Float.valueOf(event.floatValue));
                }
                if (event.stringValue.length() > 0) {
                    jsonWriter.set("string", event.stringValue);
                }
                if (event.hasAudioPath()) {
                    jsonWriter.set("audio", event.audioPath);
                    this.writeNonOne(jsonWriter, "volume", event.volume, 4);
                    this.writeNonZero(jsonWriter, "balance", event.balance, 4);
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (plan.animations.notEmpty()) {
            jsonWriter.object("animations");
            for (SkeletonExportPlan.AnimationPlan animationPlan : plan.animations) {
                jsonWriter.object(animationPlan.animation.getFullPath());
                this.writeAnimation(jsonWriter, animationPlan);
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        jsonWriter.close();
    }

    private void writeAttachment(JsonWriter jsonWriter, String name, AttachmentModel attachment, boolean nonessential) throws IOException {
        jsonWriter.object(name);
        if (!attachment.name.trim().equals(name)) {
            jsonWriter.set("name", attachment.name.trim());
        }
        if (attachment instanceof RegionAttachmentModel) {
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)attachment;
            if (regionAttachmentModel.getImagePath().length() > 0 && !regionAttachmentModel.getImagePath().equals(regionAttachmentModel.getItemName())) {
                jsonWriter.set("path", regionAttachmentModel.getImagePath());
            }
            if (!regionAttachmentModel.color.equals(Color.WHITE)) {
                jsonWriter.set("color", regionAttachmentModel.color.toString());
            }
            this.writeNonZero(jsonWriter, "x", regionAttachmentModel.x, 2);
            this.writeNonZero(jsonWriter, "y", regionAttachmentModel.y, 2);
            this.writeNonOne(jsonWriter, "scaleX", regionAttachmentModel.scaleX, 4);
            this.writeNonOne(jsonWriter, "scaleY", regionAttachmentModel.scaleY, 4);
            this.writeNonZero(jsonWriter, "rotation", regionAttachmentModel.rotation, 2);
            jsonWriter.set("width", SkeletonJsonExporter.roundNumber(regionAttachmentModel.width, 2));
            jsonWriter.set("height", SkeletonJsonExporter.roundNumber(regionAttachmentModel.height, 2));
        } else if (attachment instanceof PointAttachmentModel) {
            PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)attachment;
            jsonWriter.set("type", "point");
            if (nonessential && !pointAttachmentModel.color.equals(PointAttachmentModel.defaultColor)) {
                jsonWriter.set("color", pointAttachmentModel.color.toString());
            }
            this.writeNonZero(jsonWriter, "x", pointAttachmentModel.x, 2);
            this.writeNonZero(jsonWriter, "y", pointAttachmentModel.y, 2);
            this.writeNonZero(jsonWriter, "rotation", pointAttachmentModel.rotation, 2);
        } else if (attachment instanceof MeshAttachmentModel) {
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)attachment;
            jsonWriter.set("type", meshAttachmentModel.isLinkedMesh() ? "linkedmesh" : "mesh");
            if (meshAttachmentModel.getImagePath().length() > 0 && !meshAttachmentModel.getImagePath().equals(meshAttachmentModel.getItemName())) {
                jsonWriter.set("path", meshAttachmentModel.getImagePath());
            }
            if (!meshAttachmentModel.color.equals(Color.WHITE)) {
                jsonWriter.set("color", meshAttachmentModel.color.toString());
            }
            int count;
            if (meshAttachmentModel.isUnlinkedMesh()) {
                jsonWriter.array("uvs");
                count = meshAttachmentModel.regionUvs.size;
                for (int j = 0; j < count; ++j) {
                    jsonWriter.value(SkeletonJsonExporter.roundNumber(meshAttachmentModel.regionUvs.get(j), 5));
                }
                jsonWriter.pop();
                jsonWriter.array("triangles");
                count = meshAttachmentModel.triangles.size;
                for (int j = 0; j < count; ++j) {
                    jsonWriter.value(meshAttachmentModel.triangles.get(j));
                }
                jsonWriter.pop();
                jsonWriter.array("vertices");
                float[] vertices = meshAttachmentModel.weights.exportVertices();
                count = vertices.length;
                for (int j = 0; j < count; ++j) {
                    float coordinate = vertices[j];
                    jsonWriter.value(SkeletonJsonExporter.roundNumber(coordinate, 5));
                }
                jsonWriter.pop();
                jsonWriter.set("hull", meshAttachmentModel.hullLength / 2);
            } else {
                if (meshAttachmentModel.parentMesh.hasSkinPlaceholder()) {
                    jsonWriter.set("skin", meshAttachmentModel.parentMesh.skin.getFullPath());
                    jsonWriter.set("parent", meshAttachmentModel.parentMesh.skinPlaceholder.name.trim());
                } else {
                    jsonWriter.set("parent", meshAttachmentModel.parentMesh.name.trim());
                }
                if (!meshAttachmentModel.inheritDeform) {
                    jsonWriter.set("deform", meshAttachmentModel.inheritDeform);
                }
            }
            if (nonessential) {
                if (meshAttachmentModel.isUnlinkedMesh()) {
                    jsonWriter.array("edges");
                    count = meshAttachmentModel.edges.size;
                    for (int j = 0; j < count; ++j) {
                        jsonWriter.value(meshAttachmentModel.edges.get(j));
                    }
                    jsonWriter.pop();
                }
                jsonWriter.set("width", Float.valueOf(meshAttachmentModel.x));
                jsonWriter.set("height", Float.valueOf(meshAttachmentModel.y));
            }
        } else if (attachment instanceof BoundingBoxAttachmentModel) {
            BoundingBoxAttachmentModel boundingBoxAttachmentModel = (BoundingBoxAttachmentModel)attachment;
            jsonWriter.set("type", "boundingbox");
            jsonWriter.set("vertexCount", boundingBoxAttachmentModel.vertices.size >> 1);
            jsonWriter.array("vertices");
            float[] vertices = boundingBoxAttachmentModel.weights.exportVertices();
            int count = vertices.length;
            for (int j = 0; j < count; ++j) {
                float coordinate = vertices[j];
                jsonWriter.value(SkeletonJsonExporter.roundNumber(coordinate, 5));
            }
            jsonWriter.pop();
            if (nonessential && !boundingBoxAttachmentModel.color.equals(BoundingBoxAttachmentModel.defaultColor)) {
                jsonWriter.set("color", boundingBoxAttachmentModel.color.toString());
            }
        } else if (attachment instanceof ClippingAttachmentModel) {
            ClippingAttachmentModel clippingAttachmentModel = (ClippingAttachmentModel)attachment;
            jsonWriter.set("type", "clipping");
            jsonWriter.set("end", clippingAttachmentModel.endSlot.name.trim());
            jsonWriter.set("vertexCount", clippingAttachmentModel.vertices.size >> 1);
            jsonWriter.array("vertices");
            float[] vertices = clippingAttachmentModel.weights.exportVertices();
            int count = vertices.length;
            for (int j = 0; j < count; ++j) {
                float coordinate = vertices[j];
                jsonWriter.value(SkeletonJsonExporter.roundNumber(coordinate, 5));
            }
            jsonWriter.pop();
            if (nonessential && !clippingAttachmentModel.color.equals(ClippingAttachmentModel.defaultColor)) {
                jsonWriter.set("color", clippingAttachmentModel.color.toString());
            }
        } else if (attachment instanceof PathAttachmentModel) {
            PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)attachment;
            jsonWriter.set("type", "path");
            this.writeIfTrue(jsonWriter, "closed", pathAttachmentModel.closed);
            if (!pathAttachmentModel.constantSpeed) {
                jsonWriter.set("constantSpeed", Boolean.FALSE);
            }
            jsonWriter.array("lengths");
            float[] lengths = pathAttachmentModel.lengths;
            int lengthCount = lengths.length;
            for (int j = 0; j < lengthCount; ++j) {
                jsonWriter.value(SkeletonJsonExporter.roundNumber(lengths[j], 2));
            }
            jsonWriter.pop();
            jsonWriter.set("vertexCount", pathAttachmentModel.vertices.size >> 1);
            jsonWriter.array("vertices");
            for (float coordinate : pathAttachmentModel.weights.exportVertices()) {
                jsonWriter.value(SkeletonJsonExporter.roundNumber(coordinate, 5));
            }
            jsonWriter.pop();
            if (nonessential && !pathAttachmentModel.color.equals(PathAttachmentModel.defaultColor)) {
                jsonWriter.set("color", pathAttachmentModel.color.toString());
            }
        } else {
            throw new RuntimeException();
        }
        jsonWriter.pop();
    }

    private void writeAnimation(JsonWriter jsonWriter, SkeletonExportPlan.AnimationPlan animationPlan) throws IOException {
        float fps = animationPlan.animation.skeleton.project.fps;
        IndexedMultiMap<SlotModel, TimelineModel> slotTimelines = animationPlan.slotTimelines;
        if (slotTimelines.entryMap.notEmpty()) {
            jsonWriter.object("slots");
            for (Entry<SlotModel, Array<TimelineModel>> entry : slotTimelines) {
                jsonWriter.object(entry.key.name.trim());
                for (TimelineModel slotTimeline : entry.value) {
                    if (slotTimeline.timelineClass == AttachmentTimeline.class) {
                        jsonWriter.array("attachment");
                    } else if (slotTimeline.timelineClass == TwoColorTimeline.class) {
                        jsonWriter.array(slotTimeline.slot.hasDarkColor ? "twoColor" : "color");
                    }
                    int keyCount = slotTimeline.keys.size;
                    for (int j = 0; j < keyCount; ++j) {
                        AnimationKey key = slotTimeline.keys.get(j);
                        jsonWriter.object();
                        this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                        if (slotTimeline.timelineClass == AttachmentTimeline.class) {
                            jsonWriter.set("name", key.attachmentModel == null ? null : key.attachmentModel.name.trim());
                        } else {
                            if (slotTimeline.slot.hasDarkColor) {
                                jsonWriter.set("light", key.color.toString());
                                jsonWriter.set("dark", key.darkColor.toString().substring(0, 6));
                            } else {
                                jsonWriter.set("color", key.color.toString());
                            }
                            if (j < keyCount - 1) {
                                this.writeCurve(jsonWriter, key, SkeletonExportPlan.curveOf(slotTimeline, j));
                            }
                        }
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.boneGroups.notEmpty()) {
            jsonWriter.object("bones");
            for (int g = 0; g < animationPlan.boneGroups.size; ++g) {
                TimelineGroupModel group = animationPlan.boneGroups.get(g);
                jsonWriter.object(group.bone.name.trim());
                for (TimelineModel boneTimeline : animationPlan.boneTimelines.get(g)) {
                    if (boneTimeline.timelineClass == RotateTimeline.class) {
                        jsonWriter.array("rotate");
                    } else if (boneTimeline.timelineClass == TranslateTimeline.class) {
                        jsonWriter.array("translate");
                    } else if (boneTimeline.timelineClass == ScaleTimeline.class) {
                        jsonWriter.array("scale");
                    } else {
                        jsonWriter.array("shear");
                    }
                    int decimals = boneTimeline.timelineClass == ScaleTimeline.class ? 3 : 2;
                    float defaultValue = boneTimeline.timelineClass == ScaleTimeline.class ? 1.0f : 0.0f;
                    int keyCount = boneTimeline.keys.size;
                    for (int j = 0; j < keyCount; ++j) {
                        AnimationKey animationKey = boneTimeline.keys.get(j);
                        jsonWriter.object();
                        this.writeNonZero(jsonWriter, "time", animationKey.time / fps, 4);
                        if (boneTimeline.timelineClass == RotateTimeline.class) {
                            this.writeNonZero(jsonWriter, "angle", animationKey.getAngle(), 2);
                        } else {
                            this.writeIfNotDefault(jsonWriter, "x", animationKey.getValueX(), decimals, defaultValue);
                            this.writeIfNotDefault(jsonWriter, "y", animationKey.getValueY(), decimals, defaultValue);
                        }
                        if (j < keyCount - 1) {
                            this.writeCurve(jsonWriter, animationKey, SkeletonExportPlan.curveOf(boneTimeline, j));
                        }
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.ikTimelines.notEmpty()) {
            jsonWriter.object("ik");
            Iterator<TimelineModel> timelineIterator = animationPlan.ikTimelines.values();
            while (timelineIterator.hasNext()) {
                TimelineModel constraintTimeline = timelineIterator.next();
                jsonWriter.array(constraintTimeline.ikConstraint.name.trim());
                int keyCount = constraintTimeline.keys.size;
                for (int j = 0; j < keyCount; ++j) {
                    AnimationKey key = constraintTimeline.keys.get(j);
                    jsonWriter.object();
                    this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                    this.writeNonOne(jsonWriter, "mix", key.getMix(), 4);
                    this.writeNonZero(jsonWriter, "softness", key.getSoftness(), 2);
                    if (key.getBendDirection() != 1) {
                        jsonWriter.set("bendPositive", Boolean.FALSE);
                    }
                    this.writeIfTrue(jsonWriter, "compress", SkeletonExportPlan.ikCompress(constraintTimeline.ikConstraint, key.isCompress()));
                    this.writeIfTrue(jsonWriter, "stretch", key.isStretch());
                    if (j < keyCount - 1) {
                        this.writeCurve(jsonWriter, key, SkeletonExportPlan.curveOf(constraintTimeline, j));
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.transformTimelines.notEmpty()) {
            jsonWriter.object("transform");
            Iterator<TimelineModel> timelineIterator = animationPlan.transformTimelines.values();
            while (timelineIterator.hasNext()) {
                TimelineModel timelineModel = timelineIterator.next();
                jsonWriter.array(timelineModel.transformConstraint.name.trim());
                int keyCount = timelineModel.keys.size;
                for (int j = 0; j < keyCount; ++j) {
                    AnimationKey key = timelineModel.keys.get(j);
                    jsonWriter.object();
                    this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                    this.writeNonOne(jsonWriter, "rotateMix", key.getRotateMix(), 4);
                    this.writeNonOne(jsonWriter, "translateMix", key.getTranslateMix(), 4);
                    this.writeNonOne(jsonWriter, "scaleMix", key.getScaleMix(), 4);
                    this.writeNonOne(jsonWriter, "shearMix", key.getShearMix(), 4);
                    if (j < keyCount - 1) {
                        this.writeCurve(jsonWriter, key, SkeletonExportPlan.curveOf(timelineModel, j));
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.pathTimelines.entryMap.notEmpty()) {
            jsonWriter.object("path");
            Iterator<Array<TimelineModel>> timelinesIterator = animationPlan.pathTimelines.entryMap.values();
            while (timelinesIterator.hasNext()) {
                Array<TimelineModel> timelines = timelinesIterator.next();
                PathConstraintModel pathConstraint = timelines.first().pathConstraint;
                jsonWriter.object(pathConstraint.name.trim());
                for (TimelineModel timeline : timelines) {
                    Class<?> timelineClass = timeline.timelineClass;
                    String property;
                    if (timelineClass == PathConstraintPositionTimeline.class) {
                        property = "position";
                    } else if (timelineClass == PathConstraintSpacingTimeline.class) {
                        property = "spacing";
                    } else if (timelineClass == PathConstraintMixTimeline.class) {
                        property = "mix";
                    } else {
                        throw new RuntimeException();
                    }
                    jsonWriter.array(property);
                    int keyCount = timeline.keys.size;
                    for (int j = 0; j < keyCount; ++j) {
                        AnimationKey key = timeline.keys.get(j);
                        jsonWriter.object();
                        this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                        if (timelineClass == PathConstraintPositionTimeline.class || timelineClass == PathConstraintSpacingTimeline.class) {
                            this.writeNonZero(jsonWriter, property, key.getPathValue(), 4);
                        } else {
                            this.writeNonOne(jsonWriter, "rotateMix", key.getRotateMix(), 4);
                            this.writeNonOne(jsonWriter, "translateMix", key.getTranslateMix(), 4);
                        }
                        if (j < keyCount - 1) {
                            this.writeCurve(jsonWriter, key, SkeletonExportPlan.curveOf(timeline, j));
                        }
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.deformTimelines.notEmpty()) {
            jsonWriter.object("deform");
            ObjectMap.Entries<String, IndexedMultiMap<SlotModel, TimelineModel>> entries = animationPlan.deformTimelines.entries();
            while (entries.hasNext()) {
                Entry<String, IndexedMultiMap<SlotModel, TimelineModel>> skinEntry = entries.next();
                jsonWriter.object(skinEntry.key);
                IndexedMultiMap<SlotModel, TimelineModel> slotDeforms = skinEntry.value;
                for (Entry<SlotModel, Array<TimelineModel>> slotEntry : slotDeforms) {
                    jsonWriter.object(slotEntry.key.name.trim());
                    for (TimelineModel deformTimeline : slotEntry.value) {
                        if (deformTimeline.targetAttachment.hasSkinPlaceholder()) {
                            jsonWriter.array(deformTimeline.targetAttachment.skinPlaceholder.name.trim());
                        } else {
                            jsonWriter.array(deformTimeline.targetAttachment.name.trim());
                        }
                        int keyCount = deformTimeline.keys.size;
                        for (int j = 0; j < keyCount; ++j) {
                            AnimationKey key = deformTimeline.keys.get(j);
                            jsonWriter.object();
                            this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                            SkeletonExportPlan.DeformSlice slice = SkeletonExportPlan.deformSlice(deformTimeline, key);
                            if (slice.length() > 0) {
                                this.writeNonZero(jsonWriter, "offset", slice.start, 0);
                                jsonWriter.array("vertices");
                                for (int i = slice.start; i < slice.end; ++i) {
                                    jsonWriter.value(SkeletonJsonExporter.roundNumber(slice.vertices.get(i), 5));
                                }
                                jsonWriter.pop();
                            }
                            if (j < keyCount - 1) {
                                this.writeCurve(jsonWriter, key, SkeletonExportPlan.curveOf(deformTimeline, j));
                            }
                            jsonWriter.pop();
                        }
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.drawOrderKeys != null) {
            jsonWriter.array("drawOrder");
            for (AnimationKey key : animationPlan.drawOrderKeys) {
                jsonWriter.object();
                this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                if (key.drawOrderOffsets.notEmpty()) {
                    jsonWriter.array("offsets");
                    for (SkeletonSlotLookup skeletonSlotLookup : key.drawOrderOffsets) {
                        jsonWriter.object();
                        jsonWriter.set("slot", skeletonSlotLookup.slotModel.name.trim());
                        jsonWriter.set("offset", skeletonSlotLookup.intValue);
                        jsonWriter.pop();
                    }
                    jsonWriter.pop();
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
        if (animationPlan.eventKeys.notEmpty()) {
            jsonWriter.array("events");
            for (AnimationKey key : animationPlan.eventKeys) {
                EventKey eventKey = key.eventKey;
                jsonWriter.object();
                this.writeNonZero(jsonWriter, "time", key.time / fps, 4);
                jsonWriter.set("name", eventKey.eventModel.getFullPath());
                if (eventKey.intValue != eventKey.eventModel.intValue) {
                    jsonWriter.set("int", eventKey.intValue);
                }
                if (eventKey.floatValue != eventKey.eventModel.floatValue) {
                    jsonWriter.set("float", Float.valueOf(eventKey.floatValue));
                }
                if (!eventKey.stringValue.equals(eventKey.eventModel.stringValue)) {
                    jsonWriter.set("string", eventKey.stringValue);
                }
                if (eventKey.eventModel.hasAudioPath()) {
                    if (eventKey.volume != eventKey.eventModel.volume) {
                        jsonWriter.set("volume", Float.valueOf(eventKey.volume));
                    }
                    if (eventKey.balance != eventKey.eventModel.balance) {
                        jsonWriter.set("balance", Float.valueOf(eventKey.balance));
                    }
                }
                jsonWriter.pop();
            }
            jsonWriter.pop();
        }
    }

    private void writeNonZero(JsonWriter jsonWriter, String name, float value, int decimals) throws IOException {
        this.writeIfNotDefault(jsonWriter, name, value, decimals, 0.0f);
    }

    private void writeNonOne(JsonWriter jsonWriter, String name, float value, int decimals) throws IOException {
        this.writeIfNotDefault(jsonWriter, name, value, decimals, 1.0f);
    }

    private void writeIfNotDefault(JsonWriter jsonWriter, String name, float rawValue, int decimals, float defaultValue) throws IOException {
        Number number = SkeletonJsonExporter.roundNumber(rawValue, decimals);
        if (number instanceof Long ? ((Long)number).longValue() == defaultValue : number instanceof Float && ((Float)number).floatValue() == defaultValue) {
            return;
        }
        jsonWriter.set(name, number);
    }

    private void writeIfTrue(JsonWriter jsonWriter, String name, boolean value) throws IOException {
        if (value) {
            jsonWriter.set(name, Boolean.TRUE);
        }
    }

    private void writeNames(JsonWriter jsonWriter, Array<? extends NamedItem> items, String name) throws IOException {
        if (items.notEmpty()) {
            jsonWriter.array(name);
            for (NamedItem namedItem : items) {
                jsonWriter.value(namedItem.getItemName().trim());
            }
            jsonWriter.pop();
        }
    }

    private void writeCurve(JsonWriter jsonWriter, AnimationKey animationKey, CurveType curveType) throws IOException {
        if (curveType == CurveType.linear) {
            return;
        }
        if (curveType == CurveType.stepped) {
            jsonWriter.set("curve", "stepped");
            return;
        }
        jsonWriter.set("curve", SkeletonJsonExporter.roundNumber(animationKey.cx1, 3));
        this.writeNonZero(jsonWriter, "c2", animationKey.cy1, 2);
        this.writeNonOne(jsonWriter, "c3", animationKey.cx2, 3);
        this.writeNonOne(jsonWriter, "c4", animationKey.cy2, 2);
    }

    public static Number roundNumber(float value, int decimals) {
        float rounded = EditorGlobals.roundDecimals(value, decimals);
        if (String.valueOf(rounded).endsWith(".0")) {
            return (long)rounded;
        }
        return Float.valueOf(rounded);
    }
}

