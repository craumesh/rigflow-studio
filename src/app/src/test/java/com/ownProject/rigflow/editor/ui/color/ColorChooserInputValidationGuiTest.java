package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that the first press of any color button throws a NullPointerException
 * (ColorChooserDialog's constructor calls onColorChanged before ColorPreviewPickerDialog's constructor has set its fields)
 * and, in the real editor, stops it.
 * <p>
 * A ChangeEvent on a {@link ColorPreviewButton} runs the same ColorPreviewOpenDialogListener.changed as a real click.
 * The static last mode of the chooser is put back to its first-open value (hue, 0) for the test, so the result does not
 * depend on which test ran before.
 */
public class ColorChooserInputValidationGuiTest {
    @Test(timeout = 180000)
    public void firstOpenOfAColorButtonShowsTheDialog() throws Exception {
        GuiApp.startEditing();
        java.lang.reflect.Field lastMode = ColorChooserDialog.class.getDeclaredField("lastMode");
        lastMode.setAccessible(true);
        Object previousMode = lastMode.get(null);
        Cleanup.run(() -> {
            lastMode.set(null, 0);
            Color color = new Color(0.3f, 0.6f, 0.2f, 1f);
            String error = GuiApp.ui(() -> {
                ColorPreviewButton button = new ColorPreviewButton("ColorButton", "default");
                button.setColor(color);
                try {
                    button.fire(new ChangeEvent());
                    return null;
                } catch (Throwable t) {
                    while (t.getCause() != null) t = t.getCause(); // scene2d wraps the listener's exception
                    return t.toString() + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : "");
                }
            });
            assertNull("opening the color dialog threw", error);
            EditorDialog top = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
            assertTrue("a ColorPreviewPickerDialog is open on the stage, top dialog: " + top, top instanceof ColorPreviewPickerDialog);
            assertEquals("the color is unchanged by opening", new Color(0.3f, 0.6f, 0.2f, 1f), color);
            GuiApp.ui(() -> {
                top.hide();
                return null;
            });
            GuiApp.waitFor("the color dialog to close", 5000, () -> !(EditorGlobals.ui.getTopDialog() instanceof ColorPreviewPickerDialog));
            GuiApp.settle();
        }, GuiProjectFixture::cancelModeAndCloseDialogs, () -> lastMode.set(null, previousMode));
    }
}
