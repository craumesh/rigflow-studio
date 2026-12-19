package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ui.TexturePackerSettingsDialog;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;

import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies packer scale handling: in the packer settings window OK saves an empty scale field as the scale 0, and the loop
 * that is to drop the zero scales never runs, so the saved settings hold [1, 0, 0, 0, 0] (five suffixes and filters too) and the next pack
 * run stops with "scale cannot be &lt;= 0".
 * <p>
 * The window opens (as the pack settings button of the export panel opens it) with the default packer settings: the first scale field "1",
 * the others empty. The fields are set to that again and OK is pressed through its button. Expected: the packer settings of the preferences
 * hold scale [1], suffix [""] and one resampling filter; the window opened again shows "1.0" in the first field and nothing in the other four
 * (build/screenshots/packer-scale-reopened.png).
 */
public class PackerScaleGuiTest {
    private static TexturePackerSettingsDialog openDialog() {
        GuiApp.ui(() -> {
            new TexturePackerSettingsDialog(false, false).show(EditorGlobals.stage);
            return null;
        });
        GuiApp.waitFor("the packer settings window", 20000, () -> EditorGlobals.ui.getTopDialog() instanceof TexturePackerSettingsDialog && !EditorGlobals.ui.getTopDialog().hasActions());
        GuiApp.settle();
        return (TexturePackerSettingsDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
    }

    private static TextField field(TexturePackerSettingsDialog dialog, String name) throws ReflectiveOperationException {
        return GuiApp.getField(dialog, name);
    }

    private static String text(TexturePackerSettingsDialog dialog, String name) throws ReflectiveOperationException {
        TextField field = field(dialog, name);
        return GuiApp.ui(field::getText);
    }

    @Test(timeout = 300000)
    public void okWithOneScaleSavesOnlyThatScale() throws Exception {
        GuiApp.startEditing();
        GuiProjectFixture.requireThrowawayUserData(); // OK saves the preferences
        RigflowPackerSettings previous = GuiApp.ui(() -> EditorGlobals.prefs.texturePacker);
        try {
            GuiApp.ui(() -> {
                EditorGlobals.prefs.texturePacker = new RigflowPackerSettings(); // the defaults: scale [1]
                return null;
            });
            TexturePackerSettingsDialog dialog = openDialog();
            GuiApp.ui(() -> {
                try {
                    field(dialog, "scaleField1").setText("1");
                    for (int i = 2; i <= 5; ++i) field(dialog, "scaleField" + i).setText("");
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
                return null;
            });
            GuiApp.clickButton("OK");
            GuiApp.waitFor("the packer settings window to close", 20000, () -> !EditorGlobals.ui.isDialogOpen());
            GuiApp.settle();
            GuiApp.checkErrors();

            RigflowPackerSettings saved = GuiApp.ui(() -> EditorGlobals.prefs.texturePacker);
            TexturePackerSettingsDialog reopened = openDialog();
            GuiApp.screenshot("packer-scale-reopened");
            String first = text(reopened, "scaleField1");
            String[] others = new String[4];
            for (int i = 2; i <= 5; ++i) others[i - 2] = text(reopened, "scaleField" + i);
            GuiApp.clickButton("Cancel");
            GuiApp.waitFor("the packer settings window to close again", 20000, () -> !EditorGlobals.ui.isDialogOpen());

            assertEquals("saved scales", "[1.0]", Arrays.toString(saved.scale));
            assertEquals("saved suffixes", "[]", Arrays.toString(saved.scaleSuffix)); // one empty suffix
            assertEquals("saved resampling filters", "[bicubic]", Arrays.toString(saved.scaleResampling));

            assertEquals("first scale field of the window opened again", "1.0", first);
            for (int i = 2; i <= 5; ++i) assertEquals("scale field " + i + " of the window opened again", "", others[i - 2]);
        } finally {
            GuiApp.ui(() -> {
                for (int i = 0; i < 4 && EditorGlobals.ui.getTopDialog() != null; ++i) EditorGlobals.ui.getTopDialog().hide(null);
                EditorGlobals.prefs.texturePacker = previous;
                EditorGlobals.prefs.save();
                return null;
            });
        }
    }
}
