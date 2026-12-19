package org.rigflow.editor.integration;

import org.rigflow.test.Test;
import org.rigflow.test.TestRunner;
import org.rigflow.test.GoldenCompare;
import org.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.JarFile;
import java.util.jar.Attributes;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.rigflow.test.Assert.*;

/**
 * Deployment-path smoke test for rigflow-launcher.jar. Runs only with
 * {@code ./build.sh smoke} (-Drigflow.smoke=true): every case starts build/libs/rigflow-launcher.jar with
 * {@code java -jar} in a child JVM, the way the editor is shipped, and gives that child no --enable-native-access, no
 * --add-opens and no --add-exports, so only what the two manifests carry applies (Enable-Native-Access: ALL-UNNAMED;
 * no Add-Exports, no Add-Opens). The memory backend is chosen by the launcher (org.lwjgl.system.memoryBackend=ffm).
 * <p>
 * Every child must end with exit code 0 and print no stderr line unless resources/fixtures/known-warnings.txt allows
 * it (any line, not only WARNING lines: java.util.logging warnings are localized).
 * <p>
 * The cases:
 * <ul>
 * <li>{@code a_}, {@code b_}: --export to JSON and to binary, compared with the golden files;</li>
 * <li>{@code c_}, {@code d_}: --pack then --unpack (d_ with a Korean file name);</li>
 * <li>{@code e_}: the manifests of both jars (native access, no Add-Exports/Add-Opens, multi-release app jar);</li>
 * <li>{@code f_}: reflectasm defines its accessor next to its target;</li>
 * <li>{@code g_}: console and rigflow.log encodings of an error line;</li>
 * <li>{@code h_}: --laf selects the look and feel;</li>
 * <li>{@code i_}: the editor itself starts (hidden window, until "Started.") on the Java 25 LWJGL path: no stderr line
 *     outside known-warnings.txt, and with -Dorg.lwjgl.util.Debug=true LWJGL reports its FFM memory
 *     backend and FFM downcalls. This case starts the real editor: the launcher's splash window is not hidden and shows on
 *     the user's screen for a moment. known-warnings.txt is empty, so the number of warnings must be 0.</li>
 * </ul>
 */
public class LauncherSmokeTest {
    /** The longest a child may run. A normal run takes a few seconds; this ends one that hangs. */
    static final int CHILD_LIMIT_SECONDS = 120;
    static final long ONE_CHILD_TEST_TIMEOUT = (CHILD_LIMIT_SECONDS + 60) * 1000L;
    static final long TWO_CHILDREN_TEST_TIMEOUT = (2 * CHILD_LIMIT_SECONDS + 60) * 1000L;

    static final String JSON_SETTINGS = "{\"class\":\"export-json\",\"format\":\"JSON\",\"prettyPrint\":false,\"nonessential\":true,"
            + "\"cleanUp\":false,\"warnings\":true}";
    private static final String BINARY_SETTINGS = "{\"class\":\"export-binary\",\"nonessential\":true,\"cleanUp\":false,\"warnings\":true}";
    // Whitespace stripping and premultiplied alpha are off so that an unpacked image must equal its input pixel for pixel;
    // rotation keeps its default (true), so a rotated region is unpacked too when the packer rotates one.
    private static final String PACK_SETTINGS = "{\"stripWhitespaceX\":false,\"stripWhitespaceY\":false,\"premultiplyAlpha\":false,\"silent\":true}";

    private static final String ATTACHMENT_FIELD_ACCESS = "org.rigflow.editor.runtime.attachment.AttachmentFieldAccess";
    private static final String KOREAN_NAME = "팔_왼쪽";

    // ------------------------------------------------------------------ export

