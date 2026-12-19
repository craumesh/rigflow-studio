package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.AdvancedPrefs;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.cli.EditorCommandLine;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ExportAvi;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportMov;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.geometry.CubicBezierStepper;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.i18n.LocaleCatalog;
import com.ownProject.rigflow.editor.i18n.Localization;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.editor.project.old.OldExportVideos;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SelectionHistory;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.utils.SharedObjectList;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;

import java.io.File;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.DecimalFormat;
import java.util.Locale;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Shared global editor state and compatibility facade delegating helper concerns to domain classes:
 * {@link GeometryUtils}, {@link PathFileUtils}, {@link EditorLocalization}, {@link EditorLogging},
 * {@link EditorThreading}, {@link UiWidgetFactory}, and {@link ModelDescriptions}.
 */
public final class EditorGlobals {
    public static Editor editor;
    public static EditorActionManager actions;
    public static EditorUi ui;
    public static Skin skin;
    public static Stage stage;
    public static EditorCommandLine commandLine;
    public static Prefs prefs;
    public static AdvancedPrefs advancedPrefs;
    public static ViewportRenderer viewport;
    public static TreePanel tree;
    public static SelectionHistory selectionHistory;
    public static ProjectActions projectActions;
    public static TextureRegion whiteRegion;
    public static String fontName;
    public static int fontSize;
    public static BitmapFont defaultFont;
    public static BitmapFont noShadowFont;
    public static BitmapFont numberFont;
    public static BitmapFont titleFont;
    public static BitmapFont modeFont;
    public static BitmapFont smallFont;
    public static BitmapFont chineseSimplifiedFont;
    public static BitmapFont chineseTraditionalFont;
    public static BitmapFont koreanFont;
    public static BitmapFont japaneseFont;
    public static float rowHeightScale;
    public static float sizeScale;
    public static float buttonHeight;
    public static float iconButtonWidth;
    public static float buttonPadding;
    public static float lineHeight;
    public static boolean isMac;
    public static boolean isWindows;
    public static boolean isWindowsXP;
    public static boolean isLinux;
    public static float uiScale;
    public static boolean isFirstRun;
    public static final Array<String> languageIds;
    public static final Array<String> languageCodes;
    public static final Array<String> languageNativeNames;
    public static final Skeleton dummySkeleton;
    public static final BoneData dummyBoneData;
    public static final Color dopesheetBackground;
    public static final ThreadLocal<ByteBuffer> tempBuffer;
    public static Localization localization;
    public static final GlyphLayout glyphLayout;
    public static final Vector3 tempVec3A;
    public static final Vector3 tempVec3B;
    public static final Vector2 tempVec2A;
    public static final Vector2 tempVec2B;
    public static final Vector2 tempVec2C;
    public static final Vector2 tempVec2D;
    public static final Color tempColorMain;
    public static final Color tempColorAlt;
    private static Color tempColorAlpha;
    public static final Matrix3 tempMatrix3;
    public static final Matrix4 tempMatrix4;
    public static final CubicBezierStepper bezierStepper;
    public static final Sort sort;
    public static final Array emptyArray;

    public static String getRequiredProperty(String key) {
        String value = System.getProperty(key);
        if (value == null) {
            throw new RuntimeException("Invalid property: " + key);
        }
        return value;
    }

