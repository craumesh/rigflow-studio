package com.ownProject.rigflow.editor.lib.asm;

final class AsmMethodWriter extends AsmMethodVisitor {
    private static final int[] STACK_SIZE_DELTA = new int[]{0, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 1, 1, 1, 2, 2, 1, 1, 1, 0, 0, 1, 2, 1, 2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, 0, -1, 0, -1, -1, -1, -1, -1, -2, -1, -2, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -3, -4, -3, -4, -3, -3, -3, -3, -1, -2, 1, 1, 1, 2, 2, 2, 0, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, -1, -2, 0, 0, 0, 0, -1, -1, -1, -1, -1, -1, -1, -2, -1, -2, -1, -2, 0, 1, 0, 1, -1, -1, 0, 0, 1, 1, -1, 0, -1, 0, 0, 0, -3, -1, -1, -3, -3, -1, -1, -1, -1, -1, -1, -2, -2, -2, -2, -2, -2, -2, -2, 0, 1, 0, -1, -1, -1, -2, -1, -2, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, -1, -1, 0, 0, -1, -1, 0, 0};
    final AsmSymbolTable asmSymbolTable;
    final int accessFlags;
    final int nameIndex;
    final String name;
    final int descriptorIndex;
    final String descriptor;
    int maxStack;
    int maxLocals;
    final AsmByteVector code = new AsmByteVector();
    AsmHandler firstHandler;
    private AsmHandler lastHandler;
    int lineNumberTableLength;
    AsmByteVector lineNumberTable;
    int localVariableTableLength;
    AsmByteVector localVariableTable;
    int localVariableTypeTableLength;
    AsmByteVector localVariableTypeTable;
    int stackMapTableNumberOfEntries;
    AsmByteVector stackMapTableEntries;
    AsmAnnotationWriter lastCodeRuntimeVisibleTypeAnnotation;
    AsmAnnotationWriter lastCodeRuntimeInvisibleTypeAnnotation;
    AsmAttribute firstCodeAttribute;
    final int numberOfExceptions;
    final int[] exceptionIndexTable;
    final int signatureIndex;
    AsmAnnotationWriter lastRuntimeVisibleAnnotation;
    AsmAnnotationWriter lastRuntimeInvisibleAnnotation;
    int visibleAnnotableParameterCount;
    AsmAnnotationWriter[] lastRuntimeVisibleParameterAnnotations;
    int invisibleAnnotableParameterCount;
    AsmAnnotationWriter[] lastRuntimeInvisibleParameterAnnotations;
    AsmAnnotationWriter lastRuntimeVisibleTypeAnnotation;
    AsmAnnotationWriter lastRuntimeInvisibleTypeAnnotation;
    AsmByteVector defaultValue;
    int parametersCount;
    AsmByteVector parameters;
    AsmAttribute firstAttribute;
    private final int compute;
    private AsmLabel firstBasicBlock;
    private AsmLabel lastBasicBlock;
    private AsmLabel currentBasicBlock;
    private int relativeStackSize;
    private int maxRelativeStackSize;
    private int currentLocals;
    private int previousFrameOffset;
    private int[] previousFrame;
    int[] currentFrame;
    private boolean hasSubroutines;
    boolean hasAsmInstructions;
    private int lastBytecodeOffset;
    int sourceOffset;
    int sourceLength;

    AsmMethodWriter(AsmSymbolTable symbolTable, int access, String name, String descriptor, String signature, String[] exceptions, int compute) {
        super(458752);
        this.asmSymbolTable = symbolTable;
        this.accessFlags = "<init>".equals(name) ? access | 0x40000 : access;
        this.nameIndex = symbolTable.addConstantUtf8(name);
        this.name = name;
        this.descriptorIndex = symbolTable.addConstantUtf8(descriptor);
        this.descriptor = descriptor;
        this.signatureIndex = signature == null ? 0 : symbolTable.addConstantUtf8(signature);
        if (exceptions != null && exceptions.length > 0) {
            this.numberOfExceptions = exceptions.length;
            this.exceptionIndexTable = new int[this.numberOfExceptions];
            for (int j = 0; j < this.numberOfExceptions; ++j) {
                String exceptionName = exceptions[j];
                this.exceptionIndexTable[j] = symbolTable.addConstantUtf8Reference(7, exceptionName).index;
            }
        } else {
            this.numberOfExceptions = 0;
            this.exceptionIndexTable = null;
        }
        this.compute = compute;
        if (compute != 0) {
            int argumentsSize = AsmType.getArgumentsAndReturnSizes(descriptor) >> 2;
            if ((access & 8) != 0) {
                --argumentsSize;
            }
            this.maxLocals = argumentsSize;
            this.currentLocals = argumentsSize;
            this.firstBasicBlock = new AsmLabel();
            this.visitLabel(this.firstBasicBlock);
        }
    }

    public void visitParameter(String name, int access) {
        if (this.parameters == null) {
            this.parameters = new AsmByteVector();
        }
        ++this.parametersCount;
        this.parameters.putShort(name == null ? 0 : this.asmSymbolTable.addConstantUtf8(name)).putShort(access);
    }

    public AsmAnnotationVisitor visitAnnotationDefault() {
        this.defaultValue = new AsmByteVector();
        return new AsmAnnotationWriter(this.asmSymbolTable, false, this.defaultValue, null);
    }

