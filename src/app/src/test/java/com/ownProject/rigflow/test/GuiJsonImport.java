package com.ownProject.rigflow.test;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Builds a skeleton for a GUI test from JSON text through the real Import Data dialog (the menu item, its fields, what its Import button does),
 * so the model is made by the editor's own importer. The dialog is one shared instance, so every option is set here, and the options and the open
 * dialogs are put back to what a fresh editor shows when the import is done.
 */
public final class GuiJsonImport {
    private GuiJsonImport() {
    }

    /** The JSON text imported as the skeleton of a new project (the editor's current project is replaced). */
    public static SkeletonModel intoNewProject(String json, String skeletonName) throws Exception {
        return run(json, skeletonName, true);
    }

    /** The JSON text imported as one more skeleton of the project that is open. */
    public static SkeletonModel intoCurrentProject(String json, String skeletonName) throws Exception {
        return run(json, skeletonName, false);
    }

    private static SkeletonModel run(String json, String skeletonName, boolean newProject) throws Exception {
        File folder = Files.createTempDirectory("rigflow-json-import").toFile();
        File file = new File(folder, skeletonName + ".json");
        ImportDataDialog[] used = new ImportDataDialog[1];
        SkeletonModel[] imported = new SkeletonModel[1];
        Cleanup.run(() -> {
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
            imported[0] = importFile(file, skeletonName, newProject, used);
        }, () -> restoreDialog(used[0]), () -> GuiProjectFixture.forgetRecent(RecentPathType.importDataFile, false, file),
                () -> TestFixtures.deleteRecursively(folder));
        return imported[0];
    }

    /** Fills in the dialog, imports, and returns the skeleton of this name. When there is none, the failure names the dialogs the import left (an error window's text). */
    private static SkeletonModel importFile(File file, String skeletonName, boolean newProject, ImportDataDialog[] used) throws Exception {
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog && !EditorGlobals.ui.getTopDialog().hasActions());
        GuiApp.settle();
        ImportDataDialog dialog = GuiApp.ui(() -> (ImportDataDialog)EditorGlobals.ui.getTopDialog());
        used[0] = dialog;
        EditorCheckBox newProjectBox = GuiApp.getField(dialog, "newProjectCheckBox");
        EditorCheckBox createNewRadio = GuiApp.getField(dialog, "createANewSkeletonRadio");
        GuiApp.ui(() -> {
            dialog.fileRadio.setChecked(true);
            dialog.filePathField.setText(file.getAbsolutePath());
            newProjectBox.setChecked(newProject);
            createNewRadio.setChecked(true);
            dialog.skeletonNameField.setText(skeletonName);
            return null;
        });
        GuiApp.settle();
        // What the Import button does, posted to the render loop: the import runs there, and the wait below (60 s) is for its end, not the call.
        GuiApp.ui(() -> {
            Gdx.app.postRunnable(() -> {
                dialog.result(Boolean.TRUE);
                dialog.hide();
            });
            return null;
        });
        GuiApp.waitFor("the import dialog to close", 60000, () -> !(EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog));
        GuiApp.settle();
        GuiApp.settle();
        SkeletonModel imported = GuiApp.ui(() -> {
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) if (skeleton.name.equals(skeletonName)) return skeleton;
            return null;
        });
        if (imported == null) throw new AssertionError("the skeleton " + skeletonName + " after Import Data; dialogs the import left open: " + openDialogs());
        return imported;
    }

    /** The title and the label text of every dialog that is open (an error window says what failed), for a failure message. */
    private static String openDialogs() {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            for (Actor actor : EditorGlobals.stage.getRoot().getChildren()) {
                if (!(actor instanceof EditorDialog) || ((EditorDialog)actor).hiding) continue;
                text.append("[").append(((EditorDialog)actor).getTitleLabel().getText()).append(": ");
                collectLabels(actor, text);
                text.append("] ");
            }
            return text.length() == 0 ? "none" : text.toString();
        });
    }

    private static void collectLabels(Actor actor, StringBuilder text) {
        if (actor instanceof Label) text.append(((Label)actor).getText()).append(" / ");
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collectLabels(child, text);
    }

    /** Whatever dialogs the import left (warnings, an error window) are closed, and the shared dialog goes back to its first state. */
    private static void restoreDialog(ImportDataDialog dialog) throws Exception {
        EditorCheckBox newProjectBox = dialog == null ? null : GuiApp.getField(dialog, "newProjectCheckBox");
        EditorCheckBox createNewRadio = dialog == null ? null : GuiApp.getField(dialog, "createANewSkeletonRadio");
        EditorCheckBox ignoreRadio = dialog == null ? null : GuiApp.getField(dialog, "ignoreRadio");
        GuiApp.ui(() -> {
            for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; ++i) EditorGlobals.ui.getTopDialog().hide(null);
            if (dialog != null) {
                dialog.fileRadio.setChecked(true);
                newProjectBox.setChecked(true);
                createNewRadio.setChecked(true);
                ignoreRadio.setChecked(true);
            }
            return null;
        });
        GuiApp.settle();
        GuiApp.waitFor("no dialog open after the import", 10000, () -> !EditorGlobals.ui.isDialogOpen());
    }

    /** The test runner's own output (System.out is replaced while the editor under test packs textures). */
    public static PrintStream runnerOut() {
        return GuiApp.OUT;
    }
}
