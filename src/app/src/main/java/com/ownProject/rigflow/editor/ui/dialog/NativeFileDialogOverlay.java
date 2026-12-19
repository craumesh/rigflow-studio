package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import net.tomahawk.XFileDialog;

public abstract class NativeFileDialogOverlay extends Widget {
    private Drawable dialogDimDrawable = EditorGlobals.skin.getDrawable("dialogDim");
    private EventListener eventListener;
    boolean isDialogClosed;

    public NativeFileDialogOverlay(String title, String filterDescription, String ... filterExtensions) {
        EditorGlobals.stage.mouseMoved(Integer.MIN_VALUE, Integer.MIN_VALUE);
        EditorGlobals.stage.act(0.0f);
        this.eventListener = new EventListener() {
            @Override
            public boolean handle(Event event) {
                event.stop();
                return true;
            }
        };
        EditorGlobals.stage.addCaptureListener(this.eventListener);
        EditorGlobals.stage.addActor(this);
        boolean wasMaximized = Editor.window.isMaximized();
        boolean wasFullscreen = Editor.window.isFullscreen();
        if (wasMaximized || wasFullscreen) {
            Editor.window.restore();
        }
        Thread thread = new Thread("FileDialog") {
            @Override
            public void run() {
                try {
                    if (wasFullscreen || wasMaximized) {
                        Thread.sleep(500L);
                    }
                }
                catch (InterruptedException ignored) {
                    // interrupted while waiting for the window to restore: open the dialog now
                }
                XFileDialog xFileDialog = EditorGlobals.ui.xFileDialog;
                if (title != null) {
                    xFileDialog.backend.setTitle(title);
                }
                xFileDialog.backend.clearFilters();
                if (filterDescription != null) {
                    xFileDialog.backend.setFilter(filterDescription, filterExtensions);
                }
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        NativeFileDialogOverlay.this.showFileDialog(xFileDialog);
                        NativeFileDialogOverlay.this.isDialogClosed = true;
                        if (wasMaximized) {
                            Editor.window.toggleMaximize();
                        }
                        if (wasFullscreen) {
                            Editor.window.toggleFullscreen();
                        }
                    }
                });
            }
        };
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        batch.setColor(this.getColor());
        this.dialogDimDrawable.draw(batch, 0.0f, 0.0f, EditorGlobals.stage.getWidth(), EditorGlobals.stage.getHeight());
        if (this.isDialogClosed && !this.hasActions()) {
            EditorGlobals.stage.removeCaptureListener(this.eventListener);
            this.addAction(Actions.sequence(Actions.fadeOut(0.6f, Interpolation.fade), Actions.removeActor()));
        }
    }

    protected abstract void showFileDialog(XFileDialog xFileDialog);
}

