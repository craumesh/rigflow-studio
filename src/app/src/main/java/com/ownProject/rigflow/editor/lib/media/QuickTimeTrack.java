package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;

public abstract class QuickTimeTrack {
    private MediaType mediaType;
    protected MediaFormat mediaFormat;
    protected long mediaTimeScale = 600L;
    protected String mediaCompressionType;
    protected String mediaCompressorName;
    private ArrayList<QuickTimeChunk> chunks = new ArrayList<>();
    private ArrayList<TimeToSampleGroup> timeToSamples = new ArrayList<>();
    private ArrayList<SampleSizeGroup> sampleSizes = new ArrayList<>();
    private ArrayList<Long> syncSamples = null;
    protected long sampleCount = 0L;
    private long mediaDuration = 0L;
    private EditListEntry[] editList;
    protected int syncInterval;
    protected MediaCodec mediaCodec;
    protected MediaBuffer outputBuffer;
    protected Rational inputTime;
    protected Rational writeTime;
    private double[] matrix = new double[]{1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0};
    private QuickTimeStreamBase stream;

    public QuickTimeTrack(QuickTimeStreamBase movieStream, MediaType trackMediaType) {
        this.stream = movieStream;
        this.mediaType = trackMediaType;
    }

    public final void addChunk(QuickTimeChunk chunk, boolean isSync) {
        this.mediaDuration += chunk.firstSample.duration * chunk.sampleCount;
        this.sampleCount += chunk.sampleCount;
        if (isSync) {
            if (this.syncSamples != null) {
                for (long j = this.sampleCount - chunk.sampleCount; j < this.sampleCount; ++j) {
                    this.syncSamples.add(j);
                }
            }
        } else if (this.syncSamples == null) {
            this.syncSamples = new ArrayList<>();
            for (long j = 1L; j < this.sampleCount; ++j) {
                this.syncSamples.add(j);
            }
        }
        if (this.timeToSamples.isEmpty() || !this.timeToSamples.get(this.timeToSamples.size() - 1).maybeAddChunk(chunk)) {
            this.timeToSamples.add(new TimeToSampleGroup(chunk));
        }
        if (this.sampleSizes.isEmpty() || !this.sampleSizes.get(this.sampleSizes.size() - 1).maybeAddChunk(chunk)) {
            this.sampleSizes.add(new SampleSizeGroup(chunk));
        }
        if (this.chunks.isEmpty() || !this.chunks.get(this.chunks.size() - 1).maybeAddChunk(chunk)) {
            this.chunks.add(chunk);
        }
    }

    public final long getTrackDuration(long movieTimeScale) {
        if (this.editList == null || this.editList.length == 0) {
            return this.mediaDuration * movieTimeScale / this.mediaTimeScale;
        }
        long duration = 0L;
        for (int j = 0; j < this.editList.length; ++j) {
            duration += (long)this.editList[j].trackDuration;
        }
        return duration;
    }

