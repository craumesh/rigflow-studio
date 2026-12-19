package com.ownProject.rigflow.editor.backend;

import com.ownProject.rigflow.editor.lib.vorbis.AudioByteUtils;
import java.nio.charset.StandardCharsets;

public final class VorbisComment {
    public byte[][] userComments;
    private int[] commentLengths;
    public int comments;
    public byte[] vendor;

    public int unpack(AudioByteUtils bitReader) {
        int vendorLength = bitReader.readBits(32);
        if (vendorLength < 0) {
            this.clear();
            return -1;
        }
        this.vendor = new byte[vendorLength + 1];
        bitReader.readBytes(this.vendor, vendorLength);
        this.comments = bitReader.readBits(32);
        if (this.comments < 0) {
            this.clear();
            return -1;
        }
        this.userComments = new byte[this.comments + 1][];
        this.commentLengths = new int[this.comments + 1];
        vendorLength = 0;
        while (vendorLength < this.comments) {
            int commentLength = bitReader.readBits(32);
            if (commentLength < 0) {
                this.clear();
                return -1;
            }
            this.commentLengths[vendorLength] = commentLength;
            this.userComments[vendorLength] = new byte[commentLength + 1];
            bitReader.readBytes(this.userComments[vendorLength], commentLength);
            ++vendorLength;
        }
        if (bitReader.readBits(1) != 1) {
            this.clear();
            return -1;
        }
        return 0;
    }

    private void clear() {
        int index = 0;
        while (index < this.comments) {
            this.userComments[index] = null;
            ++index;
        }
        this.userComments = null;
        this.vendor = null;
    }

    public String toString() {
        String text = "Vendor: " + new String(this.vendor, 0, this.vendor.length - 1, StandardCharsets.UTF_8);
        int index = 0;
        while (index < this.comments) {
            text = text + "\nComment: " + new String(this.userComments[index], 0, this.userComments[index].length - 1, StandardCharsets.UTF_8);
            ++index;
        }
        text += "\n";
        return text;
    }
}

