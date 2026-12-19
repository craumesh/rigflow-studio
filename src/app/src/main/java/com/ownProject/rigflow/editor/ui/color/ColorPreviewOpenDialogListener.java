package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.concurrent.atomic.AtomicBoolean;

final class ColorPreviewOpenDialogListener extends ChangeListener {
    private String title;
    final ColorPreviewButton colorPreviewButton;

    ColorPreviewOpenDialogListener(ColorPreviewButton button, String dialogTitle) {
        this.colorPreviewButton = button;
        this.title = dialogTitle;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (this.colorPreviewButton.colors.isEmpty()) {
            return;
        }
        Array<Color> originalColors = new Array<>();
        for (Color color : this.colorPreviewButton.colors) {
            originalColors.add(new Color(color));
        }
        AtomicBoolean alphaOnly = new AtomicBoolean(true);
        ColorPreviewPickerDialog pickerDialog = new ColorPreviewPickerDialog(this, this.title, this.colorPreviewButton.colors.first(), this.colorPreviewButton.isAlphaEnabled, originalColors, alphaOnly);
        pickerDialog.dimsBackground = this.colorPreviewButton.isDialogModal;
        if (this.colorPreviewButton.isOpaque) {
            pickerDialog.colorChooser.isOpaquePreview = true;
            pickerDialog.colorChooser.updateColor(false);
        }
        pickerDialog.show(EditorGlobals.stage);
    }
}

