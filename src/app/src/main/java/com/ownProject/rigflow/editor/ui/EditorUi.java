package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.PixmapLoader;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.AlphaAction;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button.ButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton.ImageTextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox.SelectBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.TreeStyle;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import com.badlogic.gdx.utils.Timer;
import com.badlogic.gdx.utils.Timer.Task;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.SemanticVersion;
import com.ownProject.rigflow.editor.audio.ui.AudioPanel;
import com.ownProject.rigflow.editor.dopesheet.DopesheetHeaderBar;
import com.ownProject.rigflow.editor.dopesheet.DopesheetPanel;
import com.ownProject.rigflow.editor.dopesheet.TimelineSliderContainer;
import com.ownProject.rigflow.editor.dopesheet.UpdateRepeatButtonTask;
import com.ownProject.rigflow.editor.export.ui.CallbackMessageDialog;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.graph.GraphControlsPanel;
import com.ownProject.rigflow.editor.graphics.g2d.SkinTextureAtlas;
import com.ownProject.rigflow.editor.hotkey.HotkeyBinding;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.images.EditorImageAssetLoader;
import com.ownProject.rigflow.editor.images.ImageLoadErrorHandler;
import com.ownProject.rigflow.editor.images.ImagePreviewTooltip;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.mesh.MeshEditDialog;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.SoftSelectionPanel;
import com.ownProject.rigflow.editor.mesh.weights.WeightsPanel;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.MutableSkeletonEvent;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.panes.SplitSave;
import com.ownProject.rigflow.editor.playback.PlaybackSettingsPanel;
import com.ownProject.rigflow.editor.preview.PreviewPanel;
import com.ownProject.rigflow.editor.project.ProgressActionDialog;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.UnsavedCancelDialog;
import com.ownProject.rigflow.editor.project.UnsavedContinueDialog;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.properties.TreePropertyPanels;
import com.ownProject.rigflow.editor.properties.event.EventNameActor;
import com.ownProject.rigflow.editor.properties.slot.SlotColorView;
import com.ownProject.rigflow.editor.runtime.SkeletonRenderer;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.skins.SkinPanel;
import com.ownProject.rigflow.editor.skins.SkinTree;
import com.ownProject.rigflow.editor.tree.AnimationsListPanel;
import com.ownProject.rigflow.editor.tree.ItemTree;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.command.CommandPaletteDialog;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.dialog.FloatingDialog;
import com.ownProject.rigflow.editor.ui.dialog.ShowDialogAtPositionTask;
import com.ownProject.rigflow.editor.ui.find.FindAndReplaceDialog;
import com.ownProject.rigflow.editor.ui.inspector.InspectorEasingCard;
import com.ownProject.rigflow.editor.ui.inspector.InspectorPanel;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSection;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSectionRegistry;
import com.ownProject.rigflow.editor.ui.menu.MainMenu;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.EditorSplitPane;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.pane.MinimizedPanesBar;
import com.ownProject.rigflow.editor.ui.pane.PaneEvent;
import com.ownProject.rigflow.editor.ui.pane.PaneEventType;
import com.ownProject.rigflow.editor.ui.pane.PaneTabButton;
import com.ownProject.rigflow.editor.ui.pane.RootOverlayTable;
import com.ownProject.rigflow.editor.pose.PoseLibraryPanel;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import com.ownProject.rigflow.editor.ui.statusbar.StatusBarPanel;
import com.ownProject.rigflow.editor.validation.RigValidatorPanel;
import com.ownProject.rigflow.editor.ui.studio.StudioEvent;
import com.ownProject.rigflow.editor.ui.studio.StudioEventBus;
import com.ownProject.rigflow.editor.ui.studio.StudioLayoutBuilder;
import com.ownProject.rigflow.editor.ui.studio.WorkspaceLayoutPreset;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.titlebar.TitleBarContainer;
import com.ownProject.rigflow.editor.ui.titlebar.TitleBarPanel;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.ui.tooltip.ArrowTooltipTable;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.EscapeTabFocusListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.TextFieldFocusListener;
import com.ownProject.rigflow.editor.ui.widget.UiHitInputListener;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.EditorErrors;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import com.ownProject.rigflow.editor.viewport.LineRenderer;
import com.ownProject.rigflow.editor.viewport.MetricsPanel;
import com.ownProject.rigflow.editor.viewport.ViewportContainer;
import com.ownProject.rigflow.editor.viewport.ViewportTopBar;
import com.ownProject.rigflow.editor.welcome.WelcomeScreen;
import net.tomahawk.XFileDialog;

public final class EditorUi {
    public static Color headerColor = new Color(UiTheme.OBSIDIAN.accentCyan);
    public static Color metricsBackgroundColor = new Color(0x334155FF);
    public static Color highlightColor = new Color(UiTheme.OBSIDIAN.accentCyan);
    public static final Color cursorTintColor = new Color(0xFFFFFF7F);
    public static float boneCompFlashTime;
    public static float imageCompFlashTime;
    public static float adjustFlashTime;
    public static float autoKeyFlashTime;
    private Task autoBackupTask = new Task() {
        @Override
        public void run() {
            if (EditorGlobals.advancedPrefs.autoBackup > 0.0f) {
                Project project = EditorGlobals.editor.project;
                ProjectIO projectIO = EditorGlobals.editor.projectIO;
                long stateHash = UndoManager.getStateHash();
                if (stateHash != project.lastCheckedStateHash && project.filePath != null && project.filePath.length() != 0) {
                    FileHandle projectFile = Gdx.files.absolute(project.filePath);
                    if (projectFile.exists()) {
                        // put back when the backup fails, so the next run tries again (backupProject also sets it)
                        long previousCheckedStateHash = project.lastCheckedStateHash;
                        String baseName = projectFile.nameWithoutExtension();
                        String[] backupFileNames = projectIO.listBackupFiles();
                        if (projectIO.findBackupPrefix(backupFileNames, baseName, false).endsWith("-1-")) {
                            // no numbered backup of this project yet: first keep the last saved file
                            projectIO.backupProject(project, backupFileNames);
                            backupFileNames = projectIO.listBackupFiles();
                        }
                        // then, every run, the project as it is being edited
                        String backupName = projectIO.findBackupPrefix(backupFileNames, baseName, true);
                        project.lastCheckedStateHash = stateHash;
                        backupName = projectIO.findBackupPrefix(backupFileNames, backupName + "auto", false);
                        FileHandle backupFile = new FileHandle(EditorGlobals.getUserDataFile("backup/" + backupName + "1.0.0." + projectFile.extension()).getAbsolutePath());
                        boolean saved = false;
                        try {
                            saved = projectIO.saveProject(project, backupFile, false);
                            if (!saved) {
                                EditorGlobals.logError("Unable to save automatic backup project file: " + backupFile.file().getAbsolutePath());
                            }
                        }
                        catch (Throwable e) {
                            EditorGlobals.logError("Unable to save automatic backup project file: " + backupFile.file().getAbsolutePath(), e);
                        }
                        if (saved) {
                            EditorGlobals.logInfo("Automatic backup complete.");
                        } else {
                            project.lastCheckedStateHash = previousCheckedStateHash;
                        }
                    }
                }
                scheduleAutoBackup();
            }
        }
    };
    public Table rootOverlayTable;
    public boolean showLayoutIndicator;
    public EditorSplitPane editorSplitPane;
    public TitleBarPanel titleBarPanel;
    public StatusBarPanel statusBarPanel;
    public WelcomeScreen welcomeScreen;
    public ImagePreviewTooltip imagePreviewTooltip;
    public XFileDialog xFileDialog;
    public FindAndReplaceDialog findAndReplaceDialog;
    public ImportDataDialog importDataDialog;
    public CommandPaletteDialog commandPaletteDialog;
    public MainMenu mainMenu;
    public MainToolbar mainToolbar;
    public ArrowTooltipTable arrowTooltipTable;
    public ArrowTooltipTable menuTooltip;
    public AssetManager assetManager;
    public TextureAtlas textureAtlas;
    public final DragAndDrop dragAndDrop = new DragAndDrop();
    public FloatingDialog floatingDialog;
    private FloatingDialog lastFloatingDialog;
    private FloatingDialog pendingFloatingDialog;
    public int hotkeyPopupMode;
    private Table activeToastTable;
    public float assetRetryTimer;
    public final UnstableOrderedMap<String, AssetDescriptor> failedAssets = new UnstableOrderedMap<>();
    public boolean isExitDialogShowing;
    public Vector2 mouseStageCoords = new Vector2();
    public boolean selectSearchOnFocus;
    public BaseDrawable emptyDrawable = new BaseDrawable();
    public Drawable dotCheckedDrawable;
    public Drawable dotOverDrawable;
    public Drawable dotUpDrawable;
    public Drawable dotDisabledDrawable;
    public Texture missingTexture;
    public Texture loadingTexture;
    public Texture placeholderTexture;
    public Texture blankTexture;
    public final ImageButtonStyle[] keyLeftStyles = new ImageButtonStyle[3];
    public final ImageButtonStyle[] tooltipIconStyles = new ImageButtonStyle[3];
    public TextureRegion treeDragRegion;
    public final SkeletonRenderer skeletonRenderer;
    public TreePanel treePanel;
    public InspectorPanel inspectorPanel;
    public WorkspaceLayoutPreset currentLayoutPreset = WorkspaceLayoutPreset.STUDIO_3COL;
    public DopesheetPanel dopesheet;
    public ViewportTopBar topBar;
    public DopesheetHeaderBar dopesheetHeaderBar;
    public PlaybackSettingsPanel playbackPanel;
    public GraphControlsPanel graphControlsPanel;
    public AnimationsListPanel animationsListPanel;
    public SkinPanel skinPanel;
    public WeightsPanel weightsPanel;
    public TimelineSliderContainer timelineSliderContainer;
    public AudioPanel audioPanel;
    public ViewportContainer viewportContainer;
    public SoftSelectionPanel softSelectionPanel;
    public PreviewPanel previewPanel;

