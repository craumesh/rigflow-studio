package com.ownProject.rigflow.editor.lib.asm;

final class AsmAnnotationWriter extends AsmAnnotationVisitor {
    private final AsmSymbolTable symbolTable;
    private final boolean useNamedValues;
    private final AsmByteVector annotation;
    private final int numElementValuePairsOffset;
    private int numElementValuePairs;
    private final AsmAnnotationWriter previousAnnotation;
    private AsmAnnotationWriter nextAnnotation;

    AsmAnnotationWriter(AsmSymbolTable symbolTable, boolean useNamedValues, AsmByteVector annotation, AsmAnnotationWriter previousAnnotation) {
        super(458752);
        this.symbolTable = symbolTable;
        this.useNamedValues = useNamedValues;
        this.annotation = annotation;
        this.numElementValuePairsOffset = annotation.length == 0 ? -1 : annotation.length - 2;
        this.previousAnnotation = previousAnnotation;
        if (previousAnnotation != null) {
            previousAnnotation.nextAnnotation = this;
        }
    }

    static AsmAnnotationWriter create(AsmSymbolTable symbolTable, String descriptor, AsmAnnotationWriter previousAnnotation) {
        AsmByteVector annotation = new AsmByteVector();
        annotation.putShort(symbolTable.addConstantUtf8(descriptor)).putShort(0);
        return new AsmAnnotationWriter(symbolTable, true, annotation, previousAnnotation);
    }

    static AsmAnnotationWriter create(AsmSymbolTable symbolTable, int typeRef, AsmTypePath typePath, String descriptor, AsmAnnotationWriter previousAnnotation) {
        AsmByteVector typeAnnotationOutput = new AsmByteVector();
        switch (typeRef >>> 24) {
            case 0: 
            case 1: 
            case 22:
                typeAnnotationOutput.putShort(typeRef >>> 16);
                break;
            case 19: 
            case 20: 
            case 21:
                typeAnnotationOutput.appendByte(typeRef >>> 24);
                break;
            case 71: 
            case 72: 
            case 73: 
            case 74: 
            case 75:
                typeAnnotationOutput.putInt(typeRef);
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
                typeAnnotationOutput.put12(typeRef >>> 24, (typeRef & 0xFFFF00) >> 8);
                break;
            default:
                throw new IllegalArgumentException();
        }
        AsmTypePath.put(typePath, typeAnnotationOutput);
        typeAnnotationOutput.putShort(symbolTable.addConstantUtf8(descriptor)).putShort(0);
        return new AsmAnnotationWriter(symbolTable, true, typeAnnotationOutput, previousAnnotation);
    }

    public void visit(String name, Object value) {
        ++this.numElementValuePairs;
        if (this.useNamedValues) {
            this.annotation.putShort(this.symbolTable.addConstantUtf8(name));
        }
        if (value instanceof String) {
            this.annotation.put12(115, this.symbolTable.addConstantUtf8((String)value));
        } else if (value instanceof Byte) {
            byte byteValue = (Byte)value;
            this.annotation.put12(66, this.symbolTable.addConstantIntegerOrFloat(3, (int)byteValue).index);
        } else if (value instanceof Boolean) {
            int booleanValue = (Boolean)value ? 1 : 0;
            this.annotation.put12(90, this.symbolTable.addConstantIntegerOrFloat(3, booleanValue).index);
        } else if (value instanceof Character) {
            char charValue = (Character)value;
            this.annotation.put12(67, this.symbolTable.addConstantIntegerOrFloat(3, (int)charValue).index);
        } else if (value instanceof Short) {
            short shortValue = (Short)value;
            this.annotation.put12(83, this.symbolTable.addConstantIntegerOrFloat(3, (int)shortValue).index);
        } else if (value instanceof AsmType) {
            this.annotation.put12(99, this.symbolTable.addConstantUtf8(((AsmType)value).getDescriptor()));
        } else if (value instanceof byte[]) {
            byte[] byteArray = (byte[])value;
            this.annotation.put12(91, byteArray.length);
            for (byte byteElement : byteArray) {
                this.annotation.put12(66, this.symbolTable.addConstantIntegerOrFloat(3, (int)byteElement).index);
            }
        } else if (value instanceof boolean[]) {
            boolean[] booleanArray = (boolean[])value;
            this.annotation.put12(91, booleanArray.length);
            for (boolean booleanElement : booleanArray) {
                this.annotation.put12(90, this.symbolTable.addConstantIntegerOrFloat(3, (booleanElement ? 1 : 0)).index);
            }
        } else if (value instanceof short[]) {
            short[] shortArray = (short[])value;
            this.annotation.put12(91, shortArray.length);
            for (short shortElement : shortArray) {
                this.annotation.put12(83, this.symbolTable.addConstantIntegerOrFloat(3, (int)shortElement).index);
            }
        } else if (value instanceof char[]) {
            char[] charArray = (char[])value;
            this.annotation.put12(91, charArray.length);
            for (char charElement : charArray) {
                this.annotation.put12(67, this.symbolTable.addConstantIntegerOrFloat(3, (int)charElement).index);
            }
        } else if (value instanceof int[]) {
            int[] intArray = (int[])value;
            this.annotation.put12(91, intArray.length);
            for (int intElement : intArray) {
                this.annotation.put12(73, this.symbolTable.addConstantIntegerOrFloat(3, intElement).index);
            }
        } else if (value instanceof long[]) {
            long[] longArray = (long[])value;
            this.annotation.put12(91, longArray.length);
            for (long longElement : longArray) {
                this.annotation.put12(74, this.symbolTable.addConstantLongOrDouble(5, longElement).index);
            }
        } else if (value instanceof float[]) {
            float[] floatArray = (float[])value;
            this.annotation.put12(91, floatArray.length);
            for (float floatElement : floatArray) {
                this.annotation.put12(70, this.symbolTable.addConstantFloat(floatElement).index);
            }
        } else if (value instanceof double[]) {
            double[] doubleArray = (double[])value;
            this.annotation.put12(91, doubleArray.length);
            for (double doubleElement : doubleArray) {
                this.annotation.put12(68, this.symbolTable.addConstantDouble(doubleElement).index);
            }
        } else {
            AsmSymbol constantSymbol = this.symbolTable.addConstant(value);
            this.annotation.put12(".s.IFJDCS".charAt(constantSymbol.tag), constantSymbol.index);
        }
    }

