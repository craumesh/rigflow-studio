package com.ownProject.rigflow.editor.importer;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies Import Data with Import: Folder always fails. ImportDataDialog.importData passes the folder,
 * not the file of the loop, to importSkeleton, and it takes every file of the folder. A failure leaves the skeletons that are already in
 * the project and, in the merge into an existing skeleton, undo batching on.
 * <p>
 * The tests open the dialog from the main menu, choose Folder (with "New project" off, so the skeletons are added to the open project) and press
 * Import. The skeleton JSON is resources/fixtures/skeleton/full-skeleton.json under other names.
 * <ul>
 * <li>(a) a folder with two skeleton JSON files, notes.txt and image.png: two skeletons more, no error window, undo batching off
 * (build/screenshots/folder-import-a-imported.png);</li>
 * <li>(b) a good file (a-good.json, read first) and a broken one (b-broken.json): the skeletons of the project are what they were, undo batching
 * and disabling are off again, the error window is open (folder-import-b-error.png);</li>
 * <li>(c) the same, with a bone's setup x changed after UndoManager.record and not committed before the import: the bone keeps the new value, the
 * undo stack grew by one (the edit, committed when the import started), one undo gives the old value back;</li>
 * <li>(d) a folder with upper.JSON and lower.json: two skeletons more;</li>
 * <li>(e) a folder without skeleton files: the skeletons of the project are what they were, the error window is open (folder-import-e-error.png).</li>
 * </ul>
 */
public class FolderImportGuiTest {
    private static byte[] pngBytes() throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        assertTrue("PNG written", ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", out));
        return out.toByteArray();
    }

    private static void writeSkeleton(File file) throws Exception {
        Files.write(file.toPath(), TestFixtures.resourceBytes(TestFixtures.FIXTURE));
    }

    private static void importFolder(File folder) {
        ImportDataDialog dialog = ImportDialogDriver.open();
        ImportDialogDriver.chooseFolder(dialog, folder);
        ImportDialogDriver.pressImport(dialog);
    }

    private static void startProject() {
        GuiApp.startEditing();
        ImportDialogDriver.closeDialogs();
        ImportDialogDriver.resetUndoState();
        GuiApp.newProject();
    }

    private interface DirAction {
        void run(File dir) throws Exception;
    }

    private static void runWithCleanup(String prefix, DirAction body) throws Exception {
        File dir = TestFixtures.tempDir(prefix);
        Cleanup.run(
                () -> body.run(dir),
                ImportDialogDriver::resetUndoState,
                ImportDialogDriver::restoreDefaults,
                GuiApp::newProject,
                () -> TestFixtures.deleteRecursively(dir));
    }

