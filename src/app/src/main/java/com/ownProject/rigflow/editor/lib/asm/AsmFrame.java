package com.ownProject.rigflow.editor.lib.asm;

class AsmFrame {
    AsmLabel owner;
    int[] inputLocals;
    int[] inputStack;
    private int[] outputLocals;
    private int[] outputStack;
    private short outputStackStart;
    short outputStackTop;
    int initializationCount;
    private int[] initializations;

    AsmFrame(AsmLabel owner) {
        this.owner = owner;
    }

    final void copyFrom(AsmFrame asmFrame) {
        this.inputLocals = asmFrame.inputLocals;
        this.inputStack = asmFrame.inputStack;
        this.outputStackStart = 0;
        this.outputLocals = asmFrame.outputLocals;
        this.outputStack = asmFrame.outputStack;
        this.outputStackTop = asmFrame.outputStackTop;
        this.initializationCount = asmFrame.initializationCount;
        this.initializations = asmFrame.initializations;
    }

    static int getAbstractTypeFromApiFormat(AsmSymbolTable asmSymbolTable, Object type) {
        if (type instanceof Integer) {
            return 0x400000 | (Integer)type;
        }
        if (type instanceof String) {
            String descriptor = AsmType.getObjectType((String)type).getDescriptor();
            return AsmFrame.getAbstractTypeFromDescriptor(asmSymbolTable, descriptor, 0);
        }
        return 0xC00000 | asmSymbolTable.addUninitializedType("", ((AsmLabel)type).bytecodeOffset);
    }

    static int getAbstractTypeFromInternalName(AsmSymbolTable asmSymbolTable, String internalName) {
        return 0x800000 | asmSymbolTable.addType(internalName);
    }

    private static int getAbstractTypeFromDescriptor(AsmSymbolTable asmSymbolTable, String descriptor, int offset) {
        switch (descriptor.charAt(offset)) {
            case 'V':
                return 0;
            case 'B': 
            case 'C': 
            case 'I': 
            case 'S': 
            case 'Z':
                return 0x400001;
            case 'F':
                return 0x400002;
            case 'J':
                return 0x400004;
            case 'D':
                return 0x400003;
            case 'L':
                return 0x800000 | asmSymbolTable.addType(descriptor.substring(offset + 1, descriptor.length() - 1));
            case '[':
                int elementDescriptorOffset = offset + 1;
                while (descriptor.charAt(elementDescriptorOffset) == '[') {
                    ++elementDescriptorOffset;
                }
                int elementType;
                switch (descriptor.charAt(elementDescriptorOffset)) {
                    case 'Z':
                        elementType = 0x400009;
                        break;
                    case 'C':
                        elementType = 0x40000B;
                        break;
                    case 'B':
                        elementType = 0x40000A;
                        break;
                    case 'S':
                        elementType = 0x40000C;
                        break;
                    case 'I':
                        elementType = 0x400001;
                        break;
                    case 'F':
                        elementType = 0x400002;
                        break;
                    case 'J':
                        elementType = 0x400004;
                        break;
                    case 'D':
                        elementType = 0x400003;
                        break;
                    case 'L':
                        descriptor = descriptor.substring(elementDescriptorOffset + 1, descriptor.length() - 1);
                        elementType = 0x800000 | asmSymbolTable.addType(descriptor);
                        break;
                    default:
                        throw new IllegalArgumentException();
                }
                return elementDescriptorOffset - offset << 26 | elementType;
        }
        throw new IllegalArgumentException();
    }

    final void setInputFrameFromDescriptor(AsmSymbolTable asmSymbolTable, int access, String descriptor, int maxLocals) {
        this.inputLocals = new int[maxLocals];
        this.inputStack = new int[0];
        int inputLocalIndex = 0;
        if ((access & 8) == 0) {
            if ((access & 0x40000) == 0) {
                int receiverLocalIndex = inputLocalIndex++;
                this.inputLocals[receiverLocalIndex] = 0x800000 | asmSymbolTable.addType(asmSymbolTable.className);
            } else {
                this.inputLocals[inputLocalIndex++] = 0x400006;
            }
        }
        for (AsmType argumentType : AsmType.getArgumentTypes(descriptor)) {
            int abstractType = AsmFrame.getAbstractTypeFromDescriptor(asmSymbolTable, argumentType.getDescriptor(), 0);
            this.inputLocals[inputLocalIndex++] = abstractType;
            if (abstractType != 0x400004 && abstractType != 0x400003) continue;
            this.inputLocals[inputLocalIndex++] = 0x400000;
        }
        while (inputLocalIndex < maxLocals) {
            this.inputLocals[inputLocalIndex++] = 0x400000;
        }
    }