    public EditorUi() {
        EditorGlobals.ui = this;
        this.hotkeyPopupMode = EditorGlobals.commandLine.showKeys ? 1 : 0;
        this.skeletonRenderer = new SkeletonRenderer();
        this.assetManager = new AssetManager(new InternalFileHandleResolver());
        this.assetManager.setLoader(Texture.class, new EditorImageAssetLoader());
        AssetManager current = this.assetManager;
        this.assetManager.setLoader(Pixmap.class, new PixmapLoader(current.getFileHandleResolver()));
        this.assetManager.setErrorListener(new ImageLoadErrorHandler(this));
        FileHandle skinFile = Gdx.files.internal("skin/skin.json");
        FileHandle atlasFile = Gdx.files.internal("skin/skin.atlas");
        try {
            this.textureAtlas = new SkinTextureAtlas(atlasFile);
        }
        catch (Throwable e) {
            EditorErrors.submitEnabled = false;
            throw new RuntimeException("Unable to load images. Please reinstall Rigflow and disable any antivirus or anti-malware software.", e);
        }
        if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
            TextureAtlas textureAtlas = this.textureAtlas;
            for (Texture atlasTexture : textureAtlas.getTextures()) {
                TextureFilter textureFilter = TextureFilter.Linear;
                atlasTexture.setFilter(textureFilter, textureFilter);
            }
        }
        this.treeDragRegion = this.textureAtlas.findRegion("tree-drag");
        FontMetricsCache.loadFonts();
        EditorGlobals.skin = new Skin();
        EditorGlobals.skin.addRegions(this.textureAtlas);
        EditorGlobals.skin.add("default", EditorGlobals.defaultFont);
        EditorGlobals.skin.add("default-noshadow", EditorGlobals.noShadowFont);
        EditorGlobals.skin.add("number", EditorGlobals.numberFont);
        EditorGlobals.skin.add("title", EditorGlobals.titleFont);
        EditorGlobals.skin.add("mode", EditorGlobals.modeFont);
        EditorGlobals.skin.load(skinFile);
        EditorGlobals.whiteRegion = EditorGlobals.skin.getRegion("white");
        SpriteDrawable placeholder = new SpriteDrawable(new Sprite(EditorGlobals.whiteRegion));
        placeholder.getSprite().setColor(Color.MAGENTA);
        placeholder.setMinWidth(16.0f);
        placeholder.setMinHeight(16.0f);
        EditorGlobals.skin.add("placeholder", placeholder, Drawable.class);
        EditorGlobals.skin.add("icon-placeholder", placeholder, Drawable.class);
        TextureRegion chevronLeftRegion = new TextureRegion(EditorGlobals.skin.getRegion("icon-chevron-right"));
        chevronLeftRegion.flip(true, false);
        EditorGlobals.skin.add("icon-chevron-left", chevronLeftRegion);
        TextureRegion arrowLeftRegion = new TextureRegion(EditorGlobals.skin.getRegion("icon-arrowRight-large"));
        arrowLeftRegion.flip(true, false);
        EditorGlobals.skin.add("icon-arrowLeft-large", arrowLeftRegion);
        EditorGlobals.skin.add("icon-arrowLeft-large-down", EditorGlobals.skin.newDrawable("icon-arrowLeft-large", EditorGlobals.skin.getColor("down")), Drawable.class);
        EditorGlobals.buttonHeight = (float)Math.ceil(EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Shear"), "shear", "leftToggle").getPrefHeight());
        float textFieldHeight = new EditorTextField("").getPrefHeight();
        EditorGlobals.rowHeightScale = EditorGlobals.sizeScale = EditorGlobals.buttonHeight / 23.0f;
        EditorGlobals.iconButtonWidth = EditorGlobals.fontSize == 11 ? 28.0f : 30.0f;
        EditorGlobals.buttonPadding = EditorGlobals.fontSize == 11 ? 5.0f : 7.0f;
        BitmapFont defaultFont = EditorGlobals.defaultFont;
        EditorGlobals.lineHeight = defaultFont.getData().capHeight - defaultFont.getData().descent * 2.0f;
        float scrollKnobScale = EditorGlobals.fontSize / 13.0f;
        for (ScrollPaneStyle scrollStyle : EditorGlobals.skin.getAll(ScrollPaneStyle.class).values()) {
            scrollStyle.hScrollKnob.setMinHeight(EditorGlobals.ceilSnap(scrollStyle.hScrollKnob.getMinHeight() * scrollKnobScale));
            scrollStyle.vScrollKnob.setMinWidth(EditorGlobals.ceilSnap(scrollStyle.vScrollKnob.getMinWidth() * scrollKnobScale));
        }
        Drawable selectionRound = EditorGlobals.skin.getDrawable("selection-round");
        selectionRound.setTopHeight(0.0f);
        selectionRound.setRightWidth(0.0f);
        selectionRound.setBottomHeight(0.0f);
        selectionRound.setLeftWidth(0.0f);
        Drawable overRound = EditorGlobals.skin.getDrawable("over-round");
        overRound.setTopHeight(0.0f);
        overRound.setRightWidth(0.0f);
        overRound.setBottomHeight(0.0f);
        overRound.setLeftWidth(0.0f);
        SliderStyle sliderStyle = EditorGlobals.skin.get("default-horizontal", SliderStyle.class);
        sliderStyle.background.setMinHeight(textFieldHeight + 2.0f);
        sliderStyle.knobBefore.setMinHeight(textFieldHeight);
        sliderStyle.disabledKnobBefore.setMinHeight(textFieldHeight + 2.0f);
        sliderStyle = EditorGlobals.skin.get("noTrack", SliderStyle.class);
        sliderStyle.background.setMinHeight(textFieldHeight + 2.0f);
        sliderStyle.knob.setMinHeight(textFieldHeight);
        sliderStyle = EditorGlobals.skin.get("noTrackRoundFill", SliderStyle.class);
        sliderStyle.background.setMinHeight(textFieldHeight - 2.0f);
        sliderStyle.knobBefore.setMinHeight(textFieldHeight - 6.0f);
        sliderStyle.disabledKnobBefore.setMinHeight(textFieldHeight - 6.0f);
        sliderStyle.knob.setMinHeight(textFieldHeight);
        sliderStyle.disabledKnob.setMinHeight(textFieldHeight);
        ListStyle listStyle = EditorGlobals.skin.get("default", ListStyle.class);
        listStyle.selection = EditorGlobals.skin.newDrawable(listStyle.selection);
        listStyle.selection.setTopHeight(-1.0f);
        listStyle.selection.setBottomHeight(1.0f);
        listStyle.selection.setLeftWidth(5.0f);
        listStyle.selection.setRightWidth(5.0f);
        listStyle.over = EditorGlobals.skin.newDrawable("bg-white", com.ownProject.rigflow.editor.ui.theme.UiTheme.OBSIDIAN.hover);
        listStyle.over.setTopHeight(-1.0f);
        listStyle.over.setBottomHeight(2.0f);
        listStyle.over.setLeftWidth(5.0f);
        listStyle.over.setRightWidth(5.0f);
        ImageTextButtonStyle imageTextButtonStyle = EditorGlobals.skin.get("list", ImageTextButtonStyle.class);
        imageTextButtonStyle.down.setTopHeight(0.0f);
        imageTextButtonStyle.down.setBottomHeight(0.0f);
        ScrollPaneStyle listScrollStyle = new ScrollPaneStyle(EditorGlobals.skin.get("small", ScrollPaneStyle.class));
        listScrollStyle.background = EditorGlobals.skin.newDrawable("bg-panel-dark");
        listScrollStyle.background.setTopHeight(6.0f);
        listScrollStyle.background.setBottomHeight(6.0f);
        listScrollStyle.background.setRightWidth(1.0f);
        listScrollStyle.background.setLeftWidth(6.0f);
        EditorGlobals.skin.add("list", listScrollStyle);
        Tree.TreeStyle treeStyle = EditorGlobals.skin.get("itemTree", TreeStyle.class);
        treeStyle.selection = EditorGlobals.skin.newDrawable(treeStyle.selection);
        treeStyle.selection.setTopHeight(0.0f);
        treeStyle.selection.setBottomHeight(0.0f);
        treeStyle.selection.setLeftWidth(5.0f);
        treeStyle.selection.setRightWidth(5.0f);
        treeStyle.over = EditorGlobals.skin.newDrawable(treeStyle.over);
        treeStyle.over.setTopHeight(-1.0f);
        treeStyle.over.setBottomHeight(0.0f);
        treeStyle.over.setLeftWidth(5.0f);
        treeStyle.over.setRightWidth(5.0f);
        SelectBoxStyle selectBoxStyle = EditorGlobals.skin.get("default", SelectBoxStyle.class);
        selectBoxStyle.listStyle.selection = EditorGlobals.skin.newDrawable(selectBoxStyle.listStyle.selection);
        selectBoxStyle.listStyle.selection.setTopHeight(-1.0f);
        selectBoxStyle.listStyle.selection.setBottomHeight(1.0f);
        selectBoxStyle.listStyle.selection.setLeftWidth(5.0f);
        selectBoxStyle.listStyle.selection.setRightWidth(5.0f);
        EditorGlobals.skin.get("icons", SelectBoxStyle.class).listStyle.selection = selectBoxStyle.listStyle.selection;
        EditorGlobals.skin.get("hover", SelectBoxStyle.class).listStyle.selection = selectBoxStyle.listStyle.selection;
        this.padButtonStyle("default", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        this.padButtonStyle("toggle", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        this.padButtonStyle("left", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        this.padButtonStyle("right", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        this.padButtonStyle("leftToggle", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        this.padButtonStyle("rightToggle", TextButtonStyle.class, false, EditorGlobals.buttonPadding, 0.0f, 2.0f);
        ImageTextButtonStyle defaultImageTextStyle = EditorGlobals.skin.get("default", ImageTextButtonStyle.class);
        ImageTextButtonStyle hoverImageTextStyle = EditorGlobals.skin.get("hover", ImageTextButtonStyle.class);
        hoverImageTextStyle.up.setLeftWidth(defaultImageTextStyle.up.getLeftWidth());
        hoverImageTextStyle.up.setRightWidth(defaultImageTextStyle.up.getRightWidth());
        hoverImageTextStyle.up.setTopHeight(defaultImageTextStyle.up.getTopHeight());
        hoverImageTextStyle.up.setBottomHeight(defaultImageTextStyle.up.getBottomHeight());
        this.padButtonStyle("default", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("toggle", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("blank", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("hover", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("hoverToggle", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("left", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("right", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("leftToggle", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle("rightToggle", ImageButtonStyle.class, true, EditorGlobals.buttonPadding, 5.0f, 4.0f);
        this.padButtonStyle(com.ownProject.rigflow.editor.ui.theme.UiStyleNames.BTN_GHOST_ACTION, ImageButtonStyle.class, true, 5.0f, 3.0f, 3.0f);
        Drawable flashDrawable = EditorGlobals.skin.getDrawable("button-default-flash");
        flashDrawable.setLeftWidth(EditorGlobals.buttonPadding);
        flashDrawable.setRightWidth(EditorGlobals.buttonPadding);
        flashDrawable.setTopHeight(0.0f);
        flashDrawable.setBottomHeight(2.0f);
        this.missingTexture = new Texture(EditorGlobals.premultiplyAlpha(new Pixmap(Gdx.files.internal("missing.png"))));
        this.loadingTexture = new Texture(EditorGlobals.premultiplyAlpha(new Pixmap(Gdx.files.internal("loading.png"))));
        this.blankTexture = new Texture(EditorGlobals.premultiplyAlpha(new Pixmap(Gdx.files.internal("blank.png"))));
        EditorGlobals.stage = new Stage(new ScreenViewport(), new LineRenderer(false)) {
            @Override
            public Vector2 screenToStageCoordinates(Vector2 screenCoords) {
                // The editor's older libGDX unprojected screen y one pixel lower (see EditorGlobals.legacyScreenCoords);
                // every scene2d input event and the app's own (height - 1) - y conversions rely on that.
                screenCoords.y += 1.0f;
                super.screenToStageCoordinates(screenCoords);
                screenCoords.x = Math.round(screenCoords.x);
                screenCoords.y = Math.round(screenCoords.y);
                return screenCoords;
            }

            @Override
            public Actor hit(float x, float y, boolean touchable) {
                if (y > this.getHeight() - UiMetrics.TITLE_BAR_HEIGHT) {
                    Vector2 localPoint = titleBarPanel.parentToLocalCoordinates(EditorGlobals.tempVec2(x, y));
                    return titleBarPanel.hit(localPoint.x, localPoint.y, touchable);
                }
                return super.hit(x, y, touchable);
            }

            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Keys.K && EditorGlobals.isCtrlDown() && !EditorGlobals.isShiftDown() && !EditorGlobals.isAltDown()) {
                    toggleCommandPalette();
                    return true;
                }
                if (keycode == Keys.TAB && EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
                    return false;
                }
                boolean handled = super.keyDown(keycode);
                if (keycode == Keys.F1) {
                    return false;
                }
                return handled;
            }
        };
        if (EditorGlobals.commandLine.showTableLines) {
            boolean debugEnabled = true;
            Stage stage = EditorGlobals.stage;
            if (stage.isDebugAll() != debugEnabled) {
                stage.setDebugAll(debugEnabled);
                if (!debugEnabled) {
                    stage.getRoot().setDebug(false, true);
                }
            }
        }
        this.dragAndDrop.setCancelTouchFocus(false);
        this.findAndReplaceDialog = new FindAndReplaceDialog();
        this.importDataDialog = new ImportDataDialog();
        this.rootOverlayTable = new RootOverlayTable();
        Drawable editorBackground = EditorGlobals.skin.getDrawable("bg-editor");
        this.rootOverlayTable.padBottom(editorBackground.getBottomHeight());
        this.rootOverlayTable.padTop(UiMetrics.TITLE_BAR_HEIGHT);
        this.rootOverlayTable.padLeft(editorBackground.getLeftWidth());
        this.rootOverlayTable.padRight(editorBackground.getRightWidth());
        this.editorSplitPane = new EditorSplitPane();
        this.rootOverlayTable.add(this.editorSplitPane).expand().fill().pad(-1.0f);
        this.dotCheckedDrawable = EditorGlobals.skin.getDrawable("button-dot-checked");
        this.dotOverDrawable = EditorGlobals.skin.getDrawable("button-dot-over");
        this.dotUpDrawable = EditorGlobals.skin.getDrawable("button-dot-up");
        this.dotDisabledDrawable = EditorGlobals.skin.getDrawable("button-dot-disabled");
        EditorViewManager.dropHighlight = new ImageWidget(EditorGlobals.skin.newDrawable("bg-paneDrop", highlightColor), Scaling.stretch);
        EditorViewManager.dropHighlight.setTouchable(Touchable.disabled);
        EditorViewManager.tabInsertIndicator = new ImageWidget(EditorGlobals.skin.getDrawable("icon-tabInsert"), Scaling.none);
        EditorViewManager.tabInsertIndicator.setTouchable(Touchable.disabled);
        this.topBar = ViewRegistry.bind(EditorView.editor, new ViewportTopBar());
        this.treePanel = ViewRegistry.bind(EditorView.tree, new TreePanel());
        this.inspectorPanel = ViewRegistry.bind(EditorView.inspector, new InspectorPanel());
        this.dopesheet = ViewRegistry.bind(EditorView.dopesheet, new DopesheetPanel());
        this.dopesheetHeaderBar = ViewRegistry.bind(EditorView.ghosting, new DopesheetHeaderBar());
        this.playbackPanel = ViewRegistry.bind(EditorView.playback, new PlaybackSettingsPanel());
        this.graphControlsPanel = ViewRegistry.bind(EditorView.graph, new GraphControlsPanel());
        this.animationsListPanel = ViewRegistry.bind(EditorView.animations, new AnimationsListPanel());
        this.skinPanel = ViewRegistry.bind(EditorView.skins, new SkinPanel());
        this.weightsPanel = ViewRegistry.bind(EditorView.weights, new WeightsPanel());
        this.timelineSliderContainer = ViewRegistry.bind(EditorView.timeline, new TimelineSliderContainer());
        this.audioPanel = ViewRegistry.bind(EditorView.audio, new AudioPanel());
        ViewRegistry.bind(EditorView.metrics, new MetricsPanel());
        this.viewportContainer = ViewRegistry.bind(EditorView.outline, new ViewportContainer());
        ViewRegistry.bind(EditorView.slotColor, new SlotColorView());
        this.softSelectionPanel = ViewRegistry.bind(EditorView.meshTools, new SoftSelectionPanel());
        this.previewPanel = ViewRegistry.bind(EditorView.preview, new PreviewPanel());
        ViewRegistry.validateAllBound();
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                "rigflow.view.poseLibrary",
                "Pose Library",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                PoseLibraryPanel::new));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                "rigflow.view.rigValidator",
                "Rig Validator",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                RigValidatorPanel::new));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                "rigflow.view.physicsStudio",
                "Physics Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.physics.PhysicsStudioPanel::new));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                "rigflow.view.warpStudio",
                "Warp & Sculpt Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.deform.WarpDeformerStudioPanel::new));
        ViewRegistry.registerMode(new com.ownProject.rigflow.editor.ui.pane.WorkspaceModeDescriptor(
                "puppet",
                "Puppet",
                com.ownProject.rigflow.editor.action.ActionContextFlags.BOTH,
                false));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                "rigflow.view.puppetStudio",
                "Puppet Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.puppet.PuppetStudioPanel::new));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                com.ownProject.rigflow.editor.nla.MotionStudioPanel.VIEW_ID,
                "Motion Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.nla.MotionStudioPanel::new));
        ViewRegistry.registerMode(new com.ownProject.rigflow.editor.ui.pane.WorkspaceModeDescriptor(
                com.ownProject.rigflow.editor.live.LiveStudioPanel.MODE_ID,
                "Live",
                com.ownProject.rigflow.editor.action.ActionContextFlags.BOTH,
                false));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                com.ownProject.rigflow.editor.live.LiveStudioPanel.VIEW_ID,
                "Live Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.live.LiveStudioPanel::new));
        ViewRegistry.registerDynamicView(new WorkspaceViewDescriptor(
                com.ownProject.rigflow.editor.agent.AgentStudioPanel.VIEW_ID,
                "AI Agent / MCP Studio",
                "both",
                com.ownProject.rigflow.editor.hotkey.HotkeyCategory.tools,
                com.ownProject.rigflow.editor.agent.AgentStudioPanel::new));
        InspectorSectionRegistry.register(new InspectorSection(
                "rigflow.motion.easing",
                "Motion & Easing",
                5,
                sel -> sel != null && EditorGlobals.editor != null && EditorGlobals.editor.animateMode,
                sel -> new InspectorEasingCard()));
        InspectorSectionRegistry.register(new InspectorSection(
                "rigflow.physics.spring",
                "2D Spring Physics",
                12,
                sel -> sel instanceof com.ownProject.rigflow.editor.model.BoneModel,
                sel -> new com.ownProject.rigflow.editor.physics.InspectorPhysicsCard((com.ownProject.rigflow.editor.model.BoneModel) sel)));
        InspectorSectionRegistry.register(new InspectorSection(
                "rigflow.compositing.slot",
                "Masks & Blending",
                14,
                sel -> sel instanceof com.ownProject.rigflow.editor.model.SlotModel,
                sel -> new com.ownProject.rigflow.editor.compositing.InspectorCompositingCard((com.ownProject.rigflow.editor.model.SlotModel) sel)));
        com.ownProject.rigflow.editor.model.ModelUiBridge.setPort(new EditorUiModelAdapter(this));
        UndoManager.setRefreshListener(new EditorUndoRefreshAdapter(this));
        this.titleBarPanel = new TitleBarPanel();
        this.mainToolbar = this.topBar.toolbar;
        this.statusBarPanel = new StatusBarPanel(this.topBar);
        this.mainMenu = new MainMenu();
        this.imagePreviewTooltip = new ImagePreviewTooltip();
        MeshEditMode.meshEditDialog = new MeshEditDialog(this.treePanel.propertyPanels.meshAttachmentPanel.editMeshButton);
        this.tooltipIconStyles[AnimationKeyStateManager.STATE_MODIFIED - 1] = EditorGlobals.skin.get("keyEdit", ImageButtonStyle.class);
        this.tooltipIconStyles[AnimationKeyStateManager.STATE_KEYED - 1] = EditorGlobals.skin.get("keySet", ImageButtonStyle.class);
        this.tooltipIconStyles[AnimationKeyStateManager.STATE_UNCHANGED - 1] = EditorGlobals.skin.get("keyNone", ImageButtonStyle.class);
        this.keyLeftStyles[AnimationKeyStateManager.STATE_MODIFIED - 1] = EditorGlobals.skin.get("keyLeftEdit", ImageButtonStyle.class);
        this.keyLeftStyles[AnimationKeyStateManager.STATE_KEYED - 1] = EditorGlobals.skin.get("keyLeftSet", ImageButtonStyle.class);
        this.keyLeftStyles[AnimationKeyStateManager.STATE_UNCHANGED - 1] = EditorGlobals.skin.get("keyLeftNone", ImageButtonStyle.class);
        this.arrowTooltipTable = new ArrowTooltipTable("modeTooptip", EditorGlobals.localize("Click to change to animate mode."), this.topBar.setupButton, true, (int)this.topBar.setupButton.getPrefWidth() + 6, 2);
        this.menuTooltip = new ArrowTooltipTable("menuTooptip", EditorGlobals.localize("Click to access the Rigflow menu."), this.titleBarPanel.logoImage, true, (int)this.titleBarPanel.logoImage.getPrefWidth() + 10, -2);
        this.rootOverlayTable.row();
        this.rootOverlayTable.add(this.statusBarPanel).growX().height(UiMetrics.STATUS_BAR_HEIGHT).padLeft(-1.0f).padRight(-1.0f).padBottom(-1.0f);
        EditorGlobals.stage.addActor(this.rootOverlayTable);
        this.rootOverlayTable.setFillParent(true);
        this.applyPaneLayout();
        TitleBarContainer titleBarContainer = new TitleBarContainer(this.titleBarPanel);
        titleBarContainer.setBackground(EditorGlobals.skin.getDrawable("bg-editor"));
        titleBarContainer.setFillParent(true);
        titleBarContainer.top().fillX().height(UiMetrics.TITLE_BAR_HEIGHT);
        EditorGlobals.stage.addActor(titleBarContainer);
        EditorGlobals.stage.getRoot().addCaptureListener(new UiHitInputListener(this));
        EditorGlobals.stage.getRoot().addListener(new EscapeTabFocusListener(this));
        EditorGlobals.stage.getRoot().addListener(new TextFieldFocusListener(this));
        this.editorSplitPane.addListener(new EventListener() {
            @Override
            public boolean handle(Event event) {
                if (!(event instanceof PaneEvent)) {
                    return false;
                }
                PaneEvent paneEvent = (PaneEvent)event;
                if (paneEvent.type == PaneEventType.CLOSE) {
                    EditorPane editorPane = (EditorPane)paneEvent.getTarget();
                    if (editorPane.tabs.size > 1) {
                        PaneTabButton activeTab = editorPane.getActiveTab();
                        if (activeTab != null) {
                            EditorView closingView = EditorView.findByName(activeTab.getName());
                            if (closingView == EditorView.weights
                                    && EditorGlobals.ui.weightsPanel.hasAttachment()
                                    && EditorGlobals.editor.selectionMgr.selectionBox == EditorGlobals.actions.weightsTool) {
                                EditorGlobals.editor.selectionMgr.clearSelection();
                            }
                            editorPane.removeTab(activeTab);
                            EditorGlobals.editor.prefsPanes.save();
                            if (closingView == EditorView.inspector && EditorGlobals.tree != null) {
                                EditorGlobals.tree.syncPropertyHosting();
                            }
                        }
                        return true;
                    }
                    EditorViewManager.minimizeView(editorPane.getActiveTab().getName(), true);
                } else if (paneEvent.type == PaneEventType.MINIMIZE) {
                    EditorPane editorPane = (EditorPane)paneEvent.getTarget();
                    EditorViewManager.minimizeView(editorPane.getActiveTab().getName(), false);
                } else {
                    EditorGlobals.editor.prefsPanes.save();
                }
                return true;
            }
        });
        this.rootOverlayTable.validate();
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                rootOverlayTable.validate();
                topBar.viewportZoomPanel.zoomResetButton.toggle();
                topBar.viewportZoomPanel.startZoom = topBar.viewportZoomPanel.targetZoom;
                topBar.viewportZoomPanel.zoomAnimTime = 0.0f;
                topBar.viewportZoomPanel.zoomToCursor = false;
                EditorGlobals.stage.act(99999.0f);
                scheduleAutoBackup();
            }
        });
        new WelcomeScreen();
    }

    private void padButtonStyle(String styleName, Class<? extends ButtonStyle> styleClass, boolean copyDrawables, float sidePad, float topPad, float bottomPad) {
        ButtonStyle buttonStyle = EditorGlobals.skin.get(styleName, styleClass);
        if (copyDrawables) {
            buttonStyle.up = EditorGlobals.skin.newDrawable(buttonStyle.up);
        }
        buttonStyle.up.setLeftWidth(sidePad);
        buttonStyle.up.setRightWidth(sidePad);
        buttonStyle.up.setTopHeight(topPad);
        buttonStyle.up.setBottomHeight(bottomPad);
        if (buttonStyle.down != null) {
            if (copyDrawables) {
                buttonStyle.down = EditorGlobals.skin.newDrawable(buttonStyle.down);
            }
            buttonStyle.down.setLeftWidth(sidePad);
            buttonStyle.down.setRightWidth(sidePad);
            buttonStyle.down.setTopHeight(topPad);
            buttonStyle.down.setBottomHeight(bottomPad);
        }
        if (buttonStyle.over != null) {
            if (copyDrawables) {
                buttonStyle.over = EditorGlobals.skin.newDrawable(buttonStyle.over);
            }
            buttonStyle.over.setLeftWidth(sidePad);
            buttonStyle.over.setRightWidth(sidePad);
            buttonStyle.over.setTopHeight(topPad);
            buttonStyle.over.setBottomHeight(bottomPad);
        }
        if (buttonStyle.checked != null) {
            if (copyDrawables) {
                buttonStyle.checked = EditorGlobals.skin.newDrawable(buttonStyle.checked);
            }
            buttonStyle.checked.setLeftWidth(sidePad);
            buttonStyle.checked.setRightWidth(sidePad);
            buttonStyle.checked.setTopHeight(topPad);
            buttonStyle.checked.setBottomHeight(bottomPad);
        }
        if (buttonStyle.disabled != null) {
            if (copyDrawables) {
                buttonStyle.disabled = EditorGlobals.skin.newDrawable(buttonStyle.disabled);
            }
            buttonStyle.disabled.setLeftWidth(sidePad);
            buttonStyle.disabled.setRightWidth(sidePad);
            buttonStyle.disabled.setTopHeight(topPad);
            buttonStyle.disabled.setBottomHeight(bottomPad);
        }
    }

    private void finishPaneActions() {
        EditorView[] views = EditorView.allViews;
        int viewCount = EditorView.allViews.length;
        for (int j = 0; j < viewCount; ++j) {
            EditorView editorView = views[j];
            EditorPane pane = editorView.getPane();
            if (pane == null) continue;
            EditorGlobals.finishActions(pane);
        }
        EditorGlobals.finishActions(this.editorSplitPane);
    }

    private void applyPaneLayout() {
        SplitSave splitSave = EditorGlobals.editor.animateMode ? EditorGlobals.editor.prefsPanes.panesAnimate : EditorGlobals.editor.prefsPanes.panesSetup;
        if (splitSave != null) {
            try {
                splitSave.applyToSplit(this.editorSplitPane);
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Unable to apply view layout.", e);
                if (EditorGlobals.editor.animateMode) {
                    EditorGlobals.editor.prefsPanes.panesAnimate = null;
                } else {
                    EditorGlobals.editor.prefsPanes.panesSetup = null;
                }
                EditorGlobals.editor.prefsPanes.save();
                splitSave = null;
            }
        }
        if (splitSave == null) {
            StudioLayoutBuilder.applyPresetLayout(
                    this.editorSplitPane,
                    this.topBar,
                    this.treePanel,
                    this.inspectorPanel,
                    this.dopesheet,
                    EditorGlobals.editor.animateMode,
                    this.currentLayoutPreset);
        }
        this.titleBarPanel.titleWidgetGroup.clear();
        Array<EditorPane> minimizedPanes = new Array<>();
        this.editorSplitPane.collectMinimizedPanes(minimizedPanes);
        for (EditorPane minimizedPane : minimizedPanes) {
            this.titleBarPanel.titleWidgetGroup.addActorAt(0, new MinimizedPanesBar(minimizedPane));
        }
        this.titleBarPanel.rebuildViewsMenu();
        this.refreshDockTabAccents();
        if (this.treePanel != null) {
            this.treePanel.syncPropertyHosting();
        }
    }

    public void applyWorkspacePreset(WorkspaceLayoutPreset preset) {
        WorkspaceLayoutPreset resolved = preset == null ? WorkspaceLayoutPreset.STUDIO_3COL : preset;
        this.currentLayoutPreset = resolved;
        if (EditorGlobals.editor != null && EditorGlobals.editor.prefsPanes != null) {
            if (EditorGlobals.editor.animateMode) {
                EditorGlobals.editor.prefsPanes.panesAnimate = null;
            } else {
                EditorGlobals.editor.prefsPanes.panesSetup = null;
            }
        }
        this.applyPaneLayout();
        this.editorSplitPane.validate();
        if (EditorGlobals.editor != null && EditorGlobals.editor.prefsPanes != null) {
            EditorGlobals.editor.prefsPanes.save();
        }
        StudioEventBus.publish(new StudioEvent.LayoutPresetApplied(resolved));
    }

    public void toggleCommandPalette() {
        if (this.titleBarPanel != null) {
            this.titleBarPanel.closeAllHeaderMenus();
        }
        if (this.commandPaletteDialog != null && this.commandPaletteDialog.getStage() != null && !this.commandPaletteDialog.hiding) {
            this.commandPaletteDialog.hide();
            return;
        }
        if (!this.hasNoOpenDialog()) {
            return;
        }
        if (this.commandPaletteDialog == null) {
            this.commandPaletteDialog = new CommandPaletteDialog();
        }
        this.commandPaletteDialog.openPalette();
    }

    public void refreshDockTabAccents() {
        boolean animateMode = EditorGlobals.editor != null && EditorGlobals.editor.animateMode;
        for (EditorView view : EditorView.allViews) {
            EditorPane pane = view.getPane();
            if (pane == null) continue;
            for (PaneTabButton tab : pane.tabs) {
                tab.refreshModeAccent(animateMode);
            }
        }
    }

    public boolean hasNoOpenDialog() {
        return this.getTopDialog() == null;
    }

    public boolean isDialogOpen() {
        if (this.mainMenu.hasParent()) {
            return true;
        }
        if (this.welcomeScreen.showing) {
            return true;
        }
        return this.getTopDialog() != null;
    }

    public EditorDialog getTopDialog() {
        SnapshotArray<Actor> children = EditorGlobals.stage.getRoot().getChildren();
        for (int j = children.size - 1; j >= 0; --j) {
            if (!(children.get(j) instanceof EditorDialog)) continue;
            EditorDialog dialog = (EditorDialog)children.get(j);
            if (dialog.hiding) continue;
            return dialog;
        }
        return null;
    }

    public void enterAnimateMode() {
        if (!this.topBar.setupButton.isChecked()) {
            this.topBar.setupButton.setChecked(true);
            return;
        }
        this.titleBarPanel.closeAllHeaderMenus();
        this.titleBarPanel.hoverSelectBox.iconSelectBoxScrollPane.hidePopup();
        UndoManager.beginGroup();
        this.finishPaneActions();
        EditorGlobals.editor.prefsPanes.save();
        this.resetStageInput();
        this.arrowTooltipTable.hide(true);
        EditorGlobals.editor.cancelMode();
        Vector2 savedViewSize = EditorViewManager.getViewportCenter();
        if (this.floatingDialog != null) {
            this.lastFloatingDialog = this.floatingDialog;
            this.floatingDialog.closeDialog();
        }
        if (this.pendingFloatingDialog != null) {
            this.pendingFloatingDialog.openDialog();
            this.pendingFloatingDialog = null;
        }
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int index = 0; index < skeletonCount; ++index) {
            EditorGlobals.editor.project.skeletons.get(index).updateBounds();
        }
        EditorGlobals.editor.animateMode = true;
        EditorGlobals.editor.dopesheetFocused = false;
        EditorGlobals.editor.project.nonessential = true;
        this.topBar.setupButton.setStyle(EditorGlobals.skin.get("animateMode", ImageTextButtonStyle.class));
        this.topBar.setupButton.setText(EditorGlobals.localize("ANIMATE"));
        this.topBar.setupButton.setName("animatemode");
        this.mainToolbar.createButton.setDisabled(true);
        skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int index = 0; index < skeletonCount; ++index) {
            SkeletonModel skel = EditorGlobals.editor.project.skeletons.get(index);
            skel.setToSetupPose();
        }
        EditorGlobals.editor.applyAnimations(true);
        this.treePanel.rebuildAllTrees(false);
        if (EditorGlobals.actions.currentTool == EditorGlobals.actions.createTool) {
            EditorGlobals.actions.setTool(EditorGlobals.actions.previousTool);
        }
        if (EditorGlobals.editor.selectionMgr.selected.notEmpty()) {
            Object firstSelected = EditorGlobals.editor.selectionMgr.selected.orderedItems().first();
            if (firstSelected instanceof AttachmentModel && !(firstSelected instanceof VertexAttachmentModel)) {
                EditorGlobals.editor.selectionMgr.clearSelection();
            }
        }
        for (Action action : this.rootOverlayTable.getActions()) {
            if (!(action instanceof TemporalAction)) continue;
            ((TemporalAction)action).finish();
        }
        EditorGlobals.editor.activeAnimationsDirty = true;
        this.applyPaneLayout();
        this.refreshDockTabAccents();
        if (this.mainToolbar != null && this.mainToolbar.optionsButton != null) {
            this.mainToolbar.optionsButton.setChecked(false);
        }
        if (this.statusBarPanel != null) {
            this.statusBarPanel.refreshToolAndAxis();
        }
        StudioEventBus.publish(new StudioEvent.ModeChanged(true));
        EditorViewManager.animateCameraOffset(savedViewSize);
    }

    public void enterSetupMode() {
        if (this.topBar.setupButton.isChecked()) {
            this.topBar.setupButton.setChecked(false);
            return;
        }
        this.titleBarPanel.closeAllHeaderMenus();
        this.titleBarPanel.hoverSelectBox.iconSelectBoxScrollPane.hidePopup();
        UndoManager.beginGroup();
        this.finishPaneActions();
        EditorGlobals.editor.prefsPanes.save();
        this.resetStageInput();
        EditorGlobals.editor.cancelMode();
        Vector2 savedViewSize = EditorViewManager.getViewportCenter();
        if (this.floatingDialog != null) {
            this.pendingFloatingDialog = this.floatingDialog;
            this.floatingDialog.closeDialog();
        }
        if (this.lastFloatingDialog != null) {
            this.lastFloatingDialog.openDialog();
            this.lastFloatingDialog = null;
        }
        EditorGlobals.editor.animateMode = false;
        EditorGlobals.editor.dopesheetFocused = false;
        EditorGlobals.editor.project.nonessential = false;
        this.topBar.setupButton.setStyle(EditorGlobals.skin.get("setupMode", ImageTextButtonStyle.class));
        this.topBar.setupButton.setText(EditorGlobals.localize("SETUP"));
        this.topBar.setupButton.setName("setupmode");
        boolean createDisabled = false;
        ImageTextButton createButton = this.mainToolbar.createButton;
        this.mainToolbar.createButton.setDisabled(createDisabled);
        this.treePanel.rebuildAllTrees(true);
        for (Action action : this.rootOverlayTable.getActions()) {
            if (!(action instanceof TemporalAction)) continue;
            ((TemporalAction)action).finish();
        }
        this.applyPaneLayout();
        this.refreshDockTabAccents();
        if (this.mainToolbar != null && this.mainToolbar.optionsButton != null) {
            this.mainToolbar.optionsButton.setChecked(false);
        }
        if (this.statusBarPanel != null) {
            this.statusBarPanel.refreshToolAndAxis();
        }
        StudioEventBus.publish(new StudioEvent.ModeChanged(false));
        EditorViewManager.animateCameraOffset(savedViewSize);
    }

    public void resetStageInput() {
        EditorGlobals.stage.touchDown(Integer.MIN_VALUE, Integer.MIN_VALUE, 0, Input.Buttons.LEFT);
        EditorGlobals.stage.touchUp(Integer.MIN_VALUE, Integer.MIN_VALUE, 0, Input.Buttons.LEFT);
    }

    public MessageDetailsDialog showInfoDialog(String title, String message) {
        return this.showMessageDialog(title, message, false, null);
    }

    public MessageDetailsDialog showCenteredInfoDialog(String title, String message, EditorDialog editorDialog) {
        float dialogX = editorDialog.getX();
        float dialogY = editorDialog.getY();
        MessageDetailsDialog dialog = this.showMessageDialog(title, message, false, editorDialog == null ? null : new ShowDialogAtPositionTask(editorDialog, dialogX, dialogY));
        if (editorDialog != null) {
            dialog.setPosition(editorDialog.getX() + Math.round((editorDialog.getWidth() - dialog.getWidth()) / 2.0f), editorDialog.getY() + Math.round((editorDialog.getHeight() - dialog.getHeight()) / 2.0f));
        }
        return dialog;
    }

    public MessageDetailsDialog showMessageDialog(String title, String message, boolean isError, Runnable runnable) {
        CallbackMessageDialog dialog = null;
        if (!message.contains("\n\n")) {
            message = message.replaceAll("(?<!\\n)\\n(?!\\n)", " ");
        }
        dialog = new CallbackMessageDialog(title, "", message, false, isError, runnable);
        dialog.show(EditorGlobals.stage);
        return dialog;
    }

    public MessageDetailsDialog showErrorDialog(String title, String message) {
        return this.showMessageDialog(title, message, true, null);
    }

    public void runWithProgressDialog(String title, String message, boolean instant, boolean dimsBackground, Runnable runnable) {
        ProgressActionDialog actionDialog = new ProgressActionDialog(this, title, false, runnable, instant);
        actionDialog.savePosition = false;
        actionDialog.dimsBackground = dimsBackground;
        actionDialog.addListener(new InputListener() {
            @Override
            public boolean handle(Event event) {
                if (!(event instanceof InputEvent)) {
                    return false;
                }
                event.stop();
                return true;
            }
        });
        actionDialog.getCell(actionDialog.getContentTable()).expand().fill();
        actionDialog.getContentTable().add(message).padTop(3.0f);
        if (instant) {
            actionDialog.animateTitle = false;
        }
        boolean wasWelcomeShowing = this.welcomeScreen.showing;
        this.welcomeScreen.showing = false;
        actionDialog.show(EditorGlobals.stage);
        this.welcomeScreen.showing = wasWelcomeShowing;
        if (!EditorGlobals.advancedPrefs.animations) {
            actionDialog.addAction(Actions.sequence(Actions.delay(0.0f), new Action() {
                @Override
                public boolean act(float delta) {
                    welcomeScreen.hideWelcome(false, null);
                    runnable.run();
                    actionDialog.hide();
                    return true;
                }
            }));
        }
    }

    public void showHotkeyPopup(HotkeyBinding hotkeyBinding) {
        if (this.hotkeyPopupMode == 0) {
            return;
        }
        if (this.activeToastTable != null && this.activeToastTable.hasParent()) {
            this.activeToastTable.remove();
        }
        this.activeToastTable = new Table();
        this.activeToastTable.setBackground(EditorGlobals.skin.getDrawable("bg-showKey"));
        this.activeToastTable.pad(4.0f, 7.0f, 4.0f, 1.0f);
        if (this.hotkeyPopupMode == 1 && (hotkeyBinding.ctrl || hotkeyBinding.alt)) {
            this.activeToastTable.add(new Label(hotkeyBinding.editorAction.name + ": ", EditorGlobals.skin, "title", "white"));
            Table table = new Table().padLeft(2.0f);
            table.defaults().left();
            table.add(new Label(hotkeyBinding.toDisplayString(false), EditorGlobals.skin, "title", "white")).padRight(8.0f);
            table.add(new ImageWidget(EditorGlobals.skin.getDrawable("icon-windowsLinux"))).row();
            table.add(new Label(hotkeyBinding.toDisplayString(true), EditorGlobals.skin, "title", "white")).padRight(8.0f);
            table.add(new ImageWidget(EditorGlobals.skin.getDrawable("icon-mac")));
            this.activeToastTable.add(table).padBottom(-3.0f);
        } else {
            this.activeToastTable.add(new Label(hotkeyBinding.toString(), EditorGlobals.skin, "title", "white")).padBottom(2.0f).padRight(6.0f).padTop(4.0f);
        }
        this.activeToastTable.pack();
        this.activeToastTable.setPosition(Math.round(EditorGlobals.stage.getWidth() / 2.0f - this.activeToastTable.getWidth() / 2.0f), 116.0f);
        EditorGlobals.stage.addActor(this.activeToastTable);
        this.activeToastTable.getColor().a = 0.0f;
        float fadeDuration = EditorGlobals.advancedPrefs.animations ? 0.25f : 0.1f;
        AlphaAction alphaAction = Actions.alpha(1.0f, fadeDuration, null);
        fadeDuration = EditorGlobals.advancedPrefs.animations ? 0.5f : 0.1f;
        this.activeToastTable.addAction(Actions.sequence(alphaAction, Actions.delay(2.0f), Actions.alpha(0.0f, fadeDuration, null), Actions.removeActor()));
    }

    public Table showToast(String string) {
        return this.topBar.showToast(string, false);
    }

    public Table showStickyToast(String string) {
        return this.topBar.showToast(string, true);
    }

    public void updateToolbar() {
        this.mainToolbar.refreshTransformFields();
        if (this.inspectorPanel != null) {
            this.inspectorPanel.refreshTransformCard();
        }
        this.dopesheet.dopesheet.refresh();
        this.topBar.updateStatusLabel();
        EditorGlobals.editor.selectionMgr.selectionBox.onVertexSelectionChanged();
    }

    public void toggleSelectedVisibility() {
        Array<Object> targets = new Array<>();
        Array<ItemTreeNode> targetNodes = new Array<>();
        if (this.treePanel.uiSelection.notEmpty()) {
            for (ItemTreeNode node : this.treePanel.uiSelection.items()) {
                Object value = node.getValue();
                if (value instanceof AttachmentModel) {
                    AttachmentModel item = (AttachmentModel)value;
                    if (item.hasSkinPlaceholder()) {
                        value = item.skinPlaceholder;
                    }
                    if (targets.contains(value, true)) continue;
                }
                targets.add(value);
                targetNodes.add(node);
            }
        } else {
            Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                Object value = objectArray[j];
                if (value instanceof AttachmentModel) {
                    AttachmentModel otherAttachment = (AttachmentModel)value;
                    if (otherAttachment.hasSkinPlaceholder()) {
                        value = otherAttachment.skinPlaceholder;
                    }
                    if (targets.contains(value, true)) continue;
                }
                targets.add(value);
                targetNodes.add(null);
            }
        }
        for (int index = 0; index < targets.size; ++index) {
            Object target = targets.get(index);
            if (!(target instanceof AttachmentModel)) continue;
            SlotModel slot = ((AttachmentModel)target).slot;
            for (int j = targets.size - 1; j > index; --j) {
                Object value = targets.get(j);
                if (!(value instanceof AttachmentModel) || slot != ((AttachmentModel)value).slot) continue;
                targets.removeIndex(j);
                targetNodes.removeIndex(j);
            }
        }
        int lastIndex = targets.size - 1;
        for (int index = 0; index <= lastIndex; ++index) {
            this.toggleVisibility(targets.get(index), targetNodes.get(index), index == lastIndex);
        }
        EditorGlobals.editor.cancelMode();
        this.treePanel.refreshTree();
    }

    public void toggleVisibility(Object target, ItemTreeNode node, boolean refreshTree) {
        SkeletonModel skeleton = EditorGlobals.findParentSkeleton(node);
        if (skeleton == null) {
            skeleton = EditorGlobals.getActiveSkeleton(target);
        }
        if (skeleton == null) {
            EditorGlobals.logDebug("Skeleton is null! UI#toggleVisibility");
            return;
        }
        if (target instanceof SkeletonModel) {
            UndoManager.record(target);
            skeleton.visible = !skeleton.visible;
            if (skeleton.visible) {
                if (skeleton.imagesNode.fileHandle == null) {
                    skeleton.imagesNode.reloadAndWait(150, 250);
                }
                if (skeleton.audioNode.fileHandle == null) {
                    skeleton.audioNode.reloadAndWait(150, 250);
                }
            } else {
                skeleton.unloadFileItems();
            }
            EditorGlobals.editor.activeAnimationsDirty = true;
            if (EditorGlobals.editor.animateMode) {
                AnimationModel activeAnimation = skeleton.getSelectedAnimation(true);
                if (activeAnimation != null) {
                    EditorGlobals.editor.applyAnimation(activeAnimation, false, 0.0f, true);
                }
            }
            if (refreshTree) {
                this.treePanel.rebuildSkeletonTree(skeleton, true, true);
            }
            EditorGlobals.editor.invalidateActiveSkeleton();
            EditorGlobals.editor.invalidateActiveSkinSkeleton();
            if (refreshTree) {
                this.dopesheet.dopesheet.itemList.rebuildRows();
                this.dopesheet.updateFrameFields();
            }
        } else if (target instanceof BoneModel) {
            BoneModel bone = (BoneModel)target;
            UndoManager.record(bone);
            bone.visible = !bone.visible;
            if (refreshTree) {
                this.treePanel.rebuildSkeletonTree(skeleton, true, true);
                this.dopesheet.dopesheet.itemList.rebuildRows();
            }
        } else if (target instanceof AttachmentModel) {
            AttachmentModel attachment = (AttachmentModel)target;
            AttachmentModel activeAttachment = attachment.slot.getCurrentAttachment();
            boolean shouldSelect;
            if (activeAttachment == null) {
                shouldSelect = !attachment.isCurrentAttachment();
            } else {
                ItemTreeNode activeNode = EditorGlobals.selectionHistory.findNode(activeAttachment);
                shouldSelect = node != null && this.treePanel.uiSelection.items().size == 1 && activeNode != null && this.treePanel.uiSelection.contains(activeNode);
            }
            attachment.slot.setCurrentAttachment(!attachment.isCurrentAttachment() ? attachment : null, true);
            if (shouldSelect && attachment.isCurrentAttachment()) {
                this.treePanel.selectItem(attachment, true);
            }
            this.treePanel.rebuildSkeletonTree(attachment.getActiveSkeleton(), true, true);
            AnimationKeyStateManager.scheduleAutoKey(true);
            if (node != null) {
                AnimationKeyStateManager.refreshNodeKeyState((ItemTreeNode)node.getParent());
            }
            this.assetManager.update(150);
            if (EditorGlobals.editor.animateMode && attachment.isCurrentAttachment()) {
                AnimationModel selectedAnimation = attachment.getActiveSkeleton().getSelectedAnimation(true);
                if (selectedAnimation != null) {
                    if (attachment.isSkinPlaceholder()) {
                        attachment = ((SkinPlaceholderModel)attachment).getSkinAttachment();
                    }
                    if (attachment instanceof VertexAttachmentModel) {
                        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                        vertexAttachmentModel.weights.floatItems.size = 0;
                        vertexAttachmentModel.weights.floatItems.addAll(AnimationKeyStateManager.computeDeformedVertices(vertexAttachmentModel, selectedAnimation, this.dopesheet.dopesheet.timeline.currentFrame));
                    }
                }
            }
        } else if (target instanceof SlotModel) {
            SlotModel slot = (SlotModel)target;
            UndoManager.record(target);
            slot.visible = !slot.visible;
            if (refreshTree) {
                this.treePanel.rebuildSkeletonTree(slot.skeleton, true, true);
            }
        } else if (target instanceof DrawOrderEntryModel) {
            DrawOrderEntryModel drawOrderEntryModel = (DrawOrderEntryModel)target;
            SlotModel partSlot = drawOrderEntryModel.slotModel;
            UndoManager.record(partSlot);
            partSlot.visible = !partSlot.visible;
            if (refreshTree) {
                SkeletonModel activeSkeleton = drawOrderEntryModel.getActiveSkeleton();
                this.treePanel.rebuildSkeletonTree(activeSkeleton, true, true);
            }
        } else if (target instanceof EventModel) {
            EventModel event = (EventModel)target;
            event.setExportEnabled(!event.exportEnabled);
            if (refreshTree) {
                this.treePanel.rebuildSkeletonTree(event.skeleton, true, true);
            }
            EditorGlobals.editor.activeAnimationsDirty = true;
        } else if (target instanceof AnimationModel) {
            AnimationModel animation = (AnimationModel)target;
            UndoManager.record(target);
            AnimationModel selectedAnimation = animation.skeleton.getSelectedAnimation(true);
            if (selectedAnimation != null) {
                if (EditorGlobals.editor.animationBackHistory.size > 50) {
                    EditorGlobals.editor.animationBackHistory.removeIndex(0);
                }
                EditorGlobals.editor.animationBackHistory.add(selectedAnimation);
            }
            EditorGlobals.editor.animationForwardHistory.clear();
            animation.setSelected(!animation.selected);
            this.refreshAfterAnimationChange(animation);
        } else if (target instanceof SkinModel) {
            SkinModel skin = (SkinModel)target;
            SkinModel skeletonSkin = skin.skeleton.skin;
            if (skeletonSkin != null) {
                if (EditorGlobals.editor.skinBackHistory.size > 50) {
                    EditorGlobals.editor.skinBackHistory.removeIndex(0);
                }
                EditorGlobals.editor.skinBackHistory.add(skeletonSkin);
            }
            EditorGlobals.editor.skinForwardHistory.clear();
            skin.skeleton.setSkinActive(skin, skin != skin.skeleton.skin, true);
            this.refreshAfterSkinChange(skin);
        }
    }

    public void refreshAfterSkinChange(SkinModel skinModel) {
        AnimationModel selectedAnimation = skinModel.skeleton.getSelectedAnimation(false);
        if (selectedAnimation != null) {
            selectedAnimation.rebuildAnimation();
        }
        EditorGlobals.editor.updateSkeleton(skinModel.skeleton);
        this.treePanel.rebuildSkeletonTree(skinModel.skeleton, true, true);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.actions.onSelectionChanged();
        this.assetManager.update(350);
    }

    public void refreshAfterAnimationChange(AnimationModel animation) {
        for (TimelineGroupModel timelineGroup : animation.timelineGroups) {
            timelineGroup.refreshTimeline();
        }
        EditorGlobals.editor.activeAnimationsDirty = true;
        EditorGlobals.editor.audioManager.stop();
        this.dopesheet.dopesheet.timeline.setCurrentFrame(0.0f);
        this.treePanel.rebuildSkeletonTree(animation.skeleton, true, true);
        this.dopesheet.dopesheet.itemList.rebuildRows();
        this.dopesheet.dopesheet.refresh();
        this.dopesheet.updateFrameFields();
        this.mainToolbar.refreshTransformFields();
        if (!animation.selected) {
            animation.skeleton.setToSetupPose();
        }
        EditorGlobals.editor.updateSkeleton(animation.skeleton);
        this.assetManager.update(350);
        if (this.previewPanel.playCurrentAnimationCheckBox.isChecked()) {
            this.previewPanel.previewTrackControls.playCurrentAnimation(animation.skeleton);
        }
        Gdx.app.postRunnable(new UpdateRepeatButtonTask());
    }

    public void markFolderTreesDirty(TreeFolderModel treeFolderModel) {
        TreeFolderModel rootFolder = treeFolderModel.getRoot();
        if (rootFolder == treeFolderModel.skeleton.animationsRoot) {
            EditorGlobals.ui.markAnimationTreesDirty(treeFolderModel.skeleton);
        } else if (rootFolder == treeFolderModel.skeleton.skinsRoot) {
            EditorGlobals.ui.markSkinTreesDirty(treeFolderModel.skeleton);
        }
    }

    public void markAnimationTreesDirty(SkeletonModel skeletonModel) {
        ItemTree itemTree = this.animationsListPanel.itemTree;
        if (itemTree.rootFolder == skeletonModel.animationsRoot) {
            this.animationsListPanel.itemTree.needsRebuild = true;
        }
        itemTree = this.previewPanel.previewTrackControls.animationTree;
        if (itemTree.rootFolder == skeletonModel.animationsRoot) {
            this.previewPanel.previewTrackControls.animationTree.needsRebuild = true;
        }
    }

    public void markSkinTreesDirty(SkeletonModel skeletonModel) {
        SkinTree skinTree = this.skinPanel.skinTree;
        if (skinTree.rootFolder == skeletonModel.skinsRoot) {
            this.skinPanel.skinTree.needsRebuild = true;
        }
        skinTree = this.skinPanel.pinnedSkinTree;
        if (skinTree.rootFolder == skeletonModel.pinnedSkinsRoot) {
            this.skinPanel.pinnedSkinTree.needsRebuild = true;
        }
    }

    public void startRename(SkeletonModel skeletonModel, Object item) {
        if (item instanceof DrawOrderEntryModel) {
            item = ((DrawOrderEntryModel)item).slotModel;
        }
        TreePropertyPanels propertyPanels = this.treePanel.propertyPanels;
        if (item == skeletonModel.eventsNode) {
            propertyPanels.eventsPanel.eventSelectBox.setSelected(EditorGlobals.localize("Event"));
        } else if (item == skeletonModel.animationsNode) {
            propertyPanels.animationsPanel.animationSelectBox.setSelected(EditorGlobals.localize("Animation"));
        } else if (item == skeletonModel.skinsNode) {
            propertyPanels.skinsPanel.skinSelectBox.setSelected(EditorGlobals.localize("Skin"));
        } else if (item instanceof BoneModel) {
            propertyPanels.boneEditPanel.setBone((BoneModel)item, null);
            propertyPanels.boneEditPanel.renameButton.toggle();
        } else if (item instanceof AnimationModel) {
            propertyPanels.animationPropertyPanel.setAnimationModel((AnimationModel)item);
            propertyPanels.animationPropertyPanel.renameButton.toggle();
        } else if (item instanceof SkeletonModel) {
            propertyPanels.skeletonPropertyPanel.setSkeletonModel((SkeletonModel)item);
            propertyPanels.skeletonPropertyPanel.renameButton.toggle();
        } else if (item instanceof SlotModel) {
            propertyPanels.slotEditPanel.showSlot((SlotModel)item, false);
            propertyPanels.slotEditPanel.renameButton.toggle();
        } else if (item instanceof SkinModel) {
            propertyPanels.skinPropertyPanel.showSkin((SkinModel)item, false);
            propertyPanels.skinPropertyPanel.renameButton.toggle();
        } else if (item instanceof EventModel) {
            propertyPanels.eventEditPanel.setEvent((EventModel)item);
            propertyPanels.eventEditPanel.renameButton.toggle();
        } else if (item instanceof IkConstraintModel) {
            IkConstraintModel ikConstraintModel = (IkConstraintModel)item;
            if (ikConstraintModel.bones.size == 1) {
                propertyPanels.singleBoneIkConstraintPanel.renameButton.toggle();
                propertyPanels.singleBoneIkConstraintPanel.showConstraint(ikConstraintModel, null);
            } else {
                propertyPanels.twoBoneIkConstraintPanel.renameButton.toggle();
                propertyPanels.twoBoneIkConstraintPanel.showConstraint(ikConstraintModel, null);
            }
        } else if (item instanceof TransformConstraintModel) {
            propertyPanels.transformConstraintEditPanel.setConstraint((TransformConstraintModel)item, null);
            propertyPanels.transformConstraintEditPanel.renameButton.toggle();
        } else if (item instanceof PathConstraintModel) {
            propertyPanels.pathConstraintEditPanel.setPathConstraint((PathConstraintModel)item, null);
            propertyPanels.pathConstraintEditPanel.renameButton.toggle();
        } else if (item instanceof SkinPlaceholderModel) {
            propertyPanels.skinPlaceholderPanel.setSkinPlaceholder((SkinPlaceholderModel)item);
            propertyPanels.skinPlaceholderPanel.renameButton.toggle();
        } else if (item instanceof PathAttachmentModel) {
            propertyPanels.pathAttachmentPropertyPanel.setPathAttachment((PathAttachmentModel)item);
            propertyPanels.pathAttachmentPropertyPanel.renameButton.toggle();
        } else if (item instanceof BoundingBoxAttachmentModel) {
            propertyPanels.boundingBoxEditPanel.setAttachmentModel((BoundingBoxAttachmentModel)item);
            propertyPanels.boundingBoxEditPanel.renameButton.toggle();
        } else if (item instanceof ClippingAttachmentModel) {
            propertyPanels.clippingEditPanel.setClipping((ClippingAttachmentModel)item);
            propertyPanels.clippingEditPanel.renameButton.toggle();
        } else if (item instanceof MeshAttachmentModel) {
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)item;
            if (meshAttachmentModel.isUnlinkedMesh()) {
                propertyPanels.meshAttachmentPanel.renameButton.toggle();
                propertyPanels.meshAttachmentPanel.loadMesh(meshAttachmentModel);
            } else {
                propertyPanels.linkedMeshPropertyPanel.renameButton.toggle();
                propertyPanels.linkedMeshPropertyPanel.loadMesh(meshAttachmentModel);
            }
        } else if (item instanceof SkeletonAttachmentModel) {
            propertyPanels.skeletonAttachmentPanel.showSkeletonAttachment((SkeletonAttachmentModel)item);
            propertyPanels.skeletonAttachmentPanel.renameButton.toggle();
        } else if (item instanceof PointAttachmentModel) {
            propertyPanels.pointAttachmentPanel.setPointAttachment((PointAttachmentModel)item);
            propertyPanels.pointAttachmentPanel.renameButton.toggle();
        } else if (item instanceof TreeFolderModel) {
            EditorGlobals.projectActions.showRenameFolderDialog((TreeFolderModel)item);
        } else if (item instanceof RegionAttachmentModel) {
            propertyPanels.regionAttachmentPanel.loadRegion((RegionAttachmentModel)item);
            propertyPanels.regionAttachmentPanel.renameButton.toggle();
        }
    }

