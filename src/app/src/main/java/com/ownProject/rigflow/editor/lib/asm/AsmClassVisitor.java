package com.ownProject.rigflow.editor.lib.asm;

public abstract class AsmClassVisitor {
    public int api;
    private AsmClassVisitor delegate;

    public AsmClassVisitor(int api) {
        this(api, null);
    }

    private AsmClassVisitor(int api, AsmClassVisitor classVisitor) {
        if (api != 458752 && api != 393216 && api != 327680 && api != 262144) {
            throw new IllegalArgumentException("Unsupported api " + api);
        }
        this.api = api;
        this.delegate = classVisitor;
    }

    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        if (this.delegate != null) {
            this.delegate.visit(version, access, name, signature, superName, interfaces);
        }
    }

    public void visitSource(String source, String debug) {
        if (this.delegate != null) {
            this.delegate.visitSource(source, debug);
        }
    }

    public AsmModuleVisitor visitModule(String name, int access, String version) {
        if (this.api < 393216) {
            throw new UnsupportedOperationException("This feature requires ASM6");
        }
        if (this.delegate != null) {
            return this.delegate.visitModule(name, access, version);
        }
        return null;
    }

    public void visitNestHost(String nestHost) {
        if (this.api < 458752) {
            throw new UnsupportedOperationException("This feature requires ASM7");
        }
        if (this.delegate != null) {
            this.delegate.visitNestHost(nestHost);
        }
    }

    public void visitOuterClass(String owner, String name, String descriptor) {
        if (this.delegate != null) {
            this.delegate.visitOuterClass(owner, name, descriptor);
        }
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

    public void visitNestMember(String nestMember) {
        if (this.api < 458752) {
            throw new UnsupportedOperationException("This feature requires ASM7");
        }
        if (this.delegate != null) {
            this.delegate.visitNestMember(nestMember);
        }
    }

    public void visitInnerClass(String name, String outerName, String innerName, int access) {
        if (this.delegate != null) {
            this.delegate.visitInnerClass(name, outerName, innerName, access);
        }
    }

    public AsmFieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        if (this.delegate != null) {
            return this.delegate.visitField(access, name, descriptor, signature, value);
        }
        return null;
    }

    public AsmMethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        if (this.delegate != null) {
            return this.delegate.visitMethod(access, name, descriptor, signature, exceptions);
        }
        return null;
    }

    public void visitEnd() {
        if (this.delegate != null) {
            this.delegate.visitEnd();
        }
    }
}

