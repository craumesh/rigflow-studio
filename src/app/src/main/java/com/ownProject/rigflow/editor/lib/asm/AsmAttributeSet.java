package com.ownProject.rigflow.editor.lib.asm;

final class AsmAttributeSet {
    int size;
    AsmAttribute[] data = new AsmAttribute[6];

     void addAttributes(AsmAttribute attributeList) {
        while (attributeList != null) {
            boolean isAlreadyPresent = false;
            for (int j = 0; j < this.size; ++j) {
                if (this.data[j].type.equals(attributeList.type)) {
                    isAlreadyPresent = true;
                    break;
                }
            }
            if (!isAlreadyPresent) {
                if (this.size >= this.data.length) {
                    AsmAttribute[] newData = new AsmAttribute[this.data.length + 6];
                    System.arraycopy(this.data, 0, newData, 0, this.size);
                    this.data = newData;
                }
                this.data[this.size++] = attributeList;
            }
            attributeList = attributeList.nextAttribute;
        }
    }
}