    private int getLocal(int localIndex) {
        if (this.outputLocals == null || localIndex >= this.outputLocals.length) {
            return 0x1000000 | localIndex;
        }
        int abstractType = this.outputLocals[localIndex];
        if (abstractType == 0) {
            abstractType = this.outputLocals[localIndex] = 0x1000000 | localIndex;
        }
        return abstractType;
    }

    private void setLocal(int localIndex, int abstractType) {
        if (this.outputLocals == null) {
            this.outputLocals = new int[10];
        }
        int numLocals = this.outputLocals.length;
        if (localIndex >= numLocals) {
            int[] newOutputLocals = new int[Math.max(localIndex + 1, 2 * numLocals)];
            System.arraycopy(this.outputLocals, 0, newOutputLocals, 0, numLocals);
            this.outputLocals = newOutputLocals;
        }
        this.outputLocals[localIndex] = abstractType;
    }

    private void push(int abstractType) {
        if (this.outputStack == null) {
            this.outputStack = new int[10];
        }
        int outputStackLength = this.outputStack.length;
        if (this.outputStackTop >= outputStackLength) {
            int[] newOutputStack = new int[Math.max(this.outputStackTop + 1, 2 * outputStackLength)];
            System.arraycopy(this.outputStack, 0, newOutputStack, 0, outputStackLength);
            this.outputStack = newOutputStack;
        }
        this.outputStack[this.outputStackTop++] = abstractType;
        short outputStackSize = (short)(this.outputStackStart + this.outputStackTop);
        if (outputStackSize > this.owner.outputStackMax) {
            this.owner.outputStackMax = outputStackSize;
        }
    }

    private void pushDescriptor(AsmSymbolTable asmSymbolTable, String descriptor) {
        int typeDescriptorOffset = descriptor.charAt(0) == '(' ? AsmType.getReturnTypeOffset(descriptor) : 0;
        int abstractType = AsmFrame.getAbstractTypeFromDescriptor(asmSymbolTable, descriptor, typeDescriptorOffset);
        if (abstractType != 0) {
            this.push(abstractType);
            if (abstractType == 0x400004 || abstractType == 0x400003) {
                this.push(0x400000);
            }
        }
    }

    private int pop() {
        if (this.outputStackTop > 0) {
            this.outputStackTop = (short)(this.outputStackTop - 1);
            return this.outputStack[this.outputStackTop];
        }
        this.outputStackStart = (short)(this.outputStackStart - 1);
        return 0x1400000 | -this.outputStackStart;
    }

    private void popElements(int elements) {
        if (this.outputStackTop >= elements) {
            this.outputStackTop = (short)(this.outputStackTop - elements);
        } else {
            this.outputStackStart = (short)(this.outputStackStart - (elements - this.outputStackTop));
            this.outputStackTop = 0;
        }
    }

    private void popDescriptor(String descriptor) {
        char firstDescriptorChar = descriptor.charAt(0);
        if (firstDescriptorChar == '(') {
            this.popElements((AsmType.getArgumentsAndReturnSizes(descriptor) >> 2) - 1);
        } else if (firstDescriptorChar == 'J' || firstDescriptorChar == 'D') {
            this.popElements(2);
        } else {
            this.popElements(1);
        }
    }

