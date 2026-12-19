package com.ownProject.rigflow.editor.lib.asm;

public final class AsmType {
    private static AsmType VOID_TYPE = new AsmType(0, "VZCBSIFJD", 0, 1);
    public static final AsmType BOOLEAN_TYPE;
    public static final AsmType CHAR_TYPE;
    public static final AsmType BYTE_TYPE;
    public static final AsmType SHORT_TYPE;
    public static final AsmType INT_TYPE;
    public static final AsmType FLOAT_TYPE;
    public static final AsmType LONG_TYPE;
    public static final AsmType DOUBLE_TYPE;
    private final int sort;
    private final String valueBuffer;
    private final int valueBegin;
    private final int valueEnd;

    private AsmType(int sort, String valueBuffer, int valueBegin, int valueEnd) {
        this.sort = sort;
        this.valueBuffer = valueBuffer;
        this.valueBegin = valueBegin;
        this.valueEnd = valueEnd;
    }

    public static AsmType getType(String typeDescriptor) {
        return AsmType.getTypeInternal(typeDescriptor, 0, typeDescriptor.length());
    }

    public static AsmType getType(Class<?> cls) {
        if (cls.isPrimitive()) {
            if (cls == Integer.TYPE) {
                return INT_TYPE;
            }
            if (cls == Void.TYPE) {
                return VOID_TYPE;
            }
            if (cls == Boolean.TYPE) {
                return BOOLEAN_TYPE;
            }
            if (cls == Byte.TYPE) {
                return BYTE_TYPE;
            }
            if (cls == Character.TYPE) {
                return CHAR_TYPE;
            }
            if (cls == Short.TYPE) {
                return SHORT_TYPE;
            }
            if (cls == Double.TYPE) {
                return DOUBLE_TYPE;
            }
            if (cls == Float.TYPE) {
                return FLOAT_TYPE;
            }
            if (cls == Long.TYPE) {
                return LONG_TYPE;
            }
            throw new AssertionError();
        }
        return AsmType.getType(AsmType.getDescriptor(cls));
    }

    private AsmType getElementType() {
        int numDimensions = this.getDimensions();
        return AsmType.getTypeInternal(this.valueBuffer, this.valueBegin + numDimensions, this.valueEnd);
    }

    public static AsmType getObjectType(String internalName) {
        return new AsmType(internalName.charAt(0) == '[' ? 9 : 12, internalName, 0, internalName.length());
    }

    public static AsmType getMethodType(String methodDescriptor) {
        return new AsmType(11, methodDescriptor, 0, methodDescriptor.length());
    }

    public static AsmType[] getArgumentTypes(String methodDescriptor) {
        int numArgumentTypes = 0;
        int currentOffset = 1;
        while (methodDescriptor.charAt(currentOffset) != ')') {
            while (methodDescriptor.charAt(currentOffset) == '[') {
                ++currentOffset;
            }
            if (methodDescriptor.charAt(currentOffset++) == 'L') {
                currentOffset = methodDescriptor.indexOf(';', currentOffset) + 1;
            }
            ++numArgumentTypes;
        }
        AsmType[] argumentTypes = new AsmType[numArgumentTypes];
        currentOffset = 1;
        int currentArgumentTypeIndex = 0;
        while (methodDescriptor.charAt(currentOffset) != ')') {
            int currentArgumentTypeOffset = currentOffset;
            while (methodDescriptor.charAt(currentOffset) == '[') {
                ++currentOffset;
            }
            if (methodDescriptor.charAt(currentOffset++) == 'L') {
                currentOffset = methodDescriptor.indexOf(';', currentOffset) + 1;
            }
            argumentTypes[currentArgumentTypeIndex++] = AsmType.getTypeInternal(methodDescriptor, currentArgumentTypeOffset, currentOffset);
        }
        return argumentTypes;
    }

    static int getReturnTypeOffset(String methodDescriptor) {
        int currentOffset = 1;
        while (methodDescriptor.charAt(currentOffset) != ')') {
            while (methodDescriptor.charAt(currentOffset) == '[') {
                ++currentOffset;
            }
            if (methodDescriptor.charAt(currentOffset++) != 'L') continue;
            currentOffset = methodDescriptor.indexOf(';', currentOffset) + 1;
        }
        return currentOffset + 1;
    }

    private static AsmType getTypeInternal(String descriptorBuffer, int descriptorBegin, int descriptorEnd) {
        switch (descriptorBuffer.charAt(descriptorBegin)) {
            case 'V':
                return VOID_TYPE;
            case 'Z':
                return BOOLEAN_TYPE;
            case 'C':
                return CHAR_TYPE;
            case 'B':
                return BYTE_TYPE;
            case 'S':
                return SHORT_TYPE;
            case 'I':
                return INT_TYPE;
            case 'F':
                return FLOAT_TYPE;
            case 'J':
                return LONG_TYPE;
            case 'D':
                return DOUBLE_TYPE;
            case '[':
                return new AsmType(9, descriptorBuffer, descriptorBegin, descriptorEnd);
            case 'L':
                return new AsmType(10, descriptorBuffer, descriptorBegin + 1, descriptorEnd - 1);
            case '(':
                return new AsmType(11, descriptorBuffer, descriptorBegin, descriptorEnd);
        }
        throw new IllegalArgumentException();
    }

