package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * What the GUI tests of Import Data share: they drive the real dialog (the main menu item, its fields, its Import button, so the work
 * goes through ImportDataDialog.onResult and importData), then look at the project, the open dialogs and the undo state. The fields
 * the dialog keeps private are reached by reflection. Everything that touches the editor runs on the render thread through
 * {@link GuiApp#ui}.
 */
final class ImportDialogDriver {
    static final String ERROR_TITLE = "Error importing skeleton";
    static final String WARNINGS_TITLE = "Import warnings";

    /** The files and folders the choose methods gave to the dialog: Import Data records them in the recent lists, and restoreDefaults takes them out again. */
    private static final List<File> chosenFiles = new ArrayList<>();
    private static final List<File> chosenFolders = new ArrayList<>();

    private ImportDialogDriver() {
    }

    static void write(File file, String text) throws Exception {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    /** Opens Import Data from the main menu and waits until the dialog is fully shown. */
    static ImportDataDialog open() {
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog && !EditorGlobals.ui.getTopDialog().hasActions());
        GuiApp.settle();
        return (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
    }

    /** Import: Folder, with the folder in its path field; "New project" is off, so the skeletons are added to the project that is open. */
    static void chooseFolder(ImportDataDialog dialog, File folder) {
        chosenFolders.add(folder);
        GuiApp.ui(() -> {
            dialog.folderRadio.setChecked(true);
            dialog.newProjectCheckBox.setChecked(false);
            dialog.folderPathField.setText(folder.getAbsolutePath());
            return null;
        });
        GuiApp.settle();
    }

    /** Import: JSON or binary file as a new skeleton of a new project. The menu item reuses one dialog, so every option is set, not left as it opens. */
    static void chooseFileIntoNewProject(ImportDataDialog dialog, File file, String skeletonName) {
        chosenFiles.add(file);
        GuiApp.ui(() -> {
            dialog.fileRadio.setChecked(true);
            dialog.filePathField.setText(file.getAbsolutePath());
            dialog.newProjectCheckBox.setChecked(true);
            dialog.createANewSkeletonRadio.setChecked(true);
            dialog.skeletonNameField.setText(skeletonName);
            return null;
        });
        GuiApp.settle();
    }

    /** Import: JSON or binary file into an existing skeleton ("New project" off), the existing attachments ignored or replaced. */
    static void chooseFileIntoExistingSkeleton(ImportDataDialog dialog, File file, SkeletonModel target, boolean replace) throws ReflectiveOperationException {
        EditorSelectBox<SkeletonModel> select = GuiApp.getField(dialog, "skeletonSelectBox");
        EditorCheckBox attachments = GuiApp.getField(dialog, replace ? "replaceRadio" : "ignoreRadio");
        chosenFiles.add(file);
        GuiApp.ui(() -> {
            dialog.fileRadio.setChecked(true);
            dialog.filePathField.setText(file.getAbsolutePath());
            dialog.newProjectCheckBox.setChecked(false);
            dialog.existingSkeletonRadio.setChecked(true);
            select.setSelected(target);
            attachments.setChecked(true);
            return null;
        });
        GuiApp.settle();
    }

    /**
     * What the Import button does: ImportDataDialog.result(TRUE), which runs onResult and importData, then the dialog hides (the button's own
     * listener does both). The button is not clicked: the dialog resizes while its option rows expand, and a click aimed before the layout
     * settled misses the button. Waits until the import has run: the dialog is gone and the editor is idle again.
     */
    static void pressImport(ImportDataDialog dialog) {
        GuiApp.ui(() -> {
            dialog.result(Boolean.TRUE);
            dialog.hide();
            return null;
        });
        try {
            GuiApp.waitFor("the import dialog to close", 60000, () -> !(EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog));
        } catch (AssertionError e) {
            GuiApp.screenshot("import-dialog-stuck");
            throw new AssertionError(e.getMessage() + " (build/screenshots/import-dialog-stuck.png)", e);
        }
        GuiApp.settle();
        GuiApp.settle();
    }

    // ------------------------------------------------------------------ what is on the screen

    /** The titles of the dialogs that are open (not hiding), bottom to top. */
    static List<String> openDialogTitles() {
        return GuiApp.ui(() -> {
            List<String> titles = new ArrayList<>();
            for (Actor actor : EditorGlobals.stage.getRoot().getChildren()) {
                if (actor instanceof EditorDialog && !((EditorDialog)actor).hiding) titles.add(((EditorDialog)actor).getTitleLabel().getText().toString());
            }
            return titles;
        });
    }

    static EditorDialog dialogTitled(String title) {
        return GuiApp.ui(() -> {
            for (Actor actor : EditorGlobals.stage.getRoot().getChildren()) {
                if (actor instanceof EditorDialog && !((EditorDialog)actor).hiding && ((EditorDialog)actor).getTitleLabel().getText().toString().equals(title)) return (EditorDialog)actor;
            }
            return null;
        });
    }

    /** All the label text in the dialog, one label per line. */
    static String textOf(EditorDialog dialog) {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            collect(dialog, text);
            return text.toString();
        });
    }

    private static void collect(Actor actor, StringBuilder text) {
        if (actor instanceof Label) text.append(((Label)actor).getText()).append('\n');
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collect(child, text);
    }

    /** Closes whatever dialogs are open (the error and warning windows an import leaves). */
    static void closeDialogs() {
        GuiApp.ui(() -> {
            for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; ++i) EditorGlobals.ui.getTopDialog().hide(null);
            return null;
        });
        GuiApp.settle();
    }

    /**
     * Puts the shared Import Data dialog (the menu and drag and drop reuse one instance) back to the state its constructor gives: the file source,
     * "New project" on, "Create a new skeleton", Ignore. Closes every open dialog first (the import window itself, error and warning windows) and
     * checks that none is left. The options are set through setChecked, so the dialog's own change listeners run as for a click.
     */
    static void restoreDefaults() throws Exception {
        Cleanup.run(ImportDialogDriver::restoreDialogOptions, ImportDialogDriver::forgetRecentImports);
    }

    private static void restoreDialogOptions() {
        closeDialogs();
        GuiApp.ui(() -> {
            ImportDataDialog dialog = EditorGlobals.ui.importDataDialog;
            if (dialog != null) {
                dialog.fileRadio.setChecked(true); // first: with Folder on, the New project box does not react
                dialog.newProjectCheckBox.setChecked(true);
                dialog.createANewSkeletonRadio.setChecked(true);
                try {
                    ((EditorCheckBox)GuiApp.getField(dialog, "ignoreRadio")).setChecked(true);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            }
            return null;
        });
        GuiApp.settle();
        GuiApp.waitFor("no dialog open after the import tests", 10000, () -> !EditorGlobals.ui.isDialogOpen());
    }

    /** Takes the files and folders the tests chose out of the recent lists the import recorded them in. */
    static void forgetRecentImports() {
        File[] files = chosenFiles.toArray(new File[0]);
        File[] folders = chosenFolders.toArray(new File[0]);
        chosenFiles.clear();
        chosenFolders.clear();
        GuiProjectFixture.forgetRecent(RecentPathType.importDataFile, false, files);
        GuiProjectFixture.forgetRecent(RecentPathType.importDataFolder, true, folders);
    }

    // ------------------------------------------------------------------ undo state (private in UndoManager)

    static boolean isBatching() throws ReflectiveOperationException {
        Field f = UndoManager.class.getDeclaredField("isBatching");
        f.setAccessible(true);
        return GuiApp.ui(() -> {
            try {
                return f.getBoolean(null);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        });
    }

    /** The size of the undo stack: UndoManager.undoHistory.undoStack. */
    static int undoStackSize() throws ReflectiveOperationException {
        Field historyField = UndoManager.class.getDeclaredField("undoHistory");
        historyField.setAccessible(true);
        Object history = historyField.get(null);
        Field stackField = history.getClass().getDeclaredField("undoStack");
        stackField.setAccessible(true);
        Array<?> stack = (Array<?>)stackField.get(history);
        return GuiApp.ui(() -> stack.size);
    }

    /** Puts the undo manager back to its normal state after a test whose import failed in a way that leaves it changed (batching on, disabled). */
    static void resetUndoState() {
        GuiApp.ui(() -> {
            UndoManager.setBatching(false);
            UndoManager.setDisabled(false);
            return null;
        });
    }

    // ------------------------------------------------------------------ the project

    static int skeletonCount() {
        return GuiApp.ui(() -> EditorGlobals.editor.project.skeletons.size);
    }

    static List<SkeletonModel> skeletons() {
        return GuiApp.ui(() -> {
            List<SkeletonModel> list = new ArrayList<>();
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) list.add(skeleton);
            return list;
        });
    }

    static List<String> skeletonNames() {
        return GuiApp.ui(() -> {
            List<String> names = new ArrayList<>();
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) names.add(skeleton.name);
            return names;
        });
    }

    /** The attachments of the skeleton with this name, each counted once whether it is in the skeleton's list, in a skin's list or both. */
    static List<AttachmentModel> attachmentsNamed(SkeletonModel skeleton, String name) {
        return GuiApp.ui(() -> {
            Set<AttachmentModel> found = Collections.newSetFromMap(new IdentityHashMap<>());
            for (AttachmentModel attachment : skeleton.attachments) if (attachment.name.equals(name)) found.add(attachment);
            for (SkinModel skin : skeleton.skins) for (AttachmentModel attachment : skin.attachments) if (attachment.name.equals(name)) found.add(attachment);
            return new ArrayList<>(found);
        });
    }

    /** Fails with the dialog titles when an error window is open. */
    static void assertNoErrorWindow(String what) {
        List<String> titles = openDialogTitles();
        assertFalse(what + ": an error window is open, dialogs " + titles, titles.contains(ERROR_TITLE));
    }
}
