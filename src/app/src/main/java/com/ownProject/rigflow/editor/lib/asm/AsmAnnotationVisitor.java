package com.ownProject.rigflow.editor.lib.asm;

public abstract class AsmAnnotationVisitor {
    private AsmAnnotationVisitor delegate;

    public AsmAnnotationVisitor(int api) {
        this(api, null);
    }

    private AsmAnnotationVisitor(int api, AsmAnnotationVisitor annotationVisitor) {
        if (api != 458752 && api != 393216 && api != 327680 && api != 262144) {
            throw new IllegalArgumentException("Unsupported api " + api);
        }
        this.delegate = annotationVisitor;
    }

    public void visit(String name, Object value) {
        if (this.delegate != null) {
            this.delegate.visit(name, value);
        }
    }

    public void visitEnum(String name, String descriptor, String value) {
        if (this.delegate != null) {
            this.delegate.visitEnum(name, descriptor, value);
        }
    }

    public AsmAnnotationVisitor visitAnnotation(String name, String descriptor) {
        if (this.delegate != null) {
            return this.delegate.visitAnnotation(name, descriptor);
        }
        return null;
    }

    public AsmAnnotationVisitor visitArray(String name) {
        if (this.delegate != null) {
            return this.delegate.visitArray(name);
        }
        return null;
    }

    public void visitEnd() {
        if (this.delegate != null) {
            this.delegate.visitEnd();
        }
    }
}

