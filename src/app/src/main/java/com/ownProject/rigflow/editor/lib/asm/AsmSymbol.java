package com.ownProject.rigflow.editor.lib.asm;

abstract class AsmSymbol {
    final int index;
    final int tag;
    final String owner;
    final String name;
    final String value;
    final long data;
    int info;

    AsmSymbol(int symbolIndex, int tag, String owner, String name, String symbolValue, long data) {
        this.index = symbolIndex;
        this.tag = tag;
        this.owner = owner;
        this.name = name;
        this.value = symbolValue;
        this.data = data;
    }

    final int getArgumentsAndReturnSizes() {
        if (this.info == 0) {
            this.info = AsmType.getArgumentsAndReturnSizes(this.value);
        }
        return this.info;
    }
}