    public static Json createPrefsJson() {
        Json gdxJson = new Json();
        // Every parse with a new JsonReader: libGDX's reader keeps the element stack of a parse that failed in the middle of
        // an object ("777,," in prefs.json), and its next parse of a valid file then fails too ("unmatched brace"). At
        // startup prefs.json, recent.json and views.json are read in a row with this Json, so one broken file would have
        // the healthy files after it backed up and replaced by defaults. Every parse method of JsonReader ends here.
        gdxJson.setReader(new JsonReader() {
            @Override
            public JsonValue parse(char[] data, int offset, int length) {
                return new JsonReader().parse(data, offset, length);
            }
        });
        gdxJson.setUsePrototypes(false);
        gdxJson.setIgnoreDeprecated(true);
        gdxJson.setReadDeprecated(true);
        gdxJson.addClassTag("com.ownProject.rigflow.editor.Prefs$ExportJson", OldExportJson.class);
        gdxJson.addClassTag("com.ownProject.rigflow.editor.Prefs$ExportBinary", OldExportBinary.class);
        gdxJson.addClassTag("com.ownProject.rigflow.editor.Prefs$ExportImages", OldExportImages.class);
        gdxJson.addClassTag("com.ownProject.rigflow.editor.Prefs$ExportVideo", OldExportVideos.class);
        gdxJson.addClassTag("json", OldExportJson.class);
        gdxJson.addClassTag("binary", OldExportBinary.class);
        gdxJson.addClassTag("images", OldExportImages.class);
        gdxJson.addClassTag("videos", OldExportVideos.class);
        gdxJson.addClassTag("export-json", ExportJson.class);
        gdxJson.addClassTag("export-binary", ExportBinary.class);
        gdxJson.addClassTag("export-apng", ExportApng.class);
        gdxJson.addClassTag("export-gif", ExportGif.class);
        gdxJson.addClassTag("export-jpeg", ExportJpeg.class);
        gdxJson.addClassTag("export-png", ExportPng.class);
        gdxJson.addClassTag("export-avi", ExportAvi.class);
        gdxJson.addClassTag("export-mov", ExportMov.class);
        return gdxJson;
    }

    // --- UI widgets (delegated to UiWidgetFactory) ---

    public static ImageTextButton createImageTextButton(String text, String icon) {
        return UiWidgetFactory.createImageTextButton(text, icon);
    }

    public static ImageTextButton createImageTextButton(String text, String icon, String styleName) {
        return UiWidgetFactory.createImageTextButton(text, icon, styleName);
    }

    public static ImageTextButton createToggleImageTextButton(String text, String icon) {
        return UiWidgetFactory.createToggleImageTextButton(text, icon);
    }

    public static ImageTextButton createToggleImageTextButton(String text, String icon, String styleName) {
        return UiWidgetFactory.createToggleImageTextButton(text, icon, styleName);
    }

    public static ImageTextButton applyToggleIcons(ImageTextButton button, String icon) {
        return UiWidgetFactory.applyToggleIcons(button, icon);
    }

    public static ImageButton createImageButton(String icon) {
        return UiWidgetFactory.createImageButton(icon);
    }

    public static ImageButton createImageButton(String icon, String styleName) {
        return UiWidgetFactory.createImageButton(icon, styleName);
    }

    public static ImageButton createToggleImageButton(String icon) {
        return UiWidgetFactory.createToggleImageButton(icon);
    }

    public static ImageButton createToggleImageButton(String icon, String styleName) {
        return UiWidgetFactory.createToggleImageButton(icon, styleName);
    }

    public static ImageButton applyToggleIcons(ImageButton button, String icon) {
        return UiWidgetFactory.applyToggleIcons(button, icon);
    }

    public static Label createLabel() {
        return UiWidgetFactory.createLabel();
    }

    public static Label createLabel(String text) {
        return UiWidgetFactory.createLabel(text);
    }

    public static BoldHeaderLabel createHeaderLabel(String text) {
        return UiWidgetFactory.createHeaderLabel(text);
    }

    public static Value constantValue(float value) {
        return UiWidgetFactory.constantValue(value);
    }

    public static void finishActions(Actor actor) {
        UiWidgetFactory.finishActions(actor);
    }

    public static void addListenerToAll(EventListener listener, Actor ... actors) {
        UiWidgetFactory.addListenerToAll(listener, actors);
    }

    public static Table rowTable(int spacing, Object ... cells) {
        return UiWidgetFactory.rowTable(spacing, cells);
    }

    public static Drawable getAttachmentIcon(AttachmentModel attachment, boolean withPreview) {
        return UiWidgetFactory.getAttachmentIcon(attachment, withPreview);
    }

    public static Table animateExpand(Table table, float spacing, boolean expand) {
        return UiWidgetFactory.animateExpand(table, spacing, expand);
    }

    public static Pixmap premultiplyAlpha(Pixmap pixmap) {
        return UiWidgetFactory.premultiplyAlpha(pixmap);
    }

    public static Color adjustLightness(Color color) {
        return UiWidgetFactory.adjustLightness(color);
    }

    public static Color adjustLightness(Color color, float lightnessOffset, float minLightness) {
        return UiWidgetFactory.adjustLightness(color, lightnessOffset, minLightness);
    }

