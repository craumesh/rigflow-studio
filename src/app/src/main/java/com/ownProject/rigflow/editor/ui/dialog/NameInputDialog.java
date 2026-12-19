package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;

public abstract class NameInputDialog extends EditorDialog {
    public EditorTextField textField;
    private NamedItem namedItem;
    protected boolean shouldBeginUndo = true;

    public NameInputDialog(String title, String message, NamedItem item) {
        super(title);
        this.namedItem = item;
        this.textField = new EditorTextField(item == null ? "" : item.getItemName());
        this.textField.setFocusTraversal(false);
        this.textField.selectAll();
        this.getContentTable().defaults().left();
        this.text(message).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().row();
        this.getContentTable().add(this.textField).fillX();
        this.getContentTable().padBottom(10.0f).padTop(2.0f);
    }

    public final EditorDialog show(Stage stage) {
        super.show(stage);
        this.focusDefaultWidget();
        return this;
    }

    @Override
    protected void focusDefaultWidget() {
        EditorGlobals.stage.setKeyboardFocus(this.textField);
        this.textField.selectAll();
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String text = this.textField.getText().trim();
        if (text.length() == 0) {
            return;
        }
        if (this.shouldBeginUndo) {
            if (this.namedItem != null) {
                UndoManager.beginAndRecord(this.namedItem);
            } else {
                UndoManager.beginGroup();
            }
        }
        this.applyName(text);
        EditorGlobals.tree.scrollToSelection(true);
    }

    protected abstract void applyName(String name);
}