    protected final void writeTrackAtoms(int trackIndex, QuickTimeSubCompositeAtom moovAtom, Date modificationTime) throws IOException {
        QuickTimeSubCompositeAtom trakAtom = new QuickTimeSubCompositeAtom(this.stream, "trak");
        moovAtom.add(trakAtom);
        QuickTimeDataAtom tkhdAtom = new QuickTimeDataAtom(this.stream, "tkhd");
        trakAtom.add(tkhdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream tkhdOut = tkhdAtom.getOutputStream();
        tkhdOut.write(0);
        tkhdOut.write(0);
        tkhdOut.write(0);
        tkhdOut.write(15);
        tkhdOut.writeMacTimestamp(this.stream.creationTime);
        tkhdOut.writeMacTimestamp(modificationTime);
        tkhdOut.writeInt(trackIndex + 1);
        tkhdOut.writeInt(0);
        tkhdOut.writeUInt(this.getTrackDuration(this.stream.movieTimeScale));
        tkhdOut.writeLong(0L);
        tkhdOut.writeShort(0);
        tkhdOut.writeShort(0);
        tkhdOut.writeFixed8D8(this.mediaType == MediaType.AUDIO ? 1.0f : 0.0f);
        tkhdOut.writeShort(0);
        tkhdOut.writeFixed16D16(this.matrix[0]);
        tkhdOut.writeFixed16D16(this.matrix[1]);
        tkhdOut.writeFixed2D30(this.matrix[2]);
        tkhdOut.writeFixed16D16(this.matrix[3]);
        tkhdOut.writeFixed16D16(this.matrix[4]);
        tkhdOut.writeFixed2D30(this.matrix[5]);
        tkhdOut.writeFixed16D16(this.matrix[6]);
        tkhdOut.writeFixed16D16(this.matrix[7]);
        tkhdOut.writeFixed2D30(this.matrix[8]);
        tkhdOut.writeFixed16D16(this.mediaType == MediaType.VIDEO ? (double)((QuickTimeOutputStreamWrite)this).videoWidth : 0.0);
        tkhdOut.writeFixed16D16(this.mediaType == MediaType.VIDEO ? (double)((QuickTimeOutputStreamWrite)this).videoHeight : 0.0);
        QuickTimeSubCompositeAtom edtsAtom = new QuickTimeSubCompositeAtom(this.stream, "edts");
        trakAtom.add(edtsAtom);
        QuickTimeDataAtom elstAtom = new QuickTimeDataAtom(this.stream, "elst");
        edtsAtom.add(elstAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream elstOut = elstAtom.getOutputStream();
        elstOut.write(0);
        elstOut.write(0);
        elstOut.write(0);
        elstOut.write(0);
        EditListEntry[] edits = this.editList;
        if (this.editList == null || edits.length == 0) {
            elstOut.writeUInt(1L);
            elstOut.writeUInt(this.getTrackDuration(this.stream.movieTimeScale));
            elstOut.writeUInt(0L);
            elstOut.writeFixed16D16(1.0);
        } else {
            elstOut.writeUInt(edits.length);
            for (int j = 0; j < edits.length; ++j) {
                elstOut.writeUInt(edits[j].trackDuration);
                elstOut.writeUInt(edits[j].mediaTime);
                elstOut.writeUInt(edits[j].mediaRate);
            }
        }
        QuickTimeSubCompositeAtom mdiaAtom = new QuickTimeSubCompositeAtom(this.stream, "mdia");
        trakAtom.add(mdiaAtom);
        QuickTimeDataAtom mdhdAtom = new QuickTimeDataAtom(this.stream, "mdhd");
        mdiaAtom.add(mdhdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream mdhdOut = mdhdAtom.getOutputStream();
        mdhdOut.write(0);
        mdhdOut.write(0);
        mdhdOut.write(0);
        mdhdOut.write(0);
        mdhdOut.writeMacTimestamp(this.stream.creationTime);
        mdhdOut.writeMacTimestamp(modificationTime);
        mdhdOut.writeUInt(this.mediaTimeScale);
        mdhdOut.writeUInt(this.mediaDuration);
        mdhdOut.writeShort(0);
        mdhdOut.writeShort(0);
        QuickTimeDataAtom mediaHandlerAtom = new QuickTimeDataAtom(this.stream, "hdlr");
        mdiaAtom.add(mediaHandlerAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream mediaHandlerOut = mediaHandlerAtom.getOutputStream();
        mediaHandlerOut.write(0);
        mediaHandlerOut.write(0);
        mediaHandlerOut.write(0);
        mediaHandlerOut.write(0);
        mediaHandlerOut.writeType("mhlr");
        mediaHandlerOut.writeType(this.mediaType == MediaType.VIDEO ? "vide" : "soun");
        if (this.mediaType == MediaType.AUDIO) {
            mediaHandlerOut.writeType("appl");
        } else {
            mediaHandlerOut.writeUInt(0L);
        }
        mediaHandlerOut.writeUInt(this.mediaType == MediaType.AUDIO ? 0x10000000L : 0L);
        mediaHandlerOut.writeUInt(this.mediaType == MediaType.AUDIO ? 65941L : 0L);
        mediaHandlerOut.writePString(this.mediaType == MediaType.AUDIO ? "Apple Sound Media Handler" : "");
        QuickTimeSubCompositeAtom minfAtom = new QuickTimeSubCompositeAtom(this.stream, "minf");
        mdiaAtom.add(minfAtom);
        this.writeMediaInformationHeaderAtom(minfAtom);
        QuickTimeDataAtom dataHandlerAtom = new QuickTimeDataAtom(this.stream, "hdlr");
        minfAtom.add(dataHandlerAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream dataHandlerOut = dataHandlerAtom.getOutputStream();
        dataHandlerOut.write(0);
        dataHandlerOut.write(0);
        dataHandlerOut.write(0);
        dataHandlerOut.write(0);
        dataHandlerOut.writeType("dhlr");
        dataHandlerOut.writeType("alis");
        if (this.mediaType == MediaType.AUDIO) {
            dataHandlerOut.writeType("appl");
        } else {
            dataHandlerOut.writeUInt(0L);
        }
        dataHandlerOut.writeUInt(this.mediaType == MediaType.AUDIO ? 0x10000001L : 0L);
        dataHandlerOut.writeInt(this.mediaType == MediaType.AUDIO ? 65967 : 0);
        dataHandlerOut.writePString("Apple Alias Data Handler");
        QuickTimeSubCompositeAtom dinfAtom = new QuickTimeSubCompositeAtom(this.stream, "dinf");
        minfAtom.add(dinfAtom);
        QuickTimeDataAtom drefAtom = new QuickTimeDataAtom(this.stream, "dref");
        dinfAtom.add(drefAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream drefOut = drefAtom.getOutputStream();
        drefOut.write(0);
        drefOut.write(0);
        drefOut.write(0);
        drefOut.write(0);
        drefOut.writeInt(1);
        drefOut.writeInt(12);
        drefOut.writeType("alis");
        drefOut.write(0);
        drefOut.write(0);
        drefOut.write(0);
        drefOut.write(1);
        QuickTimeSubCompositeAtom stblAtom = new QuickTimeSubCompositeAtom(this.stream, "stbl");
        minfAtom.add(stblAtom);
        this.writeSampleDescriptionAtom(stblAtom);
        QuickTimeDataAtom sttsAtom = new QuickTimeDataAtom(this.stream, "stts");
        stblAtom.add(sttsAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream sttsOut = sttsAtom.getOutputStream();
        sttsOut.write(0);
        sttsOut.write(0);
        sttsOut.write(0);
        sttsOut.write(0);
        sttsOut.writeUInt(this.timeToSamples.size());
        for (TimeToSampleGroup timeToSample : this.timeToSamples) {
            sttsOut.writeUInt(timeToSample.getSampleCount());
            sttsOut.writeUInt(timeToSample.getSampleDuration());
        }
        QuickTimeDataAtom stscAtom = new QuickTimeDataAtom(this.stream, "stsc");
        stblAtom.add(stscAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream stscOut = stscAtom.getOutputStream();
        stscOut.write(0);
        stscOut.write(0);
        stscOut.write(0);
        stscOut.write(0);
        int stscEntryCount = 0;
        long prevSamplesPerChunk = -1L;
        long prevDescriptionId = -1L;
        for (QuickTimeChunk countedChunk : this.chunks) {
            if (countedChunk.sampleCount == prevSamplesPerChunk && countedChunk.sampleDescriptionId == prevDescriptionId) continue;
            prevSamplesPerChunk = countedChunk.sampleCount;
            prevDescriptionId = countedChunk.sampleDescriptionId;
            ++stscEntryCount;
        }
        stscOut.writeInt(stscEntryCount);
        int chunkNumber = 1;
        prevSamplesPerChunk = -1L;
        prevDescriptionId = -1L;
        for (QuickTimeChunk stscChunk : this.chunks) {
            if (stscChunk.sampleCount != prevSamplesPerChunk || stscChunk.sampleDescriptionId != prevDescriptionId) {
                prevSamplesPerChunk = stscChunk.sampleCount;
                prevDescriptionId = stscChunk.sampleDescriptionId;
                stscOut.writeUInt(chunkNumber);
                stscOut.writeUInt(stscChunk.sampleCount);
                stscOut.writeInt(stscChunk.sampleDescriptionId);
            }
            ++chunkNumber;
        }
        if (this.syncSamples != null) {
            QuickTimeDataAtom stssAtom = new QuickTimeDataAtom(this.stream, "stss");
            stblAtom.add(stssAtom);
            QuickTimeCompositeAtomWriteFilterOutputStream stssOut = stssAtom.getOutputStream();
            stssOut.write(0);
            stssOut.write(0);
            stssOut.write(0);
            stssOut.write(0);
            stssOut.writeUInt(this.syncSamples.size());
            for (long syncSample : this.syncSamples) {
                stssOut.writeUInt(syncSample);
            }
        }
        QuickTimeDataAtom stszAtom = new QuickTimeDataAtom(this.stream, "stsz");
        stblAtom.add(stszAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream stszOut = stszAtom.getOutputStream();
        stszOut.write(0);
        stszOut.write(0);
        stszOut.write(0);
        stszOut.write(0);
        int sampleUnitSize = 1;
        if (this.mediaType == MediaType.AUDIO) {
            QuickTimeAudioTrack audioTrack = (QuickTimeAudioTrack)this;
            if (audioTrack.soundCompressionId != -2) {
                sampleUnitSize = audioTrack.soundSampleSize / 8 * audioTrack.soundNumberOfChannels;
            }
        }
        if (this.sampleSizes.size() == 1) {
            stszOut.writeUInt(this.sampleSizes.get(0).getSampleLength() / sampleUnitSize);
            stszOut.writeUInt(this.sampleSizes.get(0).getSampleCount());
        } else {
            stszOut.writeUInt(0L);
            long totalSampleCount = 0L;
            for (SampleSizeGroup sizeGroup : this.sampleSizes) {
                totalSampleCount += sizeGroup.sampleCount;
            }
            stszOut.writeUInt(totalSampleCount);
            for (SampleSizeGroup lengthGroup : this.sampleSizes) {
                long sampleLength = lengthGroup.getSampleLength() / sampleUnitSize;
                int sampleIndex = 0;
                while (sampleIndex < lengthGroup.sampleCount) {
                    stszOut.writeUInt(sampleLength);
                    ++sampleIndex;
                }
            }
        }
        if (this.chunks.isEmpty() || this.chunks.get(this.chunks.size() - 1).getChunkOffset() <= 0xFFFFFFFFL) {
            QuickTimeDataAtom stcoAtom = new QuickTimeDataAtom(this.stream, "stco");
            stblAtom.add(stcoAtom);
            QuickTimeCompositeAtomWriteFilterOutputStream stcoOut = stcoAtom.getOutputStream();
            stcoOut.write(0);
            stcoOut.write(0);
            stcoOut.write(0);
            stcoOut.write(0);
            stcoOut.writeUInt(this.chunks.size());
            for (QuickTimeChunk stcoChunk : this.chunks) {
                stcoOut.writeUInt(stcoChunk.getChunkOffset() + this.stream.mdatOffset);
            }
        } else {
            QuickTimeDataAtom co64Atom = new QuickTimeDataAtom(this.stream, "co64");
            stblAtom.add(co64Atom);
            QuickTimeCompositeAtomWriteFilterOutputStream co64Out = co64Atom.getOutputStream();
            co64Out.write(0);
            co64Out.write(0);
            co64Out.write(0);
            co64Out.write(0);
            co64Out.writeUInt(this.chunks.size());
            for (QuickTimeChunk co64Chunk : this.chunks) {
                co64Out.writeLong(co64Chunk.getChunkOffset());
            }
        }
    }

    protected abstract void writeMediaInformationHeaderAtom(QuickTimeSubCompositeAtom minfAtom) throws IOException;

    protected abstract void writeSampleDescriptionAtom(QuickTimeSubCompositeAtom stblAtom) throws IOException;

    public static final class EditListEntry {
        public int trackDuration;
        public int mediaTime;
        public int mediaRate;
    }
}