    private int getInitializedType(AsmSymbolTable asmSymbolTable, int abstractType) {
        if (abstractType == 0x400006 || (abstractType & 0xFFC00000) == 0xC00000) {
            for (int j = 0; j < this.initializationCount; ++j) {
                int initializedType = this.initializations[j];
                int dimensions = initializedType & 0xFC000000;
                int kind = initializedType & 0x3C00000;
                int typeValue = initializedType & 0xFFFFF;
                if (kind == 0x1000000) {
                    initializedType = dimensions + this.inputLocals[typeValue];
                } else if (kind == 0x1400000) {
                    initializedType = dimensions + this.inputStack[this.inputStack.length - typeValue];
                }
                if (abstractType != initializedType) continue;
                if (abstractType == 0x400006) {
                    return 0x800000 | asmSymbolTable.addType(asmSymbolTable.className);
                }
                return 0x800000 | asmSymbolTable.addType(asmSymbolTable.typeTable[abstractType & 0xFFFFF].value);
            }
        }
        return abstractType;
    }

    void execute(int opcode, int arg, AsmSymbol argSymbol, AsmSymbolTable asmSymbolTable) {
        switch (opcode) {
            case 0: 
            case 116: 
            case 117: 
            case 118: 
            case 119: 
            case 145: 
            case 146: 
            case 147: 
            case 167: 
            case 177:
                break;
            case 1:
                this.push(0x400005);
                break;
            case 2: 
            case 3: 
            case 4: 
            case 5: 
            case 6: 
            case 7: 
            case 8: 
            case 16: 
            case 17: 
            case 21:
                this.push(0x400001);
                break;
            case 9: 
            case 10: 
            case 22:
                this.push(0x400004);
                this.push(0x400000);
                break;
            case 11: 
            case 12: 
            case 13: 
            case 23:
                this.push(0x400002);
                break;
            case 14: 
            case 15: 
            case 24:
                this.push(0x400003);
                this.push(0x400000);
                break;
            case 18:
                switch (argSymbol.tag) {
                    case 3:
                        this.push(0x400001);
                        break;
                    case 5:
                        this.push(0x400004);
                        this.push(0x400000);
                        break;
                    case 4:
                        this.push(0x400002);
                        break;
                    case 6:
                        this.push(0x400003);
                        this.push(0x400000);
                        break;
                    case 7:
                        this.push(0x800000 | asmSymbolTable.addType("java/lang/Class"));
                        break;
                    case 8:
                        this.push(0x800000 | asmSymbolTable.addType("java/lang/String"));
                        break;
                    case 16:
                        this.push(0x800000 | asmSymbolTable.addType("java/lang/invoke/MethodType"));
                        break;
                    case 15:
                        this.push(0x800000 | asmSymbolTable.addType("java/lang/invoke/MethodHandle"));
                        break;
                    case 17:
                        this.pushDescriptor(asmSymbolTable, argSymbol.value);
                        break;
                    default:
                        throw new AssertionError();
                }
                break;
            case 25:
                this.push(this.getLocal(arg));
                break;
            case 47: 
            case 143:
                this.popElements(2);
                this.push(0x400004);
                this.push(0x400000);
                break;
            case 49: 
            case 138:
                this.popElements(2);
                this.push(0x400003);
                this.push(0x400000);
                break;
            case 50:
                this.popElements(1);
                int arrayType = this.pop();
                this.push(arrayType == 0x400005 ? arrayType : arrayType - 67108864);
                break;
            case 54: 
            case 56: 
            case 58:
                int storedType = this.pop();
                this.setLocal(arg, storedType);
                if (arg > 0) {
                    int previousLocalType = this.getLocal(arg - 1);
                    if (previousLocalType == 0x400004 || previousLocalType == 0x400003) {
                        this.setLocal(arg - 1, 0x400000);
                    } else if ((previousLocalType & 0x3C00000) == 0x1000000 || (previousLocalType & 0x3C00000) == 0x1400000) {
                        this.setLocal(arg - 1, previousLocalType | 0x100000);
                    }
                }
                break;
            case 55: 
            case 57:
                this.popElements(1);
                int storedWideType = this.pop();
                this.setLocal(arg, storedWideType);
                this.setLocal(arg + 1, 0x400000);
                if (arg > 0) {
                    int previousLocalType = this.getLocal(arg - 1);
                    if (previousLocalType == 0x400004 || previousLocalType == 0x400003) {
                        this.setLocal(arg - 1, 0x400000);
                    } else if ((previousLocalType & 0x3C00000) == 0x1000000 || (previousLocalType & 0x3C00000) == 0x1400000) {
                        this.setLocal(arg - 1, previousLocalType | 0x100000);
                    }
                }
                break;
            case 79: 
            case 81: 
            case 83: 
            case 84: 
            case 85: 
            case 86:
                this.popElements(3);
                break;
            case 80: 
            case 82:
                this.popElements(4);
                break;
            case 87: 
            case 153: 
            case 154: 
            case 155: 
            case 156: 
            case 157: 
            case 158: 
            case 170: 
            case 171: 
            case 172: 
            case 174: 
            case 176: 
            case 191: 
            case 194: 
            case 195: 
            case 198: 
            case 199:
                this.popElements(1);
                break;
            case 88: 
            case 159: 
            case 160: 
            case 161: 
            case 162: 
            case 163: 
            case 164: 
            case 165: 
            case 166: 
            case 173: 
            case 175:
                this.popElements(2);
                break;
            case 89:
                int dupType = this.pop();
                this.push(dupType);
                this.push(dupType);
                break;
            case 90:
                int dupX1Top = this.pop();
                int dupX1Second = this.pop();
                this.push(dupX1Top);
                this.push(dupX1Second);
                this.push(dupX1Top);
                break;
            case 91:
                int dupX2Top = this.pop();
                int dupX2Second = this.pop();
                int dupX2Third = this.pop();
                this.push(dupX2Top);
                this.push(dupX2Third);
                this.push(dupX2Second);
                this.push(dupX2Top);
                break;
            case 92:
                int dup2Top = this.pop();
                int dup2Second = this.pop();
                this.push(dup2Second);
                this.push(dup2Top);
                this.push(dup2Second);
                this.push(dup2Top);
                break;
            case 93:
                int dup2X1Top = this.pop();
                int dup2X1Second = this.pop();
                int dup2X1Third = this.pop();
                this.push(dup2X1Second);
                this.push(dup2X1Top);
                this.push(dup2X1Third);
                this.push(dup2X1Second);
                this.push(dup2X1Top);
                break;
            case 94:
                int dup2X2Top = this.pop();
                int dup2X2Second = this.pop();
                int dup2X2Third = this.pop();
                int dup2X2Bottom = this.pop();
                this.push(dup2X2Second);
                this.push(dup2X2Top);
                this.push(dup2X2Bottom);
                this.push(dup2X2Third);
                this.push(dup2X2Second);
                this.push(dup2X2Top);
                break;
            case 95:
                int swapTop = this.pop();
                int swapSecond = this.pop();
                this.push(swapTop);
                this.push(swapSecond);
                break;
            case 46: 
            case 51: 
            case 52: 
            case 53: 
            case 96: 
            case 100: 
            case 104: 
            case 108: 
            case 112: 
            case 120: 
            case 122: 
            case 124: 
            case 126: 
            case 128: 
            case 130: 
            case 136: 
            case 142: 
            case 149: 
            case 150:
                this.popElements(2);
                this.push(0x400001);
                break;
            case 97: 
            case 101: 
            case 105: 
            case 109: 
            case 113: 
            case 127: 
            case 129: 
            case 131:
                this.popElements(4);
                this.push(0x400004);
                this.push(0x400000);
                break;
            case 48: 
            case 98: 
            case 102: 
            case 106: 
            case 110: 
            case 114: 
            case 137: 
            case 144:
                this.popElements(2);
                this.push(0x400002);
                break;
            case 99: 
            case 103: 
            case 107: 
            case 111: 
            case 115:
                this.popElements(4);
                this.push(0x400003);
                this.push(0x400000);
                break;
            case 121: 
            case 123: 
            case 125:
                this.popElements(3);
                this.push(0x400004);
                this.push(0x400000);
                break;
            case 132:
                this.setLocal(arg, 0x400001);
                break;
            case 133: 
            case 140:
                this.popElements(1);
                this.push(0x400004);
                this.push(0x400000);
                break;
            case 134:
                this.popElements(1);
                this.push(0x400002);
                break;
            case 135: 
            case 141:
                this.popElements(1);
                this.push(0x400003);
                this.push(0x400000);
                break;
            case 139: 
            case 190: 
            case 193:
                this.popElements(1);
                this.push(0x400001);
                break;
            case 148: 
            case 151: 
            case 152:
                this.popElements(4);
                this.push(0x400001);
                break;
            case 168: 
            case 169:
                throw new IllegalArgumentException("JSR/RET are not supported with computeFrames option");
            case 178:
                this.pushDescriptor(asmSymbolTable, argSymbol.value);
                break;
            case 179:
                this.popDescriptor(argSymbol.value);
                break;
            case 180:
                this.popElements(1);
                this.pushDescriptor(asmSymbolTable, argSymbol.value);
                break;
            case 181:
                this.popDescriptor(argSymbol.value);
                this.pop();
                break;
            case 182: 
            case 183: 
            case 184: 
            case 185:
                this.popDescriptor(argSymbol.value);
                if (opcode != 184) {
                    int receiverType = this.pop();
                    if (opcode == 183 && argSymbol.name.charAt(0) == '<') {
                        if (this.initializations == null) {
                            this.initializations = new int[2];
                        }
                        int initializationsLength = this.initializations.length;
                        if (this.initializationCount >= initializationsLength) {
                            int[] newInitializations = new int[Math.max(this.initializationCount + 1, 2 * initializationsLength)];
                            System.arraycopy(this.initializations, 0, newInitializations, 0, initializationsLength);
                            this.initializations = newInitializations;
                        }
                        this.initializations[this.initializationCount++] = receiverType;
                    }
                }
                this.pushDescriptor(asmSymbolTable, argSymbol.value);
                break;
            case 186:
                this.popDescriptor(argSymbol.value);
                this.pushDescriptor(asmSymbolTable, argSymbol.value);
                break;
            case 187:
                this.push(0xC00000 | asmSymbolTable.addUninitializedType(argSymbol.value, arg));
                break;
            case 188:
                this.pop();
                switch (arg) {
                    case 4:
                        this.push(0x4400009);
                        break;
                    case 5:
                        this.push(0x440000B);
                        break;
                    case 8:
                        this.push(0x440000A);
                        break;
                    case 9:
                        this.push(0x440000C);
                        break;
                    case 10:
                        this.push(0x4400001);
                        break;
                    case 6:
                        this.push(0x4400002);
                        break;
                    case 7:
                        this.push(0x4400003);
                        break;
                    case 11:
                        this.push(0x4400004);
                        break;
                    default:
                        throw new IllegalArgumentException();
                }
                break;
            case 189:
                String componentType = argSymbol.value;
                this.pop();
                if (componentType.charAt(0) == '[') {
                    this.pushDescriptor(asmSymbolTable, "[" + componentType);
                    break;
                }
                this.push(0x4800000 | asmSymbolTable.addType(componentType));
                break;
            case 192:
                String castType = argSymbol.value;
                this.pop();
                if (castType.charAt(0) == '[') {
                    this.pushDescriptor(asmSymbolTable, castType);
                    break;
                }
                this.push(0x800000 | asmSymbolTable.addType(castType));
                break;
            case 197:
                this.popElements(arg);
                this.pushDescriptor(asmSymbolTable, argSymbol.value);
                break;
            default:
                throw new IllegalArgumentException();
        }
    }

