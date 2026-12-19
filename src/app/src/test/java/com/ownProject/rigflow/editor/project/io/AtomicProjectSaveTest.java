package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies atomic project saving. ProjectIO.saveProject wrote the bytes to a temporary file
 * in the user's temp folder and then copied them over the project file, which empties the project file first. A failure while
 * replacing it leaves the project file empty or cut short.
 * <p>
 * Wanted: the project file is replaced as a whole or not at all; a saved project goes to a folder that does not exist yet
 * (the folder is created) and to a file name without a folder (the working folder); no temporary file stays next to it.
 * <p>
 * A failure while the bytes are written cannot be injected in a repeatable way, so it is not tested. The failure that is injected is
 * the one at the end: another stream of this process holds the project file open (java.io opens without delete sharing on
 * Windows), so the file cannot be replaced by a rename. Overwriting in place still works then, replacing it does not.
 */
public class AtomicProjectSaveTest {
    /** Saves a new project with one skeleton of this name (the project is built in the headless editor environment). */
    private static boolean save(String skeletonName, FileHandle file) throws Exception {
        return TestFixtures.headless(() -> {
            Project project = new Project();
            project.addSkeleton(skeletonName);
            return new ProjectIO().saveProject(project, file, false);
        });
    }

    private static List<String> names(File dir) {
        String[] names = dir.list();
        if (names == null) return Collections.singletonList("(no folder)");
        Arrays.sort(names);
        return new ArrayList<>(Arrays.asList(names));
    }

    /** Move failure injection: the target is held open by a java.io stream while another project is saved over it. */
    @Test(timeout = 60000)
    public void saveOverAnOpenFileFailsAndKeepsTheOriginal() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-atomic-save-held");
        File controlDir = TestFixtures.tempDir("rigflow-atomic-save-control");
        try {
            File target = new File(dir, "keep.rigflow");
            assertTrue("the first save works", save("original", new FileHandle(target)));
            byte[] original = Files.readAllBytes(target.toPath());
            File control = new File(controlDir, "control.rigflow");
            assertTrue("the control save works", save("changed", new FileHandle(control)));
            byte[] replacement = Files.readAllBytes(control.toPath());
            assertFalse("the two projects save to different bytes (otherwise this test cannot tell them apart)", Arrays.equals(original, replacement));

            String result;
            try (FileInputStream holder = new FileInputStream(target)) {
                try {
                    result = "returned " + save("changed", new FileHandle(target));
                } catch (Throwable t) {
                    result = "threw " + t;
                }
            }
            byte[] after = Files.readAllBytes(target.toPath());
            String bytes = Arrays.equals(after, original) ? "unchanged" : Arrays.equals(after, replacement) ? "replaced by the new project" : "other (" + after.length + " bytes, original " + original.length + ")";
            assertEquals("saving over a file another stream holds open", "returned false; target bytes unchanged; files in the folder [keep.rigflow]",
                    result + "; target bytes " + bytes + "; files in the folder " + names(dir));
        } finally {
            TestFixtures.deleteRecursively(dir);
            TestFixtures.deleteRecursively(controlDir);
        }
    }

    /** A path in folders that do not exist yet: they are created and the project is saved (as before). */
    @Test(timeout = 60000)
    public void saveIntoAFolderThatDoesNotExistCreatesIt() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-atomic-save-newdir");
        try {
            File target = new File(dir, "a/b/c/out.rigflow");
            assertFalse("the folder does not exist before", target.getParentFile().exists());
            assertTrue("the save returns true", save("fresh", new FileHandle(target)));
            assertTrue("the project file exists", target.isFile());
            assertEquals("files in the new folder", Collections.singletonList("out.rigflow"), names(target.getParentFile()));
            byte[] saved = Files.readAllBytes(target.toPath());
            File control = new File(dir, "control.rigflow");
            assertTrue("the control save works", save("fresh", new FileHandle(control)));
            assertTrue("the saved bytes are the project's (same as a save to an existing folder)", Arrays.equals(saved, Files.readAllBytes(control.toPath())));
            Project loaded = TestFixtures.headless(() -> TestFixtures.loadProject(target));
            assertEquals("skeleton name read back", "fresh", loaded.skeletons.first().name);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** A file name without a folder is saved in the working folder of the test JVM (removed afterwards). */
    @Test(timeout = 60000)
    public void saveToAFileNameWithoutAFolderUsesTheWorkingFolder() throws Exception {
        String token = "atomic-save-relative-" + System.nanoTime();
        String name = token + ".rigflow";
        File working = new File("").getAbsoluteFile();
        try {
            assertTrue("the save returns true", save("relative", new FileHandle(name)));
            File saved = new File(working, name);
            assertTrue("the project file is in the working folder " + working, saved.isFile());
            List<String> mine = new ArrayList<>();
            String[] all = working.list();
            if (all != null) for (String n : all) if (n.contains(token)) mine.add(n);
            Collections.sort(mine);
            assertEquals("files of this save in the working folder", Collections.singletonList(name), mine);
            Project loaded = TestFixtures.headless(() -> TestFixtures.loadProject(saved));
            assertEquals("skeleton name read back", "relative", loaded.skeletons.first().name);
        } finally {
            String[] all = working.list();
            if (all != null) for (String n : all) if (n.contains(token)) new File(working, n).delete();
        }
    }
}
