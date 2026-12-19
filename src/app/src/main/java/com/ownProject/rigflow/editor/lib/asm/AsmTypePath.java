package com.ownProject.rigflow.editor.lib.asm;

public final class AsmTypePath {
    private final byte[] typePathContainer;
    private final int typePathOffset;

    AsmTypePath(byte[] typePathContainer, int typePathOffset) {
        this.typePathContainer = typePathContainer;
        this.typePathOffset = typePathOffset;
    }

    public String toString() {
        int length = this.typePathContainer[this.typePathOffset];
        StringBuilder stringBuilder = new StringBuilder(length << 1);
        for (int j = 0; j < length; ++j) {
            int stepIndex = j;
            switch (this.typePathContainer[this.typePathOffset + 2 * stepIndex + 1]) {
                case 0:
                    stringBuilder.append('[');
                    continue;
                case 1:
                    stringBuilder.append('.');
                    continue;
                case 2:
                    stringBuilder.append('*');
                    continue;
                case 3:
                    stepIndex = j;
                    stringBuilder.append(this.typePathContainer[this.typePathOffset + 2 * stepIndex + 2]).append(';');
                    continue;
                default:
                    throw new AssertionError();
            }
        }
        return stringBuilder.toString();
    }

    static void put(AsmTypePath asmTypePath, AsmByteVector output) {
        if (asmTypePath == null) {
            output.appendByte(0);
        } else {
            int length = (asmTypePath.typePathContainer[asmTypePath.typePathOffset] << 1) + 1;
            output.putByteArray(asmTypePath.typePathContainer, asmTypePath.typePathOffset, length);
        }
    }
}