    private int getConcreteOutputType(int abstractOutputType, int numStack) {
        int dimensions = abstractOutputType & 0xFC000000;
        int kind = abstractOutputType & 0x3C00000;
        if (kind == 0x1000000) {
            int concreteOutputType = dimensions + this.inputLocals[abstractOutputType & 0xFFFFF];
            if ((abstractOutputType & 0x100000) != 0 && (concreteOutputType == 0x400004 || concreteOutputType == 0x400003)) {
                concreteOutputType = 0x400000;
            }
            return concreteOutputType;
        }
        if (kind == 0x1400000) {
            int concreteOutputType = dimensions + this.inputStack[numStack - (abstractOutputType & 0xFFFFF)];
            if ((abstractOutputType & 0x100000) != 0 && (concreteOutputType == 0x400004 || concreteOutputType == 0x400003)) {
                concreteOutputType = 0x400000;
            }
            return concreteOutputType;
        }
        return abstractOutputType;
    }

    final boolean merge(AsmSymbolTable asmSymbolTable, AsmFrame dstFrame, int catchTypeIndex) {
        boolean frameChanged = false;
        int numLocal = this.inputLocals.length;
        int numStack = this.inputStack.length;
        if (dstFrame.inputLocals == null) {
            dstFrame.inputLocals = new int[numLocal];
            frameChanged = true;
        }
        for (int localIndex = 0; localIndex < numLocal; ++localIndex) {
            int concreteType;
            if (this.outputLocals != null && localIndex < this.outputLocals.length) {
                int abstractType = this.outputLocals[localIndex];
                concreteType = abstractType == 0 ? this.inputLocals[localIndex] : this.getConcreteOutputType(abstractType, numStack);
            } else {
                concreteType = this.inputLocals[localIndex];
            }
            if (this.initializations != null) {
                concreteType = this.getInitializedType(asmSymbolTable, concreteType);
            }
            frameChanged |= AsmFrame.mergeType(asmSymbolTable, concreteType, dstFrame.inputLocals, localIndex);
        }
        if (catchTypeIndex > 0) {
            for (int localIndex = 0; localIndex < numLocal; ++localIndex) {
                frameChanged |= AsmFrame.mergeType(asmSymbolTable, this.inputLocals[localIndex], dstFrame.inputLocals, localIndex);
            }
            if (dstFrame.inputStack == null) {
                dstFrame.inputStack = new int[1];
                frameChanged = true;
            }
            frameChanged |= AsmFrame.mergeType(asmSymbolTable, catchTypeIndex, dstFrame.inputStack, 0);
            return frameChanged;
        }
        int numInputStack = this.inputStack.length + this.outputStackStart;
        if (dstFrame.inputStack == null) {
            dstFrame.inputStack = new int[numInputStack + this.outputStackTop];
            frameChanged = true;
        }
        for (int stackIndex = 0; stackIndex < numInputStack; ++stackIndex) {
            int concreteType = this.inputStack[stackIndex];
            if (this.initializations != null) {
                concreteType = this.getInitializedType(asmSymbolTable, concreteType);
            }
            frameChanged |= AsmFrame.mergeType(asmSymbolTable, concreteType, dstFrame.inputStack, stackIndex);
        }
        for (int stackIndex = 0; stackIndex < this.outputStackTop; ++stackIndex) {
            int abstractType = this.outputStack[stackIndex];
            int concreteType = this.getConcreteOutputType(abstractType, numStack);
            if (this.initializations != null) {
                concreteType = this.getInitializedType(asmSymbolTable, concreteType);
            }
            frameChanged |= AsmFrame.mergeType(asmSymbolTable, concreteType, dstFrame.inputStack, numInputStack + stackIndex);
        }
        return frameChanged;
    }

