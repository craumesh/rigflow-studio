package com.ownProject.rigflow.editor.lib.asm;

final class AsmSymbolTable {
    final AsmClassWriter asmClassWriter;
    final AsmClassReader asmClassReader;
    int majorVersion;
    String className;
    private int entryCount;
    private AsmSymbolEntry[] entries;
    int constantPoolCount;
    AsmByteVector constantPool;
    int bootstrapMethodCount;
    AsmByteVector bootstrapMethods;
    private int typeCount;
    AsmSymbolEntry[] typeTable;

    AsmSymbolTable(AsmClassWriter classWriter) {
        this.asmClassWriter = classWriter;
        this.asmClassReader = null;
        this.entries = new AsmSymbolEntry[256];
        this.constantPoolCount = 1;
        this.constantPool = new AsmByteVector();
    }

    AsmSymbolTable(AsmClassWriter classWriter, AsmClassReader classReader) {
        this.asmClassWriter = classWriter;
        this.asmClassReader = classReader;
        byte[] bytes = classReader.classFileBuffer;
        int constantPoolOffset = classReader.cpInfoOffsets[1] - 1;
        int constantPoolLength = classReader.header - constantPoolOffset;
        this.constantPoolCount = classReader.cpInfoOffsets.length;
        this.constantPool = new AsmByteVector(constantPoolLength);
        this.constantPool.putByteArray(bytes, constantPoolOffset, constantPoolLength);
        this.entries = new AsmSymbolEntry[this.constantPoolCount << 1];
        char[] charBuffer = new char[classReader.maxStringLength];
        boolean hasBootstrapMethods = false;
        byte itemTag;
        for (int j = 1; j < this.constantPoolCount; j += itemTag == 5 || itemTag == 6 ? 2 : 1) {
            int itemOffset = classReader.cpInfoOffsets[j];
            itemTag = bytes[itemOffset - 1];
            switch (itemTag) {
                case 9:
                case 10:
                case 11:
                    int nameAndTypeOffset = classReader.cpInfoOffsets[classReader.readUnsignedShort(itemOffset + 2)];
                    String memberDescriptor = classReader.readUTF8(nameAndTypeOffset + 2, charBuffer);
                    String memberName = classReader.readUTF8(nameAndTypeOffset, charBuffer);
                    String memberOwner = classReader.readString(itemOffset, charBuffer);
                    this.add(new AsmSymbolEntry(j, itemTag, memberOwner, memberName, memberDescriptor, 0L, AsmSymbolTable.hash(itemTag, memberOwner, memberName, memberDescriptor)));
                    continue;
                case 3:
                case 4:
                    int intBits = classReader.readIntValue(itemOffset);
                    this.add(new AsmSymbolEntry(j, itemTag, intBits, Integer.MAX_VALUE & itemTag + intBits));
                    continue;
                case 12:
                    String nameAndTypeDescriptor = classReader.readUTF8(itemOffset + 2, charBuffer);
                    String nameAndTypeName = classReader.readUTF8(itemOffset, charBuffer);
                    this.add(new AsmSymbolEntry(j, 12, nameAndTypeName, nameAndTypeDescriptor, AsmSymbolTable.hash(12, nameAndTypeName, nameAndTypeDescriptor)));
                    continue;
                case 5:
                case 6:
                    long longBits = classReader.readLong(itemOffset);
                    this.add(new AsmSymbolEntry(j, itemTag, longBits, AsmSymbolTable.hash(itemTag, longBits)));
                    continue;
                case 1:
                    String utf8Value = classReader.readUtf(j, charBuffer);
                    this.add(new AsmSymbolEntry(j, 1, utf8Value, AsmSymbolTable.hash(1, utf8Value)));
                    continue;
                case 15:
                    int referenceOffset = classReader.cpInfoOffsets[classReader.readUnsignedShort(itemOffset + 1)];
                    int handleNameAndTypeOffset = classReader.cpInfoOffsets[classReader.readUnsignedShort(referenceOffset + 2)];
                    String handleDescriptor = classReader.readUTF8(handleNameAndTypeOffset + 2, charBuffer);
                    String handleName = classReader.readUTF8(handleNameAndTypeOffset, charBuffer);
                    String handleOwner = classReader.readString(referenceOffset, charBuffer);
                    int referenceKind = classReader.readByte(itemOffset);
                    int handleHash = AsmSymbolTable.hash(15, handleOwner, handleName, handleDescriptor, referenceKind);
                    this.add(new AsmSymbolEntry(j, 15, handleOwner, handleName, handleDescriptor, referenceKind, handleHash));
                    continue;
                case 17:
                case 18:
                    hasBootstrapMethods = true;
                    int dynamicNameAndTypeOffset = classReader.cpInfoOffsets[classReader.readUnsignedShort(itemOffset + 2)];
                    int bootstrapMethodIndex = classReader.readUnsignedShort(itemOffset);
                    String dynamicDescriptor = classReader.readUTF8(dynamicNameAndTypeOffset + 2, charBuffer);
                    String dynamicName = classReader.readUTF8(dynamicNameAndTypeOffset, charBuffer);
                    int dynamicHash = AsmSymbolTable.hash(itemTag, dynamicName, dynamicDescriptor, bootstrapMethodIndex);
                    this.add(new AsmSymbolEntry(j, itemTag, null, dynamicName, dynamicDescriptor, bootstrapMethodIndex, dynamicHash));
                    continue;
                case 7:
                case 8:
                case 16:
                case 19:
                case 20:
                    String referencedName = classReader.readUTF8(itemOffset, charBuffer);
                    this.add(new AsmSymbolEntry(j, itemTag, referencedName, AsmSymbolTable.hash(itemTag, referencedName)));
                    continue;
                default:
                    throw new IllegalArgumentException();
            }
        }
        if (hasBootstrapMethods) {
            this.copyBootstrapMethods(classReader, charBuffer);
        }
    }

