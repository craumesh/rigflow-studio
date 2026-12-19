package com.ownProject.rigflow.editor;

import com.ownProject.rigflow.editor.action.EditorActionRegistry;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.WithLocale;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.TreeSet;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies Turkish locale-safe casing for non-hotkey identifiers: names the editor looks up, compares and
 * stores must not depend on the default locale. With the default locale tr-TR, "GIF".toLowerCase() is "g&#305;f" with a dotless i
 * (U+0131), so
 * <ul>
 * <li>the settings of an old export (Prefs.oldExportBinary / oldExportImages, Project.oldExport*) are stored under the keys "binary" and
 * "gif" that the export dialog looks up (ExportDialog: name.toLowerCase(); "Binary" has no capital I and is the control that does not
 * change);</li>
 * <li>an action name is found whatever the default locale is when the registry is made and when the name is asked for
 * (EditorActionRegistry: toUpperCase on both sides).</li>
 * </ul>
 * The keys are lower case ASCII (Locale.ROOT). The Turkish default locale is put back after each scene; user.home is a temporary folder.
 * Not covered here: extension checks (the accepted extensions have no letter I), list typing (IconSelectBoxList) and hex input
 * (ColorChooser), which need the editor window (a GUI test).
 */
public class TurkishLocaleIdentifiersTest {
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    private static OldExportImages oldGifExport() {
        OldExportImages images = new OldExportImages();
        images.imageType = "GIF";
        return images;
    }

    @SuppressWarnings("rawtypes")
    private static TreeSet<String> keysOf(com.badlogic.gdx.utils.ObjectMap map) {
        TreeSet<String> keys = new TreeSet<>();
        for (Object key : map.keys()) keys.add((String)key);
        return keys;
    }

    /** Project.migrateLegacySettings stores the old export settings of a project file by the lower case name of their format. */
    @Test(timeout = 120000)
    public void oldExportSettingsOfAProjectAreStoredUnderRootLowerCaseKeys() throws Exception {
        TempHome.run("rigflow-tr-locale-project", data -> {
            Project project = new Project();
            project.oldExportJson = new OldExportJson();
            project.oldExportBinary = new OldExportBinary();
            project.oldExportImages = oldGifExport();
            WithLocale.call(TURKISH, () -> {
                project.migrateLegacySettings();
                return null;
            });
            assertEquals("keys of Project.savedExportSettings after migrating under tr-TR", "[binary, gif, json]", keysOf(project.savedExportSettings).toString());
        });
    }

    /** Prefs.loadPrefs converts the old export settings of prefs.json and stores them under the same keys. */
    @Test(timeout = 120000)
    public void oldExportSettingsOfPrefsAreStoredUnderRootLowerCaseKeys() throws Exception {
        TempHome.run("rigflow-tr-locale-prefs", data -> {
            // The old settings are in prefs.json of an earlier version (Prefs.save does not write the deprecated fields).
            String text = "{version:7,advanced:{lang:English,font:Bitmap},oldExportBinary:{},oldExportImages:{imageType:GIF}}";
            Files.write(new File(data, "prefs.json").toPath(), text.getBytes(StandardCharsets.UTF_8));
            Prefs loaded = WithLocale.call(TURKISH, Prefs::loadPrefs);
            assertEquals("keys of Prefs.export after loading under tr-TR", "[binary, gif]", keysOf(loaded.export).toString());
        });
    }

    /** The registry made under one default locale answers to names asked for under another, in both directions. */
    @Test(timeout = 120000)
    public void actionNamesAreFoundWhateverTheLocaleOfTheRegistryAndOfTheAskerIs() throws Exception {
        TempHome.run("rigflow-tr-locale-registry", data -> {
            // names with the letter "i" in the name of the action
            String[] names = {"Instant Tooltips", "Image Names", "Show Images", "Hotkey Popups", "Ghosting View"};
            EditorActionRegistry madeInEnglish = WithLocale.call(Locale.ENGLISH, EditorActionRegistry::new);
            EditorActionRegistry madeInTurkish = WithLocale.call(TURKISH, EditorActionRegistry::new);
            StringBuilder missing = new StringBuilder();
            for (String name : names) {
                if (WithLocale.call(TURKISH, () -> madeInEnglish.findAction(name)) == null) missing.append(" [made in en, asked in tr: ").append(name).append(']');
                if (WithLocale.call(Locale.ENGLISH, () -> madeInTurkish.findAction(name)) == null) missing.append(" [made in tr, asked in en: ").append(name).append(']');
                if (WithLocale.call(TURKISH, () -> madeInTurkish.findAction(name.toLowerCase(Locale.ROOT))) == null) missing.append(" [made in tr, asked in tr, lower case: ").append(name).append(']');
            }
            assertEquals("action names not found", "", missing.toString());
        });
    }
}