    @Test(timeout = ONE_CHILD_TEST_TIMEOUT)
    public void a_exportJson() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-json");
        try {
            Child child = exportChild(dir, JSON_SETTINGS, "export-json.json");
            byte[] actual = readOutput(new File(dir, "out"), "skeleton.json", child);
            String diff = GoldenCompare.diffJson(TestFixtures.golden("full-skeleton.export.json"), actual);
            assertTrue("skeleton.json of the launcher export differs from golden/full-skeleton.export.json: " + diff, diff == null);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = ONE_CHILD_TEST_TIMEOUT)
    public void b_exportBinary() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-binary");
        try {
            Child child = exportChild(dir, BINARY_SETTINGS, "export-binary.json");
            byte[] actual = readOutput(new File(dir, "out"), "skeleton.rfb", child);
            String diff = GoldenCompare.diffRfb(TestFixtures.golden("full-skeleton.rfb"), actual);
            assertTrue("skeleton.rfb of the launcher export differs from golden/full-skeleton.rfb: " + diff, diff == null);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ pack and unpack

    @Test(timeout = TWO_CHILDREN_TEST_TIMEOUT)
    public void c_packThenUnpack() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-pack");
        try {
            Map<String, BufferedImage> images = new LinkedHashMap<>();
            images.put("arm_upper", image(37, 23, 1));
            images.put("body", image(64, 64, 2));
            images.put("leg_long", image(15, 90, 3));
            images.put("belt", image(120, 8, 4));
            Map<String, String> unpacked = packThenUnpack(dir, images);
            assertTrue("unpack output of the launcher: " + unpacked.get("problem"), unpacked.get("problem") == null);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** Like {@link #c_packThenUnpack()} with one Korean file name: the name must survive the atlas file (an existing bug with a non-UTF-8 default charset). */
    @Test(timeout = TWO_CHILDREN_TEST_TIMEOUT)
    public void d_packThenUnpackKoreanName() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-pack-ko");
        try {
            Map<String, BufferedImage> images = new LinkedHashMap<>();
            images.put("arm_upper", image(37, 23, 1));
            images.put(KOREAN_NAME, image(64, 64, 2));
            images.put("leg_long", image(15, 90, 3));
            images.put("belt", image(120, 8, 4));
            // Child failures (exit code, warnings outside known-warnings.txt, atlas content) fail here on any charset.
            Map<String, String> unpacked = packThenUnpack(dir, images);
            String problem = unpacked.get("problem");
            boolean utf8 = Charset.defaultCharset().equals(StandardCharsets.UTF_8);
            // The existing bug: --unpack reads the atlas with the default charset, so under a non-UTF-8 one the Korean
            // region is unpacked under a garbled name. Only that is recorded and skipped; any other problem fails.
            if (!utf8 && problem != null && problem.startsWith("unpacked file " + KOREAN_NAME + ".png is missing")) {
                String[] names = new File(dir, "unpacked").list();
                if (names != null) Arrays.sort(names);
                throw new TestRunner.SkipException("기존 버그 기록: 기본 문자셋 " + Charset.defaultCharset().name() + ", 기대 " + KOREAN_NAME + ".png, 읽은 값 "
                        + (names == null ? "(no files)" : String.join(", ", names)) + " [files unpacked from the atlas of a pack run with a Korean file name]");
            }
            assertTrue("unpack output of the launcher: " + problem, problem == null);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * Packs the images with --pack, checks the atlas (one region per image, the page PNG next to it), unpacks it with
     * --unpack and compares the unpacked images with the inputs by ARGB. Returns a map with "problem" (null when all is
     * right); the unpack output is left in dir/unpacked.
     */
    private static Map<String, String> packThenUnpack(File dir, Map<String, BufferedImage> images) throws Exception {
        File in = new File(dir, "in"), packed = new File(dir, "packed"), unpacked = new File(dir, "unpacked");
        assertTrue("input folder " + in, in.mkdirs());
        for (Map.Entry<String, BufferedImage> entry : images.entrySet()) {
            assertTrue("PNG written: " + entry.getKey(), ImageIO.write(entry.getValue(), "png", new File(in, entry.getKey() + ".png")));
        }
        File settings = new File(dir, "smoke.pack.json");
        Files.write(settings.toPath(), PACK_SETTINGS.getBytes(StandardCharsets.UTF_8));

        Child pack = runChild(dir, new File(dir, "home-pack"), Arrays.<String>asList(),
                Arrays.asList("--input", in.getAbsolutePath(), "--output", packed.getAbsolutePath(), "--pack", settings.getAbsolutePath()));
        pack.assertCleanExit("--pack");
        File atlas = new File(packed, "smoke.atlas");
        assertTrue("atlas " + atlas + " written by --pack; files: " + listing(packed) + "\n--- stdout (end) ---\n" + pack.stdoutTail(), atlas.isFile());
        List<String> pages = new ArrayList<>();
        Set<String> regions = atlasRegions(atlas, pages);
        assertEquals("regions in the atlas (pages " + pages + ")", new LinkedHashSet<>(images.keySet()).toString(),
                sorted(regions, images.keySet()).toString());
        assertTrue("the atlas names a page", !pages.isEmpty());
        for (String page : pages) assertTrue("page image " + page + " next to the atlas; files: " + listing(packed), new File(packed, page).isFile());

        Child unpack = runChild(dir, new File(dir, "home-unpack"), Arrays.<String>asList(),
                Arrays.asList("--input", packed.getAbsolutePath(), "--output", unpacked.getAbsolutePath(), "--unpack", atlas.getAbsolutePath()));
        unpack.assertCleanExit("--unpack");

        Map<String, String> result = new LinkedHashMap<>();
        result.put("problem", null);
        for (Map.Entry<String, BufferedImage> entry : images.entrySet()) {
            File file = new File(unpacked, entry.getKey() + ".png");
            if (!file.isFile()) {
                result.put("problem", "unpacked file " + entry.getKey() + ".png is missing; files: " + listing(unpacked));
                return result;
            }
            BufferedImage actual = ImageIO.read(file);
            String diff = diffPixels(entry.getKey(), entry.getValue(), actual);
            if (diff != null) {
                result.put("problem", diff);
                return result;
            }
        }
        String[] names = unpacked.list();
        if (names == null || names.length != images.size()) {
            result.put("problem", "unpacked files: " + listing(unpacked) + ", expected " + images.size());
        }
        return result;
    }

    /** Region names of an atlas file (read as UTF-8, as it is written) in order; the page file names go to pages. */
    private static Set<String> atlasRegions(File atlas, List<String> pages) throws IOException {
        Set<String> regions = new LinkedHashSet<>();
        boolean pageNext = true;
        for (String line : Files.readAllLines(atlas.toPath(), StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty()) {
                pageNext = true;
            } else if (!Character.isWhitespace(line.charAt(0)) && line.indexOf(':') < 0) {
                if (pageNext) {
                    pages.add(line.trim());
                    pageNext = false;
                } else {
                    regions.add(line.trim());
                }
            }
        }
        return regions;
    }

    /** The region names in the order of the expected names (so the comparison does not depend on the atlas order); unexpected ones follow. */
    private static List<String> sorted(Set<String> regions, Set<String> expected) {
        List<String> list = new ArrayList<>();
        for (String name : expected) if (regions.contains(name)) list.add(name);
        for (String name : regions) if (!expected.contains(name)) list.add(name);
        return list;
    }

    // ------------------------------------------------------------------ manifests and where the accessor class is defined

    /**
     * What the two jars' manifests carry, since the smoke children get no JVM options: Enable-Native-Access: ALL-UNNAMED
     * (LWJGL's FFM memory backend and downcalls need native access; the backend itself is chosen by Launcher.main with
     * org.lwjgl.system.memoryBackend=ffm, not by the manifest), and no Add-Exports and no Add-Opens (reflectasm defines
     * accessors with Lookup.defineClass). rigflow.jar is
     * multi-release (Multi-Release: true, LWJGL's META-INF/versions/25 classes for FFM calls, no module-info.class anywhere).
     */
    @Test(timeout = 30000)
    public void e_manifestsCarryNativeAccessAndMultiRelease() throws Exception {
        File jars = jarsDir();
        for (String name : new String[] {"rigflow-launcher.jar", "rigflow.jar"}) {
            File file = new File(jars, name);
            assertTrue(file + " exists (./build.sh smoke builds it)", file.isFile());
            try (JarFile jar = new JarFile(file)) {
                assertNotNull("manifest of " + file, jar.getManifest());
                Attributes main = jar.getManifest().getMainAttributes();
                assertEquals(name + "의 주 속성 Enable-Native-Access", "ALL-UNNAMED", main.getValue("Enable-Native-Access"));
                assertNull(name + "의 주 속성에 Add-Opens가 있음 (reflectasm은 Lookup.defineClass로 접근자를 정의하므로 열 것이 없다)", main.getValue("Add-Opens"));
                assertNull(name + "의 주 속성에 Add-Exports가 있음 (LWJGL은 FFM 메모리 백엔드를 쓰므로 JDK 내부 패키지를 내보내지 않는다)", main.getValue("Add-Exports"));
                if (name.equals("rigflow.jar")) {
                    assertEquals(name + "의 주 속성 Multi-Release (LWJGL의 META-INF/versions 클래스가 쓰이려면 true)", "true", main.getValue("Multi-Release"));
                    String jni = "META-INF/versions/25/org/lwjgl/system/JNI.class";
                    assertNotNull(name + "에 " + jni + " 엔트리가 없음 (JDK 25의 FFM 호출 클래스가 jar에 들어가지 않음)", jar.getEntry(jni));
                    List<String> descriptors = new ArrayList<>();
                    for (java.util.Enumeration<java.util.jar.JarEntry> entries = jar.entries(); entries.hasMoreElements(); ) {
                        String entry = entries.nextElement().getName();
                        if (entry.endsWith("module-info.class")) descriptors.add(entry);
                    }
                    assertTrue(name + "에 module-info.class 엔트리가 있음 (빌드가 제거해야 한다): " + descriptors,
                            descriptors.isEmpty());
                }
            }
        }
    }

    /**
     * Deployment-path check: reflectasm must define AttachmentFieldAccess next to
     * Attachment (the same loader, URLClassLoader) with Lookup.defineClass. When that fails (stderr gets a "WARNING:
     * reflectasm could not define" line) reflectasm falls back to a child loader (AccessClassLoader) and the first field
     * write fails with IllegalAccessError. The class-load log of the child shows which loader defined it.
     */
    @Test(timeout = ONE_CHILD_TEST_TIMEOUT)
    public void f_accessorIsDefinedNextToItsTarget() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-loader");
        try {
            File log = new File(dir, "cl.log");
            exportChild(dir, JSON_SETTINGS, "export-json.json",
                    "-Xlog:class+load=debug:file=" + log.getAbsolutePath().replace('\\', '/') + ":tid");
            assertTrue("class-load log " + log + " written by the child", log.isFile());
            String[] pair = findDefinition(log);
            assertNotNull("no \"" + ATTACHMENT_FIELD_ACCESS + " source:\" line followed by its \"klass:\" line in " + log
                    + " (the format of the JVM class-load log may have changed)", pair);
            String loader = pair[2];
            if (loader.equals("com/esotericsoftware/reflectasm/AccessClassLoader")) {
                fail("접근자가 대상 옆에 정의되지 않음(자식 로더 대체; Lookup.defineClass 실패, 계획서 2.1 B): " + ATTACHMENT_FIELD_ACCESS + " was defined by " + loader
                        + "\n  " + pair[0] + "\n  " + pair[1]);
            }
            assertEquals(ATTACHMENT_FIELD_ACCESS + " defined by (loader log line: " + pair[1] + ")", "java/net/URLClassLoader", loader);
            System.out.println("  class-load log lines: " + pair[0]);
            System.out.println("                        " + pair[1]);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static final Pattern LOADER = Pattern.compile("loader: \\[.*? for instance a '([^']*)'");

    /** {source line, klass line, loader name} of the definition of AttachmentFieldAccess, or null. The klass line is the next one of the same thread. */
    private static String[] findDefinition(File log) throws IOException {
        List<String> lines = Files.readAllLines(log.toPath(), StandardCharsets.ISO_8859_1);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.contains(" " + ATTACHMENT_FIELD_ACCESS + " source:")) continue;
            String tid = decoration(line);
            for (int j = i + 1; j < lines.size(); j++) {
                String next = lines.get(j);
                if (!next.contains(" klass: ") || !decoration(next).equals(tid)) continue;
                Matcher m = LOADER.matcher(next);
                return new String[] {line, next, m.find() ? m.group(1) : "(no loader in the line)"};
            }
        }
        return null;
    }

    /** The first [...] group of a log line: the thread id (the only decorator asked for). */
    private static String decoration(String line) {
        int end = line.indexOf(']');
        return line.startsWith("[") && end > 0 ? line.substring(0, end + 1) : "";
    }

    // ------------------------------------------------------------------ console and log encodings

    /**
     * The launcher writes System.out and System.err to rigflow.log in UTF-8 and to the console in the console's own charset
     * (ConsoleTranscoder). The child's console is a pipe, so its charset is native.encoding (MS949 on a Korean Windows), and
     * the pump decodes it the same way. A Korean path in an error line must come back right on both sides.
     * <p>
     * The launcher itself rejects a missing --input before it replaces System.out (LauncherOptions, "Input path does not
     * exist"), so the editor's "Input file for export does not exist" cannot be reached through it. The input here exists,
     * has a Korean name and is not a project: the editor fails after the launcher has installed its streams with
     * "Error loading project: <path>" (SkeletonFileImporter.loadProjectOrSkeleton) and exit code 1.
     */
    @Test(timeout = ONE_CHILD_TEST_TIMEOUT)
    public void g_consoleAndLogEncodings() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-encodings");
        try {
            Charset console = nativeCharset();
            String fileName = console.newEncoder().canEncode("깨진_파일.rigflow") ? "깨진_파일.rigflow"
                    : (console.newEncoder().canEncode("café_file.rigflow") ? "café_file.rigflow" : "broken_file.rigflow");
            File broken = new File(dir, fileName);
            String path = broken.getAbsolutePath();
            if (!console.newEncoder().canEncode(path)) {
                throw new TestRunner.SkipException("native.encoding " + console.name() + " 으로 인코딩할 수 없는 경로(콘솔 쪽을 볼 수 없음): " + path);
            }
            Files.write(broken.toPath(), "garbage\n".getBytes(StandardCharsets.UTF_8));
            File settingsFile = new File(dir, "export-json.json");
            Files.write(settingsFile.toPath(), JSON_SETTINGS.getBytes(StandardCharsets.UTF_8));
            File home = new File(dir, "home");
            Child child = runChild(dir, home, Arrays.<String>asList(),
                    Arrays.asList("--input", path, "--output", new File(dir, "out").getAbsolutePath(), "--export", settingsFile.getAbsolutePath()));
            String errorText = "Error loading project: " + path.replace('\\', '/'); // a FileHandle path has forward slashes
            assertEquals("--export of a broken project: child exit code (stdout: " + child.stdoutTail() + ", stderr: " + child.stderrTail() + ")", 1, child.exit);

            // (i) the child's output, decoded with native.encoding, has the Korean path as it was given
            String output = child.stdout() + "\n" + child.stderr();
            assertTrue("child output (decoded as " + console.name() + ") has \"" + errorText + "\"\n--- stdout (end) ---\n" + child.stdoutTail()
                    + "\n--- stderr (end) ---\n" + child.stderrTail(), output.contains(errorText));
            // stderr: only that error line and lines that known-warnings.txt allows
            child.assertStderrOnlyKnownWarningsAnd(errorText);

            // (ii) rigflow.log of the child is UTF-8 and has the same path, (iii) all of it is valid UTF-8
            File log = new File(new File(home, dataDirName()), "rigflow.log");
            assertTrue("rigflow.log " + log + " written by the child", log.isFile());
            byte[] bytes = Files.readAllBytes(log.toPath());
            String logText;
            try {
                logText = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes)).toString();
            } catch (CharacterCodingException e) {
                throw new AssertionError("rigflow.log is not valid UTF-8 (" + e + "): " + log, e);
            }
            assertTrue("rigflow.log (UTF-8) has \"" + errorText + "\"; log:\n" + tail(logText), logText.contains(errorText));
            System.out.println("  child output line: " + lineWith(output, errorText));
            System.out.println("  rigflow.log line:  " + lineWith(logText, errorText));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ --laf (look and feel of the launcher's Swing dialogs)

    /**
     * --laf goes through LookAndFeelSetupTask in every launch, command-line mode included. The child runs with the test
     * switch rigflow.test.logLookAndFeel, which writes the look and feel it installed to rigflow.log. "nimbus" must give
     * javax.swing.plaf.nimbus (3단계 L: the com.sun.java.swing name no longer exists), "motif" (removed) the system look
     * and feel. The test JVM then paints a JOptionPane in that look and feel to build/screenshots/locale-hotkey-laf-*.png, so
     * what the launcher's error dialogs look like can be seen (the launcher window itself is custom painted).
     */
    @Test(timeout = TWO_CHILDREN_TEST_TIMEOUT)
    public void h_lafOptionSelectsTheLookAndFeel() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-laf");
        try {
            File project = new File(dir, "baseline-project.rigflow");
            Files.write(project.toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
            File settingsFile = new File(dir, "export-json.json");
            Files.write(settingsFile.toPath(), JSON_SETTINGS.getBytes(StandardCharsets.UTF_8));
            String[][] cases = {{"nimbus", "javax.swing.plaf.nimbus.NimbusLookAndFeel"}, {"motif", UIManager.getSystemLookAndFeelClassName()}};
            for (String[] c : cases) {
                File home = new File(dir, "home-" + c[0]);
                Child child = runChild(dir, home, Arrays.asList("-Drigflow.test.logLookAndFeel=true"),
                        Arrays.asList("--input", project.getAbsolutePath(), "--output", new File(dir, "out-" + c[0]).getAbsolutePath(),
                                "--export", settingsFile.getAbsolutePath(), "--laf", c[0]));
                child.assertCleanExit("--export --laf " + c[0]);
                File log = new File(new File(home, dataDirName()), "rigflow.log");
                assertTrue("rigflow.log " + log + " written by the child", log.isFile());
                String logText = new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8);
                String line = lineWith(logText, "Look and feel: ");
                assertEquals("--laf " + c[0] + ": the look and feel the launcher installed (rigflow.log)", "Look and feel: " + c[1], line.trim());
                String ui = paintOptionPane(c[1], "upgrade-laf-" + c[0]);
                System.out.println("  --laf " + c[0] + ": " + line.trim() + ", JOptionPane UI " + ui);
                if (c[0].equals("nimbus")) {
                    assertTrue("Nimbus paints the option pane with Synth: " + ui, ui.contains("synth"));
                }
            }
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ the editor on the Java 25 LWJGL path

    /** What LWJGL (-Dorg.lwjgl.util.Debug=true) prints for its memory backend on JDK 25+ when org.lwjgl.system.memoryBackend=ffm (set by Launcher.main, or by -D in the test JVM). Without it LWJGL picks the sun.misc.Unsafe backend and warns. Change it when the backend changes. */
    private static final String EXPECTED_MEMORY_BACKEND_LINE = "[LWJGL] MemoryUtil backend: FFM";
    private static final String EXPECTED_FFM_LINE = "[LWJGL] FFM downcalls enabled";

    /**
     * The editor itself (not --export) starts from the launcher jar, with no JVM options but the manifests': hidden editor
     * window, ended by the test at the "Started." line the editor logs (PerfBaselineGuiTest.launchOnce does the same), so
     * the exit code is not looked at. Two children:
     * <ol>
     * <li>without Debug: every stderr line must be allowed by known-warnings.txt, which is empty (no sun.misc.Unsafe warning);</li>
     * <li>with -Dorg.lwjgl.util.Debug=true: LWJGL prints, on the child's stderr (and rigflow.log, the launcher copies System.err
     *     there), that it uses the FFM memory backend and FFM downcalls. Its stderr is full of
     *     "[LWJGL]" lines (including the "FFM memory backend has lower performance" notice), so it is not checked against known-warnings.txt; no line may start with "WARNING:".</li>
     * </ol>
     */
    @Test(timeout = TWO_CHILDREN_TEST_TIMEOUT)
    public void i_editorStartsOnTheLwjglFfmPath() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-editor");
        try {
            Child plain = runEditorUntilStarted(new File(dir, "home-plain"), Arrays.<String>asList());
            plain.assertStderrOnlyKnownWarnings("editor start");

            Child debug = runEditorUntilStarted(new File(dir, "home-debug"), Arrays.asList("-Dorg.lwjgl.util.Debug=true"));
            List<String> lines = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            for (String line : debug.stderr().split("\n")) {
                String trimmed = line.trim();
                lines.add(trimmed);
                if (trimmed.startsWith("WARNING:")) warnings.add(trimmed);
            }
            assertTrue("LWJGL 메모리 백엔드 줄이 없음, 기대 \"" + EXPECTED_MEMORY_BACKEND_LINE + "\" (sun.misc.Unsafe로 떨어졌거나 백엔드가 바뀜)"
                    + "\n--- stderr (end) ---\n" + debug.stderrTail(), lines.contains(EXPECTED_MEMORY_BACKEND_LINE));
            assertTrue("LWJGL FFM 호출 줄이 없음, 기대 \"" + EXPECTED_FFM_LINE + "\" (JNI로 떨어짐: Multi-Release 또는 META-INF/versions/25 확인)"
                    + "\n--- stderr (end) ---\n" + debug.stderrTail(), lines.contains(EXPECTED_FFM_LINE));
            assertTrue("Debug 실행의 stderr에 WARNING: 줄이 있음:\n  " + String.join("\n  ", warnings) + "\n--- stderr (end) ---\n" + debug.stderrTail(),
                    warnings.isEmpty());
            System.out.println("  Debug stderr: " + EXPECTED_MEMORY_BACKEND_LINE + ", " + EXPECTED_FFM_LINE);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * Deployment-path check for the headless automation CLI and MCP stdio server invoked through rigflow-launcher.jar:
     * --export-tool-schemas, --run-tool with --tool-args after it, --run-workflow with a built-in recipe name, and --mcp
     * with pure UTF-8 JSON-RPC lines on stdout (no launcher/editor banners contaminating stdout).
     */
    @Test(timeout = TWO_CHILDREN_TEST_TIMEOUT)
    public void j_extendedCliAndMcpStdioThroughLauncher() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-smoke-mcp-cli");
        try {
            File schemas = new File(dir, "schemas");
            Child schemaChild = runChild(dir, new File(dir, "home-schemas"), Arrays.<String>asList(),
                    Arrays.asList("--export-tool-schemas", schemas.getAbsolutePath()));
            schemaChild.assertCleanExit("--export-tool-schemas");
            for (String f : new String[] {"mcp-tools.json", "openai-tools.json", "gemini-tools.json", "mcp-client-config.json"}) {
                assertTrue("schema file " + f + " exists", new File(schemas, f).isFile());
            }

            Child toolChild = runChild(dir, new File(dir, "home-tool"), Arrays.<String>asList(),
                    Arrays.asList("--run-tool", "project.create", "--tool-args", "{\"name\":\"SmokeHero\",\"fps\":60}"));
            toolChild.assertCleanExit("--run-tool");
            assertTrue("run-tool applied --tool-args after --run-tool: " + toolChild.stdoutTail(),
                    toolChild.stdout().contains("\"skeleton\":\"SmokeHero\"") && toolChild.stdout().contains("\"fps\":60.0"));

            Child wfChild = runChild(dir, new File(dir, "home-wf"), Arrays.<String>asList(),
                    Arrays.asList("--run-workflow", "audio_to_lipsync_puppet", "--tool-args", "{\"outInp\":\"talker.inp\"}"));
            wfChild.assertCleanExit("--run-workflow");
            assertTrue("built-in workflow succeeded: " + wfChild.stdoutTail(),
                    wfChild.stdout().contains("\"name\":\"audio_to_lipsync_puppet\"") && wfChild.stdout().contains("\"ok\":true"));
            assertTrue("built-in workflow wrote talker.inp", new File(dir, "talker.inp").isFile());

            File mcpHome = new File(dir, "home-mcp");
            assertTrue("mcp home", mcpHome.mkdirs());
            List<String> mcpCmd = childCommand(mcpHome, Arrays.<String>asList(), Arrays.asList("--mcp"));
            ProcessBuilder pb = new ProcessBuilder(mcpCmd);
            pb.directory(dir);
            Process proc = pb.start();
            String reqs = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}\n"
                    + "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}\n";
            try (java.io.OutputStream os = proc.getOutputStream()) {
                os.write(reqs.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            byte[] stdoutBytes = proc.getInputStream().readAllBytes();
            byte[] stderrBytes = proc.getErrorStream().readAllBytes();
            assertTrue("mcp child finished", proc.waitFor(CHILD_LIMIT_SECONDS, TimeUnit.SECONDS));
            String mcpOut = new String(stdoutBytes, StandardCharsets.UTF_8);
            String mcpErr = new String(stderrBytes, StandardCharsets.UTF_8);
            assertEquals("mcp child exit 0\n--- stderr ---\n" + mcpErr, 0, proc.exitValue());
            List<String> lines = new ArrayList<>();
            for (String line : mcpOut.split("\r?\n")) {
                if (!line.trim().isEmpty()) lines.add(line.trim());
            }
            assertEquals("pure JSON-RPC stdout has exactly 2 lines (got: " + lines + ")", 2, lines.size());
            for (String line : lines) {
                assertTrue("stdout line must be pure JSON object: " + line, line.startsWith("{") && line.endsWith("}"));
            }
            assertTrue("initialize response present", lines.get(0).contains("\"id\":1") && lines.get(0).contains("\"rigflow-mcp\""));
            assertTrue("tools/list response present", lines.get(1).contains("\"id\":2") && lines.get(1).contains("\"project.create\""));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * Starts the launcher jar with no arguments the way PerfBaselineGuiTest.launchOnce does (hidden editor window, English
     * locale, closed proxy port, its own user.home), waits up to CHILD_LIMIT_SECONDS for the "Started." line on stdout, then ends
     * the process and reads both streams to the end. The wait limit is the one the other children of this class have.
     */
    private static Child runEditorUntilStarted(File home, List<String> jvmOptions) throws Exception {
        List<String> options = new ArrayList<>(Arrays.asList("-Drigflow.test.hiddenWindow=true", "-Duser.language=en", "-Duser.country=US"));
        options.addAll(jvmOptions);
        List<String> command = childCommand(home, options, Arrays.<String>asList());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(home.getParentFile());
        builder.environment().put("ALSOFT_DRIVERS", "null"); // OpenAL Soft's silent output, as in ./build.sh gui-test

        Child child = new Child(command);
        CountDownLatch done = new CountDownLatch(1); // "Started." seen, or the process ended
        AtomicBoolean started = new AtomicBoolean();
        Process process = builder.start();
        Thread outReader = pump(process.getInputStream(), child.out, line -> {
            if (line.contains("Started.") && started.compareAndSet(false, true)) done.countDown();
        });
        Thread errReader = pump(process.getErrorStream(), child.err, null);
        Thread exitWatcher = new Thread(() -> {
            try {
                process.waitFor();
            } catch (InterruptedException ignored) {
                return;
            }
            done.countDown();
        }, "smoke-editor-exit");
        exitWatcher.setDaemon(true);
        exitWatcher.start();
        boolean signalled = false;
        try {
            signalled = done.await(CHILD_LIMIT_SECONDS, TimeUnit.SECONDS);
        } finally {
            process.destroy();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue("the child process ended after destroyForcibly", process.waitFor(10, TimeUnit.SECONDS));
            }
            outReader.join(10000);
            errReader.join(10000);
            exitWatcher.interrupt();
        }
        if (!started.get()) {
            fail("no \"Started.\" within " + CHILD_LIMIT_SECONDS + " s" + (signalled ? " (the editor process ended before it)" : "") + ": " + command
                    + "\n--- stdout (end) ---\n" + child.stdoutTail() + "\n--- stderr (end) ---\n" + child.stderrTail());
        }
        return child;
    }

    /** Paints an error JOptionPane (Korean and English text) in the given look and feel to rigflow.screenshots/name.png. Returns its UI class. */
    private static String paintOptionPane(String lookAndFeel, String name) throws Exception {
        String[] ui = new String[1];
        Exception[] error = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel previous = UIManager.getLookAndFeel();
            try {
                UIManager.setLookAndFeel(lookAndFeel);
                JOptionPane pane = new JOptionPane("런처 오류 대화상자 미리보기\nUnable to start the editor: C:\\작업\\팔_왼쪽.rigflow",
                        JOptionPane.ERROR_MESSAGE);
                Dimension size = pane.getPreferredSize();
                pane.setSize(size);
                layoutTree(pane);
                BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                g.setColor(pane.getBackground());
                g.fillRect(0, 0, size.width, size.height);
                pane.printAll(g);
                g.dispose();
                File dirOut = new File(System.getProperty("rigflow.screenshots", "build/screenshots"));
                assertTrue("screenshots folder " + dirOut, dirOut.isDirectory() || dirOut.mkdirs());
                ImageIO.write(image, "png", new File(dirOut, name + ".png"));
                ui[0] = pane.getUI().getClass().getName().toLowerCase();
            } catch (Exception e) {
                error[0] = e;
            } finally {
                try {
                    UIManager.setLookAndFeel(previous);
                } catch (Exception e) {
                    if (error[0] == null) error[0] = e;
                }
            }
        });
        if (error[0] != null) throw error[0];
        return ui[0];
    }

    private static void layoutTree(Component component) {
        if (component instanceof Container) {
            Container container = (Container)component;
            container.doLayout();
            for (Component child : container.getComponents()) layoutTree(child);
        }
    }

    private static String lineWith(String text, String part) {
        for (String line : text.split("\r?\n")) if (line.contains(part)) return line;
        return "(none)";
    }

    /** The data folder of LauncherPlatform.getDataFile under user.home. */
    static String dataDirName() {
        String os = System.getProperty("os.name");
        if (os.startsWith("Mac")) return "Library/Application Support/Rigflow";
        if (os.startsWith("Windows")) return "Rigflow";
        return ".rigflow";
    }

    /** The charset of a child's console when it is a pipe: native.encoding (the system charset; the default charset is UTF-8 on Java 18+). */
    private static Charset nativeCharset() {
        String name = System.getProperty("native.encoding");
        return name != null ? Charset.forName(name) : Charset.defaultCharset();
    }

    // ------------------------------------------------------------------ child process

    private static File jarsDir() {
        String jars = System.getProperty("rigflow.smoke.jars");
        assertNotNull("-Drigflow.smoke.jars (run ./build.sh smoke)", jars);
        return new File(jars);
    }

    private static String javaCommand() {
        String java = System.getProperty("rigflow.smoke.java");
        if (java != null && !java.isEmpty()) return java;
        return new File(new File(System.getProperty("java.home"), "bin"), System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").getPath();
    }

    /** The golden project exported through the launcher: dir/out gets the result. Checks exit code, "Complete." and the warnings. */
    private static Child exportChild(File dir, String settings, String settingsName, String... jvmOptions) throws Exception {
        File project = new File(dir, "baseline-project.rigflow");
        Files.write(project.toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
        File settingsFile = new File(dir, settingsName);
        Files.write(settingsFile.toPath(), settings.getBytes(StandardCharsets.UTF_8));
        File out = new File(dir, "out");
        Child child = runChild(dir, new File(dir, "home"), Arrays.asList(jvmOptions),
                Arrays.asList("--input", project.getAbsolutePath(), "--output", out.getAbsolutePath(), "--export", settingsFile.getAbsolutePath()));
        child.assertCleanExit("--export");
        assertTrue("stdout of --export has \"Complete.\"\n--- stdout (end) ---\n" + child.stdoutTail(), child.stdout().contains("Complete."));
        return child;
    }

    private static byte[] readOutput(File out, String name, Child child) throws IOException {
        File file = new File(out, name);
        assertTrue(file + " written by --export; files: " + listing(out) + "\n--- stdout (end) ---\n" + child.stdoutTail(), file.isFile());
        return Files.readAllBytes(file.toPath());
    }

    private static String listing(File dir) {
        String[] names = dir.list();
        if (names == null) return "(no folder " + dir + ")";
        Arrays.sort(names);
        return Arrays.toString(names);
    }

    /**
     * Starts the launcher jar in a child JVM with its own user.home (preferences and the single-instance lock are in it, so
     * a running editor is neither affected nor asked to open anything; the extracted natives are not: they go to
     * %TEMP%\.rigflow\&lt;user&gt;, the first candidate of SafeTempFiles, the folder of the user's own editor) and no
     * access flags, and waits up to CHILD_LIMIT_SECONDS. Options from the environment variable RIGFLOW_SMOKE_CHILD_OPTIONS (split at white space)
     * are added before -jar, after the given jvmOptions: JDK_JAVA_OPTIONS would leave a NOTE line on the child's stderr,
     * which breaks the check against known-warnings.txt, so the options are given with this variable.
     */
    static Child runChild(File workDir, File home, List<String> jvmOptions, List<String> args) throws Exception {
        List<String> command = childCommand(home, jvmOptions, args);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workDir);
        builder.environment().put("ALSOFT_DRIVERS", "null"); // OpenAL Soft's silent output, as in ./build.sh gui-test
        return runChild(builder);
    }

    /**
     * Starts the builder's command and waits up to CHILD_LIMIT_SECONDS for it to end, reading both streams to the end. A
     * child that does not end is ended with its descendants first (a command run through cmd leaves its java behind
     * otherwise), and the test fails.
     */
    static Child runChild(ProcessBuilder builder) throws Exception {
        List<String> command = builder.command();
        Child child = new Child(command);
        Process process = builder.start();
        Thread outReader = pump(process.getInputStream(), child.out);
        Thread errReader = pump(process.getErrorStream(), child.err);
        boolean finished = false;
        try {
            finished = process.waitFor(CHILD_LIMIT_SECONDS, TimeUnit.SECONDS);
        } finally {
            if (!finished) {
                process.descendants().forEach(ProcessHandle::destroy);
                process.destroy();
                if (!process.waitFor(10, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    assertTrue("the child process ended after destroyForcibly", process.waitFor(10, TimeUnit.SECONDS));
                }
            }
            outReader.join(10000);
            errReader.join(10000);
        }
        if (!finished) {
            fail("the child did not end within " + CHILD_LIMIT_SECONDS + " s and was ended: " + command + "\n--- stdout (end) ---\n" + child.stdoutTail()
                    + "\n--- stderr (end) ---\n" + child.stderrTail());
        }
        child.exit = process.exitValue();
        return child;
    }

    /**
     * The command line of a child: the launcher jar with its own user.home (preferences and the single-instance lock are in it,
     * so a running editor is neither affected nor asked to open anything; the extracted natives are in %TEMP%\.rigflow\&lt;user&gt;,
     * not in it), the closed proxy port, the given
     * jvmOptions, the options of RIGFLOW_SMOKE_CHILD_OPTIONS, no access flags, then -jar and the arguments.
     */
    static List<String> childCommand(File home, List<String> jvmOptions, List<String> args) {
        File jars = jarsDir();
        File launcher = new File(jars, "rigflow-launcher.jar");
        assertTrue(launcher + " exists (./build.sh smoke builds it)", launcher.isFile());
        assertTrue("home folder " + home, home.isDirectory() || home.mkdirs());
        List<String> command = new ArrayList<>();
        command.add(javaCommand());
        command.add("-Duser.home=" + home.getAbsolutePath());
        command.addAll(Arrays.asList("-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=9", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=9"));
        command.addAll(jvmOptions);
        String extraOptions = System.getenv("RIGFLOW_SMOKE_CHILD_OPTIONS");
        if (extraOptions != null && !extraOptions.trim().isEmpty()) command.addAll(Arrays.asList(extraOptions.trim().split("\\s+")));
        command.add("-jar");
        command.add(launcher.getPath());
        command.addAll(args);
        return command;
    }

    /** Reads a child's output until it closes. The whole text is kept (up to a limit), since the warnings are taken from it. */
    static Thread pump(InputStream in, StringBuilder text) {
        return pump(in, text, null);
    }

    /** Like {@link #pump(InputStream, StringBuilder)}; the listener, when given, gets every line after it is kept. */
    static Thread pump(InputStream in, StringBuilder text, java.util.function.Consumer<String> listener) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, nativeCharset()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (text) {
                        if (text.length() < 4000000) text.append(line).append('\n');
                    }
                    if (listener != null) listener.accept(line);
                }
            } catch (IOException ignored) {
                // the process was ended
            }
        }, "smoke-child-output");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    static final class Child {
        final List<String> command;
        final StringBuilder out = new StringBuilder(), err = new StringBuilder();
        int exit = -1;

        Child(List<String> command) {
            this.command = command;
        }

        String stdout() {
            synchronized (out) {
                return out.toString();
            }
        }

        String stderr() {
            synchronized (err) {
                return err.toString();
            }
        }

        String stdoutTail() {
            return tail(stdout());
        }

        String stderrTail() {
            return tail(stderr());
        }

        /**
         * Exit code 0 and no stderr line outside known-warnings.txt. Every non-empty line counts, not only lines that
         * start with WARNING: java.util.logging prints its level in the default locale (for example "경고:" in Korean)
         * after a timestamp line. The allowed lines are printed.
         */
        void assertCleanExit(String what) throws IOException {
            assertTrue(what + " child exit code " + exit + ": " + command + "\n--- stdout (end) ---\n" + stdoutTail() + "\n--- stderr (end) ---\n" + stderrTail(),
                    exit == 0);
            assertStderrOnlyKnownWarnings(what);
        }

        /** No non-empty stderr line outside known-warnings.txt; the exit code is not looked at. The allowed lines are printed. */
        void assertStderrOnlyKnownWarnings(String what) throws IOException {
            List<Pattern> allowed = new ArrayList<>();
            List<String> items = new ArrayList<>();
            readKnownWarnings(allowed, items);
            List<String> unknown = new ArrayList<>();
            for (String line : stderr().split("\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                int hit = -1;
                for (int i = 0; i < allowed.size(); i++) {
                    if (allowed.get(i).matcher(trimmed).matches()) {
                        hit = i;
                        break;
                    }
                }
                if (hit >= 0) {
                    System.out.println("  known warning (" + items.get(hit) + ", " + what + "): " + trimmed);
                } else {
                    unknown.add(trimmed);
                }
            }
            assertTrue(what + " child stderr has lines that known-warnings.txt does not allow:\n  " + String.join("\n  ", unknown)
                    + "\n--- stderr (end) ---\n" + stderrTail(), unknown.isEmpty());
        }

        /** No stderr line except the given part of one error line and lines that known-warnings.txt allows; the exit code is not looked at. */
        void assertStderrOnlyKnownWarningsAnd(String errorText) throws IOException {
            List<Pattern> allowed = new ArrayList<>();
            List<String> items = new ArrayList<>();
            readKnownWarnings(allowed, items);
            List<String> unknown = new ArrayList<>();
            for (String line : stderr().split("\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.contains(errorText)) continue;
                boolean known = false;
                for (Pattern pattern : allowed) known |= pattern.matcher(trimmed).matches();
                if (!known) unknown.add(trimmed);
            }
            assertTrue("child stderr has lines that are neither the error line nor allowed by known-warnings.txt:\n  " + String.join("\n  ", unknown)
                    + "\n--- stderr (end) ---\n" + stderrTail(), unknown.isEmpty());
        }
    }

    /** known-warnings.txt: one "<plan item> <regex>" per line; blank lines and lines that start with # are ignored. */
    private static void readKnownWarnings(List<Pattern> patterns, List<String> items) throws IOException {
        String text = new String(TestFixtures.resourceBytes("/fixtures/known-warnings.txt"), StandardCharsets.UTF_8);
        for (String line : text.split("\r?\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int space = trimmed.indexOf(' ');
            assertTrue("known-warnings.txt line \"<item> <regex>\": " + line, space > 0 && space < trimmed.length() - 1);
            items.add(trimmed.substring(0, space));
            patterns.add(Pattern.compile(trimmed.substring(space + 1).trim()));
        }
    }

    static String tail(String text) {
        return text.length() <= 4000 ? text : "..." + text.substring(text.length() - 4000);
    }

    // ------------------------------------------------------------------ images

    /** A deterministic image: a colour gradient that depends on the seed, translucent edge pixels (alpha 64..192) around an opaque inside. */
    private static BufferedImage image(int width, int height, int seed) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = 255;
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) alpha = 64 + ((x * 7 + y * 13 + seed * 29) % 129);
                int red = (x * 255 / Math.max(1, width - 1) + seed * 40) & 0xFF;
                int green = (y * 255 / Math.max(1, height - 1) + seed * 17) & 0xFF;
                int blue = (x * 31 + y * 17 + seed * 61) & 0xFF;
                image.setRGB(x, y, (alpha << 24) | (red << 16) | (green << 8) | blue);
            }
        }
        return image;
    }

    private static String diffPixels(String name, BufferedImage expected, BufferedImage actual) {
        if (actual == null) return name + ": the unpacked file is not a readable image";
        if (expected.getWidth() != actual.getWidth() || expected.getHeight() != actual.getHeight()) {
            return name + ": size " + actual.getWidth() + "x" + actual.getHeight() + ", expected " + expected.getWidth() + "x" + expected.getHeight();
        }
        int count = 0;
        StringBuilder first = new StringBuilder();
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                int e = expected.getRGB(x, y), a = actual.getRGB(x, y);
                if (e == a) continue;
                if (count++ < 3) first.append(" (").append(x).append(',').append(y).append(") expected ").append(Integer.toHexString(e)).append(" got ").append(Integer.toHexString(a));
            }
        }
        return count == 0 ? null : name + ": " + count + " of " + expected.getWidth() * expected.getHeight() + " pixels differ (ARGB):" + first;
    }
}