    private void copyBootstrapMethods(AsmClassReader classReader, char[] charBuffer) {
        byte[] inputBytes = classReader.classFileBuffer;
        int currentAttributeOffset = classReader.getFirstAttributeOffset();
        for (int attributesCount = classReader.readUnsignedShort(currentAttributeOffset - 2); attributesCount > 0; --attributesCount) {
            String attributeName = classReader.readUTF8(currentAttributeOffset, charBuffer);
            if ("BootstrapMethods".equals(attributeName)) {
                this.bootstrapMethodCount = classReader.readUnsignedShort(currentAttributeOffset + 6);
                break;
            }
            currentAttributeOffset += 6 + classReader.readIntValue(currentAttributeOffset + 2);
        }
        if (this.bootstrapMethodCount > 0) {
            int bootstrapMethodsOffset = currentAttributeOffset + 8;
            int bootstrapMethodsLength = classReader.readIntValue(currentAttributeOffset + 2) - 2;
            this.bootstrapMethods = new AsmByteVector(bootstrapMethodsLength);
            this.bootstrapMethods.putByteArray(inputBytes, bootstrapMethodsOffset, bootstrapMethodsLength);
            int currentOffset = bootstrapMethodsOffset;
            for (int bootstrapMethodIndex = 0; bootstrapMethodIndex < this.bootstrapMethodCount; ++bootstrapMethodIndex) {
                int offset = currentOffset - bootstrapMethodsOffset;
                int bootstrapMethodRef = classReader.readUnsignedShort(currentOffset);
                currentOffset += 2;
                int numBootstrapArguments = classReader.readUnsignedShort(currentOffset);
                currentOffset += 2;
                int bootstrapHash = classReader.readConst(bootstrapMethodRef, charBuffer).hashCode();
                while (numBootstrapArguments-- > 0) {
                    int bootstrapArgument = classReader.readUnsignedShort(currentOffset);
                    currentOffset += 2;
                    bootstrapHash ^= classReader.readConst(bootstrapArgument, charBuffer).hashCode();
                }
                this.add(new AsmSymbolEntry(bootstrapMethodIndex, 64, offset, bootstrapHash & Integer.MAX_VALUE));
            }
        }
    }

