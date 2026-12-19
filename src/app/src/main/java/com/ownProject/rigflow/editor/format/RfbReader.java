package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.utils.SerializationException;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Chunk-dispatched reader for RigFlow Binary Skeleton Format (.rfb) v2.0.
 *
 * Features:
 * - Validates "RFRB" magic, major version compatibility, and whole-payload CRC32 checksum.
 * - Decompresses DEFLATE-compressed chunks transparently.
 * - Forward-compatible: skips unknown FourCC chunk tags safely.
 * - Delegates skeleton section decoding to {@link BinarySkeletonDecoder}, sharing it with {@link SkeletonBinaryReader}.
 */
public final class RfbReader {
    private final SkeletonBinaryReader owner;
    private final AttachmentLoader attachmentLoader;
    private final float scale;

    public RfbReader(SkeletonBinaryReader owner, AttachmentLoader attachmentLoader, float scale) {
        this.owner = owner;
        this.attachmentLoader = attachmentLoader;
        this.scale = scale;
    }

    public SkeletonData read(byte[] fileBytes, String skeletonName) {
        try {
            if (fileBytes.length < 20) {
                throw new SerializationException("RFB file too short: " + fileBytes.length + " bytes");
            }
            RfbBuffer.Reader headerReader = new RfbBuffer.Reader(fileBytes, null);
            int magic = headerReader.readInt();
            if (magic != RfbFormat.MAGIC) {
                throw new SerializationException("Invalid RFB magic: 0x" + Integer.toHexString(magic));
            }
            int major = headerReader.readUnsignedShort();
            int minor = headerReader.readUnsignedShort();
            if (major != RfbFormat.VERSION_MAJOR) {
                throw new SerializationException("Unsupported RFB format version: " + major + "." + minor);
            }
            int containerFlags = headerReader.readUnsignedShort();
            int chunkCount = headerReader.readUnsignedShort();
            int expectedCrc = headerReader.readInt();
            headerReader.readInt(); // totalUncompressed

            // Verify CRC32 over directory + stored chunk payloads
            int actualCrc = RfbFormat.crc32(fileBytes, 20, fileBytes.length - 20);
            if (actualCrc != expectedCrc) {
                throw new SerializationException("RFB CRC32 checksum mismatch (expected 0x"
                    + Integer.toHexString(expectedCrc) + ", got 0x" + Integer.toHexString(actualCrc) + ")");
            }

            if ((long)chunkCount * 16L > headerReader.remaining()) {
                throw new SerializationException("RFB chunk directory exceeds file size: " + chunkCount + " chunks");
            }

            // Parse chunk directory
            int[] tags = new int[chunkCount];
            int[] rawLens = new int[chunkCount];
            int[] storedLens = new int[chunkCount];
            int[] chunkFlags = new int[chunkCount];
            for (int i = 0; i < chunkCount; ++i) {
                tags[i] = headerReader.readInt();
                rawLens[i] = headerReader.readInt();
                storedLens[i] = headerReader.readInt();
                chunkFlags[i] = headerReader.readInt();
                if (rawLens[i] < 0 || storedLens[i] < 0) {
                    throw new SerializationException("Negative RFB chunk length at index " + i);
                }
            }

            // Slice & decompress each chunk into an ordered tag -> bytes map (unknown tags skipped cleanly!)
            Map<Integer, byte[]> chunks = new LinkedHashMap<Integer, byte[]>(chunkCount * 2);
            for (int i = 0; i < chunkCount; ++i) {
                byte[] stored = headerReader.readBytes(storedLens[i]);
                byte[] payload = (chunkFlags[i] & RfbFormat.CHUNK_FLAG_DEFLATE) != 0
                    ? RfbFormat.inflate(stored, rawLens[i])
                    : stored;
                chunks.put(tags[i], payload);
            }

            SkeletonData skeletonData = new SkeletonData();
            skeletonData.name = skeletonName;
            boolean nonessential = (containerFlags & RfbFormat.FLAG_NONESSENTIAL) != 0;

            // 1. META chunk
            byte[] metaBytes = chunks.get(RfbFormat.TAG_META);
            if (metaBytes != null) {
                nonessential = this.readMetaChunk(metaBytes, skeletonData);
            }

            // 2. STRS chunk (deduplicated string pool)
            RfbStringPool pool = new RfbStringPool();
            byte[] strsBytes = chunks.get(RfbFormat.TAG_STRS);
            if (strsBytes != null) {
                pool = RfbStringPool.readFrom(new RfbBuffer.Reader(strsBytes, null));
            }

            BinarySkeletonDecoder decoder = new BinarySkeletonDecoder(this.owner, this.attachmentLoader, this.scale);

            // 3. BONE chunk
            byte[] boneBytes = chunks.get(RfbFormat.TAG_BONE);
            if (boneBytes != null) {
                decoder.readBones(new RfbInput(new RfbBuffer.Reader(boneBytes, pool)), skeletonData, nonessential);
            }

            // 4. SLOT chunk
            byte[] slotBytes = chunks.get(RfbFormat.TAG_SLOT);
            if (slotBytes != null) {
                decoder.readSlots(new RfbInput(new RfbBuffer.Reader(slotBytes, pool)), skeletonData);
            }

            // 5. IKCN / TRCN / PTCN chunks
            byte[] ikBytes = chunks.get(RfbFormat.TAG_IKCN);
            if (ikBytes != null) {
                decoder.readIkConstraints(new RfbInput(new RfbBuffer.Reader(ikBytes, pool)), skeletonData);
            }
            byte[] tcBytes = chunks.get(RfbFormat.TAG_TRCN);
            if (tcBytes != null) {
                decoder.readTransformConstraints(new RfbInput(new RfbBuffer.Reader(tcBytes, pool)), skeletonData);
            }
            byte[] pcBytes = chunks.get(RfbFormat.TAG_PTCN);
            if (pcBytes != null) {
                decoder.readPathConstraints(new RfbInput(new RfbBuffer.Reader(pcBytes, pool)), skeletonData);
            }

            // 6. SKIN chunk + linked mesh resolution
            byte[] skinBytes = chunks.get(RfbFormat.TAG_SKIN);
            if (skinBytes != null) {
                decoder.readSkins(new RfbInput(new RfbBuffer.Reader(skinBytes, pool)), skeletonData, nonessential);
            }

            // 7. EVNT chunk
            byte[] eventBytes = chunks.get(RfbFormat.TAG_EVNT);
            if (eventBytes != null) {
                decoder.readEvents(new RfbInput(new RfbBuffer.Reader(eventBytes, pool)), skeletonData);
            }

            // 8. ANIM chunk
            byte[] animBytes = chunks.get(RfbFormat.TAG_ANIM);
            if (animBytes != null) {
                decoder.readAnimations(new RfbInput(new RfbBuffer.Reader(animBytes, pool)), skeletonData);
            }

            return skeletonData;
        } catch (IOException ex) {
            throw new SerializationException("Error reading RigFlow binary skeleton (.rfb).", ex);
        }
    }

