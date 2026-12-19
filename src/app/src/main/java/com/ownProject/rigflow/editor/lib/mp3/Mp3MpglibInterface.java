package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.ArrayList;

public final class Mp3MpglibInterface {
    protected Mp3MpglibSynth synth = new Mp3MpglibSynth();
    public Mp3XingHeader mp3XingHeader;
    Mp3MpglibCommon common = new Mp3MpglibCommon();
    Mp3Layer1Decoder layer1 = new Mp3Layer1Decoder(this.common, this.synth);
    Mp3MpglibLayer2 layer2 = new Mp3MpglibLayer2(this.common);
    Mp3Layer3Decoder mp3Layer3Decoder = new Mp3Layer3Decoder(this.common);

    public Mp3MpglibState initDecoder() {
        Mp3MpglibState mp = new Mp3MpglibState();
        mp.frameSize = 0;
        mp.numFrames = 0;
        mp.encDelay = -1;
        mp.encPadding = -1;
        mp.vbrHeader = false;
        mp.headerParsed = false;
        mp.sideParsed = false;
        mp.dataParsed = false;
        mp.freeFormat = false;
        mp.oldFreeFormat = false;
        mp.ssize = 0;
        mp.dsize = 0;
        mp.fsizeOld = -1;
        mp.bsize = 0;
        mp.chunks = new ArrayList<>();
        mp.frame.singleChannel = -1;
        mp.bsnum = 0;
        mp.wordPointer = mp.bsspace[mp.bsnum];
        mp.wordPointerPos = 512;
        mp.bitIndex = 0;
        mp.synthBo = 1;
        mp.syncBitstream = true;
        this.mp3Layer3Decoder.initLayer3(32);
        this.layer2.initLayer2();
        return mp;
    }

    private void removeChunk(Mp3MpglibState mp) {
        mp.chunks.remove(0);
    }

     int readByte(Mp3MpglibState mp) {
        int pos = mp.chunks.get(0).pos;
        while (pos >= mp.chunks.get(0).size) {
            this.removeChunk(mp);
            if (null == mp.chunks.get(0)) {
                throw new RuntimeException("hip: Fatal error! tried to read past mp buffer");
            }
            pos = mp.chunks.get(0).pos;
        }
        pos = mp.chunks.get(0).data[pos] & 0xFF;
        --mp.bsize;
        ++mp.chunks.get(0).pos;
        return pos;
    }

     void copyBytes(Mp3MpglibState mp, int size, byte[] dest, int destPos) {
        int copied = 0;
        while (copied < size && mp.chunks.get(0) != null) {
            int chunkLength = mp.chunks.get(0).size - mp.chunks.get(0).pos;
            if (size - copied <= chunkLength) {
                chunkLength = size - copied;
            }
            EditorGlobals.arrayCopy(mp.chunks.get(0).data, mp.chunks.get(0).pos, dest, destPos + copied, chunkLength);
            copied += chunkLength;
            mp.chunks.get(0).pos += chunkLength;
            mp.bsize -= chunkLength;
            if (mp.chunks.get(0).pos != mp.chunks.get(0).size) continue;
            this.removeChunk(mp);
        }
    }

     int syncBuffer(Mp3MpglibState mp, boolean freeMatch) {
        int[] buf = new int[]{0, 0, 0, 0};
        int chunkIndex = 0;
        if (mp.chunks.size() == 0) {
            return -1;
        }
        Mp3InputChunk chunk = mp.chunks.get(chunkIndex);
        int pos = chunk.pos;
        for (int j = 0; j < mp.bsize; ++j) {
            buf[0] = buf[1];
            buf[1] = buf[2];
            buf[2] = buf[3];
            while (pos >= chunk.size) {
                chunk = mp.chunks.get(++chunkIndex);
                pos = chunk.pos;
            }
            buf[3] = chunk.data[pos] & 0xFF;
            ++pos;
            if (j < 3) continue;
            Mp3FrameParams frame = mp.frame;
            long head = buf[0];
            head <<= 8;
            head |= (long)buf[1];
            head <<= 8;
            head |= (long)buf[2];
            head <<= 8;
            int lsf = frame.layer;
            long headCopy = head |= (long)buf[3];
            int match = (int)(4L - (headCopy >> 17 & 3L));
            // head_check(): the result replaces match (the layer number) whatever branch decides it.
            match = (headCopy & 0xFFE00000L) != 0xFFE00000L ? 0 : (match == 4 ? 0 : (lsf > 0 && match != lsf ? 0 : ((headCopy >> 12 & 0xFL) == 15L ? 0 : ((headCopy >> 10 & 3L) == 3L ? 0 : ((headCopy & 3L) == 2L ? 0 : 1)))));
            if (match != 0 && freeMatch) {
                boolean mpeg25;
                if ((head & 0x100000L) != 0L) {
                    lsf = (head & 0x80000L) != 0L ? 0 : 1;
                    mpeg25 = false;
                } else {
                    lsf = 1;
                    mpeg25 = true;
                }
                match = (int)(head >> 6 & 3L);
                match = match == 3 ? 1 : 2;
                int samplingFrequency = mpeg25 ? (int)(6L + (head >> 10 & 3L)) : (int)((head >> 10 & 3L) + (lsf * 3));
                match = match == frame.channels && lsf == frame.lsf && mpeg25 == frame.isMpeg25 && samplingFrequency == frame.samplingFrequency ? 1 : 0;
            }
            if (match == 0) continue;
            return j - 3;
        }
        return -1;
    }
}