    private static boolean mergeType(AsmSymbolTable asmSymbolTable, int sourceType, int[] dstTypes, int dstIndex) {
        int dstType = dstTypes[dstIndex];
        if (dstType == sourceType) {
            return false;
        }
        int srcType = sourceType;
        if ((sourceType & 0x3FFFFFF) == 0x400005) {
            if (dstType == 0x400005) {
                return false;
            }
            srcType = 0x400005;
        }
        if (dstType == 0) {
            dstTypes[dstIndex] = srcType;
            return true;
        }
        int mergedType;
        if ((dstType & 0xFC000000) != 0 || (dstType & 0x3C00000) == 0x800000) {
            if (srcType == 0x400005) {
                return false;
            }
            if ((srcType & 0xFFC00000) == (dstType & 0xFFC00000)) {
                if ((dstType & 0x3C00000) == 0x800000) {
                    mergedType = srcType & 0xFC000000 | 0x800000 | asmSymbolTable.addMergedType(srcType & 0xFFFFF, dstType & 0xFFFFF);
                } else {
                    int mergedDimensions = -67108864 + (srcType & 0xFC000000);
                    mergedType = mergedDimensions | 0x800000 | asmSymbolTable.addType("java/lang/Object");
                }
            } else if ((srcType & 0xFC000000) != 0 || (srcType & 0x3C00000) == 0x800000) {
                int srcDimensions = srcType & 0xFC000000;
                if (srcDimensions != 0 && (srcType & 0x3C00000) != 0x800000) {
                    srcDimensions -= 67108864;
                }
                int dstDimensions = dstType & 0xFC000000;
                if (dstDimensions != 0 && (dstType & 0x3C00000) != 0x800000) {
                    dstDimensions -= 67108864;
                }
                mergedType = Math.min(srcDimensions, dstDimensions) | 0x800000 | asmSymbolTable.addType("java/lang/Object");
            } else {
                mergedType = 0x400000;
            }
        } else {
            mergedType = dstType == 0x400005 ? ((srcType & 0xFC000000) != 0 || (srcType & 0x3C00000) == 0x800000 ? srcType : 0x400000) : 0x400000;
        }
        if (mergedType != dstType) {
            dstTypes[dstIndex] = mergedType;
            return true;
        }
        return false;
    }

