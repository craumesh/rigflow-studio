package com.ownProject.rigflow.editor.lib.kryo;

public final class KryoException extends RuntimeException {
    private StringBuffer trace;

    public KryoException(String message, Throwable throwable) {
        super(message, throwable);
    }

    public KryoException(String message) {
        super(message);
    }

    public KryoException(Throwable throwable) {
        super(throwable);
    }

    @Override
    public String getMessage() {
        if (this.trace == null) {
            return super.getMessage();
        }
        StringBuffer stringBuffer = new StringBuffer(512);
        stringBuffer.append(super.getMessage());
        if (stringBuffer.length() > 0) {
            stringBuffer.append('\n');
        }
        stringBuffer.append("Serialization trace:");
        stringBuffer.append(this.trace);
        return stringBuffer.toString();
    }

    public void addTrace(String info) {
        if (info == null) {
            throw new IllegalArgumentException("info cannot be null.");
        }
        if (this.trace == null) {
            this.trace = new StringBuffer(512);
        }
        this.trace.append('\n');
        this.trace.append(info);
    }
}

