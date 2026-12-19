package com.ownProject.rigflow.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.files.UserDataBackups;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.i18n.LocaleCatalog;
import com.ownProject.rigflow.editor.i18n.Localization;
import com.ownProject.rigflow.editor.mesh.weights.WeightEditMode;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.panes.PaneSave;
import com.ownProject.rigflow.editor.panes.SplitSave;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.editor.project.old.OldExportVideos;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;

public class Prefs {
    public static final Object lock = new Object();
    public static String defaultFont;
    public static int defaultFontSize;
    public static float defaultInterfaceScale;
    public static Json json;
    /** Set when prefs.json could not be read nor copied aside: it is then left as it is for the rest of the session. */
    private static boolean saveBlocked;
    public int version;
    public String rigflowVersion;
    public int hotkeysVersion;
    public boolean hotkeysDefault;
    public int monitor = -1;
    public int windowWidth;
    public int windowHeight;
    public int dialogX = -1;
    public int dialogY = -1;
    public boolean windowMaximized;
    public boolean windowFullscreen;
    public boolean rulers;
    @Deprecated
    public ObjectMap recentFiles;
    @Deprecated
    public ObjectMap recentDirs;
    public AxisSpace axisType = AxisSpace.world;
    public boolean autoKey;
    public boolean treeFilter;
    public Array<String> treeFilters = new Array<>();
    public boolean textSearchFilters;
    public boolean dopesheetFilter;
    public Array<String> dopesheetFilters = new Array<>();
    public boolean treeShowAllSkins;
    public boolean treeHideSkeletonNames;
    public boolean treeHideSkinNames;
    public boolean treeHideSkinBones;
    public boolean treeScroll = true;
    public boolean selectBones = true;
    public boolean selectRegions = true;
    public boolean selectOthers = true;
    public boolean showBones = true;
    public boolean showRegions = true;
    public boolean showOthers = true;
    public boolean boneNames;
    public boolean regionNames;
    public boolean othersNames;
    public boolean hideSkinBones = true;
    public boolean glowLogo = true;
    public boolean modeTooptip = true;
    public boolean menuTooptip = true;
    public String audioDevice;
    public float volume = 1.0f;
    public boolean mute;
    public WeightEditMode weightsMode = WeightEditMode.direct;
    public GhostingPrefs ghosting = new GhostingPrefs();
    public String exportType;
    @Deprecated
    public OldExportJson oldExportJson;
    @Deprecated
    public OldExportBinary oldExportBinary;
    @Deprecated
    public OldExportImages oldExportImages;
    @Deprecated
    public OldExportVideos oldExportVideos;
    public ObjectMap export = new ObjectMap();
    public RigflowPackerSettings texturePacker = new RigflowPackerSettings();
    public AdvancedPrefs advanced = new AdvancedPrefs();
    public float toolbarPosition = 0.5f;
    @Deprecated
    public SplitSave panesSetup;
    @Deprecated
    public SplitSave panesAnimate;
    @Deprecated
    public Array<String> minimizedSetup;
    @Deprecated
    public Array<String> minimizedAnimate;
    public Array<GraphPreset> graphPresets = new Array<>();

    public Prefs() {
        GraphPreset defaultPreset = new GraphPreset();
        defaultPreset.name = "Default";
        defaultPreset.type = CurveType.linear;
        this.graphPresets.add(defaultPreset);
    }

    private void resetDefaults() {
        this.windowWidth = (int)(933.0f * EditorGlobals.uiScale);
        this.windowHeight = (int)(700.0f * EditorGlobals.uiScale);
        this.advanced.resetDefaults();
    }

    public final void save() {
        this.version = 7;
        this.rigflowVersion = "1.0.0";
        synchronized (lock) {
            if (saveBlocked) {
                return;
            }
            try {
                AtomicFiles.write(EditorGlobals.getUserDataFile("prefs.json"), json.toJson(this).getBytes(StandardCharsets.UTF_8));
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to write preferences file:", e);
            }
        }
    }

