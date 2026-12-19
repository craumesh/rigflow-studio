package com.ownProject.rigflow.editor.lib.asm;

public final class AsmClassWriter extends AsmClassVisitor {
    private int version;
    private final AsmSymbolTable symbolTable;
    private int accessFlags;
    private int thisClass;
    private int superClass;
    private int interfaceCount;
    private int[] interfaceIndices;
    private AsmFieldWriter firstField;
    private AsmFieldWriter lastField;
    private AsmMethodWriter firstMethod;
    private AsmMethodWriter lastMethod;
    private int numberOfInnerClasses;
    private AsmByteVector innerClasses;
    private int enclosingClassIndex;
    private int enclosingMethodIndex;
    private int signatureIndex;
    private int sourceFileIndex;
    private AsmByteVector debugExtension;
    private AsmAnnotationWriter lastRuntimeVisibleAnnotation;
    private AsmAnnotationWriter lastRuntimeInvisibleAnnotation;
    private AsmAnnotationWriter lastRuntimeVisibleTypeAnnotation;
    private AsmAnnotationWriter lastRuntimeInvisibleTypeAnnotation;
    private AsmModuleWriter moduleWriter;
    private int nestHostClassIndex;
    private int numberOfNestMemberClasses;
    private AsmByteVector nestMemberClasses;
    private AsmAttribute firstAttribute;
    private int compute;

    public AsmClassWriter(int flags) {
        this(null, flags);
    }

    private AsmClassWriter(AsmClassReader classReader, int flags) {
        super(458752);
        this.symbolTable = classReader == null ? new AsmSymbolTable(this) : new AsmSymbolTable(this, classReader);
        this.compute = (flags & 2) != 0 ? 4 : ((flags & 1) != 0 ? 1 : 0);
    }

    public void visit(int classVersion, int access, String name, String signature, String superName, String[] interfaces) {
        this.version = classVersion;
        this.accessFlags = access;
        this.symbolTable.majorVersion = classVersion & 0xFFFF;
        this.symbolTable.className = name;
        this.thisClass = this.symbolTable.addConstantUtf8Reference(7, name).index;
        if (signature != null) {
            this.signatureIndex = this.symbolTable.addConstantUtf8(signature);
        }
        if (superName != null) {
            this.superClass = this.symbolTable.addConstantUtf8Reference(7, superName).index;
        }
        if (interfaces != null && interfaces.length > 0) {
            this.interfaceCount = interfaces.length;
            this.interfaceIndices = new int[this.interfaceCount];
            for (int j = 0; j < this.interfaceCount; ++j) {
                this.interfaceIndices[j] = this.symbolTable.addConstantUtf8Reference(7, interfaces[j]).index;
            }
        }
        if (this.compute == 1 && (classVersion & 0xFFFF) >= 51) {
            this.compute = 2;
        }
    }

    public void visitSource(String file, String debug) {
        if (file != null) {
            this.sourceFileIndex = this.symbolTable.addConstantUtf8(file);
        }
        if (debug != null) {
            this.debugExtension = new AsmByteVector().encodeUtf8(debug, 0, Integer.MAX_VALUE);
        }
    }

    public AsmModuleVisitor visitModule(String name, int access, String moduleVersion) {
        this.moduleWriter = new AsmModuleWriter(this.symbolTable, this.symbolTable.addConstantModule(name).index, access, moduleVersion == null ? 0 : this.symbolTable.addConstantUtf8(moduleVersion));
        return this.moduleWriter;
    }

    public void visitNestHost(String nestHost) {
        this.nestHostClassIndex = this.symbolTable.addConstantUtf8Reference(7, nestHost).index;
    }

