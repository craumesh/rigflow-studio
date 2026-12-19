package com.ownProject.rigflow.editor.integration;

import com.ownProject.rigflow.editor.integration.LauncherSmokeTest.Child;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that command line export of images (and of videos, and of JSON or binary with an atlas
 * packed) runs in the editor's window and starts in WindowedCommandRunner.processExportCommand, which reads the export settings from a local
 * variable that is null (ExportSettings exportSettings = null; exportSettings.project), so the export ends in a NullPointerException.
 * <p>
 * Runs only with {@code ./build.sh smoke} (see {@link LauncherSmokeTest}): the launcher jar is started with {@code java -jar} in a child JVM with its
 * own user.home, as the other smoke cases do, with {@code --input} the golden project, {@code --output} a folder and {@code --export} a settings file
 * for the PNG format: the animation "walk" as a file per frame. A child that does not end within LauncherSmokeTest.CHILD_LIMIT_SECONDS is ended and
 * the test fails. This case starts the editor window: the launcher's splash shows on the user's screen for a moment.
 * <p>
 * The output folder is made before the run: an image export writes <name>_NN.png into the output path when that is an existing folder, and otherwise
 * uses the path as the start of the file names (so a missing "out" would give out_00.png to out_10.png next to it, not inside it).
 * <p>
 * Expected: exit code 0, "Complete." in the child's output, and PNG files in the output folder (11 for the animation walk at 10 frames per second),
 * each readable as an image.
 */
public class CliImageExportSmokeTest {
    private static final String PNG_SETTINGS = "{\"class\":\"export-png\",\"exportType\":\"animation\",\"skeletonType\":\"all\",\"animationType\":\"single\","
            + "\"animation\":\"walk\",\"skinType\":\"current\",\"renderImages\":true,\"renderBones\":false,\"renderOthers\":false,\"scale\":100,\"msaa\":0,"
            + "\"fps\":10,\"compression\":6}";

    /** The command of a child as LauncherSmokeTest builds it: own user.home, closed proxy port, no access flags, then -jar and the arguments. */
    private static List<String> command(File home, String... args) {
        return LauncherSmokeTest.childCommand(home, java.util.Collections.emptyList(), Arrays.asList(args));
    }

    private static void collectPngs(File dir, List<File> out) {
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files);
        for (File file : files) {
            if (file.isDirectory()) collectPngs(file, out);
            else if (file.getName().toLowerCase().endsWith(".png")) out.add(file);
        }
    }

    @Test(timeout = LauncherSmokeTest.ONE_CHILD_TEST_TIMEOUT)
    public void exportPngFramesFromTheCommandLine() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-cli-export");
        try {
            File project = new File(dir, "baseline-project.rigflow");
            Files.write(project.toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
            File settings = new File(dir, "export-png.json");
            Files.write(settings.toPath(), PNG_SETTINGS.getBytes(StandardCharsets.UTF_8));
            File out = new File(dir, "out");
            assertTrue("output folder", out.mkdirs());

            ProcessBuilder builder = new ProcessBuilder(command(new File(dir, "home"), "--input", project.getAbsolutePath(), "--output", out.getAbsolutePath(),
                    "--export", settings.getAbsolutePath()));
            builder.directory(dir);
            builder.environment().put("ALSOFT_DRIVERS", "null"); // OpenAL Soft's silent output, as in ./build.sh gui-test
            Child child = LauncherSmokeTest.runChild(builder);

            String report = "\n--- stdout (end) ---\n" + child.stdoutTail() + "\n--- stderr (end) ---\n" + child.stderrTail();
            assertEquals("exit code of --export with the PNG format: " + child.command + report, 0, child.exit);
            assertTrue("stdout of --export has \"Complete.\"" + report, child.stdout().contains("Complete."));
            List<File> pngs = new ArrayList<>();
            collectPngs(out, pngs);
            assertTrue("PNG files written to " + out + " (frames of the animation walk at 10 frames per second, more than one); the folder holds " + Arrays.toString(out.list()) + report,
                    pngs.size() > 1);
            assertEquals("PNG files for the animation walk at 10 frames per second: " + pngs, 11, pngs.size());
            for (File png : pngs) {
                BufferedImage image = ImageIO.read(png);
                assertNotNull("the PNG " + png + " is readable", image);
                assertTrue("the PNG " + png + " has a size: " + image.getWidth() + "x" + image.getHeight(), image.getWidth() > 0 && image.getHeight() > 0);
            }
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
