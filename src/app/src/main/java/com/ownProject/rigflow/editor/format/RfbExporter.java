package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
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
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentType;
import com.ownProject.rigflow.editor.utils.IndexedMultiMap;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;

/**
 * Modular chunked exporter for the RigFlow Binary Skeleton Format (.rfb) v2.0.
 *
 * Improvements over the external .skel binary layout:
 * - Single-pass in-memory chunk construction (no double-serialization or "Lorem ipsum" salt).
 * - True deduplicated UTF-8 global string pool (STRS) covering all identifiers.
 * - Independent FourCC-tagged sections (META, STRS, BONE, SLOT, IKCN, TRCN, PTCN, SKIN, EVNT, ANIM).
 * - Per-chunk adaptive DEFLATE compression + whole-payload CRC32 integrity checksum.
 */
public final class RfbExporter {
    public static final RfbExporter INSTANCE = new RfbExporter();

    private static final int COMPRESS_THRESHOLD = 64;

    private static final class ChunkEntry {
        final int tag;
        final byte[] raw;
        final byte[] stored;
        final int flags;

        ChunkEntry(int tag, byte[] raw, boolean allowCompress) {
            this.tag = tag;
            this.raw = raw;
            if (allowCompress && raw.length >= COMPRESS_THRESHOLD) {
                byte[] deflated = RfbFormat.deflate(raw);
                if (deflated.length + 8 < raw.length) {
                    this.stored = deflated;
                    this.flags = RfbFormat.CHUNK_FLAG_DEFLATE;
                    return;
                }
            }
            this.stored = raw;
            this.flags = 0;
        }
    }

    private static final class PreparedExport {
        final String contentHash;
        final ArrayList<ChunkEntry> chunks;
        final boolean nonessential;
        final boolean anyCompressed;

        PreparedExport(String contentHash, ArrayList<ChunkEntry> chunks, boolean nonessential, boolean anyCompressed) {
            this.contentHash = contentHash;
            this.chunks = chunks;
            this.nonessential = nonessential;
            this.anyCompressed = anyCompressed;
        }
    }

    /** Computes a deterministic single-pass SHA-256 content hash of the skeleton. */
    public String computeHash(SkeletonModel skeleton, boolean nonessential, boolean cleanUp) {
        return this.hashOf(SkeletonExportPlanner.plan(skeleton, nonessential, cleanUp));
    }

    /** The content hash of the binary export of the plan, which the JSON export writes too. */
    String hashOf(SkeletonExportPlan plan) {
        return this.prepare(plan, false).contentHash;
    }

    /** Exports a SkeletonModel to a RigFlow Binary (.rfb) v2.0 file. */
    public void exportTo(SkeletonModel skeleton, FileHandle file, boolean nonessential, boolean cleanUp, StringBuilder warnings) {
        try {
            SkeletonExportPlan plan = SkeletonExportPlanner.plan(skeleton, nonessential, cleanUp);
            warnings.append(plan.warnings);
            PreparedExport prepared = this.prepare(plan, true);
            byte[] containerBytes = this.assembleContainer(prepared);
            AtomicFiles.write(file.file(), containerBytes);
        } catch (IOException ex) {
            throw new RuntimeException("Error writing RigFlow binary skeleton file (.rfb): " + file, ex);
        }
    }

