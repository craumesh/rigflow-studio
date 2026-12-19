package com.ownProject.rigflow.editor.lib.asm;

public final class AsmLabel {
    static final AsmLabel EMPTY_LIST = new AsmLabel();
    short flags;
    private short lineNumber;
    private int[] otherLineNumbers;
    int bytecodeOffset;
    private int[] forwardReferences;
    short inputStackSize;
    short outputStackSize;
    short outputStackMax;
    short subroutineId;
    AsmFrame frame;
    AsmLabel nextBasicBlock;
    AsmEdge outgoingEdges;
    AsmLabel nextListElement;

     AsmLabel getCanonicalInstance() {
        return this.frame == null ? this : this.frame.owner;
    }

     void addLineNumber(int newLineNumber) {
        if (this.lineNumber == 0) {
            this.lineNumber = (short)newLineNumber;
        } else {
            if (this.otherLineNumbers == null) {
                this.otherLineNumbers = new int[4];
            }
            int otherLineNumberIndex = this.otherLineNumbers[0] = this.otherLineNumbers[0] + 1;
            if (this.otherLineNumbers[0] >= this.otherLineNumbers.length) {
                int[] newLineNumbers = new int[this.otherLineNumbers.length + 4];
                System.arraycopy(this.otherLineNumbers, 0, newLineNumbers, 0, this.otherLineNumbers.length);
                this.otherLineNumbers = newLineNumbers;
            }
            this.otherLineNumbers[otherLineNumberIndex] = newLineNumber;
        }
    }

     void accept(AsmMethodVisitor asmMethodVisitor, boolean visitLineNumbers) {
        int lineIndex = visitLineNumbers ? 1 : 0;
        asmMethodVisitor.visitLabel(this);
        if (lineIndex != 0 && this.lineNumber != 0) {
            asmMethodVisitor.visitLineNumber(this.lineNumber & 0xFFFF, this);
            if (this.otherLineNumbers != null) {
                for (lineIndex = 1; lineIndex <= this.otherLineNumbers[0]; ++lineIndex) {
                    asmMethodVisitor.visitLineNumber(this.otherLineNumbers[lineIndex], this);
                }
            }
        }
    }

     void put(AsmByteVector code, int sourceInsnBytecodeOffset, boolean wideReference) {
        if ((this.flags & 4) == 0) {
            if (wideReference) {
                this.addForwardReference(sourceInsnBytecodeOffset, 0x20000000, code.length);
                code.putInt(-1);
            } else {
                this.addForwardReference(sourceInsnBytecodeOffset, 0x10000000, code.length);
                code.putShort(-1);
            }
        } else if (wideReference) {
            code.putInt(this.bytecodeOffset - sourceInsnBytecodeOffset);
        } else {
            code.putShort(this.bytecodeOffset - sourceInsnBytecodeOffset);
        }
    }

    private void addForwardReference(int sourceInsnBytecodeOffset, int referenceType, int referenceHandle) {
        if (this.forwardReferences == null) {
            this.forwardReferences = new int[6];
        }
        int lastElementIndex = this.forwardReferences[0];
        if (lastElementIndex + 2 >= this.forwardReferences.length) {
            int[] newForwardReferences = new int[this.forwardReferences.length + 6];
            System.arraycopy(this.forwardReferences, 0, newForwardReferences, 0, this.forwardReferences.length);
            this.forwardReferences = newForwardReferences;
        }
        this.forwardReferences[++lastElementIndex] = sourceInsnBytecodeOffset;
        this.forwardReferences[++lastElementIndex] = referenceType | referenceHandle;
        this.forwardReferences[0] = lastElementIndex;
    }

     boolean resolve(byte[] code, int resolvedOffset) {
        this.flags = (short)(this.flags | 4);
        this.bytecodeOffset = resolvedOffset;
        if (this.forwardReferences == null) {
            return false;
        }
        int hasAsmInstructions = 0;
        for (int j = this.forwardReferences[0]; j > 0; j -= 2) {
            int sourceInsnBytecodeOffset = this.forwardReferences[j - 1];
            int reference = this.forwardReferences[j];
            int relativeOffset = resolvedOffset - sourceInsnBytecodeOffset;
            int handle = reference & 0xFFFFFFF;
            if ((reference & 0xF0000000) == 0x10000000) {
                if (relativeOffset < Short.MIN_VALUE || relativeOffset > Short.MAX_VALUE) {
                    hasAsmInstructions = code[sourceInsnBytecodeOffset] & 0xFF;
                    code[sourceInsnBytecodeOffset] = hasAsmInstructions < 198 ? (byte)(hasAsmInstructions + 49) : (byte)(hasAsmInstructions + 20);
                    hasAsmInstructions = 1;
                }
                code[handle++] = (byte)(relativeOffset >>> 8);
                code[handle] = (byte)relativeOffset;
                continue;
            }
            code[handle++] = (byte)(relativeOffset >>> 24);
            code[handle++] = (byte)(relativeOffset >>> 16);
            code[handle++] = (byte)(relativeOffset >>> 8);
            code[handle] = (byte)relativeOffset;
        }
        return hasAsmInstructions != 0;
    }

     void markSubroutine(short subroutineMark) {
        AsmLabel listOfBlocksToProcess = this;
        this.nextListElement = EMPTY_LIST;
        while (listOfBlocksToProcess != EMPTY_LIST) {
            AsmLabel basicBlock = listOfBlocksToProcess;
            listOfBlocksToProcess = listOfBlocksToProcess.nextListElement;
            basicBlock.nextListElement = null;
            if (basicBlock.subroutineId != 0) continue;
            basicBlock.subroutineId = subroutineMark;
            listOfBlocksToProcess = basicBlock.pushSuccessors(listOfBlocksToProcess);
        }
    }

    AsmLabel pushSuccessors(AsmLabel listOfLabelsToProcess) {
        AsmEdge outgoingEdge = this.outgoingEdges;
        while (outgoingEdge != null) {
            boolean isJsrTarget = (this.flags & 0x10) != 0 && outgoingEdge == this.outgoingEdges.nextEdge;
            if (!isJsrTarget && outgoingEdge.successor.nextListElement == null) {
                outgoingEdge.successor.nextListElement = listOfLabelsToProcess;
                listOfLabelsToProcess = outgoingEdge.successor;
            }
            outgoingEdge = outgoingEdge.nextEdge;
        }
        return listOfLabelsToProcess;
    }

    public String toString() {
        return "L" + System.identityHashCode(this);
    }
}