    @Test(timeout = 300000)
    public void folderWithTwoSkeletonFilesAddsTwoSkeletons() throws Exception {
        startProject();
        runWithCleanup("rigflow-folder-import-a", dir -> {
            File folder = new File(dir, "skeletons");
            assertTrue("folder", folder.mkdirs());
            writeSkeleton(new File(folder, "first.json"));
            writeSkeleton(new File(folder, "second.json"));
            Files.write(new File(folder, "notes.txt").toPath(), "not a skeleton".getBytes("UTF-8"));
            Files.write(new File(folder, "image.png").toPath(), pngBytes());
            int before = ImportDialogDriver.skeletonCount();

            importFolder(folder);

            GuiApp.screenshot("folder-import-a-imported");
            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertFalse("dialogs open after the import: " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            List<String> names = ImportDialogDriver.skeletonNames();
            assertEquals("skeletons in the project afterwards (" + names + ")", before + 2, ImportDialogDriver.skeletonCount());
            assertTrue("the project has the skeletons first and second: " + names, names.contains("first") && names.contains("second"));
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            assertFalse("undo recording is on after the import", GuiApp.ui(UndoManager::isDisabled));
            GuiApp.checkErrors();
        });
    }

    @Test(timeout = 300000)
    public void aBrokenFileCancelsTheWholeFolder() throws Exception {
        startProject();
        runWithCleanup("rigflow-folder-import-b", dir -> {
            File folder = new File(dir, "skeletons");
            assertTrue("folder", folder.mkdirs());
            writeSkeleton(new File(folder, "a-good.json"));
            ImportDialogDriver.write(new File(folder, "b-broken.json"), "{ \"skeleton\": { \"hash\": ");
            List<SkeletonModel> before = ImportDialogDriver.skeletons();

            importFolder(folder);

            GuiApp.screenshot("folder-import-b-error");
            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertTrue("the error window is open, dialogs " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            assertEquals("skeletons of the project after the failed import: " + ImportDialogDriver.skeletonNames(), before, ImportDialogDriver.skeletons());
            assertFalse("undo batching is off after the failed import", ImportDialogDriver.isBatching());
            assertFalse("undo recording is on after the failed import", GuiApp.ui(UndoManager::isDisabled));
        });
    }

    @Test(timeout = 300000)
    public void aFailedFolderImportKeepsTheEditThatWasNotCommitted() throws Exception {
        startProject();
        runWithCleanup("rigflow-folder-import-c", dir -> {
            File folder = new File(dir, "skeletons");
            assertTrue("folder", folder.mkdirs());
            writeSkeleton(new File(folder, "a-good.json"));
            ImportDialogDriver.write(new File(folder, "b-broken.json"), "{ \"skeleton\": { \"hash\": ");
            BoneModel bone = GuiApp.ui(() -> GuiApp.skeleton().bones.first());
            float original = GuiApp.ui(() -> bone.setupX);
            float edited = original + 37.0f;
            int stackBefore = GuiApp.ui(() -> {
                UndoManager.beginGroup(); // what was done before is committed; the edit below is pending
                try {
                    return ImportDialogDriver.undoStackSize();
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            });
            GuiApp.ui(() -> {
                UndoManager.record(bone);
                bone.setupX = edited;
                return null;
            });
            List<SkeletonModel> before = ImportDialogDriver.skeletons();

            importFolder(folder);

            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertTrue("the error window is open, dialogs " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            assertEquals("skeletons of the project after the failed import", before, ImportDialogDriver.skeletons());
            assertEquals("setup x of the bone edited before the import", Float.valueOf(edited), GuiApp.ui(() -> bone.setupX));
            assertEquals("undo stack after the failed import (the size before, and the edit)", stackBefore + 1, ImportDialogDriver.undoStackSize());
            GuiApp.ui(() -> {
                UndoManager.undo();
                return null;
            });
            assertEquals("setup x of the bone after one undo", Float.valueOf(original), GuiApp.ui(() -> bone.setupX));
            assertEquals("undo stack after the undo", stackBefore, ImportDialogDriver.undoStackSize());
        });
    }

    @Test(timeout = 300000)
    public void aCapitalJsonExtensionIsASkeletonFile() throws Exception {
        startProject();
        runWithCleanup("rigflow-folder-import-d", dir -> {
            File folder = new File(dir, "skeletons");
            assertTrue("folder", folder.mkdirs());
            writeSkeleton(new File(folder, "upper.JSON"));
            writeSkeleton(new File(folder, "lower.json"));
            int before = ImportDialogDriver.skeletonCount();

            importFolder(folder);

            GuiApp.screenshot("folder-import-d-imported");
            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertFalse("dialogs open after the import: " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            assertEquals("skeletons in the project afterwards (" + ImportDialogDriver.skeletonNames() + ")", before + 2, ImportDialogDriver.skeletonCount());
            GuiApp.checkErrors();
        });
    }

    @Test(timeout = 300000)
    public void aFolderWithoutSkeletonFilesImportsNothingAndShowsTheError() throws Exception {
        startProject();
        runWithCleanup("rigflow-folder-import-e", dir -> {
            File folder = new File(dir, "other");
            assertTrue("folder", folder.mkdirs());
            Files.write(new File(folder, "notes.txt").toPath(), "not a skeleton".getBytes("UTF-8"));
            Files.write(new File(folder, "image.png").toPath(), pngBytes());
            List<SkeletonModel> before = ImportDialogDriver.skeletons();

            importFolder(folder);

            GuiApp.screenshot("folder-import-e-error");
            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertTrue("the error window is open, dialogs " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            assertEquals("skeletons of the project after the import of a folder without skeleton files", before, ImportDialogDriver.skeletons());
            assertFalse("undo batching is off", ImportDialogDriver.isBatching());
            assertFalse("undo recording is on", GuiApp.ui(UndoManager::isDisabled));
            assertTrue("the project keeps its skeleton: " + ImportDialogDriver.skeletonNames(), ImportDialogDriver.skeletonCount() >= 1);
        });
    }
}
