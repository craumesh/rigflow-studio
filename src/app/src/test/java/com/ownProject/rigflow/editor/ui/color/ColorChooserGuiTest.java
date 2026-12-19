package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The color chooser fires its color callback from its own constructor (setRgb -> colorChanged). The dialog must not
 * see that call, made before it even has its chooser: ColorPreviewPickerDialog reads fields there that are not set.
 */
public class ColorChooserGuiTest {
    static final class Probe extends ColorChooserDialog {
        boolean calledEarly;

        Probe() {
            super("Probe", new Color(1, 0, 0, 1), true);
        }

        @Override
        protected void onColorChanged(Color color) {
            if (this.colorChooser == null) this.calledEarly = true;
        }
    }

    @Test(timeout = 180000)
    public void colorCallbackWaitsForTheDialog() {
        GuiApp.startEditing();
        Probe probe = GuiApp.ui(Probe::new);
        assertFalse("onColorChanged called from the chooser's constructor", GuiApp.ui(() -> probe.calledEarly));
        assertNotNull("chooser created", GuiApp.ui(() -> probe.colorChooser));
    }
}