    private boolean readMetaChunk(byte[] metaBytes, SkeletonData data) throws IOException {
        RfbBuffer.Reader in = new RfbBuffer.Reader(metaBytes, null);
        String hash = in.readRawString();
        data.hash = (hash == null || hash.isEmpty()) ? null : hash;
        String version = in.readRawString();
        data.version = (version == null || version.isEmpty()) ? null : version;
        data.x = in.readFloat();
        data.y = in.readFloat();
        data.width = in.readFloat();
        data.height = in.readFloat();
        boolean nonessential = in.readBoolean();
        if (nonessential) {
            data.fps = in.readFloat();
            String imagesPath = in.readRawString();
            data.imagesPath = (imagesPath == null || imagesPath.isEmpty()) ? null : imagesPath;
            String audioPath = in.readRawString();
            data.audioPath = (audioPath == null || audioPath.isEmpty()) ? null : audioPath;
        }
        return nonessential;
    }

    private static final class RfbInput implements BinarySkeletonInput {
        private final RfbBuffer.Reader reader;

        RfbInput(RfbBuffer.Reader reader) {
            this.reader = reader;
        }

        @Override
        public byte readByte() throws IOException {
            return this.reader.readByte();
        }

        @Override
        public boolean readBoolean() throws IOException {
            return this.reader.readBoolean();
        }

        @Override
        public short readShort() throws IOException {
            return this.reader.readShort();
        }

        @Override
        public int readInt() throws IOException {
            return this.reader.readInt();
        }

        @Override
        public float readFloat() throws IOException {
            return this.reader.readFloat();
        }

        @Override
        public int readVarInt(boolean optimizePositive) throws IOException {
            return this.reader.readVarInt(optimizePositive);
        }

        @Override
        public String readStringRef() throws IOException {
            return this.reader.readStringRef();
        }

        @Override
        public String readString() throws IOException {
            return this.reader.readStringRef();
        }

        @Override
        public int remainingBytes() {
            return this.reader.remaining();
        }
    }
}