     int computeBootstrapMethodsSize() {
        if (this.bootstrapMethods != null) {
            this.addConstantUtf8("BootstrapMethods");
            return 8 + this.bootstrapMethods.length;
        }
        return 0;
    }

    private AsmSymbolEntry get(int hash) {
        return this.entries[hash % this.entries.length];
    }

    private AsmSymbolEntry put(AsmSymbolEntry entry) {
        int bucketIndex;
        if (this.entryCount > this.entries.length * 3 / 4) {
            bucketIndex = this.entries.length;
            int newCapacity = (bucketIndex << 1) + 1;
            AsmSymbolEntry[] newEntries = new AsmSymbolEntry[newCapacity];
            --bucketIndex;
            while (bucketIndex >= 0) {
                AsmSymbolEntry currentEntry = this.entries[bucketIndex];
                while (currentEntry != null) {
                    int newBucketIndex = currentEntry.hash % newCapacity;
                    AsmSymbolEntry nextEntry = currentEntry.next;
                    currentEntry.next = newEntries[newBucketIndex];
                    newEntries[newBucketIndex] = currentEntry;
                    currentEntry = nextEntry;
                }
                --bucketIndex;
            }
            this.entries = newEntries;
        }
        ++this.entryCount;
        bucketIndex = entry.hash % this.entries.length;
        entry.next = this.entries[bucketIndex];
        this.entries[bucketIndex] = entry;
        return this.entries[bucketIndex];
    }

    private void add(AsmSymbolEntry entry) {
        ++this.entryCount;
        int bucketIndex = entry.hash % this.entries.length;
        entry.next = this.entries[bucketIndex];
        this.entries[bucketIndex] = entry;
    }

     AsmSymbol addConstant(Object constant) {
        if (constant instanceof Integer) {
            int integerConstant = (Integer)constant;
            return this.addConstantIntegerOrFloat(3, integerConstant);
        }
        if (constant instanceof Byte) {
            int byteConstant = ((Byte)constant).intValue();
            return this.addConstantIntegerOrFloat(3, byteConstant);
        }
        if (constant instanceof Character) {
            char charConstant = (Character)constant;
            return this.addConstantIntegerOrFloat(3, (int)charConstant);
        }
        if (constant instanceof Short) {
            int shortConstant = ((Short)constant).intValue();
            return this.addConstantIntegerOrFloat(3, shortConstant);
        }
        if (constant instanceof Boolean) {
            int booleanConstant = (Boolean)constant ? 1 : 0;
            return this.addConstantIntegerOrFloat(3, booleanConstant);
        }
        if (constant instanceof Float) {
            return this.addConstantFloat((Float)constant);
        }
        if (constant instanceof Long) {
            return this.addConstantLongOrDouble(5, (Long)constant);
        }
        if (constant instanceof Double) {
            return this.addConstantDouble((Double)constant);
        }
        if (constant instanceof String) {
            return this.addConstantUtf8Reference(8, (String)constant);
        }
        if (constant instanceof AsmType) {
            AsmType asmType = (AsmType)constant;
            int sort = asmType.getSort();
            if (sort == 10) {
                return this.addConstantUtf8Reference(7, asmType.getInternalName());
            }
            if (sort == 11) {
                return this.addConstantUtf8Reference(16, asmType.getDescriptor());
            }
            return this.addConstantUtf8Reference(7, asmType.getDescriptor());
        }
        if (constant instanceof AsmHandle) {
            AsmHandle handle = (AsmHandle)constant;
            return this.addConstantMethodHandle(handle.tag, handle.owner, handle.name, handle.descriptor, handle.isInterface);
        }
        if (constant instanceof AsmConstantDynamic) {
            AsmConstantDynamic constantDynamic = (AsmConstantDynamic)constant;
            AsmConstantDynamic argumentsConstant = constantDynamic;
            return this.addConstantDynamic(constantDynamic.name, constantDynamic.descriptor, constantDynamic.bootstrapMethod, argumentsConstant.bootstrapMethodArguments);
        }
        throw new IllegalArgumentException("value " + constant);
    }

     AsmSymbol addConstantClass(String value) {
        return this.addConstantUtf8Reference(7, value);
    }

