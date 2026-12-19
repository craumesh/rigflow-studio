package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.GuiProjectFixture.Backend;
import com.ownProject.rigflow.test.GuiProjectFixture.Recents;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies relative audio path handling through the real Save As: a project with images and audio folders next to it is saved with
 * Save As into another folder. Afterwards the skeleton's audio path (like its images path, the control) must be relative to
 * the new project file and point at the same folder. The native file dialog is replaced by {@link GuiProjectFixture.Backend}.
 */
public class SaveAsAudioPathGuiTest {
    @Test(timeout = 300000)
    public void saveAsKeepsTheAudioPathRelative() throws Exception {
        GuiApp.startEditing();
        GuiProjectFixture.requireThrowawayUserData();
        GuiApp.newProject();
        File dir = TestFixtures.tempDir("rigflow-audiopath");
        File images = new File(dir, "orig/images"), audio = new File(dir, "orig/audio");
        assertTrue("folders", images.mkdirs() && audio.mkdirs());
        File projectFile = new File(dir, "orig/proj.rigflow");
        File dest = new File(dir, "dest");
        assertTrue("destination folder", dest.mkdirs());
        File target = new File(dest, "new.rigflow");
        try {
            GuiApp.ui(() -> {
                SkeletonModel skeleton = (SkeletonModel)EditorGlobals.editor.project.skeletons.first();
                skeleton.imagesPath = "images";
                skeleton.audioPath = "audio";
                return null;
            });
            GuiProjectFixture.saveCurrentProjectTo(projectFile);
            try (Backend backend = GuiProjectFixture.installBackend(); Recents recents = GuiProjectFixture.emptyRecents()) {
                recents.add(projectFile); // a recent file: Save As shows its window, Browse leads to the native dialog (the empty list is the M5b case)
                backend.answer = new FileHandle(target);
                GuiProjectFixture.edit("m5c-edited");
                int before = backend.calls.get();
                GuiApp.ui(() -> {
                    EditorGlobals.ui.mainMenu.saveProjectAsButton.toggle();
                    return null;
                });
                GuiProjectFixture.reachNativeDialog(backend, before);
                GuiApp.waitFor("the project to be saved to the new file", 30000, () -> target.isFile() && UndoManager.isClean() && !EditorGlobals.ui.isDialogOpen());
                GuiApp.settle();
                assertEquals("the project's file path after Save As", target.getAbsolutePath(), GuiApp.ui(() -> EditorGlobals.editor.project.filePath));
                String images1 = GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).imagesPath);
                String audio1 = GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).audioPath);
                assertEquals("images path after Save As (control: relative today)", "relative true, points at the folder true", describe(dest, images1, images));
                assertEquals("audio path after Save As", "relative true, points at the folder true", describe(dest, audio1, audio));
            }
        } finally {
            GuiApp.ui(() -> {
                for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.newProject();
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static String describe(File projectDir, String path, File folder) throws Exception {
        boolean relative = !new File(path).isAbsolute();
        File resolved = relative ? new File(projectDir, path) : new File(path);
        boolean sameFolder = resolved.getCanonicalFile().equals(folder.getCanonicalFile());
        return "relative " + relative + ", points at the folder " + sameFolder;
    }
}
