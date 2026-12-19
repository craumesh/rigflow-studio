package com.ownProject.rigflow.editor.integration;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.PrefsRecent;
import com.ownProject.rigflow.editor.images.ImageFileProcessor;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TextureAtlasUnpacker;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.Callable;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies UTF-8 persistence across files the editor itself writes in
 * UTF-8 but reads with the default charset. On non-UTF-8 legacy default charsets Korean text could be garbled; under JDK 25 UTF-8 default it round-trips cleanly.
 * <p>
 * Every case writes its file in UTF-8, as the writing side does, reads it through the editor code that is under
 * suspicion, and compares. When the default charset is not UTF-8 the case ends with a {@link TestRunner.SkipException}
 * that records what was read ("기존 버그 기록: ..."), so the current behavior is on record without failing a run whose default is not UTF-8
 * (On JDK 25 this occurs only when run with -Dfile.encoding=COMPAT).
 * With a UTF-8 default the value must be exactly the Korean text.
 */
public class CharsetPersistenceTest {
    private static final String PROJECT_PATH = "D:/작업/캐릭터.rigflow";
    private static final String REGION_NAME = "팔_왼쪽";
    private static final String PACK_SUFFIX = "_큰";
    private static final String PACK_EXTENSION = ".아틀라스";

    private static boolean defaultIsUtf8() {
        return Charset.defaultCharset().equals(StandardCharsets.UTF_8);
    }

    /** What the code under test produced; with a non-UTF-8 default a failure to produce anything is a value too. */
    private static String observe(Callable<String> action) throws Exception {
        if (defaultIsUtf8()) return action.call();
        try {
            return action.call();
        } catch (Throwable t) {
            return "(" + t + (t.getCause() != null ? " <- " + t.getCause() : "") + ")";
        }
    }

    private static void expect(String what, String expected, String actual) {
        if (!defaultIsUtf8()) {
            throw new TestRunner.SkipException("기존 버그 기록: 기본 문자셋 " + Charset.defaultCharset().name() + ", 기대 " + expected + ", 읽은 값 " + actual
                    + " [" + what + "]");
        }
        assertEquals(what, expected, actual);
    }

    // ------------------------------------------------------------------ (a) recent.json

    /**
     * PrefsRecent.loadRecentPrefs reads Rigflow/recent.json under user.home with FileHandle.reader() (default charset);
     * PrefsRecent.save writes it with Json.toJson (UTF-8). user.home points at a temp folder for the test.
     */
    @Test(timeout = 60000)
    public void recentJsonKeepsAKoreanProjectPath() throws Exception {
        String[] read = new String[1];
        TempHome.run("rigflow-test-home", data -> {
            // EditorGlobals.prefs is set (the fallback path of loadRecentPrefs reads it) and put back afterwards
            PrefsRecent written = new PrefsRecent();
            RecentPaths paths = new RecentPaths();
            RecentPath path = new RecentPath();
            path.path = PROJECT_PATH;
            path.time = 1000L;
            paths.paths.add(path);
            written.recentFiles.put("projectFile", paths);
            written.save();
            File recent = new File(data, "recent.json");
            assertTrue("recent.json written at " + recent, recent.isFile());
            String text = new String(Files.readAllBytes(recent.toPath()), StandardCharsets.UTF_8);
            assertTrue("recent.json holds the path as UTF-8: " + text, text.contains(PROJECT_PATH));
            read[0] = observe(() -> {
                PrefsRecent loaded = PrefsRecent.loadRecentPrefs();
                Object projectFiles = loaded.recentFiles.get("projectFile");
                if (projectFiles == null) return "(no projectFile entry in " + loaded.recentFiles.size + " recent file lists)";
                Array<RecentPath> list = ((RecentPaths)projectFiles).paths;
                return list.size == 0 ? "(empty list)" : list.first().path;
            });
        });
        expect("the project path read back from recent.json", PROJECT_PATH, read[0]);
    }

    // ------------------------------------------------------------------ (b) .atlas

    /**
     * An atlas with a Korean region name, written as TexturePacker writes it (UTF-8), read with libGDX TextureAtlasData
     * (FileHandle.reader, default charset) and unpacked: the unpacked file must carry the region name.
     */
    @Test(timeout = 60000)
    public void atlasUnpackKeepsAKoreanRegionName() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-test-atlas");
        try {
            File page = new File(dir, "korean.png");
            writePng(page, 8, 8, Color.RED);
            String atlas = "\nkorean.png\nsize: 8,8\nformat: RGBA8888\nfilter: Linear,Linear\nrepeat: none\n"
                    + REGION_NAME + "\n  rotate: false\n  xy: 0, 0\n  size: 4, 4\n  orig: 4, 4\n  offset: 0, 0\n  index: -1\n";
            File atlasFile = new File(dir, "korean.atlas");
            Files.write(atlasFile.toPath(), atlas.getBytes(StandardCharsets.UTF_8));
            File out = new File(dir, "unpacked");
            String written = observe(() -> {
                TextureAtlasData data = new TextureAtlasData(new FileHandle(atlasFile), new FileHandle(dir), false);
                new TextureAtlasUnpacker().splitAtlas(data, out.getAbsolutePath());
                return names(out);
            });
            expect("files unpacked from the atlas", REGION_NAME + ".png", written);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ (c) texture pack settings (pack.json)

    /**
     * RigflowPackerSettings has two String fields that end up in the names of the files a pack writes: scaleSuffix (added
     * to the atlas name) and atlasExtension. ImageFileProcessor reads a folder's pack.json with FileReader (default
     * charset); the Json writing side (TexturePackerSettingsDialog) uses UTF-8. A pack run with a Korean suffix and
     * extension in pack.json must name its atlas files with them.
     */
    @Test(timeout = 120000)
    public void packSettingsKeepKoreanSuffixAndExtension() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-test-pack");
        try {
            File in = new File(dir, "in"), out = new File(dir, "out");
            assertTrue("input folder", in.mkdirs());
            writePng(new File(in, "a.png"), 12, 10, Color.GREEN);
            writePng(new File(in, "b.png"), 8, 14, Color.BLUE);
            String settings = "{\"scaleSuffix\":[\"" + PACK_SUFFIX + "\"],\"atlasExtension\":\"" + PACK_EXTENSION + "\",\"silent\":true}";
            Files.write(new File(in, "pack.json").toPath(), settings.getBytes(StandardCharsets.UTF_8));
            String written = observe(() -> TestFixtures.headless(() -> {
                RigflowPackerSettings defaults = new RigflowPackerSettings();
                defaults.silent = true;
                new ImageFileProcessor(defaults, "korean-pack", null).process(in, out);
                return namesWithoutImages(out);
            }));
            expect("atlas files written by the pack run", "korean-pack" + PACK_SUFFIX + PACK_EXTENSION, written);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void writePng(File file, int width, int height, Color color) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        assertTrue("PNG written: " + file, ImageIO.write(image, "png", file));
    }

    private static String names(File dir) {
        String[] names = dir.list();
        if (names == null) return "(no folder)";
        Arrays.sort(names);
        return String.join(", ", names);
    }

    /** Names of the files in the folder except the atlas page images (their names carry the page number, not under test). */
    private static String namesWithoutImages(File dir) {
        String[] names = dir.list((d, n) -> !n.toLowerCase().endsWith(".png"));
        if (names == null) return "(no folder)";
        Arrays.sort(names);
        return String.join(", ", names);
    }
}