    public void runIfSaved(Runnable runnable) {
        UndoManager.beginGroup();
        if (!UndoManager.isClean()) {
            this.welcomeScreen.hideWelcome(false, null);
            new UnsavedContinueDialog(this, EditorGlobals.localize("Save Changes"), runnable).text(EditorGlobals.localize("Your project has unsaved changes.")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Discard Changes"), "discard"), "continue").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Save Changes"), "save"), "save").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), "cancel").key(Keys.D, "continue").key(Keys.N, "continue").key(Keys.S, "save").key(Keys.C, "cancel").key(Keys.ENTER, "cancel").key(Keys.SPACE, "cancel").key(Keys.ESCAPE, "cancel").show(EditorGlobals.stage);
        } else {
            runnable.run();
        }
    }

    public void confirmNewerVersionSave(Runnable onConfirm) {
        UndoManager.beginGroup();
        SemanticVersion projectVersion = new SemanticVersion(EditorGlobals.editor.project.lastExportPath);
        SemanticVersion editorVersion = new SemanticVersion("1.0.0");
        if (EditorGlobals.editor.project.filePath != null && projectVersion.compareTo(editorVersion) < 0) {
            Dialog dialog = new UnsavedCancelDialog(EditorGlobals.localize("Newer Version Warning"), onConfirm).text(EditorGlobals.localize("Once saved, this project may not open in older versions of Rigflow.")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Save"), "save"), "save").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), "cancel").key(Keys.S, "save").key(Keys.C, "cancel").key(Keys.ENTER, "cancel").key(Keys.SPACE, "cancel").key(Keys.ESCAPE, "cancel");
            Table table = new Table(EditorGlobals.skin).pad(0.0f, 0.0f, 5.0f, 0.0f);
            table.defaults().spaceRight(5.0f);
            table.add(EditorGlobals.localize("Old version:")).right();
            table.add(projectVersion.toString()).left().row();
            table.add(EditorGlobals.localize("New version:")).right();
            table.add(editorVersion.toString()).left();
            dialog.getContentTable().row();
            dialog.getContentTable().add(table);
            dialog.show(EditorGlobals.stage);
        } else {
            onConfirm.run();
        }
    }

    public static void exit(int exitCode) {
        if (Editor.window != null) {
            Editor.window.hide();
        }
        try {
            if (EditorGlobals.editor != null && EditorGlobals.editor.audioManager != null) {
                EditorGlobals.editor.audioManager.closeDevice();
            }
        }
        catch (Throwable e) {
            EditorGlobals.logWarning("Unable to close audio:", e);
        }
        try {
            com.ownProject.rigflow.editor.plugin.PluginManager.unloadAll();
        } catch (Throwable ignored) {}
        try {
            com.ownProject.rigflow.editor.viewport.StagePostProcessPass.dispose();
        } catch (Throwable ignored) {}
        try {
            com.ownProject.rigflow.editor.live.LiveStudioPanel.receiver().stop();
        } catch (Throwable ignored) {}
        try {
            com.ownProject.rigflow.editor.agent.AgentStudioPanel.server().stopHttp();
        } catch (Throwable ignored) {}
        Runtime.getRuntime().halt(exitCode);
    }

    public void showEventNames(SkeletonModel skeletonModel, Array<SkeletonEvent> events) {
        if (!this.dopesheet.dopesheet.dopesheetFilterPanel.isTimelineShown(EventTimeline.class)) {
            return;
        }
        int eventCount = events.size;
        for (int j = 0; j < eventCount; ++j) {
            EventKey eventActor = ((MutableSkeletonEvent)events.get(j)).eventKey;
            if (!eventActor.eventModel.exportEnabled) continue;
            EventNameActor eventNameActor = new EventNameActor(eventActor.eventModel.name);
            Container container = new Container(eventNameActor);
            container.setTransform(true);
            container.setOrigin(Align.center);
            container.setScale(2.0f, 2.0f);
            float moveDuration = 0.4f;
            float riseDistance = 50.0f;
            container.addAction(Actions.sequence(Actions.parallel(Actions.scaleTo(1.0f, 1.0f, 0.1f, Interpolation.pow2Out), Actions.sequence(Actions.delay(0.2f), Actions.moveBy(0.0f, riseDistance, moveDuration, null)), Actions.sequence(Actions.delay(0.3f), Actions.fadeOut(0.3f, Interpolation.pow2In))), Actions.removeActor()));
            float[] bounds = EditorGlobals.editor.computeSelectionBounds(Array.with(skeletonModel), false, true, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showBones, EditorGlobals.prefs.showOthers, false);
            float centerX = bounds[0] + bounds[2] / 2.0f;
            float topY = bounds[1] + bounds[3];
            Vector3 screenPosition = EditorGlobals.viewport.camera.project(EditorGlobals.tempVec3A.set(centerX, topY, 0.0f));
            Vector2 position = EditorGlobals.stage.screenToStageCoordinates(EditorGlobals.tempVec2(screenPosition.x, (Gdx.graphics.getHeight() - 1) - screenPosition.y));
            Vector2 minCorner = EditorGlobals.ui.topBar.stack.localToStageCoordinates(EditorGlobals.setTempVec2B(eventNameActor.textWidth / 2.0f + 50.0f, 50.0f));
            Vector2 maxCorner = EditorGlobals.ui.topBar.stack.localToStageCoordinates(EditorGlobals.setTempVec2C(EditorGlobals.ui.topBar.stack.getWidth() - eventNameActor.textWidth / 2.0f - 50.0f, EditorGlobals.ui.topBar.stack.getHeight() - 50.0f));
            if (position.x < minCorner.x || position.x > maxCorner.x || position.y < minCorner.y || position.y > maxCorner.y) {
                EditorGlobals.ui.topBar.statusLabel.localToStageCoordinates(position.set(Math.round(EditorGlobals.ui.topBar.statusLabel.getWidth() / 2.0f), Math.round(EditorGlobals.ui.topBar.statusLabel.getHeight() + 20.0f)));
            }
            this.topBar.stageToLocalCoordinates(position);
            container.setPosition(position.x, position.y + 10.0f + (j << 4));
            this.topBar.addActor(container);
        }
    }

    public synchronized void scheduleAutoBackup() {
        if (EditorGlobals.advancedPrefs.autoBackup > 0.0f) {
            this.autoBackupTask.cancel();
            Timer.schedule(this.autoBackupTask, EditorGlobals.advancedPrefs.autoBackup * 60.0f);
        }
    }

    public Actor findActor() {
        Vector2 stagePos = EditorGlobals.stage.screenToStageCoordinates(this.mouseStageCoords.set(Gdx.input.getX(), Gdx.input.getY()));
        return EditorGlobals.stage.hit(stagePos.x, stagePos.y, true);
    }
}

