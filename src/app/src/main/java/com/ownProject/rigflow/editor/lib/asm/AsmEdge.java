package com.ownProject.rigflow.editor.lib.asm;

final class AsmEdge {
    final int info;
    final AsmLabel successor;
    AsmEdge nextEdge;

    AsmEdge(int info, AsmLabel successor, AsmEdge nextEdge) {
        this.info = info;
        this.successor = successor;
        this.nextEdge = nextEdge;
    }
}

