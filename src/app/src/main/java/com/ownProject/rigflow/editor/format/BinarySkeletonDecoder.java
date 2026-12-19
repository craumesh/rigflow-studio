package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.SerializationException;
import com.ownProject.rigflow.editor.model.LinkedMeshRef;
import com.ownProject.rigflow.editor.model.VertexWeightData;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.runtime.BoneData;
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

import java.io.IOException;

/**
 * Shared section decoder used by both {@link RfbReader} (.rfb v2.0) and {@link SkeletonBinaryReader} (legacy .skel).
 * Holds per-read scratch state (temp colors and unresolved linked meshes) so readers have no shared static mutable state.
 */
final class BinarySkeletonDecoder {
    private final SkeletonBinaryReader owner;
    private final AttachmentLoader attachmentLoader;
    private final float scale;
    private final Array<LinkedMeshRef> linkedMeshes = new Array<>();
    private final Color tempColor = new Color();
    private final Color tempDarkColor = new Color();

    BinarySkeletonDecoder(SkeletonBinaryReader owner, AttachmentLoader attachmentLoader, float scale) {
        this.owner = owner;
        this.attachmentLoader = attachmentLoader;
        this.scale = scale;
    }

    void readBones(BinarySkeletonInput in, SkeletonData data, boolean nonessential) throws IOException {
        int count = readCount(in, "bone", 1);
        Object[] bones = data.bones.setSize(count);
        for (int i = 0; i < count; ++i) {
            String name = in.readString();
            BoneData parent = null;
            if (i != 0) {
                int parentIdx = in.readVarInt(true);
                if (parentIdx < 0 || parentIdx >= i) {
                    throw new IOException("Invalid parent bone index: " + parentIdx + " for bone " + i);
                }
                parent = (BoneData)bones[parentIdx];
            }
            BoneData bone = new BoneData(i, name, parent);
            bone.rotation = in.readFloat();
            bone.x = in.readFloat() * this.scale;
            bone.y = in.readFloat() * this.scale;
            bone.scaleX = in.readFloat();
            bone.scaleY = in.readFloat();
            bone.shearX = in.readFloat();
            bone.shearY = in.readFloat();
            bone.length = in.readFloat() * this.scale;
            bone.transformMode = readEnum(TransformMode.transformModeArray, in.readVarInt(true), "transform mode");
            bone.skinRequired = in.readBoolean();
            if (nonessential) {
                Color.rgba8888ToColor(bone.color, in.readInt());
            }
            bones[i] = bone;
        }
    }