    // --- Input queries ---

    public static boolean isLeftButtonPressed() {
        return Gdx.input.isButtonPressed(Input.Buttons.LEFT);
    }

    public static boolean isLeftButton(int button) {
        return button == Input.Buttons.LEFT;
    }

    public static boolean isRightButtonPressed() {
        return Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
    }

    public static boolean isRightButton(int button) {
        return button == Input.Buttons.RIGHT;
    }

    public static boolean isMiddleButtonPressed() {
        return Gdx.input.isButtonPressed(Input.Buttons.MIDDLE);
    }

    public static boolean isMiddleButton(int button) {
        return button == Input.Buttons.MIDDLE;
    }

    public static boolean isShiftDown() {
        return Gdx.input.isKeyPressed(Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Keys.SHIFT_RIGHT);
    }

    public static boolean isAltKey(int keycode) {
        return keycode == Keys.ALT_LEFT || keycode == Keys.ALT_RIGHT;
    }

    public static boolean isShiftKey(int keycode) {
        return keycode == Keys.SHIFT_LEFT || keycode == Keys.SHIFT_RIGHT;
    }

    public static boolean isCtrlKey(int keycode) {
        if (isMac) {
            return keycode == Keys.SYM;
        }
        return keycode == Keys.CONTROL_LEFT || keycode == Keys.CONTROL_RIGHT;
    }

    public static boolean isCtrlDown() {
        if (isMac) {
            return Gdx.input.isKeyPressed(Keys.SYM);
        }
        return Gdx.input.isKeyPressed(Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Keys.CONTROL_RIGHT);
    }

    public static boolean isAltDown() {
        return Gdx.input.isKeyPressed(Keys.ALT_LEFT) || Gdx.input.isKeyPressed(Keys.ALT_RIGHT);
    }

    // --- Geometry & math (delegated to GeometryUtils) ---

    public static float normalizeAngle(float degrees) {
        return GeometryUtils.normalizeAngle(degrees);
    }

    public static float positiveAngle(float degrees) {
        return GeometryUtils.positiveAngle(degrees);
    }

    public static float roundDecimals(float value, int decimals) {
        return GeometryUtils.roundDecimals(value, decimals);
    }

    public static String roundToString(float value, int decimals) {
        return GeometryUtils.roundToString(value, decimals);
    }

    public static String formatRounded(float value, int decimals) {
        return GeometryUtils.formatRounded(value, decimals);
    }

    public static String formatRoundedDigits(float value, int decimals, int maxDigits) {
        return GeometryUtils.formatRoundedDigits(value, decimals, maxDigits);
    }

    public static boolean isEqual(float a, float b, float tolerance) {
        return GeometryUtils.isEqual(a, b, tolerance);
    }

    public static float parseFloat(String text) {
        return GeometryUtils.parseFloat(text);
    }

    public static String formatThousands(int value) {
        return GeometryUtils.formatThousands(value);
    }

    public static DecimalFormat newThousandsFormat(Locale locale) {
        return GeometryUtils.newThousandsFormat(locale);
    }

    public static int computeTickStep(float size, float scale) {
        return GeometryUtils.computeTickStep(size, scale);
    }

    public static boolean segmentIntersectsRect(float x, float y, float width, float height, float x1, float y1, float x2, float y2) {
        return GeometryUtils.segmentIntersectsRect(x, y, width, height, x1, y1, x2, y2);
    }

    public static boolean segmentsIntersect(Vector2 aStart, Vector2 aEnd, Vector2 bStart, Vector2 bEnd) {
        return GeometryUtils.segmentsIntersect(aStart, aEnd, bStart, bEnd);
    }

    public static boolean segmentsIntersect(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        return GeometryUtils.segmentsIntersect(x1, y1, x2, y2, x3, y3, x4, y4);
    }

    public static float moveTowards(float current, float target, float maxStep) {
        return GeometryUtils.moveTowards(current, target, maxStep);
    }

    public static float ceilSnap(float value) {
        return GeometryUtils.ceilSnap(value);
    }

    public static float floorSnap(float value) {
        return GeometryUtils.floorSnap(value);
    }

    public static float round(float value) {
        return GeometryUtils.round(value);
    }

