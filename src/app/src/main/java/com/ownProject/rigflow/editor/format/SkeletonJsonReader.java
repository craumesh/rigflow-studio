package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import com.ownProject.rigflow.editor.model.LinkedMeshRef;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentType;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;

public class SkeletonJsonReader {
    private final AttachmentLoader attachmentLoader;
    public float scale = 1.0f;
    private Array<LinkedMeshRef> linkedMeshes = new Array<>();

    public SkeletonJsonReader(AttachmentLoader attachmentLoader) {
        if (attachmentLoader == null) {
            throw new IllegalArgumentException("attachmentLoader cannot be null.");
        }
        this.attachmentLoader = attachmentLoader;
    }

    protected JsonValue parseJson(FileHandle fileHandle) {
        if (fileHandle == null) {
            throw new IllegalArgumentException("file cannot be null.");
        }
        return new JsonReader().parse(fileHandle);
    }

    public final SkeletonData readSkeletonData(FileHandle fileHandle) {
        if (fileHandle == null) {
            throw new IllegalArgumentException("file cannot be null.");
        }
        float scaleFactor = this.scale;
        SkeletonData skeletonData = new SkeletonData();
        skeletonData.name = fileHandle.nameWithoutExtension();
        JsonValue root = this.parseJson(fileHandle);
        JsonValue skeletonMap = root.get("skeleton");
        if (skeletonMap != null) {
            skeletonData.hash = skeletonMap.getString("hash", (String)null);
            skeletonData.version = skeletonMap.getString("rigflow", (String)null);
            skeletonData.x = skeletonMap.getFloat("x", 0.0f);
            skeletonData.y = skeletonMap.getFloat("y", 0.0f);
            skeletonData.width = skeletonMap.getFloat("width", 0.0f);
            skeletonData.height = skeletonMap.getFloat("height", 0.0f);
            skeletonData.fps = skeletonMap.getFloat("fps", 30.0f);
            skeletonData.imagesPath = skeletonMap.getString("images", (String)null);
            skeletonData.audioPath = skeletonMap.getString("audio", (String)null);
        }
        for (JsonValue boneMap = root.getChild("bones"); boneMap != null; boneMap = boneMap.next) {
            BoneData parent = null;
            String parentName = boneMap.getString("parent", (String)null);
            if (parentName != null) {
                parent = skeletonData.findBone(parentName);
                if (parent == null) {
                    throw new SerializationException("Parent bone not found: " + parentName);
                }
            }
            BoneData boneData = new BoneData(skeletonData.bones.size, boneMap.getString("name"), parent);
            boneData.length = boneMap.getFloat("length", 0.0f) * scaleFactor;
            boneData.x = boneMap.getFloat("x", 0.0f) * scaleFactor;
            boneData.y = boneMap.getFloat("y", 0.0f) * scaleFactor;
            boneData.rotation = boneMap.getFloat("rotation", 0.0f);
            boneData.scaleX = boneMap.getFloat("scaleX", 1.0f);
            boneData.scaleY = boneMap.getFloat("scaleY", 1.0f);
            boneData.shearX = boneMap.getFloat("shearX", 0.0f);
            boneData.shearY = boneMap.getFloat("shearY", 0.0f);
            boneData.transformMode = TransformMode.valueOf(boneMap.getString("transform", TransformMode.normal.name()));
            boneData.skinRequired = boneMap.getBoolean("skin", false);
            String color = boneMap.getString("color", (String)null);
            if (color != null) {
                boneData.color.set(Color.valueOf(color));
            }
            skeletonData.bones.add(boneData);
        }
        for (JsonValue slotMap = root.getChild("slots"); slotMap != null; slotMap = slotMap.next) {
            String name = slotMap.getString("name");
            String boneName = slotMap.getString("bone");
            BoneData bone = skeletonData.findBone(boneName);
            if (bone == null) {
                throw new SerializationException("Slot bone not found: " + boneName);
            }
            SlotData slotData = new SlotData(skeletonData.slots.size, name, bone);
            String colorHex = slotMap.getString("color", (String)null);
            if (colorHex != null) {
                slotData.color.set(Color.valueOf(colorHex));
            }
            String dark = slotMap.getString("dark", (String)null);
            if (dark != null) {
                slotData.darkColor = Color.valueOf(dark);
            }
            slotData.attachmentName = slotMap.getString("attachment", (String)null);
            slotData.blendMode = BlendMode.valueOf(slotMap.getString("blend", BlendMode.normal.name()));
            skeletonData.slots.add(slotData);
        }
        for (JsonValue constraintMap = root.getChild("ik"); constraintMap != null; constraintMap = constraintMap.next) {
            IkConstraintData ikConstraintData = new IkConstraintData(constraintMap.getString("name"));
            ikConstraintData.order = constraintMap.getInt("order", 0);
            ikConstraintData.skinRequired = constraintMap.getBoolean("skin", false);
            for (JsonValue boneMap = constraintMap.getChild("bones"); boneMap != null; boneMap = boneMap.next) {
                BoneData bone = skeletonData.findBone(boneMap.asString());
                if (bone == null) {
                    throw new SerializationException("IK bone not found: " + boneMap);
                }
                ikConstraintData.bones.add(bone);
            }
            String targetName = constraintMap.getString("target");
            ikConstraintData.target = skeletonData.findBone(targetName);
            if (ikConstraintData.target == null) {
                throw new SerializationException("IK target bone not found: " + targetName);
            }
            ikConstraintData.mix = constraintMap.getFloat("mix", 1.0f);
            ikConstraintData.softness = constraintMap.getFloat("softness", 0.0f) * scaleFactor;
            ikConstraintData.bendDirection = constraintMap.getBoolean("bendPositive", true) ? 1 : -1;
            ikConstraintData.shouldCompress = constraintMap.getBoolean("compress", false);
            ikConstraintData.shouldStretch = constraintMap.getBoolean("stretch", false);
            ikConstraintData.isUniform = constraintMap.getBoolean("uniform", false);
            skeletonData.ikConstraints.add(ikConstraintData);
        }
        for (JsonValue constraintMap = root.getChild("transform"); constraintMap != null; constraintMap = constraintMap.next) {
            TransformConstraintData transformConstraintData = new TransformConstraintData(constraintMap.getString("name"));
            transformConstraintData.order = constraintMap.getInt("order", 0);
            transformConstraintData.skinRequired = constraintMap.getBoolean("skin", false);
            for (JsonValue boneMap = constraintMap.getChild("bones"); boneMap != null; boneMap = boneMap.next) {
                BoneData bone = skeletonData.findBone(boneMap.asString());
                if (bone == null) {
                    throw new SerializationException("Transform constraint bone not found: " + boneMap);
                }
                transformConstraintData.bones.add(bone);
            }
            String targetName = constraintMap.getString("target");
            transformConstraintData.target = skeletonData.findBone(targetName);
            if (transformConstraintData.target == null) {
                throw new SerializationException("Transform constraint target bone not found: " + targetName);
            }
            transformConstraintData.local = constraintMap.getBoolean("local", false);
            transformConstraintData.relative = constraintMap.getBoolean("relative", false);
            transformConstraintData.rotationOffset = constraintMap.getFloat("rotation", 0.0f);
            transformConstraintData.translationXOffset = constraintMap.getFloat("x", 0.0f) * scaleFactor;
            transformConstraintData.translationYOffset = constraintMap.getFloat("y", 0.0f) * scaleFactor;
            transformConstraintData.scaleXOffset = constraintMap.getFloat("scaleX", 0.0f);
            transformConstraintData.scaleYOffset = constraintMap.getFloat("scaleY", 0.0f);
            transformConstraintData.shearYOffset = constraintMap.getFloat("shearY", 0.0f);
            transformConstraintData.rotationMix = constraintMap.getFloat("rotateMix", 1.0f);
            transformConstraintData.translationMix = constraintMap.getFloat("translateMix", 1.0f);
            transformConstraintData.scaleMix = constraintMap.getFloat("scaleMix", 1.0f);
            transformConstraintData.shearMix = constraintMap.getFloat("shearMix", 1.0f);
            skeletonData.transformConstraints.add(transformConstraintData);
        }
        for (JsonValue constraintMap = root.getChild("path"); constraintMap != null; constraintMap = constraintMap.next) {
            PathConstraintData pathConstraintData = new PathConstraintData(constraintMap.getString("name"));
            pathConstraintData.order = constraintMap.getInt("order", 0);
            pathConstraintData.skinRequired = constraintMap.getBoolean("skin", false);
            for (JsonValue boneMap = constraintMap.getChild("bones"); boneMap != null; boneMap = boneMap.next) {
                BoneData bone = skeletonData.findBone(boneMap.asString());
                if (bone == null) {
                    throw new SerializationException("Path bone not found: " + boneMap);
                }
                pathConstraintData.bones.add(bone);
            }
            String targetName = constraintMap.getString("target");
            pathConstraintData.target = skeletonData.findSlot(targetName);
            if (pathConstraintData.target == null) {
                throw new SerializationException("Path target slot not found: " + targetName);
            }
            pathConstraintData.positionMode = PositionMode.valueOf(constraintMap.getString("positionMode", "percent"));
            pathConstraintData.spacingMode = SpacingMode.valueOf(constraintMap.getString("spacingMode", "length"));
            pathConstraintData.rotateMode = RotateMode.valueOf(constraintMap.getString("rotateMode", "tangent"));
            pathConstraintData.offsetRotation = constraintMap.getFloat("rotation", 0.0f);
            pathConstraintData.position = constraintMap.getFloat("position", 0.0f);
            if (pathConstraintData.positionMode == PositionMode.fixed) {
                pathConstraintData.position *= scaleFactor;
            }
            pathConstraintData.spacing = constraintMap.getFloat("spacing", 0.0f);
            if (pathConstraintData.spacingMode == SpacingMode.length || pathConstraintData.spacingMode == SpacingMode.fixed) {
                pathConstraintData.spacing *= scaleFactor;
            }
            pathConstraintData.rotateMix = constraintMap.getFloat("rotateMix", 1.0f);
            pathConstraintData.translateMix = constraintMap.getFloat("translateMix", 1.0f);
            skeletonData.pathConstraints.add(pathConstraintData);
        }
        for (JsonValue skinMap = root.getChild("skins"); skinMap != null; skinMap = skinMap.next) {
            Skin skin = new Skin(skinMap.getString("name"));
            for (JsonValue boneMap = skinMap.getChild("bones"); boneMap != null; boneMap = boneMap.next) {
                BoneData bone = skeletonData.findBone(boneMap.asString());
                if (bone == null) {
                    throw new SerializationException("Skin bone not found: " + boneMap);
                }
                skin.bones.add(bone);
            }
            for (JsonValue ikMap = skinMap.getChild("ik"); ikMap != null; ikMap = ikMap.next) {
                IkConstraintData ikConstraintData = skeletonData.findIkConstraint(ikMap.asString());
                if (ikConstraintData == null) {
                    throw new SerializationException("Skin IK constraint not found: " + ikMap);
                }
                skin.constraints.add(ikConstraintData);
            }
            for (JsonValue transformMap = skinMap.getChild("transform"); transformMap != null; transformMap = transformMap.next) {
                TransformConstraintData transformConstraintData = skeletonData.findTransformConstraint(transformMap.asString());
                if (transformConstraintData == null) {
                    throw new SerializationException("Skin transform constraint not found: " + transformMap);
                }
                skin.constraints.add(transformConstraintData);
            }
            for (JsonValue pathMap = skinMap.getChild("path"); pathMap != null; pathMap = pathMap.next) {
                PathConstraintData pathConstraintData = skeletonData.findPathConstraint(pathMap.asString());
                if (pathConstraintData == null) {
                    throw new SerializationException("Skin path constraint not found: " + pathMap);
                }
                skin.constraints.add(pathConstraintData);
            }
            for (JsonValue slotMap = skinMap.getChild("attachments"); slotMap != null; slotMap = slotMap.next) {
                SlotData slot = skeletonData.findSlot(slotMap.name);
                if (slot == null) {
                    throw new SerializationException("Slot not found: " + slotMap.name);
                }
                for (JsonValue attachmentMap = slotMap.child; attachmentMap != null; attachmentMap = attachmentMap.next) {
                    try {
                        Attachment attachment = this.readAttachment(attachmentMap, skin, slot.index, attachmentMap.name, skeletonData);
                        if (attachment != null) {
                            skin.setAttachment(slot.index, attachmentMap.name, attachment);
                        }
                    }
                    catch (Throwable e) {
                        throw new SerializationException("Error reading attachment: " + attachmentMap.name + ", skin: " + skin, e);
                    }
                }
            }
            skeletonData.skins.add(skin);
            if (skin.name.equals("default")) {
                skeletonData.defaultSkin = skin;
            }
        }
        int linkedMeshCount = this.linkedMeshes.size;
        for (int j = 0; j < linkedMeshCount; ++j) {
            LinkedMeshRef linkedMeshRef = this.linkedMeshes.get(j);
            Skin skin = linkedMeshRef.skin == null ? skeletonData.defaultSkin : skeletonData.findSkin(linkedMeshRef.skin);
            if (skin == null) {
                throw new SerializationException("Skin not found: " + linkedMeshRef.skin);
            }
            Attachment attachment = skin.getAttachment(linkedMeshRef.slotIndex, linkedMeshRef.parent);
            if (attachment == null) {
                throw new SerializationException("Parent mesh not found: " + linkedMeshRef.parent);
            }
            VertexAttachment deformAttachment = linkedMeshRef.inheritDeform ? (VertexAttachment)attachment : linkedMeshRef.mesh;
            linkedMeshRef.mesh.deformAttachment = deformAttachment;
            linkedMeshRef.mesh.setParentMesh((MeshAttachment)attachment);
            linkedMeshRef.mesh.updateUVs();
        }
        this.linkedMeshes.clear();
        for (JsonValue eventMap = root.getChild("events"); eventMap != null; eventMap = eventMap.next) {
            EventData eventData = new EventData(eventMap.name);
            eventData.intValue = eventMap.getInt("int", 0);
            eventData.floatValue = eventMap.getFloat("float", 0.0f);
            eventData.stringValue = eventMap.getString("string", "");
            eventData.audioPath = eventMap.getString("audio", (String)null);
            if (eventData.audioPath != null) {
                eventData.volume = eventMap.getFloat("volume", 1.0f);
                eventData.balance = eventMap.getFloat("balance", 0.0f);
            }
            skeletonData.events.add(eventData);
        }
        for (JsonValue animationMap = root.getChild("animations"); animationMap != null; animationMap = animationMap.next) {
            try {
                this.readAnimation(animationMap, animationMap.name, skeletonData);
            }
            catch (Throwable e) {
                throw new SerializationException("Error reading animation: " + animationMap.name, e);
            }
        }
        skeletonData.bones.shrink();
        skeletonData.slots.shrink();
        skeletonData.skins.shrink();
        skeletonData.events.shrink();
        skeletonData.animations.shrink();
        skeletonData.ikConstraints.shrink();
        return skeletonData;
    }

