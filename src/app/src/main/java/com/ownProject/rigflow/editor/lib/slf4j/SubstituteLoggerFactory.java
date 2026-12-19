package com.ownProject.rigflow.editor.lib.slf4j;

import com.ownProject.rigflow.editor.lib.poly2tri.Logger;
import java.util.ArrayList;
import java.util.List;

public final class SubstituteLoggerFactory implements ILoggerFactory {
    private List<String> loggerNames = new ArrayList<>();

    public Logger getLogger(String name) {
        List<String> lock = this.loggerNames;
        synchronized (lock) {
            this.loggerNames.add(name);
        }
        return NopLogger.NOP_LOGGER;
    }

    public List<String> getLoggerNames() {
        ArrayList<String> copy = new ArrayList<>();
        List<String> lock = this.loggerNames;
        synchronized (lock) {
            copy.addAll(this.loggerNames);
        }
        return copy;
    }
}