    public void visitEnum(String name, String descriptor, String value) {
        ++this.numElementValuePairs;
        if (this.useNamedValues) {
            this.annotation.putShort(this.symbolTable.addConstantUtf8(name));
        }
        this.annotation.put12(101, this.symbolTable.addConstantUtf8(descriptor)).putShort(this.symbolTable.addConstantUtf8(value));
    }

    public AsmAnnotationVisitor visitAnnotation(String name, String descriptor) {
        ++this.numElementValuePairs;
        if (this.useNamedValues) {
            this.annotation.putShort(this.symbolTable.addConstantUtf8(name));
        }
        this.annotation.put12(64, this.symbolTable.addConstantUtf8(descriptor)).putShort(0);
        return new AsmAnnotationWriter(this.symbolTable, true, this.annotation, null);
    }

    public AsmAnnotationVisitor visitArray(String name) {
        ++this.numElementValuePairs;
        if (this.useNamedValues) {
            this.annotation.putShort(this.symbolTable.addConstantUtf8(name));
        }
        this.annotation.put12(91, 0);
        return new AsmAnnotationWriter(this.symbolTable, false, this.annotation, null);
    }

    public void visitEnd() {
        if (this.numElementValuePairsOffset != -1) {
            byte[] data = this.annotation.data;
            this.annotation.data[this.numElementValuePairsOffset] = (byte)(this.numElementValuePairs >>> 8);
            data[this.numElementValuePairsOffset + 1] = (byte)this.numElementValuePairs;
        }
    }

     int computeAnnotationsSize(String attributeName) {
        if (attributeName != null) {
            this.symbolTable.addConstantUtf8(attributeName);
        }
        int attributeSize = 8;
        AsmAnnotationWriter annotationWriter = this;
        while (annotationWriter != null) {
            attributeSize += annotationWriter.annotation.length;
            annotationWriter = annotationWriter.previousAnnotation;
        }
        return attributeSize;
    }

    static int computeAnnotationsSize(AsmAnnotationWriter lastRuntimeVisibleAnnotation, AsmAnnotationWriter lastRuntimeInvisibleAnnotation, AsmAnnotationWriter lastRuntimeVisibleTypeAnnotation, AsmAnnotationWriter lastRuntimeInvisibleTypeAnnotation) {
        int size = 0;
        if (lastRuntimeVisibleAnnotation != null) {
            size += lastRuntimeVisibleAnnotation.computeAnnotationsSize("RuntimeVisibleAnnotations");
        }
        if (lastRuntimeInvisibleAnnotation != null) {
            size += lastRuntimeInvisibleAnnotation.computeAnnotationsSize("RuntimeInvisibleAnnotations");
        }
        if (lastRuntimeVisibleTypeAnnotation != null) {
            size += lastRuntimeVisibleTypeAnnotation.computeAnnotationsSize("RuntimeVisibleTypeAnnotations");
        }
        if (lastRuntimeInvisibleTypeAnnotation != null) {
            size += lastRuntimeInvisibleTypeAnnotation.computeAnnotationsSize("RuntimeInvisibleTypeAnnotations");
        }
        return size;
    }