    private PreparedExport prepare(SkeletonExportPlan plan, boolean compress) {
        SkeletonModel skeleton = plan.skeleton;
        boolean nonessential = plan.nonessential;
        RfbStringPool pool = new RfbStringPool();

        // Build all data chunks first so every identifier is interned in the deduplicated string pool!
        byte[] boneBytes = this.writeBonesChunk(plan, pool, nonessential);
        byte[] slotBytes = this.writeSlotsChunk(plan, pool);
        byte[] ikBytes = this.writeIkConstraintsChunk(plan, pool);
        byte[] transformBytes = this.writeTransformConstraintsChunk(plan, pool);
        byte[] pathBytes = this.writePathConstraintsChunk(plan, pool);

        byte[] skinBytes = this.writeSkinsChunk(plan, pool, nonessential);
        byte[] eventBytes = this.writeEventsChunk(plan, pool);
        byte[] animBytes = this.writeAnimationsChunk(plan, pool);

        // Intern nonessential metadata strings before serializing STRS
        if (nonessential) {
            pool.intern(skeleton.imagesPath);
            pool.intern(skeleton.audioPath);
        }

        // Now serialize the finalized deduplicated STRS chunk
        RfbBuffer.Writer strsWriter = new RfbBuffer.Writer(1024, pool);
        pool.writeTo(strsWriter);
        byte[] strsBytes = strsWriter.toByteArray();

        // Compute deterministic SHA-256 content hash over canonical uncompressed chunks
        String contentHash = computeContentHash(
            strsBytes, boneBytes, slotBytes, ikBytes, transformBytes, pathBytes, skinBytes, eventBytes, animBytes
        );

        // Serialize META chunk (uses raw strings so META can be read without decoding STRS!)
        byte[] metaBytes = this.writeMetaChunk(skeleton, contentHash, nonessential);

        ArrayList<ChunkEntry> chunks = new ArrayList<ChunkEntry>(10);
        chunks.add(new ChunkEntry(RfbFormat.TAG_META, metaBytes, false)); // Keep META uncompressed for instant header inspection
        chunks.add(new ChunkEntry(RfbFormat.TAG_STRS, strsBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_BONE, boneBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_SLOT, slotBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_IKCN, ikBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_TRCN, transformBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_PTCN, pathBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_SKIN, skinBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_EVNT, eventBytes, compress));
        chunks.add(new ChunkEntry(RfbFormat.TAG_ANIM, animBytes, compress));

        boolean anyCompressed = false;
        for (int i = 0; i < chunks.size(); ++i) {
            if ((chunks.get(i).flags & RfbFormat.CHUNK_FLAG_DEFLATE) != 0) {
                anyCompressed = true;
                break;
            }
        }
        return new PreparedExport(contentHash, chunks, nonessential, anyCompressed);
    }

    private byte[] assembleContainer(PreparedExport prepared) {
        ArrayList<ChunkEntry> chunks = prepared.chunks;
        int chunkCount = chunks.size();
        int totalUncompressed = 0;
        int totalStored = 0;
        for (int i = 0; i < chunkCount; ++i) {
            totalUncompressed += chunks.get(i).raw.length;
            totalStored += chunks.get(i).stored.length;
        }

        // Build directory + stored payloads buffer to compute CRC32 in one pass
        RfbBuffer.Writer body = new RfbBuffer.Writer(chunkCount * 16 + totalStored, null);
        for (int i = 0; i < chunkCount; ++i) {
            ChunkEntry c = chunks.get(i);
            body.writeInt(c.tag);
            body.writeInt(c.raw.length);
            body.writeInt(c.stored.length);
            body.writeInt(c.flags);
        }
        for (int i = 0; i < chunkCount; ++i) {
            body.writeBytes(chunks.get(i).stored);
        }
        byte[] bodyBytes = body.toByteArray();
        int payloadCrc = RfbFormat.crc32(bodyBytes, 0, bodyBytes.length);

        int containerFlags = 0;
        if (prepared.nonessential) containerFlags |= RfbFormat.FLAG_NONESSENTIAL;
        if (prepared.anyCompressed) containerFlags |= RfbFormat.FLAG_COMPRESSED;

        RfbBuffer.Writer fileBuf = new RfbBuffer.Writer(20 + bodyBytes.length, null);
        fileBuf.writeInt(RfbFormat.MAGIC);
        fileBuf.writeShort(RfbFormat.VERSION_MAJOR);
        fileBuf.writeShort(RfbFormat.VERSION_MINOR);
        fileBuf.writeShort(containerFlags);
        fileBuf.writeShort(chunkCount);
        fileBuf.writeInt(payloadCrc);
        fileBuf.writeInt(totalUncompressed);
        fileBuf.writeBytes(bodyBytes);
        return fileBuf.toByteArray();
    }

