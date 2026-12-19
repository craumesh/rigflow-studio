package com.ownProject.rigflow.editor.lib.asm;

public final class AsmHandle {
    final int tag;
    final String owner;
    final String name;
    final String descriptor;
    final boolean isInterface;

    public AsmHandle(int tag, String owner, String name, String descriptor, boolean isInterface) {
        this.tag = tag;
        this.owner = owner;
        this.name = name;
        this.descriptor = descriptor;
        this.isInterface = isInterface;
    }

    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if (!(other instanceof AsmHandle)) {
            return false;
        }
        AsmHandle asmHandle = (AsmHandle)other;
        return this.tag == asmHandle.tag && this.isInterface == asmHandle.isInterface && this.owner.equals(asmHandle.owner) && this.name.equals(asmHandle.name) && this.descriptor.equals(asmHandle.descriptor);
    }

    public int hashCode() {
        return this.tag + (this.isInterface ? 64 : 0) + this.owner.hashCode() * this.name.hashCode() * this.descriptor.hashCode();
    }

    public String toString() {
        return this.owner + '.' + this.name + this.descriptor + " (" + this.tag + (this.isInterface ? " itf" : "") + ')';
    }
}