    public void visitOuterClass(String owner, String name, String descriptor) {
        this.enclosingClassIndex = this.symbolTable.addConstantUtf8Reference(7, owner).index;
        if (name != null && descriptor != null) {
            this.enclosingMethodIndex = this.symbolTable.addConstantNameAndType(name, descriptor);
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

    public void visitNestMember(String nestMember) {
        if (this.nestMemberClasses == null) {
            this.nestMemberClasses = new AsmByteVector();
        }
        ++this.numberOfNestMemberClasses;
        this.nestMemberClasses.putShort(this.symbolTable.addConstantUtf8Reference(7, nestMember).index);
    }

    public void visitInnerClass(String name, String outerName, String innerName, int access) {
        if (this.innerClasses == null) {
            this.innerClasses = new AsmByteVector();
        }
        AsmSymbol nameSymbol = this.symbolTable.addConstantUtf8Reference(7, name);
        if (nameSymbol.info == 0) {
            ++this.numberOfInnerClasses;
            this.innerClasses.putShort(nameSymbol.index);
            this.innerClasses.putShort(outerName == null ? 0 : this.symbolTable.addConstantUtf8Reference(7, outerName).index);
            this.innerClasses.putShort(innerName == null ? 0 : this.symbolTable.addConstantUtf8(innerName));
            this.innerClasses.putShort(access);
            nameSymbol.info = this.numberOfInnerClasses;
        }
    }

    public AsmFieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        AsmFieldWriter fieldWriter = new AsmFieldWriter(this.symbolTable, access, name, descriptor, signature, value);
        if (this.firstField == null) {
            this.firstField = fieldWriter;
        } else {
            this.lastField.delegate = fieldWriter;
        }
        this.lastField = fieldWriter;
        return this.lastField;
    }

    public AsmMethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        AsmMethodWriter methodWriter = new AsmMethodWriter(this.symbolTable, access, name, descriptor, signature, exceptions, this.compute);
        if (this.firstMethod == null) {
            this.firstMethod = methodWriter;
        } else {
            this.lastMethod.mv = methodWriter;
        }
        this.lastMethod = methodWriter;
        return this.lastMethod;
    }

    public void visitEnd() {
    }