    private static String computeContentHash(byte[]... sections) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((byte)'R');
            md.update((byte)'F');
            md.update((byte)'R');
            md.update((byte)'B');
            for (int i = 0; i < sections.length; ++i) {
                md.update(sections[i]);
            }
            byte[] digest = md.digest();
            // Compact URL-safe Base64 (no padding)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new RuntimeException(ex);
        }
    }

    private byte[] writeMetaChunk(SkeletonModel skeleton, String contentHash, boolean nonessential) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(128, null);
        out.writeRawString(contentHash);
        out.writeRawString(RfbFormat.FORMAT_VERSION_STRING);
        float[] bounds = skeleton.boundsData;
        if (bounds == null) {
            bounds = new float[]{0.0f, 0.0f, 0.0f, 0.0f};
        }
        out.writeFloat(bounds[0]);
        out.writeFloat(bounds[1]);
        out.writeFloat(bounds[2]);
        out.writeFloat(bounds[3]);
        out.writeBoolean(nonessential);
        if (nonessential) {
            out.writeFloat(skeleton.project.fps);
            out.writeRawString(skeleton.imagesPath);
            out.writeRawString(skeleton.audioPath);
        }
        return out.toByteArray();
    }

    private byte[] writeBonesChunk(SkeletonExportPlan plan, RfbStringPool pool, boolean nonessential) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(512, pool);
        int count = plan.bones.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            BoneModel bone = plan.bones.get(i);
            out.writeStringRef(bone.name.trim());
            if (bone.parent != null) {
                out.writeVarInt(bone.parent.index, true);
            }
            out.writeFloat(bone.setupRotation);
            out.writeFloat(bone.setupX);
            out.writeFloat(bone.setupY);
            out.writeFloat(bone.setupScaleX);
            out.writeFloat(bone.setupScaleY);
            out.writeFloat(bone.setupShearX);
            out.writeFloat(bone.setupShearY);
            out.writeFloat(bone.length);
            out.writeVarInt(bone.transformMode.ordinal(), true);
            out.writeBoolean(bone.skinDependent);
            if (nonessential) {
                out.writeInt(Color.rgba8888(bone.color));
            }
        }
        return out.toByteArray();
    }

    private byte[] writeSlotsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(512, pool);
        int count = plan.slots.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            SlotModel slot = plan.slots.get(i);
            out.writeStringRef(slot.name.trim());
            out.writeVarInt(slot.bone.index, true);
            out.writeInt(Color.rgba8888(slot.setupColor));
            out.writeInt(slot.hasDarkColor ? Color.rgb888(slot.setupDarkColor) : -1);
            AttachmentModel att = SkeletonExportPlan.exportedSetupAttachment(slot);
            out.writeStringRef(att == null ? null : att.name.trim());
            out.writeVarInt(slot.blendMode.ordinal(), true);
        }
        return out.toByteArray();
    }

    private byte[] writeIkConstraintsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(128, pool);
        int count = plan.ikConstraints.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            IkConstraintModel ik = plan.ikConstraints.get(i);
            out.writeStringRef(ik.name.trim());
            out.writeVarInt(plan.orderOf(ik), true);
            out.writeBoolean(ik.skins.notEmpty());
            out.writeVarInt(ik.bones.size, true);
            for (BoneModel bone : ik.bones) {
                out.writeVarInt(bone.index, true);
            }
            out.writeVarInt(ik.targetBone.index, true);
            out.writeFloat(ik.setupMix);
            out.writeFloat(ik.setupSoftness);
            out.writeByte(ik.setupBendDirection);
            out.writeBoolean(SkeletonExportPlan.ikCompress(ik, ik.setupCompress));
            out.writeBoolean(ik.setupStretch);
            out.writeBoolean(ik.uniform && ik.bones.size == 1);
        }
        return out.toByteArray();
    }

    private byte[] writeTransformConstraintsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(128, pool);
        int count = plan.transformConstraints.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            TransformConstraintModel tc = plan.transformConstraints.get(i);
            out.writeStringRef(tc.name.trim());
            out.writeVarInt(plan.orderOf(tc), true);
            out.writeBoolean(tc.skins.notEmpty());
            out.writeVarInt(tc.bones.size, true);
            for (BoneModel bone : tc.bones) {
                out.writeVarInt(bone.index, true);
            }
            out.writeVarInt(tc.targetBone.index, true);
            out.writeBoolean(tc.local);
            out.writeBoolean(tc.relative);
            out.writeFloat(tc.offsetRotation);
            out.writeFloat(tc.offsetX);
            out.writeFloat(tc.offsetY);
            out.writeFloat(tc.offsetScaleX);
            out.writeFloat(tc.offsetScaleY);
            out.writeFloat(tc.offsetShearY);
            out.writeFloat(tc.setupRotateMix);
            out.writeFloat(tc.setupTranslateMix);
            out.writeFloat(tc.setupScaleMix);
            out.writeFloat(tc.setupShearMix);
        }
        return out.toByteArray();
    }

    private byte[] writePathConstraintsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(128, pool);
        int count = plan.pathConstraints.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            PathConstraintModel pc = plan.pathConstraints.get(i);
            out.writeStringRef(pc.name.trim());
            out.writeVarInt(plan.orderOf(pc), true);
            out.writeBoolean(pc.skins.notEmpty());
            out.writeVarInt(pc.bones.size, true);
            for (BoneModel bone : pc.bones) {
                out.writeVarInt(bone.index, true);
            }
            out.writeVarInt(plan.slotIndex(pc.targetSlot), true);
            out.writeVarInt(pc.positionMode.ordinal(), true);
            out.writeVarInt(pc.spacingMode.ordinal(), true);
            out.writeVarInt(pc.rotateMode.ordinal(), true);
            out.writeFloat(pc.offsetRotation);
            out.writeFloat(pc.setupPosition);
            out.writeFloat(pc.setupSpacing);
            out.writeFloat(pc.setupRotateMix);
            out.writeFloat(pc.setupTranslateMix);
        }
        return out.toByteArray();
    }

    private byte[] writeSkinsChunk(SkeletonExportPlan plan, RfbStringPool pool, boolean nonessential) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(1024, pool);

        // 1. Default skin attachments grouped by slot
        IndexedMultiMap<SlotModel, AttachmentModel> defaultSkinMap = plan.defaultSkin;
        out.writeVarInt(defaultSkinMap.entryMap.size, true);
        for (Entry<SlotModel, Array<AttachmentModel>> entry : defaultSkinMap) {
            out.writeVarInt(plan.slotIndex(entry.key), true);
            Array<AttachmentModel> slotAtts = entry.value;
            out.writeVarInt(slotAtts.size, true);
            for (AttachmentModel attachment : slotAtts) {
                this.writeAttachment(out, attachment.name, attachment, nonessential);
            }
        }

        // 2. Named skins. Every exported skin is written, also one without attachments, as the JSON export does: the deform
        // timelines number the skins by their index in the exported skins.
        out.writeVarInt(plan.exportedSkins.size, true);
        for (int i = 0; i < plan.exportedSkins.size; ++i) {
            SkinModel skin = plan.exportedSkins.get(i);
            IndexedMultiMap<SlotModel, AttachmentModel> skinMap = plan.skinAttachments.get(i);
            out.writeStringRef(skin.getFullPath());
            out.writeVarInt(skin.bones.size, true);
            for (BoneModel bone : skin.bones) {
                out.writeVarInt(bone.index, true);
            }

            // IK / Transform / Path constraints in skin
            for (Class<? extends ConstraintModel> type : SKIN_CONSTRAINT_TYPES) {
                Array<ConstraintModel> constraints = SkeletonExportPlan.skinConstraints(skin, type);
                out.writeVarInt(constraints.size, true);
                for (ConstraintModel cm : constraints) out.writeVarInt(plan.indexOf(cm), true);
            }

            out.writeVarInt(skinMap.entryMap.size, true);
            for (Entry<SlotModel, Array<AttachmentModel>> entry : skinMap) {
                out.writeVarInt(plan.slotIndex(entry.key), true);
                Array<AttachmentModel> slotAtts = entry.value;
                out.writeVarInt(slotAtts.size, true);
                for (AttachmentModel att : slotAtts) {
                    this.writeAttachment(out, att.skinPlaceholder.name, att, nonessential);
                }
            }
        }
        return out.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static final Class<? extends ConstraintModel>[] SKIN_CONSTRAINT_TYPES = new Class[] {IkConstraintModel.class, TransformConstraintModel.class, PathConstraintModel.class};

    private void writeAttachment(RfbBuffer.Writer out, String keyName, AttachmentModel att, boolean nonessential) {
        String trimmedKey = keyName.trim();
        out.writeStringRef(trimmedKey);
        if (!att.name.trim().equals(trimmedKey)) {
            out.writeStringRef(att.name.trim());
        } else {
            out.writeStringRef(null);
        }

        if (att instanceof RegionAttachmentModel) {
            RegionAttachmentModel region = (RegionAttachmentModel)att;
            out.writeByte(AttachmentType.region.ordinal());
            String path = region.getImagePath();
            out.writeStringRef(path.length() > 0 && !path.equals(region.getItemName()) ? path : null);
            out.writeFloat(region.rotation);
            out.writeFloat(region.x);
            out.writeFloat(region.y);
            out.writeFloat(region.scaleX);
            out.writeFloat(region.scaleY);
            out.writeFloat(region.width);
            out.writeFloat(region.height);
            out.writeInt(Color.rgba8888(region.color));
        } else if (att instanceof PointAttachmentModel) {
            PointAttachmentModel point = (PointAttachmentModel)att;
            out.writeByte(AttachmentType.point.ordinal());
            out.writeFloat(point.rotation);
            out.writeFloat(point.x);
            out.writeFloat(point.y);
            if (nonessential) {
                out.writeInt(Color.rgba8888(point.color));
            }
        } else if (att instanceof MeshAttachmentModel) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)att;
            AttachmentType type = mesh.isLinkedMesh() ? AttachmentType.linkedmesh : AttachmentType.mesh;
            out.writeByte(type.ordinal());
            String path = mesh.getImagePath();
            out.writeStringRef(path.length() > 0 && !path.equals(mesh.getItemName()) ? path : null);
            out.writeInt(Color.rgba8888(mesh.color));
            if (mesh.isUnlinkedMesh()) {
                out.writeVarInt(mesh.regionUvs.size / 2, true);
                for (int i = 0; i < mesh.regionUvs.size; ++i) {
                    out.writeFloat(mesh.regionUvs.get(i));
                }
                out.writeVarInt(mesh.triangles.size, true);
                for (int i = 0; i < mesh.triangles.size; ++i) {
                    out.writeShort(mesh.triangles.get(i));
                }
                this.writeVertices(out, mesh);
                out.writeVarInt(mesh.hullLength / 2, true);
                if (nonessential) {
                    out.writeVarInt(mesh.edges.size, true);
                    for (int i = 0; i < mesh.edges.size; ++i) {
                        out.writeShort(mesh.edges.get(i));
                    }
                }
            } else {
                MeshAttachmentModel parent = mesh.parentMesh;
                if (parent.hasSkinPlaceholder()) {
                    out.writeStringRef(parent.skin.getFullPath());
                    out.writeStringRef(parent.skinPlaceholder.name.trim());
                } else {
                    out.writeStringRef(null);
                    out.writeStringRef(parent.name.trim());
                }
                out.writeBoolean(mesh.inheritDeform);
            }
            if (nonessential) {
                out.writeFloat(mesh.x);
                out.writeFloat(mesh.y);
            }
        } else if (att instanceof BoundingBoxAttachmentModel) {
            BoundingBoxAttachmentModel box = (BoundingBoxAttachmentModel)att;
            out.writeByte(AttachmentType.boundingbox.ordinal());
            out.writeVarInt(box.weights.weights.size, true);
            this.writeVertices(out, box);
            if (nonessential) {
                out.writeInt(Color.rgba8888(box.color));
            }
        } else if (att instanceof ClippingAttachmentModel) {
            ClippingAttachmentModel clip = (ClippingAttachmentModel)att;
            out.writeByte(AttachmentType.clipping.ordinal());
            out.writeVarInt(clip.getActiveSkeleton().getSlotIndex(clip.endSlot), true);
            out.writeVarInt(clip.weights.weights.size, true);
            this.writeVertices(out, clip);
            if (nonessential) {
                out.writeInt(Color.rgba8888(clip.color));
            }
        } else if (att instanceof PathAttachmentModel) {
            PathAttachmentModel path = (PathAttachmentModel)att;
            out.writeByte(AttachmentType.path.ordinal());
            out.writeBoolean(path.closed);
            out.writeBoolean(path.constantSpeed);
            out.writeVarInt(path.vertices.size >> 1, true);
            this.writeVertices(out, path);
            for (int i = 0; i < path.lengths.length; ++i) {
                out.writeFloat(path.lengths[i]);
            }
            if (nonessential) {
                out.writeInt(Color.rgba8888(path.color));
            }
        } else {
            throw new IllegalArgumentException("Unsupported attachment model type: " + att.getClass().getName());
        }
    }

    private void writeVertices(RfbBuffer.Writer out, VertexAttachmentModel vertexAtt) {
        out.writeBoolean(vertexAtt.weighted);
        float[] data = vertexAtt.weights.exportVertices();
        if (!vertexAtt.weighted) {
            for (int i = 0; i < data.length; ++i) {
                out.writeFloat(data[i]);
            }
        } else {
            int i = 0;
            while (i < data.length) {
                int boneCount = (int)data[i++];
                out.writeVarInt(boneCount, true);
                for (int b = 0; b < boneCount; ++b) {
                    out.writeVarInt((int)data[i++], true);
                    out.writeFloat(data[i++]);
                    out.writeFloat(data[i++]);
                    out.writeFloat(data[i++]);
                }
            }
        }
    }

    private byte[] writeEventsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(128, pool);
        int count = plan.events.size;
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            EventModel ev = plan.events.get(i);
            out.writeStringRef(ev.getFullPath());
            out.writeVarInt(ev.intValue, false);
            out.writeFloat(ev.floatValue);
            out.writeStringRef(ev.stringValue);
            out.writeStringRef(ev.audioPath.length() == 0 ? null : ev.audioPath);
            if (ev.hasAudioPath()) {
                out.writeFloat(ev.volume);
                out.writeFloat(ev.balance);
            }
        }
        return out.toByteArray();
    }

    private byte[] writeAnimationsChunk(SkeletonExportPlan plan, RfbStringPool pool) {
        RfbBuffer.Writer out = new RfbBuffer.Writer(2048, pool);
        out.writeVarInt(plan.animations.size, true);
        for (SkeletonExportPlan.AnimationPlan animationPlan : plan.animations) {
            out.writeStringRef(animationPlan.animation.getFullPath());
            this.writeAnimationBody(out, plan, animationPlan);
        }
        return out.toByteArray();
    }

    private void writeAnimationBody(RfbBuffer.Writer out, SkeletonExportPlan plan, SkeletonExportPlan.AnimationPlan animationPlan) {
        AnimationModel animation = animationPlan.animation;
        float fps = animation.skeleton.project.fps;

        // 1. Slot timelines
        IndexedMultiMap<SlotModel, TimelineModel> slotTimelines = animationPlan.slotTimelines;
        out.writeVarInt(slotTimelines.entryMap.size, true);
        for (Entry<SlotModel, Array<TimelineModel>> entry : slotTimelines) {
            out.writeVarInt(plan.slotIndex(entry.key), true);
            Array<TimelineModel> tls = entry.value;
            out.writeVarInt(tls.size, true);
            for (TimelineModel tlObj : tls) {
                if (tlObj.timelineClass == AttachmentTimeline.class) {
                    out.writeByte(0);
                } else {
                    out.writeByte(tlObj.slot.hasDarkColor ? 2 : 1);
                }
                int keyCount = tlObj.keys.size;
                out.writeVarInt(keyCount, true);
                for (int k = 0; k < keyCount; ++k) {
                    AnimationKey key = tlObj.keys.get(k);
                    out.writeFloat(key.time / fps);
                    if (tlObj.timelineClass == AttachmentTimeline.class) {
                        out.writeStringRef(key.attachmentModel == null ? null : key.attachmentModel.name.trim());
                        continue;
                    }
                    out.writeInt(Color.rgba8888(key.color));
                    if (tlObj.slot.hasDarkColor) {
                        out.writeInt(Color.rgb888(key.darkColor));
                    }
                    if (k < keyCount - 1) {
                        writeCurve(out, key, SkeletonExportPlan.curveOf(tlObj, k));
                    }
                }
            }
        }

        // 2. Bone timelines
        Array<TimelineGroupModel> boneGroups = animationPlan.boneGroups;
        out.writeVarInt(boneGroups.size, true);
        for (int g = 0; g < boneGroups.size; ++g) {
            TimelineGroupModel group = boneGroups.get(g);
            out.writeVarInt(group.bone.index, true);
            Array<TimelineModel> timelines = animationPlan.boneTimelines.get(g);
            out.writeVarInt(timelines.size, true);
            for (TimelineModel tl : timelines) {
                Class<?> c = tl.timelineClass;
                if (c == RotateTimeline.class) out.writeByte(0);
                else if (c == TranslateTimeline.class) out.writeByte(1);
                else if (c == ScaleTimeline.class) out.writeByte(2);
                else out.writeByte(3);

                int keyCount = tl.keys.size;
                out.writeVarInt(keyCount, true);
                for (int k = 0; k < keyCount; ++k) {
                    AnimationKey key = tl.keys.get(k);
                    out.writeFloat(key.time / fps);
                    if (c == RotateTimeline.class) {
                        out.writeFloat(key.getAngle());
                    } else {
                        out.writeFloat(key.getValueX());
                        out.writeFloat(key.getValueY());
                    }
                    if (k < keyCount - 1) {
                        writeCurve(out, key, SkeletonExportPlan.curveOf(tl, k));
                    }
                }
            }
        }

        // 3. IK constraint timelines
        out.writeVarInt(animationPlan.ikTimelines.size, true);
        Iterator<TimelineModel> ikIt = animationPlan.ikTimelines.values();
        while (ikIt.hasNext()) {
            TimelineModel tl = ikIt.next();
            out.writeVarInt(plan.indexOf(tl.ikConstraint), true);
            int keyCount = tl.keys.size;
            out.writeVarInt(keyCount, true);
            for (int k = 0; k < keyCount; ++k) {
                AnimationKey key = tl.keys.get(k);
                out.writeFloat(key.time / fps);
                out.writeFloat(key.getMix());
                out.writeFloat(key.getSoftness());
                out.writeByte(key.getBendDirection());
                out.writeByte(SkeletonExportPlan.ikCompress(tl.ikConstraint, key.isCompress()) ? 1 : 0);
                out.writeByte(key.isStretch() ? 1 : 0);
                if (k < keyCount - 1) writeCurve(out, key, SkeletonExportPlan.curveOf(tl, k));
            }
        }

        // 4. Transform constraint timelines
        out.writeVarInt(animationPlan.transformTimelines.size, true);
        Iterator<TimelineModel> tcIt = animationPlan.transformTimelines.values();
        while (tcIt.hasNext()) {
            TimelineModel tl = tcIt.next();
            out.writeVarInt(plan.indexOf(tl.transformConstraint), true);
            int keyCount = tl.keys.size;
            out.writeVarInt(keyCount, true);
            for (int k = 0; k < keyCount; ++k) {
                AnimationKey key = tl.keys.get(k);
                out.writeFloat(key.time / fps);
                out.writeFloat(key.getRotateMix());
                out.writeFloat(key.getTranslateMix());
                out.writeFloat(key.getScaleMix());
                out.writeFloat(key.getShearMix());
                if (k < keyCount - 1) writeCurve(out, key, SkeletonExportPlan.curveOf(tl, k));
            }
        }

        // 5. Path constraint timelines
        IndexedMultiMap<String, TimelineModel> pathMap = animationPlan.pathTimelines;
        out.writeVarInt(pathMap.entryMap.size, true);
        Iterator<Array<TimelineModel>> pathIt = pathMap.entryMap.values();
        while (pathIt.hasNext()) {
            Array<TimelineModel> tls = pathIt.next();
            PathConstraintModel pc = tls.first().pathConstraint;
            out.writeVarInt(plan.indexOf(pc), true);
            out.writeVarInt(tls.size, true);
            for (TimelineModel tl : tls) {
                Class<?> c = tl.timelineClass;
                if (c == PathConstraintPositionTimeline.class) out.writeByte(0);
                else if (c == PathConstraintSpacingTimeline.class) out.writeByte(1);
                else if (c == PathConstraintMixTimeline.class) out.writeByte(2);
                else throw new IllegalStateException("Unknown path timeline: " + c);

                int keyCount = tl.keys.size;
                out.writeVarInt(keyCount, true);
                for (int k = 0; k < keyCount; ++k) {
                    AnimationKey key = tl.keys.get(k);
                    out.writeFloat(key.time / fps);
                    if (c == PathConstraintPositionTimeline.class || c == PathConstraintSpacingTimeline.class) {
                        out.writeFloat(key.getPathValue());
                    } else {
                        out.writeFloat(key.getRotateMix());
                        out.writeFloat(key.getTranslateMix());
                    }
                    if (k < keyCount - 1) writeCurve(out, key, SkeletonExportPlan.curveOf(tl, k));
                }
            }
        }

        // 6. Deform timelines
        out.writeVarInt(animationPlan.deformTimelines.size, true);
        Iterator<Entry<String, IndexedMultiMap<SlotModel, TimelineModel>>> deformIt = animationPlan.deformTimelines.entries();
        while (deformIt.hasNext()) {
            Entry<String, IndexedMultiMap<SlotModel, TimelineModel>> skinEntry = deformIt.next();
            out.writeVarInt(animationPlan.deformSkinIndex.get(skinEntry.key, -1), true);
            IndexedMultiMap<SlotModel, TimelineModel> slotDeforms = skinEntry.value;
            out.writeVarInt(slotDeforms.entryMap.size, true);
            for (Entry<SlotModel, Array<TimelineModel>> slotEntry : slotDeforms) {
                out.writeVarInt(plan.slotIndex(slotEntry.key), true);
                Array<TimelineModel> attDeforms = slotEntry.value;
                out.writeVarInt(attDeforms.size, true);
                for (TimelineModel tl : attDeforms) {
                    out.writeStringRef(tl.targetAttachment.hasSkinPlaceholder() ? tl.targetAttachment.skinPlaceholder.name.trim() : tl.targetAttachment.name.trim());
                    int keyCount = tl.keys.size;
                    out.writeVarInt(keyCount, true);
                    for (int k = 0; k < keyCount; ++k) {
                        AnimationKey key = tl.keys.get(k);
                        out.writeFloat(key.time / fps);
                        SkeletonExportPlan.DeformSlice slice = SkeletonExportPlan.deformSlice(tl, key);
                        int len = slice.length();
                        out.writeVarInt(len, true);
                        if (len > 0) {
                            out.writeVarInt(slice.start, true);
                            for (int v = slice.start; v < slice.end; ++v) {
                                out.writeFloat(slice.vertices.get(v));
                            }
                        }
                        if (k < keyCount - 1) writeCurve(out, key, SkeletonExportPlan.curveOf(tl, k));
                    }
                }
            }
        }

        // 7. Draw order timeline (the planner applied the keys' offsets)
        if (animationPlan.drawOrderKeys == null) {
            out.writeVarInt(0, true);
        } else {
            out.writeVarInt(animationPlan.drawOrderKeys.size, true);
            for (AnimationKey key : animationPlan.drawOrderKeys) {
                out.writeFloat(key.time / fps);
                out.writeVarInt(key.drawOrderOffsets.size, true);
                for (SkeletonSlotLookup lookup : key.drawOrderOffsets) {
                    out.writeVarInt(plan.slotIndex(lookup.slotModel), true);
                    out.writeVarInt(lookup.intValue, true);
                }
            }
        }

        // 8. Event timeline
        out.writeVarInt(animationPlan.eventKeys.size, true);
        for (AnimationKey key : animationPlan.eventKeys) {
            EventKey evKey = key.eventKey;
            out.writeFloat(key.time / fps);
            out.writeVarInt(plan.indexOf(evKey.eventModel), true);
            out.writeVarInt(evKey.intValue, false);
            out.writeFloat(evKey.floatValue);
            boolean customString = !evKey.stringValue.equals(evKey.eventModel.stringValue);
            out.writeBoolean(customString);
            if (customString) {
                out.writeStringRef(evKey.stringValue);
            }
            if (evKey.eventModel.hasAudioPath()) {
                out.writeFloat(evKey.volume);
                out.writeFloat(evKey.balance);
            }
        }
    }

    private static void writeCurve(RfbBuffer.Writer out, AnimationKey key, CurveType curveType) {
        if (curveType == CurveType.linear) {
            out.writeByte(0);
            return;
        }
        if (curveType == CurveType.stepped) {
            out.writeByte(1);
            return;
        }
        out.writeByte(2);
        out.writeFloat(key.cx1);
        out.writeFloat(key.cy1);
        out.writeFloat(key.cx2);
        out.writeFloat(key.cy2);
    }
}
