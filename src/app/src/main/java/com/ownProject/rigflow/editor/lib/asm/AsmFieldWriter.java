package com.ownProject.rigflow.editor.lib.asm;

final class AsmFieldWriter extends AsmFieldVisitor {
    final AsmSymbolTable symbolTable;
    final int accessFlags;
    final int nameIndex;
    final int descriptorIndex;
    int signatureIndex;
    int constantValueIndex;
    AsmAnnotationWriter lastRuntimeVisibleAnnotation;
    AsmAnnotationWriter lastRuntimeInvisibleAnnotation;
    AsmAnnotationWriter lastRuntimeVisibleTypeAnnotation;
    AsmAnnotationWriter lastRuntimeInvisibleTypeAnnotation;
    AsmAttribute firstAttribute;

    AsmFieldWriter(AsmSymbolTable symbolTable, int access, String name, String descriptor, String signature, Object constantValue) {
        super(458752);
        this.symbolTable = symbolTable;
        this.accessFlags = access;
        this.nameIndex = symbolTable.addConstantUtf8(name);
        this.descriptorIndex = symbolTable.addConstantUtf8(descriptor);
        if (signature != null) {
            this.signatureIndex = symbolTable.addConstantUtf8(signature);
        }
        if (constantValue != null) {
            this.constantValueIndex = symbolTable.addConstant(constantValue).index;
        }
    }

    public AsmAnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
        if (visible) {
            this.lastRuntimeVisibleAnnotation = AsmAnnotationWriter.create(this.symbolTable, descriptor, this.lastRuntimeVisibleAnnotation);
            return this.lastRuntimeVisibleAnnotation;
        }
        this.lastRuntimeInvisibleAnnotation = AsmAnnotationWriter.create(this.symbolTable, descriptor, this.lastRuntimeInvisibleAnnotation);
        return this.lastRuntimeInvisibleAnnotation;
    }

    public AsmAnnotationVisitor visitTypeAnnotation(int typeRef, AsmTypePath typePath, String descriptor, boolean visible) {
        if (visible) {
            this.lastRuntimeVisibleTypeAnnotation = AsmAnnotationWriter.create(this.symbolTable, typeRef, typePath, descriptor, this.lastRuntimeVisibleTypeAnnotation);
            return this.lastRuntimeVisibleTypeAnnotation;
        }
        this.lastRuntimeInvisibleTypeAnnotation = AsmAnnotationWriter.create(this.symbolTable, typeRef, typePath, descriptor, this.lastRuntimeInvisibleTypeAnnotation);
        return this.lastRuntimeInvisibleTypeAnnotation;
    }

    public void visitAttribute(AsmAttribute attribute) {
        attribute.nextAttribute = this.firstAttribute;
        this.firstAttribute = attribute;
    }

    public void visitEnd() {
    }
}

