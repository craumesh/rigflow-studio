package com.ownProject.rigflow.editor.lib.asm;

public abstract class AsmMethodVisitor {
    private int api;
    protected AsmMethodVisitor mv;

    public AsmMethodVisitor(int api) {
        this(api, null);
    }

    private AsmMethodVisitor(int api, AsmMethodVisitor methodVisitor) {
        if (api != 458752 && api != 393216 && api != 327680 && api != 262144) {
            throw new IllegalArgumentException("Unsupported api " + api);
        }
        this.api = api;
        this.mv = methodVisitor;
    }

    public void visitParameter(String name, int access) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            this.mv.visitParameter(name, access);
        }
    }

    public AsmAnnotationVisitor visitAnnotationDefault() {
        if (this.mv != null) {
            return this.mv.visitAnnotationDefault();
        }
        return null;
    }

    public AsmAnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
        if (this.mv != null) {
            return this.mv.visitAnnotation(descriptor, visible);
        }
        return null;
    }

    public AsmAnnotationVisitor visitTypeAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            return this.mv.visitTypeAnnotation(typeRef, asmTypePath, descriptor, visible);
        }
        return null;
    }

    public void visitAnnotableParameterCount(int parameterCount, boolean visible) {
        if (this.mv != null) {
            this.mv.visitAnnotableParameterCount(parameterCount, visible);
        }
    }

    public AsmAnnotationVisitor visitParameterAnnotation(int parameter, String descriptor, boolean visible) {
        if (this.mv != null) {
            return this.mv.visitParameterAnnotation(parameter, descriptor, visible);
        }
        return null;
    }

    public void visitAttribute(AsmAttribute asmAttribute) {
        if (this.mv != null) {
            this.mv.visitAttribute(asmAttribute);
        }
    }

    public void visitCode() {
        if (this.mv != null) {
            this.mv.visitCode();
        }
    }

    public void visitFrame(int type, int numLocal, Object[] local, int numStack, Object[] stack) {
        if (this.mv != null) {
            this.mv.visitFrame(type, numLocal, local, numStack, stack);
        }
    }

    public void visitInsn(int opcode) {
        if (this.mv != null) {
            this.mv.visitInsn(opcode);
        }
    }

    public void visitIntInsn(int opcode, int operand) {
        if (this.mv != null) {
            this.mv.visitIntInsn(opcode, operand);
        }
    }

    public void visitVarInsn(int opcode, int varIndex) {
        if (this.mv != null) {
            this.mv.visitVarInsn(opcode, varIndex);
        }
    }

    public void visitTypeInsn(int opcode, String type) {
        if (this.mv != null) {
            this.mv.visitTypeInsn(opcode, type);
        }
    }

    public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
        if (this.mv != null) {
            this.mv.visitFieldInsn(opcode, owner, name, descriptor);
        }
    }

    @Deprecated
    public final void visitMethodInsn(int opcode, String owner, String name, String descriptor) {
        int opcodeAndSource = opcode | (this.api < 327680 ? 256 : 0);
        this.visitMethodInsn(opcodeAndSource, owner, name, descriptor, opcode == 185);
    }

    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
        if (this.api < 327680 && (opcode & 0x100) == 0) {
            if (isInterface != (opcode == 185)) {
                throw new UnsupportedOperationException("INVOKESPECIAL/STATIC on interfaces requires ASM5");
            }
            this.visitMethodInsn(opcode, owner, name, descriptor);
            return;
        }
        if (this.mv != null) {
            this.mv.visitMethodInsn(opcode & 0xFFFFFEFF, owner, name, descriptor, isInterface);
        }
    }

    public void visitInvokeDynamicInsn(String name, String descriptor, AsmHandle bootstrapMethodHandle, Object ... bootstrapMethodArguments) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            this.mv.visitInvokeDynamicInsn(name, descriptor, bootstrapMethodHandle, bootstrapMethodArguments);
        }
    }

    public void visitJumpInsn(int opcode, AsmLabel asmLabel) {
        if (this.mv != null) {
            this.mv.visitJumpInsn(opcode, asmLabel);
        }
    }

    public void visitLabel(AsmLabel asmLabel) {
        if (this.mv != null) {
            this.mv.visitLabel(asmLabel);
        }
    }

    public void visitLdcInsn(Object constant) {
        if (this.api < 327680 && (constant instanceof AsmHandle || constant instanceof AsmType && ((AsmType)constant).getSort() == 11)) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.api != 458752 && constant instanceof AsmConstantDynamic) {
            throw new UnsupportedOperationException("This feature requires ASM7");
        }
        if (this.mv != null) {
            this.mv.visitLdcInsn(constant);
        }
    }

    public void visitIincInsn(int varIndex, int increment) {
        if (this.mv != null) {
            this.mv.visitIincInsn(varIndex, increment);
        }
    }

    public void visitTableSwitchInsn(int min, int max, AsmLabel defaultLabel, AsmLabel ... labels) {
        if (this.mv != null) {
            this.mv.visitTableSwitchInsn(min, max, defaultLabel, labels);
        }
    }

    public void visitLookupSwitchInsn(AsmLabel defaultLabel, int[] keys, AsmLabel[] labels) {
        if (this.mv != null) {
            this.mv.visitLookupSwitchInsn(defaultLabel, keys, labels);
        }
    }

    public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
        if (this.mv != null) {
            this.mv.visitMultiANewArrayInsn(descriptor, numDimensions);
        }
    }

    public AsmAnnotationVisitor visitInsnAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            return this.mv.visitInsnAnnotation(typeRef, asmTypePath, descriptor, visible);
        }
        return null;
    }

    public void visitTryCatchBlock(AsmLabel start, AsmLabel end, AsmLabel handler, String type) {
        if (this.mv != null) {
            this.mv.visitTryCatchBlock(start, end, handler, type);
        }
    }

    public AsmAnnotationVisitor visitTryCatchAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            return this.mv.visitTryCatchAnnotation(typeRef, asmTypePath, descriptor, visible);
        }
        return null;
    }

    public void visitLocalVariable(String name, String descriptor, String signature, AsmLabel start, AsmLabel end, int index) {
        if (this.mv != null) {
            this.mv.visitLocalVariable(name, descriptor, signature, start, end, index);
        }
    }

    public AsmAnnotationVisitor visitLocalVariableAnnotation(int typeRef, AsmTypePath asmTypePath, AsmLabel[] start, AsmLabel[] end, int[] indices, String descriptor, boolean visible) {
        if (this.api < 327680) {
            throw new UnsupportedOperationException("This feature requires ASM5");
        }
        if (this.mv != null) {
            return this.mv.visitLocalVariableAnnotation(typeRef, asmTypePath, start, end, indices, descriptor, visible);
        }
        return null;
    }

    public void visitLineNumber(int line, AsmLabel start) {
        if (this.mv != null) {
            this.mv.visitLineNumber(line, start);
        }
    }

    public void visitMaxs(int maxStack, int maxLocals) {
        if (this.mv != null) {
            this.mv.visitMaxs(maxStack, maxLocals);
        }
    }

    public void visitEnd() {
        if (this.mv != null) {
            this.mv.visitEnd();
        }
    }
}

