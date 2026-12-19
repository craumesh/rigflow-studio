package com.ownProject.rigflow.editor.lib.asm;

public final class AsmClassReader {
    @Deprecated
    private byte[] legacyBuffer;
    final byte[] classFileBuffer;
    final int[] cpInfoOffsets;
    private final String[] constantUtf8Values;
    private final AsmConstantDynamic[] constantDynamicValues;
    private final int[] bootstrapMethodOffsets;
    final int maxStringLength;
    public final int header;

    AsmClassReader(byte[] classFileBuffer, int classFileOffset, boolean checkClassVersion) {
        int constantPoolCount = checkClassVersion ? 1 : 0;
        this.classFileBuffer = classFileBuffer;
        this.legacyBuffer = classFileBuffer;
        if ((constantPoolCount != 0) && (this.readShort(classFileOffset + 6) > 57)) {
            throw new IllegalArgumentException("Unsupported class file major version " + this.readShort(classFileOffset + 6));
        }
        constantPoolCount = this.readUnsignedShort(classFileOffset + 8);
        this.cpInfoOffsets = new int[constantPoolCount];
        this.constantUtf8Values = new String[constantPoolCount];
        int currentCpInfoIndex = 1;
        classFileOffset += 10;
        int currentMaxStringLength = 0;
        boolean hasBootstrapMethods = false;
        boolean hasConstantDynamic = false;
        while (currentCpInfoIndex < constantPoolCount) {
            this.cpInfoOffsets[currentCpInfoIndex++] = classFileOffset + 1;
            int cpInfoSize;
            switch (classFileBuffer[classFileOffset]) {
                case 3: 
                case 4: 
                case 9: 
                case 10: 
                case 11: 
                case 12:
                    cpInfoSize = 5;
                    break;
                case 17:
                    cpInfoSize = 5;
                    hasBootstrapMethods = true;
                    hasConstantDynamic = true;
                    break;
                case 18:
                    cpInfoSize = 5;
                    hasBootstrapMethods = true;
                    break;
                case 5: 
                case 6:
                    cpInfoSize = 9;
                    ++currentCpInfoIndex;
                    break;
                case 1:
                    cpInfoSize = 3 + this.readUnsignedShort(classFileOffset + 1);
                    if (cpInfoSize <= currentMaxStringLength) break;
                    currentMaxStringLength = cpInfoSize;
                    break;
                case 15:
                    cpInfoSize = 4;
                    break;
                case 7: 
                case 8: 
                case 16: 
                case 19: 
                case 20:
                    cpInfoSize = 3;
                    break;
                default:
                    throw new IllegalArgumentException();
            }
            classFileOffset += cpInfoSize;
        }
        this.maxStringLength = currentMaxStringLength;
        this.header = classFileOffset;
        this.constantDynamicValues = hasConstantDynamic ? new AsmConstantDynamic[constantPoolCount] : null;
        this.bootstrapMethodOffsets = hasBootstrapMethods ? this.readBootstrapMethodsAttribute(currentMaxStringLength) : null;
    }