    void readSlots(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "slot", 1);
        Object[] slots = data.slots.setSize(count);
        for (int i = 0; i < count; ++i) {
            String name = in.readString();
            BoneData bone = getIndexed(data.bones, in.readVarInt(true), "slot bone");
            SlotData slot = new SlotData(i, name, bone);
            Color.rgba8888ToColor(slot.color, in.readInt());
            int dark = in.readInt();
            if (dark != -1) {
                slot.darkColor = new Color();
                Color.rgb888ToColor(slot.darkColor, dark);
            }
            slot.attachmentName = in.readStringRef();
            slot.blendMode = readEnum(BlendMode.blendModeArray, in.readVarInt(true), "blend mode");
            slots[i] = slot;
        }
    }

    void readIkConstraints(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "IK constraint", 1);
        Object[] list = data.ikConstraints.setSize(count);
        for (int i = 0; i < count; ++i) {
            IkConstraintData ik = new IkConstraintData(in.readString());
            ik.order = in.readVarInt(true);
            ik.skinRequired = in.readBoolean();
            int boneCount = readCount(in, "IK bone", 1);
            Object[] bones = ik.bones.setSize(boneCount);
            for (int b = 0; b < boneCount; ++b) {
                bones[b] = getIndexed(data.bones, in.readVarInt(true), "IK bone");
            }
            ik.target = getIndexed(data.bones, in.readVarInt(true), "IK target bone");
            ik.mix = in.readFloat();
            ik.softness = in.readFloat() * this.scale;
            ik.bendDirection = in.readByte();
            ik.shouldCompress = in.readBoolean();
            ik.shouldStretch = in.readBoolean();
            ik.isUniform = in.readBoolean();
            list[i] = ik;
        }
    }

    void readTransformConstraints(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "transform constraint", 1);
        Object[] list = data.transformConstraints.setSize(count);
        for (int i = 0; i < count; ++i) {
            TransformConstraintData tc = new TransformConstraintData(in.readString());
            tc.order = in.readVarInt(true);
            tc.skinRequired = in.readBoolean();
            int boneCount = readCount(in, "transform constraint bone", 1);
            Object[] bones = tc.bones.setSize(boneCount);
            for (int b = 0; b < boneCount; ++b) {
                bones[b] = getIndexed(data.bones, in.readVarInt(true), "transform constraint bone");
            }
            tc.target = getIndexed(data.bones, in.readVarInt(true), "transform constraint target bone");
            tc.local = in.readBoolean();
            tc.relative = in.readBoolean();
            tc.rotationOffset = in.readFloat();
            tc.translationXOffset = in.readFloat() * this.scale;
            tc.translationYOffset = in.readFloat() * this.scale;
            tc.scaleXOffset = in.readFloat();
            tc.scaleYOffset = in.readFloat();
            tc.shearYOffset = in.readFloat();
            tc.rotationMix = in.readFloat();
            tc.translationMix = in.readFloat();
            tc.scaleMix = in.readFloat();
            tc.shearMix = in.readFloat();
            list[i] = tc;
        }
    }

    void readPathConstraints(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "path constraint", 1);
        Object[] list = data.pathConstraints.setSize(count);
        for (int i = 0; i < count; ++i) {
            PathConstraintData pc = new PathConstraintData(in.readString());
            pc.order = in.readVarInt(true);
            pc.skinRequired = in.readBoolean();
            int boneCount = readCount(in, "path constraint bone", 1);
            Object[] bones = pc.bones.setSize(boneCount);
            for (int b = 0; b < boneCount; ++b) {
                bones[b] = getIndexed(data.bones, in.readVarInt(true), "path constraint bone");
            }
            pc.target = getIndexed(data.slots, in.readVarInt(true), "path target slot");
            pc.positionMode = readEnum(PositionMode.positionModeArray, in.readVarInt(true), "position mode");
            pc.spacingMode = readEnum(SpacingMode.spacingModeArray, in.readVarInt(true), "spacing mode");
            pc.rotateMode = readEnum(RotateMode.rotateModeArray, in.readVarInt(true), "rotate mode");
            pc.offsetRotation = in.readFloat();
            pc.position = in.readFloat();
            if (pc.positionMode == PositionMode.fixed) {
                pc.position *= this.scale;
            }
            pc.spacing = in.readFloat();
            if (pc.spacingMode == SpacingMode.length || pc.spacingMode == SpacingMode.fixed) {
                pc.spacing *= this.scale;
            }
            pc.rotateMix = in.readFloat();
            pc.translateMix = in.readFloat();
            list[i] = pc;
        }
    }

    void readSkins(BinarySkeletonInput in, SkeletonData data, boolean nonessential) throws IOException {
        try {
            Skin defaultSkin = this.readSkin(in, data, true, nonessential);
            if (defaultSkin != null) {
                data.defaultSkin = defaultSkin;
                data.skins.add(defaultSkin);
            }
            int baseCount = data.skins.size;
            int extraSkins = readCount(in, "skin", 1);
            Object[] skins = data.skins.setSize(baseCount + extraSkins);
            for (int i = baseCount; i < baseCount + extraSkins; ++i) {
                skins[i] = this.readSkin(in, data, false, nonessential);
            }

            for (int i = 0; i < this.linkedMeshes.size; ++i) {
                LinkedMeshRef link = this.linkedMeshes.get(i);
                Skin parentSkin = link.skin == null ? data.defaultSkin : data.findSkin(link.skin);
                if (parentSkin == null) {
                    throw new SerializationException("Skin not found: " + link.skin);
                }
                Attachment parentAtt = parentSkin.getAttachment(link.slotIndex, link.parent);
                if (parentAtt == null) {
                    throw new SerializationException("Parent mesh not found: " + link.parent);
                }
                if (!(parentAtt instanceof MeshAttachment)) {
                    throw new SerializationException("Parent attachment is not a mesh: " + link.parent);
                }
                link.mesh.deformAttachment = link.inheritDeform ? (VertexAttachment)parentAtt : link.mesh;
                link.mesh.setParentMesh((MeshAttachment)parentAtt);
                link.mesh.updateUVs();
            }
        } finally {
            this.linkedMeshes.clear();
        }
    }

    private Skin readSkin(BinarySkeletonInput in, SkeletonData data, boolean isDefault, boolean nonessential) throws IOException {
        int slotCount;
        Skin skin;
        if (isDefault) {
            slotCount = readCount(in, "default skin slot", 1);
            if (slotCount == 0) {
                return null;
            }
            skin = new Skin("default");
        } else {
            skin = new Skin(in.readStringRef());
            int boneCount = readCount(in, "skin bone", 1);
            Object[] bones = skin.bones.setSize(boneCount);
            for (int i = 0, n = skin.bones.size; i < n; ++i) { // setSize returns the backing array, which can be longer
                bones[i] = getIndexed(data.bones, in.readVarInt(true), "skin bone");
            }
            int ikCount = readCount(in, "skin IK constraint", 1);
            for (int i = 0; i < ikCount; ++i) {
                skin.constraints.add(getIndexed(data.ikConstraints, in.readVarInt(true), "skin IK constraint"));
            }
            int tcCount = readCount(in, "skin transform constraint", 1);
            for (int i = 0; i < tcCount; ++i) {
                skin.constraints.add(getIndexed(data.transformConstraints, in.readVarInt(true), "skin transform constraint"));
            }
            int pcCount = readCount(in, "skin path constraint", 1);
            for (int i = 0; i < pcCount; ++i) {
                skin.constraints.add(getIndexed(data.pathConstraints, in.readVarInt(true), "skin path constraint"));
            }
            skin.constraints.shrink();
            slotCount = readCount(in, "skin slot", 1);
        }

        for (int s = 0; s < slotCount; ++s) {
            int slotIndex = in.readVarInt(true);
            if (slotIndex < 0 || slotIndex >= data.slots.size) {
                throw new IOException("Invalid slot index in skin: " + slotIndex);
            }
            int attCount = readCount(in, "slot attachment", 1);
            for (int a = 0; a < attCount; ++a) {
                String keyName = in.readStringRef();
                Attachment att = this.readAttachment(in, data, skin, slotIndex, keyName, nonessential);
                if (att != null) {
                    skin.setAttachment(slotIndex, keyName, att);
                }
            }
        }
        return skin;
    }

    private Attachment readAttachment(BinarySkeletonInput in, SkeletonData data, Skin skin, int slotIndex, String keyName, boolean nonessential) throws IOException {
        String name = in.readStringRef();
        if (name == null) name = keyName;
        AttachmentType type = readEnum(AttachmentType.VALUES, in.readByte(), "attachment type");
        switch (type) {
            case region: {
                String path = in.readStringRef();
                float rot = in.readFloat();
                float x = in.readFloat();
                float y = in.readFloat();
                float sx = in.readFloat();
                float sy = in.readFloat();
                float w = in.readFloat();
                float h = in.readFloat();
                int rgba = in.readInt();
                if (path == null) path = name;
                RegionAttachment region = this.attachmentLoader.newRegionAttachment(skin, name, path);
                if (region == null) return null;
                region.path = path;
                region.x = x * this.scale;
                region.y = y * this.scale;
                region.scaleX = sx;
                region.scaleY = sy;
                region.rotation = rot;
                region.width = w * this.scale;
                region.height = h * this.scale;
                Color.rgba8888ToColor(region.color, rgba);
                region.updateOffset();
                return region;
            }
            case boundingbox: {
                int vertCount = readCount(in, "boundingbox vertex", 1);
                VertexWeightData verts = this.readVertices(in, vertCount);
                int rgba = nonessential ? in.readInt() : 0;
                BoundingBoxAttachment box = this.attachmentLoader.newBoundingBoxAttachment(skin, name);
                if (box == null) return null;
                box.worldVerticesLength = vertCount << 1;
                box.vertices = verts.vertices;
                box.bones = verts.bones;
                if (nonessential) Color.rgba8888ToColor(box.color, rgba);
                return box;
            }
            case mesh: {
                String path = in.readStringRef();
                int rgba = in.readInt();
                int vertCount = readCount(in, "mesh vertex", 1);
                if ((long)vertCount * 8L > in.remainingBytes()) {
                    throw new IOException("Mesh UV count exceeds remaining bytes: " + vertCount);
                }
                float[] uvs = this.readFloatArray(in, vertCount << 1, 1.0f);
                short[] tris = this.readShortArray(in);
                VertexWeightData verts = this.readVertices(in, vertCount);
                int hullLength = readCount(in, "mesh hull", 0);
                short[] edges = null;
                float w = 0.0f, h = 0.0f;
                if (nonessential) {
                    edges = this.readShortArray(in);
                    w = in.readFloat();
                    h = in.readFloat();
                }
                if (path == null) path = name;
                MeshAttachment mesh = this.attachmentLoader.newMeshAttachment(skin, name, path);
                if (mesh == null) return null;
                mesh.path = path;
                Color.rgba8888ToColor(mesh.color, rgba);
                mesh.bones = verts.bones;
                mesh.vertices = verts.vertices;
                mesh.worldVerticesLength = vertCount << 1;
                mesh.triangles = tris;
                mesh.regionUVs = uvs;
                mesh.updateUVs();
                mesh.hullLength = hullLength << 1;
                if (nonessential) {
                    mesh.edges = edges;
                    mesh.width = w * this.scale;
                    mesh.height = h * this.scale;
                }
                return mesh;
            }
            case linkedmesh: {
                String path = in.readStringRef();
                int rgba = in.readInt();
                String parentSkin = in.readStringRef();
                String parentName = in.readStringRef();
                boolean inheritDeform = in.readBoolean();
                float w = 0.0f, h = 0.0f;
                if (nonessential) {
                    w = in.readFloat();
                    h = in.readFloat();
                }
                if (path == null) path = name;
                MeshAttachment mesh = this.attachmentLoader.newMeshAttachment(skin, name, path);
                if (mesh == null) return null;
                mesh.path = path;
                Color.rgba8888ToColor(mesh.color, rgba);
                if (nonessential) {
                    mesh.width = w * this.scale;
                    mesh.height = h * this.scale;
                }
                this.linkedMeshes.add(new LinkedMeshRef(mesh, parentSkin, slotIndex, parentName, inheritDeform));
                return mesh;
            }
            case path: {
                boolean closed = in.readBoolean();
                boolean constSpeed = in.readBoolean();
                int vertCount = readCount(in, "path vertex", 1);
                VertexWeightData verts = this.readVertices(in, vertCount);
                int lengthCount = vertCount / 3;
                if ((long)lengthCount * 4L > in.remainingBytes()) {
                    throw new IOException("Path lengths exceed remaining bytes: " + lengthCount);
                }
                float[] lengths = new float[lengthCount];
                for (int i = 0; i < lengths.length; ++i) {
                    lengths[i] = in.readFloat() * this.scale;
                }
                int rgba = nonessential ? in.readInt() : 0;
                PathAttachment path = this.attachmentLoader.newPathAttachment(skin, name);
                if (path == null) return null;
                path.closed = closed;
                path.constantSpeed = constSpeed;
                path.worldVerticesLength = vertCount << 1;
                path.vertices = verts.vertices;
                path.bones = verts.bones;
                path.lengths = lengths;
                if (nonessential) Color.rgba8888ToColor(path.color, rgba);
                return path;
            }
            case point: {
                float rot = in.readFloat();
                float x = in.readFloat();
                float y = in.readFloat();
                int rgba = nonessential ? in.readInt() : 0;
                PointAttachment point = this.attachmentLoader.newPointAttachment(skin, name);
                if (point == null) return null;
                point.x = x * this.scale;
                point.y = y * this.scale;
                point.rotation = rot;
                if (nonessential) Color.rgba8888ToColor(point.color, rgba);
                return point;
            }
            case clipping: {
                SlotData endSlot = getIndexed(data.slots, in.readVarInt(true), "clipping end slot");
                int vertCount = readCount(in, "clipping vertex", 1);
                VertexWeightData verts = this.readVertices(in, vertCount);
                int rgba = nonessential ? in.readInt() : 0;
                ClippingAttachment clip = this.attachmentLoader.newClippingAttachment(skin, name);
                if (clip == null) return null;
                clip.endSlot = endSlot;
                clip.worldVerticesLength = vertCount << 1;
                clip.vertices = verts.vertices;
                clip.bones = verts.bones;
                if (nonessential) Color.rgba8888ToColor(clip.color, rgba);
                return clip;
            }
            default:
                return null;
        }
    }

    private VertexWeightData readVertices(BinarySkeletonInput in, int vertexCount) throws IOException {
        if (vertexCount < 0) {
            throw new IOException("Negative vertex count: " + vertexCount);
        }
        if ((long)vertexCount * 2L > Integer.MAX_VALUE) {
            throw new IOException("Vertex count overflow: " + vertexCount);
        }
        int coordsCount = vertexCount << 1;
        VertexWeightData out = new VertexWeightData();
        if (!in.readBoolean()) {
            out.vertices = this.readFloatArray(in, coordsCount, this.scale);
            return out;
        }
        if (vertexCount > in.remainingBytes()) {
            throw new IOException("Weighted vertex count exceeds remaining bytes: " + vertexCount);
        }
        int initialFloatCap = (int)Math.min((long)coordsCount * 9L, Math.max(16L, in.remainingBytes()));
        int initialBoneCap = (int)Math.min((long)coordsCount * 3L, Math.max(16L, in.remainingBytes()));
        FloatArray weights = new FloatArray(initialFloatCap);
        IntArray bones = new IntArray(initialBoneCap);
        for (int i = 0; i < vertexCount; ++i) {
            int boneCount = readCount(in, "vertex bone", 1);
            bones.add(boneCount);
            for (int b = 0; b < boneCount; ++b) {
                bones.add(in.readVarInt(true));
                weights.add(in.readFloat() * this.scale);
                weights.add(in.readFloat() * this.scale);
                weights.add(in.readFloat());
            }
        }
        out.vertices = weights.toArray();
        out.bones = bones.toArray();
        return out;
    }

    private float[] readFloatArray(BinarySkeletonInput in, int count, float factor) throws IOException {
        if (count < 0 || (long)count * 4L > in.remainingBytes()) {
            throw new IOException("Float array length exceeds remaining bytes: " + count);
        }
        float[] arr = new float[count];
        if (factor == 1.0f) {
            for (int i = 0; i < count; ++i) arr[i] = in.readFloat();
        } else {
            for (int i = 0; i < count; ++i) arr[i] = in.readFloat() * factor;
        }
        return arr;
    }

    private short[] readShortArray(BinarySkeletonInput in) throws IOException {
        int count = readCount(in, "short array", 2);
        short[] arr = new short[count];
        for (int i = 0; i < count; ++i) arr[i] = in.readShort();
        return arr;
    }

    void readEvents(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "event", 1);
        Object[] events = data.events.setSize(count);
        for (int i = 0; i < count; ++i) {
            EventData ev = new EventData(in.readStringRef());
            ev.intValue = in.readVarInt(false);
            ev.floatValue = in.readFloat();
            ev.stringValue = in.readString();
            ev.audioPath = in.readString();
            if (ev.audioPath != null) {
                ev.volume = in.readFloat();
                ev.balance = in.readFloat();
            }
            events[i] = ev;
        }
    }

    void readAnimations(BinarySkeletonInput in, SkeletonData data) throws IOException {
        int count = readCount(in, "animation", 1);
        Object[] anims = data.animations.setSize(count);
        for (int i = 0; i < count; ++i) {
            String name = in.readString();
            anims[i] = this.readAnimation(in, name, data);
        }
    }

    private Animation readAnimation(BinarySkeletonInput in, String name, SkeletonData data) throws IOException {
        Array<Timeline> timelines = new Array<>(32);
        float duration = 0.0f;

        // 1. Slot timelines
        int slotCount = readCount(in, "slot timeline", 1);
        for (int s = 0; s < slotCount; ++s) {
            int slotIndex = in.readVarInt(true);
            if (slotIndex < 0 || slotIndex >= data.slots.size) {
                throw new IOException("Invalid slot index in animation: " + slotIndex);
            }
            int tlCount = readCount(in, "slot timeline count", 1);
            for (int t = 0; t < tlCount; ++t) {
                int type = in.readByte();
                int frameCount = readCount(in, "slot timeline frame", 4);
                switch (type) {
                    case 0: {
                        AttachmentTimeline tl = new AttachmentTimeline(frameCount);
                        tl.slotIndex = slotIndex;
                        for (int k = 0; k < frameCount; ++k) {
                            tl.setFrame(k, in.readFloat(), in.readStringRef());
                        }
                        timelines.add(tl);
                        if (frameCount > 0) duration = Math.max(duration, tl.frames[frameCount - 1]);
                        break;
                    }
                    case 1: {
                        ColorTimeline tl = new ColorTimeline(frameCount);
                        tl.slotIndex = slotIndex;
                        for (int k = 0; k < frameCount; ++k) {
                            float time = in.readFloat();
                            Color.rgba8888ToColor(this.tempColor, in.readInt());
                            tl.setFrame(k, time, this.tempColor.r, this.tempColor.g, this.tempColor.b, this.tempColor.a);
                            if (k < frameCount - 1) this.readCurve(in, k, tl);
                        }
                        timelines.add(tl);
                        if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) * 5]);
                        break;
                    }
                    case 2: {
                        TwoColorTimeline tl = new TwoColorTimeline(frameCount);
                        tl.slotIndex = slotIndex;
                        for (int k = 0; k < frameCount; ++k) {
                            float time = in.readFloat();
                            Color.rgba8888ToColor(this.tempColor, in.readInt());
                            Color.rgb888ToColor(this.tempDarkColor, in.readInt());
                            tl.setFrame(k, time, this.tempColor.r, this.tempColor.g, this.tempColor.b, this.tempColor.a,
                                this.tempDarkColor.r, this.tempDarkColor.g, this.tempDarkColor.b);
                            if (k < frameCount - 1) this.readCurve(in, k, tl);
                        }
                        timelines.add(tl);
                        if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) << 3]);
                        break;
                    }
                    default:
                        throw new IOException("Unknown slot timeline type: " + type);
                }
            }
        }

        // 2. Bone timelines
        int boneCount = readCount(in, "bone timeline", 1);
        for (int b = 0; b < boneCount; ++b) {
            int boneIndex = in.readVarInt(true);
            if (boneIndex < 0 || boneIndex >= data.bones.size) {
                throw new IOException("Invalid bone index in animation: " + boneIndex);
            }
            int tlCount = readCount(in, "bone timeline count", 1);
            for (int t = 0; t < tlCount; ++t) {
                int type = in.readByte();
                int frameCount = readCount(in, "bone timeline frame", 4);
                if (type == 0) {
                    RotateTimeline tl = new RotateTimeline(frameCount);
                    tl.boneIndex = boneIndex;
                    for (int k = 0; k < frameCount; ++k) {
                        tl.setFrame(k, in.readFloat(), in.readFloat());
                        if (k < frameCount - 1) this.readCurve(in, k, tl);
                    }
                    timelines.add(tl);
                    if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) << 1]);
                } else if (type == 1 || type == 2 || type == 3) {
                    float factor = 1.0f;
                    TranslateTimeline tl;
                    if (type == 2) tl = new ScaleTimeline(frameCount);
                    else if (type == 3) tl = new ShearTimeline(frameCount);
                    else { tl = new TranslateTimeline(frameCount); factor = this.scale; }
                    tl.boneIndex = boneIndex;
                    for (int k = 0; k < frameCount; ++k) {
                        tl.setFrame(k, in.readFloat(), in.readFloat() * factor, in.readFloat() * factor);
                        if (k < frameCount - 1) this.readCurve(in, k, tl);
                    }
                    timelines.add(tl);
                    if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) * 3]);
                } else {
                    throw new IOException("Unknown bone timeline type: " + type);
                }
            }
        }

        // 3. IK constraint timelines
        int ikCount = readCount(in, "IK timeline", 1);
        for (int i = 0; i < ikCount; ++i) {
            int idx = in.readVarInt(true);
            if (idx < 0 || idx >= data.ikConstraints.size) {
                throw new IOException("Invalid IK constraint index in animation: " + idx);
            }
            int frameCount = readCount(in, "IK timeline frame", 4);
            IkConstraintTimeline tl = new IkConstraintTimeline(frameCount);
            tl.ikConstraintIndex = idx;
            for (int k = 0; k < frameCount; ++k) {
                tl.setFrame(k, in.readFloat(), in.readFloat(), in.readFloat() * this.scale, in.readByte(), in.readBoolean(), in.readBoolean());
                if (k < frameCount - 1) this.readCurve(in, k, tl);
            }
            timelines.add(tl);
            if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) * 6]);
        }

        // 4. Transform constraint timelines
        int tcCount = readCount(in, "transform timeline", 1);
        for (int i = 0; i < tcCount; ++i) {
            int idx = in.readVarInt(true);
            if (idx < 0 || idx >= data.transformConstraints.size) {
                throw new IOException("Invalid transform constraint index in animation: " + idx);
            }
            int frameCount = readCount(in, "transform timeline frame", 4);
            TransformConstraintTimeline tl = new TransformConstraintTimeline(frameCount);
            tl.transformConstraintIndex = idx;
            for (int k = 0; k < frameCount; ++k) {
                tl.setFrame(k, in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
                if (k < frameCount - 1) this.readCurve(in, k, tl);
            }
            timelines.add(tl);
            if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) * 5]);
        }

        // 5. Path constraint timelines
        int pcCount = readCount(in, "path timeline", 1);
        for (int i = 0; i < pcCount; ++i) {
            int idx = in.readVarInt(true);
            PathConstraintData pcData = getIndexed(data.pathConstraints, idx, "path constraint");
            int tlCount = readCount(in, "path timeline count", 1);
            for (int t = 0; t < tlCount; ++t) {
                int type = in.readByte();
                int frameCount = readCount(in, "path timeline frame", 4);
                if (type == 0 || type == 1) {
                    float factor = 1.0f;
                    PathConstraintPositionTimeline tl;
                    if (type == 1) {
                        tl = new PathConstraintSpacingTimeline(frameCount);
                        if (pcData.spacingMode == SpacingMode.length || pcData.spacingMode == SpacingMode.fixed) factor = this.scale;
                    } else {
                        tl = new PathConstraintPositionTimeline(frameCount);
                        if (pcData.positionMode == PositionMode.fixed) factor = this.scale;
                    }
                    tl.pathConstraintIndex = idx;
                    for (int k = 0; k < frameCount; ++k) {
                        tl.setFrame(k, in.readFloat(), in.readFloat() * factor);
                        if (k < frameCount - 1) this.readCurve(in, k, tl);
                    }
                    timelines.add(tl);
                    if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) << 1]);
                } else if (type == 2) {
                    PathConstraintMixTimeline tl = new PathConstraintMixTimeline(frameCount);
                    tl.pathConstraintIndex = idx;
                    for (int k = 0; k < frameCount; ++k) {
                        tl.setFrame(k, in.readFloat(), in.readFloat(), in.readFloat());
                        if (k < frameCount - 1) this.readCurve(in, k, tl);
                    }
                    timelines.add(tl);
                    if (frameCount > 0) duration = Math.max(duration, tl.frames[(frameCount - 1) * 3]);
                } else {
                    throw new IOException("Unknown path timeline type: " + type);
                }
            }
        }

        // 6. Deform timelines
        int deformSkinCount = readCount(in, "deform skin", 1);
        for (int s = 0; s < deformSkinCount; ++s) {
            Skin skin = getIndexed(data.skins, in.readVarInt(true), "deform skin");
            int dSlotCount = readCount(in, "deform slot", 1);
            for (int sl = 0; sl < dSlotCount; ++sl) {
                int slotIdx = in.readVarInt(true);
                if (slotIdx < 0 || slotIdx >= data.slots.size) {
                    throw new IOException("Invalid slot index in deform timeline: " + slotIdx);
                }
                int attCount = readCount(in, "deform attachment", 1);
                for (int a = 0; a < attCount; ++a) {
                    String attName = in.readStringRef();
                    Attachment rawAtt = skin.getAttachment(slotIdx, attName);
                    if (!(rawAtt instanceof VertexAttachment)) {
                        throw new SerializationException("Deform attachment not found: " + attName);
                    }
                    VertexAttachment vertAtt = (VertexAttachment)rawAtt;
                    boolean weighted = vertAtt.bones != null;
                    float[] baseVerts = vertAtt.vertices;
                    int deformLen = weighted ? (baseVerts.length / 3) << 1 : baseVerts.length;
                    int frameCount = readCount(in, "deform frame", 4);
                    DeformTimeline tl = new DeformTimeline(frameCount);
                    tl.slotIndex = slotIdx;
                    tl.vertexAttachment = vertAtt;
                    for (int k = 0; k < frameCount; ++k) {
                        float time = in.readFloat();
                        int end = readCount(in, "deform vertex", 0);
                        float[] deform;
                        if (end == 0) {
                            deform = weighted ? new float[deformLen] : baseVerts;
                        } else {
                            deform = new float[deformLen];
                            int start = readCount(in, "deform start", 0);
                            if ((long)start + end > deformLen) {
                                throw new IOException("Deform vertices exceed attachment vertex count: " + start + " + " + end + " > " + deformLen);
                            }
                            end += start;
                            if (this.scale == 1.0f) {
                                for (int v = start; v < end; ++v) deform[v] = in.readFloat();
                            } else {
                                for (int v = start; v < end; ++v) deform[v] = in.readFloat() * this.scale;
                            }
                            if (!weighted) {
                                for (int v = 0; v < deform.length; ++v) deform[v] += baseVerts[v];
                            }
                        }
                        tl.setFrame(k, time, deform);
                        if (k < frameCount - 1) this.readCurve(in, k, tl);
                    }
                    timelines.add(tl);
                    if (frameCount > 0) duration = Math.max(duration, tl.frames[frameCount - 1]);
                }
            }
        }

        // 7. Draw order timeline
        int drawOrderCount = readCount(in, "draw order frame", 4);
        if (drawOrderCount > 0) {
            DrawOrderTimeline tl = new DrawOrderTimeline(drawOrderCount);
            int totalSlots = data.slots.size;
            for (int k = 0; k < drawOrderCount; ++k) {
                float time = in.readFloat();
                int offsetCount = readCount(in, "draw order offset", 0);
                if (offsetCount > totalSlots) {
                    throw new IOException("Draw order offset count exceeds slot count: " + offsetCount + " > " + totalSlots);
                }
                int[] drawOrder = new int[totalSlots];
                for (int j = totalSlots - 1; j >= 0; --j) drawOrder[j] = -1;
                int[] unchanged = new int[totalSlots - offsetCount];
                int origIdx = 0, unchangedIdx = 0;
                for (int j = 0; j < offsetCount; ++j) {
                    int slotIdx = in.readVarInt(true);
                    if (slotIdx < origIdx || slotIdx >= totalSlots) {
                        throw new IOException("Invalid draw order slot index: " + slotIdx);
                    }
                    while (origIdx != slotIdx) unchanged[unchangedIdx++] = origIdx++;
                    int targetIdx = origIdx + in.readVarInt(true);
                    if (targetIdx < 0 || targetIdx >= totalSlots) {
                        throw new IOException("Invalid draw order target index: " + targetIdx);
                    }
                    drawOrder[targetIdx] = origIdx++;
                }
                while (origIdx < totalSlots) {
                    if (unchangedIdx >= unchanged.length) {
                        throw new IOException("Invalid draw order offsets");
                    }
                    unchanged[unchangedIdx++] = origIdx++;
                }
                for (int j = totalSlots - 1; j >= 0; --j) {
                    if (drawOrder[j] == -1) {
                        if (unchangedIdx <= 0) {
                            throw new IOException("Duplicate target slot in draw order offsets");
                        }
                        drawOrder[j] = unchanged[--unchangedIdx];
                    }
                }
                tl.setFrame(k, time, drawOrder);
            }
            timelines.add(tl);
            duration = Math.max(duration, tl.frames[drawOrderCount - 1]);
        }

        // 8. Event timeline
        int eventCount = readCount(in, "event frame", 4);
        if (eventCount > 0) {
            EventTimeline tl = new EventTimeline(eventCount);
            for (int k = 0; k < eventCount; ++k) {
                float time = in.readFloat();
                EventData evData = getIndexed(data.events, in.readVarInt(true), "event");
                SkeletonEvent ev = new SkeletonEvent(time, evData);
                ev.intValue = in.readVarInt(false);
                ev.floatValue = in.readFloat();
                ev.text = in.readBoolean() ? in.readString() : evData.stringValue;
                if (ev.eventData.audioPath != null) {
                    ev.volume = in.readFloat();
                    ev.balance = in.readFloat();
                }
                tl.setFrame(k, ev);
            }
            timelines.add(tl);
            duration = Math.max(duration, tl.frames[eventCount - 1]);
        }

        timelines.shrink();
        return new Animation(name, timelines, duration);
    }

    private void readCurve(BinarySkeletonInput in, int frameIndex, CurveTimeline timeline) throws IOException {
        switch (in.readByte()) {
            case 1:
                timeline.setStepped(frameIndex);
                break;
            case 2:
                this.owner.setCurve(timeline, frameIndex, in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
                break;
        }
    }

    private static int readCount(BinarySkeletonInput in, String what, int minBytesPerItem) throws IOException {
        int count = in.readVarInt(true);
        if (count < 0 || (long)count * minBytesPerItem > in.remainingBytes()) {
            throw new IOException("Invalid " + what + " count: " + count);
        }
        return count;
    }

    private static <T> T getIndexed(Array<T> list, int index, String what) throws IOException {
        if (index < 0 || index >= list.size) {
            throw new IOException("Invalid " + what + " index: " + index + " (size " + list.size + ")");
        }
        return list.get(index);
    }

    private static <T> T readEnum(T[] values, int ordinal, String what) throws IOException {
        if (ordinal < 0 || ordinal >= values.length) {
            throw new IOException("Invalid " + what + " ordinal: " + ordinal);
        }
        return values[ordinal];
    }
}
