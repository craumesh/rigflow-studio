package com.ownProject.rigflow.editor.lib.asm;

public abstract class AsmFieldVisitor {
    private int api;
    protected AsmFieldVisitor delegate;

    public AsmFieldVisitor(int api) {
        this(api, null);
    }

    private AsmFieldVisitor(int api, AsmFieldVisitor fieldVisitor) {
        if (api != 458752 && api != 393216 && api != 327680 && api != 262144) {
            throw new IllegalArgumentException("Unsupported api " + api);
        }
        this.api = api;
        this.delegate = fieldVisitor;
    }

    public AsmAnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
        if (this.delegate != null) {
            return this.delegate.visitAnnotation(descriptor, visible);
        }
        return null;
    }

    public AsmAnnotationVisitor visitTypeAnnotation(int typeRef, AsmTypePath typePath, String descriptor, boolean visible) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.delegate != null) {
            return this.delegate.visitTypeAnnotation(typeRef, typePath, descriptor, visible);
        }
        return null;
    }

    public void visitAttribute(AsmAttribute attribute) {
        if (this.delegate != null) {
            this.delegate.visitAttribute(attribute);
        }
    }

    public void visitEnd() {
        if (this.delegate != null) {
            this.delegate.visitEnd();
        }
    }
}

