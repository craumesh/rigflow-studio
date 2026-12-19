package com.ownProject.rigflow.editor.lib.media;

public final class RiffChunk {
    int id;
    private int type;
    long size;
    byte[] data;

    public boolean equals(Object other) {
        if (other instanceof RiffChunk) {
            RiffChunk riffChunk = (RiffChunk)other;
            return riffChunk.id == this.id && riffChunk.type == this.type;
        }
        return false;
    }

    public int hashCode() {
        return this.id;
    }

    public String toString() {
        return super.toString() + "{" + FourCc.fourCcToString(this.type) + "," + FourCc.fourCcToString(this.id) + "}";
    }
}