    private Attachment readAttachment(JsonValue map, Skin skin, int slotIndex, String name, SkeletonData skeletonData) {
        float scaleFactor = this.scale;
        String attachmentName = map.getString("name", name);
        String type = map.getString("type", AttachmentType.region.name());
        switch (AttachmentType.valueOf(type)) {
            case region: {
                String path = map.getString("path", attachmentName);
                RegionAttachment regionAttachment = this.attachmentLoader.newRegionAttachment(skin, attachmentName, path);
                if (regionAttachment == null) {
                    return null;
                }
                regionAttachment.path = path;
                regionAttachment.x = map.getFloat("x", 0.0f) * scaleFactor;
                regionAttachment.y = map.getFloat("y", 0.0f) * scaleFactor;
                regionAttachment.scaleX = map.getFloat("scaleX", 1.0f);
                regionAttachment.scaleY = map.getFloat("scaleY", 1.0f);
                regionAttachment.rotation = map.getFloat("rotation", 0.0f);
                regionAttachment.width = map.getFloat("width") * scaleFactor;
                regionAttachment.height = map.getFloat("height") * scaleFactor;
                String color = map.getString("color", (String)null);
                if (color != null) {
                    regionAttachment.color.set(Color.valueOf(color));
                }
                regionAttachment.updateOffset();
                return regionAttachment;
            }
            case boundingbox: {
                BoundingBoxAttachment boundingBoxAttachment = this.attachmentLoader.newBoundingBoxAttachment(skin, attachmentName);
                if (boundingBoxAttachment == null) {
                    return null;
                }
                this.readVertices(map, boundingBoxAttachment, map.getInt("vertexCount") << 1);
                String color = map.getString("color", (String)null);
                if (color != null) {
                    boundingBoxAttachment.color.set(Color.valueOf(color));
                }
                return boundingBoxAttachment;
            }
            case mesh: 
            case linkedmesh: {
                String path = map.getString("path", attachmentName);
                MeshAttachment meshAttachment = this.attachmentLoader.newMeshAttachment(skin, attachmentName, path);
                if (meshAttachment == null) {
                    return null;
                }
                meshAttachment.path = path;
                String color = map.getString("color", (String)null);
                if (color != null) {
                    meshAttachment.color.set(Color.valueOf(color));
                }
                meshAttachment.width = map.getFloat("width", 0.0f) * scaleFactor;
                meshAttachment.height = map.getFloat("height", 0.0f) * scaleFactor;
                String parent = map.getString("parent", (String)null);
                if (parent != null) {
                    this.linkedMeshes.add(new LinkedMeshRef(meshAttachment, map.getString("skin", (String)null), slotIndex, parent, map.getBoolean("deform", true)));
                    return meshAttachment;
                }
                float[] uvs = map.require("uvs").asFloatArray();
                this.readVertices(map, meshAttachment, uvs.length);
                meshAttachment.triangles = map.require("triangles").asShortArray();
                meshAttachment.regionUVs = uvs;
                meshAttachment.updateUVs();
                if (map.has("hull")) {
                    meshAttachment.hullLength = map.require("hull").asInt() << 1;
                }
                if (map.has("edges")) {
                    meshAttachment.edges = map.require("edges").asShortArray();
                }
                return meshAttachment;
            }
            case path: {
                PathAttachment pathAttachment = this.attachmentLoader.newPathAttachment(skin, attachmentName);
                if (pathAttachment == null) {
                    return null;
                }
                pathAttachment.closed = map.getBoolean("closed", false);
                pathAttachment.constantSpeed = map.getBoolean("constantSpeed", true);
                int vertexCount = map.getInt("vertexCount");
                this.readVertices(map, pathAttachment, vertexCount << 1);
                float[] lengths = new float[vertexCount / 3];
                int lengthIndex = 0;
                for (JsonValue lengthValue = map.require("lengths").child; lengthValue != null; lengthValue = lengthValue.next) {
                    lengths[lengthIndex++] = lengthValue.asFloat() * scaleFactor;
                }
                pathAttachment.lengths = lengths;
                String color = map.getString("color", (String)null);
                if (color != null) {
                    pathAttachment.color.set(Color.valueOf(color));
                }
                return pathAttachment;
            }
            case point: {
                PointAttachment pointAttachment = this.attachmentLoader.newPointAttachment(skin, attachmentName);
                if (pointAttachment == null) {
                    return null;
                }
                pointAttachment.x = map.getFloat("x", 0.0f) * scaleFactor;
                pointAttachment.y = map.getFloat("y", 0.0f) * scaleFactor;
                pointAttachment.rotation = map.getFloat("rotation", 0.0f);
                String color = map.getString("color", (String)null);
                if (color != null) {
                    pointAttachment.color.set(Color.valueOf(color));
                }
                return pointAttachment;
            }
            case clipping: {
                ClippingAttachment clippingAttachment = this.attachmentLoader.newClippingAttachment(skin, attachmentName);
                if (clippingAttachment == null) {
                    return null;
                }
                String endSlotName = map.getString("end", (String)null);
                if (endSlotName != null) {
                    SlotData endSlot = skeletonData.findSlot(endSlotName);
                    if (endSlot == null) {
                        throw new SerializationException("Clipping end slot not found: " + endSlotName);
                    }
                    clippingAttachment.endSlot = endSlot;
                }
                this.readVertices(map, clippingAttachment, map.getInt("vertexCount") << 1);
                String color = map.getString("color", (String)null);
                if (color != null) {
                    clippingAttachment.color.set(Color.valueOf(color));
                }
                return clippingAttachment;
            }
        }
        return null;
    }