    public AsmAnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
        if (visible) {
            this.lastRuntimeVisibleAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, descriptor, this.lastRuntimeVisibleAnnotation);
            return this.lastRuntimeVisibleAnnotation;
        }
        this.lastRuntimeInvisibleAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, descriptor, this.lastRuntimeInvisibleAnnotation);
        return this.lastRuntimeInvisibleAnnotation;
    }

    public AsmAnnotationVisitor visitTypeAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (visible) {
            this.lastRuntimeVisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef, asmTypePath, descriptor, this.lastRuntimeVisibleTypeAnnotation);
            return this.lastRuntimeVisibleTypeAnnotation;
        }
        this.lastRuntimeInvisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef, asmTypePath, descriptor, this.lastRuntimeInvisibleTypeAnnotation);
        return this.lastRuntimeInvisibleTypeAnnotation;
    }

    public void visitAnnotableParameterCount(int parameterCount, boolean visible) {
        if (visible) {
            this.visibleAnnotableParameterCount = parameterCount;
        } else {
            this.invisibleAnnotableParameterCount = parameterCount;
        }
    }

    public AsmAnnotationVisitor visitParameterAnnotation(int parameter, String descriptor, boolean visible) {
        if (visible) {
            if (this.lastRuntimeVisibleParameterAnnotations == null) {
                this.lastRuntimeVisibleParameterAnnotations = new AsmAnnotationWriter[AsmType.getArgumentTypes(this.descriptor).length];
            }
            this.lastRuntimeVisibleParameterAnnotations[parameter] = AsmAnnotationWriter.create(this.asmSymbolTable, descriptor, this.lastRuntimeVisibleParameterAnnotations[parameter]);
            return this.lastRuntimeVisibleParameterAnnotations[parameter];
        }
        if (this.lastRuntimeInvisibleParameterAnnotations == null) {
            this.lastRuntimeInvisibleParameterAnnotations = new AsmAnnotationWriter[AsmType.getArgumentTypes(this.descriptor).length];
        }
        this.lastRuntimeInvisibleParameterAnnotations[parameter] = AsmAnnotationWriter.create(this.asmSymbolTable, descriptor, this.lastRuntimeInvisibleParameterAnnotations[parameter]);
        return this.lastRuntimeInvisibleParameterAnnotations[parameter];
    }

    public void visitAttribute(AsmAttribute attribute) {
        attribute.nextAttribute = this.firstAttribute;
        this.firstAttribute = attribute;
    }

    public void visitCode() {
    }

    public void visitFrame(int type, int numLocal, Object[] local, int numStack, Object[] stack) {
        if (this.compute == 4) {
            return;
        }
        if (this.compute == 3) {
            if (this.currentBasicBlock.frame == null) {
                this.currentBasicBlock.frame = new AsmFrame(this.currentBasicBlock) {
                     void execute(int opcode, int arg, AsmSymbol symbolArg, AsmSymbolTable symbolTable) {
                        super.execute(opcode, arg, symbolArg, symbolTable);
                        AsmFrame successor = new AsmFrame(null);
                        this.merge(symbolTable, successor, 0);
                        this.copyFrom(successor);
                    }
                };
                this.currentBasicBlock.frame.setInputFrameFromDescriptor(this.asmSymbolTable, this.accessFlags, this.descriptor, numLocal);
                this.currentBasicBlock.frame.accept(this);
            } else {
                if (type == -1) {
                    AsmFrame frame = this.currentBasicBlock.frame;
                    int inputLocalIndex = 0;
                    for (int i = 0; i < numLocal; ++i) {
                        frame.inputLocals[inputLocalIndex++] = AsmFrame.getAbstractTypeFromApiFormat(this.asmSymbolTable, local[i]);
                        if (local[i] != AsmOpcodes.LONG && local[i] != AsmOpcodes.DOUBLE) continue;
                        frame.inputLocals[inputLocalIndex++] = 0x400000;
                    }
                    while (inputLocalIndex < frame.inputLocals.length) {
                        frame.inputLocals[inputLocalIndex++] = 0x400000;
                    }
                    int numStackTop = 0;
                    for (int i = 0; i < numStack; ++i) {
                        if (stack[i] != AsmOpcodes.LONG && stack[i] != AsmOpcodes.DOUBLE) continue;
                        ++numStackTop;
                    }
                    frame.inputStack = new int[numStack + numStackTop];
                    int inputStackIndex = 0;
                    for (int i = 0; i < numStack; ++i) {
                        frame.inputStack[inputStackIndex++] = AsmFrame.getAbstractTypeFromApiFormat(this.asmSymbolTable, stack[i]);
                        if (stack[i] != AsmOpcodes.LONG && stack[i] != AsmOpcodes.DOUBLE) continue;
                        frame.inputStack[inputStackIndex++] = 0x400000;
                    }
                    frame.outputStackTop = 0;
                    frame.initializationCount = 0;
                }
                this.currentBasicBlock.frame.accept(this);
            }
        } else if (type == -1) {
            if (this.previousFrame == null) {
                int argumentsSize = AsmType.getArgumentsAndReturnSizes(this.descriptor) >> 2;
                AsmFrame implicitFirstFrame = new AsmFrame(new AsmLabel());
                implicitFirstFrame.setInputFrameFromDescriptor(this.asmSymbolTable, this.accessFlags, this.descriptor, argumentsSize);
                implicitFirstFrame.accept(this);
            }
            this.currentLocals = numLocal;
            int frameIndex = this.visitFrameStart(this.code.length, numLocal, numStack);
            for (int i = 0; i < numLocal; ++i) {
                this.currentFrame[frameIndex++] = AsmFrame.getAbstractTypeFromApiFormat(this.asmSymbolTable, local[i]);
            }
            for (int i = 0; i < numStack; ++i) {
                this.currentFrame[frameIndex++] = AsmFrame.getAbstractTypeFromApiFormat(this.asmSymbolTable, stack[i]);
            }
            this.visitFrameEnd();
        } else {
            int offsetDelta;
            if (this.stackMapTableEntries == null) {
                this.stackMapTableEntries = new AsmByteVector();
                offsetDelta = this.code.length;
            } else {
                offsetDelta = this.code.length - this.previousFrameOffset - 1;
                if (offsetDelta < 0) {
                    if (type == 3) {
                        return;
                    }
                    throw new IllegalStateException();
                }
            }
            switch (type) {
                case 0:
                    this.currentLocals = numLocal;
                    this.stackMapTableEntries.appendByte(255).putShort(offsetDelta).putShort(numLocal);
                    for (int i = 0; i < numLocal; ++i) {
                        this.putFrameType(local[i]);
                    }
                    this.stackMapTableEntries.putShort(numStack);
                    for (int i = 0; i < numStack; ++i) {
                        this.putFrameType(stack[i]);
                    }
                    break;
                case 1:
                    this.currentLocals += numLocal;
                    this.stackMapTableEntries.appendByte(numLocal + 251).putShort(offsetDelta);
                    for (int i = 0; i < numLocal; ++i) {
                        this.putFrameType(local[i]);
                    }
                    break;
                case 2:
                    this.currentLocals -= numLocal;
                    this.stackMapTableEntries.appendByte(251 - numLocal).putShort(offsetDelta);
                    break;
                case 3:
                    if (offsetDelta < 64) {
                        this.stackMapTableEntries.appendByte(offsetDelta);
                        break;
                    }
                    this.stackMapTableEntries.appendByte(251).putShort(offsetDelta);
                    break;
                case 4:
                    if (offsetDelta < 64) {
                        this.stackMapTableEntries.appendByte(offsetDelta + 64);
                    } else {
                        this.stackMapTableEntries.appendByte(247).putShort(offsetDelta);
                    }
                    this.putFrameType(stack[0]);
                    break;
                default:
                    throw new IllegalArgumentException();
            }
            this.previousFrameOffset = this.code.length;
            ++this.stackMapTableNumberOfEntries;
        }
        if (this.compute == 2) {
            this.relativeStackSize = numStack;
            for (int i = 0; i < numStack; ++i) {
                if (stack[i] != AsmOpcodes.LONG && stack[i] != AsmOpcodes.DOUBLE) continue;
                ++this.relativeStackSize;
            }
            if (this.relativeStackSize > this.maxRelativeStackSize) {
                this.maxRelativeStackSize = this.relativeStackSize;
            }
        }
        this.maxStack = Math.max(this.maxStack, numStack);
        this.maxLocals = Math.max(this.maxLocals, this.currentLocals);
    }

    public void visitInsn(int opcode) {
        this.lastBytecodeOffset = this.code.length;
        this.code.appendByte(opcode);
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, 0, null, null);
            } else {
                int size = this.relativeStackSize + STACK_SIZE_DELTA[opcode];
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
            if (opcode >= 172 && opcode <= 177 || opcode == 191) {
                this.endCurrentBasicBlockWithNoSuccessor();
            }
        }
    }

    public void visitIntInsn(int opcode, int operand) {
        this.lastBytecodeOffset = this.code.length;
        if (opcode == 17) {
            this.code.put12(opcode, operand);
        } else {
            this.code.put11(opcode, operand);
        }
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, operand, null, null);
            } else if (opcode != 188) {
                int size = this.relativeStackSize + 1;
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitVarInsn(int opcode, int varIndex) {
        this.lastBytecodeOffset = this.code.length;
        if (varIndex < 4 && opcode != 169) {
            int optimizedOpcode = opcode < 54 ? 26 + (opcode - 21 << 2) + varIndex : 59 + (opcode - 54 << 2) + varIndex;
            this.code.appendByte(optimizedOpcode);
        } else if (varIndex >= 256) {
            this.code.appendByte(196).put12(opcode, varIndex);
        } else {
            this.code.put11(opcode, varIndex);
        }
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, varIndex, null, null);
            } else if (opcode == 169) {
                this.currentBasicBlock.flags = (short)(this.currentBasicBlock.flags | 0x40);
                this.currentBasicBlock.outputStackSize = (short)this.relativeStackSize;
                this.endCurrentBasicBlockWithNoSuccessor();
            } else {
                int size = this.relativeStackSize + STACK_SIZE_DELTA[opcode];
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
        if (this.compute != 0) {
            int currentMaxLocals = opcode == 22 || opcode == 24 || opcode == 55 || opcode == 57 ? varIndex + 2 : varIndex + 1;
            if (currentMaxLocals > this.maxLocals) {
                this.maxLocals = currentMaxLocals;
            }
        }
        if (opcode >= 54 && this.compute == 4 && this.firstHandler != null) {
            this.visitLabel(new AsmLabel());
        }
    }

    public void visitTypeInsn(int opcode, String type) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol asmSymbol = this.asmSymbolTable.addConstantUtf8Reference(7, type);
        this.code.put12(opcode, asmSymbol.index);
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, this.lastBytecodeOffset, asmSymbol, this.asmSymbolTable);
            } else if (opcode == 187) {
                int size = this.relativeStackSize + 1;
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol fieldrefSymbol = this.asmSymbolTable.addConstantFieldref(owner, name, descriptor);
        this.code.put12(opcode, fieldrefSymbol.index);
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, 0, fieldrefSymbol, this.asmSymbolTable);
            } else {
                char firstDescriptorChar = descriptor.charAt(0);
                int size;
                switch (opcode) {
                    case 178:
                        size = this.relativeStackSize + (firstDescriptorChar == 'D' || firstDescriptorChar == 'J' ? 2 : 1);
                        break;
                    case 179:
                        size = this.relativeStackSize + (firstDescriptorChar == 'D' || firstDescriptorChar == 'J' ? -2 : -1);
                        break;
                    case 180:
                        size = this.relativeStackSize + (firstDescriptorChar == 'D' || firstDescriptorChar == 'J' ? 1 : 0);
                        break;
                    default:
                        size = this.relativeStackSize + (firstDescriptorChar == 'D' || firstDescriptorChar == 'J' ? -3 : -2);
                }
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol methodrefSymbol = this.asmSymbolTable.addConstantMethodref(owner, name, descriptor, isInterface);
        if (opcode == 185) {
            this.code.put12(185, methodrefSymbol.index).put11(methodrefSymbol.getArgumentsAndReturnSizes() >> 2, 0);
        } else {
            this.code.put12(opcode, methodrefSymbol.index);
        }
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(opcode, 0, methodrefSymbol, this.asmSymbolTable);
            } else {
                int argumentsAndReturnSize = methodrefSymbol.getArgumentsAndReturnSizes();
                int stackSizeDelta = (argumentsAndReturnSize & 3) - (argumentsAndReturnSize >> 2);
                int size = opcode == 184 ? this.relativeStackSize + stackSizeDelta + 1 : this.relativeStackSize + stackSizeDelta;
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitInvokeDynamicInsn(String name, String descriptor, AsmHandle bootstrapMethodHandle, Object ... bootstrapMethodArguments) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol bootstrapMethodSymbol = this.asmSymbolTable.addBootstrapMethod(bootstrapMethodHandle, bootstrapMethodArguments);
        AsmSymbol invokeDynamicSymbol = this.asmSymbolTable.addConstantDynamicOrInvokeDynamicReference(18, name, descriptor, bootstrapMethodSymbol.index);
        this.code.put12(186, invokeDynamicSymbol.index);
        this.code.putShort(0);
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(186, 0, invokeDynamicSymbol, this.asmSymbolTable);
            } else {
                int argumentsAndReturnSize = invokeDynamicSymbol.getArgumentsAndReturnSizes();
                int stackSizeDelta = (argumentsAndReturnSize & 3) - (argumentsAndReturnSize >> 2) + 1;
                int size = this.relativeStackSize + stackSizeDelta;
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitJumpInsn(int opcode, AsmLabel label) {
        this.lastBytecodeOffset = this.code.length;
        int baseOpcode = opcode >= 200 ? opcode - 33 : opcode;
        boolean nextInsnIsJumpTarget = false;
        if ((label.flags & 4) != 0 && label.bytecodeOffset - this.code.length < Short.MIN_VALUE) {
            if (baseOpcode == 167) {
                this.code.appendByte(200);
            } else if (baseOpcode == 168) {
                this.code.appendByte(201);
            } else {
                this.code.appendByte(baseOpcode >= 198 ? baseOpcode ^ 1 : (baseOpcode + 1 ^ 1) - 1);
                this.code.putShort(8);
                this.code.appendByte(220);
                this.hasAsmInstructions = true;
                nextInsnIsJumpTarget = true;
            }
            label.put(this.code, this.code.length - 1, true);
        } else if (baseOpcode != opcode) {
            this.code.appendByte(opcode);
            label.put(this.code, this.code.length - 1, true);
        } else {
            this.code.appendByte(baseOpcode);
            label.put(this.code, this.code.length - 1, false);
        }
        if (this.currentBasicBlock != null) {
            AsmLabel nextBasicBlock = null;
            if (this.compute == 4) {
                this.currentBasicBlock.frame.execute(baseOpcode, 0, null, null);
                label.getCanonicalInstance().flags = (short)(label.getCanonicalInstance().flags | 2);
                this.addSuccessorToCurrentBasicBlock(0, label);
                if (baseOpcode != 167) {
                    nextBasicBlock = new AsmLabel();
                }
            } else if (this.compute == 3) {
                this.currentBasicBlock.frame.execute(baseOpcode, 0, null, null);
            } else if (this.compute == 2) {
                this.relativeStackSize += STACK_SIZE_DELTA[baseOpcode];
            } else if (baseOpcode == 168) {
                if ((label.flags & 0x20) == 0) {
                    label.flags = (short)(label.flags | 0x20);
                    this.hasSubroutines = true;
                }
                this.currentBasicBlock.flags = (short)(this.currentBasicBlock.flags | 0x10);
                this.addSuccessorToCurrentBasicBlock(this.relativeStackSize + 1, label);
                nextBasicBlock = new AsmLabel();
            } else {
                this.relativeStackSize += STACK_SIZE_DELTA[baseOpcode];
                this.addSuccessorToCurrentBasicBlock(this.relativeStackSize, label);
            }
            if (nextBasicBlock != null) {
                if (nextInsnIsJumpTarget) {
                    nextBasicBlock.flags = (short)(nextBasicBlock.flags | 2);
                }
                this.visitLabel(nextBasicBlock);
            }
            if (baseOpcode == 167) {
                this.endCurrentBasicBlockWithNoSuccessor();
            }
        }
    }

    public void visitLabel(AsmLabel label) {
        this.hasAsmInstructions |= label.resolve(this.code.data, this.code.length);
        if ((label.flags & 1) != 0) {
            return;
        }
        if (this.compute == 4) {
            if (this.currentBasicBlock != null) {
                if (label.bytecodeOffset == this.currentBasicBlock.bytecodeOffset) {
                    this.currentBasicBlock.flags = (short)(this.currentBasicBlock.flags | label.flags & 2);
                    label.frame = this.currentBasicBlock.frame;
                    return;
                }
                this.addSuccessorToCurrentBasicBlock(0, label);
            }
            if (this.lastBasicBlock != null) {
                if (label.bytecodeOffset == this.lastBasicBlock.bytecodeOffset) {
                    this.lastBasicBlock.flags = (short)(this.lastBasicBlock.flags | label.flags & 2);
                    label.frame = this.lastBasicBlock.frame;
                    this.currentBasicBlock = this.lastBasicBlock;
                    return;
                }
                this.lastBasicBlock.nextBasicBlock = label;
            }
            this.lastBasicBlock = label;
            this.currentBasicBlock = label;
            label.frame = new AsmFrame(label);
        } else if (this.compute == 3) {
            if (this.currentBasicBlock == null) {
                this.currentBasicBlock = label;
            } else {
                this.currentBasicBlock.frame.owner = label;
            }
        } else if (this.compute == 1) {
            if (this.currentBasicBlock != null) {
                this.currentBasicBlock.outputStackMax = (short)this.maxRelativeStackSize;
                this.addSuccessorToCurrentBasicBlock(this.relativeStackSize, label);
            }
            this.currentBasicBlock = label;
            this.relativeStackSize = 0;
            this.maxRelativeStackSize = 0;
            if (this.lastBasicBlock != null) {
                this.lastBasicBlock.nextBasicBlock = label;
            }
            this.lastBasicBlock = label;
        } else if (this.compute == 2 && this.currentBasicBlock == null) {
            this.currentBasicBlock = label;
        }
    }

    public void visitLdcInsn(Object constant) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol asmSymbol = this.asmSymbolTable.addConstant(constant);
        int constantIndex = asmSymbol.index;
        char firstDescriptorChar;
        boolean isLongOrDouble = asmSymbol.tag == 5 || asmSymbol.tag == 6 || asmSymbol.tag == 17 && ((firstDescriptorChar = asmSymbol.value.charAt(0)) == 'J' || firstDescriptorChar == 'D');
        if (isLongOrDouble) {
            this.code.put12(20, constantIndex);
        } else if (constantIndex >= 256) {
            this.code.put12(19, constantIndex);
        } else {
            this.code.put11(18, constantIndex);
        }
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(18, 0, asmSymbol, this.asmSymbolTable);
            } else {
                int size = this.relativeStackSize + (isLongOrDouble ? 2 : 1);
                if (size > this.maxRelativeStackSize) {
                    this.maxRelativeStackSize = size;
                }
                this.relativeStackSize = size;
            }
        }
    }

    public void visitIincInsn(int varIndex, int increment) {
        this.lastBytecodeOffset = this.code.length;
        if (varIndex > 255 || increment > 127 || increment < -128) {
            this.code.appendByte(196).put12(132, varIndex).putShort(increment);
        } else {
            this.code.appendByte(132).put11(varIndex, increment);
        }
        if (this.currentBasicBlock != null && (this.compute == 4 || this.compute == 3)) {
            this.currentBasicBlock.frame.execute(132, varIndex, null, null);
        }
        if (this.compute != 0) {
            int currentMaxLocals = varIndex + 1;
            if (currentMaxLocals > this.maxLocals) {
                this.maxLocals = currentMaxLocals;
            }
        }
    }

    public void visitTableSwitchInsn(int min, int max, AsmLabel defaultLabel, AsmLabel ... labels) {
        this.lastBytecodeOffset = this.code.length;
        this.code.appendByte(170).putByteArray((byte[])null, 0, (4 - this.code.length % 4) % 4);
        defaultLabel.put(this.code, this.lastBytecodeOffset, true);
        this.code.putInt(min).putInt(max);
        for (AsmLabel label : labels) {
            label.put(this.code, this.lastBytecodeOffset, true);
        }
        this.visitSwitchInsn(defaultLabel, labels);
    }

    public void visitLookupSwitchInsn(AsmLabel defaultLabel, int[] keys, AsmLabel[] labels) {
        this.lastBytecodeOffset = this.code.length;
        this.code.appendByte(171).putByteArray((byte[])null, 0, (4 - this.code.length % 4) % 4);
        defaultLabel.put(this.code, this.lastBytecodeOffset, true);
        this.code.putInt(labels.length);
        for (int j = 0; j < labels.length; ++j) {
            this.code.putInt(keys[j]);
            labels[j].put(this.code, this.lastBytecodeOffset, true);
        }
        this.visitSwitchInsn(defaultLabel, labels);
    }

    private void visitSwitchInsn(AsmLabel defaultLabel, AsmLabel[] labels) {
        if (this.currentBasicBlock != null) {
            if (this.compute == 4) {
                this.currentBasicBlock.frame.execute(171, 0, null, null);
                this.addSuccessorToCurrentBasicBlock(0, defaultLabel);
                defaultLabel.getCanonicalInstance().flags = (short)(defaultLabel.getCanonicalInstance().flags | 2);
                int labelCount = labels.length;
                for (int j = 0; j < labelCount; ++j) {
                    AsmLabel label = labels[j];
                    this.addSuccessorToCurrentBasicBlock(0, label);
                    label.getCanonicalInstance().flags = (short)(label.getCanonicalInstance().flags | 2);
                }
            } else if (this.compute == 1) {
                --this.relativeStackSize;
                this.addSuccessorToCurrentBasicBlock(this.relativeStackSize, defaultLabel);
                int caseLabelCount = labels.length;
                for (int j = 0; j < caseLabelCount; ++j) {
                    AsmLabel caseLabel = labels[j];
                    this.addSuccessorToCurrentBasicBlock(this.relativeStackSize, caseLabel);
                }
            }
            this.endCurrentBasicBlockWithNoSuccessor();
        }
    }

    public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
        this.lastBytecodeOffset = this.code.length;
        AsmSymbol asmSymbol = this.asmSymbolTable.addConstantUtf8Reference(7, descriptor);
        this.code.put12(197, asmSymbol.index).appendByte(numDimensions);
        if (this.currentBasicBlock != null) {
            if (this.compute == 4 || this.compute == 3) {
                this.currentBasicBlock.frame.execute(197, numDimensions, asmSymbol, this.asmSymbolTable);
            } else {
                this.relativeStackSize += 1 - numDimensions;
            }
        }
    }

    public AsmAnnotationVisitor visitInsnAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (visible) {
            this.lastCodeRuntimeVisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef & 0xFF0000FF | this.lastBytecodeOffset << 8, asmTypePath, descriptor, this.lastCodeRuntimeVisibleTypeAnnotation);
            return this.lastCodeRuntimeVisibleTypeAnnotation;
        }
        this.lastCodeRuntimeInvisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef & 0xFF0000FF | this.lastBytecodeOffset << 8, asmTypePath, descriptor, this.lastCodeRuntimeInvisibleTypeAnnotation);
        return this.lastCodeRuntimeInvisibleTypeAnnotation;
    }

    public void visitTryCatchBlock(AsmLabel start, AsmLabel end, AsmLabel handler, String type) {
        AsmHandler newHandler = new AsmHandler(start, end, handler, type != null ? this.asmSymbolTable.addConstantClass(type).index : 0, type);
        if (this.firstHandler == null) {
            this.firstHandler = newHandler;
        } else {
            this.lastHandler.nextHandler = newHandler;
        }
        this.lastHandler = newHandler;
    }

    public AsmAnnotationVisitor visitTryCatchAnnotation(int typeRef, AsmTypePath asmTypePath, String descriptor, boolean visible) {
        if (visible) {
            this.lastCodeRuntimeVisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef, asmTypePath, descriptor, this.lastCodeRuntimeVisibleTypeAnnotation);
            return this.lastCodeRuntimeVisibleTypeAnnotation;
        }
        this.lastCodeRuntimeInvisibleTypeAnnotation = AsmAnnotationWriter.create(this.asmSymbolTable, typeRef, asmTypePath, descriptor, this.lastCodeRuntimeInvisibleTypeAnnotation);
        return this.lastCodeRuntimeInvisibleTypeAnnotation;
    }

    public void visitLocalVariable(String name, String descriptor, String signature, AsmLabel start, AsmLabel end, int index) {
        if (signature != null) {
            if (this.localVariableTypeTable == null) {
                this.localVariableTypeTable = new AsmByteVector();
            }
            ++this.localVariableTypeTableLength;
            this.localVariableTypeTable.putShort(start.bytecodeOffset).putShort(end.bytecodeOffset - start.bytecodeOffset).putShort(this.asmSymbolTable.addConstantUtf8(name)).putShort(this.asmSymbolTable.addConstantUtf8(signature)).putShort(index);
        }
        if (this.localVariableTable == null) {
            this.localVariableTable = new AsmByteVector();
        }
        ++this.localVariableTableLength;
        this.localVariableTable.putShort(start.bytecodeOffset).putShort(end.bytecodeOffset - start.bytecodeOffset).putShort(this.asmSymbolTable.addConstantUtf8(name)).putShort(this.asmSymbolTable.addConstantUtf8(descriptor)).putShort(index);
        if (this.compute != 0) {
            char firstDescriptorChar = descriptor.charAt(0);
            int currentMaxLocals = index + (firstDescriptorChar == 'J' || firstDescriptorChar == 'D' ? 2 : 1);
            if (currentMaxLocals > this.maxLocals) {
                this.maxLocals = currentMaxLocals;
            }
        }
    }

    public AsmAnnotationVisitor visitLocalVariableAnnotation(int typeRef, AsmTypePath asmTypePath, AsmLabel[] start, AsmLabel[] end, int[] indices, String descriptor, boolean visible) {
        AsmByteVector typeAnnotation = new AsmByteVector();
        typeAnnotation.appendByte(typeRef >>> 24).putShort(start.length);
        for (int i = 0; i < start.length; ++i) {
            typeAnnotation.putShort(start[i].bytecodeOffset).putShort(end[i].bytecodeOffset - start[i].bytecodeOffset).putShort(indices[i]);
        }
        AsmTypePath.put(asmTypePath, typeAnnotation);
        typeAnnotation.putShort(this.asmSymbolTable.addConstantUtf8(descriptor)).putShort(0);
        if (visible) {
            this.lastCodeRuntimeVisibleTypeAnnotation = new AsmAnnotationWriter(this.asmSymbolTable, true, typeAnnotation, this.lastCodeRuntimeVisibleTypeAnnotation);
            return this.lastCodeRuntimeVisibleTypeAnnotation;
        }
        this.lastCodeRuntimeInvisibleTypeAnnotation = new AsmAnnotationWriter(this.asmSymbolTable, true, typeAnnotation, this.lastCodeRuntimeInvisibleTypeAnnotation);
        return this.lastCodeRuntimeInvisibleTypeAnnotation;
    }

    public void visitLineNumber(int line, AsmLabel start) {
        if (this.lineNumberTable == null) {
            this.lineNumberTable = new AsmByteVector();
        }
        ++this.lineNumberTableLength;
        this.lineNumberTable.putShort(start.bytecodeOffset);
        this.lineNumberTable.putShort(line);
    }

    public void visitMaxs(int maxStack, int maxLocals) {
        if (this.compute == 4) {
            AsmHandler listNode = this.firstHandler;
            AsmLabel basicBlock;
            while (listNode != null) {
                String catchTypeName = listNode.catchTypeDescriptor == null ? "java/lang/Throwable" : listNode.catchTypeDescriptor;
                int catchType = AsmFrame.getAbstractTypeFromInternalName(this.asmSymbolTable, catchTypeName);
                AsmLabel handlerBlock = listNode.handlerPc.getCanonicalInstance();
                handlerBlock.flags = (short)(handlerBlock.flags | 2);
                basicBlock = listNode.startPc.getCanonicalInstance();
                AsmLabel handlerRangeEnd = listNode.endPc.getCanonicalInstance();
                while (basicBlock != handlerRangeEnd) {
                    basicBlock.outgoingEdges = new AsmEdge(catchType, handlerBlock, basicBlock.outgoingEdges);
                    basicBlock = basicBlock.nextBasicBlock;
                }
                listNode = listNode.nextHandler;
            }
            AsmFrame frame = this.firstBasicBlock.frame;
            frame.setInputFrameFromDescriptor(this.asmSymbolTable, this.accessFlags, this.descriptor, this.maxLocals);
            frame.accept(this);
            AsmLabel listOfBlocksToProcess = this.firstBasicBlock;
            this.firstBasicBlock.nextListElement = AsmLabel.EMPTY_LIST;
            int maxStackSize = 0;
            while (listOfBlocksToProcess != AsmLabel.EMPTY_LIST) {
                basicBlock = listOfBlocksToProcess;
                listOfBlocksToProcess = listOfBlocksToProcess.nextListElement;
                basicBlock.nextListElement = null;
                basicBlock.flags = (short)(basicBlock.flags | 8);
                int blockMaxStackSize = basicBlock.frame.inputStack.length + basicBlock.outputStackMax;
                if (blockMaxStackSize > maxStackSize) {
                    maxStackSize = blockMaxStackSize;
                }
                AsmEdge asmEdge = basicBlock.outgoingEdges;
                while (asmEdge != null) {
                    AsmLabel successorBlock = asmEdge.successor.getCanonicalInstance();
                    boolean successorBlockChanged = basicBlock.frame.merge(this.asmSymbolTable, successorBlock.frame, asmEdge.info);
                    if (successorBlockChanged && successorBlock.nextListElement == null) {
                        successorBlock.nextListElement = listOfBlocksToProcess;
                        listOfBlocksToProcess = successorBlock;
                    }
                    asmEdge = asmEdge.nextEdge;
                }
            }
            basicBlock = this.firstBasicBlock;
            while (basicBlock != null) {
                if ((basicBlock.flags & 0xA) == 10) {
                    basicBlock.frame.accept(this);
                }
                AsmLabel nextBlock = basicBlock.nextBasicBlock;
                int startOffset = basicBlock.bytecodeOffset;
                int endOffset = (nextBlock == null ? this.code.length : nextBlock.bytecodeOffset) - 1;
                if ((basicBlock.flags & 8) == 0 && endOffset >= startOffset) {
                    for (int fillIndex = startOffset; fillIndex < endOffset; ++fillIndex) {
                        this.code.data[fillIndex] = 0;
                    }
                    this.code.data[endOffset] = -65;
                    int frameIndex = this.visitFrameStart(startOffset, 0, 1);
                    this.currentFrame[frameIndex] = AsmFrame.getAbstractTypeFromInternalName(this.asmSymbolTable, "java/lang/Throwable");
                    this.visitFrameEnd();
                    this.firstHandler = AsmHandler.removeRange(this.firstHandler, basicBlock, nextBlock);
                    maxStackSize = Math.max(maxStackSize, 1);
                }
                basicBlock = basicBlock.nextBasicBlock;
            }
            this.maxStack = maxStackSize;
        } else if (this.compute == 1) {
            AsmHandler handlerNode = this.firstHandler;
            AsmLabel rangeBlock;
            AsmLabel blockCursor;
            while (handlerNode != null) {
                AsmLabel handlerTarget = handlerNode.handlerPc;
                rangeBlock = handlerNode.startPc;
                blockCursor = handlerNode.endPc;
                while (rangeBlock != blockCursor) {
                    if ((rangeBlock.flags & 0x10) == 0) {
                        rangeBlock.outgoingEdges = new AsmEdge(Integer.MAX_VALUE, handlerTarget, rangeBlock.outgoingEdges);
                    } else {
                        rangeBlock.outgoingEdges.nextEdge.nextEdge = new AsmEdge(Integer.MAX_VALUE, handlerTarget, rangeBlock.outgoingEdges.nextEdge.nextEdge);
                    }
                    rangeBlock = rangeBlock.nextBasicBlock;
                }
                handlerNode = handlerNode.nextHandler;
            }
            if (this.hasSubroutines) {
                short numSubroutines = 1;
                this.firstBasicBlock.markSubroutine(numSubroutines);
                AsmLabel jsrTarget;
                for (short currentSubroutine = 1; currentSubroutine <= numSubroutines; currentSubroutine = (short)(currentSubroutine + 1)) {
                    blockCursor = this.firstBasicBlock;
                    while (blockCursor != null) {
                        if ((blockCursor.flags & 0x10) != 0 && blockCursor.subroutineId == currentSubroutine) {
                            jsrTarget = blockCursor.outgoingEdges.nextEdge.successor;
                            if (jsrTarget.subroutineId == 0) {
                                numSubroutines = (short)(numSubroutines + 1);
                                jsrTarget.markSubroutine(numSubroutines);
                            }
                        }
                        blockCursor = blockCursor.nextBasicBlock;
                    }
                }
                rangeBlock = this.firstBasicBlock;
                while (rangeBlock != null) {
                    if ((rangeBlock.flags & 0x10) != 0) {
                        blockCursor = rangeBlock.outgoingEdges.nextEdge.successor;
                        AsmLabel asmLabel = rangeBlock;
                        AsmLabel blocksToProcess = blockCursor;
                        blockCursor = AsmLabel.EMPTY_LIST;
                        asmLabel.nextListElement = AsmLabel.EMPTY_LIST;
                        while (blocksToProcess != AsmLabel.EMPTY_LIST) {
                            jsrTarget = blocksToProcess;
                            blocksToProcess = jsrTarget.nextListElement;
                            jsrTarget.nextListElement = blockCursor;
                            blockCursor = jsrTarget;
                            if ((jsrTarget.flags & 0x40) != 0 && jsrTarget.subroutineId != asmLabel.subroutineId) {
                                jsrTarget.outgoingEdges = new AsmEdge(jsrTarget.outputStackSize, asmLabel.outgoingEdges.successor, jsrTarget.outgoingEdges);
                            }
                            blocksToProcess = jsrTarget.pushSuccessors(blocksToProcess);
                        }
                        while (blockCursor != AsmLabel.EMPTY_LIST) {
                            jsrTarget = blockCursor.nextListElement;
                            blockCursor.nextListElement = null;
                            blockCursor = jsrTarget;
                        }
                    }
                    rangeBlock = rangeBlock.nextBasicBlock;
                }
            }
            AsmLabel pendingBlocks = this.firstBasicBlock;
            this.firstBasicBlock.nextListElement = AsmLabel.EMPTY_LIST;
            int computedMaxStack = this.maxStack;
            while (pendingBlocks != AsmLabel.EMPTY_LIST) {
                blockCursor = pendingBlocks;
                pendingBlocks = pendingBlocks.nextListElement;
                short inputStackTop = blockCursor.inputStackSize;
                int blockMaxStack = inputStackTop + blockCursor.outputStackMax;
                if (blockMaxStack > computedMaxStack) {
                    computedMaxStack = blockMaxStack;
                }
                AsmEdge asmEdge = blockCursor.outgoingEdges;
                if ((blockCursor.flags & 0x10) != 0) {
                    asmEdge = asmEdge.nextEdge;
                }
                while (asmEdge != null) {
                    AsmLabel successor = asmEdge.successor;
                    if (successor.nextListElement == null) {
                        successor.inputStackSize = (short)(asmEdge.info == Integer.MAX_VALUE ? 1 : inputStackTop + asmEdge.info);
                        successor.nextListElement = pendingBlocks;
                        pendingBlocks = successor;
                    }
                    asmEdge = asmEdge.nextEdge;
                }
            }
            this.maxStack = computedMaxStack;
        } else if (this.compute == 2) {
            this.maxStack = this.maxRelativeStackSize;
        } else {
            this.maxStack = maxStack;
            this.maxLocals = maxLocals;
        }
    }

    public void visitEnd() {
    }

    private void addSuccessorToCurrentBasicBlock(int info, AsmLabel successor) {
        this.currentBasicBlock.outgoingEdges = new AsmEdge(info, successor, this.currentBasicBlock.outgoingEdges);
    }

    private void endCurrentBasicBlockWithNoSuccessor() {
        if (this.compute == 4) {
            AsmLabel nextBasicBlock = new AsmLabel();
            nextBasicBlock.frame = new AsmFrame(nextBasicBlock);
            nextBasicBlock.resolve(this.code.data, this.code.length);
            this.lastBasicBlock.nextBasicBlock = nextBasicBlock;
            this.lastBasicBlock = nextBasicBlock;
            this.currentBasicBlock = null;
        } else if (this.compute == 1) {
            this.currentBasicBlock.outputStackMax = (short)this.maxRelativeStackSize;
            this.currentBasicBlock = null;
        }
    }

     int visitFrameStart(int offset, int numLocal, int numStack) {
        int frameLength = numLocal + 3 + numStack;
        if (this.currentFrame == null || this.currentFrame.length < frameLength) {
            this.currentFrame = new int[frameLength];
        }
        this.currentFrame[0] = offset;
        this.currentFrame[1] = numLocal;
        this.currentFrame[2] = numStack;
        return 3;
    }

     void visitFrameEnd() {
        if (this.previousFrame != null) {
            if (this.stackMapTableEntries == null) {
                this.stackMapTableEntries = new AsmByteVector();
            }
            this.putFrame();
            ++this.stackMapTableNumberOfEntries;
        }
        this.previousFrame = this.currentFrame;
        this.currentFrame = null;
    }

    private void putFrame() {
        int numLocal = this.currentFrame[1];
        int numStack = this.currentFrame[2];
        if (this.asmSymbolTable.majorVersion < 50) {
            this.stackMapTableEntries.putShort(this.currentFrame[0]).putShort(numLocal);
            this.putAbstractTypes(3, numLocal + 3);
            this.stackMapTableEntries.putShort(numStack);
            this.putAbstractTypes(numLocal + 3, numLocal + 3 + numStack);
            return;
        }
        int offsetDelta = this.stackMapTableNumberOfEntries == 0 ? this.currentFrame[0] : this.currentFrame[0] - this.previousFrame[0] - 1;
        int previousNumLocal = this.previousFrame[1];
        int localsDelta = numLocal - previousNumLocal;
        int frameType = 255;
        if (numStack == 0) {
            switch (localsDelta) {
                case -3: 
                case -2: 
                case -1:
                    frameType = 248;
                    break;
                case 0:
                    frameType = offsetDelta < 64 ? 0 : 251;
                    break;
                case 1: 
                case 2: 
                case 3:
                    frameType = 252;
                    break;
            }
        } else if (localsDelta == 0 && numStack == 1) {
            frameType = offsetDelta < 63 ? 64 : 247;
        }
        if (frameType != 255) {
            int frameIndex = 3;
            for (int j = 0; j < previousNumLocal && j < numLocal; ++j) {
                if (this.currentFrame[frameIndex] != this.previousFrame[frameIndex]) {
                    frameType = 255;
                    break;
                }
                ++frameIndex;
            }
        }
        switch (frameType) {
            case 0:
                this.stackMapTableEntries.appendByte(offsetDelta);
                break;
            case 64:
                this.stackMapTableEntries.appendByte(offsetDelta + 64);
                this.putAbstractTypes(numLocal + 3, numLocal + 4);
                break;
            case 247:
                this.stackMapTableEntries.appendByte(247).putShort(offsetDelta);
                this.putAbstractTypes(numLocal + 3, numLocal + 4);
                break;
            case 251:
                this.stackMapTableEntries.appendByte(251).putShort(offsetDelta);
                break;
            case 248:
                this.stackMapTableEntries.appendByte(localsDelta + 251).putShort(offsetDelta);
                break;
            case 252:
                this.stackMapTableEntries.appendByte(localsDelta + 251).putShort(offsetDelta);
                this.putAbstractTypes(previousNumLocal + 3, numLocal + 3);
                break;
            default:
                this.stackMapTableEntries.appendByte(255).putShort(offsetDelta).putShort(numLocal);
                this.putAbstractTypes(3, numLocal + 3);
                this.stackMapTableEntries.putShort(numStack);
                this.putAbstractTypes(numLocal + 3, numLocal + 3 + numStack);
        }
    }

    private void putAbstractTypes(int start, int end) {
        for (int i = start; i < end; ++i) {
            AsmFrame.putAbstractType(this.asmSymbolTable, this.currentFrame[i], this.stackMapTableEntries);
        }
    }

    private void putFrameType(Object type) {
        if (type instanceof Integer) {
            this.stackMapTableEntries.appendByte((Integer)type);
        } else if (type instanceof String) {
            String internalName = (String)type;
            this.stackMapTableEntries.appendByte(7).putShort(this.asmSymbolTable.addConstantUtf8Reference(7, internalName).index);
        } else {
            this.stackMapTableEntries.appendByte(8).putShort(((AsmLabel)type).bytecodeOffset);
        }
    }
}