     void putAnnotations(int attributeNameIndex, AsmByteVector output) {
        int attributeLength = 2;
        int numAnnotations = 0;
        AsmAnnotationWriter annotationWriter = this;
        AsmAnnotationWriter firstAnnotation = null;
        while (annotationWriter != null) {
            annotationWriter.visitEnd();
            attributeLength += annotationWriter.annotation.length;
            ++numAnnotations;
            firstAnnotation = annotationWriter;
            annotationWriter = annotationWriter.previousAnnotation;
        }
        output.putShort(attributeNameIndex);
        output.putInt(attributeLength);
        output.putShort(numAnnotations);
        annotationWriter = firstAnnotation;
        while (annotationWriter != null) {
            output.putByteArray(annotationWriter.annotation.data, 0, annotationWriter.annotation.length);
            annotationWriter = annotationWriter.nextAnnotation;
        }
    }

    static void putAnnotations(AsmSymbolTable symbolTable, AsmAnnotationWriter lastRuntimeVisibleAnnotation, AsmAnnotationWriter lastRuntimeInvisibleAnnotation, AsmAnnotationWriter lastRuntimeVisibleTypeAnnotation, AsmAnnotationWriter lastRuntimeInvisibleTypeAnnotation, AsmByteVector output) {
        if (lastRuntimeVisibleAnnotation != null) {
            lastRuntimeVisibleAnnotation.putAnnotations(symbolTable.addConstantUtf8("RuntimeVisibleAnnotations"), output);
        }
        if (lastRuntimeInvisibleAnnotation != null) {
            lastRuntimeInvisibleAnnotation.putAnnotations(symbolTable.addConstantUtf8("RuntimeInvisibleAnnotations"), output);
        }
        if (lastRuntimeVisibleTypeAnnotation != null) {
            lastRuntimeVisibleTypeAnnotation.putAnnotations(symbolTable.addConstantUtf8("RuntimeVisibleTypeAnnotations"), output);
        }
        if (lastRuntimeInvisibleTypeAnnotation != null) {
            lastRuntimeInvisibleTypeAnnotation.putAnnotations(symbolTable.addConstantUtf8("RuntimeInvisibleTypeAnnotations"), output);
        }
    }

    static int computeParameterAnnotationsSize(String attributeName, AsmAnnotationWriter[] annotationWriters, int annotableParameterCount) {
        int attributeSize = 7 + 2 * annotableParameterCount;
        for (int j = 0; j < annotableParameterCount; ++j) {
            AsmAnnotationWriter annotationWriter = annotationWriters[j];
            attributeSize += annotationWriter == null ? 0 : annotationWriter.computeAnnotationsSize(attributeName) - 8;
        }
        return attributeSize;
    }

    static void putParameterAnnotations(int attributeNameIndex, AsmAnnotationWriter[] annotationWriters, int annotableParameterCount, AsmByteVector output) {
        int attributeLength = 1 + 2 * annotableParameterCount;
        int parameterIndex;
        AsmAnnotationWriter annotationWriter;
        for (parameterIndex = 0; parameterIndex < annotableParameterCount; ++parameterIndex) {
            annotationWriter = annotationWriters[parameterIndex];
            attributeLength += annotationWriter == null ? 0 : annotationWriter.computeAnnotationsSize(null) - 8;
        }
        output.putShort(attributeNameIndex);
        output.putInt(attributeLength);
        output.appendByte(annotableParameterCount);
        for (parameterIndex = 0; parameterIndex < annotableParameterCount; ++parameterIndex) {
            annotationWriter = annotationWriters[parameterIndex];
            AsmAnnotationWriter firstAnnotation = null;
            attributeLength = 0;
            while (annotationWriter != null) {
                annotationWriter.visitEnd();
                ++attributeLength;
                firstAnnotation = annotationWriter;
                annotationWriter = annotationWriter.previousAnnotation;
            }
            output.putShort(attributeLength);
            annotationWriter = firstAnnotation;
            while (annotationWriter != null) {
                output.putByteArray(annotationWriter.annotation.data, 0, annotationWriter.annotation.length);
                annotationWriter = annotationWriter.nextAnnotation;
            }
        }
    }
}

