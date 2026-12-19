package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.SerializationException;
import com.ownProject.rigflow.editor.importer.ImportSkeletonBinaryReader;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.SkinEntry;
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
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentType;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.NoAtlasAttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.ExportScenes.Format;
import com.ownProject.rigflow.test.ExportScenes.Output;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that {@link RfbReader} and {@link SkeletonBinaryReader} (legacy {@code .skel} path) decode identical
 * {@link SkeletonData} through {@link BinarySkeletonDecoder}, and that malformed binary inputs fail cleanly with
 * {@link SerializationException} without OOM or secondary stream re-reads.
 */
public class BinaryReaderParityTest {

    @Test(timeout = 120000)
    public void rfbAndLegacySkelProduceIdenticalSkeletonData() throws Exception {
        TestFixtures.headless(() -> {
            for (boolean nonessential : new boolean[] {true, false}) {
                Output rfbOut = ExportScenes.export(ExportScenes::wide, Format.rfb, nonessential, false);
                assertNull("rfb export error", rfbOut.error);

                File dir = TestFixtures.tempDir("rigflow-binary-parity");
                try {
                    File rfbFile = new File(dir, "wide.rfb");
                    Files.write(rfbFile.toPath(), rfbOut.bytes);

                    ImportSkeletonBinaryReader unscaledReader = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader());
                    SkeletonData unscaled = unscaledReader.readSkeletonData(new FileHandle(rfbFile));
                    byte[] skelBytes = encodeLegacySkel(unscaled, unscaledReader.curvesByTimeline, nonessential);

                    File skelFile = new File(dir, "wide.skel");
                    Files.write(skelFile.toPath(), skelBytes);

                    for (float scale : new float[] {1.0f, 0.5f}) {
                        ImportSkeletonBinaryReader rfbReader = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader());
                        rfbReader.scale = scale;
                        SkeletonData rfbData = rfbReader.readSkeletonData(new FileHandle(rfbFile));

                        ImportSkeletonBinaryReader skelReader = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader());
                        skelReader.scale = scale;
                        SkeletonData skelData = skelReader.readSkeletonData(new FileHandle(skelFile));

                        assertSkeletonDataEquals("nonessential=" + nonessential + " scale=" + scale, rfbData, rfbReader, skelData, skelReader, nonessential);
                    }
                } finally {
                    TestFixtures.deleteRecursively(dir);
                }
            }
            return null;
        });
    }

    @Test(timeout = 60000)
    public void legacySkelReadsFileOnce() throws Exception {
        byte[] skelBytes = minimalLegacySkel(null, null, false, null, null);
        AtomicInteger opens = new AtomicInteger();
        FileHandle countingHandle = new FileHandle("single-read.skel") {
            @Override
            public InputStream read() {
                opens.incrementAndGet();
                return new ByteArrayInputStream(skelBytes);
            }
        };
        SkeletonData data = new SkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(countingHandle);
        assertEquals("legacy .skel file read count", 1, opens.get());
        assertEquals("bones read", 1, data.bones.size);
        assertEquals("root bone name", "root", data.bones.first().name);
    }

    @Test(timeout = 60000)
    public void legacySkelAllowsNullHeaderStrings() throws Exception {
        byte[] skelBytes = minimalLegacySkel(null, null, true, null, null);
        SkeletonData data = new SkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(inMemoryHandle("null-header.skel", skelBytes));
        assertNull("null hash preserved", data.hash);
        assertNull("null version preserved", data.version);
        assertNull("null imagesPath preserved", data.imagesPath);
        assertNull("null audioPath preserved", data.audioPath);
        assertEquals("fps read", 24.0f, data.fps);
        assertEquals("bone count", 1, data.bones.size);
    }

    @Test(timeout = 60000)
    public void truncatedVarIntThrowsSerializationException() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeLegacyString(out, "h");
        writeLegacyString(out, "1.0.0");
        writeFloat(out, 0);
        writeFloat(out, 0);
        writeFloat(out, 0);
        writeFloat(out, 0);
        out.write(0); // nonessential = false
        out.write(0x80); // truncated varint at string table count
        assertSerializationFails("truncated varint in legacy .skel", "truncated.skel", out.toByteArray());
    }

    @Test(timeout = 60000)
    public void corruptRfbAndLegacyInputsFailWithSerializationException() throws Exception {
        // 1. Shorter than 20 bytes
        assertSerializationFails("short RFB", "short.rfb", new byte[] {'R', 'F', 'R', 'B', 0, 2});

        // 2. Bad magic
        byte[] badMagic = new byte[20];
        badMagic[0] = 'R'; badMagic[1] = 'F'; badMagic[2] = 'R'; badMagic[3] = 'X';
        assertSerializationFails("bad magic", "badmagic.rfb", badMagic);

        // 3. Unsupported major version
        assertSerializationFails("unsupported version", "badver.rfb", buildRfb(3, 0, 0, new int[0], new int[0], new int[0], new int[0], new byte[0][]));

        // 4. Bad CRC32
        byte[] badCrc = buildRfb(RfbFormat.VERSION_MAJOR, 0, 0, new int[0], new int[0], new int[0], new int[0], new byte[0][]);
        badCrc[12] ^= 0x55;
        assertSerializationFails("bad CRC32", "badcrc.rfb", badCrc);

        // 5. Huge chunk count with valid CRC over empty directory
        assertSerializationFails("chunkCount exceeds file size", "badchunks.rfb", buildRfbWithClaimedChunks(500));

        // 6. Negative rawLen / storedLen
        assertSerializationFails("negative chunk length", "neglen.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, 0, new int[] {RfbFormat.TAG_META}, new int[] {-1}, new int[] {0}, new int[] {0}, new byte[][] {new byte[0]}));

        // 7. Huge STRS string pool count (must fail cleanly, not OOM)
        RfbBuffer.Writer hugePool = new RfbBuffer.Writer(16, null);
        hugePool.writeVarInt(1_000_000_000, true);
        assertSerializationFails("huge STRS count", "hugepool.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, 0, new int[] {RfbFormat.TAG_STRS}, new int[] {hugePool.toByteArray().length},
                        new int[] {hugePool.toByteArray().length}, new int[] {0}, new byte[][] {hugePool.toByteArray()}));

        // 8. Out-of-bounds string pool reference in BONE chunk
        RfbStringPool emptyPool = new RfbStringPool();
        RfbBuffer.Writer strsWriter = new RfbBuffer.Writer(16, null);
        emptyPool.writeTo(strsWriter);
        byte[] emptyStrs = strsWriter.toByteArray();
        RfbBuffer.Writer badBone = new RfbBuffer.Writer(32, null);
        badBone.writeVarInt(1, true);
        badBone.writeVarInt(99, true); // out-of-bounds string ref
        byte[] badBoneBytes = badBone.toByteArray();
        assertSerializationFails("out-of-bounds STRS ref", "badref.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, 0,
                        new int[] {RfbFormat.TAG_STRS, RfbFormat.TAG_BONE},
                        new int[] {emptyStrs.length, badBoneBytes.length},
                        new int[] {emptyStrs.length, badBoneBytes.length},
                        new int[] {0, 0},
                        new byte[][] {emptyStrs, badBoneBytes}));

        // 9. DEFLATE payload inflating beyond claimed rawLen
        byte[] inflatedPayload = new byte[128];
        byte[] deflated = RfbFormat.deflate(inflatedPayload);
        assertSerializationFails("inflate exceeds rawLen", "inflateoverflow.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, RfbFormat.FLAG_COMPRESSED,
                        new int[] {RfbFormat.TAG_STRS},
                        new int[] {16},
                        new int[] {deflated.length},
                        new int[] {RfbFormat.CHUNK_FLAG_DEFLATE},
                        new byte[][] {deflated}));

        // 10. Deform timeline pointing to missing attachment -> SerializationException (not NPE)
        RfbStringPool deformPool = new RfbStringPool();
        RfbBuffer.Writer animWriter = new RfbBuffer.Writer(64, deformPool);
        animWriter.writeVarInt(1, true); // 1 animation
        animWriter.writeStringRef("anim");
        for (int s = 0; s < 5; s++) animWriter.writeVarInt(0, true); // slot, bone, ik, tc, pc = 0
        animWriter.writeVarInt(1, true); // 1 deform skin
        animWriter.writeVarInt(0, true); // skin 0 (default)
        animWriter.writeVarInt(1, true); // 1 deform slot
        animWriter.writeVarInt(0, true); // slot 0
        animWriter.writeVarInt(1, true); // 1 attachment
        animWriter.writeStringRef("missing-mesh");
        byte[] deformAnim = animWriter.toByteArray();

        RfbBuffer.Writer skinWriter = new RfbBuffer.Writer(32, deformPool);
        skinWriter.writeVarInt(1, true); // 1 slot in default skin
        skinWriter.writeVarInt(0, true); // slot 0
        skinWriter.writeVarInt(0, true); // 0 attachments
        skinWriter.writeVarInt(0, true); // 0 named skins
        byte[] deformSkin = skinWriter.toByteArray();

        RfbBuffer.Writer boneWriter = new RfbBuffer.Writer(64, deformPool);
        boneWriter.writeVarInt(1, true);
        boneWriter.writeStringRef("root");
        for (int f = 0; f < 8; f++) boneWriter.writeFloat(0);
        boneWriter.writeVarInt(0, true);
        boneWriter.writeBoolean(false);
        byte[] oneBone = boneWriter.toByteArray();

        RfbBuffer.Writer slotWriter = new RfbBuffer.Writer(32, deformPool);
        slotWriter.writeVarInt(1, true);
        slotWriter.writeStringRef("s0");
        slotWriter.writeVarInt(0, true);
        slotWriter.writeInt(Color.rgba8888(Color.WHITE));
        slotWriter.writeInt(-1);
        slotWriter.writeStringRef(null);
        slotWriter.writeVarInt(0, true);
        byte[] oneSlot = slotWriter.toByteArray();

        RfbBuffer.Writer deformStrsWriter = new RfbBuffer.Writer(64, null);
        deformPool.writeTo(deformStrsWriter);
        byte[] deformStrs = deformStrsWriter.toByteArray();

        assertSerializationFails("missing deform attachment", "missingdeform.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, 0,
                        new int[] {RfbFormat.TAG_STRS, RfbFormat.TAG_BONE, RfbFormat.TAG_SLOT, RfbFormat.TAG_SKIN, RfbFormat.TAG_ANIM},
                        new int[] {deformStrs.length, oneBone.length, oneSlot.length, deformSkin.length, deformAnim.length},
                        new int[] {deformStrs.length, oneBone.length, oneSlot.length, deformSkin.length, deformAnim.length},
                        new int[] {0, 0, 0, 0, 0},
                        new byte[][] {deformStrs, oneBone, oneSlot, deformSkin, deformAnim}));

        // 11. DrawOrder offsetCount > totalSlots -> SerializationException (not NegativeArraySizeException)
        RfbStringPool doPool = new RfbStringPool();
        RfbBuffer.Writer doAnim = new RfbBuffer.Writer(64, doPool);
        doAnim.writeVarInt(1, true);
        doAnim.writeStringRef("do");
        for (int s = 0; s < 6; s++) doAnim.writeVarInt(0, true); // slot..deform = 0
        doAnim.writeVarInt(1, true); // 1 draw order key
        doAnim.writeFloat(0.0f);
        doAnim.writeVarInt(5, true); // offsetCount = 5 > 1 slot
        byte[] doAnimBytes = doAnim.toByteArray();

        RfbBuffer.Writer doBone = new RfbBuffer.Writer(64, doPool);
        doBone.writeVarInt(1, true);
        doBone.writeStringRef("root");
        for (int f = 0; f < 8; f++) doBone.writeFloat(0);
        doBone.writeVarInt(0, true);
        doBone.writeBoolean(false);
        byte[] doBoneBytes = doBone.toByteArray();

        RfbBuffer.Writer doSlot = new RfbBuffer.Writer(32, doPool);
        doSlot.writeVarInt(1, true);
        doSlot.writeStringRef("s0");
        doSlot.writeVarInt(0, true);
        doSlot.writeInt(Color.rgba8888(Color.WHITE));
        doSlot.writeInt(-1);
        doSlot.writeStringRef(null);
        doSlot.writeVarInt(0, true);
        byte[] doSlotBytes = doSlot.toByteArray();

        RfbBuffer.Writer doStrsWriter = new RfbBuffer.Writer(64, null);
        doPool.writeTo(doStrsWriter);
        byte[] doStrsBytes = doStrsWriter.toByteArray();

        assertSerializationFails("drawOrder offsetCount > totalSlots", "baddraworder.rfb",
                buildRfb(RfbFormat.VERSION_MAJOR, 0, 0,
                        new int[] {RfbFormat.TAG_STRS, RfbFormat.TAG_BONE, RfbFormat.TAG_SLOT, RfbFormat.TAG_ANIM},
                        new int[] {doStrsBytes.length, doBoneBytes.length, doSlotBytes.length, doAnimBytes.length},
                        new int[] {doStrsBytes.length, doBoneBytes.length, doSlotBytes.length, doAnimBytes.length},
                        new int[] {0, 0, 0, 0},
                        new byte[][] {doStrsBytes, doBoneBytes, doSlotBytes, doAnimBytes}));

        // 12. Huge bone count in legacy .skel -> SerializationException (not OOM)
        ByteArrayOutputStream hugeSkel = new ByteArrayOutputStream();
        writeLegacyString(hugeSkel, null);
        writeLegacyString(hugeSkel, null);
        for (int f = 0; f < 4; f++) writeFloat(hugeSkel, 0);
        hugeSkel.write(0); // nonessential = false
        writeVarInt(hugeSkel, 0, true); // 0 strings
        writeVarInt(hugeSkel, 1_000_000_000, true); // 1B bones
        assertSerializationFails("huge bone count in legacy .skel", "hugebones.skel", hugeSkel.toByteArray());
    }

    // ------------------------------------------------------------------ assertion helpers

    private static void assertSerializationFails(String label, String fileName, byte[] bytes) {
        try {
            new SkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(inMemoryHandle(fileName, bytes));
            fail(label + ": expected SerializationException");
        } catch (SerializationException expected) {
            // expected
        }
    }

    private static FileHandle inMemoryHandle(String name, byte[] bytes) {
        return new FileHandle(name) {
            @Override
            public InputStream read() {
                return new ByteArrayInputStream(bytes);
            }
        };
    }

    private static byte[] buildRfbWithClaimedChunks(int chunkCount) {
        RfbBuffer.Writer file = new RfbBuffer.Writer(20, null);
        file.writeInt(RfbFormat.MAGIC);
        file.writeShort(RfbFormat.VERSION_MAJOR);
        file.writeShort(0);
        file.writeShort(0);
        file.writeShort(chunkCount);
        file.writeInt(RfbFormat.crc32(new byte[0], 0, 0));
        file.writeInt(0);
        return file.toByteArray();
    }

    private static byte[] buildRfb(int major, int minor, int containerFlags, int[] tags, int[] rawLens, int[] storedLens, int[] chunkFlags, byte[][] payloads) {
        RfbBuffer.Writer body = new RfbBuffer.Writer(256, null);
        int totalUncompressed = 0;
        for (int i = 0; i < tags.length; i++) {
            body.writeInt(tags[i]);
            body.writeInt(rawLens[i]);
            body.writeInt(storedLens[i]);
            body.writeInt(chunkFlags[i]);
            totalUncompressed += Math.max(0, rawLens[i]);
        }
        for (byte[] payload : payloads) {
            body.writeBytes(payload);
        }
        byte[] bodyBytes = body.toByteArray();
        int crc = RfbFormat.crc32(bodyBytes, 0, bodyBytes.length);
        RfbBuffer.Writer file = new RfbBuffer.Writer(20 + bodyBytes.length, null);
        file.writeInt(RfbFormat.MAGIC);
        file.writeShort(major);
        file.writeShort(minor);
        file.writeShort(containerFlags);
        file.writeShort(tags.length);
        file.writeInt(crc);
        file.writeInt(totalUncompressed);
        file.writeBytes(bodyBytes);
        return file.toByteArray();
    }

    private static void assertSkeletonDataEquals(String ctx, SkeletonData a, ImportSkeletonBinaryReader ar, SkeletonData b, ImportSkeletonBinaryReader br, boolean nonessential) {
        assertEquals(ctx + " hash", a.hash, b.hash);
        assertEquals(ctx + " version", a.version, b.version);
        assertEquals(ctx + " x", a.x, b.x);
        assertEquals(ctx + " y", a.y, b.y);
        assertEquals(ctx + " width", a.width, b.width);
        assertEquals(ctx + " height", a.height, b.height);
        if (nonessential) {
            assertEquals(ctx + " fps", a.fps, b.fps);
            assertEquals(ctx + " imagesPath", a.imagesPath, b.imagesPath);
            assertEquals(ctx + " audioPath", a.audioPath, b.audioPath);
        }
        assertEquals(ctx + " bones", a.bones.size, b.bones.size);
        for (int i = 0; i < a.bones.size; i++) {
            BoneData ba = a.bones.get(i), bb = b.bones.get(i);
            assertEquals(ctx + " bone name " + i, ba.name, bb.name);
            assertEquals(ctx + " bone parent " + i, ba.parent == null ? null : ba.parent.name, bb.parent == null ? null : bb.parent.name);
            assertEquals(ctx + " bone rot " + i, ba.rotation, bb.rotation);
            assertEquals(ctx + " bone x " + i, ba.x, bb.x);
            assertEquals(ctx + " bone y " + i, ba.y, bb.y);
            assertEquals(ctx + " bone sx " + i, ba.scaleX, bb.scaleX);
            assertEquals(ctx + " bone sy " + i, ba.scaleY, bb.scaleY);
            assertEquals(ctx + " bone shx " + i, ba.shearX, bb.shearX);
            assertEquals(ctx + " bone shy " + i, ba.shearY, bb.shearY);
            assertEquals(ctx + " bone len " + i, ba.length, bb.length);
            assertEquals(ctx + " bone tm " + i, ba.transformMode, bb.transformMode);
            assertEquals(ctx + " bone skinReq " + i, ba.skinRequired, bb.skinRequired);
            assertEquals(ctx + " bone color " + i, ba.color.toString(), bb.color.toString());
        }
        assertEquals(ctx + " slots", a.slots.size, b.slots.size);
        for (int i = 0; i < a.slots.size; i++) {
            SlotData sa = a.slots.get(i), sb = b.slots.get(i);
            assertEquals(ctx + " slot name " + i, sa.name, sb.name);
            assertEquals(ctx + " slot bone " + i, sa.boneData.name, sb.boneData.name);
            assertEquals(ctx + " slot color " + i, sa.color.toString(), sb.color.toString());
            assertEquals(ctx + " slot dark " + i, sa.darkColor == null ? null : sa.darkColor.toString(), sb.darkColor == null ? null : sb.darkColor.toString());
            assertEquals(ctx + " slot att " + i, sa.attachmentName, sb.attachmentName);
            assertEquals(ctx + " slot blend " + i, sa.blendMode, sb.blendMode);
        }
        assertEquals(ctx + " iks", a.ikConstraints.size, b.ikConstraints.size);
        for (int i = 0; i < a.ikConstraints.size; i++) {
            IkConstraintData ia = a.ikConstraints.get(i), ib = b.ikConstraints.get(i);
            assertEquals(ctx + " ik name", ia.name, ib.name);
            assertEquals(ctx + " ik order", ia.order, ib.order);
            assertEquals(ctx + " ik skinReq", ia.skinRequired, ib.skinRequired);
            assertEquals(ctx + " ik bones", ia.bones.size, ib.bones.size);
            for (int k = 0; k < ia.bones.size; k++) assertEquals(ctx + " ik bone", ia.bones.get(k).name, ib.bones.get(k).name);
            assertEquals(ctx + " ik target", ia.target.name, ib.target.name);
            assertEquals(ctx + " ik mix", ia.mix, ib.mix);
            assertEquals(ctx + " ik softness", ia.softness, ib.softness);
            assertEquals(ctx + " ik bend", ia.bendDirection, ib.bendDirection);
            assertEquals(ctx + " ik compress", ia.shouldCompress, ib.shouldCompress);
            assertEquals(ctx + " ik stretch", ia.shouldStretch, ib.shouldStretch);
            assertEquals(ctx + " ik uniform", ia.isUniform, ib.isUniform);
        }
        assertEquals(ctx + " tcs", a.transformConstraints.size, b.transformConstraints.size);
        for (int i = 0; i < a.transformConstraints.size; i++) {
            TransformConstraintData ta = a.transformConstraints.get(i), tb = b.transformConstraints.get(i);
            assertEquals(ctx + " tc name", ta.name, tb.name);
            assertEquals(ctx + " tc order", ta.order, tb.order);
            assertEquals(ctx + " tc local", ta.local, tb.local);
            assertEquals(ctx + " tc rel", ta.relative, tb.relative);
            assertEquals(ctx + " tc rot", ta.rotationOffset, tb.rotationOffset);
            assertEquals(ctx + " tc tx", ta.translationXOffset, tb.translationXOffset);
            assertEquals(ctx + " tc ty", ta.translationYOffset, tb.translationYOffset);
            assertEquals(ctx + " tc sx", ta.scaleXOffset, tb.scaleXOffset);
            assertEquals(ctx + " tc sy", ta.scaleYOffset, tb.scaleYOffset);
            assertEquals(ctx + " tc shy", ta.shearYOffset, tb.shearYOffset);
            assertEquals(ctx + " tc rMix", ta.rotationMix, tb.rotationMix);
            assertEquals(ctx + " tc tMix", ta.translationMix, tb.translationMix);
            assertEquals(ctx + " tc sMix", ta.scaleMix, tb.scaleMix);
            assertEquals(ctx + " tc shMix", ta.shearMix, tb.shearMix);
        }
        assertEquals(ctx + " pcs", a.pathConstraints.size, b.pathConstraints.size);
        for (int i = 0; i < a.pathConstraints.size; i++) {
            PathConstraintData pa = a.pathConstraints.get(i), pb = b.pathConstraints.get(i);
            assertEquals(ctx + " pc name", pa.name, pb.name);
            assertEquals(ctx + " pc order", pa.order, pb.order);
            assertEquals(ctx + " pc target", pa.target.name, pb.target.name);
            assertEquals(ctx + " pc posMode", pa.positionMode, pb.positionMode);
            assertEquals(ctx + " pc spMode", pa.spacingMode, pb.spacingMode);
            assertEquals(ctx + " pc rotMode", pa.rotateMode, pb.rotateMode);
            assertEquals(ctx + " pc rot", pa.offsetRotation, pb.offsetRotation);
            assertEquals(ctx + " pc pos", pa.position, pb.position);
            assertEquals(ctx + " pc sp", pa.spacing, pb.spacing);
            assertEquals(ctx + " pc rMix", pa.rotateMix, pb.rotateMix);
            assertEquals(ctx + " pc tMix", pa.translateMix, pb.translateMix);
        }
        assertEquals(ctx + " skins", a.skins.size, b.skins.size);
        for (int i = 0; i < a.skins.size; i++) {
            Skin sa = a.skins.get(i), sb = b.skins.get(i);
            assertEquals(ctx + " skin name", sa.name, sb.name);
            assertEquals(ctx + " skin bones", sa.bones.size, sb.bones.size);
            assertEquals(ctx + " skin constraints", sa.constraints.size, sb.constraints.size);
            Array<SkinEntry> ea = sa.attachmentMap.orderedKeys(), eb = sb.attachmentMap.orderedKeys();
            assertEquals(ctx + " skin entries " + sa.name, ea.size, eb.size);
            for (int k = 0; k < ea.size; k++) {
                SkinEntry ka = ea.get(k), kb = eb.get(k);
                assertEquals(ctx + " entry slot", ka.slotIndex, kb.slotIndex);
                assertEquals(ctx + " entry key", ka.name, kb.name);
                assertAttachmentEquals(ctx + " " + sa.name + "/" + ka.name, ka.attachment, kb.attachment);
            }
        }
        assertEquals(ctx + " events", a.events.size, b.events.size);
        for (int i = 0; i < a.events.size; i++) {
            EventData ea = a.events.get(i), eb = b.events.get(i);
            assertEquals(ctx + " ev name", ea.name, eb.name);
            assertEquals(ctx + " ev int", ea.intValue, eb.intValue);
            assertEquals(ctx + " ev float", ea.floatValue, eb.floatValue);
            assertEquals(ctx + " ev string", ea.stringValue, eb.stringValue);
            assertEquals(ctx + " ev audio", ea.audioPath, eb.audioPath);
            assertEquals(ctx + " ev vol", ea.volume, eb.volume);
            assertEquals(ctx + " ev bal", ea.balance, eb.balance);
        }
        assertEquals(ctx + " animations", a.animations.size, b.animations.size);
        for (int i = 0; i < a.animations.size; i++) {
            Animation aa = a.animations.get(i), ab = b.animations.get(i);
            assertEquals(ctx + " anim name", aa.name, ab.name);
            assertEquals(ctx + " anim dur", aa.duration, ab.duration);
            assertEquals(ctx + " anim tls " + aa.name, aa.timelines.size, ab.timelines.size);
            for (int t = 0; t < aa.timelines.size; t++) {
                Timeline ta = aa.timelines.get(t), tb = ab.timelines.get(t);
                assertEquals(ctx + " tl class", ta.getClass(), tb.getClass());
                assertTimelineEquals(ctx + " " + aa.name + "#" + t, ta, ar, tb, br);
            }
        }
    }

    private static void assertAttachmentEquals(String ctx, Attachment a, Attachment b) {
        assertEquals(ctx + " class", a.getClass(), b.getClass());
        assertEquals(ctx + " name", a.getName(), b.getName());
        if (a instanceof RegionAttachment) {
            RegionAttachment ra = (RegionAttachment)a, rb = (RegionAttachment)b;
            assertEquals(ctx + " path", ra.path, rb.path);
            assertEquals(ctx + " x", ra.x, rb.x);
            assertEquals(ctx + " y", ra.y, rb.y);
            assertEquals(ctx + " sx", ra.scaleX, rb.scaleX);
            assertEquals(ctx + " sy", ra.scaleY, rb.scaleY);
            assertEquals(ctx + " rot", ra.rotation, rb.rotation);
            assertEquals(ctx + " w", ra.width, rb.width);
            assertEquals(ctx + " h", ra.height, rb.height);
            assertEquals(ctx + " color", ra.color.toString(), rb.color.toString());
        } else if (a instanceof MeshAttachment) {
            MeshAttachment ma = (MeshAttachment)a, mb = (MeshAttachment)b;
            assertEquals(ctx + " path", ma.path, mb.path);
            assertEquals(ctx + " color", ma.color.toString(), mb.color.toString());
            assertEquals(ctx + " parent", ma.parentMesh == null ? null : ma.parentMesh.getName(), mb.parentMesh == null ? null : mb.parentMesh.getName());
            assertEquals(ctx + " inheritDeform", ma.deformAttachment == ma.parentMesh, mb.deformAttachment == mb.parentMesh);
            assertTrue(ctx + " uvs", Arrays.equals(ma.regionUVs, mb.regionUVs));
            assertTrue(ctx + " tris", Arrays.equals(ma.triangles, mb.triangles));
            assertEquals(ctx + " hull", ma.hullLength, mb.hullLength);
            assertTrue(ctx + " edges", Arrays.equals(ma.edges, mb.edges));
            assertEquals(ctx + " w", ma.width, mb.width);
            assertEquals(ctx + " h", ma.height, mb.height);
            assertVertexEquals(ctx, ma, mb);
        } else if (a instanceof BoundingBoxAttachment) {
            assertVertexEquals(ctx, (VertexAttachment)a, (VertexAttachment)b);
            assertEquals(ctx + " color", ((BoundingBoxAttachment)a).color.toString(), ((BoundingBoxAttachment)b).color.toString());
        } else if (a instanceof ClippingAttachment) {
            ClippingAttachment ca = (ClippingAttachment)a, cb = (ClippingAttachment)b;
            assertEquals(ctx + " endSlot", ca.endSlot.name, cb.endSlot.name);
            assertEquals(ctx + " color", ca.color.toString(), cb.color.toString());
            assertVertexEquals(ctx, ca, cb);
        } else if (a instanceof PathAttachment) {
            PathAttachment pa = (PathAttachment)a, pb = (PathAttachment)b;
            assertEquals(ctx + " closed", pa.closed, pb.closed);
            assertEquals(ctx + " constSpeed", pa.constantSpeed, pb.constantSpeed);
            assertTrue(ctx + " lengths", Arrays.equals(pa.lengths, pb.lengths));
            assertEquals(ctx + " color", pa.color.toString(), pb.color.toString());
            assertVertexEquals(ctx, pa, pb);
        } else if (a instanceof PointAttachment) {
            PointAttachment pa = (PointAttachment)a, pb = (PointAttachment)b;
            assertEquals(ctx + " x", pa.x, pb.x);
            assertEquals(ctx + " y", pa.y, pb.y);
            assertEquals(ctx + " rot", pa.rotation, pb.rotation);
            assertEquals(ctx + " color", pa.color.toString(), pb.color.toString());
        }
    }

    private static void assertVertexEquals(String ctx, VertexAttachment a, VertexAttachment b) {
        assertEquals(ctx + " wvl", a.worldVerticesLength, b.worldVerticesLength);
        assertTrue(ctx + " bones", Arrays.equals(a.bones, b.bones));
        assertTrue(ctx + " verts", Arrays.equals(a.vertices, b.vertices));
    }

    private static void assertTimelineEquals(String ctx, Timeline ta, ImportSkeletonBinaryReader ar, Timeline tb, ImportSkeletonBinaryReader br) {
        if (ta instanceof CurveTimeline) {
            CurveTimeline ca = (CurveTimeline)ta, cb = (CurveTimeline)tb;
            assertEquals(ctx + " frameCount", ca.getFrameCount(), cb.getFrameCount());
            for (int f = 0; f < ca.getFrameCount() - 1; f++) {
                assertEquals(ctx + " curveType " + f, ca.getCurveType(f), cb.getCurveType(f));
                if (ca.getCurveType(f) == 2) {
                    float[] ha = ar.curvesByTimeline.get(ca).get(f);
                    float[] hb = br.curvesByTimeline.get(cb).get(f);
                    assertTrue(ctx + " handles " + f, Arrays.equals(ha, hb));
                }
            }
        }
        if (ta instanceof AttachmentTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((AttachmentTimeline)ta).frames, ((AttachmentTimeline)tb).frames));
            assertEquals(ctx + " names", Arrays.asList(((AttachmentTimeline)ta).stringArray), Arrays.asList(((AttachmentTimeline)tb).stringArray));
        } else if (ta instanceof ColorTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((ColorTimeline)ta).frames, ((ColorTimeline)tb).frames));
        } else if (ta instanceof TwoColorTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((TwoColorTimeline)ta).frames, ((TwoColorTimeline)tb).frames));
        } else if (ta instanceof RotateTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((RotateTimeline)ta).frames, ((RotateTimeline)tb).frames));
        } else if (ta instanceof TranslateTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((TranslateTimeline)ta).frames, ((TranslateTimeline)tb).frames));
        } else if (ta instanceof IkConstraintTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((IkConstraintTimeline)ta).frames, ((IkConstraintTimeline)tb).frames));
        } else if (ta instanceof TransformConstraintTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((TransformConstraintTimeline)ta).frames, ((TransformConstraintTimeline)tb).frames));
        } else if (ta instanceof PathConstraintPositionTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((PathConstraintPositionTimeline)ta).frames, ((PathConstraintPositionTimeline)tb).frames));
        } else if (ta instanceof PathConstraintMixTimeline) {
            assertTrue(ctx + " frames", Arrays.equals(((PathConstraintMixTimeline)ta).frames, ((PathConstraintMixTimeline)tb).frames));
        } else if (ta instanceof DeformTimeline) {
            DeformTimeline da = (DeformTimeline)ta, db = (DeformTimeline)tb;
            assertTrue(ctx + " frames", Arrays.equals(da.frames, db.frames));
            for (int f = 0; f < da.frames.length; f++) {
                assertTrue(ctx + " deform " + f, Arrays.equals(da.frameVertices[f], db.frameVertices[f]));
            }
        } else if (ta instanceof DrawOrderTimeline) {
            DrawOrderTimeline da = (DrawOrderTimeline)ta, db = (DrawOrderTimeline)tb;
            assertTrue(ctx + " frames", Arrays.equals(da.frames, db.frames));
            for (int f = 0; f < da.frames.length; f++) {
                assertTrue(ctx + " order " + f, Arrays.equals(da.intValues[f], db.intValues[f]));
            }
        } else if (ta instanceof EventTimeline) {
            EventTimeline ea = (EventTimeline)ta, eb = (EventTimeline)tb;
            assertTrue(ctx + " frames", Arrays.equals(ea.frames, eb.frames));
            for (int f = 0; f < ea.frames.length; f++) {
                SkeletonEvent sa = ea.skeletonEventArray[f], sb = eb.skeletonEventArray[f];
                assertEquals(ctx + " ev " + f, sa.eventData.name, sb.eventData.name);
                assertEquals(ctx + " ev int " + f, sa.intValue, sb.intValue);
                assertEquals(ctx + " ev float " + f, sa.floatValue, sb.floatValue);
                assertEquals(ctx + " ev text " + f, sa.text, sb.text);
                assertEquals(ctx + " ev vol " + f, sa.volume, sb.volume);
                assertEquals(ctx + " ev bal " + f, sa.balance, sb.balance);
            }
        }
    }

    // ------------------------------------------------------------------ legacy .skel test encoders

    private static byte[] minimalLegacySkel(String hash, String version, boolean nonessential, String imagesPath, String audioPath) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeLegacyString(out, hash);
        writeLegacyString(out, version);
        for (int i = 0; i < 4; i++) writeFloat(out, 0);
        out.write(nonessential ? 1 : 0);
        if (nonessential) {
            writeFloat(out, 24.0f);
            writeLegacyString(out, imagesPath);
            writeLegacyString(out, audioPath);
        }
        writeVarInt(out, 0, true); // 0 pooled strings
        writeVarInt(out, 1, true); // 1 bone
        writeLegacyString(out, "root");
        for (int i = 0; i < 8; i++) writeFloat(out, 0);
        writeVarInt(out, 0, true);
        out.write(0);
        if (nonessential) writeInt(out, Color.rgba8888(Color.WHITE));
        for (int i = 0; i < 8; i++) writeVarInt(out, 0, true); // slots, ik, tc, pc, defaultSkin slots, namedSkins, events, anims = 0
        return out.toByteArray();
    }

    private static byte[] encodeLegacySkel(SkeletonData data, com.badlogic.gdx.utils.ObjectMap<CurveTimeline, IntMap<float[]>> curves, boolean nonessential) throws IOException {
        RfbStringPool pool = new RfbStringPool();
        ByteArrayOutputStream body = new ByteArrayOutputStream();

        // Bones
        writeVarInt(body, data.bones.size, true);
        for (int i = 0; i < data.bones.size; i++) {
            BoneData b = data.bones.get(i);
            writeLegacyString(body, b.name);
            if (i != 0) writeVarInt(body, data.bones.indexOf(b.parent, true), true);
            writeFloat(body, b.rotation);
            writeFloat(body, b.x);
            writeFloat(body, b.y);
            writeFloat(body, b.scaleX);
            writeFloat(body, b.scaleY);
            writeFloat(body, b.shearX);
            writeFloat(body, b.shearY);
            writeFloat(body, b.length);
            writeVarInt(body, b.transformMode.ordinal(), true);
            body.write(b.skinRequired ? 1 : 0);
            if (nonessential) writeInt(body, Color.rgba8888(b.color));
        }

        // Slots
        writeVarInt(body, data.slots.size, true);
        for (int i = 0; i < data.slots.size; i++) {
            SlotData s = data.slots.get(i);
            writeLegacyString(body, s.name);
            writeVarInt(body, data.bones.indexOf(s.boneData, true), true);
            writeInt(body, Color.rgba8888(s.color));
            writeInt(body, s.darkColor == null ? -1 : Color.rgb888(s.darkColor));
            writeVarInt(body, pool.intern(s.attachmentName), true);
            writeVarInt(body, s.blendMode.ordinal(), true);
        }

        // IK
        writeVarInt(body, data.ikConstraints.size, true);
        for (IkConstraintData ik : data.ikConstraints) {
            writeLegacyString(body, ik.name);
            writeVarInt(body, ik.order, true);
            body.write(ik.skinRequired ? 1 : 0);
            writeVarInt(body, ik.bones.size, true);
            for (BoneData b : ik.bones) writeVarInt(body, data.bones.indexOf(b, true), true);
            writeVarInt(body, data.bones.indexOf(ik.target, true), true);
            writeFloat(body, ik.mix);
            writeFloat(body, ik.softness);
            body.write(ik.bendDirection);
            body.write(ik.shouldCompress ? 1 : 0);
            body.write(ik.shouldStretch ? 1 : 0);
            body.write(ik.isUniform ? 1 : 0);
        }

        // Transform
        writeVarInt(body, data.transformConstraints.size, true);
        for (TransformConstraintData tc : data.transformConstraints) {
            writeLegacyString(body, tc.name);
            writeVarInt(body, tc.order, true);
            body.write(tc.skinRequired ? 1 : 0);
            writeVarInt(body, tc.bones.size, true);
            for (BoneData b : tc.bones) writeVarInt(body, data.bones.indexOf(b, true), true);
            writeVarInt(body, data.bones.indexOf(tc.target, true), true);
            body.write(tc.local ? 1 : 0);
            body.write(tc.relative ? 1 : 0);
            writeFloat(body, tc.rotationOffset);
            writeFloat(body, tc.translationXOffset);
            writeFloat(body, tc.translationYOffset);
            writeFloat(body, tc.scaleXOffset);
            writeFloat(body, tc.scaleYOffset);
            writeFloat(body, tc.shearYOffset);
            writeFloat(body, tc.rotationMix);
            writeFloat(body, tc.translationMix);
            writeFloat(body, tc.scaleMix);
            writeFloat(body, tc.shearMix);
        }

        // Path
        writeVarInt(body, data.pathConstraints.size, true);
        for (PathConstraintData pc : data.pathConstraints) {
            writeLegacyString(body, pc.name);
            writeVarInt(body, pc.order, true);
            body.write(pc.skinRequired ? 1 : 0);
            writeVarInt(body, pc.bones.size, true);
            for (BoneData b : pc.bones) writeVarInt(body, data.bones.indexOf(b, true), true);
            writeVarInt(body, data.slots.indexOf(pc.target, true), true);
            writeVarInt(body, pc.positionMode.ordinal(), true);
            writeVarInt(body, pc.spacingMode.ordinal(), true);
            writeVarInt(body, pc.rotateMode.ordinal(), true);
            writeFloat(body, pc.offsetRotation);
            writeFloat(body, pc.position);
            writeFloat(body, pc.spacing);
            writeFloat(body, pc.rotateMix);
            writeFloat(body, pc.translateMix);
        }

        // Default skin + named skins
        writeSkin(body, data, data.defaultSkin, true, nonessential, pool);
        List<Skin> namedSkins = new ArrayList<>();
        for (Skin skin : data.skins) if (skin != data.defaultSkin) namedSkins.add(skin);
        writeVarInt(body, namedSkins.size(), true);
        for (Skin skin : namedSkins) writeSkin(body, data, skin, false, nonessential, pool);

        // Events
        writeVarInt(body, data.events.size, true);
        for (EventData ev : data.events) {
            writeVarInt(body, pool.intern(ev.name), true);
            writeVarInt(body, ev.intValue, false);
            writeFloat(body, ev.floatValue);
            writeLegacyString(body, ev.stringValue);
            writeLegacyString(body, ev.audioPath);
            if (ev.audioPath != null) {
                writeFloat(body, ev.volume);
                writeFloat(body, ev.balance);
            }
        }

        // Animations
        writeVarInt(body, data.animations.size, true);
        for (Animation anim : data.animations) {
            writeLegacyString(body, anim.name);
            writeAnimation(body, data, anim, curves, pool);
        }

        // Header + string table + body
        ByteArrayOutputStream full = new ByteArrayOutputStream();
        writeLegacyString(full, data.hash);
        writeLegacyString(full, data.version);
        writeFloat(full, data.x);
        writeFloat(full, data.y);
        writeFloat(full, data.width);
        writeFloat(full, data.height);
        full.write(nonessential ? 1 : 0);
        if (nonessential) {
            writeFloat(full, data.fps);
            writeLegacyString(full, data.imagesPath);
            writeLegacyString(full, data.audioPath);
        }
        writeVarInt(full, pool.size(), true);
        for (int i = 1; i <= pool.size(); i++) writeLegacyString(full, pool.get(i));
        full.writeBytes(body.toByteArray());
        return full.toByteArray();
    }

    private static void writeSkin(ByteArrayOutputStream out, SkeletonData data, Skin skin, boolean isDefault, boolean nonessential, RfbStringPool pool) throws IOException {
        if (isDefault) {
            if (skin == null || skin.attachmentMap.size == 0) {
                writeVarInt(out, 0, true);
                return;
            }
        } else {
            writeVarInt(out, pool.intern(skin.name), true);
            writeVarInt(out, skin.bones.size, true);
            for (BoneData b : skin.bones) writeVarInt(out, data.bones.indexOf(b, true), true);
            List<Integer> iks = new ArrayList<>(), tcs = new ArrayList<>(), pcs = new ArrayList<>();
            for (ConstraintData c : skin.constraints) {
                if (c instanceof IkConstraintData) iks.add(data.ikConstraints.indexOf((IkConstraintData)c, true));
                else if (c instanceof TransformConstraintData) tcs.add(data.transformConstraints.indexOf((TransformConstraintData)c, true));
                else if (c instanceof PathConstraintData) pcs.add(data.pathConstraints.indexOf((PathConstraintData)c, true));
            }
            writeVarInt(out, iks.size(), true);
            for (int idx : iks) writeVarInt(out, idx, true);
            writeVarInt(out, tcs.size(), true);
            for (int idx : tcs) writeVarInt(out, idx, true);
            writeVarInt(out, pcs.size(), true);
            for (int idx : pcs) writeVarInt(out, idx, true);
        }

        Map<Integer, List<SkinEntry>> bySlot = new LinkedHashMap<>();
        Array<SkinEntry> ordered = skin.attachmentMap.orderedKeys();
        for (int i = 0; i < ordered.size; i++) {
            SkinEntry entry = ordered.get(i);
            bySlot.computeIfAbsent(entry.slotIndex, k -> new ArrayList<>()).add(entry);
        }
        writeVarInt(out, bySlot.size(), true);
        for (Map.Entry<Integer, List<SkinEntry>> e : bySlot.entrySet()) {
            writeVarInt(out, e.getKey(), true);
            writeVarInt(out, e.getValue().size(), true);
            for (SkinEntry entry : e.getValue()) {
                writeAttachment(out, data, entry, nonessential, pool);
            }
        }
    }

    private static void writeAttachment(ByteArrayOutputStream out, SkeletonData data, SkinEntry entry, boolean nonessential, RfbStringPool pool) throws IOException {
        Attachment att = entry.attachment;
        writeVarInt(out, pool.intern(entry.name), true);
        writeVarInt(out, att.getName().equals(entry.name) ? 0 : pool.intern(att.getName()), true);
        if (att instanceof RegionAttachment) {
            RegionAttachment r = (RegionAttachment)att;
            out.write(AttachmentType.region.ordinal());
            writeVarInt(out, r.path.equals(att.getName()) ? 0 : pool.intern(r.path), true);
            writeFloat(out, r.rotation);
            writeFloat(out, r.x);
            writeFloat(out, r.y);
            writeFloat(out, r.scaleX);
            writeFloat(out, r.scaleY);
            writeFloat(out, r.width);
            writeFloat(out, r.height);
            writeInt(out, Color.rgba8888(r.color));
        } else if (att instanceof PointAttachment) {
            PointAttachment p = (PointAttachment)att;
            out.write(AttachmentType.point.ordinal());
            writeFloat(out, p.rotation);
            writeFloat(out, p.x);
            writeFloat(out, p.y);
            if (nonessential) writeInt(out, Color.rgba8888(p.color));
        } else if (att instanceof MeshAttachment) {
            MeshAttachment m = (MeshAttachment)att;
            boolean linked = m.parentMesh != null;
            out.write((linked ? AttachmentType.linkedmesh : AttachmentType.mesh).ordinal());
            writeVarInt(out, m.path.equals(att.getName()) ? 0 : pool.intern(m.path), true);
            writeInt(out, Color.rgba8888(m.color));
            if (!linked) {
                writeVarInt(out, m.regionUVs.length / 2, true);
                for (float f : m.regionUVs) writeFloat(out, f);
                writeVarInt(out, m.triangles.length, true);
                for (short s : m.triangles) writeShort(out, s);
                writeVertices(out, m);
                writeVarInt(out, m.hullLength / 2, true);
                if (nonessential) {
                    writeVarInt(out, m.edges.length, true);
                    for (short s : m.edges) writeShort(out, s);
                }
            } else {
                String parentSkin = skinOfAttachment(data, m.parentMesh);
                String parentEntry = entryNameOf(data, m.parentMesh);
                writeVarInt(out, "default".equals(parentSkin) ? 0 : pool.intern(parentSkin), true);
                writeVarInt(out, pool.intern(parentEntry), true);
                out.write(m.deformAttachment == m.parentMesh ? 1 : 0);
            }
            if (nonessential) {
                writeFloat(out, m.width);
                writeFloat(out, m.height);
            }
        } else if (att instanceof BoundingBoxAttachment) {
            BoundingBoxAttachment b = (BoundingBoxAttachment)att;
            out.write(AttachmentType.boundingbox.ordinal());
            writeVarInt(out, b.worldVerticesLength >> 1, true);
            writeVertices(out, b);
            if (nonessential) writeInt(out, Color.rgba8888(b.color));
        } else if (att instanceof ClippingAttachment) {
            ClippingAttachment c = (ClippingAttachment)att;
            out.write(AttachmentType.clipping.ordinal());
            writeVarInt(out, data.slots.indexOf(c.endSlot, true), true);
            writeVarInt(out, c.worldVerticesLength >> 1, true);
            writeVertices(out, c);
            if (nonessential) writeInt(out, Color.rgba8888(c.color));
        } else if (att instanceof PathAttachment) {
            PathAttachment p = (PathAttachment)att;
            out.write(AttachmentType.path.ordinal());
            out.write(p.closed ? 1 : 0);
            out.write(p.constantSpeed ? 1 : 0);
            writeVarInt(out, p.worldVerticesLength >> 1, true);
            writeVertices(out, p);
            for (float l : p.lengths) writeFloat(out, l);
            if (nonessential) writeInt(out, Color.rgba8888(p.color));
        }
    }

    private static void writeVertices(ByteArrayOutputStream out, VertexAttachment v) throws IOException {
        boolean weighted = v.bones != null;
        out.write(weighted ? 1 : 0);
        if (!weighted) {
            for (float f : v.vertices) writeFloat(out, f);
            return;
        }
        int bi = 0, vi = 0;
        while (bi < v.bones.length) {
            int count = v.bones[bi++];
            writeVarInt(out, count, true);
            for (int k = 0; k < count; k++) {
                writeVarInt(out, v.bones[bi++], true);
                writeFloat(out, v.vertices[vi++]);
                writeFloat(out, v.vertices[vi++]);
                writeFloat(out, v.vertices[vi++]);
            }
        }
    }

    private static void writeAnimation(ByteArrayOutputStream out, SkeletonData data, Animation anim,
            com.badlogic.gdx.utils.ObjectMap<CurveTimeline, IntMap<float[]>> curves, RfbStringPool pool) throws IOException {
        Map<Integer, List<Timeline>> slotTls = new LinkedHashMap<>();
        Map<Integer, List<Timeline>> boneTls = new LinkedHashMap<>();
        List<IkConstraintTimeline> ikTls = new ArrayList<>();
        List<TransformConstraintTimeline> tcTls = new ArrayList<>();
        Map<Integer, List<Timeline>> pcTls = new LinkedHashMap<>();
        Map<Integer, Map<Integer, List<DeformTimeline>>> deformTls = new LinkedHashMap<>();
        DrawOrderTimeline doTl = null;
        EventTimeline evTl = null;

        for (Timeline tl : anim.timelines) {
            if (tl instanceof AttachmentTimeline) slotTls.computeIfAbsent(((AttachmentTimeline)tl).slotIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof ColorTimeline) slotTls.computeIfAbsent(((ColorTimeline)tl).slotIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof TwoColorTimeline) slotTls.computeIfAbsent(((TwoColorTimeline)tl).slotIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof RotateTimeline) boneTls.computeIfAbsent(((RotateTimeline)tl).boneIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof TranslateTimeline) boneTls.computeIfAbsent(((TranslateTimeline)tl).boneIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof IkConstraintTimeline) ikTls.add((IkConstraintTimeline)tl);
            else if (tl instanceof TransformConstraintTimeline) tcTls.add((TransformConstraintTimeline)tl);
            else if (tl instanceof PathConstraintPositionTimeline) pcTls.computeIfAbsent(((PathConstraintPositionTimeline)tl).pathConstraintIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof PathConstraintMixTimeline) pcTls.computeIfAbsent(((PathConstraintMixTimeline)tl).pathConstraintIndex, k -> new ArrayList<>()).add(tl);
            else if (tl instanceof DeformTimeline) {
                DeformTimeline dt = (DeformTimeline)tl;
                int skinIdx = data.skins.indexOf(data.findSkin(skinOfAttachment(data, dt.vertexAttachment)), true);
                deformTls.computeIfAbsent(skinIdx, k -> new LinkedHashMap<>())
                        .computeIfAbsent(dt.slotIndex, k -> new ArrayList<>()).add(dt);
            } else if (tl instanceof DrawOrderTimeline) doTl = (DrawOrderTimeline)tl;
            else if (tl instanceof EventTimeline) evTl = (EventTimeline)tl;
        }

        // 1. Slots
        writeVarInt(out, slotTls.size(), true);
        for (Map.Entry<Integer, List<Timeline>> e : slotTls.entrySet()) {
            writeVarInt(out, e.getKey(), true);
            writeVarInt(out, e.getValue().size(), true);
            for (Timeline tl : e.getValue()) {
                if (tl instanceof AttachmentTimeline) {
                    AttachmentTimeline at = (AttachmentTimeline)tl;
                    out.write(0);
                    writeVarInt(out, at.frames.length, true);
                    for (int k = 0; k < at.frames.length; k++) {
                        writeFloat(out, at.frames[k]);
                        writeVarInt(out, pool.intern(at.stringArray[k]), true);
                    }
                } else if (tl instanceof ColorTimeline) {
                    ColorTimeline ct = (ColorTimeline)tl;
                    out.write(1);
                    writeVarInt(out, ct.getFrameCount(), true);
                    for (int k = 0; k < ct.getFrameCount(); k++) {
                        int i = k * 5;
                        writeFloat(out, ct.frames[i]);
                        writeInt(out, Color.rgba8888(ct.frames[i + 1], ct.frames[i + 2], ct.frames[i + 3], ct.frames[i + 4]));
                        if (k < ct.getFrameCount() - 1) writeCurve(out, ct, k, curves);
                    }
                } else {
                    TwoColorTimeline tt = (TwoColorTimeline)tl;
                    out.write(2);
                    writeVarInt(out, tt.getFrameCount(), true);
                    for (int k = 0; k < tt.getFrameCount(); k++) {
                        int i = k * 8;
                        writeFloat(out, tt.frames[i]);
                        writeInt(out, Color.rgba8888(tt.frames[i + 1], tt.frames[i + 2], tt.frames[i + 3], tt.frames[i + 4]));
                        writeInt(out, Color.rgb888(tt.frames[i + 5], tt.frames[i + 6], tt.frames[i + 7]));
                        if (k < tt.getFrameCount() - 1) writeCurve(out, tt, k, curves);
                    }
                }
            }
        }

        // 2. Bones
        writeVarInt(out, boneTls.size(), true);
        for (Map.Entry<Integer, List<Timeline>> e : boneTls.entrySet()) {
            writeVarInt(out, e.getKey(), true);
            writeVarInt(out, e.getValue().size(), true);
            for (Timeline tl : e.getValue()) {
                if (tl instanceof RotateTimeline) {
                    RotateTimeline rt = (RotateTimeline)tl;
                    out.write(0);
                    writeVarInt(out, rt.getFrameCount(), true);
                    for (int k = 0; k < rt.getFrameCount(); k++) {
                        writeFloat(out, rt.frames[k * 2]);
                        writeFloat(out, rt.frames[k * 2 + 1]);
                        if (k < rt.getFrameCount() - 1) writeCurve(out, rt, k, curves);
                    }
                } else {
                    TranslateTimeline tt = (TranslateTimeline)tl;
                    out.write(tt instanceof ScaleTimeline ? 2 : tt instanceof ShearTimeline ? 3 : 1);
                    writeVarInt(out, tt.getFrameCount(), true);
                    for (int k = 0; k < tt.getFrameCount(); k++) {
                        int i = k * 3;
                        writeFloat(out, tt.frames[i]);
                        writeFloat(out, tt.frames[i + 1]);
                        writeFloat(out, tt.frames[i + 2]);
                        if (k < tt.getFrameCount() - 1) writeCurve(out, tt, k, curves);
                    }
                }
            }
        }

        // 3. IK
        writeVarInt(out, ikTls.size(), true);
        for (IkConstraintTimeline tl : ikTls) {
            writeVarInt(out, tl.ikConstraintIndex, true);
            writeVarInt(out, tl.getFrameCount(), true);
            for (int k = 0; k < tl.getFrameCount(); k++) {
                int i = k * 6;
                writeFloat(out, tl.frames[i]);
                writeFloat(out, tl.frames[i + 1]);
                writeFloat(out, tl.frames[i + 2]);
                out.write((int)tl.frames[i + 3]);
                out.write(tl.frames[i + 4] != 0 ? 1 : 0);
                out.write(tl.frames[i + 5] != 0 ? 1 : 0);
                if (k < tl.getFrameCount() - 1) writeCurve(out, tl, k, curves);
            }
        }

        // 4. Transform
        writeVarInt(out, tcTls.size(), true);
        for (TransformConstraintTimeline tl : tcTls) {
            writeVarInt(out, tl.transformConstraintIndex, true);
            writeVarInt(out, tl.getFrameCount(), true);
            for (int k = 0; k < tl.getFrameCount(); k++) {
                int i = k * 5;
                writeFloat(out, tl.frames[i]);
                writeFloat(out, tl.frames[i + 1]);
                writeFloat(out, tl.frames[i + 2]);
                writeFloat(out, tl.frames[i + 3]);
                writeFloat(out, tl.frames[i + 4]);
                if (k < tl.getFrameCount() - 1) writeCurve(out, tl, k, curves);
            }
        }

        // 5. Path
        writeVarInt(out, pcTls.size(), true);
        for (Map.Entry<Integer, List<Timeline>> e : pcTls.entrySet()) {
            writeVarInt(out, e.getKey(), true);
            writeVarInt(out, e.getValue().size(), true);
            for (Timeline tl : e.getValue()) {
                if (tl instanceof PathConstraintMixTimeline) {
                    PathConstraintMixTimeline mt = (PathConstraintMixTimeline)tl;
                    out.write(2);
                    writeVarInt(out, mt.getFrameCount(), true);
                    for (int k = 0; k < mt.getFrameCount(); k++) {
                        int i = k * 3;
                        writeFloat(out, mt.frames[i]);
                        writeFloat(out, mt.frames[i + 1]);
                        writeFloat(out, mt.frames[i + 2]);
                        if (k < mt.getFrameCount() - 1) writeCurve(out, mt, k, curves);
                    }
                } else {
                    PathConstraintPositionTimeline pt = (PathConstraintPositionTimeline)tl;
                    out.write(pt instanceof PathConstraintSpacingTimeline ? 1 : 0);
                    writeVarInt(out, pt.getFrameCount(), true);
                    for (int k = 0; k < pt.getFrameCount(); k++) {
                        writeFloat(out, pt.frames[k * 2]);
                        writeFloat(out, pt.frames[k * 2 + 1]);
                        if (k < pt.getFrameCount() - 1) writeCurve(out, pt, k, curves);
                    }
                }
            }
        }

        // 6. Deform
        writeVarInt(out, deformTls.size(), true);
        for (Map.Entry<Integer, Map<Integer, List<DeformTimeline>>> skinEntry : deformTls.entrySet()) {
            writeVarInt(out, skinEntry.getKey(), true);
            writeVarInt(out, skinEntry.getValue().size(), true);
            for (Map.Entry<Integer, List<DeformTimeline>> slotEntry : skinEntry.getValue().entrySet()) {
                writeVarInt(out, slotEntry.getKey(), true);
                writeVarInt(out, slotEntry.getValue().size(), true);
                for (DeformTimeline dt : slotEntry.getValue()) {
                    writeVarInt(out, pool.intern(entryNameOf(data, dt.vertexAttachment)), true);
                    writeVarInt(out, dt.getFrameCount(), true);
                    boolean weighted = dt.vertexAttachment.bones != null;
                    float[] base = dt.vertexAttachment.vertices;
                    for (int k = 0; k < dt.getFrameCount(); k++) {
                        writeFloat(out, dt.frames[k]);
                        float[] verts = dt.frameVertices[k];
                        writeVarInt(out, verts.length, true);
                        writeVarInt(out, 0, true);
                        for (int v = 0; v < verts.length; v++) {
                            writeFloat(out, weighted ? verts[v] : verts[v] - base[v]);
                        }
                        if (k < dt.getFrameCount() - 1) writeCurve(out, dt, k, curves);
                    }
                }
            }
        }

        // 7. Draw order
        if (doTl == null) {
            writeVarInt(out, 0, true);
        } else {
            writeVarInt(out, doTl.frames.length, true);
            int totalSlots = data.slots.size;
            for (int k = 0; k < doTl.frames.length; k++) {
                writeFloat(out, doTl.frames[k]);
                int[] order = doTl.intValues[k];
                boolean unchanged = true;
                for (int i = 0; i < totalSlots; i++) if (order[i] != i) { unchanged = false; break; }
                if (unchanged) {
                    writeVarInt(out, 0, true);
                } else {
                    writeVarInt(out, totalSlots, true);
                    for (int orig = 0; orig < totalSlots; orig++) {
                        int target = -1;
                        for (int t = 0; t < totalSlots; t++) if (order[t] == orig) { target = t; break; }
                        writeVarInt(out, orig, true);
                        writeVarInt(out, target - orig, true);
                    }
                }
            }
        }

        // 8. Events
        if (evTl == null) {
            writeVarInt(out, 0, true);
        } else {
            writeVarInt(out, evTl.frames.length, true);
            for (int k = 0; k < evTl.frames.length; k++) {
                SkeletonEvent ev = evTl.skeletonEventArray[k];
                writeFloat(out, evTl.frames[k]);
                writeVarInt(out, data.events.indexOf(ev.eventData, true), true);
                writeVarInt(out, ev.intValue, false);
                writeFloat(out, ev.floatValue);
                boolean custom = !ev.text.equals(ev.eventData.stringValue);
                out.write(custom ? 1 : 0);
                if (custom) writeLegacyString(out, ev.text);
                if (ev.eventData.audioPath != null) {
                    writeFloat(out, ev.volume);
                    writeFloat(out, ev.balance);
                }
            }
        }
    }

    private static void writeCurve(ByteArrayOutputStream out, CurveTimeline tl, int frame,
            com.badlogic.gdx.utils.ObjectMap<CurveTimeline, IntMap<float[]>> curves) throws IOException {
        byte kind = (byte)tl.getCurveType(frame);
        out.write(kind);
        if (kind == 2) {
            float[] h = curves.get(tl).get(frame);
            writeFloat(out, h[0]);
            writeFloat(out, h[1]);
            writeFloat(out, h[2]);
            writeFloat(out, h[3]);
        }
    }

    private static String skinOfAttachment(SkeletonData data, Attachment att) {
        for (Skin skin : data.skins) {
            Array<SkinEntry> keys = skin.attachmentMap.orderedKeys();
            for (int i = 0; i < keys.size; i++) {
                if (keys.get(i).attachment == att) return skin.name;
            }
        }
        return null;
    }

    private static String entryNameOf(SkeletonData data, Attachment att) {
        for (Skin skin : data.skins) {
            Array<SkinEntry> keys = skin.attachmentMap.orderedKeys();
            for (int i = 0; i < keys.size; i++) {
                if (keys.get(i).attachment == att) return keys.get(i).name;
            }
        }
        return null;
    }

    private static void writeVarInt(ByteArrayOutputStream out, int value, boolean optimizePositive) {
        if (!optimizePositive) value = (value << 1) ^ (value >> 31);
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value & 0x7F);
    }

    private static void writeInt(ByteArrayOutputStream out, int v) {
        out.write((v >>> 24) & 0xFF);
        out.write((v >>> 16) & 0xFF);
        out.write((v >>> 8) & 0xFF);
        out.write(v & 0xFF);
    }

    private static void writeShort(ByteArrayOutputStream out, short v) {
        out.write((v >>> 8) & 0xFF);
        out.write(v & 0xFF);
    }

    private static void writeFloat(ByteArrayOutputStream out, float v) {
        writeInt(out, Float.floatToIntBits(v));
    }

    private static void writeLegacyString(ByteArrayOutputStream out, String s) {
        if (s == null) {
            out.write(0);
            return;
        }
        if (s.isEmpty()) {
            out.write(1);
            return;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(s.length() * 2);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x7F) {
                bytes.write(c);
            } else if (c <= 0x7FF) {
                bytes.write(0xC0 | ((c >> 6) & 0x1F));
                bytes.write(0x80 | (c & 0x3F));
            } else {
                bytes.write(0xE0 | ((c >> 12) & 0x0F));
                bytes.write(0x80 | ((c >> 6) & 0x3F));
                bytes.write(0x80 | (c & 0x3F));
            }
        }
        byte[] encoded = bytes.toByteArray();
        writeVarInt(out, encoded.length + 1, true);
        out.write(encoded, 0, encoded.length);
    }
}
