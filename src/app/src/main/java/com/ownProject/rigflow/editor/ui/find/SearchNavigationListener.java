package com.ownProject.rigflow.editor.ui.find;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyBinding;
import com.ownProject.rigflow.editor.tree.TreeSearchTextField;

public final class SearchNavigationListener extends TextField.TextFieldClickListener {
    private Array<HotkeyBinding> nextBindings;
    private Array<HotkeyBinding> previousBindings;
    private TreeSearchTextField backgroundTextField;

    public SearchNavigationListener(TreeSearchTextField textField) {
        textField.super();
        this.backgroundTextField = textField;
    }

    @Override
    public boolean keyDown(InputEvent inputEvent, int keycode) {
        boolean handled = super.keyDown(inputEvent, keycode);
        if (this.nextBindings == null) {
            this.nextBindings = EditorGlobals.editor.hotkeyManager.getBindings("Search - Next");
            this.previousBindings = EditorGlobals.editor.hotkeyManager.getBindings("Search - Previous");
        }
        boolean isShift = EditorGlobals.isShiftDown();
        boolean isCtrl = EditorGlobals.isCtrlDown();
        boolean isAlt = EditorGlobals.isAltDown();
        switch (keycode) {
            case Keys.ESCAPE:
                this.backgroundTextField.treePanel.clearSearchButton.toggle();
                return true;
            case Keys.ENTER:
                if (isCtrl || isAlt) break;
                if (isShift) {
                    EditorGlobals.editor.hotkeyManager.executeAction("Search - Previous");
                } else {
                    EditorGlobals.editor.hotkeyManager.executeAction("Search - Next");
                }
                return true;
        }
        int bindingCount = this.nextBindings.size;
        for (int bindingIndex = 0; bindingIndex < bindingCount; ++bindingIndex) {
            if (!this.nextBindings.get(bindingIndex).matchesKey(keycode, isShift, isCtrl, isAlt)) continue;
            return false;
        }
        bindingCount = this.previousBindings.size;
        for (int bindingIndex = 0; bindingIndex < bindingCount; ++bindingIndex) {
            if (!this.previousBindings.get(bindingIndex).matchesKey(keycode, isShift, isCtrl, isAlt)) continue;
            return false;
        }
        return handled;
    }
}

