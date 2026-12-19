package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.settings.SettingsDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Main menu and settings through real input. Clicking the logo used to throw (the diagnostic click filter cast the
 * listener array; the menu animation's action pool was not registered). Dialogs close with Escape (111 in 1.14);
 * F12 opens the settings (F keys were renumbered).
 */
public class MainMenuGuiTest {
    /** Closes the main menu (Escape) when it is still open, and the dialogs, so a failed test leaves neither for the next one. */
    private static void closeMenuAndDialogs() {
        MainMenu menu = GuiApp.ui(() -> EditorGlobals.ui.mainMenu);
        if (!GuiApp.ui(() -> menu.isHidden)) {
            GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
            GuiApp.waitFor("the menu to close", 5000, () -> menu.isHidden);
        }
        GuiProjectFixture.cancelModeAndCloseDialogs();
    }

    @Test(timeout = 180000)
    public void logoOpensTheMenuAndEscapeClosesIt() throws Exception {
        GuiApp.startEditing();
        Cleanup.run(MainMenuGuiTest::logoOpensTheMenuBody, MainMenuGuiTest::closeMenuAndDialogs);
    }

    private static void logoOpensTheMenuBody() {
        MainMenu menu = GuiApp.ui(() -> EditorGlobals.ui.mainMenu);
        assertTrue("menu starts hidden", GuiApp.ui(() -> menu.isHidden));
        Vector2 logo = GuiApp.center(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.logoImage));
        GuiApp.click(logo);
        GuiApp.waitFor("the menu to open", 5000, () -> !menu.isHidden);
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.waitFor("the menu to close", 5000, () -> menu.isHidden);
    }

    @Test(timeout = 180000)
    public void f12OpensSettingsAndEscapeClosesThem() throws Exception {
        GuiApp.startEditing();
        Cleanup.run(MainMenuGuiTest::f12OpensSettingsBody, MainMenuGuiTest::closeMenuAndDialogs);
    }

    private static void f12OpensSettingsBody() {
        GuiApp.key(GLFW.GLFW_KEY_F12, 0);
        GuiApp.waitFor("the settings dialog", 10000, () -> SettingsDialog.settingsDialog != null && SettingsDialog.settingsDialog.getStage() != null);
        assertTrue("editor reports an open dialog", GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()));
        GuiApp.scroll(-3); // wheel over whatever is under the cursor
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.waitFor("the settings dialog to close", 10000, () -> SettingsDialog.settingsDialog == null || SettingsDialog.settingsDialog.getStage() == null);
    }
}
