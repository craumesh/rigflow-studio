package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.io.IOException;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies relative audio path handling: Project.setFilePath makes the skeletons' images paths relative to the project file but not
 * their audio paths, which stay absolute. Save As puts the resolved (absolute) folder paths into the skeletons and then calls
 * setFilePath with the new file; opening a project calls setFilePath too. So a project saved elsewhere, or opened from a
 * file whose audio path is absolute, keeps an absolute audio path that breaks when the folders move together.
 * <p>
 * Wanted: after setFilePath the audio path is relative to the project file's folder and still points at the same folder
 * (the images path, which is relative today, is the control in both tests). The real Save As is tested in SaveAsAudioPathGuiTest.
 */
public class ProjectAudioPathTest {
    private static String describe(File projectDir, String path, File folder) throws IOException {
        boolean relative = !new File(path).isAbsolute();
        File resolved = relative ? new File(projectDir, path) : new File(path);
        boolean sameFolder = resolved.getCanonicalFile().equals(folder.getCanonicalFile());
        return "relative " + relative + ", points at the folder " + sameFolder;
    }

    /** The Save As sequence on the project: absolute folder paths go into the skeleton, then the new file path is set. */
    @Test(timeout = 60000)
    public void setFilePathMakesTheAudioPathRelativeLikeTheImagesPath() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-audiopath");
        try {
            File orig = new File(dir, "orig"), dest = new File(dir, "dest");
            File images = new File(orig, "images"), audio = new File(orig, "audio");
            assertTrue("folders", images.mkdirs() && audio.mkdirs() && dest.mkdirs());
            String[] result = TestFixtures.headless(() -> {
                Project project = new Project();
                SkeletonModel skeleton = project.addSkeleton("m5c");
                project.setFilePath(new File(orig, "proj.rigflow").getAbsolutePath());
                skeleton.imagesPath = images.getPath().replace('\\', '/'); // FileHandle.path(), as Save As stores it
                skeleton.audioPath = audio.getPath().replace('\\', '/');
                project.setFilePath(new File(dest, "new.rigflow").getAbsolutePath());
                return new String[]{describe(dest, skeleton.imagesPath, images), describe(dest, skeleton.audioPath, audio)};
            });
            assertEquals("images path after setFilePath (control: relative today)", "relative true, points at the folder true", result[0]);
            assertEquals("audio path after setFilePath", "relative true, points at the folder true", result[1]);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** Opening a project file whose skeleton holds an absolute audio path (loadProject sets the file path). */
    @Test(timeout = 60000)
    public void openingAProjectWithAnAbsoluteAudioPathMakesItRelative() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-audiopath");
        try {
            File audio = new File(dir, "orig/audio");
            File images = new File(dir, "orig/images");
            File projectDir = new File(dir, "other");
            assertTrue("folders", audio.mkdirs() && images.mkdirs() && projectDir.mkdirs());
            File file = new File(projectDir, "abs.rigflow");
            String[] result = TestFixtures.headless(() -> {
                Project project = new Project();
                SkeletonModel skeleton = project.addSkeleton("m5c");
                skeleton.imagesPath = images.getAbsolutePath().replace('\\', '/');
                skeleton.audioPath = audio.getAbsolutePath().replace('\\', '/');
                assertTrue("the project is saved", new ProjectIO().saveProject(project, new FileHandle(file), false));
                Project opened = new ProjectIO().loadProject(new FileHandle(file));
                SkeletonModel openedSkeleton = opened.skeletons.first();
                return new String[]{describe(projectDir, openedSkeleton.imagesPath, images), describe(projectDir, openedSkeleton.audioPath, audio)};
            });
            assertEquals("images path after opening (control: relative today)", "relative true, points at the folder true", result[0]);
            assertEquals("audio path after opening", "relative true, points at the folder true", result[1]);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