    public static float scaleCeil(float scale) {
        return (float)Math.ceil(scale * rowHeightScale);
    }

    public static float ceilScaled(float value) {
        return (float)Math.ceil(value * sizeScale);
    }

    public static void animateTowards(Vector2 current, Vector2 target, float minSpeed, float maxSpeed, float distanceRange, float delta) {
        GeometryUtils.animateTowards(current, target, minSpeed, maxSpeed, distanceRange, delta);
    }

    public static float animateTowards(float current, float target, float minSpeed, float maxSpeed, float distanceRange, float delta) {
        return GeometryUtils.animateTowards(current, target, minSpeed, maxSpeed, distanceRange, delta);
    }

    public static Vector2 rotateVector(Vector2 vector, float degrees) {
        return GeometryUtils.rotateVector(vector, degrees);
    }

    /** Screen coordinates for Camera.unproject as the editor's older libGDX computed them (y was one pixel lower). */
    public static Vector3 legacyScreenCoords(Vector3 screenCoords) {
        return GeometryUtils.legacyScreenCoords(screenCoords);
    }

    // --- Shared scratch instances ---

    public static Vector2 setTempVec2A(Vector2 vector) {
        return tempVec2A.set(vector);
    }

    public static Vector2 tempVec2(float x, float y) {
        return tempVec2A.set(x, y);
    }

    public static Vector2 setTempVec2B(Vector2 vector) {
        return tempVec2B.set(vector);
    }

    public static Vector2 setTempVec2B(float x, float y) {
        return tempVec2B.set(x, y);
    }

    public static Vector2 setTempVec2C(Vector2 vector) {
        return tempVec2C.set(vector);
    }

    public static Vector2 setTempVec2C(float x, float y) {
        return tempVec2C.set(x, y);
    }

    public static Vector2 setTempVec2D(Vector2 vector) {
        return tempVec2D.set(vector);
    }

    public static Vector2 setTempVec2D(float x, float y) {
        return tempVec2D.set(x, y);
    }

    public static Color tempColor(Color color) {
        return tempColorMain.set(color);
    }

    public static Color tempColorWithAlpha(Color color, float alpha) {
        return tempColorMain.set(color).mul(1.0f, 1.0f, 1.0f, alpha);
    }

    public static Color tempColor(float r, float g, float b, float a) {
        return tempColorMain.set(r, g, b, a);
    }

    public static Color tempColor(int rgba8888) {
        Color color = tempColorMain;
        Color.rgba8888ToColor(color, rgba8888);
        return color;
    }

    public static Color altTempColor(Color color) {
        return tempColorAlt.set(color);
    }

    public static Color altTempColor(int rgba8888) {
        Color color = tempColorAlt;
        Color.rgba8888ToColor(color, rgba8888);
        return color;
    }

    public static Color tempColorWithAlphaAlt(Color color, float alpha) {
        return tempColorAlpha.set(color).mul(1.0f, 1.0f, 1.0f, alpha);
    }

    // --- Paths, files, strings, errors, arrays (delegated to PathFileUtils) ---

    public static File getUserDataFile(String fileName) {
        return PathFileUtils.getUserDataFile(fileName);
    }

    public static String getNameWithoutExtension(String path) {
        return PathFileUtils.getNameWithoutExtension(path);
    }

    public static String getFileName(String path) {
        return PathFileUtils.getFileName(path);
    }

    public static String getParentPath(String path) {
        return PathFileUtils.getParentPath(path);
    }

    public static String getExtension(String path) {
        return PathFileUtils.getExtension(path);
    }

    public static String removeExtension(String path) {
        return PathFileUtils.removeExtension(path);
    }

    public static String canonicalPath(File file) {
        return PathFileUtils.canonicalPath(file);
    }

    public static File canonicalFile(File file) {
        return PathFileUtils.canonicalFile(file);
    }

    public static boolean isAbsolutePath(String path) {
        return PathFileUtils.isAbsolutePath(path);
    }

    public static boolean isAncestor(File ancestor, File descendant) {
        return PathFileUtils.isAncestor(ancestor, descendant);
    }

    public static void checkWritable(String path) {
        PathFileUtils.checkWritable(path);
    }

