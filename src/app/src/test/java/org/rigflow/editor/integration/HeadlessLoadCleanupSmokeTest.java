package org.rigflow.editor.integration;

import org.rigflow.editor.project.Project;
import org.rigflow.editor.integration.LauncherSmokeTest.Child;
import org.rigflow.test.LoadScenes;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.rigflow.test.Assert.*;

/**
 * The real --headless command line on a project whose loading cleans something up (and so warns). Runs only with
 * {@code ./build.sh smoke} (see {@link LauncherSmokeTest}): the launcher jar is started with {@code java -jar} in a child JVM.
 * <p>
 * In that process the editor has no ProjectIO (EditorGlobals.editor.projectIO is set only by Editor.create()), so a warning made
 * while loading must not need it. For each of the scenes emptyTimeline, fewVertices and wrongKeyGroups ({@link LoadScenes}):
 * <ul>
 * <li>{@code --input <file>} (project info) and {@code --input <copy> --clean} (animation clean up, which saves the copy) end with
 * exit code 0 and "Complete." on stdout;</li>
 * <li>the output of the child (stdout and stderr together: the warnings may go to either) has every warning that loading the same
 * file with the editor's ProjectIO gives in this JVM. assertCleanExit is not used because the warnings may be on stderr.</li>
 * </ul>
 */
public class HeadlessLoadCleanupSmokeTest {
    private interface Scene {
        Project make() throws Exception;
    }

    private static void check(String name, Scene scene) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-headless-cleanup");
        try {
            File file = new File(dir, name + ".rigflow");
            List<String> expected = TestFixtures.headless(() -> {
                File saved = LoadScenes.save(scene.make(), dir, name);
                assertEquals("saved file", file.getAbsolutePath(), saved.getAbsolutePath());
                LoadScenes.Loaded loaded = LoadScenes.loadWithEditorIO(file);
                loaded.assertLoaded(name + " with the editor's ProjectIO");
                assertFalse(name + ": loading warns", loaded.warnings.isEmpty());
                return loaded.warnings;
            });
            File copy = new File(dir, name + "-clean.rigflow");
            Files.copy(file.toPath(), copy.toPath());

            File homeInfo = new File(dir, "home-info");
            Child info = LauncherSmokeTest.runChild(dir, homeInfo, Collections.<String>emptyList(),
                    Arrays.asList("--input", file.getAbsolutePath()));
            assertChild(name + " --input", info, homeInfo, expected);

            File homeClean = new File(dir, "home-clean");
            Child clean = LauncherSmokeTest.runChild(dir, homeClean, Collections.<String>emptyList(),
                    Arrays.asList("--input", copy.getAbsolutePath(), "--clean"));
            assertChild(name + " --input --clean", clean, homeClean, expected);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * Exit code 0, "Complete." on stdout, and the warnings of the editor's load in stdout or stderr as the one message that
     * ProjectIO.logWarnings logs: the header line, then exactly the expected warnings in order, one per line, then a line break.
     * (Each warning is also logged alone with "WARNING: " when it is made; those lines are not counted.)
     */
    private static void assertChild(String what, Child child, File home, List<String> expected) throws Exception {
        String details = "\n--- stdout (end) ---\n" + child.stdoutTail() + "\n--- stderr (end) ---\n" + child.stderrTail();
        assertTrue(what + ": child exit code " + child.exit + ": " + child.command + details, child.exit == 0);
        assertTrue(what + ": stdout has \"Complete.\"" + details, child.stdout().contains("Complete."));
        // ProjectIO.logWarnings logs a warning line, then all the warnings joined by "\n" in one message (ConsoleLog.info prints it as is).
        String block = "WARNING: The project loaded with warnings:\n" + String.join("\n", expected) + "\n";
        // ConsoleTranscoder encodes stdout/stderr in native.encoding (e.g. Cp1252 replaces Korean characters with '?'),
        // while rigflow.log always preserves exact UTF-8. Verify both the console-encoded block and the UTF-8 log.
        java.nio.charset.Charset nativeCs = java.nio.charset.Charset.forName(System.getProperty("native.encoding", "UTF-8"));
        String consoleBlock = new String(block.getBytes(nativeCs), nativeCs);
        String stdout = child.stdout().replace("\r\n", "\n");
        String stderr = child.stderr().replace("\r\n", "\n");
        assertTrue(what + ": the child output lacks the " + expected.size() + " warnings of the editor's load, in this order, as one block:\n  "
                + String.join("\n  ", expected) + details,
                stdout.contains(block) || stderr.contains(block) || stdout.contains(consoleBlock) || stderr.contains(consoleBlock));
        File logFile = new File(new File(home, LauncherSmokeTest.dataDirName()), "rigflow.log");
        assertTrue(what + ": rigflow.log written at " + logFile, logFile.isFile());
        String logText = Files.readString(logFile.toPath(), java.nio.charset.StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertTrue(what + ": UTF-8 rigflow.log lacks the exact warning block", logText.contains(block));
    }

    /** Removed while validating: AnimationModel.validateLoaded ("Removed empty dopesheet timeline"). */
    @Test(timeout = LauncherSmokeTest.TWO_CHILDREN_TEST_TIMEOUT)
    public void emptyTimeline() throws Exception {
        check("empty-timeline", LoadScenes::emptyTimeline);
    }

    /** Removed while normalizing: SkeletonModel.normalizeLoaded ("Removed attachment (too few vertices)"). */
    @Test(timeout = LauncherSmokeTest.TWO_CHILDREN_TEST_TIMEOUT)
    public void meshWithTooFewVertices() throws Exception {
        check("few-vertices", LoadScenes::fewVertices);
    }

    /** Fixed while validating: one "Fixed group for animation key" per key, plus the empty timeline. */
    @Test(timeout = LauncherSmokeTest.TWO_CHILDREN_TEST_TIMEOUT)
    public void keysInWrongGroups() throws Exception {
        check("wrong-key-groups", LoadScenes::wrongKeyGroups);
    }
}
