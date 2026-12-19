package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The JSON of the export settings classes (every concrete subclass of ExportSettings) does not depend on how the fields of
 * ExportSettings are declared. libGDX Json reads and writes {@code ExportSettings.name} by reflection, also in export
 * settings files (SaveExportSettingsDialog, LoadExportSettingsDialog), on the command line (EditorCommandLine) and in the
 * export map of prefs.json (Prefs). Where the JDK denies writes to final fields (--illegal-final-field-mutation=deny) a
 * final {@code name} cannot be read back.
 * <ul>
 * <li>{@link #jsonOfEverySettingsClassMatchesTheGolden}: the format, as a golden (resources/fixtures/golden/export-settings-json.txt).</li>
 * <li>{@link #nameIsReadBackForEverySettingsClass}: a changed {@code name} is read back by both Json instances that read export settings.</li>
 * <li>{@link #nameIsReadBackInThePrefsExportMap}: the same for an export settings object inside Prefs.export.</li>
 * </ul>
 * Recording the golden: {@code RIGFLOW_CAPTURE_GOLDENS=<folder> TEST_FILTER=ExportSettingsJsonTest ./build.sh test}, then copy
 * the file to src/app/src/test/resources/fixtures/golden/ (see ProjectRoundTripTest). With that variable set the golden
 * test writes the file instead of comparing and is counted as SKIP, not as a pass.
 */
public class ExportSettingsJsonTest {
    private static final String GOLDEN = "export-settings-json.txt";

    /** Every concrete (non-abstract) subclass of ExportSettings (verified by classesListCoversEveryConcreteExportSettingsSubclass). */
    private static final Class<?>[] CLASSES = {
            ExportApng.class, ExportAvi.class, ExportBinary.class, ExportGif.class, ExportJpeg.class,
            ExportJson.class, ExportMov.class, ExportPng.class, ExportPsd.class};

    @Test
    public void classesListCoversEveryConcreteExportSettingsSubclass() throws Exception {
        Set<String> expected = new TreeSet<>();
        for (Class<?> c : CLASSES) expected.add(c.getName());

        Set<String> discovered = new TreeSet<>();
        URI location = ExportSettings.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        Path root = Paths.get(location);
        String packagePath = "com/ownProject/rigflow/editor/export/";
        ClassLoader loader = ExportSettings.class.getClassLoader();
        if (Files.isDirectory(root)) {
            Path exportDir = root.resolve(packagePath);
            try (Stream<Path> walk = Files.walk(exportDir)) {
                walk.filter(p -> p.toString().endsWith(".class") && !p.getFileName().toString().contains("$"))
                        .forEach(p -> {
                            String rel = root.relativize(p).toString().replace('\\', '/');
                            String className = rel.substring(0, rel.length() - ".class".length()).replace('/', '.');
                            try {
                                Class<?> cls = Class.forName(className, false, loader);
                                if (ExportSettings.class.isAssignableFrom(cls) && !Modifier.isAbstract(cls.getModifiers())) {
                                    discovered.add(cls.getName());
                                }
                            } catch (ClassNotFoundException e) {
                                throw new AssertionError(e);
                            }
                        });
            }
        } else {
            try (JarFile jar = new JarFile(new File(location))) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(packagePath) && name.endsWith(".class") && !name.contains("$")) {
                        String className = name.substring(0, name.length() - ".class".length()).replace('/', '.');
                        Class<?> cls = Class.forName(className, false, loader);
                        if (ExportSettings.class.isAssignableFrom(cls) && !Modifier.isAbstract(cls.getModifiers())) {
                            discovered.add(cls.getName());
                        }
                    }
                }
            }
        }
        assertEquals("concrete ExportSettings subclasses match CLASSES", expected, discovered);
    }

    private static ExportSettings create(Class<?> type) throws Exception {
        return (ExportSettings)type.getConstructor().newInstance();
    }

    private static String toJson(Class<?> type) throws Exception {
        return EditorGlobals.createPrefsJson().toJson(create(type), Object.class);
    }

    /** A Prefs with an ExportJson and an ExportPng in the export map under the keys Prefs.loadPrefs uses (name.toLowerCase()). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String prefsJson() {
        Prefs prefs = new Prefs();
        ObjectMap export = prefs.export;
        ExportSettings json = new ExportJson();
        ExportSettings png = new ExportPng();
        export.put(json.name.toLowerCase(), json);
        export.put(png.name.toLowerCase(), png);
        return Prefs.json.toJson(prefs);
    }

    private static String goldenText() throws Exception {
        StringBuilder text = new StringBuilder();
        for (Class<?> type : CLASSES) text.append(type.getSimpleName()).append('\t').append(toJson(type)).append('\n');
        text.append("Prefs\t").append(prefsJson()).append('\n');
        return text.toString();
    }

    @Test(timeout = 120000)
    public void jsonOfEverySettingsClassMatchesTheGolden() throws Exception {
        String first = goldenText();
        String second = goldenText();
        assertEquals("같은 실행에서 두 번 만든 JSON이 같아야 함", first, second);
        byte[] actual = first.getBytes(StandardCharsets.UTF_8);
        if (TestFixtures.captureDir() != null) {
            TestFixtures.captureGolden(GOLDEN, actual);
            throw new TestRunner.SkipException("captured " + GOLDEN + ", not compared"); // a recording run compares nothing, so it must not count as a pass
        }
        byte[] expected = TestFixtures.golden(GOLDEN);
        if (!java.util.Arrays.equals(expected, actual)) {
            String[] expectedLines = new String(expected, StandardCharsets.UTF_8).split("\n", -1);
            String[] actualLines = first.split("\n", -1);
            for (int i = 0; i < Math.max(expectedLines.length, actualLines.length); i++) {
                String e = i < expectedLines.length ? expectedLines[i] : "(줄 없음)";
                String a = i < actualLines.length ? actualLines[i] : "(줄 없음)";
                if (!e.equals(a)) fail(GOLDEN + "와 다름: " + (i + 1) + "번째 줄\n  골든: " + e + "\n  실제: " + a);
            }
            fail(GOLDEN + "와 바이트가 다르지만 줄 단위 차이를 찾지 못함 (길이 골든 " + expected.length + ", 실제 " + actual.length + ")");
        }
    }

    /**
     * Replaces the value of the name field of the settings object in the JSON (minimal output, so the key and the value may
     * be unquoted) and checks that the new value is in the result exactly once.
     */
    private static String replaceName(String what, String json, String oldName, String newName) {
        Pattern pattern = Pattern.compile("((?<=[{,])\"?name\"?:\"?)" + Pattern.quote(oldName) + "(\"?(?=[,}]))");
        Matcher matcher = pattern.matcher(json);
        int matches = 0;
        while (matcher.find()) matches++;
        assertEquals(what + ": name:" + oldName + " 이 JSON에 나오는 횟수 (" + json + ")", 1, matches);
        String replaced = pattern.matcher(json).replaceFirst("$1" + newName + "$2");
        int count = 0;
        for (int at = replaced.indexOf(newName); at != -1; at = replaced.indexOf(newName, at + 1)) count++;
        assertEquals(what + ": 바꾼 JSON에 " + newName + " 이 들어간 횟수 (" + replaced + ")", 1, count);
        return replaced;
    }

    @Test(timeout = 120000)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void nameIsReadBackForEverySettingsClass() throws Exception {
        List<String> readers = new ArrayList<>();
        readers.add("Prefs.json");
        readers.add("EditorGlobals.createPrefsJson()");
        for (Class<?> type : CLASSES) {
            String simple = type.getSimpleName();
            String original = create(type).name;
            String renamed = "Renamed_" + simple;
            String text = replaceName(simple, toJson(type), original, renamed);
            for (String reader : readers) {
                Json json = reader.equals("Prefs.json") ? Prefs.json : EditorGlobals.createPrefsJson();
                Object read = json.fromJson((Class)null, text);
                String what = simple + " (" + reader + ")";
                assertNotNull(what + ": 읽은 객체", read);
                assertSame(what + ": 읽은 객체의 클래스", type, read.getClass());
                assertEquals(what + ": 읽은 name", renamed, ((ExportSettings)read).name);
            }
        }
    }

    @Test(timeout = 120000)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void nameIsReadBackInThePrefsExportMap() throws Exception {
        // Prefs.json writes with prototypes, so name (equal to the default the constructor sets) is not in the output:
        // add it to the "json" entry of the export map, right after its class tag.
        String written = prefsJson();
        String tag = "json:{class:export-json";
        assertEquals("prefs JSON에서 \"" + tag + "\"가 나오는 횟수 (" + written + ")", 1, written.split(Pattern.quote(tag), -1).length - 1);
        assertFalse("prefs JSON의 json 항목에 name이 이미 있음 (" + written + ")", written.contains(tag + ",name:"));
        String text = written.replace(tag, tag + ",name:Renamed_prefs");
        assertEquals("바꾼 prefs JSON에 Renamed_prefs가 들어간 횟수 (" + text + ")", 1, text.split("Renamed_prefs", -1).length - 1);
        Prefs read = Prefs.json.fromJson(Prefs.class, text);
        assertNotNull("읽은 Prefs", read);
        assertNotNull("읽은 Prefs.export", read.export);
        Object json = read.export.get("json");
        assertNotNull("export 맵의 \"json\" 항목", json);
        assertSame("export 맵의 \"json\" 항목 클래스", ExportJson.class, json.getClass());
        assertEquals("export 맵의 \"json\" 항목의 name", "Renamed_prefs", ((ExportSettings)json).name);
        Object png = read.export.get("png");
        assertNotNull("export 맵의 \"png\" 항목", png);
        assertEquals("export 맵의 \"png\" 항목의 name (바꾸지 않음)", new ExportPng().name, ((ExportSettings)png).name);
    }
}