    public static Prefs loadPrefs() {
        EditorGlobals.getUserDataFile("prefs").delete();
        synchronized (lock) {
            FileHandle prefsFile = new FileHandle(EditorGlobals.getUserDataFile("prefs.json"));
            boolean unreadable = false;
            saveBlocked = false; // decided again by each load
            try {
                if (!prefsFile.exists()) {
                    EditorGlobals.isFirstRun = true;
                } else {
                    Prefs prefs = json.fromJson(Prefs.class, prefsFile);
                    if (prefs == null) {
                        // Nothing could be read: fall back to the defaults below.
                        unreadable = true;
                    } else if (prefs.version < 5) {
                        EditorGlobals.logWarning("Resetting preferences (new version).");
                    } else {
                        if (prefs.advanced == null) {
                            prefs.advanced = new AdvancedPrefs();
                        }
                        if (prefs.version < 7) {
                            prefs.resetDefaults();
                        }
                        if (prefs.version < 6) {
                            prefs.hideSkinBones = true;
                        }
                        if (prefs.advanced.lang.equals("Chinese")) {
                            prefs.advanced.lang = "Chinese Simplified";
                        }
                        if (!prefs.advanced.font.equals("Bitmap") && FontMetricsCache.getFontFile(prefs.advanced.font) == null) {
                            EditorGlobals.logWarning("Launcher reinstall required, font not found: " + prefs.advanced.font);
                            prefs.advanced.font = "Bitmap";
                            prefs.advanced.lang = "English";
                        }
                        if (!prefs.export.containsKey("json") && prefs.oldExportJson != null) {
                            ExportSettings converted = prefs.oldExportJson.toExportJson();
                            if (converted != null) {
                                prefs.export.put(converted.name.toLowerCase(Locale.ROOT), converted);
                            }
                        }
                        if (!prefs.export.containsKey("binary") && prefs.oldExportBinary != null) {
                            ExportSettings converted = prefs.oldExportBinary.toExportBinary();
                            if (converted != null) {
                                prefs.export.put(converted.name.toLowerCase(Locale.ROOT), converted);
                            }
                        }
                        if (!prefs.export.containsKey("images") && prefs.oldExportImages != null) {
                            ExportSettings converted = prefs.oldExportImages.toExportImage();
                            if (converted != null) {
                                prefs.export.put(converted.name.toLowerCase(Locale.ROOT), converted);
                            }
                        }
                        if (!prefs.export.containsKey("videos") && prefs.oldExportVideos != null) {
                            ExportSettings converted = prefs.oldExportVideos.toExportVideo();
                            if (converted != null) {
                                prefs.export.put(converted.name.toLowerCase(Locale.ROOT), converted);
                            }
                        }
                        if (prefs.texturePacker == null) {
                            prefs.texturePacker = new RigflowPackerSettings();
                        } else {
                            prefs.texturePacker.normalizeLoaded();
                        }
                        Iterator<?> exportValues = prefs.export.values();
                        while (exportValues.hasNext()) {
                            ExportSettings exportSettings = (ExportSettings)exportValues.next();
                            exportSettings.normalizeSettings();
                        }
                        if (prefs.advanced.pixelArtScaling) {
                            prefs.advanced.pixelGrid = true;
                        }
                        return prefs;
                    }
                }
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to load preferences, reverting to defaults.", e);
                unreadable = prefsFile.exists();
            }
            if (unreadable && !UserDataBackups.keepUnreadable(prefsFile, "prefs-", ".json")) {
                saveBlocked = true;
            }
        }
        Prefs prefs = new Prefs();
        prefs.resetDefaults();
        prefs.save();
        return prefs;
    }

    static {
        defaultInterfaceScale = 1.0f;
        String fallbackFont = com.ownProject.rigflow.editor.i18n.FontMetricsCache.findFontDiskFile("Unicode") != null ? "Unicode" : "Bitmap";
        defaultFont = LocaleCatalog.isCjkId(Localization.SYSTEM_LANGUAGE_ID) ? Localization.SYSTEM_LANGUAGE_ID : fallbackFont;
        if (EditorGlobals.uiScale >= 2.0f) {
            defaultFontSize = 15;
            defaultInterfaceScale = 2.0f;
        } else {
            defaultFontSize = EditorGlobals.uiScale >= 1.5 ? 15 : 13;
        }
        if (defaultFontSize != 13 && defaultFontSize != 15 && defaultFont.equals("Bitmap")) {
            defaultFont = "Unicode";
        }
        json = EditorGlobals.createPrefsJson();
        json.setUsePrototypes(true);
        json.setIgnoreUnknownFields(true);
        json.setElementType(PrefsRecent.class, "recentFiles", RecentPaths.class);
        json.setElementType(PrefsRecent.class, "recentDirs", RecentPaths.class);
        json.setElementType(RecentPaths.class, "paths", RecentPath.class);
        json.addClassTag("split", SplitSave.class);
        json.addClassTag("pane", PaneSave.class);
        json.setElementType(PaneSave.class, "contents", String.class);
        json.setElementType(Prefs.class, "minimizedAnimate", String.class);
        json.setElementType(Prefs.class, "minimizedSetup", String.class);
        json.setElementType(Prefs.class, "treeFilters", String.class);
        json.setElementType(Prefs.class, "dopesheetFilters", String.class);
        json.setElementType(Prefs.class, "graphPresets", GraphPreset.class);
        json.setElementType(Prefs.class, "recentDirs", RecentPaths.class);
        json.setElementType(Prefs.class, "recentFiles", RecentPaths.class);
    }
}