    final void accept(AsmMethodWriter asmMethodWriter) {
        int[] localTypes = this.inputLocals;
        int numLocal = 0;
        int numTypes = 0;
        int typeIndex = 0;
        while (typeIndex < localTypes.length) {
            int scannedType = localTypes[typeIndex];
            typeIndex += scannedType == 0x400004 || scannedType == 0x400003 ? 2 : 1;
            if (scannedType == 0x400000) {
                ++numTypes;
                continue;
            }
            numLocal += numTypes + 1;
            numTypes = 0;
        }
        int[] stackTypes = this.inputStack;
        numTypes = 0;
        typeIndex = 0;
        while (typeIndex < stackTypes.length) {
            int stackType = stackTypes[typeIndex];
            typeIndex += stackType == 0x400004 || stackType == 0x400003 ? 2 : 1;
            ++numTypes;
        }
        int frameIndex = asmMethodWriter.visitFrameStart(this.owner.bytecodeOffset, numLocal, numTypes);
        typeIndex = 0;
        while (numLocal-- > 0) {
            int localType = localTypes[typeIndex];
            typeIndex += localType == 0x400004 || localType == 0x400003 ? 2 : 1;
            asmMethodWriter.currentFrame[frameIndex++] = localType;
        }
        typeIndex = 0;
        while (numTypes-- > 0) {
            int stackType = stackTypes[typeIndex];
            typeIndex += stackType == 0x400004 || stackType == 0x400003 ? 2 : 1;
            asmMethodWriter.currentFrame[frameIndex++] = stackType;
        }
        asmMethodWriter.visitFrameEnd();
    }