    public static OutputStream openOutputStream(String path) {
        return PathFileUtils.openOutputStream(path);
    }

    public static void openInDesktop(File file) {
        PathFileUtils.openInDesktop(file);
    }

    public static String capitalize(String text) {
        return PathFileUtils.capitalize(text);
    }

    public static String sanitizeFileName(String name) {
        return PathFileUtils.sanitizeFileName(name);
    }

    public static String zeroPad(int value, int maxValue) {
        return PathFileUtils.zeroPad(value, maxValue);
    }

    public static int countOccurrences(String text, String search) {
        return PathFileUtils.countOccurrences(text, search);
    }

    public static String formatBytes(long bytes) {
        return PathFileUtils.formatBytes(bytes);
    }

    public static String joinValues(Object ... values) {
        return PathFileUtils.joinValues(values);
    }

    public static Throwable findCause(Throwable throwable, Class<?> type) {
        return PathFileUtils.findCause(throwable, type);
    }

    public static boolean hasCause(Throwable throwable, Class<?> type) {
        return PathFileUtils.hasCause(throwable, type);
    }

    public static String getCauseMessage(Throwable throwable, Class<?> type) {
        return PathFileUtils.getCauseMessage(throwable, type);
    }

    public static int indexOf(Object value, Object[] array) {
        return PathFileUtils.indexOf(value, array);
    }

    public static void arrayCopy(Object src, int srcPos, Object dest, int destPos, int count) {
        PathFileUtils.arrayCopy(src, srcPos, dest, destPos, count);
    }

    // --- Localization (delegated to EditorLocalization) ---

    public static String localize(String key) {
        return EditorLocalization.localize(key);
    }

    public static String localizeFormat(String key, Object ... args) {
        return EditorLocalization.localizeFormat(key, args);
    }

    public static String localizeName(String key) {
        return EditorLocalization.localizeName(key);
    }

    public static String localizeTooltip(String key) {
        return EditorLocalization.localizeTooltip(key);
    }

    public static Array<String> localizeEnumNames(Enum<?>[] values) {
        return EditorLocalization.localizeEnumNames(values);
    }

    // --- Logging (delegated to EditorLogging) ---

    public static void fatalError(String message) {
        EditorLogging.fatalError(message);
    }

    public static void fatalError(String message, Throwable cause) {
        EditorLogging.fatalError(message, cause);
    }

    public static void logInfo(String message) {
        EditorLogging.logInfo(message);
    }

    public static void logDebug(String message) {
        EditorLogging.logDebug(message);
    }

    public static void logDebug(String message, Throwable throwable) {
        EditorLogging.logDebug(message, throwable);
    }

    public static void logWarning(String message) {
        EditorLogging.logWarning(message);
    }

    public static void logWarning(String message, Throwable throwable) {
        EditorLogging.logWarning(message, throwable);
    }

    public static void logError(String message) {
        EditorLogging.logError(message);
    }

    public static void logError(String message, Throwable throwable) {
        EditorLogging.logError(message, throwable);
    }

    // --- Model naming & descriptions (delegated to ModelDescriptions) ---

    public static String uniqueName(String name, Array<? extends SelectableModel> existing, SlotModel slot) {
        return ModelDescriptions.uniqueName(name, existing, slot);
    }

    public static void recordAndSort(Array<? extends NamedItem> array) {
        ModelDescriptions.recordAndSort(array);
    }

    public static void refreshItemName(SelectableModel selectableModel) {
        ModelDescriptions.refreshItemName(selectableModel);
    }

    public static SkeletonModel findParentSkeleton(ItemTreeNode itemTreeNode) {
        return ModelDescriptions.findParentSkeleton(itemTreeNode);
    }

    public static SkeletonModel getActiveSkeleton(Object item) {
        return ModelDescriptions.getActiveSkeleton(item);
    }

    public static boolean isLinkedMeshAttachment(AttachmentModel attachment) {
        return ModelDescriptions.isLinkedMeshAttachment(attachment);
    }

    public static VertexAttachmentModel getSourceAttachment(VertexAttachmentModel attachment) {
        return ModelDescriptions.getSourceAttachment(attachment);
    }

    public static String describeFolder(TreeFolderModel treeFolderModel) {
        return ModelDescriptions.describeFolder(treeFolderModel);
    }