    public String getClassName() {
        switch (this.sort) {
            case 0:
                return "void";
            case 1:
                return "boolean";
            case 2:
                return "char";
            case 3:
                return "byte";
            case 4:
                return "short";
            case 5:
                return "int";
            case 6:
                return "float";
            case 7:
                return "long";
            case 8:
                return "double";
            case 9:
                StringBuilder stringBuilder = new StringBuilder(this.getElementType().getClassName());
                for (int j = this.getDimensions(); j > 0; --j) {
                    stringBuilder.append("[]");
                }
                return stringBuilder.toString();
            case 10: 
            case 12:
                return this.valueBuffer.substring(this.valueBegin, this.valueEnd).replace('/', '.');
        }
        throw new AssertionError();
    }

    public String getInternalName() {
        return this.valueBuffer.substring(this.valueBegin, this.valueEnd);
    }

    public String getDescriptor() {
        if (this.sort == 10) {
            return this.valueBuffer.substring(this.valueBegin - 1, this.valueEnd + 1);
        }
        if (this.sort == 12) {
            return "L" + this.valueBuffer.substring(this.valueBegin, this.valueEnd) + ';';
        }
        return this.valueBuffer.substring(this.valueBegin, this.valueEnd);
    }

    public static String getDescriptor(Class<?> cls) {
        StringBuilder stringBuilder = new StringBuilder();
        AsmType.appendDescriptor(cls, stringBuilder);
        return stringBuilder.toString();
    }

    private static void appendDescriptor(Class<?> cls, StringBuilder stringBuilder) {
        while (cls.isArray()) {
            stringBuilder.append('[');
            cls = cls.getComponentType();
        }
        if (cls.isPrimitive()) {
            char descriptorChar;
            if (cls == Integer.TYPE) {
                descriptorChar = 'I';
            } else if (cls == Void.TYPE) {
                descriptorChar = 'V';
            } else if (cls == Boolean.TYPE) {
                descriptorChar = 'Z';
            } else if (cls == Byte.TYPE) {
                descriptorChar = 'B';
            } else if (cls == Character.TYPE) {
                descriptorChar = 'C';
            } else if (cls == Short.TYPE) {
                descriptorChar = 'S';
            } else if (cls == Double.TYPE) {
                descriptorChar = 'D';
            } else if (cls == Float.TYPE) {
                descriptorChar = 'F';
            } else if (cls == Long.TYPE) {
                descriptorChar = 'J';
            } else {
                throw new AssertionError();
            }
            stringBuilder.append(descriptorChar);
        } else {
            stringBuilder.append('L').append(cls.getName().replace('.', '/')).append(';');
        }
    }

    public int getSort() {
        return this.sort == 12 ? 10 : this.sort;
    }

    private int getDimensions() {
        int numDimensions = 1;
        while (this.valueBuffer.charAt(this.valueBegin + numDimensions) == '[') {
            ++numDimensions;
        }
        return numDimensions;
    }

    public static int getArgumentsAndReturnSizes(String methodDescriptor) {
        int argumentsSize = 1;
        int currentOffset = 1;
        char currentChar = methodDescriptor.charAt(currentOffset);
        while (currentChar != ')') {
            if (currentChar == 'J' || currentChar == 'D') {
                ++currentOffset;
                argumentsSize += 2;
            } else {
                while (methodDescriptor.charAt(currentOffset) == '[') {
                    ++currentOffset;
                }
                if (methodDescriptor.charAt(currentOffset++) == 'L') {
                    currentOffset = methodDescriptor.indexOf(';', currentOffset) + 1;
                }
                ++argumentsSize;
            }
            currentChar = methodDescriptor.charAt(currentOffset);
        }
        currentChar = methodDescriptor.charAt(currentOffset + 1);
        if (currentChar == 'V') {
            return argumentsSize << 2;
        }
        int returnSize = currentChar == 'J' || currentChar == 'D' ? 2 : 1;
        return argumentsSize << 2 | returnSize;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AsmType)) {
            return false;
        }
        AsmType asmType = (AsmType)other;
        if ((this.sort == 12 ? 10 : this.sort) != (asmType.sort == 12 ? 10 : asmType.sort)) {
            return false;
        }
        int end = this.valueEnd;
        int begin = this.valueBegin;
        int otherEnd = asmType.valueEnd;
        int otherBegin = asmType.valueBegin;
        if (end - begin != otherEnd - otherBegin) {
            return false;
        }
        while (begin < end) {
            if (this.valueBuffer.charAt(begin) != asmType.valueBuffer.charAt(otherBegin)) {
                return false;
            }
            ++begin;
            ++otherBegin;
        }
        return true;
    }

    public int hashCode() {
        int hash = 13 * (this.sort == 12 ? 10 : this.sort);
        if (this.sort >= 9) {
            int end = this.valueEnd;
            for (int j = this.valueBegin; j < end; ++j) {
                hash = 17 * (hash + this.valueBuffer.charAt(j));
            }
        }
        return hash;
    }

    public String toString() {
        return this.getDescriptor();
    }

    static {
        BOOLEAN_TYPE = new AsmType(1, "VZCBSIFJD", 1, 2);
        CHAR_TYPE = new AsmType(2, "VZCBSIFJD", 2, 3);
        BYTE_TYPE = new AsmType(3, "VZCBSIFJD", 3, 4);
        SHORT_TYPE = new AsmType(4, "VZCBSIFJD", 4, 5);
        INT_TYPE = new AsmType(5, "VZCBSIFJD", 5, 6);
        FLOAT_TYPE = new AsmType(6, "VZCBSIFJD", 6, 7);
        LONG_TYPE = new AsmType(7, "VZCBSIFJD", 7, 8);
        DOUBLE_TYPE = new AsmType(8, "VZCBSIFJD", 8, 9);
    }
}

