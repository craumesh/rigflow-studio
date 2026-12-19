package com.ownProject.rigflow.editor.packer;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileProcessor;
import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that the packer settings window reads an empty scale field as 0 and its loop that drops the
 * zero scales never runs, so OK with one scale filled in saves [1, 0, 0, 0, 0] (with five suffixes and five resampling filters), and
 * the next pack run stops with "scale cannot be &lt;= 0". Settings that are already saved that way come back through
 * RigflowPackerSettings.normalizeLoaded() after they are read (the preferences, the packer settings of a project or an export settings
 * file, a pack settings file of the command line).
 * <p>
 * The settings are read with the JSON reader of the preferences (EditorGlobals.createPrefsJson) and normalizeLoaded() runs, as the five
 * loaders do. Wanted:
 * <ul>
 * <li>scale [1, 0, 0, 0, 0] with five suffixes and five filters: scale [1], suffix [""], one filter (bicubic); zero scales between
 * others are dropped together with their suffix and filter;</li>
 * <li>the same settings, then a pack run: no exception, the atlas is written, no scale folder "1/";</li>
 * <li>the three arrays of different lengths: no exception, the three arrays as they were read; a null scaleSuffix: no exception, it stays null
 * (the arrays are dropped from only when the three have the same length).</li>
 * </ul>
 */
public class PackerScaleTest {
    private static RigflowPackerSettings load(String json) {
        Headless.files();
        RigflowPackerSettings settings = EditorGlobals.createPrefsJson().fromJson(RigflowPackerSettings.class, json);
        settings.normalizeLoaded();
        return settings;
    }

    private static String describe(RigflowPackerSettings s) {
        return "scale " + Arrays.toString(s.scale) + ", suffix " + Arrays.toString(s.scaleSuffix) + ", resampling " + Arrays.toString(s.scaleResampling);
    }

    @Test(timeout = 60000)
    public void zeroScalesAreDroppedWhenSettingsAreLoaded() throws Exception {
        TestFixtures.headless(() -> {
            RigflowPackerSettings settings = load("{ scale: [ 1, 0, 0, 0, 0 ], scaleSuffix: [ \"\", \"\", \"\", \"\", \"\" ],"
                    + " scaleResampling: [ bicubic, bicubic, bicubic, bicubic, bicubic ] }");
            assertEquals("settings saved by OK with one scale", "scale [1.0], suffix [], resampling [bicubic]", describe(settings));
            return null;
        });
    }

    @Test(timeout = 60000)
    public void zeroScalesAreDroppedTogetherWithTheirSuffixAndResampling() throws Exception {
        TestFixtures.headless(() -> {
            RigflowPackerSettings settings = load("{ scale: [ 2, 0, 1, 0, 0.5 ], scaleSuffix: [ a, b, c, d, e ],"
                    + " scaleResampling: [ nearest, bilinear, bicubic, nearest, bilinear ] }");
            assertEquals("settings with zero scales between others", "scale [2.0, 1.0, 0.5], suffix [a, c, e], resampling [nearest, bicubic, bilinear]", describe(settings));
            return null;
        });
    }

    @Test(timeout = 60000)
    public void settingsWithOnlyZeroScalesBecomeTheDefaultScale() throws Exception {
        TestFixtures.headless(() -> {
            RigflowPackerSettings settings = load("{ scale: [ 0, 0 ], scaleSuffix: [ a, b ], scaleResampling: [ nearest, bilinear ] }");
            assertEquals("settings with no scale left", "scale [1.0], suffix [], resampling [bicubic]", describe(settings));
            return null;
        });
    }

    @Test(timeout = 120000)
    public void settingsSavedWithZeroScalesPackAfterTheyAreLoaded() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-packer-scale");
        try {
            File in = new File(dir, "in"), out = new File(dir, "out");
            assertTrue("input folder", in.mkdirs());
            assertTrue("output folder", out.mkdirs());
            writePng(new File(in, "a.png"), 12, 10, Color.GREEN);
            writePng(new File(in, "b.png"), 8, 14, Color.BLUE);
            TestFixtures.headless(() -> {
                RigflowPackerSettings settings = load("{ scale: [ 1, 0, 0, 0, 0 ], scaleSuffix: [ \"\", \"\", \"\", \"\", \"\" ],"
                        + " scaleResampling: [ bicubic, bicubic, bicubic, bicubic, bicubic ] }");
                settings.silent = true;
                new ImageFileProcessor(settings, "pack", null).process(in, out);
                return null;
            });
            String[] names = out.list();
            if (names == null) names = new String[0];
            Arrays.sort(names);
            assertEquals("files in the output folder after the pack run (no folder 1/ for a second scale)", "[pack.atlas, pack.png]", Arrays.toString(names));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 60000)
    public void arraysOfDifferentLengthsAreLeftAsTheyWereRead() throws Exception {
        TestFixtures.headless(() -> {
            RigflowPackerSettings settings = load("{ scale: [ 1, 0, 0, 0, 0 ], scaleSuffix: [ \"\", \"\" ], scaleResampling: [ bicubic ] }");
            assertEquals("settings whose three arrays differ in length", "scale [1.0, 0.0, 0.0, 0.0, 0.0], suffix [, ], resampling [bicubic]", describe(settings));
            return null;
        });
    }

    @Test(timeout = 60000)
    public void aNullSuffixArrayIsLeftNull() throws Exception {
        TestFixtures.headless(() -> {
            RigflowPackerSettings settings = load("{ scale: [ 1, 0 ], scaleSuffix: null, scaleResampling: [ bicubic, bicubic ] }");
            assertEquals("settings with scaleSuffix null", "scale [1.0, 0.0], suffix null, resampling [bicubic, bicubic]", describe(settings));
            return null;
        });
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