    public static String describeBone(BoneModel bone) {
        return ModelDescriptions.describeBone(bone);
    }

    public static String describeSlot(SlotModel slotModel) {
        return ModelDescriptions.describeSlot(slotModel);
    }

    public static String describeAttachment(AttachmentModel attachment) {
        return ModelDescriptions.describeAttachment(attachment);
    }

    public static String describeConstraint(ConstraintModel constraintModel) {
        return ModelDescriptions.describeConstraint(constraintModel);
    }

    public static String describeSkin(SkinModel skinModel) {
        return ModelDescriptions.describeSkin(skinModel);
    }

    public static String describeTimeline(TimelineModel timelineModel) {
        return ModelDescriptions.describeTimeline(timelineModel);
    }

    public static String describeTimelineGroup(TimelineGroupModel timelineGroupModel) {
        return ModelDescriptions.describeTimelineGroup(timelineGroupModel);
    }

    public static String describeAnimation(AnimationModel animation) {
        return ModelDescriptions.describeAnimation(animation);
    }

    public static String describeEvent(EventModel event) {
        return ModelDescriptions.describeEvent(event);
    }

    // --- Viewport fade ---

    public static float getViewportFade() {
        return EditorGlobals.viewport.overlayFadeAlpha;
    }

    public static float lerpViewportFade(float from, float to) {
        return from + (to - from) * EditorGlobals.viewport.overlayFadeAlpha;
    }

    // --- Threading & lifecycle helpers (delegated to EditorThreading) ---

    public static void sleep(int millis) {
        EditorThreading.sleep(millis);
    }

    public static void forceGarbageCollection() {
        EditorThreading.forceGarbageCollection();
    }

    public static void assertMainThread() {
        EditorThreading.assertMainThread();
    }

    public static void assertBackgroundThread() {
        EditorThreading.assertBackgroundThread();
    }

    public static void postToMainThread(Runnable runnable) {
        EditorThreading.postToMainThread(runnable);
    }

    public static void runOnMainThreadAndWait(Runnable runnable) {
        EditorThreading.runOnMainThreadAndWait(runnable);
    }

    public static ThreadPoolExecutor createThreadPool(int threadCount, int keepAliveSeconds, String name, boolean daemon, boolean discardOldest) {
        return EditorThreading.createThreadPool(threadCount, keepAliveSeconds, name, daemon, discardOldest);
    }

    public static void postCountdownTask(int frames) {
        EditorThreading.postCountdownTask(frames);
    }

    static {
        isMac = EditorGlobals.getRequiredProperty("os.name").contains("OS X");
        isWindows = EditorGlobals.getRequiredProperty("os.name").contains("Windows");
        isWindowsXP = EditorGlobals.getRequiredProperty("os.name").contains("Windows XP");
        isLinux = EditorGlobals.getRequiredProperty("os.name").contains("Linux");
        EditorGlobals.getRequiredProperty("java.vm.name").contains("OpenJDK");
        uiScale = 1.0f;
        languageIds = LocaleCatalog.allIds();
        languageCodes = LocaleCatalog.allCodes();
        languageNativeNames = LocaleCatalog.allNativeNames();
        dummySkeleton = new Skeleton(new SkeletonData());
        dummyBoneData = new BoneData(0, "", null);
        new Bone(dummyBoneData, dummySkeleton, null);
        dopesheetBackground = new Color(UiTheme.OBSIDIAN.bgHeader);
        tempBuffer = new ThreadLocal<ByteBuffer>() {
            @Override
            protected ByteBuffer initialValue() {
                return ByteBuffer.allocateDirect(512);
            }
        };
        glyphLayout = new GlyphLayout();
        tempVec3A = new Vector3();
        tempVec3B = new Vector3();
        tempVec2A = new Vector2();
        tempVec2B = new Vector2();
        tempVec2C = new Vector2();
        tempVec2D = new Vector2();
        tempColorMain = new Color();
        tempColorAlt = new Color();
        tempColorAlpha = new Color();
        tempMatrix3 = new Matrix3();
        tempMatrix4 = new Matrix4();
        bezierStepper = new CubicBezierStepper();
        sort = new Sort();
        emptyArray = new SharedObjectList(0);
    }
}
