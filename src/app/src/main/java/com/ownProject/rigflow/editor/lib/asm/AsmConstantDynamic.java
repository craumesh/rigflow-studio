package com.ownProject.rigflow.editor.lib.asm;

import java.util.Arrays;

public final class AsmConstantDynamic {
    final String name;
    final String descriptor;
    final AsmHandle bootstrapMethod;
    final Object[] bootstrapMethodArguments;

    public AsmConstantDynamic(String name, String descriptor, AsmHandle bootstrapMethod, Object ... bootstrapMethodArguments) {
        this.name = name;
        this.descriptor = descriptor;
        this.bootstrapMethod = bootstrapMethod;
        this.bootstrapMethodArguments = bootstrapMethodArguments;
    }

    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if (!(other instanceof AsmConstantDynamic)) {
            return false;
        }
        AsmConstantDynamic asmConstantDynamic = (AsmConstantDynamic)other;
        return this.name.equals(asmConstantDynamic.name) && this.descriptor.equals(asmConstantDynamic.descriptor) && this.bootstrapMethod.equals(asmConstantDynamic.bootstrapMethod) && Arrays.equals(this.bootstrapMethodArguments, asmConstantDynamic.bootstrapMethodArguments);
    }

    public int hashCode() {
        return this.name.hashCode() ^ Integer.rotateLeft(this.descriptor.hashCode(), 8) ^ Integer.rotateLeft(this.bootstrapMethod.hashCode(), 16) ^ Integer.rotateLeft(Arrays.hashCode(this.bootstrapMethodArguments), 24);
    }

    public String toString() {
        return this.name + " : " + this.descriptor + ' ' + this.bootstrapMethod + ' ' + Arrays.toString(this.bootstrapMethodArguments);
    }
}

