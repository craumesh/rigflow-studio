package com.ownProject.rigflow.editor.lib.asm;

final class AsmModuleWriter extends AsmModuleVisitor {
    final AsmSymbolTable asmSymbolTable;
    final int moduleNameIndex;
    final int moduleFlags;
    final int moduleVersionIndex;
    int requiresCount;
    final AsmByteVector requires;
    int exportsCount;
    final AsmByteVector exports;
    int opensCount;
    final AsmByteVector opens;
    int usesCount;
    final AsmByteVector usesIndex;
    int providesCount;
    final AsmByteVector provides;
    int packageCount;
    final AsmByteVector packageIndex;
    int mainClassIndex;

    AsmModuleWriter(AsmSymbolTable symbolTable, int nameIndex, int access, int versionIndex) {
        super(458752);
        this.asmSymbolTable = symbolTable;
        this.moduleNameIndex = nameIndex;
        this.moduleFlags = access;
        this.moduleVersionIndex = versionIndex;
        this.requires = new AsmByteVector();
        this.exports = new AsmByteVector();
        this.opens = new AsmByteVector();
        this.usesIndex = new AsmByteVector();
        this.provides = new AsmByteVector();
        this.packageIndex = new AsmByteVector();
    }

    public void visitMainClass(String mainClass) {
        AsmSymbolTable table = this.asmSymbolTable;
        this.mainClassIndex = table.addConstantUtf8Reference(7, mainClass).index;
    }

    public void visitPackage(String packaze) {
        AsmSymbolTable table = this.asmSymbolTable;
        this.packageIndex.putShort(table.addConstantUtf8Reference(20, packaze).index);
        ++this.packageCount;
    }

    public void visitRequire(String module, int access, String version) {
        this.requires.putShort(this.asmSymbolTable.addConstantUtf8Reference(19, module).index).putShort(access).putShort(version == null ? 0 : this.asmSymbolTable.addConstantUtf8(version));
        ++this.requiresCount;
    }

    public void visitExport(String packaze, int access, String ... modules) {
        this.exports.putShort(this.asmSymbolTable.addConstantUtf8Reference(20, packaze).index).putShort(access);
        if (modules == null) {
            this.exports.putShort(0);
        } else {
            this.exports.putShort(modules.length);
            for (String module : modules) {
                this.exports.putShort(this.asmSymbolTable.addConstantUtf8Reference(19, module).index);
            }
        }
        ++this.exportsCount;
    }

    public void visitOpen(String packaze, int access, String ... modules) {
        this.opens.putShort(this.asmSymbolTable.addConstantUtf8Reference(20, packaze).index).putShort(access);
        if (modules == null) {
            this.opens.putShort(0);
        } else {
            this.opens.putShort(modules.length);
            for (String module : modules) {
                this.opens.putShort(this.asmSymbolTable.addConstantUtf8Reference(19, module).index);
            }
        }
        ++this.opensCount;
    }

    public void visitUse(String service) {
        AsmSymbolTable table = this.asmSymbolTable;
        this.usesIndex.putShort(table.addConstantUtf8Reference(7, service).index);
        ++this.usesCount;
    }

    public void visitProvide(String service, String ... providers) {
        AsmSymbolTable table = this.asmSymbolTable;
        this.provides.putShort(table.addConstantUtf8Reference(7, service).index);
        this.provides.putShort(providers.length);
        int providerCount = providers.length;
        for (int j = 0; j < providerCount; ++j) {
            String text = providers[j];
            AsmSymbolTable asmSymbolTable = this.asmSymbolTable;
            this.provides.putShort(asmSymbolTable.addConstantUtf8Reference(7, text).index);
        }
        ++this.providesCount;
    }

    public void visitEnd() {
    }
}

