package com.ownProject.rigflow.editor.images;

import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that before a pack run ImageFileProcessor deletes the files of the earlier run from the
 * output folder with a pattern built from the pack name without escaping, and it cuts the name at its last dot. So the
 * names hero[1] and char.v2 delete other files, and hero(1 is not a valid pattern at all.
 * <p>
 * Wanted: a run deletes the pages and the atlas file of its own pack name and nothing else, and does not throw.
 * The output folder holds an unrelated file that the old pattern matches, and the files of an earlier run of the same
 * pack (a page that this run does not write again included). After the run the folder holds the unrelated files unchanged
 * plus this run's page and atlas file.
 */
public class PackOutputDeleteTest {
    @Test(timeout = 120000)
    public void packNameWithSquareBrackets() throws Exception {
        check("hero[1]", "hero1.png", "hero11.jpg");
    }

    @Test(timeout = 120000)
    public void packNameWithADot() throws Exception {
        check("char.v2", "char1.png", "char.atlas");
    }

    @Test(timeout = 120000)
    public void packNameWithAnOpenParenthesis() throws Exception {
        check("hero(1", "hero1.png", "hero.png");
    }

    private static void check(String packName, String... unrelated) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-pack-output");
        try {
            File in = new File(dir, "in"), out = new File(dir, "out");
            assertTrue("input folder", in.mkdirs());
            assertTrue("output folder", out.mkdirs());
            writePng(new File(in, "a.png"), 12, 10, Color.GREEN);
            writePng(new File(in, "b.png"), 8, 14, Color.BLUE);
            byte[] staleBytes = "stale output of an earlier run".getBytes(StandardCharsets.UTF_8);
            for (String name : unrelated) Files.write(new File(out, name).toPath(), ("unrelated " + name).getBytes(StandardCharsets.UTF_8));
            // the earlier run of this pack: first page, a second page this run does not write, the atlas file
            for (String name : new String[]{packName + ".png", packName + "2.png", packName + ".atlas"}) Files.write(new File(out, name).toPath(), staleBytes);

            String error = "none";
            try {
                TestFixtures.headless(() -> {
                    RigflowPackerSettings settings = new RigflowPackerSettings();
                    settings.silent = true;
                    new ImageFileProcessor(settings, packName, null).process(in, out);
                    return null;
                });
            } catch (Throwable t) {
                error = t.toString();
            }

            List<String> expected = new ArrayList<>(Arrays.asList(unrelated));
            expected.add(packName + ".png");
            expected.add(packName + ".atlas");
            Collections.sort(expected);
            String[] names = out.list();
            if (names == null) names = new String[0];
            Arrays.sort(names);
            assertEquals("pack " + packName + ": error and the files in the output folder afterwards",
                    "error none; files " + expected, "error " + error + "; files " + Arrays.asList(names));
            for (String name : unrelated)
                assertEquals("pack " + packName + ": bytes of the unrelated file " + name, "unrelated " + name,
                        new String(Files.readAllBytes(new File(out, name).toPath()), StandardCharsets.UTF_8));
            assertFalse("pack " + packName + ": the page is this run's, not the earlier run's", Arrays.equals(staleBytes, Files.readAllBytes(new File(out, packName + ".png").toPath())));
            assertFalse("pack " + packName + ": the atlas file is this run's, not the earlier run's", Arrays.equals(staleBytes, Files.readAllBytes(new File(out, packName + ".atlas").toPath())));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static void writePng(File file, int width, int height, Color color) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        assertTrue("PNG written: " + file, ImageIO.write(image, "png", file));
    }
}