    public void accept(AsmClassVisitor classVisitor, AsmAttribute[] attributePrototypes, int parsingOptions) {
        AsmContext context = new AsmContext();
        context.attributePrototypes = attributePrototypes;
        context.parsingOptions = parsingOptions;
        context.charBuffer = new char[this.maxStringLength];
        char[] charBuffer = context.charBuffer;
        int currentOffset = this.header;
        int accessFlags = this.readUnsignedShort(currentOffset);
        String thisClass = this.readStringish(currentOffset + 2, charBuffer);
        String superClass = this.readStringish(currentOffset + 4, charBuffer);
        String[] interfaces = new String[this.readUnsignedShort(currentOffset + 6)];
        currentOffset += 8;
        for (int i = 0; i < interfaces.length; ++i) {
            interfaces[i] = this.readStringish(currentOffset, charBuffer);
            currentOffset += 2;
        }
        int innerClassesOffset = 0;
        int enclosingMethodOffset = 0;
        String signature = null;
        String sourceFile = null;
        String sourceDebugExtension = null;
        int runtimeVisibleAnnotationsOffset = 0;
        int runtimeInvisibleAnnotationsOffset = 0;
        int runtimeVisibleTypeAnnotationsOffset = 0;
        int runtimeInvisibleTypeAnnotationsOffset = 0;
        int moduleOffset = 0;
        int modulePackagesOffset = 0;
        String moduleMainClass = null;
        String nestHostClass = null;
        int nestMembersOffset = 0;
        AsmAttribute attributes = null;
        int currentAttributeOffset = this.getFirstAttributeOffset();
        for (int attributesCount = this.readUnsignedShort(currentAttributeOffset - 2); attributesCount > 0; --attributesCount) {
            String attributeName = this.readUTF8(currentAttributeOffset, charBuffer);
            int attributeLength = this.readIntValue(currentAttributeOffset + 2);
            currentAttributeOffset += 6;
            if ("SourceFile".equals(attributeName)) {
                sourceFile = this.readUTF8(currentAttributeOffset, charBuffer);
            } else if ("InnerClasses".equals(attributeName)) {
                innerClassesOffset = currentAttributeOffset;
            } else if ("EnclosingMethod".equals(attributeName)) {
                enclosingMethodOffset = currentAttributeOffset;
            } else if ("NestHost".equals(attributeName)) {
                nestHostClass = this.readStringish(currentAttributeOffset, charBuffer);
            } else if ("NestMembers".equals(attributeName)) {
                nestMembersOffset = currentAttributeOffset;
            } else if ("Signature".equals(attributeName)) {
                signature = this.readUTF8(currentAttributeOffset, charBuffer);
            } else if ("RuntimeVisibleAnnotations".equals(attributeName)) {
                runtimeVisibleAnnotationsOffset = currentAttributeOffset;
            } else if ("RuntimeVisibleTypeAnnotations".equals(attributeName)) {
                runtimeVisibleTypeAnnotationsOffset = currentAttributeOffset;
            } else if ("Deprecated".equals(attributeName)) {
                accessFlags |= 131072;
            } else if ("Synthetic".equals(attributeName)) {
                accessFlags |= 4096;
            } else if ("SourceDebugExtension".equals(attributeName)) {
                sourceDebugExtension = this.createString(currentAttributeOffset, attributeLength, new char[attributeLength]);
            } else if ("RuntimeInvisibleAnnotations".equals(attributeName)) {
                runtimeInvisibleAnnotationsOffset = currentAttributeOffset;
            } else if ("RuntimeInvisibleTypeAnnotations".equals(attributeName)) {
                runtimeInvisibleTypeAnnotationsOffset = currentAttributeOffset;
            } else if ("Module".equals(attributeName)) {
                moduleOffset = currentAttributeOffset;
            } else if ("ModuleMainClass".equals(attributeName)) {
                moduleMainClass = this.readStringish(currentAttributeOffset, charBuffer);
            } else if ("ModulePackages".equals(attributeName)) {
                modulePackagesOffset = currentAttributeOffset;
            } else if (!"BootstrapMethods".equals(attributeName)) {
                AsmAttribute attribute = this.readAttribute(attributePrototypes, attributeName, currentAttributeOffset, attributeLength, charBuffer, -1, null);
                attribute.nextAttribute = attributes;
                attributes = attribute;
            }
            currentAttributeOffset += attributeLength;
        }
        classVisitor.visit(this.readIntValue(this.cpInfoOffsets[1] - 7), accessFlags, thisClass, signature, superClass, interfaces);
        if ((parsingOptions & 2) == 0 && (sourceFile != null || sourceDebugExtension != null)) {
            classVisitor.visitSource(sourceFile, sourceDebugExtension);
        }
        if (moduleOffset != 0) {
            int moduleCurrentOffset = moduleOffset;
            String moduleName = this.readStringish(moduleCurrentOffset, charBuffer);
            int moduleFlags = this.readUnsignedShort(moduleCurrentOffset + 2);
            String moduleVersion = this.readUTF8(moduleCurrentOffset + 4, charBuffer);
            moduleCurrentOffset += 6;
            AsmModuleVisitor moduleVisitor = classVisitor.visitModule(moduleName, moduleFlags, moduleVersion);
            if (moduleVisitor != null) {
                if (moduleMainClass != null) {
                    moduleVisitor.visitMainClass(moduleMainClass);
                }
                if (modulePackagesOffset != 0) {
                    int packageCount = this.readUnsignedShort(modulePackagesOffset);
                    int currentPackageOffset = modulePackagesOffset + 2;
                    while (packageCount-- > 0) {
                        moduleVisitor.visitPackage(this.readStringish(currentPackageOffset, charBuffer));
                        currentPackageOffset += 2;
                    }
                }
                int requiresCount = this.readUnsignedShort(moduleCurrentOffset);
                moduleCurrentOffset += 2;
                while (requiresCount-- > 0) {
                    String requires = this.readStringish(moduleCurrentOffset, charBuffer);
                    int requiresFlags = this.readUnsignedShort(moduleCurrentOffset + 2);
                    String requiresVersion = this.readUTF8(moduleCurrentOffset + 4, charBuffer);
                    moduleCurrentOffset += 6;
                    moduleVisitor.visitRequire(requires, requiresFlags, requiresVersion);
                }
                int exportsCount = this.readUnsignedShort(moduleCurrentOffset);
                moduleCurrentOffset += 2;
                while (exportsCount-- > 0) {
                    String exportsPackage = this.readStringish(moduleCurrentOffset, charBuffer);
                    int exportsFlags = this.readUnsignedShort(moduleCurrentOffset + 2);
                    int exportsToCount = this.readUnsignedShort(moduleCurrentOffset + 4);
                    moduleCurrentOffset += 6;
                    String[] exportsTo = null;
                    if (exportsToCount != 0) {
                        exportsTo = new String[exportsToCount];
                        for (int i = 0; i < exportsToCount; ++i) {
                            exportsTo[i] = this.readStringish(moduleCurrentOffset, charBuffer);
                            moduleCurrentOffset += 2;
                        }
                    }
                    moduleVisitor.visitExport(exportsPackage, exportsFlags, exportsTo);
                }
                int opensCount = this.readUnsignedShort(moduleCurrentOffset);
                moduleCurrentOffset += 2;
                while (opensCount-- > 0) {
                    String opensPackage = this.readStringish(moduleCurrentOffset, charBuffer);
                    int opensFlags = this.readUnsignedShort(moduleCurrentOffset + 2);
                    int opensToCount = this.readUnsignedShort(moduleCurrentOffset + 4);
                    moduleCurrentOffset += 6;
                    String[] opensTo = null;
                    if (opensToCount != 0) {
                        opensTo = new String[opensToCount];
                        for (int i = 0; i < opensToCount; ++i) {
                            opensTo[i] = this.readStringish(moduleCurrentOffset, charBuffer);
                            moduleCurrentOffset += 2;
                        }
                    }
                    moduleVisitor.visitOpen(opensPackage, opensFlags, opensTo);
                }
                int usesCount = this.readUnsignedShort(moduleCurrentOffset);
                moduleCurrentOffset += 2;
                while (usesCount-- > 0) {
                    moduleVisitor.visitUse(this.readStringish(moduleCurrentOffset, charBuffer));
                    moduleCurrentOffset += 2;
                }
                int providesCount = this.readUnsignedShort(moduleCurrentOffset);
                moduleCurrentOffset += 2;
                while (providesCount-- > 0) {
                    String provides = this.readStringish(moduleCurrentOffset, charBuffer);
                    int providesWithCount = this.readUnsignedShort(moduleCurrentOffset + 2);
                    moduleCurrentOffset += 4;
                    String[] providesWith = new String[providesWithCount];
                    for (int i = 0; i < providesWithCount; ++i) {
                        providesWith[i] = this.readStringish(moduleCurrentOffset, charBuffer);
                        moduleCurrentOffset += 2;
                    }
                    moduleVisitor.visitProvide(provides, providesWith);
                }
                moduleVisitor.visitEnd();
            }
        }
        if (nestHostClass != null) {
            classVisitor.visitNestHost(nestHostClass);
        }
        if (enclosingMethodOffset != 0) {
            String enclosingClass = this.readStringish(enclosingMethodOffset, charBuffer);
            int enclosingMethodIndex = this.readUnsignedShort(enclosingMethodOffset + 2);
            String enclosingMethodName = null;
            if (enclosingMethodIndex != 0) {
                enclosingMethodName = this.readUTF8(this.cpInfoOffsets[enclosingMethodIndex], charBuffer);
            }
            String enclosingMethodType = enclosingMethodIndex == 0 ? null : this.readUTF8(this.cpInfoOffsets[enclosingMethodIndex] + 2, charBuffer);
            classVisitor.visitOuterClass(enclosingClass, enclosingMethodName, enclosingMethodType);
        }
        if (runtimeVisibleAnnotationsOffset != 0) {
            int numAnnotations = this.readUnsignedShort(runtimeVisibleAnnotationsOffset);
            int currentAnnotationOffset = runtimeVisibleAnnotationsOffset + 2;
            while (numAnnotations-- > 0) {
                String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                currentAnnotationOffset += 2;
                currentAnnotationOffset = this.readElementValues(classVisitor.visitAnnotation(annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
            }
        }
        if (runtimeInvisibleAnnotationsOffset != 0) {
            int numAnnotations = this.readUnsignedShort(runtimeInvisibleAnnotationsOffset);
            int currentAnnotationOffset = runtimeInvisibleAnnotationsOffset + 2;
            while (numAnnotations-- > 0) {
                String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                currentAnnotationOffset += 2;
                currentAnnotationOffset = this.readElementValues(classVisitor.visitAnnotation(annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
            }
        }
        if (runtimeVisibleTypeAnnotationsOffset != 0) {
            int numAnnotations = this.readUnsignedShort(runtimeVisibleTypeAnnotationsOffset);
            int currentAnnotationOffset = runtimeVisibleTypeAnnotationsOffset + 2;
            while (numAnnotations-- > 0) {
                currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                currentAnnotationOffset += 2;
                currentAnnotationOffset = this.readElementValues(classVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
            }
        }
        if (runtimeInvisibleTypeAnnotationsOffset != 0) {
            int numAnnotations = this.readUnsignedShort(runtimeInvisibleTypeAnnotationsOffset);
            int currentAnnotationOffset = runtimeInvisibleTypeAnnotationsOffset + 2;
            while (numAnnotations-- > 0) {
                currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                currentAnnotationOffset += 2;
                currentAnnotationOffset = this.readElementValues(classVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
            }
        }
        while (attributes != null) {
            AsmAttribute nextAttribute = attributes.nextAttribute;
            attributes.nextAttribute = null;
            classVisitor.visitAttribute(attributes);
            attributes = nextAttribute;
        }
        if (nestMembersOffset != 0) {
            int numberOfNestMembers = this.readUnsignedShort(nestMembersOffset);
            int currentNestMemberOffset = nestMembersOffset + 2;
            while (numberOfNestMembers-- > 0) {
                classVisitor.visitNestMember(this.readStringish(currentNestMemberOffset, charBuffer));
                currentNestMemberOffset += 2;
            }
        }
        if (innerClassesOffset != 0) {
            int numberOfClasses = this.readUnsignedShort(innerClassesOffset);
            int currentClassesOffset = innerClassesOffset + 2;
            while (numberOfClasses-- > 0) {
                String innerClassName = this.readStringish(currentClassesOffset, charBuffer);
                classVisitor.visitInnerClass(innerClassName, this.readStringish(currentClassesOffset + 2, charBuffer), this.readUTF8(currentClassesOffset + 4, charBuffer), this.readUnsignedShort(currentClassesOffset + 6));
                currentClassesOffset += 8;
            }
        }
        int fieldsCount = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        while (fieldsCount-- > 0) {
            int fieldOffset = currentOffset;
            int fieldAccessFlags = this.readUnsignedShort(fieldOffset);
            String fieldName = this.readUTF8(fieldOffset + 2, charBuffer);
            String fieldDescriptor = this.readUTF8(fieldOffset + 4, charBuffer);
            fieldOffset += 6;
            Object constantValue = null;
            String fieldSignature = null;
            int fieldVisibleAnnotationsOffset = 0;
            int fieldInvisibleAnnotationsOffset = 0;
            int fieldVisibleTypeAnnotationsOffset = 0;
            int fieldInvisibleTypeAnnotationsOffset = 0;
            AsmAttribute fieldAttributes = null;
            int fieldAttributesCount = this.readUnsignedShort(fieldOffset);
            fieldOffset += 2;
            while (fieldAttributesCount-- > 0) {
                String fieldAttributeName = this.readUTF8(fieldOffset, charBuffer);
                int fieldAttributeLength = this.readIntValue(fieldOffset + 2);
                fieldOffset += 6;
                if ("ConstantValue".equals(fieldAttributeName)) {
                    int constantValueIndex = this.readUnsignedShort(fieldOffset);
                    constantValue = constantValueIndex == 0 ? null : this.readConst(constantValueIndex, charBuffer);
                } else if ("Signature".equals(fieldAttributeName)) {
                    fieldSignature = this.readUTF8(fieldOffset, charBuffer);
                } else if ("Deprecated".equals(fieldAttributeName)) {
                    fieldAccessFlags |= 131072;
                } else if ("Synthetic".equals(fieldAttributeName)) {
                    fieldAccessFlags |= 4096;
                } else if ("RuntimeVisibleAnnotations".equals(fieldAttributeName)) {
                    fieldVisibleAnnotationsOffset = fieldOffset;
                } else if ("RuntimeVisibleTypeAnnotations".equals(fieldAttributeName)) {
                    fieldVisibleTypeAnnotationsOffset = fieldOffset;
                } else if ("RuntimeInvisibleAnnotations".equals(fieldAttributeName)) {
                    fieldInvisibleAnnotationsOffset = fieldOffset;
                } else if ("RuntimeInvisibleTypeAnnotations".equals(fieldAttributeName)) {
                    fieldInvisibleTypeAnnotationsOffset = fieldOffset;
                } else {
                    AsmAttribute fieldAttribute = this.readAttribute(context.attributePrototypes, fieldAttributeName, fieldOffset, fieldAttributeLength, charBuffer, -1, null);
                    fieldAttribute.nextAttribute = fieldAttributes;
                    fieldAttributes = fieldAttribute;
                }
                fieldOffset += fieldAttributeLength;
            }
            AsmFieldVisitor fieldVisitor = classVisitor.visitField(fieldAccessFlags, fieldName, fieldDescriptor, fieldSignature, constantValue);
            if (fieldVisitor != null) {
                if (fieldVisibleAnnotationsOffset != 0) {
                    int numAnnotations = this.readUnsignedShort(fieldVisibleAnnotationsOffset);
                    int currentAnnotationOffset = fieldVisibleAnnotationsOffset + 2;
                    while (numAnnotations-- > 0) {
                        String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                        currentAnnotationOffset += 2;
                        currentAnnotationOffset = this.readElementValues(fieldVisitor.visitAnnotation(annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
                    }
                }
                if (fieldInvisibleAnnotationsOffset != 0) {
                    int numAnnotations = this.readUnsignedShort(fieldInvisibleAnnotationsOffset);
                    int currentAnnotationOffset = fieldInvisibleAnnotationsOffset + 2;
                    while (numAnnotations-- > 0) {
                        String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                        currentAnnotationOffset += 2;
                        currentAnnotationOffset = this.readElementValues(fieldVisitor.visitAnnotation(annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
                    }
                }
                if (fieldVisibleTypeAnnotationsOffset != 0) {
                    int numAnnotations = this.readUnsignedShort(fieldVisibleTypeAnnotationsOffset);
                    int currentAnnotationOffset = fieldVisibleTypeAnnotationsOffset + 2;
                    while (numAnnotations-- > 0) {
                        currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                        String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                        currentAnnotationOffset += 2;
                        currentAnnotationOffset = this.readElementValues(fieldVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
                    }
                }
                if (fieldInvisibleTypeAnnotationsOffset != 0) {
                    int numAnnotations = this.readUnsignedShort(fieldInvisibleTypeAnnotationsOffset);
                    int currentAnnotationOffset = fieldInvisibleTypeAnnotationsOffset + 2;
                    while (numAnnotations-- > 0) {
                        currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                        String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                        currentAnnotationOffset += 2;
                        currentAnnotationOffset = this.readElementValues(fieldVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
                    }
                }
                while (fieldAttributes != null) {
                    AsmAttribute nextFieldAttribute = fieldAttributes.nextAttribute;
                    fieldAttributes.nextAttribute = null;
                    fieldVisitor.visitAttribute(fieldAttributes);
                    fieldAttributes = nextFieldAttribute;
                }
                fieldVisitor.visitEnd();
            }
            currentOffset = fieldOffset;
        }
        int methodsCount = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        while (methodsCount-- > 0) {
            int methodInfoOffset = currentOffset;
            int methodOffset = methodInfoOffset;
            context.currentMethodAccessFlags = this.readUnsignedShort(methodOffset);
            context.currentMethodName = this.readUTF8(methodOffset + 2, charBuffer);
            context.currentMethodDescriptor = this.readUTF8(methodOffset + 4, charBuffer);
            methodOffset += 6;
            int codeOffset = 0;
            int exceptionsOffset = 0;
            String[] exceptions = null;
            boolean synthetic = false;
            int signatureIndex = 0;
            int methodVisibleAnnotationsOffset = 0;
            int methodInvisibleAnnotationsOffset = 0;
            int visibleParameterAnnotationsOffset = 0;
            int invisibleParameterAnnotationsOffset = 0;
            int methodVisibleTypeAnnotationsOffset = 0;
            int methodInvisibleTypeAnnotationsOffset = 0;
            int annotationDefaultOffset = 0;
            int methodParametersOffset = 0;
            AsmAttribute methodAttributes = null;
            int methodAttributesCount = this.readUnsignedShort(methodOffset);
            methodOffset += 2;
            while (methodAttributesCount-- > 0) {
                String methodAttributeName = this.readUTF8(methodOffset, charBuffer);
                int methodAttributeLength = this.readIntValue(methodOffset + 2);
                methodOffset += 6;
                if ("Code".equals(methodAttributeName)) {
                    if ((context.parsingOptions & 1) == 0) {
                        codeOffset = methodOffset;
                    }
                } else if ("Exceptions".equals(methodAttributeName)) {
                    exceptionsOffset = methodOffset;
                    exceptions = new String[this.readUnsignedShort(exceptionsOffset)];
                    int currentExceptionOffset = exceptionsOffset + 2;
                    for (int i = 0; i < exceptions.length; ++i) {
                        exceptions[i] = this.readStringish(currentExceptionOffset, charBuffer);
                        currentExceptionOffset += 2;
                    }
                } else if ("Signature".equals(methodAttributeName)) {
                    signatureIndex = this.readUnsignedShort(methodOffset);
                } else if ("Deprecated".equals(methodAttributeName)) {
                    context.currentMethodAccessFlags |= 131072;
                } else if ("RuntimeVisibleAnnotations".equals(methodAttributeName)) {
                    methodVisibleAnnotationsOffset = methodOffset;
                } else if ("RuntimeVisibleTypeAnnotations".equals(methodAttributeName)) {
                    methodVisibleTypeAnnotationsOffset = methodOffset;
                } else if ("AnnotationDefault".equals(methodAttributeName)) {
                    annotationDefaultOffset = methodOffset;
                } else if ("Synthetic".equals(methodAttributeName)) {
                    synthetic = true;
                    context.currentMethodAccessFlags |= 4096;
                } else if ("RuntimeInvisibleAnnotations".equals(methodAttributeName)) {
                    methodInvisibleAnnotationsOffset = methodOffset;
                } else if ("RuntimeInvisibleTypeAnnotations".equals(methodAttributeName)) {
                    methodInvisibleTypeAnnotationsOffset = methodOffset;
                } else if ("RuntimeVisibleParameterAnnotations".equals(methodAttributeName)) {
                    visibleParameterAnnotationsOffset = methodOffset;
                } else if ("RuntimeInvisibleParameterAnnotations".equals(methodAttributeName)) {
                    invisibleParameterAnnotationsOffset = methodOffset;
                } else if ("MethodParameters".equals(methodAttributeName)) {
                    methodParametersOffset = methodOffset;
                } else {
                    AsmAttribute methodAttribute = this.readAttribute(context.attributePrototypes, methodAttributeName, methodOffset, methodAttributeLength, charBuffer, -1, null);
                    methodAttribute.nextAttribute = methodAttributes;
                    methodAttributes = methodAttribute;
                }
                methodOffset += methodAttributeLength;
            }
            AsmMethodVisitor methodVisitor = classVisitor.visitMethod(context.currentMethodAccessFlags, context.currentMethodName, context.currentMethodDescriptor, signatureIndex == 0 ? null : this.readUtf(signatureIndex, charBuffer), exceptions);
            if (methodVisitor != null) {
                boolean canCopyMethodAttributes = methodVisitor instanceof AsmMethodWriter;
                AsmMethodWriter methodWriter = null;
                if (canCopyMethodAttributes) {
                    methodWriter = (AsmMethodWriter)methodVisitor;
                    int descriptorIndex = this.readUnsignedShort(methodInfoOffset + 4);
                    boolean deprecated = (context.currentMethodAccessFlags & 131072) != 0;
                    AsmSymbolTable symbolTable = methodWriter.asmSymbolTable;
                    canCopyMethodAttributes = this == symbolTable.asmClassReader && descriptorIndex == methodWriter.descriptorIndex && signatureIndex == methodWriter.signatureIndex && deprecated == ((methodWriter.accessFlags & 131072) != 0);
                }
                if (canCopyMethodAttributes) {
                    AsmSymbolTable symbolTable = methodWriter.asmSymbolTable;
                    boolean needSyntheticAttribute = symbolTable.majorVersion < 49 && (methodWriter.accessFlags & 4096) != 0;
                    canCopyMethodAttributes = synthetic == needSyntheticAttribute;
                }
                if (canCopyMethodAttributes) {
                    if (exceptionsOffset == 0) {
                        canCopyMethodAttributes = methodWriter.numberOfExceptions == 0;
                    } else if (this.readUnsignedShort(exceptionsOffset) == methodWriter.numberOfExceptions) {
                        int currentExceptionOffset = exceptionsOffset + 2;
                        for (int i = 0; i < methodWriter.numberOfExceptions; ++i) {
                            if (this.readUnsignedShort(currentExceptionOffset) != methodWriter.exceptionIndexTable[i]) {
                                canCopyMethodAttributes = false;
                                break;
                            }
                            currentExceptionOffset += 2;
                        }
                    }
                }
                if (canCopyMethodAttributes) {
                    int methodInfoLength = methodOffset - methodInfoOffset;
                    methodWriter.sourceOffset = methodInfoOffset + 6;
                    methodWriter.sourceLength = methodInfoLength - 6;
                } else {
                    if (methodParametersOffset != 0) {
                        int parametersCount = this.readByte(methodParametersOffset);
                        int currentParameterOffset = methodParametersOffset + 1;
                        while (parametersCount-- > 0) {
                            methodVisitor.visitParameter(this.readUTF8(currentParameterOffset, charBuffer), this.readUnsignedShort(currentParameterOffset + 2));
                            currentParameterOffset += 4;
                        }
                    }
                    if (annotationDefaultOffset != 0) {
                        AsmAnnotationVisitor annotationDefaultVisitor = methodVisitor.visitAnnotationDefault();
                        this.readElementValue(annotationDefaultVisitor, annotationDefaultOffset, null, charBuffer);
                        if (annotationDefaultVisitor != null) {
                            annotationDefaultVisitor.visitEnd();
                        }
                    }
                    if (methodVisibleAnnotationsOffset != 0) {
                        int numAnnotations = this.readUnsignedShort(methodVisibleAnnotationsOffset);
                        int currentAnnotationOffset = methodVisibleAnnotationsOffset + 2;
                        while (numAnnotations-- > 0) {
                            String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                            currentAnnotationOffset += 2;
                            currentAnnotationOffset = this.readElementValues(methodVisitor.visitAnnotation(annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
                        }
                    }
                    if (methodInvisibleAnnotationsOffset != 0) {
                        int numAnnotations = this.readUnsignedShort(methodInvisibleAnnotationsOffset);
                        int currentAnnotationOffset = methodInvisibleAnnotationsOffset + 2;
                        while (numAnnotations-- > 0) {
                            String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                            currentAnnotationOffset += 2;
                            currentAnnotationOffset = this.readElementValues(methodVisitor.visitAnnotation(annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
                        }
                    }
                    if (methodVisibleTypeAnnotationsOffset != 0) {
                        int numAnnotations = this.readUnsignedShort(methodVisibleTypeAnnotationsOffset);
                        int currentAnnotationOffset = methodVisibleTypeAnnotationsOffset + 2;
                        while (numAnnotations-- > 0) {
                            currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                            String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                            currentAnnotationOffset += 2;
                            currentAnnotationOffset = this.readElementValues(methodVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, true), currentAnnotationOffset, true, charBuffer);
                        }
                    }
                    if (methodInvisibleTypeAnnotationsOffset != 0) {
                        int numAnnotations = this.readUnsignedShort(methodInvisibleTypeAnnotationsOffset);
                        int currentAnnotationOffset = methodInvisibleTypeAnnotationsOffset + 2;
                        while (numAnnotations-- > 0) {
                            currentAnnotationOffset = this.readTypeAnnotationTarget(context, currentAnnotationOffset);
                            String annotationDescriptor = this.readUTF8(currentAnnotationOffset, charBuffer);
                            currentAnnotationOffset += 2;
                            currentAnnotationOffset = this.readElementValues(methodVisitor.visitTypeAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, false), currentAnnotationOffset, true, charBuffer);
                        }
                    }
                    if (visibleParameterAnnotationsOffset != 0) {
                        this.readParameterAnnotations(methodVisitor, context, visibleParameterAnnotationsOffset, true);
                    }
                    if (invisibleParameterAnnotationsOffset != 0) {
                        this.readParameterAnnotations(methodVisitor, context, invisibleParameterAnnotationsOffset, false);
                    }
                    while (methodAttributes != null) {
                        AsmAttribute nextMethodAttribute = methodAttributes.nextAttribute;
                        methodAttributes.nextAttribute = null;
                        methodVisitor.visitAttribute(methodAttributes);
                        methodAttributes = nextMethodAttribute;
                    }
                    if (codeOffset != 0) {
                        methodVisitor.visitCode();
                        this.readCode(methodVisitor, context, codeOffset);
                    }
                    methodVisitor.visitEnd();
                }
            }
            currentOffset = methodOffset;
        }
        classVisitor.visitEnd();
    }

    private void readCode(AsmMethodVisitor methodVisitor, AsmContext context, int codeOffset) {
        int currentOffset = codeOffset;
        byte[] classBuffer = this.classFileBuffer;
        char[] charBuffer = context.charBuffer;
        int maxStack = this.readUnsignedShort(currentOffset);
        int maxLocals = this.readUnsignedShort(currentOffset + 2);
        int codeLength = this.readIntValue(currentOffset + 4);
        currentOffset += 8;
        int bytecodeStartOffset = currentOffset;
        int bytecodeEndOffset = currentOffset + codeLength;
        context.currentMethodLabels = new AsmLabel[codeLength + 1];
        AsmLabel[] labels = context.currentMethodLabels;
        while (currentOffset < bytecodeEndOffset) {
            int bytecodeOffset = currentOffset - bytecodeStartOffset;
            int scannedOpcode = classBuffer[currentOffset] & 0xFF;
            switch (scannedOpcode) {
                case 0: 
                case 1: 
                case 2: 
                case 3: 
                case 4: 
                case 5: 
                case 6: 
                case 7: 
                case 8: 
                case 9: 
                case 10: 
                case 11: 
                case 12: 
                case 13: 
                case 14: 
                case 15: 
                case 26: 
                case 27: 
                case 28: 
                case 29: 
                case 30: 
                case 31: 
                case 32: 
                case 33: 
                case 34: 
                case 35: 
                case 36: 
                case 37: 
                case 38: 
                case 39: 
                case 40: 
                case 41: 
                case 42: 
                case 43: 
                case 44: 
                case 45: 
                case 46: 
                case 47: 
                case 48: 
                case 49: 
                case 50: 
                case 51: 
                case 52: 
                case 53: 
                case 59: 
                case 60: 
                case 61: 
                case 62: 
                case 63: 
                case 64: 
                case 65: 
                case 66: 
                case 67: 
                case 68: 
                case 69: 
                case 70: 
                case 71: 
                case 72: 
                case 73: 
                case 74: 
                case 75: 
                case 76: 
                case 77: 
                case 78: 
                case 79: 
                case 80: 
                case 81: 
                case 82: 
                case 83: 
                case 84: 
                case 85: 
                case 86: 
                case 87: 
                case 88: 
                case 89: 
                case 90: 
                case 91: 
                case 92: 
                case 93: 
                case 94: 
                case 95: 
                case 96: 
                case 97: 
                case 98: 
                case 99: 
                case 100: 
                case 101: 
                case 102: 
                case 103: 
                case 104: 
                case 105: 
                case 106: 
                case 107: 
                case 108: 
                case 109: 
                case 110: 
                case 111: 
                case 112: 
                case 113: 
                case 114: 
                case 115: 
                case 116: 
                case 117: 
                case 118: 
                case 119: 
                case 120: 
                case 121: 
                case 122: 
                case 123: 
                case 124: 
                case 125: 
                case 126: 
                case 127: 
                case 128: 
                case 129: 
                case 130: 
                case 131: 
                case 133: 
                case 134: 
                case 135: 
                case 136: 
                case 137: 
                case 138: 
                case 139: 
                case 140: 
                case 141: 
                case 142: 
                case 143: 
                case 144: 
                case 145: 
                case 146: 
                case 147: 
                case 148: 
                case 149: 
                case 150: 
                case 151: 
                case 152: 
                case 172: 
                case 173: 
                case 174: 
                case 175: 
                case 176: 
                case 177: 
                case 190: 
                case 191: 
                case 194: 
                case 195:
                    ++currentOffset;
                    continue;
                case 153: 
                case 154: 
                case 155: 
                case 156: 
                case 157: 
                case 158: 
                case 159: 
                case 160: 
                case 161: 
                case 162: 
                case 163: 
                case 164: 
                case 165: 
                case 166: 
                case 167: 
                case 168: 
                case 198: 
                case 199:
                    this.createLabel(bytecodeOffset + this.readShort(currentOffset + 1), labels);
                    currentOffset += 3;
                    continue;
                case 202: 
                case 203: 
                case 204: 
                case 205: 
                case 206: 
                case 207: 
                case 208: 
                case 209: 
                case 210: 
                case 211: 
                case 212: 
                case 213: 
                case 214: 
                case 215: 
                case 216: 
                case 217: 
                case 218: 
                case 219:
                    this.createLabel(bytecodeOffset + this.readUnsignedShort(currentOffset + 1), labels);
                    currentOffset += 3;
                    continue;
                case 200: 
                case 201: 
                case 220:
                    this.createLabel(bytecodeOffset + this.readIntValue(currentOffset + 1), labels);
                    currentOffset += 5;
                    continue;
                case 196:
                    switch (classBuffer[currentOffset + 1] & 0xFF) {
                        case 21: 
                        case 22: 
                        case 23: 
                        case 24: 
                        case 25: 
                        case 54: 
                        case 55: 
                        case 56: 
                        case 57: 
                        case 58: 
                        case 169:
                            currentOffset += 4;
                            continue;
                        case 132:
                            currentOffset += 6;
                            continue;
                    }
                    throw new IllegalArgumentException();
                case 170:
                    currentOffset += 4 - (bytecodeOffset & 3);
                    this.createLabel(bytecodeOffset + this.readIntValue(currentOffset), labels);
                    int numTableEntries = this.readIntValue(currentOffset + 8) - this.readIntValue(currentOffset + 4) + 1;
                    currentOffset += 12;
                    while (numTableEntries-- > 0) {
                        this.createLabel(bytecodeOffset + this.readIntValue(currentOffset), labels);
                        currentOffset += 4;
                    }
                    continue;
                case 171:
                    currentOffset += 4 - (bytecodeOffset & 3);
                    this.createLabel(bytecodeOffset + this.readIntValue(currentOffset), labels);
                    int numSwitchCases = this.readIntValue(currentOffset + 4);
                    currentOffset += 8;
                    while (numSwitchCases-- > 0) {
                        this.createLabel(bytecodeOffset + this.readIntValue(currentOffset + 4), labels);
                        currentOffset += 8;
                    }
                    continue;
                case 16: 
                case 18: 
                case 21: 
                case 22: 
                case 23: 
                case 24: 
                case 25: 
                case 54: 
                case 55: 
                case 56: 
                case 57: 
                case 58: 
                case 169: 
                case 188:
                    currentOffset += 2;
                    continue;
                case 17: 
                case 19: 
                case 20: 
                case 132: 
                case 178: 
                case 179: 
                case 180: 
                case 181: 
                case 182: 
                case 183: 
                case 184: 
                case 187: 
                case 189: 
                case 192: 
                case 193:
                    currentOffset += 3;
                    continue;
                case 185: 
                case 186:
                    currentOffset += 5;
                    continue;
                case 197:
                    currentOffset += 4;
                    continue;
            }
            throw new IllegalArgumentException();
        }
        int exceptionTableLength = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        while (exceptionTableLength-- > 0) {
            AsmLabel tryStartLabel = this.createLabel(this.readUnsignedShort(currentOffset), labels);
            AsmLabel tryEndLabel = this.createLabel(this.readUnsignedShort(currentOffset + 2), labels);
            AsmLabel handlerLabel = this.createLabel(this.readUnsignedShort(currentOffset + 4), labels);
            String catchType = this.readUTF8(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 6)], charBuffer);
            currentOffset += 8;
            methodVisitor.visitTryCatchBlock(tryStartLabel, tryEndLabel, handlerLabel, catchType);
        }
        int stackMapFrameOffset = 0;
        int stackMapTableEndOffset = 0;
        boolean compressedFrames = true;
        int localVariableTableOffset = 0;
        int localVariableTypeTableOffset = 0;
        int[] visibleTypeAnnotationOffsets = null;
        int[] invisibleTypeAnnotationOffsets = null;
        AsmAttribute attributes = null;
        int attributesCount = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        while (attributesCount-- > 0) {
            String attributeName = this.readUTF8(currentOffset, charBuffer);
            int attributeLength = this.readIntValue(currentOffset + 2);
            currentOffset += 6;
            if ("LocalVariableTable".equals(attributeName)) {
                if ((context.parsingOptions & 2) == 0) {
                    localVariableTableOffset = currentOffset;
                    int localVariableTableCursor = currentOffset;
                    int localVariableTableLength = this.readUnsignedShort(localVariableTableCursor);
                    localVariableTableCursor += 2;
                    while (localVariableTableLength-- > 0) {
                        int startPc = this.readUnsignedShort(localVariableTableCursor);
                        this.createDebugLabel(startPc, labels);
                        int length = this.readUnsignedShort(localVariableTableCursor + 2);
                        this.createDebugLabel(startPc + length, labels);
                        localVariableTableCursor += 10;
                    }
                }
            } else if ("LocalVariableTypeTable".equals(attributeName)) {
                localVariableTypeTableOffset = currentOffset;
            } else if ("LineNumberTable".equals(attributeName)) {
                if ((context.parsingOptions & 2) == 0) {
                    int lineNumberTableCursor = currentOffset;
                    int lineNumberTableLength = this.readUnsignedShort(lineNumberTableCursor);
                    lineNumberTableCursor += 2;
                    while (lineNumberTableLength-- > 0) {
                        int startPc = this.readUnsignedShort(lineNumberTableCursor);
                        int lineNumber = this.readUnsignedShort(lineNumberTableCursor + 2);
                        lineNumberTableCursor += 4;
                        this.createDebugLabel(startPc, labels);
                        labels[startPc].addLineNumber(lineNumber);
                    }
                }
            } else if ("RuntimeVisibleTypeAnnotations".equals(attributeName)) {
                visibleTypeAnnotationOffsets = this.readTypeAnnotations(methodVisitor, context, currentOffset, true);
            } else if ("RuntimeInvisibleTypeAnnotations".equals(attributeName)) {
                invisibleTypeAnnotationOffsets = this.readTypeAnnotations(methodVisitor, context, currentOffset, false);
            } else if ("StackMapTable".equals(attributeName)) {
                if ((context.parsingOptions & 4) == 0) {
                    stackMapFrameOffset = currentOffset + 2;
                    stackMapTableEndOffset = currentOffset + attributeLength;
                }
            } else if ("StackMap".equals(attributeName)) {
                if ((context.parsingOptions & 4) == 0) {
                    stackMapFrameOffset = currentOffset + 2;
                    stackMapTableEndOffset = currentOffset + attributeLength;
                    compressedFrames = false;
                }
            } else {
                AsmAttribute attribute = this.readAttribute(context.attributePrototypes, attributeName, currentOffset, attributeLength, charBuffer, codeOffset, labels);
                attribute.nextAttribute = attributes;
                attributes = attribute;
            }
            currentOffset += attributeLength;
        }
        boolean expandFrames = (context.parsingOptions & 8) != 0;
        if (stackMapFrameOffset != 0) {
            context.currentFrameOffset = -1;
            context.currentFrameType = 0;
            context.currentFrameLocalCount = 0;
            context.currentFrameLocalCountDelta = 0;
            context.currentFrameLocalTypes = new Object[maxLocals];
            context.currentFrameStackCount = 0;
            context.currentFrameStackTypes = new Object[maxStack];
            if (expandFrames) {
                this.computeImplicitFrame(context);
            }
            for (int offset = stackMapFrameOffset; offset < stackMapTableEndOffset - 2; ++offset) {
                if (classBuffer[offset] == 8) {
                    int uninitializedOffset = this.readUnsignedShort(offset + 1);
                    if (uninitializedOffset >= 0 && uninitializedOffset < codeLength && (classBuffer[bytecodeStartOffset + uninitializedOffset] & 0xFF) == 187) {
                        this.createLabel(uninitializedOffset, labels);
                    }
                }
            }
        }
        if (expandFrames && (context.parsingOptions & 0x100) != 0) {
            methodVisitor.visitFrame(-1, maxLocals, null, 0, null);
        }
        int visibleTypeAnnotationIndex = 0;
        int visibleTypeAnnotationBytecodeOffset = this.getTypeAnnotationBytecodeOffset(visibleTypeAnnotationOffsets, 0);
        int invisibleTypeAnnotationIndex = 0;
        int invisibleTypeAnnotationBytecodeOffset = this.getTypeAnnotationBytecodeOffset(invisibleTypeAnnotationOffsets, 0);
        boolean insertFrame = false;
        int wideJumpOpcodeDelta = (context.parsingOptions & 0x100) == 0 ? 33 : 0;
        currentOffset = bytecodeStartOffset;
        while (currentOffset < bytecodeEndOffset) {
            int currentBytecodeOffset = currentOffset - bytecodeStartOffset;
            AsmLabel currentLabel = labels[currentBytecodeOffset];
            if (currentLabel != null) {
                currentLabel.accept(methodVisitor, (context.parsingOptions & 2) == 0);
            }
            while (stackMapFrameOffset != 0 && (context.currentFrameOffset == currentBytecodeOffset || context.currentFrameOffset == -1)) {
                if (context.currentFrameOffset != -1) {
                    if (!compressedFrames || expandFrames) {
                        methodVisitor.visitFrame(-1, context.currentFrameLocalCount, context.currentFrameLocalTypes, context.currentFrameStackCount, context.currentFrameStackTypes);
                    } else {
                        methodVisitor.visitFrame(context.currentFrameType, context.currentFrameLocalCountDelta, context.currentFrameLocalTypes, context.currentFrameStackCount, context.currentFrameStackTypes);
                    }
                    insertFrame = false;
                }
                if (stackMapFrameOffset < stackMapTableEndOffset) {
                    stackMapFrameOffset = this.readStackMapFrame(stackMapFrameOffset, compressedFrames, expandFrames, context);
                    continue;
                }
                stackMapFrameOffset = 0;
            }
            if (insertFrame) {
                if ((context.parsingOptions & 8) != 0) {
                    methodVisitor.visitFrame(256, 0, null, 0, null);
                }
                insertFrame = false;
            }
            int opcode = classBuffer[currentOffset] & 0xFF;
            switch (opcode) {
                case 0: 
                case 1: 
                case 2: 
                case 3: 
                case 4: 
                case 5: 
                case 6: 
                case 7: 
                case 8: 
                case 9: 
                case 10: 
                case 11: 
                case 12: 
                case 13: 
                case 14: 
                case 15: 
                case 46: 
                case 47: 
                case 48: 
                case 49: 
                case 50: 
                case 51: 
                case 52: 
                case 53: 
                case 79: 
                case 80: 
                case 81: 
                case 82: 
                case 83: 
                case 84: 
                case 85: 
                case 86: 
                case 87: 
                case 88: 
                case 89: 
                case 90: 
                case 91: 
                case 92: 
                case 93: 
                case 94: 
                case 95: 
                case 96: 
                case 97: 
                case 98: 
                case 99: 
                case 100: 
                case 101: 
                case 102: 
                case 103: 
                case 104: 
                case 105: 
                case 106: 
                case 107: 
                case 108: 
                case 109: 
                case 110: 
                case 111: 
                case 112: 
                case 113: 
                case 114: 
                case 115: 
                case 116: 
                case 117: 
                case 118: 
                case 119: 
                case 120: 
                case 121: 
                case 122: 
                case 123: 
                case 124: 
                case 125: 
                case 126: 
                case 127: 
                case 128: 
                case 129: 
                case 130: 
                case 131: 
                case 133: 
                case 134: 
                case 135: 
                case 136: 
                case 137: 
                case 138: 
                case 139: 
                case 140: 
                case 141: 
                case 142: 
                case 143: 
                case 144: 
                case 145: 
                case 146: 
                case 147: 
                case 148: 
                case 149: 
                case 150: 
                case 151: 
                case 152: 
                case 172: 
                case 173: 
                case 174: 
                case 175: 
                case 176: 
                case 177: 
                case 190: 
                case 191: 
                case 194: 
                case 195:
                    methodVisitor.visitInsn(opcode);
                    ++currentOffset;
                    break;
                case 26: 
                case 27: 
                case 28: 
                case 29: 
                case 30: 
                case 31: 
                case 32: 
                case 33: 
                case 34: 
                case 35: 
                case 36: 
                case 37: 
                case 38: 
                case 39: 
                case 40: 
                case 41: 
                case 42: 
                case 43: 
                case 44: 
                case 45:
                    opcode -= 26;
                    methodVisitor.visitVarInsn(21 + (opcode >> 2), opcode & 3);
                    ++currentOffset;
                    break;
                case 59: 
                case 60: 
                case 61: 
                case 62: 
                case 63: 
                case 64: 
                case 65: 
                case 66: 
                case 67: 
                case 68: 
                case 69: 
                case 70: 
                case 71: 
                case 72: 
                case 73: 
                case 74: 
                case 75: 
                case 76: 
                case 77: 
                case 78:
                    opcode -= 59;
                    methodVisitor.visitVarInsn(54 + (opcode >> 2), opcode & 3);
                    ++currentOffset;
                    break;
                case 153: 
                case 154: 
                case 155: 
                case 156: 
                case 157: 
                case 158: 
                case 159: 
                case 160: 
                case 161: 
                case 162: 
                case 163: 
                case 164: 
                case 165: 
                case 166: 
                case 167: 
                case 168: 
                case 198: 
                case 199:
                    methodVisitor.visitJumpInsn(opcode, labels[currentBytecodeOffset + this.readShort(currentOffset + 1)]);
                    currentOffset += 3;
                    break;
                case 200: 
                case 201:
                    methodVisitor.visitJumpInsn(opcode - wideJumpOpcodeDelta, labels[currentBytecodeOffset + this.readIntValue(currentOffset + 1)]);
                    currentOffset += 5;
                    break;
                case 202: 
                case 203: 
                case 204: 
                case 205: 
                case 206: 
                case 207: 
                case 208: 
                case 209: 
                case 210: 
                case 211: 
                case 212: 
                case 213: 
                case 214: 
                case 215: 
                case 216: 
                case 217: 
                case 218: 
                case 219:
                    opcode = opcode < 218 ? opcode - 49 : opcode - 20;
                    AsmLabel jumpTarget = labels[currentBytecodeOffset + this.readUnsignedShort(currentOffset + 1)];
                    if (opcode == 167 || opcode == 168) {
                        methodVisitor.visitJumpInsn(opcode + 33, jumpTarget);
                    } else {
                        opcode = opcode < 167 ? (opcode + 1 ^ 1) - 1 : opcode ^ 1;
                        AsmLabel endif = this.createLabel(currentBytecodeOffset + 3, labels);
                        methodVisitor.visitJumpInsn(opcode, endif);
                        methodVisitor.visitJumpInsn(200, jumpTarget);
                        insertFrame = true;
                    }
                    currentOffset += 3;
                    break;
                case 220:
                    methodVisitor.visitJumpInsn(200, labels[currentBytecodeOffset + this.readIntValue(currentOffset + 1)]);
                    insertFrame = true;
                    currentOffset += 5;
                    break;
                case 196:
                    opcode = classBuffer[currentOffset + 1] & 0xFF;
                    if (opcode == 132) {
                        methodVisitor.visitIincInsn(this.readUnsignedShort(currentOffset + 2), this.readShort(currentOffset + 4));
                        currentOffset += 6;
                        break;
                    }
                    methodVisitor.visitVarInsn(opcode, this.readUnsignedShort(currentOffset + 2));
                    currentOffset += 4;
                    break;
                case 170:
                    currentOffset += 4 - (currentBytecodeOffset & 3);
                    AsmLabel tableDefaultLabel = labels[currentBytecodeOffset + this.readIntValue(currentOffset)];
                    int low = this.readIntValue(currentOffset + 4);
                    int high = this.readIntValue(currentOffset + 8);
                    currentOffset += 12;
                    AsmLabel[] tableLabels = new AsmLabel[high - low + 1];
                    for (int j = 0; j < tableLabels.length; ++j) {
                        tableLabels[j] = labels[currentBytecodeOffset + this.readIntValue(currentOffset)];
                        currentOffset += 4;
                    }
                    methodVisitor.visitTableSwitchInsn(low, high, tableDefaultLabel, tableLabels);
                    break;
                case 171:
                    currentOffset += 4 - (currentBytecodeOffset & 3);
                    AsmLabel lookupDefaultLabel = labels[currentBytecodeOffset + this.readIntValue(currentOffset)];
                    int numPairs = this.readIntValue(currentOffset + 4);
                    currentOffset += 8;
                    int[] keys = new int[numPairs];
                    AsmLabel[] lookupLabels = new AsmLabel[numPairs];
                    for (int j = 0; j < numPairs; ++j) {
                        keys[j] = this.readIntValue(currentOffset);
                        lookupLabels[j] = labels[currentBytecodeOffset + this.readIntValue(currentOffset + 4)];
                        currentOffset += 8;
                    }
                    methodVisitor.visitLookupSwitchInsn(lookupDefaultLabel, keys, lookupLabels);
                    break;
                case 21: 
                case 22: 
                case 23: 
                case 24: 
                case 25: 
                case 54: 
                case 55: 
                case 56: 
                case 57: 
                case 58: 
                case 169:
                    methodVisitor.visitVarInsn(opcode, classBuffer[currentOffset + 1] & 0xFF);
                    currentOffset += 2;
                    break;
                case 16: 
                case 188:
                    methodVisitor.visitIntInsn(opcode, (int)classBuffer[currentOffset + 1]);
                    currentOffset += 2;
                    break;
                case 17:
                    methodVisitor.visitIntInsn(opcode, (int)this.readShort(currentOffset + 1));
                    currentOffset += 3;
                    break;
                case 18:
                    methodVisitor.visitLdcInsn(this.readConst(classBuffer[currentOffset + 1] & 0xFF, charBuffer));
                    currentOffset += 2;
                    break;
                case 19: 
                case 20:
                    methodVisitor.visitLdcInsn(this.readConst(this.readUnsignedShort(currentOffset + 1), charBuffer));
                    currentOffset += 3;
                    break;
                case 178: 
                case 179: 
                case 180: 
                case 181: 
                case 182: 
                case 183: 
                case 184: 
                case 185:
                    int memberRefCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)];
                    int memberNameAndTypeCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(memberRefCpInfoOffset + 2)];
                    String owner = this.readStringish(memberRefCpInfoOffset, charBuffer);
                    String memberName = this.readUTF8(memberNameAndTypeCpInfoOffset, charBuffer);
                    String memberDescriptor = this.readUTF8(memberNameAndTypeCpInfoOffset + 2, charBuffer);
                    if (opcode < 182) {
                        methodVisitor.visitFieldInsn(opcode, owner, memberName, memberDescriptor);
                    } else {
                        boolean isInterface = classBuffer[memberRefCpInfoOffset - 1] == 11;
                        methodVisitor.visitMethodInsn(opcode, owner, memberName, memberDescriptor, isInterface);
                    }
                    if (opcode == 185) {
                        currentOffset += 5;
                        break;
                    }
                    currentOffset += 3;
                    break;
                case 186:
                    int invokeDynamicCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)];
                    int invokeDynamicNameAndTypeOffset = this.cpInfoOffsets[this.readUnsignedShort(invokeDynamicCpInfoOffset + 2)];
                    String invokeDynamicName = this.readUTF8(invokeDynamicNameAndTypeOffset, charBuffer);
                    String invokeDynamicDescriptor = this.readUTF8(invokeDynamicNameAndTypeOffset + 2, charBuffer);
                    int bootstrapMethodOffset = this.bootstrapMethodOffsets[this.readUnsignedShort(invokeDynamicCpInfoOffset)];
                    AsmHandle bootstrapMethodHandle = (AsmHandle)this.readConst(this.readUnsignedShort(bootstrapMethodOffset), charBuffer);
                    Object[] bootstrapMethodArguments = new Object[this.readUnsignedShort(bootstrapMethodOffset + 2)];
                    bootstrapMethodOffset += 4;
                    for (int i = 0; i < bootstrapMethodArguments.length; ++i) {
                        bootstrapMethodArguments[i] = this.readConst(this.readUnsignedShort(bootstrapMethodOffset), charBuffer);
                        bootstrapMethodOffset += 2;
                    }
                    methodVisitor.visitInvokeDynamicInsn(invokeDynamicName, invokeDynamicDescriptor, bootstrapMethodHandle, (Object)bootstrapMethodArguments); // the whole array is one varargs element
                    currentOffset += 5;
                    break;
                case 187: 
                case 189: 
                case 192: 
                case 193:
                    methodVisitor.visitTypeInsn(opcode, this.readStringish(currentOffset + 1, charBuffer));
                    currentOffset += 3;
                    break;
                case 132:
                    methodVisitor.visitIincInsn(classBuffer[currentOffset + 1] & 0xFF, classBuffer[currentOffset + 2]);
                    currentOffset += 3;
                    break;
                case 197:
                    methodVisitor.visitMultiANewArrayInsn(this.readStringish(currentOffset + 1, charBuffer), classBuffer[currentOffset + 3] & 0xFF);
                    currentOffset += 4;
                    break;
                default:
                    throw new AssertionError();
            }
            while (visibleTypeAnnotationOffsets != null && visibleTypeAnnotationIndex < visibleTypeAnnotationOffsets.length && visibleTypeAnnotationBytecodeOffset <= currentBytecodeOffset) {
                if (visibleTypeAnnotationBytecodeOffset == currentBytecodeOffset) {
                    int visibleAnnotationCursor = this.readTypeAnnotationTarget(context, visibleTypeAnnotationOffsets[visibleTypeAnnotationIndex]);
                    String annotationDescriptor = this.readUTF8(visibleAnnotationCursor, charBuffer);
                    this.readElementValues(methodVisitor.visitInsnAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, true), visibleAnnotationCursor + 2, true, charBuffer);
                }
                visibleTypeAnnotationBytecodeOffset = this.getTypeAnnotationBytecodeOffset(visibleTypeAnnotationOffsets, ++visibleTypeAnnotationIndex);
            }
            while (invisibleTypeAnnotationOffsets != null && invisibleTypeAnnotationIndex < invisibleTypeAnnotationOffsets.length && invisibleTypeAnnotationBytecodeOffset <= currentBytecodeOffset) {
                if (invisibleTypeAnnotationBytecodeOffset == currentBytecodeOffset) {
                    int invisibleAnnotationCursor = this.readTypeAnnotationTarget(context, invisibleTypeAnnotationOffsets[invisibleTypeAnnotationIndex]);
                    String annotationDescriptor = this.readUTF8(invisibleAnnotationCursor, charBuffer);
                    this.readElementValues(methodVisitor.visitInsnAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, annotationDescriptor, false), invisibleAnnotationCursor + 2, true, charBuffer);
                }
                invisibleTypeAnnotationBytecodeOffset = this.getTypeAnnotationBytecodeOffset(invisibleTypeAnnotationOffsets, ++invisibleTypeAnnotationIndex);
            }
        }
        if (labels[codeLength] != null) {
            methodVisitor.visitLabel(labels[codeLength]);
        }
        if (localVariableTableOffset != 0 && (context.parsingOptions & 2) == 0) {
            int[] localVariableTypeTable = null;
            if (localVariableTypeTableOffset != 0) {
                localVariableTypeTable = new int[this.readUnsignedShort(localVariableTypeTableOffset) * 3];
                currentOffset = localVariableTypeTableOffset + 2;
                int typeTableIndex = localVariableTypeTable.length;
                while (typeTableIndex > 0) {
                    localVariableTypeTable[--typeTableIndex] = currentOffset + 6;
                    localVariableTypeTable[--typeTableIndex] = this.readUnsignedShort(currentOffset + 8);
                    localVariableTypeTable[--typeTableIndex] = this.readUnsignedShort(currentOffset);
                    currentOffset += 10;
                }
            }
            int localVariableTableLength = this.readUnsignedShort(localVariableTableOffset);
            currentOffset = localVariableTableOffset + 2;
            while (localVariableTableLength-- > 0) {
                int startPc = this.readUnsignedShort(currentOffset);
                int localVarLength = this.readUnsignedShort(currentOffset + 2);
                String localVarName = this.readUTF8(currentOffset + 4, charBuffer);
                String localVarDescriptor = this.readUTF8(currentOffset + 6, charBuffer);
                int localVarIndex = this.readUnsignedShort(currentOffset + 8);
                currentOffset += 10;
                String localVarSignature = null;
                if (localVariableTypeTable != null) {
                    for (int i = 0; i < localVariableTypeTable.length; i += 3) {
                        if (localVariableTypeTable[i] == startPc && localVariableTypeTable[i + 1] == localVarIndex) {
                            localVarSignature = this.readUTF8(localVariableTypeTable[i + 2], charBuffer);
                            break;
                        }
                    }
                }
                methodVisitor.visitLocalVariable(localVarName, localVarDescriptor, localVarSignature, labels[startPc], labels[startPc + localVarLength], localVarIndex);
            }
        }
        if (visibleTypeAnnotationOffsets != null) {
            for (int visibleTypeAnnotationOffset : visibleTypeAnnotationOffsets) {
                int visibleTargetType = this.readByte(visibleTypeAnnotationOffset);
                if (visibleTargetType != 64 && visibleTargetType != 65) continue;
                int annotationOffset = this.readTypeAnnotationTarget(context, visibleTypeAnnotationOffset);
                String visibleTypeAnnotationDescriptor = this.readUTF8(annotationOffset, charBuffer);
                this.readElementValues(methodVisitor.visitLocalVariableAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, context.currentLocalVariableAnnotationRangeStarts, context.currentLocalVariableAnnotationRangeEnds, context.currentLocalVariableAnnotationRangeIndices, visibleTypeAnnotationDescriptor, true), annotationOffset + 2, true, charBuffer);
            }
        }
        if (invisibleTypeAnnotationOffsets != null) {
            for (int invisibleTypeAnnotationOffset : invisibleTypeAnnotationOffsets) {
                int invisibleTargetType = this.readByte(invisibleTypeAnnotationOffset);
                if (invisibleTargetType != 64 && invisibleTargetType != 65) continue;
                int annotationOffset = this.readTypeAnnotationTarget(context, invisibleTypeAnnotationOffset);
                String invisibleTypeAnnotationDescriptor = this.readUTF8(annotationOffset, charBuffer);
                this.readElementValues(methodVisitor.visitLocalVariableAnnotation(context.currentTypeAnnotationTarget, context.currentTypeAnnotationTargetPath, context.currentLocalVariableAnnotationRangeStarts, context.currentLocalVariableAnnotationRangeEnds, context.currentLocalVariableAnnotationRangeIndices, invisibleTypeAnnotationDescriptor, false), annotationOffset + 2, true, charBuffer);
            }
        }
        while (attributes != null) {
            AsmAttribute nextAttribute = attributes.nextAttribute;
            attributes.nextAttribute = null;
            methodVisitor.visitAttribute(attributes);
            attributes = nextAttribute;
        }
        methodVisitor.visitMaxs(maxStack, maxLocals);
    }

    private AsmLabel readLabel(int bytecodeOffset, AsmLabel[] labels) {
        if (labels[bytecodeOffset] == null) {
            labels[bytecodeOffset] = new AsmLabel();
        }
        return labels[bytecodeOffset];
    }

    private AsmLabel createLabel(int bytecodeOffset, AsmLabel[] labels) {
        AsmLabel label = this.readLabel(bytecodeOffset, labels);
        label.flags = (short)(label.flags & 0xFFFFFFFE);
        return label;
    }

    private void createDebugLabel(int bytecodeOffset, AsmLabel[] labels) {
        if (labels[bytecodeOffset] == null) {
            this.readLabel(bytecodeOffset, labels).flags = (short)(this.readLabel(bytecodeOffset, labels).flags | 1);
        }
    }

    private int[] readTypeAnnotations(AsmMethodVisitor methodVisitor, AsmContext context, int currentOffset, boolean visible) {
        char[] charBuffer = context.charBuffer;
        int[] typeAnnotationsOffsets = new int[this.readUnsignedShort(currentOffset)];
        currentOffset += 2;
        for (int j = 0; j < typeAnnotationsOffsets.length; ++j) {
            typeAnnotationsOffsets[j] = currentOffset;
            int targetType = this.readIntValue(currentOffset);
            int tableLength;
            switch (targetType >>> 24) {
                case 64: 
                case 65:
                    tableLength = this.readUnsignedShort(currentOffset + 1);
                    currentOffset += 3;
                    while (tableLength-- > 0) {
                        int startPc = this.readUnsignedShort(currentOffset);
                        int rangeLength = this.readUnsignedShort(currentOffset + 2);
                        currentOffset += 6;
                        this.createLabel(startPc, context.currentMethodLabels);
                        this.createLabel(startPc + rangeLength, context.currentMethodLabels);
                    }
                    break;
                case 71: 
                case 72: 
                case 73: 
                case 74: 
                case 75:
                    currentOffset += 4;
                    break;
                case 16: 
                case 17: 
                case 18: 
                case 23: 
                case 66: 
                case 67: 
                case 68: 
                case 69: 
                case 70:
                    currentOffset += 3;
                    break;
                default:
                    throw new IllegalArgumentException();
            }
            tableLength = this.readByte(currentOffset);
            if (targetType >>> 24 == 66) {
                AsmTypePath typePath = tableLength == 0 ? null : new AsmTypePath(this.classFileBuffer, currentOffset);
                String annotationDescriptor = this.readUTF8(currentOffset += 1 + 2 * tableLength, charBuffer);
                currentOffset += 2;
                currentOffset = this.readElementValues(methodVisitor.visitTryCatchAnnotation(targetType & 0xFFFFFF00, typePath, annotationDescriptor, visible), currentOffset, true, charBuffer);
                continue;
            }
            currentOffset += 3 + 2 * tableLength;
            currentOffset = this.readElementValues(null, currentOffset, true, charBuffer);
        }
        return typeAnnotationsOffsets;
    }

    private int getTypeAnnotationBytecodeOffset(int[] typeAnnotationOffsets, int typeAnnotationIndex) {
        if (typeAnnotationOffsets == null || typeAnnotationIndex >= typeAnnotationOffsets.length || this.readByte(typeAnnotationOffsets[typeAnnotationIndex]) < 67) {
            return -1;
        }
        return this.readUnsignedShort(typeAnnotationOffsets[typeAnnotationIndex] + 1);
    }

    private int readTypeAnnotationTarget(AsmContext context, int typeAnnotationOffset) {
        int currentOffset = typeAnnotationOffset;
        int targetType = this.readIntValue(typeAnnotationOffset);
        int pathLength;
        switch (targetType >>> 24) {
            case 0: 
            case 1: 
            case 22:
                targetType &= 0xFFFF0000;
                currentOffset += 2;
                break;
            case 19: 
            case 20: 
            case 21:
                targetType &= 0xFF000000;
                ++currentOffset;
                break;
            case 64: 
            case 65:
                targetType &= 0xFF000000;
                pathLength = this.readUnsignedShort(currentOffset + 1);
                currentOffset += 3;
                context.currentLocalVariableAnnotationRangeStarts = new AsmLabel[pathLength];
                context.currentLocalVariableAnnotationRangeEnds = new AsmLabel[pathLength];
                context.currentLocalVariableAnnotationRangeIndices = new int[pathLength];
                for (int j = 0; j < pathLength; ++j) {
                    int startPc = this.readUnsignedShort(currentOffset);
                    int rangeLength = this.readUnsignedShort(currentOffset + 2);
                    int localVarIndex = this.readUnsignedShort(currentOffset + 4);
                    currentOffset += 6;
                    context.currentLocalVariableAnnotationRangeStarts[j] = this.createLabel(startPc, context.currentMethodLabels);
                    context.currentLocalVariableAnnotationRangeEnds[j] = this.createLabel(startPc + rangeLength, context.currentMethodLabels);
                    context.currentLocalVariableAnnotationRangeIndices[j] = localVarIndex;
                }
                break;
            case 71: 
            case 72: 
            case 73: 
            case 74: 
            case 75:
                targetType &= 0xFF0000FF;
                currentOffset += 4;
                break;
            case 16: 
            case 17: 
            case 18: 
            case 23: 
            case 66:
                targetType &= 0xFFFFFF00;
                currentOffset += 3;
                break;
            case 67: 
            case 68: 
            case 69: 
            case 70:
                targetType &= 0xFF000000;
                currentOffset += 3;
                break;
            default:
                throw new IllegalArgumentException();
        }
        context.currentTypeAnnotationTarget = targetType;
        pathLength = this.readByte(currentOffset);
        context.currentTypeAnnotationTargetPath = pathLength == 0 ? null : new AsmTypePath(this.classFileBuffer, currentOffset);
        return currentOffset + 1 + 2 * pathLength;
    }

    private void readParameterAnnotations(AsmMethodVisitor methodVisitor, AsmContext context, int currentOffset, boolean visible) {
        int numParameters = this.classFileBuffer[currentOffset++] & 0xFF;
        methodVisitor.visitAnnotableParameterCount(numParameters, visible);
        char[] charBuffer = context.charBuffer;
        for (int j = 0; j < numParameters; ++j) {
            int numAnnotations = this.readUnsignedShort(currentOffset);
            currentOffset += 2;
            while (numAnnotations-- > 0) {
                String annotationDescriptor = this.readUTF8(currentOffset, charBuffer);
                currentOffset += 2;
                currentOffset = this.readElementValues(methodVisitor.visitParameterAnnotation(j, annotationDescriptor, visible), currentOffset, true, charBuffer);
            }
        }
    }

    private int readElementValues(AsmAnnotationVisitor annotationVisitor, int currentOffset, boolean named, char[] charBuffer) {
        int numElementValuePairs = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        if (named) {
            while (numElementValuePairs-- > 0) {
                String elementName = this.readUTF8(currentOffset, charBuffer);
                currentOffset = this.readElementValue(annotationVisitor, currentOffset + 2, elementName, charBuffer);
            }
        } else {
            while (numElementValuePairs-- > 0) {
                currentOffset = this.readElementValue(annotationVisitor, currentOffset, null, charBuffer);
            }
        }
        if (annotationVisitor != null) {
            annotationVisitor.visitEnd();
        }
        return currentOffset;
    }

    private int readElementValue(AsmAnnotationVisitor annotationVisitor, int currentOffset, String elementName, char[] charBuffer) {
        if (annotationVisitor == null) {
            switch (this.classFileBuffer[currentOffset] & 0xFF) {
                case 101:
                    return currentOffset + 5;
                case 64:
                    return this.readElementValues(null, currentOffset + 3, true, charBuffer);
                case 91:
                    return this.readElementValues(null, currentOffset + 1, false, charBuffer);
            }
            return currentOffset + 3;
        }
        switch (this.classFileBuffer[currentOffset++] & 0xFF) {
            case 66:
                annotationVisitor.visit(elementName, (byte)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset)]));
                currentOffset += 2;
                break;
            case 67:
                annotationVisitor.visit(elementName, (char)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset)]));
                currentOffset += 2;
                break;
            case 68: 
            case 70: 
            case 73: 
            case 74:
                annotationVisitor.visit(elementName, this.readConst(this.readUnsignedShort(currentOffset), charBuffer));
                currentOffset += 2;
                break;
            case 83:
                annotationVisitor.visit(elementName, (short)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset)]));
                currentOffset += 2;
                break;
            case 90:
                annotationVisitor.visit(elementName, this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset)]) == 0 ? Boolean.FALSE : Boolean.TRUE);
                currentOffset += 2;
                break;
            case 115:
                annotationVisitor.visit(elementName, this.readUTF8(currentOffset, charBuffer));
                currentOffset += 2;
                break;
            case 101:
                annotationVisitor.visitEnum(elementName, this.readUTF8(currentOffset, charBuffer), this.readUTF8(currentOffset + 2, charBuffer));
                currentOffset += 4;
                break;
            case 99:
                annotationVisitor.visit(elementName, AsmType.getType(this.readUTF8(currentOffset, charBuffer)));
                currentOffset += 2;
                break;
            case 64:
                currentOffset = this.readElementValues(annotationVisitor.visitAnnotation(elementName, this.readUTF8(currentOffset, charBuffer)), currentOffset + 2, true, charBuffer);
                break;
            case 91:
                int numValues = this.readUnsignedShort(currentOffset);
                currentOffset += 2;
                if (numValues == 0) {
                    return this.readElementValues(annotationVisitor.visitArray(elementName), currentOffset - 2, false, charBuffer);
                }
                switch (this.classFileBuffer[currentOffset] & 0xFF) {
                    case 66:
                        byte[] byteValues = new byte[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            byteValues[j] = (byte)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]);
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, byteValues);
                        break;
                    case 90:
                        boolean[] booleanValues = new boolean[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            booleanValues[j] = this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]) != 0;
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, booleanValues);
                        break;
                    case 83:
                        short[] shortValues = new short[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            shortValues[j] = (short)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]);
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, shortValues);
                        break;
                    case 67:
                        char[] charValues = new char[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            charValues[j] = (char)this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]);
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, charValues);
                        break;
                    case 73:
                        int[] integerValues = new int[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            integerValues[j] = this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]);
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, integerValues);
                        break;
                    case 74:
                        long[] longValues = new long[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            longValues[j] = this.readLong(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]);
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, longValues);
                        break;
                    case 70:
                        float[] floatValues = new float[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            floatValues[j] = Float.intBitsToFloat(this.readIntValue(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]));
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, floatValues);
                        break;
                    case 68:
                        double[] doubleValues = new double[numValues];
                        for (int j = 0; j < numValues; ++j) {
                            doubleValues[j] = Double.longBitsToDouble(this.readLong(this.cpInfoOffsets[this.readUnsignedShort(currentOffset + 1)]));
                            currentOffset += 3;
                        }
                        annotationVisitor.visit(elementName, doubleValues);
                        break;
                    default:
                        currentOffset = this.readElementValues(annotationVisitor.visitArray(elementName), currentOffset - 2, false, charBuffer);
                        break;
                }
                break;
            default:
                throw new IllegalArgumentException();
        }
        return currentOffset;
    }

    private void computeImplicitFrame(AsmContext context) {
        String methodDescriptor = context.currentMethodDescriptor;
        Object[] locals = context.currentFrameLocalTypes;
        int numLocal = 0;
        if ((context.currentMethodAccessFlags & 8) == 0) {
            if ("<init>".equals(context.currentMethodName)) {
                locals[numLocal++] = AsmOpcodes.UNINITIALIZED_THIS;
            } else {
                locals[numLocal++] = this.readStringish(this.header + 2, context.charBuffer);
            }
        }
        int descriptorOffset = 1;
        while (true) {
            int argumentStart = descriptorOffset;
            switch (methodDescriptor.charAt(descriptorOffset++)) {
                case 'B': 
                case 'C': 
                case 'I': 
                case 'S': 
                case 'Z':
                    locals[numLocal++] = AsmOpcodes.INTEGER;
                    continue;
                case 'F':
                    locals[numLocal++] = AsmOpcodes.FLOAT;
                    continue;
                case 'J':
                    locals[numLocal++] = AsmOpcodes.LONG;
                    continue;
                case 'D':
                    locals[numLocal++] = AsmOpcodes.DOUBLE;
                    continue;
                case '[':
                    while (methodDescriptor.charAt(descriptorOffset) == '[') {
                        ++descriptorOffset;
                    }
                    if (methodDescriptor.charAt(descriptorOffset) == 'L') {
                        ++descriptorOffset;
                        while (methodDescriptor.charAt(descriptorOffset) != ';') {
                            ++descriptorOffset;
                        }
                    }
                    locals[numLocal++] = methodDescriptor.substring(argumentStart, ++descriptorOffset);
                    continue;
                case 'L':
                    while (methodDescriptor.charAt(descriptorOffset) != ';') {
                        ++descriptorOffset;
                    }
                    locals[numLocal++] = methodDescriptor.substring(argumentStart + 1, descriptorOffset++);
                    continue;
            }
            break;
        }
        context.currentFrameLocalCount = numLocal;
    }

    private int readStackMapFrame(int stackMapFrameOffset, boolean compressed, boolean expand, AsmContext context) {
        char[] charBuffer = context.charBuffer;
        AsmLabel[] labels = context.currentMethodLabels;
        int frameType;
        if (compressed) {
            frameType = this.classFileBuffer[stackMapFrameOffset++] & 0xFF;
        } else {
            frameType = 255;
            context.currentFrameOffset = -1;
        }
        context.currentFrameLocalCountDelta = 0;
        int offsetDelta;
        if (frameType < 64) {
            offsetDelta = frameType;
            context.currentFrameType = 3;
            context.currentFrameStackCount = 0;
        } else if (frameType < 128) {
            offsetDelta = frameType - 64;
            stackMapFrameOffset = this.readVerificationTypeInfo(stackMapFrameOffset, context.currentFrameStackTypes, 0, charBuffer, labels);
            context.currentFrameType = 4;
            context.currentFrameStackCount = 1;
        } else if (frameType >= 247) {
            offsetDelta = this.readUnsignedShort(stackMapFrameOffset);
            stackMapFrameOffset += 2;
            if (frameType == 247) {
                stackMapFrameOffset = this.readVerificationTypeInfo(stackMapFrameOffset, context.currentFrameStackTypes, 0, charBuffer, labels);
                context.currentFrameType = 4;
                context.currentFrameStackCount = 1;
            } else if (frameType >= 248 && frameType < 251) {
                context.currentFrameType = 2;
                context.currentFrameLocalCountDelta = 251 - frameType;
                context.currentFrameLocalCount -= context.currentFrameLocalCountDelta;
                context.currentFrameStackCount = 0;
            } else if (frameType == 251) {
                context.currentFrameType = 3;
                context.currentFrameStackCount = 0;
            } else if (frameType < 255) {
                int localIndex = expand ? context.currentFrameLocalCount : 0;
                for (int j = frameType - 251; j > 0; --j) {
                    stackMapFrameOffset = this.readVerificationTypeInfo(stackMapFrameOffset, context.currentFrameLocalTypes, localIndex++, charBuffer, labels);
                }
                context.currentFrameType = 1;
                context.currentFrameLocalCountDelta = frameType - 251;
                context.currentFrameLocalCount += context.currentFrameLocalCountDelta;
                context.currentFrameStackCount = 0;
            } else {
                int numberOfLocals = this.readUnsignedShort(stackMapFrameOffset);
                stackMapFrameOffset += 2;
                context.currentFrameType = 0;
                context.currentFrameLocalCountDelta = numberOfLocals;
                context.currentFrameLocalCount = numberOfLocals;
                for (int local = 0; local < numberOfLocals; ++local) {
                    stackMapFrameOffset = this.readVerificationTypeInfo(stackMapFrameOffset, context.currentFrameLocalTypes, local, charBuffer, labels);
                }
                int numberOfStackItems = this.readUnsignedShort(stackMapFrameOffset);
                stackMapFrameOffset += 2;
                context.currentFrameStackCount = numberOfStackItems;
                for (int stack = 0; stack < numberOfStackItems; ++stack) {
                    stackMapFrameOffset = this.readVerificationTypeInfo(stackMapFrameOffset, context.currentFrameStackTypes, stack, charBuffer, labels);
                }
            }
        } else {
            throw new IllegalArgumentException();
        }
        context.currentFrameOffset += offsetDelta + 1;
        this.createLabel(context.currentFrameOffset, labels);
        return stackMapFrameOffset;
    }

    private int readVerificationTypeInfo(int offset, Object[] frame, int index, char[] charBuffer, AsmLabel[] labels) {
        int tag = this.classFileBuffer[offset++] & 0xFF;
        switch (tag) {
            case 0:
                frame[index] = AsmOpcodes.TOP;
                break;
            case 1:
                frame[index] = AsmOpcodes.INTEGER;
                break;
            case 2:
                frame[index] = AsmOpcodes.FLOAT;
                break;
            case 3:
                frame[index] = AsmOpcodes.DOUBLE;
                break;
            case 4:
                frame[index] = AsmOpcodes.LONG;
                break;
            case 5:
                frame[index] = AsmOpcodes.NULL;
                break;
            case 6:
                frame[index] = AsmOpcodes.UNINITIALIZED_THIS;
                break;
            case 7:
                frame[index] = this.readStringish(offset, charBuffer);
                offset += 2;
                break;
            case 8:
                frame[index] = this.createLabel(this.readUnsignedShort(offset), labels);
                offset += 2;
                break;
            default:
                throw new IllegalArgumentException();
        }
        return offset;
    }

     int getFirstAttributeOffset() {
        int currentOffset = this.header + 8 + (this.readUnsignedShort(this.header + 6) << 1);
        int membersCount = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        int attributesCount;
        while (membersCount-- > 0) {
            attributesCount = this.readUnsignedShort(currentOffset + 6);
            currentOffset += 8;
            while (attributesCount-- > 0) {
                currentOffset += 6 + this.readIntValue(currentOffset + 2);
            }
        }
        attributesCount = this.readUnsignedShort(currentOffset);
        currentOffset += 2;
        while (attributesCount-- > 0) {
            membersCount = this.readUnsignedShort(currentOffset + 6);
            currentOffset += 8;
            while (membersCount-- > 0) {
                currentOffset += 6 + this.readIntValue(currentOffset + 2);
            }
        }
        return currentOffset + 2;
    }

    private int[] readBootstrapMethodsAttribute(int maxLength) {
        char[] charBuffer = new char[maxLength];
        int currentAttributeOffset = this.getFirstAttributeOffset();
        for (int j = this.readUnsignedShort(currentAttributeOffset - 2); j > 0; --j) {
            String attributeName = this.readUTF8(currentAttributeOffset, charBuffer);
            int attributeLength = this.readIntValue(currentAttributeOffset + 2);
            currentAttributeOffset += 6;
            if ("BootstrapMethods".equals(attributeName)) {
                int[] offsets = new int[this.readUnsignedShort(currentAttributeOffset)];
                int currentBootstrapMethodOffset = currentAttributeOffset + 2;
                for (currentAttributeOffset = 0; currentAttributeOffset < offsets.length; ++currentAttributeOffset) {
                    offsets[currentAttributeOffset] = currentBootstrapMethodOffset;
                    currentBootstrapMethodOffset += 4 + (this.readUnsignedShort(currentBootstrapMethodOffset + 2) << 1);
                }
                return offsets;
            }
            currentAttributeOffset += attributeLength;
        }
        throw new IllegalArgumentException();
    }

    private AsmAttribute readAttribute(AsmAttribute[] attributePrototypes, String type, int offset, int length, char[] charBuffer, int codeAttributeOffset, AsmLabel[] labels) {
        for (AsmAttribute attributePrototype : attributePrototypes) {
            if (!attributePrototype.type.equals(type)) continue;
            return attributePrototype.read(this, offset, length, charBuffer, codeAttributeOffset, labels);
        }
        return new AsmAttribute(type).read(this, offset, length, null, -1, null);
    }

    public int readByte(int offset) {
        return this.classFileBuffer[offset] & 0xFF;
    }

    public int readUnsignedShort(int offset) {
        byte[] classBuffer = this.classFileBuffer;
        return (this.classFileBuffer[offset] & 0xFF) << 8 | classBuffer[offset + 1] & 0xFF;
    }

    private short readShort(int offset) {
        byte[] classBuffer = this.classFileBuffer;
        return (short)((this.classFileBuffer[offset] & 0xFF) << 8 | classBuffer[offset + 1] & 0xFF);
    }

    public int readIntValue(int offset) {
        byte[] classBuffer = this.classFileBuffer;
        return (this.classFileBuffer[offset] & 0xFF) << 24 | (classBuffer[offset + 1] & 0xFF) << 16 | (classBuffer[offset + 2] & 0xFF) << 8 | classBuffer[offset + 3] & 0xFF;
    }

    public long readLong(int offset) {
        long high = this.readIntValue(offset);
        long low = (long)this.readIntValue(offset + 4) & 0xFFFFFFFFL;
        return high << 32 | low;
    }

    public String readUTF8(int offset, char[] charBuffer) {
        int constantPoolEntryIndex = this.readUnsignedShort(offset);
        if (offset == 0 || constantPoolEntryIndex == 0) {
            return null;
        }
        return this.readUtf(constantPoolEntryIndex, charBuffer);
    }

     String readUtf(int constantPoolEntryIndex, char[] charBuffer) {
        String cachedValue = this.constantUtf8Values[constantPoolEntryIndex];
        if (cachedValue != null) {
            return cachedValue;
        }
        int cpInfoOffset = this.cpInfoOffsets[constantPoolEntryIndex];
        this.constantUtf8Values[constantPoolEntryIndex] = this.createString(cpInfoOffset + 2, this.readUnsignedShort(cpInfoOffset), charBuffer);
        return this.constantUtf8Values[constantPoolEntryIndex];
    }

    private String createString(int utfOffset, int utfLength, char[] charBuffer) {
        int endOffset = utfOffset + utfLength;
        int strLength = 0;
        byte[] classBuffer = this.classFileBuffer;
        while (utfOffset < endOffset) {
            byte currentByte = classBuffer[utfOffset++];
            if ((currentByte & 0x80) == 0) {
                charBuffer[strLength++] = (char)(currentByte & 0x7F);
                continue;
            }
            if ((currentByte & 0xE0) == 192) {
                charBuffer[strLength++] = (char)(((currentByte & 0x1F) << 6) + (classBuffer[utfOffset++] & 0x3F));
                continue;
            }
            charBuffer[strLength++] = (char)(((currentByte & 0xF) << 12) + ((classBuffer[utfOffset++] & 0x3F) << 6) + (classBuffer[utfOffset++] & 0x3F));
        }
        return new String(charBuffer, 0, strLength);
    }

    private String readStringish(int offset, char[] charBuffer) {
        return this.readUTF8(this.cpInfoOffsets[this.readUnsignedShort(offset)], charBuffer);
    }

    public String readString(int offset, char[] charBuffer) {
        return this.readStringish(offset, charBuffer);
    }

    private AsmConstantDynamic readConstantDynamic(int constantPoolEntryIndex, char[] charBuffer) {
        AsmConstantDynamic constantDynamic = this.constantDynamicValues[constantPoolEntryIndex];
        if (constantDynamic != null) {
            return constantDynamic;
        }
        int cpInfoOffset = this.cpInfoOffsets[constantPoolEntryIndex];
        int nameAndTypeCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(cpInfoOffset + 2)];
        String name = this.readUTF8(nameAndTypeCpInfoOffset, charBuffer);
        String descriptor = this.readUTF8(nameAndTypeCpInfoOffset + 2, charBuffer);
        cpInfoOffset = this.bootstrapMethodOffsets[this.readUnsignedShort(cpInfoOffset)];
        AsmHandle bootstrapMethod = (AsmHandle)this.readConst(this.readUnsignedShort(cpInfoOffset), charBuffer);
        Object[] bootstrapMethodArguments = new Object[this.readUnsignedShort(cpInfoOffset + 2)];
        cpInfoOffset += 4;
        for (int j = 0; j < bootstrapMethodArguments.length; ++j) {
            bootstrapMethodArguments[j] = this.readConst(this.readUnsignedShort(cpInfoOffset), charBuffer);
            cpInfoOffset += 2;
        }
        this.constantDynamicValues[constantPoolEntryIndex] = new AsmConstantDynamic(name, descriptor, bootstrapMethod, bootstrapMethodArguments);
        return this.constantDynamicValues[constantPoolEntryIndex];
    }

    public Object readConst(int constantPoolEntryIndex, char[] charBuffer) {
        int cpInfoOffset = this.cpInfoOffsets[constantPoolEntryIndex];
        switch (this.classFileBuffer[cpInfoOffset - 1]) {
            case 3:
                return this.readIntValue(cpInfoOffset);
            case 4:
                return Float.intBitsToFloat(this.readIntValue(cpInfoOffset));
            case 5:
                return this.readLong(cpInfoOffset);
            case 6:
                return Double.longBitsToDouble(this.readLong(cpInfoOffset));
            case 7:
                return AsmType.getObjectType(this.readUTF8(cpInfoOffset, charBuffer));
            case 8:
                return this.readUTF8(cpInfoOffset, charBuffer);
            case 16:
                return AsmType.getMethodType(this.readUTF8(cpInfoOffset, charBuffer));
            case 15:
                int referenceKind = this.readByte(cpInfoOffset);
                int referenceCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(cpInfoOffset + 1)];
                int nameAndTypeCpInfoOffset = this.cpInfoOffsets[this.readUnsignedShort(referenceCpInfoOffset + 2)];
                String handleOwner = this.readStringish(referenceCpInfoOffset, charBuffer);
                String name = this.readUTF8(nameAndTypeCpInfoOffset, charBuffer);
                String descriptor = this.readUTF8(nameAndTypeCpInfoOffset + 2, charBuffer);
                boolean isInterface = this.classFileBuffer[referenceCpInfoOffset - 1] == 11;
                return new AsmHandle(referenceKind, handleOwner, name, descriptor, isInterface);
            case 17:
                return this.readConstantDynamic(constantPoolEntryIndex, charBuffer);
        }
        throw new IllegalArgumentException();
    }
}