    public byte[] toByteArray() {
        while (true) {
            int size = 24 + 2 * this.interfaceCount;
            int fieldsCount = 0;
            AsmFieldWriter fieldWriter = this.firstField;
            while (fieldWriter != null) {
                ++fieldsCount;
                int fieldInfoSize = 8;
                if (fieldWriter.constantValueIndex != 0) {
                    fieldWriter.symbolTable.addConstantUtf8("ConstantValue");
                    fieldInfoSize += 8;
                }
                fieldInfoSize += AsmAttribute.computeAttributesSize(fieldWriter.symbolTable, fieldWriter.accessFlags, fieldWriter.signatureIndex);
                fieldInfoSize += AsmAnnotationWriter.computeAnnotationsSize(fieldWriter.lastRuntimeVisibleAnnotation, fieldWriter.lastRuntimeInvisibleAnnotation, fieldWriter.lastRuntimeVisibleTypeAnnotation, fieldWriter.lastRuntimeInvisibleTypeAnnotation);
                if (fieldWriter.firstAttribute != null) {
                    fieldInfoSize += fieldWriter.firstAttribute.computeAttributesSize(fieldWriter.symbolTable);
                }
                size += fieldInfoSize;
                fieldWriter = (AsmFieldWriter)fieldWriter.delegate;
            }
            int methodsCount = 0;
            AsmMethodWriter methodWriter = this.firstMethod;
            while (methodWriter != null) {
                ++methodsCount;
                int methodInfoSize;
                if (methodWriter.sourceOffset != 0) {
                    methodInfoSize = 6 + methodWriter.sourceLength;
                } else {
                    methodInfoSize = 8;
                    if (methodWriter.code.length > 0) {
                        if (methodWriter.code.length > 65535) {
                            throw new AsmMethodTooLargeException(methodWriter.asmSymbolTable.className, methodWriter.name, methodWriter.descriptor, methodWriter.code.length);
                        }
                        methodWriter.asmSymbolTable.addConstantUtf8("Code");
                        methodInfoSize += 16 + methodWriter.code.length + AsmHandler.getExceptionTableSize(methodWriter.firstHandler);
                        if (methodWriter.stackMapTableEntries != null) {
                            boolean useStackMapTable = methodWriter.asmSymbolTable.majorVersion >= 50;
                            methodWriter.asmSymbolTable.addConstantUtf8(useStackMapTable ? "StackMapTable" : "StackMap");
                            methodInfoSize += 8 + methodWriter.stackMapTableEntries.length;
                        }
                        if (methodWriter.lineNumberTable != null) {
                            methodWriter.asmSymbolTable.addConstantUtf8("LineNumberTable");
                            methodInfoSize += 8 + methodWriter.lineNumberTable.length;
                        }
                        if (methodWriter.localVariableTable != null) {
                            methodWriter.asmSymbolTable.addConstantUtf8("LocalVariableTable");
                            methodInfoSize += 8 + methodWriter.localVariableTable.length;
                        }
                        if (methodWriter.localVariableTypeTable != null) {
                            methodWriter.asmSymbolTable.addConstantUtf8("LocalVariableTypeTable");
                            methodInfoSize += 8 + methodWriter.localVariableTypeTable.length;
                        }
                        if (methodWriter.lastCodeRuntimeVisibleTypeAnnotation != null) {
                            methodInfoSize += methodWriter.lastCodeRuntimeVisibleTypeAnnotation.computeAnnotationsSize("RuntimeVisibleTypeAnnotations");
                        }
                        if (methodWriter.lastCodeRuntimeInvisibleTypeAnnotation != null) {
                            methodInfoSize += methodWriter.lastCodeRuntimeInvisibleTypeAnnotation.computeAnnotationsSize("RuntimeInvisibleTypeAnnotations");
                        }
                        if (methodWriter.firstCodeAttribute != null) {
                            methodInfoSize += methodWriter.firstCodeAttribute.computeAttributesSize(methodWriter.asmSymbolTable, methodWriter.code.data, methodWriter.code.length, methodWriter.maxStack, methodWriter.maxLocals);
                        }
                    }
                    if (methodWriter.numberOfExceptions > 0) {
                        methodWriter.asmSymbolTable.addConstantUtf8("Exceptions");
                        methodInfoSize += 8 + 2 * methodWriter.numberOfExceptions;
                    }
                    methodInfoSize += AsmAttribute.computeAttributesSize(methodWriter.asmSymbolTable, methodWriter.accessFlags, methodWriter.signatureIndex);
                    methodInfoSize += AsmAnnotationWriter.computeAnnotationsSize(methodWriter.lastRuntimeVisibleAnnotation, methodWriter.lastRuntimeInvisibleAnnotation, methodWriter.lastRuntimeVisibleTypeAnnotation, methodWriter.lastRuntimeInvisibleTypeAnnotation);
                    if (methodWriter.lastRuntimeVisibleParameterAnnotations != null) {
                        methodInfoSize += AsmAnnotationWriter.computeParameterAnnotationsSize("RuntimeVisibleParameterAnnotations", methodWriter.lastRuntimeVisibleParameterAnnotations, methodWriter.visibleAnnotableParameterCount == 0 ? methodWriter.lastRuntimeVisibleParameterAnnotations.length : methodWriter.visibleAnnotableParameterCount);
                    }
                    if (methodWriter.lastRuntimeInvisibleParameterAnnotations != null) {
                        methodInfoSize += AsmAnnotationWriter.computeParameterAnnotationsSize("RuntimeInvisibleParameterAnnotations", methodWriter.lastRuntimeInvisibleParameterAnnotations, methodWriter.invisibleAnnotableParameterCount == 0 ? methodWriter.lastRuntimeInvisibleParameterAnnotations.length : methodWriter.invisibleAnnotableParameterCount);
                    }
                    if (methodWriter.defaultValue != null) {
                        methodWriter.asmSymbolTable.addConstantUtf8("AnnotationDefault");
                        methodInfoSize += 6 + methodWriter.defaultValue.length;
                    }
                    if (methodWriter.parameters != null) {
                        methodWriter.asmSymbolTable.addConstantUtf8("MethodParameters");
                        methodInfoSize += 7 + methodWriter.parameters.length;
                    }
                    if (methodWriter.firstAttribute != null) {
                        methodInfoSize += methodWriter.firstAttribute.computeAttributesSize(methodWriter.asmSymbolTable);
                    }
                }
                size += methodInfoSize;
                methodWriter = (AsmMethodWriter)methodWriter.mv;
            }
            int attributesCount = 0;
            if (this.innerClasses != null) {
                ++attributesCount;
                size += 8 + this.innerClasses.length;
                this.symbolTable.addConstantUtf8("InnerClasses");
            }
            if (this.enclosingClassIndex != 0) {
                ++attributesCount;
                size += 10;
                this.symbolTable.addConstantUtf8("EnclosingMethod");
            }
            if ((this.accessFlags & 0x1000) != 0 && (this.version & 0xFFFF) < 49) {
                ++attributesCount;
                size += 6;
                this.symbolTable.addConstantUtf8("Synthetic");
            }
            if (this.signatureIndex != 0) {
                ++attributesCount;
                size += 8;
                this.symbolTable.addConstantUtf8("Signature");
            }
            if (this.sourceFileIndex != 0) {
                ++attributesCount;
                size += 8;
                this.symbolTable.addConstantUtf8("SourceFile");
            }
            if (this.debugExtension != null) {
                ++attributesCount;
                size += 6 + this.debugExtension.length;
                this.symbolTable.addConstantUtf8("SourceDebugExtension");
            }
            if ((this.accessFlags & 0x20000) != 0) {
                ++attributesCount;
                size += 6;
                this.symbolTable.addConstantUtf8("Deprecated");
            }
            if (this.lastRuntimeVisibleAnnotation != null) {
                ++attributesCount;
                size += this.lastRuntimeVisibleAnnotation.computeAnnotationsSize("RuntimeVisibleAnnotations");
            }
            if (this.lastRuntimeInvisibleAnnotation != null) {
                ++attributesCount;
                size += this.lastRuntimeInvisibleAnnotation.computeAnnotationsSize("RuntimeInvisibleAnnotations");
            }
            if (this.lastRuntimeVisibleTypeAnnotation != null) {
                ++attributesCount;
                size += this.lastRuntimeVisibleTypeAnnotation.computeAnnotationsSize("RuntimeVisibleTypeAnnotations");
            }
            if (this.lastRuntimeInvisibleTypeAnnotation != null) {
                ++attributesCount;
                size += this.lastRuntimeInvisibleTypeAnnotation.computeAnnotationsSize("RuntimeInvisibleTypeAnnotations");
            }
            if (this.symbolTable.computeBootstrapMethodsSize() > 0) {
                ++attributesCount;
                size += this.symbolTable.computeBootstrapMethodsSize();
            }
            if (this.moduleWriter != null) {
                AsmModuleWriter moduleWriter = this.moduleWriter;
                attributesCount += 1 + (moduleWriter.packageCount > 0 ? 1 : 0) + (moduleWriter.mainClassIndex > 0 ? 1 : 0);
                moduleWriter.asmSymbolTable.addConstantUtf8("Module");
                int moduleAttributesSize = 22 + moduleWriter.requires.length + moduleWriter.exports.length + moduleWriter.opens.length + moduleWriter.usesIndex.length + moduleWriter.provides.length;
                if (moduleWriter.packageCount > 0) {
                    moduleWriter.asmSymbolTable.addConstantUtf8("ModulePackages");
                    moduleAttributesSize += 8 + moduleWriter.packageIndex.length;
                }
                if (moduleWriter.mainClassIndex > 0) {
                    moduleWriter.asmSymbolTable.addConstantUtf8("ModuleMainClass");
                    moduleAttributesSize += 8;
                }
                size += moduleAttributesSize;
            }
            if (this.nestHostClassIndex != 0) {
                ++attributesCount;
                size += 8;
                this.symbolTable.addConstantUtf8("NestHost");
            }
            if (this.nestMemberClasses != null) {
                ++attributesCount;
                size += 8 + this.nestMemberClasses.length;
                this.symbolTable.addConstantUtf8("NestMembers");
            }
            if (this.firstAttribute != null) {
                attributesCount += this.firstAttribute.getAttributeCount();
                size += this.firstAttribute.computeAttributesSize(this.symbolTable);
            }
            size += this.symbolTable.constantPool.length;
            int constantPoolCount = this.symbolTable.constantPoolCount;
            if (constantPoolCount > 65535) {
                throw new AsmClassTooLargeException(this.symbolTable.className, constantPoolCount);
            }
            AsmByteVector result = new AsmByteVector(size);
            result.putInt(-889275714).putInt(this.version);
            result.putShort(this.symbolTable.constantPoolCount).putByteArray(this.symbolTable.constantPool.data, 0, this.symbolTable.constantPool.length);
            int mask = (this.version & 0xFFFF) < 49 ? 4096 : 0;
            result.putShort(this.accessFlags & ~mask).putShort(this.thisClass).putShort(this.superClass);
            result.putShort(this.interfaceCount);
            for (int i = 0; i < this.interfaceCount; ++i) {
                result.putShort(this.interfaceIndices[i]);
            }
            result.putShort(fieldsCount);
            fieldWriter = this.firstField;
            while (fieldWriter != null) {
                boolean useSyntheticAttribute = fieldWriter.symbolTable.majorVersion < 49;
                int fieldMask = useSyntheticAttribute ? 4096 : 0;
                result.putShort(fieldWriter.accessFlags & ~fieldMask).putShort(fieldWriter.nameIndex).putShort(fieldWriter.descriptorIndex);
                int fieldAttributesCount = 0;
                if (fieldWriter.constantValueIndex != 0) {
                    ++fieldAttributesCount;
                }
                if ((fieldWriter.accessFlags & 0x1000) != 0 && useSyntheticAttribute) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.signatureIndex != 0) {
                    ++fieldAttributesCount;
                }
                if ((fieldWriter.accessFlags & 0x20000) != 0) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.lastRuntimeVisibleAnnotation != null) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.lastRuntimeInvisibleAnnotation != null) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.lastRuntimeVisibleTypeAnnotation != null) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.lastRuntimeInvisibleTypeAnnotation != null) {
                    ++fieldAttributesCount;
                }
                if (fieldWriter.firstAttribute != null) {
                    fieldAttributesCount += fieldWriter.firstAttribute.getAttributeCount();
                }
                result.putShort(fieldAttributesCount);
                if (fieldWriter.constantValueIndex != 0) {
                    result.putShort(fieldWriter.symbolTable.addConstantUtf8("ConstantValue")).putInt(2).putShort(fieldWriter.constantValueIndex);
                }
                AsmAttribute.putAttributes(fieldWriter.symbolTable, fieldWriter.accessFlags, fieldWriter.signatureIndex, result);
                AsmAnnotationWriter.putAnnotations(fieldWriter.symbolTable, fieldWriter.lastRuntimeVisibleAnnotation, fieldWriter.lastRuntimeInvisibleAnnotation, fieldWriter.lastRuntimeVisibleTypeAnnotation, fieldWriter.lastRuntimeInvisibleTypeAnnotation, result);
                if (fieldWriter.firstAttribute != null) {
                    fieldWriter.firstAttribute.putAttributes(fieldWriter.symbolTable, result);
                }
                fieldWriter = (AsmFieldWriter)fieldWriter.delegate;
            }
            result.putShort(methodsCount);
            boolean hasFrames = false;
            boolean hasAsmInstructions = false;
            methodWriter = this.firstMethod;
            while (methodWriter != null) {
                hasFrames |= methodWriter.stackMapTableNumberOfEntries > 0;
                hasAsmInstructions |= methodWriter.hasAsmInstructions;
                boolean needsSyntheticAttribute = methodWriter.asmSymbolTable.majorVersion < 49;
                int methodMask = needsSyntheticAttribute ? 4096 : 0;
                result.putShort(methodWriter.accessFlags & ~methodMask).putShort(methodWriter.nameIndex).putShort(methodWriter.descriptorIndex);
                if (methodWriter.sourceOffset != 0) {
                    result.putByteArray(methodWriter.asmSymbolTable.asmClassReader.classFileBuffer, methodWriter.sourceOffset, methodWriter.sourceLength);
                } else {
                    int methodAttributesCount = 0;
                    if (methodWriter.code.length > 0) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.numberOfExceptions > 0) {
                        ++methodAttributesCount;
                    }
                    if ((methodWriter.accessFlags & 0x1000) != 0 && needsSyntheticAttribute) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.signatureIndex != 0) {
                        ++methodAttributesCount;
                    }
                    if ((methodWriter.accessFlags & 0x20000) != 0) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeVisibleAnnotation != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeInvisibleAnnotation != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeVisibleParameterAnnotations != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeInvisibleParameterAnnotations != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeVisibleTypeAnnotation != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.lastRuntimeInvisibleTypeAnnotation != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.defaultValue != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.parameters != null) {
                        ++methodAttributesCount;
                    }
                    if (methodWriter.firstAttribute != null) {
                        methodAttributesCount += methodWriter.firstAttribute.getAttributeCount();
                    }
                    result.putShort(methodAttributesCount);
                    if (methodWriter.code.length > 0) {
                        int codeAttributeSize = 10 + methodWriter.code.length + AsmHandler.getExceptionTableSize(methodWriter.firstHandler);
                        int codeAttributesCount = 0;
                        if (methodWriter.stackMapTableEntries != null) {
                            codeAttributeSize += 8 + methodWriter.stackMapTableEntries.length;
                            ++codeAttributesCount;
                        }
                        if (methodWriter.lineNumberTable != null) {
                            codeAttributeSize += 8 + methodWriter.lineNumberTable.length;
                            ++codeAttributesCount;
                        }
                        if (methodWriter.localVariableTable != null) {
                            codeAttributeSize += 8 + methodWriter.localVariableTable.length;
                            ++codeAttributesCount;
                        }
                        if (methodWriter.localVariableTypeTable != null) {
                            codeAttributeSize += 8 + methodWriter.localVariableTypeTable.length;
                            ++codeAttributesCount;
                        }
                        if (methodWriter.lastCodeRuntimeVisibleTypeAnnotation != null) {
                            codeAttributeSize += methodWriter.lastCodeRuntimeVisibleTypeAnnotation.computeAnnotationsSize("RuntimeVisibleTypeAnnotations");
                            ++codeAttributesCount;
                        }
                        if (methodWriter.lastCodeRuntimeInvisibleTypeAnnotation != null) {
                            codeAttributeSize += methodWriter.lastCodeRuntimeInvisibleTypeAnnotation.computeAnnotationsSize("RuntimeInvisibleTypeAnnotations");
                            ++codeAttributesCount;
                        }
                        if (methodWriter.firstCodeAttribute != null) {
                            codeAttributeSize += methodWriter.firstCodeAttribute.computeAttributesSize(methodWriter.asmSymbolTable, methodWriter.code.data, methodWriter.code.length, methodWriter.maxStack, methodWriter.maxLocals);
                            codeAttributesCount += methodWriter.firstCodeAttribute.getAttributeCount();
                        }
                        result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("Code")).putInt(codeAttributeSize).putShort(methodWriter.maxStack).putShort(methodWriter.maxLocals).putInt(methodWriter.code.length).putByteArray(methodWriter.code.data, 0, methodWriter.code.length);
                        AsmHandler firstHandler = methodWriter.firstHandler;
                        result.putShort(AsmHandler.getExceptionTableLength(firstHandler));
                        for (AsmHandler handler = firstHandler; handler != null; handler = handler.nextHandler) {
                            result.putShort(handler.startPc.bytecodeOffset).putShort(handler.endPc.bytecodeOffset).putShort(handler.handlerPc.bytecodeOffset).putShort(handler.catchType);
                        }
                        result.putShort(codeAttributesCount);
                        if (methodWriter.stackMapTableEntries != null) {
                            boolean useStackMapTable = methodWriter.asmSymbolTable.majorVersion >= 50;
                            result.putShort(methodWriter.asmSymbolTable.addConstantUtf8(useStackMapTable ? "StackMapTable" : "StackMap")).putInt(2 + methodWriter.stackMapTableEntries.length).putShort(methodWriter.stackMapTableNumberOfEntries).putByteArray(methodWriter.stackMapTableEntries.data, 0, methodWriter.stackMapTableEntries.length);
                        }
                        if (methodWriter.lineNumberTable != null) {
                            result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("LineNumberTable")).putInt(2 + methodWriter.lineNumberTable.length).putShort(methodWriter.lineNumberTableLength).putByteArray(methodWriter.lineNumberTable.data, 0, methodWriter.lineNumberTable.length);
                        }
                        if (methodWriter.localVariableTable != null) {
                            result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("LocalVariableTable")).putInt(2 + methodWriter.localVariableTable.length).putShort(methodWriter.localVariableTableLength).putByteArray(methodWriter.localVariableTable.data, 0, methodWriter.localVariableTable.length);
                        }
                        if (methodWriter.localVariableTypeTable != null) {
                            result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("LocalVariableTypeTable")).putInt(2 + methodWriter.localVariableTypeTable.length).putShort(methodWriter.localVariableTypeTableLength).putByteArray(methodWriter.localVariableTypeTable.data, 0, methodWriter.localVariableTypeTable.length);
                        }
                        if (methodWriter.lastCodeRuntimeVisibleTypeAnnotation != null) {
                            methodWriter.lastCodeRuntimeVisibleTypeAnnotation.putAnnotations(methodWriter.asmSymbolTable.addConstantUtf8("RuntimeVisibleTypeAnnotations"), result);
                        }
                        if (methodWriter.lastCodeRuntimeInvisibleTypeAnnotation != null) {
                            methodWriter.lastCodeRuntimeInvisibleTypeAnnotation.putAnnotations(methodWriter.asmSymbolTable.addConstantUtf8("RuntimeInvisibleTypeAnnotations"), result);
                        }
                        if (methodWriter.firstCodeAttribute != null) {
                            methodWriter.firstCodeAttribute.putAttributes(methodWriter.asmSymbolTable, methodWriter.code.data, methodWriter.code.length, methodWriter.maxStack, methodWriter.maxLocals, result);
                        }
                    }
                    if (methodWriter.numberOfExceptions > 0) {
                        result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("Exceptions")).putInt(2 + 2 * methodWriter.numberOfExceptions).putShort(methodWriter.numberOfExceptions);
                        for (int exceptionIndex : methodWriter.exceptionIndexTable) {
                            result.putShort(exceptionIndex);
                        }
                    }
                    AsmAttribute.putAttributes(methodWriter.asmSymbolTable, methodWriter.accessFlags, methodWriter.signatureIndex, result);
                    AsmAnnotationWriter.putAnnotations(methodWriter.asmSymbolTable, methodWriter.lastRuntimeVisibleAnnotation, methodWriter.lastRuntimeInvisibleAnnotation, methodWriter.lastRuntimeVisibleTypeAnnotation, methodWriter.lastRuntimeInvisibleTypeAnnotation, result);
                    if (methodWriter.lastRuntimeVisibleParameterAnnotations != null) {
                        AsmAnnotationWriter.putParameterAnnotations(methodWriter.asmSymbolTable.addConstantUtf8("RuntimeVisibleParameterAnnotations"), methodWriter.lastRuntimeVisibleParameterAnnotations, methodWriter.visibleAnnotableParameterCount == 0 ? methodWriter.lastRuntimeVisibleParameterAnnotations.length : methodWriter.visibleAnnotableParameterCount, result);
                    }
                    if (methodWriter.lastRuntimeInvisibleParameterAnnotations != null) {
                        AsmAnnotationWriter.putParameterAnnotations(methodWriter.asmSymbolTable.addConstantUtf8("RuntimeInvisibleParameterAnnotations"), methodWriter.lastRuntimeInvisibleParameterAnnotations, methodWriter.invisibleAnnotableParameterCount == 0 ? methodWriter.lastRuntimeInvisibleParameterAnnotations.length : methodWriter.invisibleAnnotableParameterCount, result);
                    }
                    if (methodWriter.defaultValue != null) {
                        result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("AnnotationDefault")).putInt(methodWriter.defaultValue.length).putByteArray(methodWriter.defaultValue.data, 0, methodWriter.defaultValue.length);
                    }
                    if (methodWriter.parameters != null) {
                        result.putShort(methodWriter.asmSymbolTable.addConstantUtf8("MethodParameters")).putInt(1 + methodWriter.parameters.length).appendByte(methodWriter.parametersCount).putByteArray(methodWriter.parameters.data, 0, methodWriter.parameters.length);
                    }
                    if (methodWriter.firstAttribute != null) {
                        methodWriter.firstAttribute.putAttributes(methodWriter.asmSymbolTable, result);
                    }
                }
                methodWriter = (AsmMethodWriter)methodWriter.mv;
            }
            result.putShort(attributesCount);
            if (this.innerClasses != null) {
                result.putShort(this.symbolTable.addConstantUtf8("InnerClasses")).putInt(this.innerClasses.length + 2).putShort(this.numberOfInnerClasses).putByteArray(this.innerClasses.data, 0, this.innerClasses.length);
            }
            if (this.enclosingClassIndex != 0) {
                result.putShort(this.symbolTable.addConstantUtf8("EnclosingMethod")).putInt(4).putShort(this.enclosingClassIndex).putShort(this.enclosingMethodIndex);
            }
            if ((this.accessFlags & 0x1000) != 0 && (this.version & 0xFFFF) < 49) {
                result.putShort(this.symbolTable.addConstantUtf8("Synthetic")).putInt(0);
            }
            if (this.signatureIndex != 0) {
                result.putShort(this.symbolTable.addConstantUtf8("Signature")).putInt(2).putShort(this.signatureIndex);
            }
            if (this.sourceFileIndex != 0) {
                result.putShort(this.symbolTable.addConstantUtf8("SourceFile")).putInt(2).putShort(this.sourceFileIndex);
            }
            if (this.debugExtension != null) {
                int debugExtensionLength = this.debugExtension.length;
                result.putShort(this.symbolTable.addConstantUtf8("SourceDebugExtension")).putInt(debugExtensionLength).putByteArray(this.debugExtension.data, 0, debugExtensionLength);
            }
            if ((this.accessFlags & 0x20000) != 0) {
                result.putShort(this.symbolTable.addConstantUtf8("Deprecated")).putInt(0);
            }
            AsmAnnotationWriter.putAnnotations(this.symbolTable, this.lastRuntimeVisibleAnnotation, this.lastRuntimeInvisibleAnnotation, this.lastRuntimeVisibleTypeAnnotation, this.lastRuntimeInvisibleTypeAnnotation, result);
            AsmSymbolTable symbolTable = this.symbolTable;
            if (symbolTable.bootstrapMethods != null) {
                result.putShort(symbolTable.addConstantUtf8("BootstrapMethods")).putInt(symbolTable.bootstrapMethods.length + 2).putShort(symbolTable.bootstrapMethodCount).putByteArray(symbolTable.bootstrapMethods.data, 0, symbolTable.bootstrapMethods.length);
            }
            if (this.moduleWriter != null) {
                AsmModuleWriter moduleWriter = this.moduleWriter;
                int moduleAttributeLength = 16 + moduleWriter.requires.length + moduleWriter.exports.length + moduleWriter.opens.length + moduleWriter.usesIndex.length + moduleWriter.provides.length;
                result.putShort(moduleWriter.asmSymbolTable.addConstantUtf8("Module")).putInt(moduleAttributeLength).putShort(moduleWriter.moduleNameIndex).putShort(moduleWriter.moduleFlags).putShort(moduleWriter.moduleVersionIndex).putShort(moduleWriter.requiresCount).putByteArray(moduleWriter.requires.data, 0, moduleWriter.requires.length).putShort(moduleWriter.exportsCount).putByteArray(moduleWriter.exports.data, 0, moduleWriter.exports.length).putShort(moduleWriter.opensCount).putByteArray(moduleWriter.opens.data, 0, moduleWriter.opens.length).putShort(moduleWriter.usesCount).putByteArray(moduleWriter.usesIndex.data, 0, moduleWriter.usesIndex.length).putShort(moduleWriter.providesCount).putByteArray(moduleWriter.provides.data, 0, moduleWriter.provides.length);
                if (moduleWriter.packageCount > 0) {
                    result.putShort(moduleWriter.asmSymbolTable.addConstantUtf8("ModulePackages")).putInt(2 + moduleWriter.packageIndex.length).putShort(moduleWriter.packageCount).putByteArray(moduleWriter.packageIndex.data, 0, moduleWriter.packageIndex.length);
                }
                if (moduleWriter.mainClassIndex > 0) {
                    result.putShort(moduleWriter.asmSymbolTable.addConstantUtf8("ModuleMainClass")).putInt(2).putShort(moduleWriter.mainClassIndex);
                }
            }
            if (this.nestHostClassIndex != 0) {
                result.putShort(this.symbolTable.addConstantUtf8("NestHost")).putInt(2).putShort(this.nestHostClassIndex);
            }
            if (this.nestMemberClasses != null) {
                result.putShort(this.symbolTable.addConstantUtf8("NestMembers")).putInt(this.nestMemberClasses.length + 2).putShort(this.numberOfNestMemberClasses).putByteArray(this.nestMemberClasses.data, 0, this.nestMemberClasses.length);
            }
            if (this.firstAttribute != null) {
                this.firstAttribute.putAttributes(this.symbolTable, result);
            }
            if (!hasAsmInstructions) {
                return result.data;
            }
            // Replace the ASM specific instructions: read the class back with them expanded and write it again.
            byte[] classFile = result.data;
            AsmAttributeSet attributePrototypes = new AsmAttributeSet();
            attributePrototypes.addAttributes(this.firstAttribute);
            for (AsmFieldWriter prototypeFieldWriter = this.firstField; prototypeFieldWriter != null; prototypeFieldWriter = (AsmFieldWriter)prototypeFieldWriter.delegate) {
                attributePrototypes.addAttributes(prototypeFieldWriter.firstAttribute);
            }
            for (AsmMethodWriter prototypeMethodWriter = this.firstMethod; prototypeMethodWriter != null; prototypeMethodWriter = (AsmMethodWriter)prototypeMethodWriter.mv) {
                attributePrototypes.addAttributes(prototypeMethodWriter.firstAttribute);
                attributePrototypes.addAttributes(prototypeMethodWriter.firstCodeAttribute);
            }
            AsmAttribute[] attributes = new AsmAttribute[attributePrototypes.size];
            System.arraycopy(attributePrototypes.data, 0, attributes, 0, attributePrototypes.size);
            this.firstField = null;
            this.lastField = null;
            this.firstMethod = null;
            this.lastMethod = null;
            this.lastRuntimeVisibleAnnotation = null;
            this.lastRuntimeInvisibleAnnotation = null;
            this.lastRuntimeVisibleTypeAnnotation = null;
            this.lastRuntimeInvisibleTypeAnnotation = null;
            this.moduleWriter = null;
            this.nestHostClassIndex = 0;
            this.numberOfNestMemberClasses = 0;
            this.nestMemberClasses = null;
            this.firstAttribute = null;
            this.compute = hasFrames ? 3 : 0;
            new AsmClassReader(classFile, 0, false).accept(this, attributes, (hasFrames ? 8 : 0) | 0x100);
        }
    }

    protected String getCommonSuperClass(String type1, String type2) {
        ClassLoader classLoader = this.getClass().getClassLoader();
        Class<?> class1;
        try {
            class1 = Class.forName(type1.replace('/', '.'), false, classLoader);
        }
        catch (ClassNotFoundException e) {
            throw new TypeNotPresentException(type1, e);
        }
        Class<?> class2;
        try {
            class2 = Class.forName(type2.replace('/', '.'), false, classLoader);
        }
        catch (ClassNotFoundException e) {
            throw new TypeNotPresentException(type2, e);
        }
        if (class1.isAssignableFrom(class2)) {
            return type1;
        }
        if (class2.isAssignableFrom(class1)) {
            return type2;
        }
        if (class1.isInterface() || class2.isInterface()) {
            return "java/lang/Object";
        }
        do {
            class1 = class1.getSuperclass();
        } while (!class1.isAssignableFrom(class2));
        return class1.getName().replace('.', '/');
    }

    public static final class AsmClassTooLargeException extends IndexOutOfBoundsException {

        public AsmClassTooLargeException(String className, int constantPoolCount) {
            super("Class too large: " + className);
        }
    }

    public static final class AsmMethodTooLargeException extends IndexOutOfBoundsException {

        public AsmMethodTooLargeException(String owner, String name, String descriptor, int size) {
            super("Method too large: " + owner + "." + name + " " + descriptor);
        }
    }
}
