package com.ownProject.rigflow.editor.lib.slf4j;

public final class NopLogger extends MarkerIgnoringBase {
    public static final NopLogger NOP_LOGGER = new NopLogger();

    protected NopLogger() {
    }

    public String getName() {
        return "NOP";
    }

    public void debug(String message) {
    }

    public void error(String message) {
    }
}

