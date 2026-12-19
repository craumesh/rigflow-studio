package com.ownProject.rigflow.editor.lib.asm;

public final class AsmAttribute {
    public final String type;
    private byte[] content;
    AsmAttribute nextAttribute;

    protected AsmAttribute(String type) {
        this.type = type;
    }

    protected AsmAttribute read(AsmClassReader classReader, int offset, int length, char[] charBuffer, int codeAttributeOffset, AsmLabel[] labels) {
        AsmAttribute attribute = new AsmAttribute(this.type);
        attribute.content = new byte[length];
        System.arraycopy(classReader.classFileBuffer, offset, attribute.content, 0, length);
        return attribute;
    }

    private AsmByteVector write(AsmClassWriter classWriter, byte[] code, int codeLength, int maxStack, int maxLocals) {
        return new AsmByteVector(this.content);
    }

     int getAttributeCount() {
        int count = 0;
        AsmAttribute attribute = this;
        while (attribute != null) {
            ++count;
            attribute = attribute.nextAttribute;
        }
        return count;
    }

     int computeAttributesSize(AsmSymbolTable symbolTable) {
        byte[] code = null;
        return this.computeAttributesSize(symbolTable, code, 0, -1, -1);
    }

     int computeAttributesSize(AsmSymbolTable symbolTable, byte[] code, int codeLength, int maxStack, int maxLocals) {
        AsmClassWriter classWriter = symbolTable.asmClassWriter;
        int size = 0;
        AsmAttribute attribute = this;
        while (attribute != null) {
            symbolTable.addConstantUtf8(attribute.type);
            size += 6 + attribute.write(classWriter, code, codeLength, maxStack, maxLocals).length;
            attribute = attribute.nextAttribute;
        }
        return size;
    }

    static int computeAttributesSize(AsmSymbolTable symbolTable, int accessFlags, int signatureIndex) {
        int size = 0;
        if ((accessFlags & 0x1000) != 0) {
            if (symbolTable.majorVersion < 49) {
                symbolTable.addConstantUtf8("Synthetic");
                size += 6;
            }
        }
        if (signatureIndex != 0) {
            symbolTable.addConstantUtf8("Signature");
            size += 8;
        }
        if ((accessFlags & 0x20000) != 0) {
            symbolTable.addConstantUtf8("Deprecated");
            size += 6;
        }
        return size;
    }

     void putAttributes(AsmSymbolTable symbolTable, AsmByteVector output) {
        byte[] code = null;
        this.putAttributes(symbolTable, code, 0, -1, -1, output);
    }

     void putAttributes(AsmSymbolTable symbolTable, byte[] code, int codeLength, int maxStack, int maxLocals, AsmByteVector output) {
        AsmClassWriter classWriter = symbolTable.asmClassWriter;
        AsmAttribute attribute = this;
        while (attribute != null) {
            AsmByteVector attributeContent = attribute.write(classWriter, code, codeLength, maxStack, maxLocals);
            output.putShort(symbolTable.addConstantUtf8(attribute.type)).putInt(attributeContent.length);
            output.putByteArray(attributeContent.data, 0, attributeContent.length);
            attribute = attribute.nextAttribute;
        }
    }

    static void putAttributes(AsmSymbolTable symbolTable, int accessFlags, int signatureIndex, AsmByteVector output) {
        if ((accessFlags & 0x1000) != 0) {
            if (symbolTable.majorVersion < 49) {
                output.putShort(symbolTable.addConstantUtf8("Synthetic")).putInt(0);
            }
        }
        if (signatureIndex != 0) {
            output.putShort(symbolTable.addConstantUtf8("Signature")).putInt(2).putShort(signatureIndex);
        }
        if ((accessFlags & 0x20000) != 0) {
            output.putShort(symbolTable.addConstantUtf8("Deprecated")).putInt(0);
        }
    }
}