    static void putAbstractType(AsmSymbolTable asmSymbolTable, int abstractType, AsmByteVector asmByteVector) {
        int arrayDimensions = (abstractType & 0xFC000000) >> 26;
        if (arrayDimensions == 0) {
            int typeValue = abstractType & 0xFFFFF;
            switch (abstractType & 0x3C00000) {
                case 0x400000:
                    asmByteVector.appendByte(typeValue);
                    break;
                case 0x800000:
                    asmByteVector.appendByte(7).putShort(asmSymbolTable.addConstantUtf8Reference(7, asmSymbolTable.typeTable[typeValue].value).index);
                    break;
                case 0xC00000:
                    asmByteVector.appendByte(8).putShort((int)asmSymbolTable.typeTable[typeValue].data);
                    break;
                default:
                    throw new AssertionError();
            }
        } else {
            StringBuilder stringBuilder = new StringBuilder();
            while (arrayDimensions-- > 0) {
                stringBuilder.append('[');
            }
            if ((abstractType & 0x3C00000) == 0x800000) {
                stringBuilder.append('L').append(asmSymbolTable.typeTable[abstractType & 0xFFFFF].value).append(';');
            } else {
                switch (abstractType & 0xFFFFF) {
                    case 9:
                        stringBuilder.append('Z');
                        break;
                    case 10:
                        stringBuilder.append('B');
                        break;
                    case 11:
                        stringBuilder.append('C');
                        break;
                    case 12:
                        stringBuilder.append('S');
                        break;
                    case 1:
                        stringBuilder.append('I');
                        break;
                    case 2:
                        stringBuilder.append('F');
                        break;
                    case 4:
                        stringBuilder.append('J');
                        break;
                    case 3:
                        stringBuilder.append('D');
                        break;
                    default:
                        throw new AssertionError();
                }
            }
            asmByteVector.appendByte(7).putShort(asmSymbolTable.addConstantClass(stringBuilder.toString()).index);
        }
    }
}

