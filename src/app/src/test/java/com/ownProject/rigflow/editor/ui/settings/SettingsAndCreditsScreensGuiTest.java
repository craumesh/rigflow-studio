package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.CreditsDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import java.io.File;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * What the removal of the update feature changed on screen, looked at in the real editor:
 * <ul>
 * <li>the settings window shows the version row as read-only text (Rigflow and launcher versions), without the
 * version picker and the beta updates option</li>
 * <li>the credits dialog shows the header and the thanks line, without the search field</li>
 * </ul>
 * Each case saves a screenshot to build/screenshots/ and checks the text the dialog holds. Expected texts are
 * localized, so the cases pass in a non-English UI too.
 */
public class SettingsAndCreditsScreensGuiTest {
    /** The text of every label under the actor. */
    private static String labels(Actor root) {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            collectLabels(root, text);
            return text.toString();
        });
    }

    private static void collectLabels(Actor actor, StringBuilder text) {
        if (actor instanceof Label) text.append(((Label)actor).getText()).append('\n');
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collectLabels(child, text);
    }

    private static int countTextFields(Actor actor) {
        int count = actor instanceof TextField ? 1 : 0;
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) count += countTextFields(child);
        return count;
    }

    /**
     * Closes the credits dialog this test opened with its OK button (one click, then waits up to 10 s for it to go), also after a failed check.
     * Nothing here loops until "no dialog is open": a dialog that stays, or one without an OK button, ends in a failure after those 10 s.
     */
    private static void closeCredits(CreditsDialog dialog) {
        if (dialog == null || !GuiApp.ui(() -> dialog.getStage() != null)) return;
        GuiApp.clickButton("OK");
        GuiApp.waitFor("the credits dialog to close", 10000, () -> dialog.getStage() == null);
    }

    @Test(timeout = 180000)
    public void a_settingsVersionRowIsReadOnly() {
        GuiApp.startEditing();
        try {
            GuiApp.key(GLFW.GLFW_KEY_F12, 0);
            GuiApp.waitFor("the settings dialog", 10000, () -> SettingsDialog.settingsDialog != null && SettingsDialog.settingsDialog.getStage() != null);
            GuiApp.settle();
            File shot = GuiApp.screenshot("settings-version-row");
            System.out.println("  screenshot: " + shot.getAbsolutePath());
            String text = labels(GuiApp.ui(() -> SettingsDialog.settingsDialog));
            String versionRow = EditorGlobals.localize("Rigflow version:");
            String versionTooltip = EditorGlobals.localize("The running Rigflow and launcher versions.");
            String betaUpdates = EditorGlobals.localize("Beta updates");
            String versionPicker = EditorGlobals.localize("The version of Rigflow to use the next time Rigflow starts.");
            assertTrue("settings show the version row \"" + versionRow + "\":\n" + text, text.contains(versionRow));
            assertTrue("settings show the version tooltip line \"" + versionTooltip + "\":\n" + text, text.contains(versionTooltip));
            assertFalse("settings have no \"Beta updates\" option:\n" + text, text.contains("Beta updates"));
            assertFalse("settings have no localized \"" + betaUpdates + "\" option:\n" + text, text.contains(betaUpdates));
            assertFalse("settings have no version picker line \"" + versionPicker + "\":\n" + text, text.contains(versionPicker));
        } finally {
            if (GuiApp.ui(() -> SettingsDialog.settingsDialog != null && SettingsDialog.settingsDialog.getStage() != null)) {
                GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
                GuiApp.waitFor("the settings dialog to close", 10000, () -> SettingsDialog.settingsDialog == null || SettingsDialog.settingsDialog.getStage() == null);
            }
        }
    }

    @Test(timeout = 180000)
    public void b_creditsDialogShowsOnlyTheHeader() throws Exception {
        GuiApp.startEditing();
        CreditsDialog[] opened = {null};
        Cleanup.run(() -> {
            CreditsDialog dialog = GuiApp.ui(() -> {
                CreditsDialog credits = new CreditsDialog();
                credits.show(EditorGlobals.stage);
                return credits;
            });
            opened[0] = dialog;
            GuiApp.settle();
            File shot = GuiApp.screenshot("credits-dialog");
            System.out.println("  screenshot: " + shot.getAbsolutePath());
            String text = labels(dialog);
            int textFields = GuiApp.ui(() -> countTextFields(dialog));
            assertTrue("credits dialog shows the thanks line:\n" + text, text.contains("Special thanks to Me."));
            assertEquals("text fields in the credits dialog (the search field is gone)", 0, textFields);
        }, () -> closeCredits(opened[0]));
    }
}