    private void readVertices(JsonValue map, VertexAttachment attachment, int verticesLength) {
        attachment.worldVerticesLength = verticesLength;
        float[] vertices = map.require("vertices").asFloatArray();
        if (verticesLength == vertices.length) {
            if (this.scale != 1.0f) {
                int valueCount = vertices.length;
                for (int i = 0; i < valueCount; ++i) {
                    vertices[i] = vertices[i] * this.scale;
                }
            }
            attachment.vertices = vertices;
            return;
        }
        FloatArray weights = new FloatArray(verticesLength * 3 * 3);
        IntArray bones = new IntArray(verticesLength * 3);
        int readIndex = 0;
        int valueCount = vertices.length;
        while (readIndex < valueCount) {
            int boneCount = (int)vertices[readIndex++];
            bones.add(boneCount);
            int boneEnd = readIndex + (boneCount << 2);
            while (readIndex < boneEnd) {
                bones.add((int)vertices[readIndex]);
                weights.add(vertices[readIndex + 1] * this.scale);
                weights.add(vertices[readIndex + 2] * this.scale);
                weights.add(vertices[readIndex + 3]);
                readIndex += 4;
            }
        }
        attachment.bones = bones.toArray();
        attachment.vertices = weights.toArray();
    }

    private void readAnimation(JsonValue map, String name, SkeletonData skeletonData) {
        float scaleFactor = this.scale;
        Array<Timeline> timelines = new Array<>();
        float duration = 0.0f;
        JsonValue entryMap = map.getChild("slots");
        while (entryMap != null) {
            SlotData targetData = skeletonData.findSlot(entryMap.name);
            if (targetData == null) {
                throw new SerializationException("Slot not found: " + entryMap.name);
            }
            JsonValue timelineMap = entryMap.child;
            while (timelineMap != null) {
                String timelineName = timelineMap.name;
                if (timelineName.equals("attachment")) {
                    AttachmentTimeline timeline = new AttachmentTimeline(timelineMap.size);
                    timeline.slotIndex = targetData.index;
                    int frameIndex = 0;
                    JsonValue valueMap = timelineMap.child;
                    while (valueMap != null) {
                        timeline.setFrame(frameIndex++, valueMap.getFloat("time", 0.0f), valueMap.getString("name"));
                        valueMap = valueMap.next;
                    }
                    timelines.add(timeline);
                    duration = Math.max(duration, timeline.frames[timeline.frames.length - 1]);
                } else if (timelineName.equals("color")) {
                    ColorTimeline colorTimeline = new ColorTimeline(timelineMap.size);
                    colorTimeline.slotIndex = targetData.index;
                    int frameIndex = 0;
                    JsonValue valueMap = timelineMap.child;
                    while (valueMap != null) {
                        Color color = Color.valueOf(valueMap.getString("color"));
                        colorTimeline.setFrame(frameIndex, valueMap.getFloat("time", 0.0f), color.r, color.g, color.b, color.a);
                        this.readCurve(valueMap, colorTimeline, frameIndex);
                        ++frameIndex;
                        valueMap = valueMap.next;
                    }
                    timelines.add(colorTimeline);
                    duration = Math.max(duration, colorTimeline.frames[(colorTimeline.getFrameCount() - 1) * 5]);
                } else if (timelineName.equals("twoColor")) {
                    TwoColorTimeline twoColorTimeline = new TwoColorTimeline(timelineMap.size);
                    twoColorTimeline.slotIndex = targetData.index;
                    int frameIndex = 0;
                    JsonValue valueMap = timelineMap.child;
                    while (valueMap != null) {
                        Color color = Color.valueOf(valueMap.getString("light"));
                        Color darkColor = Color.valueOf(valueMap.getString("dark"));
                        twoColorTimeline.setFrame(frameIndex, valueMap.getFloat("time", 0.0f), color.r, color.g, color.b, color.a, darkColor.r, darkColor.g, darkColor.b);
                        this.readCurve(valueMap, twoColorTimeline, frameIndex);
                        ++frameIndex;
                        valueMap = valueMap.next;
                    }
                    timelines.add(twoColorTimeline);
                    duration = Math.max(duration, twoColorTimeline.frames[twoColorTimeline.getFrameCount() - 1 << 3]);
                } else {
                    throw new RuntimeException("Invalid timeline type for a slot: " + timelineName + " (" + entryMap.name + ")");
                }
                timelineMap = timelineMap.next;
            }
            entryMap = entryMap.next;
        }
        entryMap = map.getChild("bones");
        while (entryMap != null) {
            BoneData boneData = skeletonData.findBone(entryMap.name);
            if (boneData == null) {
                throw new SerializationException("Bone not found: " + entryMap.name);
            }
            JsonValue timelineMap = entryMap.child;
            while (timelineMap != null) {
                String timelineName = timelineMap.name;
                if (timelineName.equals("rotate")) {
                    RotateTimeline rotateTimeline = new RotateTimeline(timelineMap.size);
                    rotateTimeline.boneIndex = boneData.index;
                    int frameIndex = 0;
                    JsonValue rotateMap = timelineMap.child;
                    while (rotateMap != null) {
                        rotateTimeline.setFrame(frameIndex, rotateMap.getFloat("time", 0.0f), rotateMap.getFloat("angle", 0.0f));
                        this.readCurve(rotateMap, rotateTimeline, frameIndex);
                        ++frameIndex;
                        rotateMap = rotateMap.next;
                    }
                    timelines.add(rotateTimeline);
                    duration = Math.max(duration, rotateTimeline.frames[rotateTimeline.getFrameCount() - 1 << 1]);
                } else if (timelineName.equals("translate") || timelineName.equals("scale") || timelineName.equals("shear")) {
                    float timelineScale = 1.0f;
                    float defaultValue = 0.0f;
                    TranslateTimeline translateTimeline;
                    if (timelineName.equals("scale")) {
                        translateTimeline = new ScaleTimeline(timelineMap.size);
                        defaultValue = 1.0f;
                    } else if (timelineName.equals("shear")) {
                        translateTimeline = new ShearTimeline(timelineMap.size);
                    } else {
                        translateTimeline = new TranslateTimeline(timelineMap.size);
                        timelineScale = scaleFactor;
                    }
                    translateTimeline.boneIndex = boneData.index;
                    int frameIndex = 0;
                    JsonValue valueMap = timelineMap.child;
                    while (valueMap != null) {
                        float xValue = valueMap.getFloat("x", defaultValue);
                        float yValue = valueMap.getFloat("y", defaultValue);
                        translateTimeline.setFrame(frameIndex, valueMap.getFloat("time", 0.0f), xValue * timelineScale, yValue * timelineScale);
                        this.readCurve(valueMap, translateTimeline, frameIndex);
                        ++frameIndex;
                        valueMap = valueMap.next;
                    }
                    timelines.add(translateTimeline);
                    duration = Math.max(duration, translateTimeline.frames[(translateTimeline.getFrameCount() - 1) * 3]);
                } else {
                    throw new RuntimeException("Invalid timeline type for a bone: " + timelineName + " (" + entryMap.name + ")");
                }
                timelineMap = timelineMap.next;
            }
            entryMap = entryMap.next;
        }
        entryMap = map.getChild("ik");
        while (entryMap != null) {
            IkConstraintData ikConstraintData = skeletonData.findIkConstraint(entryMap.name);
            IkConstraintTimeline ikConstraintTimeline = new IkConstraintTimeline(entryMap.size);
            ikConstraintTimeline.ikConstraintIndex = skeletonData.ikConstraints.indexOf(ikConstraintData, true);
            int frameIndex = 0;
            JsonValue jsonValue = entryMap.child;
            while (jsonValue != null) {
                ikConstraintTimeline.setFrame(frameIndex, jsonValue.getFloat("time", 0.0f), jsonValue.getFloat("mix", 1.0f), jsonValue.getFloat("softness", 0.0f) * scaleFactor, jsonValue.getBoolean("bendPositive", true) ? 1 : -1, jsonValue.getBoolean("compress", false), jsonValue.getBoolean("stretch", false));
                this.readCurve(jsonValue, ikConstraintTimeline, frameIndex);
                ++frameIndex;
                jsonValue = jsonValue.next;
            }
            timelines.add(ikConstraintTimeline);
            duration = Math.max(duration, ikConstraintTimeline.frames[(ikConstraintTimeline.getFrameCount() - 1) * 6]);
            entryMap = entryMap.next;
        }
        entryMap = map.getChild("transform");
        while (entryMap != null) {
            TransformConstraintData transformConstraintData = skeletonData.findTransformConstraint(entryMap.name);
            TransformConstraintTimeline transformConstraintTimeline = new TransformConstraintTimeline(entryMap.size);
            transformConstraintTimeline.transformConstraintIndex = skeletonData.transformConstraints.indexOf(transformConstraintData, true);
            int frameIndex = 0;
            JsonValue jsonValue = entryMap.child;
            while (jsonValue != null) {
                transformConstraintTimeline.setFrame(frameIndex, jsonValue.getFloat("time", 0.0f), jsonValue.getFloat("rotateMix", 1.0f), jsonValue.getFloat("translateMix", 1.0f), jsonValue.getFloat("scaleMix", 1.0f), jsonValue.getFloat("shearMix", 1.0f));
                this.readCurve(jsonValue, transformConstraintTimeline, frameIndex);
                ++frameIndex;
                jsonValue = jsonValue.next;
            }
            timelines.add(transformConstraintTimeline);
            duration = Math.max(duration, transformConstraintTimeline.frames[(transformConstraintTimeline.getFrameCount() - 1) * 5]);
            entryMap = entryMap.next;
        }
        entryMap = map.getChild("path");
        while (entryMap != null) {
            PathConstraintData pathConstraintData = skeletonData.findPathConstraint(entryMap.name);
            if (pathConstraintData == null) {
                throw new SerializationException("Path constraint not found: " + entryMap.name);
            }
            int constraintIndex = skeletonData.pathConstraints.indexOf(pathConstraintData, true);
            JsonValue pathTimelineMap = entryMap.child;
            while (pathTimelineMap != null) {
                String pathTimelineMapName = pathTimelineMap.name;
                if (pathTimelineMapName.equals("position") || pathTimelineMapName.equals("spacing")) {
                    float valueScale = 1.0f;
                    PathConstraintPositionTimeline positionTimeline;
                    if (pathTimelineMapName.equals("spacing")) {
                        positionTimeline = new PathConstraintSpacingTimeline(pathTimelineMap.size);
                        if (pathConstraintData.spacingMode == SpacingMode.length || pathConstraintData.spacingMode == SpacingMode.fixed) {
                            valueScale = scaleFactor;
                        }
                    } else {
                        positionTimeline = new PathConstraintPositionTimeline(pathTimelineMap.size);
                        if (pathConstraintData.positionMode == PositionMode.fixed) {
                            valueScale = scaleFactor;
                        }
                    }
                    positionTimeline.pathConstraintIndex = constraintIndex;
                    int pathFrameIndex = 0;
                    JsonValue jsonValue = pathTimelineMap.child;
                    while (jsonValue != null) {
                        positionTimeline.setFrame(pathFrameIndex, jsonValue.getFloat("time", 0.0f), jsonValue.getFloat(pathTimelineMapName, 0.0f) * valueScale);
                        this.readCurve(jsonValue, positionTimeline, pathFrameIndex);
                        ++pathFrameIndex;
                        jsonValue = jsonValue.next;
                    }
                    timelines.add(positionTimeline);
                    duration = Math.max(duration, positionTimeline.frames[positionTimeline.getFrameCount() - 1 << 1]);
                } else if (pathTimelineMapName.equals("mix")) {
                    PathConstraintMixTimeline mixTimeline = new PathConstraintMixTimeline(pathTimelineMap.size);
                    mixTimeline.pathConstraintIndex = constraintIndex;
                    int mixFrameIndex = 0;
                    JsonValue jsonValue = pathTimelineMap.child;
                    while (jsonValue != null) {
                        mixTimeline.setFrame(mixFrameIndex, jsonValue.getFloat("time", 0.0f), jsonValue.getFloat("rotateMix", 1.0f), jsonValue.getFloat("translateMix", 1.0f));
                        this.readCurve(jsonValue, mixTimeline, mixFrameIndex);
                        ++mixFrameIndex;
                        jsonValue = jsonValue.next;
                    }
                    timelines.add(mixTimeline);
                    duration = Math.max(duration, mixTimeline.frames[(mixTimeline.getFrameCount() - 1) * 3]);
                }
                pathTimelineMap = pathTimelineMap.next;
            }
            entryMap = entryMap.next;
        }
        entryMap = map.getChild("deform");
        while (entryMap != null) {
            Skin skin = skeletonData.findSkin(entryMap.name);
            if (skin == null) {
                throw new SerializationException("Skin not found: " + entryMap.name);
            }
            JsonValue slotMap = entryMap.child;
            while (slotMap != null) {
                SlotData slotData = skeletonData.findSlot(slotMap.name);
                if (slotData == null) {
                    throw new SerializationException("Slot not found: " + slotMap.name);
                }
                JsonValue jsonValue = slotMap.child;
                while (jsonValue != null) {
                    VertexAttachment deformTarget = (VertexAttachment)skin.getAttachment(slotData.index, jsonValue.name);
                    if (deformTarget == null) {
                        throw new SerializationException("Deform attachment not found: " + jsonValue.name);
                    }
                    boolean isWeighted = deformTarget.bones != null;
                    float[] vertices = deformTarget.vertices;
                    int deformLength = isWeighted ? vertices.length / 3 << 1 : vertices.length;
                    DeformTimeline deformTimeline = new DeformTimeline(jsonValue.size);
                    deformTimeline.slotIndex = slotData.index;
                    deformTimeline.vertexAttachment = deformTarget;
                    int deformFrameIndex = 0;
                    JsonValue keyMap = jsonValue.child;
                    while (keyMap != null) {
                        JsonValue verticesValue = keyMap.get("vertices");
                        float[] deform;
                        if (verticesValue == null) {
                            deform = isWeighted ? new float[deformLength] : vertices;
                        } else {
                            deform = new float[deformLength];
                            int start = keyMap.getInt("offset", 0);
                            RigMath.copyArray(verticesValue.asFloatArray(), 0, deform, start, verticesValue.size);
                            if (scaleFactor != 1.0f) {
                                int end = start + verticesValue.size;
                                for (int i = start; i < end; ++i) {
                                    deform[i] = deform[i] * scaleFactor;
                                }
                            }
                            if (!isWeighted) {
                                for (int i = 0; i < deformLength; ++i) {
                                    deform[i] = deform[i] + vertices[i];
                                }
                            }
                        }
                        deformTimeline.setFrame(deformFrameIndex, keyMap.getFloat("time", 0.0f), deform);
                        this.readCurve(keyMap, deformTimeline, deformFrameIndex);
                        ++deformFrameIndex;
                        keyMap = keyMap.next;
                    }
                    timelines.add(deformTimeline);
                    duration = Math.max(duration, deformTimeline.frames[deformTimeline.getFrameCount() - 1]);
                    jsonValue = jsonValue.next;
                }
                slotMap = slotMap.next;
            }
            entryMap = entryMap.next;
        }
        entryMap = map.get("drawOrder");
        if (entryMap == null) {
            entryMap = map.get("draworder");
        }
        if (entryMap != null) {
            DrawOrderTimeline drawOrderTimeline = new DrawOrderTimeline(entryMap.size);
            int slotCount = skeletonData.slots.size;
            int drawOrderFrameIndex = 0;
            JsonValue jsonValue = entryMap.child;
            while (jsonValue != null) {
                int[] drawOrder = null;
                JsonValue offsets = jsonValue.get("offsets");
                if (offsets != null) {
                    drawOrder = new int[slotCount];
                    for (int j = slotCount - 1; j >= 0; --j) {
                        drawOrder[j] = -1;
                    }
                    int[] unchanged = new int[slotCount - offsets.size];
                    int originalIndex = 0;
                    int unchangedIndex = 0;
                    JsonValue offsetMap = offsets.child;
                    while (offsetMap != null) {
                        SlotData slotData = skeletonData.findSlot(offsetMap.getString("slot"));
                        if (slotData == null) {
                            throw new SerializationException("Slot not found: " + offsetMap.getString("slot"));
                        }
                        while (originalIndex != slotData.index) {
                            unchanged[unchangedIndex++] = originalIndex++;
                        }
                        drawOrder[originalIndex + offsetMap.getInt("offset")] = originalIndex++;
                        offsetMap = offsetMap.next;
                    }
                    while (originalIndex < slotCount) {
                        unchanged[unchangedIndex++] = originalIndex++;
                    }
                    for (int j = slotCount - 1; j >= 0; --j) {
                        if (drawOrder[j] != -1) continue;
                        drawOrder[j] = unchanged[--unchangedIndex];
                    }
                }
                drawOrderTimeline.setFrame(drawOrderFrameIndex++, jsonValue.getFloat("time", 0.0f), drawOrder);
                jsonValue = jsonValue.next;
            }
            timelines.add(drawOrderTimeline);
            duration = Math.max(duration, drawOrderTimeline.frames[drawOrderTimeline.frames.length - 1]);
        }
        JsonValue eventsMap = map.get("events");
        if (eventsMap != null) {
            EventTimeline eventTimeline = new EventTimeline(eventsMap.size);
            int frameIndex = 0;
            JsonValue eventMap = eventsMap.child;
            while (eventMap != null) {
                EventData eventData = skeletonData.findEvent(eventMap.getString("name"));
                if (eventData == null) {
                    throw new SerializationException("Event not found: " + eventMap.getString("name"));
                }
                SkeletonEvent skeletonEvent = new SkeletonEvent(eventMap.getFloat("time", 0.0f), eventData);
                skeletonEvent.intValue = eventMap.getInt("int", eventData.intValue);
                skeletonEvent.floatValue = eventMap.getFloat("float", eventData.floatValue);
                skeletonEvent.text = eventMap.getString("string", eventData.stringValue);
                if (skeletonEvent.eventData.audioPath != null) {
                    skeletonEvent.volume = eventMap.getFloat("volume", eventData.volume);
                    skeletonEvent.balance = eventMap.getFloat("balance", eventData.balance);
                }
                eventTimeline.setFrame(frameIndex++, skeletonEvent);
                eventMap = eventMap.next;
            }
            timelines.add(eventTimeline);
            duration = Math.max(duration, eventTimeline.frames[eventTimeline.frames.length - 1]);
        }
        timelines.shrink();
        skeletonData.animations.add(new Animation(name, timelines, duration));
    }

    public void readCurve(JsonValue map, CurveTimeline curveTimeline, int frameIndex) {
        JsonValue curve = map.get("curve");
        if (curve == null) {
            return;
        }
        if (curve.isString()) {
            curveTimeline.setStepped(frameIndex);
        } else {
            curveTimeline.setCurve(frameIndex, curve.asFloat(), map.getFloat("c2", 0.0f), map.getFloat("c3", 1.0f), map.getFloat("c4", 1.0f));
        }
    }
}

