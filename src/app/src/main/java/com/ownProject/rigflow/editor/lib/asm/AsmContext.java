package com.ownProject.rigflow.editor.lib.asm;

final class AsmContext {
    AsmAttribute[] attributePrototypes;
    int parsingOptions;
    char[] charBuffer;
    int currentMethodAccessFlags;
    String currentMethodName;
    String currentMethodDescriptor;
    AsmLabel[] currentMethodLabels;
    int currentTypeAnnotationTarget;
    AsmTypePath currentTypeAnnotationTargetPath;
    AsmLabel[] currentLocalVariableAnnotationRangeStarts;
    AsmLabel[] currentLocalVariableAnnotationRangeEnds;
    int[] currentLocalVariableAnnotationRangeIndices;
    int currentFrameOffset;
    int currentFrameType;
    int currentFrameLocalCount;
    int currentFrameLocalCountDelta;
    Object[] currentFrameLocalTypes;
    int currentFrameStackCount;
    Object[] currentFrameStackTypes;
}

