package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.SerializationException;
import com.ownProject.rigflow.editor.project.io.LegacySkelInput;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.AtlasAttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class SkeletonBinaryReader {
    private final AttachmentLoader attachmentLoader;
    public float scale = 1.0f;

    public SkeletonBinaryReader(TextureAtlas textureAtlas) {
        this.attachmentLoader = new AtlasAttachmentLoader(textureAtlas);
    }

    public SkeletonBinaryReader(AttachmentLoader attachmentLoader) {
        if (attachmentLoader == null) {
            throw new IllegalArgumentException("attachmentLoader cannot be null.");
        }
        this.attachmentLoader = attachmentLoader;
    }

    public final SkeletonData readSkeletonData(FileHandle fileHandle) {
        if (fileHandle == null) {
            throw new IllegalArgumentException("file cannot be null.");
        }
        // Auto-detect RigFlow Binary (.rfb v2.0 "RFRB") vs the external binary skeleton format (.skel, import only)
        byte[] rawBytes = readAllBytes(fileHandle);
        if (RfbFormat.isRfbMagic(rawBytes)) {
            return new RfbReader(this, this.attachmentLoader, this.scale).read(rawBytes, fileHandle.nameWithoutExtension());
        }
        SkeletonData skeletonData = new SkeletonData();
        skeletonData.name = fileHandle.nameWithoutExtension();
        ByteArrayInputStream byteStream = new ByteArrayInputStream(rawBytes);
        LegacySkelInput legacySkelInput = new LegacySkelInput(byteStream);
        try {
            String hash = legacySkelInput.readString();
            skeletonData.hash = (hash == null || hash.isEmpty()) ? null : hash;
            String version = legacySkelInput.readString();
            skeletonData.version = (version == null || version.isEmpty()) ? null : version;
            skeletonData.x = legacySkelInput.readFloat();
            skeletonData.y = legacySkelInput.readFloat();
            skeletonData.width = legacySkelInput.readFloat();
            skeletonData.height = legacySkelInput.readFloat();
            boolean nonessential = legacySkelInput.readBoolean();
            if (nonessential) {
                skeletonData.fps = legacySkelInput.readFloat();
                String imagesPath = legacySkelInput.readString();
                skeletonData.imagesPath = (imagesPath == null || imagesPath.isEmpty()) ? null : imagesPath;
                String audioPath = legacySkelInput.readString();
                skeletonData.audioPath = (audioPath == null || audioPath.isEmpty()) ? null : audioPath;
            }
            int stringCount = legacySkelInput.readVarInt(true);
            if (stringCount < 0 || stringCount > byteStream.available()) {
                throw new IOException("Invalid legacy string table count: " + stringCount);
            }
            legacySkelInput.strings = new Array<>(stringCount);
            Object[] entries = legacySkelInput.strings.setSize(stringCount);
            for (int i = 0; i < stringCount; ++i) {
                entries[i] = legacySkelInput.readString();
            }

            BinarySkeletonDecoder decoder = new BinarySkeletonDecoder(this, this.attachmentLoader, this.scale);
            LegacyInput input = new LegacyInput(legacySkelInput, byteStream);
            decoder.readBones(input, skeletonData, nonessential);
            decoder.readSlots(input, skeletonData);
            decoder.readIkConstraints(input, skeletonData);
            decoder.readTransformConstraints(input, skeletonData);
            decoder.readPathConstraints(input, skeletonData);
            decoder.readSkins(input, skeletonData, nonessential);
            decoder.readEvents(input, skeletonData);
            decoder.readAnimations(input, skeletonData);
        } catch (IOException e) {
            throw new SerializationException("Error reading skeleton file.", e);
        }
        return skeletonData;
    }

    public void setCurve(CurveTimeline curveTimeline, int frameIndex, float cx1, float cy1, float cx2, float cy2) {
        curveTimeline.setCurve(frameIndex, cx1, cy1, cx2, cy2);
    }

    private static byte[] readAllBytes(FileHandle fileHandle) {
        InputStream in = fileHandle.read();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
            byte[] buf = new byte[4096];
            int bytesRead;
            while ((bytesRead = in.read(buf)) != -1) {
                out.write(buf, 0, bytesRead);
            }
            return out.toByteArray();
        } catch (IOException ex) {
            throw new SerializationException("Error reading skeleton file: " + fileHandle, ex);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // the bytes were read or the read already failed; a failed close changes neither
            }
        }
    }

    private static final class LegacyInput implements BinarySkeletonInput {
        private final LegacySkelInput input;
        private final ByteArrayInputStream byteStream;

        LegacyInput(LegacySkelInput input, ByteArrayInputStream byteStream) {
            this.input = input;
            this.byteStream = byteStream;
        }

        @Override
        public byte readByte() throws IOException {
            return this.input.readByte();
        }

        @Override
        public boolean readBoolean() throws IOException {
            return this.input.readBoolean();
        }

        @Override
        public short readShort() throws IOException {
            return this.input.readShort();
        }

        @Override
        public int readInt() throws IOException {
            return this.input.readInt();
        }

        @Override
        public float readFloat() throws IOException {
            return this.input.readFloat();
        }

        @Override
        public int readVarInt(boolean optimizePositive) throws IOException {
            return this.input.readVarInt(optimizePositive);
        }

        @Override
        public String readStringRef() throws IOException {
            return this.input.readStringRef();
        }

        @Override
        public String readString() throws IOException {
            return this.input.readString();
        }

        @Override
        public int remainingBytes() {
            return this.byteStream.available();
        }
    }
}
