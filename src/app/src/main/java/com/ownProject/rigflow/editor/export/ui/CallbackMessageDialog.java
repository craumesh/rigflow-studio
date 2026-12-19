package com.ownProject.rigflow.editor.export.ui;

public final class CallbackMessageDialog extends MessageDetailsDialog {
    private Runnable callback;

    public CallbackMessageDialog(String title, String header, String message, boolean isWide, boolean showOpenLog, Runnable runnable) {
        super(title, header, message, isWide, showOpenLog);
        this.callback = runnable;
    }

    @Override
    public void onResult(Object result) {
        if (this.callback != null) {
            this.callback.run();
        }
    }
}

