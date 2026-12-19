package com.ownProject.rigflow.editor.lib.asm;

final class AsmHandler {
    final AsmLabel startPc;
    final AsmLabel endPc;
    final AsmLabel handlerPc;
    final int catchType;
    final String catchTypeDescriptor;
    AsmHandler nextHandler;

    AsmHandler(AsmLabel startPc, AsmLabel endPc, AsmLabel handlerPc, int catchType, String catchTypeDescriptor) {
        this.startPc = startPc;
        this.endPc = endPc;
        this.handlerPc = handlerPc;
        this.catchType = catchType;
        this.catchTypeDescriptor = catchTypeDescriptor;
    }

    private AsmHandler(AsmHandler handler, AsmLabel startPc, AsmLabel endPc) {
        this(startPc, endPc, handler.handlerPc, handler.catchType, handler.catchTypeDescriptor);
        this.nextHandler = handler.nextHandler;
    }

    static AsmHandler removeRange(AsmHandler firstHandler, AsmLabel start, AsmLabel end) {
        if (firstHandler == null) {
            return null;
        }
        firstHandler.nextHandler = AsmHandler.removeRange(firstHandler.nextHandler, start, end);
        int handlerStart = firstHandler.startPc.bytecodeOffset;
        int handlerEnd = firstHandler.endPc.bytecodeOffset;
        int rangeStart = start.bytecodeOffset;
        int rangeEnd = end == null ? Integer.MAX_VALUE : end.bytecodeOffset;
        if (rangeStart >= handlerEnd || rangeEnd <= handlerStart) {
            return firstHandler;
        }
        if (rangeStart <= handlerStart) {
            if (rangeEnd >= handlerEnd) {
                return firstHandler.nextHandler;
            }
            return new AsmHandler(firstHandler, end, firstHandler.endPc);
        }
        if (rangeEnd >= handlerEnd) {
            return new AsmHandler(firstHandler, firstHandler.startPc, start);
        }
        firstHandler.nextHandler = new AsmHandler(firstHandler, end, firstHandler.endPc);
        return new AsmHandler(firstHandler, firstHandler.startPc, start);
    }

    static int getExceptionTableLength(AsmHandler firstHandler) {
        int length = 0;
        while (firstHandler != null) {
            ++length;
            firstHandler = firstHandler.nextHandler;
        }
        return length;
    }

    static int getExceptionTableSize(AsmHandler firstHandler) {
        return 2 + 8 * AsmHandler.getExceptionTableLength(firstHandler);
    }
}

