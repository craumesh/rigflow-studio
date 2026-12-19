package com.ownProject.rigflow.editor.importer;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/** Import Data from the main menu: a JSON skeleton with bones, a slot, two skins (older external object form) and an animation. */
public class ImportDataGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"test\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"arm\", \"parent\": \"root\", \"length\": 50, \"rotation\": 30, \"x\": 10 },\n"
            + "  { \"name\": \"hand\", \"parent\": \"arm\", \"length\": 20, \"x\": 50 } ],\n"
            + "\"slots\": [ { \"name\": \"arm\", \"bone\": \"arm\", \"attachment\": \"box\" } ],\n"
            + "\"skins\": {\n"
            + "  \"default\": { \"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ 0, 0, 10, 0, 0, 10 ] } } },\n"
            + "  \"alt\": { \"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ 0, 0, 20, 0, 0, 20 ] } } }\n"
            + "},\n"
            + "\"animations\": { \"wave\": { \"bones\": { \"arm\": { \"rotate\": [ { \"time\": 0, \"angle\": 0 }, { \"time\": 1, \"angle\": 40 } ] } } } }\n"
            + "}\n";

    @Test(timeout = 300000)
    public void importJsonIntoANewProject() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        File folder = Files.createTempDirectory("rigflow-import").toFile();
        File file = new File(folder, "figure.json");
        Cleanup.run(() -> importAndCheck(file), () -> GuiProjectFixture.forgetRecent(RecentPathType.importDataFile, false, file),
                () -> TestFixtures.deleteRecursively(folder));
    }

    private static void importAndCheck(File file) throws Exception {
        Files.write(file.toPath(), JSON.getBytes(StandardCharsets.UTF_8));

        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog);
        ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
        GuiApp.replaceText(dialog.filePathField, file.getAbsolutePath());
        GuiApp.replaceText(dialog.skeletonNameField, "figure");
        GuiApp.clickButton("Import");
        GuiApp.waitFor("the imported skeleton", 60000, () -> !EditorGlobals.ui.isDialogOpen() && EditorGlobals.editor.project.skeletons.size >= 1
                && "figure".equals(((SkeletonModel)EditorGlobals.editor.project.skeletons.peek()).name));
        GuiApp.settle();
        SkeletonModel s = GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.peek());
        assertEquals("bones", 3L, (long)GuiApp.ui(() -> s.bones.size));
        assertEquals("slots", 1L, (long)GuiApp.ui(() -> s.slots.size));
        assertEquals("non-default skins", 1L, (long)GuiApp.ui(() -> s.skins.size));
        assertEquals("animations", 1L, (long)GuiApp.ui(() -> s.animations.size));
        assertEquals("animation name", "wave", GuiApp.ui(() -> ((AnimationModel)s.animations.first()).name));
    }
}
