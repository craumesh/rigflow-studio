package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.concurrent.atomic.AtomicBoolean;

final class ColorPreviewPickerDialog extends ColorChooserDialog {
    private Array<Color> originalColors;
    private AtomicBoolean alphaOnly;
    private ColorPreviewOpenDialogListener openListener;

    ColorPreviewPickerDialog(ColorPreviewOpenDialogListener listener, String title, Color color, boolean alphaEnabled, Array<Color> colors, AtomicBoolean alphaOnlyFlag) {
        super(title, color, alphaEnabled);
        this.openListener = listener;
        this.originalColors = colors;
        this.alphaOnly = alphaOnlyFlag;
    }

    @Override
    public void onCancel() {
        if (this.originalColors.size == this.openListener.colorPreviewButton.colors.size) {
            int count = this.openListener.colorPreviewButton.colors.size;
            for (int index = 0; index < count; ++index) {
                this.openListener.colorPreviewButton.colors.get(index).set(this.originalColors.get(index));
            }
            this.openListener.colorPreviewButton.applyColorInternal(this.originalColors.first());
        } else if (this.openListener.colorPreviewButton.colors.notEmpty()) {
            this.openListener.colorPreviewButton.applyColorInternal(this.openListener.colorPreviewButton.colors.first());
        }
    }

    @Override
    public void onColorChanged(Color color) {
        if (this.alphaOnly.get()) {
            Color originalColor = this.originalColors.first();
            if (color.r != originalColor.r || color.g != originalColor.g || color.b != originalColor.b) {
                this.alphaOnly.set(false);
            }
        }
        for (Color target : this.openListener.colorPreviewButton.colors) {
            if (this.alphaOnly.get()) {
                target.a = color.a;
                continue;
            }
            target.set(color);
        }
        this.openListener.colorPreviewButton.applyColorInternal(color);
        AnimationKeyStateManager.refreshSlotPanel();
        if (this.openListener.colorPreviewButton.isAlphaEnabled) {
            this.openListener.colorPreviewButton.savedAlpha = color.a;
        }
        this.openListener.colorPreviewButton.onColorChanged();
    }

    @Override
    public void onColorSelected(Color color) {
        this.onCancel();
        if (this.openListener.colorPreviewButton.shouldRecordUndo) {
            UndoManager.beginGroup();
            for (Color target : this.openListener.colorPreviewButton.colors) {
                UndoManager.record(target);
            }
        }
        this.onColorChanged(color);
        this.openListener.colorPreviewButton.onColorCommitted();
    }
}

