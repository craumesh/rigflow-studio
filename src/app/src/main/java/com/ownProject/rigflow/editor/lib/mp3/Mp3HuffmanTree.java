package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3HuffmanTree {
    public final int linBits;
    public final short[] table;

    public Mp3HuffmanTree(int linBitCount, short[] tree) {
        this.linBits = linBitCount;
        this.table = tree;
    }
}