     AsmSymbol addConstantFieldref(String owner, String name, String descriptor) {
        return this.addConstantMemberReference(9, owner, name, descriptor);
    }

     AsmSymbol addConstantMethodref(String owner, String name, String descriptor, boolean isInterface) {
        int tag = isInterface ? 11 : 10;
        return this.addConstantMemberReference(tag, owner, name, descriptor);
    }

    private AsmSymbolEntry addConstantMemberReference(int tag, String owner, String name, String descriptor) {
        int hash = AsmSymbolTable.hash(tag, owner, name, descriptor);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == tag && entry.hash == hash && entry.owner.equals(owner) && entry.name.equals(name) && entry.value.equals(descriptor)) {
                return entry;
            }
            entry = entry.next;
        }
        this.constantPool.put122(tag, this.addConstantUtf8Reference(7, owner).index, this.addConstantNameAndType(name, descriptor));
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, tag, owner, name, descriptor, 0L, hash));
    }

     AsmSymbol addConstantFloat(float value) {
        return this.addConstantIntegerOrFloat(4, Float.floatToRawIntBits(value));
    }

    AsmSymbol addConstantIntegerOrFloat(int tag, int numericValue) {
        int hash = Integer.MAX_VALUE & tag + numericValue;
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == tag && entry.hash == hash && entry.data == numericValue) {
                return entry;
            }
            entry = entry.next;
        }
        this.constantPool.appendByte(tag).putInt(numericValue);
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, tag, numericValue, hash));
    }

     AsmSymbol addConstantDouble(double value) {
        return this.addConstantLongOrDouble(6, Double.doubleToRawLongBits(value));
    }

    AsmSymbol addConstantLongOrDouble(int tag, long value) {
        int hash = AsmSymbolTable.hash(tag, value);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == tag && entry.hash == hash && entry.data == value) {
                return entry;
            }
            entry = entry.next;
        }
        int constantIndex = this.constantPoolCount;
        this.constantPool.appendByte(tag).putLong(value);
        this.constantPoolCount += 2;
        return this.put(new AsmSymbolEntry(constantIndex, tag, value, hash));
    }

     int addConstantNameAndType(String name, String descriptor) {
        int hash = AsmSymbolTable.hash(12, name, descriptor);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 12 && entry.hash == hash && entry.name.equals(name) && entry.value.equals(descriptor)) {
                return entry.index;
            }
            entry = entry.next;
        }
        this.constantPool.put122(12, this.addConstantUtf8(name), this.addConstantUtf8(descriptor));
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, 12, name, descriptor, hash)).index;
    }

     int addConstantUtf8(String value) {
        int hash = AsmSymbolTable.hash(1, value);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 1 && entry.hash == hash && entry.value.equals(value)) {
                return entry.index;
            }
            entry = entry.next;
        }
        this.constantPool.appendByte(1).putUTF8(value);
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, 1, value, hash)).index;
    }

    private AsmSymbol addConstantMethodHandle(int referenceKind, String owner, String name, String descriptor, boolean isInterface) {
        int hash = AsmSymbolTable.hash(15, owner, name, descriptor, referenceKind);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 15 && entry.hash == hash && entry.data == referenceKind && entry.owner.equals(owner) && entry.name.equals(name) && entry.value.equals(descriptor)) {
                return entry;
            }
            entry = entry.next;
        }
        if (referenceKind <= 4) {
            this.constantPool.put112(15, referenceKind, this.addConstantFieldref(owner, name, descriptor).index);
        } else {
            this.constantPool.put112(15, referenceKind, this.addConstantMethodref(owner, name, descriptor, isInterface).index);
        }
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, 15, owner, name, descriptor, referenceKind, hash));
    }

    private AsmSymbol addConstantDynamic(String name, String descriptor, AsmHandle bootstrapMethodHandle, Object ... bootstrapMethodArguments) {
        AsmSymbol bootstrapMethod = this.addBootstrapMethod(bootstrapMethodHandle, bootstrapMethodArguments);
        return this.addConstantDynamicOrInvokeDynamicReference(17, name, descriptor, bootstrapMethod.index);
    }

    AsmSymbol addConstantDynamicOrInvokeDynamicReference(int tag, String name, String descriptor, int bootstrapMethodIndex) {
        int hash = AsmSymbolTable.hash(tag, name, descriptor, bootstrapMethodIndex);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == tag && entry.hash == hash && entry.data == bootstrapMethodIndex && entry.name.equals(name) && entry.value.equals(descriptor)) {
                return entry;
            }
            entry = entry.next;
        }
        this.constantPool.put122(tag, bootstrapMethodIndex, this.addConstantNameAndType(name, descriptor));
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, tag, null, name, descriptor, bootstrapMethodIndex, hash));
    }

     AsmSymbol addConstantModule(String moduleName) {
        return this.addConstantUtf8Reference(19, moduleName);
    }

    AsmSymbol addConstantUtf8Reference(int tag, String value) {
        int hash = AsmSymbolTable.hash(tag, value);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == tag && entry.hash == hash && entry.value.equals(value)) {
                return entry;
            }
            entry = entry.next;
        }
        this.constantPool.put12(tag, this.addConstantUtf8(value));
        return this.put(new AsmSymbolEntry(this.constantPoolCount++, tag, value, hash));
    }

     AsmSymbol addBootstrapMethod(AsmHandle bootstrapMethodHandle, Object ... bootstrapMethodArguments) {
        AsmByteVector bootstrapMethodsAttribute = this.bootstrapMethods;
        if (bootstrapMethodsAttribute == null) {
            bootstrapMethodsAttribute = this.bootstrapMethods = new AsmByteVector();
        }
        for (Object argument : bootstrapMethodArguments) {
            this.addConstant(argument);
        }
        int bootstrapMethodOffset = bootstrapMethodsAttribute.length;
        bootstrapMethodsAttribute.putShort(this.addConstantMethodHandle(bootstrapMethodHandle.tag, bootstrapMethodHandle.owner, bootstrapMethodHandle.name, bootstrapMethodHandle.descriptor, bootstrapMethodHandle.isInterface).index);
        bootstrapMethodsAttribute.putShort(bootstrapMethodArguments.length);
        for (Object argument : bootstrapMethodArguments) {
            bootstrapMethodsAttribute.putShort(this.addConstant(argument).index);
        }
        int bootstrapMethodLength = bootstrapMethodsAttribute.length - bootstrapMethodOffset;
        int hash = bootstrapMethodHandle.hashCode();
        for (Object argument : bootstrapMethodArguments) {
            hash ^= argument.hashCode();
        }
        return this.addBootstrapMethodEntry(bootstrapMethodOffset, bootstrapMethodLength, hash & Integer.MAX_VALUE);
    }

    private AsmSymbol addBootstrapMethodEntry(int offset, int length, int hash) {
        byte[] bootstrapMethodsBytes = this.bootstrapMethods.data;
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 64 && entry.hash == hash) {
                int otherOffset = (int)entry.data;
                boolean isSameBootstrapMethod = true;
                for (int j = 0; j < length; ++j) {
                    if (bootstrapMethodsBytes[offset + j] != bootstrapMethodsBytes[otherOffset + j]) {
                        isSameBootstrapMethod = false;
                        break;
                    }
                }
                if (isSameBootstrapMethod) {
                    this.bootstrapMethods.length = offset;
                    return entry;
                }
            }
            entry = entry.next;
        }
        return this.put(new AsmSymbolEntry(this.bootstrapMethodCount++, 64, offset, hash));
    }

     int addType(String value) {
        int hash = AsmSymbolTable.hash(128, value);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 128 && entry.hash == hash && entry.value.equals(value)) {
                return entry.index;
            }
            entry = entry.next;
        }
        return this.addTypeInternal(new AsmSymbolEntry(this.typeCount, 128, value, hash));
    }

     int addUninitializedType(String typeName, int bytecodeOffset) {
        int hash = AsmSymbolTable.hash(129, typeName, bytecodeOffset);
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 129 && entry.hash == hash && entry.data == bytecodeOffset && entry.value.equals(typeName)) {
                return entry.index;
            }
            entry = entry.next;
        }
        return this.addTypeInternal(new AsmSymbolEntry(this.typeCount, 129, typeName, bytecodeOffset, hash));
    }

     int addMergedType(int firstTypeIndex, int secondTypeIndex) {
        long data = firstTypeIndex < secondTypeIndex ? (long)firstTypeIndex | (long)secondTypeIndex << 32 : (long)secondTypeIndex | (long)firstTypeIndex << 32;
        int indexSum = firstTypeIndex + secondTypeIndex;
        int hash = Integer.MAX_VALUE & 130 + indexSum;
        AsmSymbolEntry entry = this.get(hash);
        while (entry != null) {
            if (entry.tag == 130 && entry.hash == hash && entry.data == data) {
                return entry.info;
            }
            entry = entry.next;
        }
        String firstType = this.typeTable[firstTypeIndex].value;
        String secondType = this.typeTable[secondTypeIndex].value;
        int commonSuperTypeIndex;
        this.put(new AsmSymbolEntry(this.typeCount, 130, data, hash)).info = commonSuperTypeIndex = this.addType(this.asmClassWriter.getCommonSuperClass(firstType, secondType));
        return commonSuperTypeIndex;
    }

    private int addTypeInternal(AsmSymbolEntry entry) {
        if (this.typeTable == null) {
            this.typeTable = new AsmSymbolEntry[16];
        }
        if (this.typeCount == this.typeTable.length) {
            AsmSymbolEntry[] newTypeTable = new AsmSymbolEntry[2 * this.typeTable.length];
            System.arraycopy(this.typeTable, 0, newTypeTable, 0, this.typeTable.length);
            this.typeTable = newTypeTable;
        }
        this.typeTable[this.typeCount++] = entry;
        return this.put(entry).index;
    }

    private static int hash(int tag, long data) {
        return Integer.MAX_VALUE & tag + (int)data + (int)(data >>> 32);
    }

    private static int hash(int tag, String symbolValue) {
        return Integer.MAX_VALUE & tag + symbolValue.hashCode();
    }

    private static int hash(int tag, String typeName, int bytecodeOffset) {
        return Integer.MAX_VALUE & tag + typeName.hashCode() + bytecodeOffset;
    }

    private static int hash(int tag, String name, String descriptor) {
        return Integer.MAX_VALUE & tag + name.hashCode() * descriptor.hashCode();
    }

    private static int hash(int tag, String name, String descriptor, int bootstrapMethodIndex) {
        return Integer.MAX_VALUE & tag + name.hashCode() * descriptor.hashCode() * (bootstrapMethodIndex + 1);
    }

    private static int hash(int tag, String owner, String name, String descriptor) {
        return Integer.MAX_VALUE & tag + owner.hashCode() * name.hashCode() * descriptor.hashCode();
    }

    private static int hash(int tag, String owner, String name, String descriptor, int referenceKind) {
        return Integer.MAX_VALUE & tag + owner.hashCode() * name.hashCode() * descriptor.hashCode() * referenceKind;
    }

    static final class AsmSymbolEntry extends AsmSymbol {
        final int hash;
        AsmSymbolEntry next;

        AsmSymbolEntry(int symbolIndex, int tag, String owner, String name, String symbolValue, long data, int hash) {
            super(symbolIndex, tag, owner, name, symbolValue, data);
            this.hash = hash;
        }

        AsmSymbolEntry(int symbolIndex, int tag, String symbolValue, int hash) {
            super(symbolIndex, tag, null, null, symbolValue, 0L);
            this.hash = hash;
        }

        AsmSymbolEntry(int symbolIndex, int tag, String symbolValue, long data, int hash) {
            super(symbolIndex, tag, null, null, symbolValue, data);
            this.hash = hash;
        }

        AsmSymbolEntry(int symbolIndex, int tag, String name, String symbolValue, int hash) {
            super(symbolIndex, tag, null, name, symbolValue, 0L);
            this.hash = hash;
        }

        AsmSymbolEntry(int symbolIndex, int tag, long data, int hash) {
            super(symbolIndex, tag, null, null, null, data);
            this.hash = hash;
        }
    }
}
