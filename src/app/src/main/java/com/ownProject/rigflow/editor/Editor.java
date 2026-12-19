package com.ownProject.rigflow.editor;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Files.FileType;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3FileHandle;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.input.GestureDetector.GestureListener;
import com.badlogic.gdx.math.ConvexHull;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.Pools;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.ConsoleLog;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.DuplicateMouseEventFilter;
import com.ownProject.rigflow.editor.app.EditorBootstrap;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.EditorPools;
import com.ownProject.rigflow.editor.app.EditorSmokeTestThread;
import com.ownProject.rigflow.editor.app.EditorWindow;
import com.ownProject.rigflow.editor.app.cli.WindowedCommandRunner;
import com.ownProject.rigflow.editor.app.InstanceIpcListenerThread;
import com.ownProject.rigflow.editor.app.NativeLibraryLoader;
import com.ownProject.rigflow.editor.app.cli.EditorCommandLine;
import com.ownProject.rigflow.editor.app.cli.HeadlessCommandRunner;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.files.FileWatcher;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.format.SkeletonBinaryExporter;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.hotkey.HotkeyBinding;
import com.ownProject.rigflow.editor.hotkey.HotkeyManager;
import com.ownProject.rigflow.editor.hotkey.HotkeyNameNormalizer;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.i18n.LocaleCatalog;
import com.ownProject.rigflow.editor.i18n.Localization;
import com.ownProject.rigflow.editor.images.ImagesResizedDialog;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.lib.poly2tri.ConstrainedTriangulator;
import com.ownProject.rigflow.editor.mesh.ViewportInputProcessor;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EditorSlot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.AttachmentModelSource;
import com.ownProject.rigflow.editor.playback.RequestRenderFramesTask;
import com.ownProject.rigflow.editor.preview.PreviewPanel;
import com.ownProject.rigflow.editor.project.MeshEdgePathFinder;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.ProjectLoadErrorNotifyTask;
import com.ownProject.rigflow.editor.project.ProjectLoadedNotifyTask;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.SkeletonClipping;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.CopiedAttachmentTransform;
import com.ownProject.rigflow.editor.tool.CopiedBoneTransform;
import com.ownProject.rigflow.editor.tool.CopiedVertexPositions;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tool.SoftSelectionCollector;
import com.ownProject.rigflow.editor.tool.mode.CancelableMode;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.EditorErrors;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.editor.viewport.GhostingFillMode;
import com.ownProject.rigflow.editor.viewport.GhostingOutlineMode;
import com.ownProject.rigflow.editor.viewport.MainViewportZoomPanel;
import com.ownProject.rigflow.editor.viewport.OutlineShader;
import com.ownProject.rigflow.editor.viewport.ViewportClippingContext;
import com.ownProject.rigflow.editor.viewport.ViewportContainer;
import com.ownProject.rigflow.editor.viewport.ViewportGestureDetector;
import com.ownProject.rigflow.editor.viewport.ViewportGestureHandler;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportTopBar;
import java.awt.EventQueue;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.UIManager;
import net.tomahawk.XFileDialog;

public final class Editor extends ApplicationAdapter {
    public static String startupBanner;
    public static boolean commandLineMode;
    public static EditorWindow window;
    @Deprecated
    public static JFrame launcher;
    // Launcher contract: the launcher (EditorLaunchTask) sets launcherBuildNum, launcherObjectRef,
    // launcherWindowRef and launcherVersionRef by reflection (getField by name, errors ignored) before calling
    // main, so these names must match the launcher.
    public static JFrame launcherWindowRef;
    public static int launcherBuildNum;
    public static String launcherVersionRef;
    public static Object launcherObjectRef;
    public static Object launcherInstance;
    public static String launcherVersion;
    public static JFrame launcherFrame;
    public static int launcherBuildVersion;
    private static Matrix3 tempMatrix1;
    public PrefsRecent prefsRecent;
    public PrefsPanes prefsPanes;
    public Project project;
    public InputMultiplexer viewportInput;
    private GestureDetector gestureDetector;
    public SkeletonJsonExporter jsonExporter = new SkeletonJsonExporter();
    public SkeletonBinaryExporter binaryExporter = new SkeletonBinaryExporter();
    public final SkeletonDataImporter skeletonImporter = new SkeletonDataImporter();
    public ProjectIO projectIO;
    public EditorCursor currentCursor = EditorCursor.none;
    public FileWatcher fileWatcher;
    public ConstrainedTriangulator triangulator;
    public ConvexHull convexHull;
    public MeshEdgePathFinder edgePathFinder;
    public boolean headlessFlag;
    public Thread mainThread;
    public float uiScale;
    public boolean viewportFocused;
    public boolean dopesheetFocused;
    public boolean treeFocused;
    public final Array<CopiedBoneTransform> copiedBoneTransforms = new Array<>();
    public CopiedAttachmentTransform copiedAttachmentTransform;
    public CopiedVertexPositions copiedVertexTransform;
    public final Array<AnimationKey> copiedKeys = new Array<>();
    public SelectionManager selectionMgr;
    public final SoftSelectionCollector softSelectionCollector = new SoftSelectionCollector();
    private boolean modeCancelled;
    public IntSet modeKeysDown = new IntSet();
    public final IntMap<SelectionManager> touchedModesByButton = new IntMap<>();
    public boolean animateMode;
    public boolean isExporting;
    public boolean isScrubbing;
    public HotkeyBinding pressedHotkey;
    private SkeletonModel activeSkeleton;
    public final Array<AnimationModel> animationBackHistory = new Array<>(50);
    public final Array<AnimationModel> animationForwardHistory = new Array<>(50);
    private final Array<AnimationModel> tempListA = new Array<>();
    private final Array<AnimationModel> tempListB = new Array<>();
    public AudioManager audioManager;
    public boolean activeAnimationsDirty;
    private SkeletonModel activeSkinSkeleton;
    public final Array<SkinModel> skinBackHistory = new Array<>(50);
    public final Array<SkinModel> skinForwardHistory = new Array<>(50);
    public float frameDelta;
    private float lastAppliedFrame;
    private float lastCameraZoom;
    public boolean resetLastFrame;
    public boolean compensateAttachments;
    private Vector2 screenToWorldResult = new Vector2();
    private Vector2 worldToScreenResult = new Vector2();
    private Vector2 tempAxis = new Vector2();
    public OutlineShader outlineShader;
    public HotkeyManager hotkeyManager;
    private Drawable panCursor;
    private Drawable zoomCursor;
    public Drawable pickCursor;
    public final Runnable requestRenderTask = new RequestRenderFramesTask();

    @Override
    public void create() {
        if (!EditorGlobals.advancedPrefs.lang.equals(LocaleCatalog.ENGLISH.id)) {
            try {
                EditorGlobals.localization = Localization.loadForLanguageId(EditorGlobals.advancedPrefs.lang);
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to load language: " + EditorGlobals.advancedPrefs.lang, e);
            }
        }
        this.uiScale = EditorGlobals.advancedPrefs.uiScale;
        this.mainThread = Thread.currentThread();
        this.mainThread.setName("Rigflow");
        this.projectIO = new ProjectIO();
        this.convexHull = new ConvexHull();
        this.edgePathFinder = new MeshEdgePathFinder();
        this.triangulator = new ConstrainedTriangulator();
        window.render();
        EditorGlobals.logInfo(startupBanner);
        if (EditorGlobals.commandLine.versionOnly) {
            Runtime.getRuntime().halt(0);
        }
        this.outlineShader = new OutlineShader();
        Prefs prefs = EditorGlobals.prefs;
        prefs.ghosting.offsetX = 0.0f;
        prefs.ghosting.offsetY = 0.0f;
        if (!EditorGlobals.editor.outlineShader.isCompiled) {
            prefs.ghosting.framesFill = GhostingFillMode.Images;
            prefs.ghosting.framesOutline = GhostingOutlineMode.None;
            prefs.ghosting.keyframesFill = GhostingFillMode.Images;
            prefs.ghosting.keyframesOutline = GhostingOutlineMode.None;
        }
        this.fileWatcher = FileWatcher.createFileWatcher();
        this.hotkeyManager = new HotkeyManager();
        EditorBootstrap.markPhase(EditorBootstrap.Phase.CORE_READY);
        EditorGlobals.ui = new EditorUi();
        this.panCursor = EditorGlobals.skin.getDrawable("cursor-pan");
        this.zoomCursor = EditorGlobals.skin.getDrawable("cursor-zoom");
        this.pickCursor = EditorGlobals.skin.getDrawable("cursor-pick");
        new ViewportRenderer();
        ViewportTopBar viewportTopBar = EditorGlobals.ui.topBar;
        viewportTopBar.viewportZoomPanel = new MainViewportZoomPanel(viewportTopBar.stack, EditorGlobals.viewport.mainCamera);
        EditorGlobals.ui.statusBarPanel.attachZoomControls(viewportTopBar.viewportZoomPanel, viewportTopBar.rulersButton);
        EditorBootstrap.markPhase(EditorBootstrap.Phase.UI_READY);
        EditorGlobals.actions = new EditorActionManager();
        this.selectionMgr = EditorGlobals.actions;
        GestureListener editorHandler = new ViewportGestureHandler(this);
        this.gestureDetector = new ViewportGestureDetector(10.0f, 0.3f, 1.1f, 0.15f, editorHandler);
        this.viewportInput = new InputMultiplexer(this.gestureDetector, new ViewportInputProcessor(this));
        Gdx.input.setInputProcessor(new InputMultiplexer(new DuplicateMouseEventFilter(this), window.getInputProcessor(), new HotkeyNameNormalizer(this, true), DiagnosticContext.inputLogger, EditorGlobals.stage, new HotkeyNameNormalizer(this, false), this.viewportInput));
        this.startAudio();
        EditorBootstrap.markPhase(EditorBootstrap.Phase.RUNNING);
        if (!this.headlessFlag) {
            EditorGlobals.logInfo("Started.");
            String startedFile = System.getProperty("rigflow.test.startedFile");
            if (startedFile != null) {
                // Test switch: the distribution smoke test starts the editor with javaw, which has no stdout to read
                // "Started." from, and waits for this file instead.
                try {
                    new java.io.File(startedFile).createNewFile();
                } catch (java.io.IOException ex) {
                    EditorGlobals.logWarning("Cannot create the rigflow.test.startedFile file: " + startedFile, ex);
                }
            }
            EditorErrors.submit(false);
        }
        if (this.headlessFlag) {
            UndoManager.setDisabled(true);
            WindowedCommandRunner.processNextCommand();
            return;
        }
        InstanceIpcListenerThread ipcListener = new InstanceIpcListenerThread("InstanceIPC");
        ipcListener.start();
        boolean shouldShowWelcome = EditorGlobals.advancedPrefs.showWelcome && EditorGlobals.commandLine.projectFile == null;
        FileHandle projectFile = EditorGlobals.commandLine.projectFile != null ? new FileHandle(EditorGlobals.commandLine.projectFile) : null;
        if (projectFile == null) {
            String recentPath = RecentPaths.getMostRecentPath(RecentPathType.projectFile, false, true);
            if (recentPath != null) {
                projectFile = Gdx.files.absolute(recentPath);
            }
        }
        if (projectFile == null) {
            shouldShowWelcome = true;
        }
        try {
            if (shouldShowWelcome || !projectFile.exists()) {
                return;
            }
            try {
                this.project = this.projectIO.loadProject(projectFile);
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to load project: " + projectFile, e);
                return;
            }
            UndoManager.clearHistory();
            EditorGlobals.forceGarbageCollection();
            if (EditorGlobals.commandLine.projectFile != null) {
                RecentPaths.addRecentPath(RecentPathType.projectFile, false, this.project.filePath, false);
            }
            AssetFolderTreeNode.reloadAll(1000, 2000);
            Gdx.app.postRunnable(new ProjectLoadedNotifyTask(this, projectFile));
        }
        catch (RuntimeException e) {
            EditorGlobals.logWarning("Unable to load last project.", e);
        }
        finally {
            if (shouldShowWelcome) {
                this.project = Project.createDefault();
            } else if (this.project == null) {
                Gdx.app.postRunnable(new ProjectLoadErrorNotifyTask(projectFile));
                this.project = Project.createDefault();
                EditorGlobals.ui.titleBarPanel.setProjectTitle(EditorGlobals.localize("Untitled"));
            }
            com.ownProject.rigflow.editor.project.io.ProjectSidecarStore.activateProject(this.project);
            if (!this.headlessFlag) {
                try {
                    com.ownProject.rigflow.editor.plugin.PluginManager.discoverFromServiceLoader(Editor.class.getClassLoader());
                    com.ownProject.rigflow.editor.plugin.PluginManager.loadJarPlugins(
                            com.ownProject.rigflow.editor.plugin.PluginManager.defaultPluginsDirectory());
                } catch (Throwable pluginEx) {
                    EditorGlobals.logWarning("Plugin discovery failed during startup.", pluginEx);
                }
            }
            EditorGlobals.tree.rebuildAllTrees(false);
            EditorGlobals.tree.expandSingleSkeleton();
            UndoManager.markClean();
            window.show();
            if (System.getProperty("animateMode") != null) {
                EditorGlobals.ui.topBar.setupButton.toggle();
            }
            if (shouldShowWelcome) {
                EditorGlobals.ui.welcomeScreen.showWelcome();
            }
            if (EditorGlobals.commandLine.runTests) {
                new EditorSmokeTestThread("Test").start();
            }
        }
    }

    public void setMode(SelectionManager selectionManager) {
        this.cancelMode();
        if (!this.modeCancelled) {
            this.selectionMgr.clearSelection();
        }
        this.modeCancelled = false;
        this.selectionMgr = selectionManager;
        this.modeKeysDown.clear();
        DiagnosticContext.addBreadcrumb("mode|set (" + selectionManager.getClass().getName() + ")");
        selectionManager.activate();
    }

    public boolean cancelMode() {
        if (this.selectionMgr instanceof CancelableMode && !this.modeCancelled) {
            this.modeCancelled = true;
            DiagnosticContext.addBreadcrumb("mode|cancel (" + this.selectionMgr.getClass().getName() + ")");
            ((CancelableMode)this.selectionMgr).cancel();
            return true;
        }
        return false;
    }

    public void applyAnimations(boolean resetPose) {
        this.applyAnimations(false, 0.0f, resetPose);
    }

    public void applyAnimations(boolean fireEvents, float lastTime, boolean resetPose) {
        for (AnimationModel animation : this.getActiveAnimations(this.tempListA)) {
            this.applyAnimation(animation, fireEvents, lastTime, resetPose);
        }
    }

    public void applyAnimation(AnimationModel animationModel, boolean fireEvents, float lastTime, boolean resetPose) {
        float currentTime = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        Array<SkeletonEvent> events = animationModel.applyFrameRange(lastTime, currentTime, EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked(), resetPose);
        if (fireEvents) {
            EditorGlobals.ui.showEventNames(animationModel.skeleton, events);
        }
        this.updateSlotVisibility(animationModel.skeleton, true);
        this.selectionMgr.selectionBox.onVertexSelectionChanged();
    }

    public void updateSlotVisibility(SkeletonModel skeletonModel) {
        this.updateSlotVisibility(skeletonModel, true);
    }

    public void updateSlotVisibility(SkeletonModel skeletonModel, boolean syncSelected) {
        Object selectedObject = EditorGlobals.tree.getOverItem();
        int slotCount = skeletonModel.slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slotModel = skeletonModel.slots.get(j);
            AttachmentModel attachment = slotModel.getResolvedAttachment();
            if (!slotModel.visible && !(attachment instanceof PathAttachmentModel)) {
                slotModel.runtimeSlot.setAttachment(null);
                continue;
            }
            if (EditorGlobals.prefs.showRegions || !(attachment instanceof RegionAttachmentModel) && !(attachment instanceof MeshAttachmentModel) || selectedObject == attachment || selectedObject == attachment.slot || this.isSelected(attachment)) continue;
            slotModel.runtimeSlot.setAttachment(null);
        }
        if (syncSelected) {
            AttachmentModel selectedAttachment = EditorGlobals.tree.getOverAttachment();
            if (selectedAttachment != null && !this.isPlayingAnimation()) {
                selectedAttachment.updateAttachment();
                selectedAttachment.slot.runtimeSlot.setAttachment(selectedAttachment.getAttachment());
            }
        }
    }

    public void updateAllSkeletons() {
        int skeletonCount = this.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            this.updateSkeleton(this.project.skeletons.get(j));
        }
    }

    public void updateSkeleton(SkeletonModel skeletonModel) {
        if (EditorGlobals.commandLine.headless) {
            return;
        }
        if (!skeletonModel.visible) {
            return;
        }
        if (this.animateMode) {
            AnimationModel anim = skeletonModel.getSelectedAnimation(true);
            if (anim != null) {
                anim.applyFrameRange(-1.0f, EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked(), true);
                this.updateSlotVisibility(skeletonModel, true);
                EditorGlobals.ui.mainToolbar.refreshTransformFields();
            } else {
                this.updateSlotVisibility(skeletonModel, true);
            }
        } else {
            skeletonModel.updateWorldTransform();
            skeletonModel.syncFromRuntime();
            this.updateSlotVisibility(skeletonModel, true);
        }
    }

    public boolean isPlayingAnimation() {
        if (!this.animateMode) {
            return false;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.isChecked() && !EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.isChecked()) {
            return false;
        }
        return !EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.isOffsetting;
    }

    /** Opens the audio device chosen in the settings and fills the audio panel's device list. */
    public void startAudio() {
        // The device opens on another thread: the settings keep the chosen device, and the list is filled again when
        // the device is open (AudioManager calls showAudioDevices). Until then it holds the default device only.
        this.audioManager = new AudioManager(EditorGlobals.prefs.audioDevice);
        this.showAudioDevices();
    }

    /** Fills the audio panel's device list and selects the device that is open. */
    public void showAudioDevices() {
        Array<String> audioDevices = this.audioManager.getDeviceNames();
        audioDevices.insert(0, EditorGlobals.localize("Default audio device"));
        EditorGlobals.ui.audioPanel.deviceSelectBox.setItems(audioDevices);
        EditorGlobals.ui.audioPanel.deviceSelectBox.setSelected(this.audioManager.deviceName);
    }

    @Override
    public void render() {
        Editor.disposeLauncherFrame();
        if (EditorGlobals.ui.xFileDialog == null) {
            EditorGlobals.ui.xFileDialog = new XFileDialog();
        }
        HotkeyTooltip.hideIfOutsideWindow();
        this.audioManager.update(EditorGlobals.ui.playbackPanel.playbackspeedSlider.value / 100.0f);
        this.frameDelta = Math.min(Gdx.graphics.getDeltaTime(), 0.033333335f);
        int skeletonCount = this.project.skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel skeleton = this.project.skeletons.get(i);
            if (skeleton.visible) continue;
            skeleton.unloadFileItems();
        }
        boolean isPlaying = this.isPlayingAnimation();
        Gdx.graphics.setContinuousRendering(isPlaying || this.isExporting);
        if (isPlaying && this.activeAnimationsDirty) {
            this.updateActiveAnimations();
        }
        this.lastAppliedFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        if (this.resetLastFrame) {
            this.resetLastFrame = false;
            this.lastAppliedFrame = -1.0f;
        }
        float audioTime = 0.0f;
        boolean shouldSeekAudio = false;
        boolean syncToAudio = isPlaying && !this.isScrubbing;
        boolean isPlayingBackward = EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.isChecked();
        if (isPlayingBackward || EditorGlobals.actions.selectionBox instanceof PoseSelectionBox || EditorGlobals.isCtrlDown()) {
            syncToAudio = false;
        }
        if (syncToAudio) {
            if (!this.audioManager.isPlaying) {
                shouldSeekAudio = true;
            } else {
                audioTime = this.audioManager.updateDeltaTime();
            }
        } else {
            this.audioManager.stop();
            if (isPlaying && isPlayingBackward) {
                audioTime = this.audioManager.updateDeltaTime();
            }
        }
        if (isPlaying && EditorGlobals.ui.dopesheet.dopesheet.timeline.advancePlayback(audioTime) && syncToAudio) {
            shouldSeekAudio = true;
        }
        float time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        if (isPlaying && !EditorGlobals.ui.playbackPanel.interpolatedButton.isChecked()) {
            time = (int)EditorGlobals.ui.dopesheet.dopesheet.timeline.playbackFrame;
            EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame = time;
        }
        boolean repeat = EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked();
        skeletonCount = this.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = this.project.skeletons.get(j);
            if (!skeletonModel.visible) continue;
            if (isPlaying) {
                AnimationModel anim = skeletonModel.getSelectedAnimation(true);
                if (anim != null) {
                    Array<SkeletonEvent> array = anim.applyFrameRange(this.lastAppliedFrame, time, repeat, false);
                    if (!isPlayingBackward) {
                        EditorGlobals.ui.showEventNames(skeletonModel, array);
                    }
                    EditorGlobals.ui.mainToolbar.refreshTransformFields();
                }
                this.updateSlotVisibility(skeletonModel, true);
                continue;
            }
            skeletonModel.updateRuntimeSkeleton(false, true);
            this.updateSlotVisibility(skeletonModel, true);
        }
        this.lastAppliedFrame = time;
        EditorGlobals.actions.pruneSelection(true);
        this.selectionMgr.selectionBox.act(this.frameDelta);
        OrthographicCamera camera = EditorGlobals.viewport.mainCamera;
        EditorGlobals.ui.topBar.viewportZoomPanel.update(this.frameDelta);
        if (isPlaying && !this.selectionMgr.selectionBox.isDragging && !EditorGlobals.isCtrlDown() || this.lastCameraZoom != camera.zoom) {
            this.lastCameraZoom = camera.zoom;
            if (!this.isExporting) {
                this.selectionMgr.updateHover();
            }
        }
        ViewportRenderer viewport = EditorGlobals.viewport;
        if (EditorGlobals.advancedPrefs.animations) {
            EditorGlobals.editor.project.fadeInProgress = Math.min(1.0f, EditorGlobals.editor.project.fadeInProgress + 0.9f * EditorGlobals.editor.frameDelta);
            EditorGlobals.editor.project.fadeInAlpha = Interpolation.pow2In.apply(EditorGlobals.editor.project.fadeInProgress);
            if (EditorGlobals.editor.project.fadeInAlpha != 1.0f) {
                Gdx.graphics.requestRendering();
            }
        } else {
            EditorGlobals.editor.project.fadeInAlpha = 1.0f;
        }
        Pools.freeAll(viewport.nameLabels, true);
        viewport.nameLabels.clear();
        skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skel = EditorGlobals.editor.project.skeletons.get(j);
            if (!skel.visible) continue;
            skel.runtimeSkeleton.time += audioTime;
            if (!EditorGlobals.commandLine.headless
                    && com.ownProject.rigflow.editor.physics.SpringPhysicsManager.isLivePreviewEnabled()
                    && com.ownProject.rigflow.editor.physics.SpringPhysicsManager.hasActivePhysics(skel)) {
                com.ownProject.rigflow.editor.physics.SpringPhysicsManager.stepSkeleton(skel, this.frameDelta);
                Gdx.graphics.requestRendering();
            }
            if (!EditorGlobals.commandLine.headless) {
                boolean puppetActive = com.ownProject.rigflow.editor.puppet.PuppetRigManager.driver().enabled;
                boolean trackingActive = com.ownProject.rigflow.editor.live.LiveStudioPanel.receiver().isRunning();
                if (puppetActive) {
                    com.ownProject.rigflow.editor.puppet.PuppetRigManager.step(this.frameDelta);
                }
                if (puppetActive || trackingActive) {
                    com.ownProject.rigflow.editor.puppet.PuppetRigManager.evaluateAndApply(skel);
                    skel.updateWorldTransform();
                    Gdx.graphics.requestRendering();
                }
            }
        }
        EditorGlobals.viewport.render(camera, false);
        EditorUi editorUi = EditorGlobals.ui;
        float delta = EditorGlobals.editor.frameDelta;
        if (EditorUi.adjustFlashTime > 0.0f || EditorUi.boneCompFlashTime > 0.0f || EditorUi.imageCompFlashTime > 0.0f || EditorUi.autoKeyFlashTime > 0.0f) {
            EditorUi.autoKeyFlashTime -= delta;
            EditorUi.adjustFlashTime -= delta;
            EditorUi.boneCompFlashTime -= delta;
            EditorUi.imageCompFlashTime -= delta;
            Gdx.graphics.requestRendering();
        }
        String title = EditorGlobals.editor.selectionMgr.getTitle();
        if (!editorUi.topBar.selectionTitleLabel.textEquals(title)) {
            editorUi.topBar.selectionTitleLabel.setText(title);
            editorUi.topBar.selectionTitleLabel.pack();
        }
        int queuedAssets = editorUi.assetManager.getQueuedAssets();
        if (queuedAssets == 0 && editorUi.failedAssets.notEmpty()) {
            editorUi.assetRetryTimer = editorUi.assetRetryTimer == 0.0f ? 0.5f : (editorUi.assetRetryTimer -= delta);
            if (editorUi.assetRetryTimer < 0.0f) {
                Array<AssetDescriptor> assetIter = editorUi.failedAssets.values().toArray();
                editorUi.failedAssets.clear(1024);
                for (AssetDescriptor assetDescriptor : assetIter) {
                    if (editorUi.assetManager.isLoaded(assetDescriptor.fileName)) continue;
                    editorUi.failedAssets.put(assetDescriptor.fileName, assetDescriptor);
                }
                editorUi.failedAssets.clear(1024);
                editorUi.assetRetryTimer = 0.0f;
            } else {
                Gdx.graphics.requestRendering();
            }
        }
        if (queuedAssets > 0 && !editorUi.rootOverlayTable.hasActions() && !editorUi.topBar.toastGroup.hasActions()) {
            editorUi.assetManager.update(EditorGlobals.editor.isExporting ? 100 : 67);
            Gdx.graphics.requestRendering();
        }
        if (EditorGlobals.editor.project.resizedImagePaths.notEmpty() && EditorGlobals.editor.selectionMgr instanceof EditorActionManager && !editorUi.isDialogOpen()) {
            new ImagesResizedDialog().show(EditorGlobals.stage);
        }
        if (editorUi.rootOverlayTable.getActions().notEmpty()) {
            editorUi.rootOverlayTable.invalidate();
            editorUi.rootOverlayTable.validate();
        }
        EditorGlobals.stage.act(Math.min(Gdx.graphics.getDeltaTime(), 0.033333335f));
        EditorGlobals.stage.draw();
        if (shouldSeekAudio) {
            this.audioManager.play(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame / this.project.fps);
        }
        boolean isNavigating = EditorGlobals.ui.topBar.viewportZoomPanel.isPanning || EditorGlobals.ui.viewportContainer.viewportZoomPanel.isPanning || EditorGlobals.ui.previewPanel.viewportZoomPanel.isPanning;
        boolean isDragging = EditorGlobals.ui.topBar.viewportZoomPanel.isDragZooming || EditorGlobals.ui.viewportContainer.viewportZoomPanel.isDragZooming || EditorGlobals.ui.previewPanel.viewportZoomPanel.isDragZooming;
        boolean isZooming = EditorGlobals.ui.topBar.viewportZoomPanel.isZooming || EditorGlobals.ui.viewportContainer.viewportZoomPanel.isZooming || EditorGlobals.ui.previewPanel.viewportZoomPanel.isZooming;
        Drawable cursorDrawable = isNavigating && !isDragging && !isZooming ? this.panCursor : (isNavigating && isZooming ? this.zoomCursor : this.selectionMgr.selectionBox.cursor);
        if (cursorDrawable != null && !Gdx.input.isTouched()) {
            Actor actor = EditorGlobals.ui.findActor();
            float cursorX = EditorGlobals.ui.mouseStageCoords.x;
            float cursorY = EditorGlobals.ui.mouseStageCoords.y;
            boolean drawCustomCursor = actor == null || isNavigating;
            if (!drawCustomCursor && cursorDrawable == this.pickCursor && actor.isDescendantOf(EditorGlobals.selectionHistory)) {
                drawCustomCursor = true;
            }
            if (drawCustomCursor) {
                if (isNavigating) {
                    cursorX -= 17.0f;
                    cursorY -= 32.0f;
                } else {
                    cursorX -= cursorDrawable.getMinWidth() + 8.0f;
                    cursorY -= cursorDrawable.getMinHeight() + 2.0f;
                }
                Batch batch = EditorGlobals.stage.getBatch();
                batch.setColor(Color.WHITE);
                batch.begin();
                cursorDrawable.draw(batch, cursorX, cursorY, cursorDrawable.getMinWidth(), cursorDrawable.getMinHeight());
                batch.end();
            }
        }
        if (isPlaying && (EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked() && this.getMaxAnimationDuration() == 0.0f || EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.isChecked() && EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame == 0.0f)) {
            EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
            EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        }
    }

    public void updateActiveAnimations() {
        this.activeAnimationsDirty = false;
        int skeletonCount = this.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = this.project.skeletons.get(j);
            if (!skeleton.visible) continue;
            skeleton.updateAudioSources(skeleton.getSelectedAnimation(true));
        }
    }

    @Override
    public void resize(int width, int height) {
        ViewportRenderer viewportRenderer = EditorGlobals.viewport;
        Vector3 cameraPosition = new Vector3(viewportRenderer.mainCamera.position);
        viewportRenderer.mainCamera.setToOrtho(false, width, height);
        viewportRenderer.mainCamera.position.set(cameraPosition);
        viewportRenderer.lineRenderer.setProjectionMatrix(viewportRenderer.mainCamera.combined);
        ViewportContainer viewportContainer = EditorGlobals.ui.viewportContainer;
        Vector3 savedPosition = EditorGlobals.tempVec3A.set(viewportContainer.animateCamera.position);
        viewportContainer.animateCamera.setToOrtho(false, width, height);
        viewportContainer.animateCamera.position.set(savedPosition);
        savedPosition.set(viewportContainer.setupCamera.position);
        viewportContainer.setupCamera.setToOrtho(false, width, height);
        viewportContainer.setupCamera.position.set(savedPosition);
        PreviewPanel previewPanel = EditorGlobals.ui.previewPanel;
        savedPosition = EditorGlobals.tempVec3A.set(previewPanel.animateCamera.position);
        previewPanel.animateCamera.setToOrtho(false, width, height);
        previewPanel.animateCamera.position.set(savedPosition);
        savedPosition.set(previewPanel.setupCamera.position);
        previewPanel.setupCamera.setToOrtho(false, width, height);
        previewPanel.setupCamera.position.set(savedPosition);
        SpriteBatch lineBatch = (SpriteBatch)viewportRenderer.lineRenderer;
        viewportRenderer.twoColorPolygonBatch.setTransformMatrix(lineBatch.getTransformMatrix());
        viewportRenderer.twoColorPolygonBatch.setProjectionMatrix(lineBatch.getProjectionMatrix());
        EditorUi editorUi = EditorGlobals.ui;
        ((ScreenViewport)EditorGlobals.stage.getViewport()).setUnitsPerPixel(1.0f / EditorGlobals.editor.uiScale);
        EditorGlobals.stage.getViewport().update(width, height, true);
        if (!EditorGlobals.editor.headlessFlag) {
            editorUi.imagePreviewTooltip.hideTooltip(true);
            editorUi.dopesheet.updateFrameFields();
            editorUi.dopesheet.dopesheet.refresh();
        }
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(this.requestRenderTask);
    }

    public float[] computeSelectionBounds(Array<SkeletonModel> skeletons, boolean exportOnly, boolean useSetupPose, boolean includeImages, boolean includeBones, boolean includeOthers, boolean includeHidden) {
        FloatArray vertices = EditorGlobals.viewport.clippingStats.vertices;
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        boolean hasBounds = false;
        SkeletonClipping clipping = EditorGlobals.viewport.clippingStats.skeletonClipping;
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = skeletons.get(j);
            if (!includeHidden && !skeleton.visible) continue;
            int count;
            int index;
            if (includeImages || includeOthers) {
                count = skeleton.drawOrder.size;
                for (index = 0; index < count; ++index) {
                    SlotModel element = skeleton.drawOrder.get(index);
                    if (!element.bone.active || !element.visible) continue;
                    EditorSlot editorSlot = element.runtimeSlot;
                    AttachmentModel attachmentModel;
                    Attachment attachment;
                    if (useSetupPose) {
                        attachmentModel = element.getCurrentAttachment();
                        if (attachmentModel == null || attachmentModel.isSkinPlaceholder() && (attachmentModel = ((SkinPlaceholderModel)attachmentModel).getSkinAttachmentOrEmpty()) == null) continue;
                        attachment = attachmentModel.getAttachment();
                    } else {
                        attachment = editorSlot.attachment;
                    }
                    if (attachment == null) continue;
                    attachmentModel = ((AttachmentModelSource)attachment).getAttachmentModel();
                    if (exportOnly && !attachmentModel.exportEnabled) continue;
                    if (Float.isNaN(element.bone.runtimeBone.a)) continue;
                    if (Float.isNaN(element.bone.runtimeBone.b)) continue;
                    if (Float.isNaN(element.bone.runtimeBone.c)) continue;
                    if (Float.isNaN(element.bone.runtimeBone.d)) continue;
                    float[] floatArray = null;
                    int vertexCount = 0;
                    int stride = 2;
                    short[] triangles = null;
                    if (includeImages) {
                        if (attachment instanceof RegionAttachment) {
                            RegionAttachment regionAttachment = (RegionAttachment)attachment;
                            vertexCount = 8;
                            floatArray = vertices.items;
                            regionAttachment.computeWorldVertices(editorSlot.bone, floatArray, 0, 2);
                            triangles = ViewportClippingContext.QUAD_TRIANGLES;
                        } else if (attachment instanceof MeshAttachment) {
                            MeshAttachment meshAttachment = (MeshAttachment)attachment;
                            vertexCount = meshAttachment.worldVerticesLength;
                            floatArray = vertices.setSize(vertexCount);
                            meshAttachment.computeWorldVertices(editorSlot, 0, vertexCount, floatArray, 0, 2);
                            triangles = meshAttachment.triangles;
                        }
                    }
                    if (includeOthers) {
                        if (attachment instanceof PathAttachment) {
                            PathAttachment pathAttachment = (PathAttachment)attachment;
                            vertexCount = pathAttachment.worldVerticesLength - 4;
                            if (vertexCount < 2) continue;
                            floatArray = vertices.setSize(vertexCount);
                            pathAttachment.computeWorldVertices(editorSlot, 2, vertexCount, floatArray, 0, 2);
                            stride = 6;
                        } else if (attachment instanceof BoundingBoxAttachment) {
                            BoundingBoxAttachment boundingBoxAttachment = (BoundingBoxAttachment)attachment;
                            vertexCount = boundingBoxAttachment.worldVerticesLength;
                            floatArray = vertices.setSize(vertexCount);
                            boundingBoxAttachment.computeWorldVertices(editorSlot, 0, vertexCount, floatArray, 0, 2);
                        } else if (attachment instanceof PointAttachment) {
                            PointAttachment pointAttachment = (PointAttachment)attachment;
                            pointAttachment.computeWorldPosition(editorSlot.bone, EditorGlobals.tempVec2A);
                            vertexCount = 2;
                            float[] pointCoords = vertices.setSize(2);
                            floatArray = pointCoords;
                            pointCoords[0] = EditorGlobals.tempVec2A.x;
                            floatArray[1] = EditorGlobals.tempVec2A.y;
                        }
                    }
                    if (attachment instanceof ClippingAttachment) {
                        ClippingAttachment clippingAttachment = (ClippingAttachment)attachment;
                        if (clippingAttachment.worldVerticesLength < 6) continue;
                        clipping.clipStart(editorSlot, clippingAttachment);
                        continue;
                    }
                    if (floatArray != null && vertexCount > 0) {
                        if (triangles != null && clipping.isClipping()) {
                            vertices.setSize(vertexCount);
                            clipping.clipTriangles(floatArray, triangles, triangles.length, vertices.items, 0.0f, 0.0f, false);
                            FloatArray clippedVertices = clipping.clippedVertices;
                            float[] items = clippedVertices.items;
                            int clippedCount = clippedVertices.size;
                            for (int k = 0; k < clippedCount; k += 5) {
                                float vx = items[k];
                                if (!Float.isNaN(vx)) {
                                    minX = Math.min(minX, vx);
                                    maxX = Math.max(maxX, vx);
                                }
                                float vy = items[k + 1];
                                if (!Float.isNaN(vy)) {
                                    minY = Math.min(minY, vy);
                                    maxY = Math.max(maxY, vy);
                                }
                                hasBounds = true;
                            }
                        } else {
                            for (int k = 0; k < vertexCount; k += stride) {
                                float vx = floatArray[k];
                                float vy = floatArray[k + 1];
                                minX = Math.min(minX, vx);
                                minY = Math.min(minY, vy);
                                maxX = Math.max(maxX, vx);
                                maxY = Math.max(maxY, vy);
                                hasBounds = true;
                            }
                        }
                    }
                    clipping.clipEndAtSlot(editorSlot);
                }
                clipping.clipEnd();
            }
            if (!includeBones) continue;
            count = skeleton.bones.size;
            for (index = 0; index < count; ++index) {
                BoneModel boneModel = skeleton.bones.get(index);
                if (!boneModel.active || !boneModel.visible) continue;
                if (Float.isNaN(boneModel.runtimeBone.a)) continue;
                if (Float.isNaN(boneModel.runtimeBone.b)) continue;
                if (Float.isNaN(boneModel.runtimeBone.c)) continue;
                if (Float.isNaN(boneModel.runtimeBone.d)) continue;
                float bonePadding = boneModel.length <= 1.0f ? 19.0f : 10.0f;
                bonePadding *= EditorGlobals.advancedPrefs.getBoneScaleFactor();
                minX = Math.min(minX, boneModel.getWorldX() - bonePadding);
                minY = Math.min(minY, boneModel.getWorldY() - bonePadding);
                maxX = Math.max(maxX, boneModel.getWorldX() + bonePadding);
                maxY = Math.max(maxY, boneModel.getWorldY() + bonePadding);
                Vector2 tipPosition = Editor.localToWorld(boneModel, EditorGlobals.tempVec2(boneModel.length, 0.0f));
                minX = Math.min(minX, tipPosition.x - bonePadding);
                minY = Math.min(minY, tipPosition.y - bonePadding);
                maxX = Math.max(maxX, tipPosition.x + bonePadding);
                maxY = Math.max(maxY, tipPosition.y + bonePadding);
                maxY = Math.max(maxY, tipPosition.y + 0.0f);
                hasBounds = true;
            }
        }
        if (!hasBounds) {
            return new float[]{0.0f, 0.0f, 0.0f, 0.0f};
        }
        if (includeBones && !includeImages) {
            minX -= 14.0f;
            minY -= 14.0f;
            maxX += 14.0f;
            maxY += 14.0f;
        }
        if (Math.abs(minX - (int)minX) < 1.0E-4f) {
            minX = (int)minX;
        }
        if (Math.abs(minY - (int)minY) < 1.0E-4f) {
            minY = (int)minY;
        }
        if (Math.abs(maxX - (int)maxX) < 1.0E-4f) {
            maxX = (int)maxX;
        }
        if (Math.abs(maxY - (int)maxY) < 1.0E-4f) {
            maxY = (int)maxY;
        }
        return new float[]{minX, minY, maxX - minX, maxY - minY};
    }

    public Vector2 screenToWorld(float x, float y) {
        EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(x, y, 0.0f)));
        return this.screenToWorldResult.set(EditorGlobals.tempVec3A.x, EditorGlobals.tempVec3A.y);
    }

    public Vector2 worldToScreen(float x, float y) {
        EditorGlobals.viewport.camera.project(EditorGlobals.tempVec3A.set(x, y, 0.0f));
        this.worldToScreenResult.set(EditorGlobals.tempVec3A.x, EditorGlobals.tempVec3A.y);
        this.worldToScreenResult.y = (Gdx.graphics.getHeight() - 1) - this.worldToScreenResult.y;
        return this.worldToScreenResult;
    }

    public static Vector2 worldToLocal(BoneModel bone, Vector2 point) {
        if (bone == null) {
            return point;
        }
        try {
            return point.mul(tempMatrix1.set(bone.getWorldMatrix()).inv());
        }
        catch (GdxRuntimeException e) {
            return point.set(0.0f, 0.0f);
        }
    }

    public static Vector2 localToWorld(BoneModel bone, Vector2 point) {
        return point.mul(bone.getWorldMatrix());
    }

    public static Vector2 inverseTransformPoint(Matrix3 matrix, Vector2 point) {
        try {
            return point.mul(tempMatrix1.set(matrix).inv());
        }
        catch (Throwable e) {
            return point.set(0.0f, 0.0f);
        }
    }

    public static Vector2 transformPoint(Matrix3 matrix, Vector2 point) {
        return point.mul(matrix);
    }

    public float getAxisAngleX(BoneModel bone) {
        return this.getAxisAngleX(bone, EditorGlobals.prefs.axisType);
    }

    public float getAxisAngleY(BoneModel bone) {
        return this.getAxisAngleY(bone, EditorGlobals.prefs.axisType);
    }

    public float getAxisAngleX(BoneModel bone, AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world || bone == null) {
            return 0.0f;
        }
        if (axisSpace == AxisSpace.local) {
            return Editor.localToWorld(bone, this.tempAxis.set(1.0f, 0.0f)).sub(bone.getWorldX(), bone.getWorldY()).angleDeg();
        }
        if (axisSpace == AxisSpace.parent) {
            BoneModel parent = bone.parent;
            if (parent == null) {
                return 0.0f;
            }
            return Editor.localToWorld(parent, this.tempAxis.set(1.0f, 0.0f)).sub(parent.getWorldX(), parent.getWorldY()).angleDeg();
        }
        throw new IllegalArgumentException();
    }

    public float getAxisAngleY(BoneModel bone, AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world || bone == null) {
            return 90.0f;
        }
        if (axisSpace == AxisSpace.local) {
            return Editor.localToWorld(bone, this.tempAxis.set(0.0f, 1.0f)).sub(bone.getWorldX(), bone.getWorldY()).angleDeg();
        }
        if (axisSpace == AxisSpace.parent) {
            BoneModel parent = bone.parent;
            if (parent == null) {
                return 90.0f;
            }
            return Editor.localToWorld(parent, this.tempAxis.set(0.0f, 1.0f)).sub(parent.getWorldX(), parent.getWorldY()).angleDeg();
        }
        throw new IllegalArgumentException();
    }

    public boolean hasSelection() {
        return this.selectionMgr.selected.notEmpty();
    }

    public boolean isSelected(Object item) {
        if (item == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        return this.selectionMgr.selected.contains(item);
    }

    public void setCursor(EditorCursor editorCursor) {
        this.currentCursor = editorCursor;
        window.setCursor(editorCursor);
    }

    public Array<AnimationModel> getActiveAnimations(Array<AnimationModel> animations) {
        animations.clear();
        int skeletonCount = this.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = this.project.skeletons.get(j);
            if (!skeleton.visible) continue;
            AnimationModel animation = skeleton.getSelectedAnimation(true);
            if (animation == null) continue;
            animations.add(animation);
        }
        return animations;
    }

    public Array<SkeletonModel> getVisibleSkeletons() {
        Array<SkeletonModel> skeletons = new Array<>();
        for (int j = this.project.skeletons.size - 1; j >= 0; --j) {
            SkeletonModel skeleton = this.project.skeletons.get(j);
            if (!skeleton.visible) continue;
            skeletons.add(skeleton);
        }
        return skeletons;
    }

    public Array<SkeletonModel> getSelectedOrVisibleSkeletons() {
        Array<SkeletonModel> selected = this.selectionMgr.getSelectedSkeletons();
        if (selected.isEmpty()) {
            return this.getVisibleSkeletons();
        }
        return selected;
    }

    public Array<AnimationModel> getSelectedAnimationsOfAnimatedSkeletons() {
        Array<SkeletonModel> skeletons = this.selectionMgr.getSelectedSkeletons();
        int index;
        for (index = skeletons.size - 1; index >= 0; --index) {
            SkeletonModel skeleton = skeletons.get(index);
            if (skeleton.visible && !skeleton.animations.isEmpty()) continue;
            skeletons.removeIndex(index);
        }
        if (skeletons.isEmpty()) {
            int skeletonCount = this.project.skeletons.size;
            for (index = 0; index < skeletonCount; ++index) {
                SkeletonModel projectSkeleton = this.project.skeletons.get(index);
                if (!projectSkeleton.visible || !projectSkeleton.animations.notEmpty()) continue;
                skeletons.add(projectSkeleton);
            }
        }
        Array<AnimationModel> result = new Array<>();
        int animatedCount = skeletons.size;
        for (index = 0; index < animatedCount; ++index) {
            AnimationModel animation = skeletons.get(index).getSelectedAnimation(true);
            if (animation == null) continue;
            result.add(animation);
        }
        return result;
    }

    public void invalidateActiveSkeleton() {
        this.activeSkeleton = null;
        this.animationBackHistory.clear();
        this.animationForwardHistory.clear();
    }

    public SkeletonModel getActiveSkeleton() {
        if (this.activeSkeleton != null && this.activeSkeleton.project != this.project) {
            this.activeSkeleton = null;
        }
        if (this.activeSkeleton != null && !this.project.skeletons.contains(this.activeSkeleton, true)) {
            this.activeSkeleton = null;
        }
        Array<SkeletonModel> skeletons = this.selectionMgr.getSelectedSkeletons();
        int index;
        for (index = skeletons.size - 1; index >= 0; --index) {
            SkeletonModel skeleton = skeletons.get(index);
            if (skeleton.visible && !skeleton.animations.isEmpty()) continue;
            skeletons.removeIndex(index);
        }
        if (skeletons.isEmpty()) {
            int skeletonCount = this.project.skeletons.size;
            for (index = 0; index < skeletonCount; ++index) {
                SkeletonModel projectSkeleton = this.project.skeletons.get(index);
                if (!projectSkeleton.visible || !projectSkeleton.animations.notEmpty()) continue;
                skeletons.add(projectSkeleton);
            }
        }
        if (skeletons.isEmpty()) {
            this.activeSkeleton = null;
            return null;
        }
        if (!skeletons.contains(this.activeSkeleton, true)) {
            this.activeSkeleton = skeletons.first();
            this.animationBackHistory.clear();
            this.animationForwardHistory.clear();
        }
        return this.activeSkeleton;
    }

    public SkeletonModel getActiveSkinSkeleton() {
        if (this.activeSkinSkeleton != null && this.activeSkinSkeleton.project != this.project) {
            this.activeSkinSkeleton = null;
        }
        if (this.activeSkinSkeleton != null && !this.project.skeletons.contains(this.activeSkinSkeleton, true)) {
            this.activeSkinSkeleton = null;
        }
        Array<SkeletonModel> skeletons = this.selectionMgr.getSelectedSkeletons();
        int index;
        for (index = skeletons.size - 1; index >= 0; --index) {
            SkeletonModel skeleton = skeletons.get(index);
            if (skeleton.visible && !skeleton.skins.isEmpty()) continue;
            skeletons.removeIndex(index);
        }
        if (skeletons.isEmpty()) {
            int skeletonCount = this.project.skeletons.size;
            for (index = 0; index < skeletonCount; ++index) {
                SkeletonModel projectSkeleton = this.project.skeletons.get(index);
                if (!projectSkeleton.visible || !projectSkeleton.skins.notEmpty()) continue;
                skeletons.add(projectSkeleton);
            }
        }
        if (skeletons.isEmpty()) {
            this.activeSkinSkeleton = null;
            return null;
        }
        if (!skeletons.contains(this.activeSkinSkeleton, true)) {
            this.activeSkinSkeleton = skeletons.first();
            this.skinBackHistory.clear();
            this.skinForwardHistory.clear();
        }
        return this.activeSkinSkeleton;
    }

    public void invalidateActiveSkinSkeleton() {
        this.activeSkinSkeleton = null;
        this.skinBackHistory.clear();
        this.skinForwardHistory.clear();
    }

    public float getMaxAnimationDuration() {
        return this.getMaxAnimationDuration(this.getActiveAnimations(this.tempListB));
    }

    public float getMaxAnimationDuration(Array<AnimationModel> animations) {
        float maxDuration = 0.0f;
        int count = animations.size;
        for (int j = 0; j < count; ++j) {
            AnimationModel animation = animations.get(j);
            if (animation == null) continue;
            maxDuration = Math.max(maxDuration, animations.get(j).getLastKeyTime());
        }
        return maxDuration;
    }

    public static void disposeLauncherFrame() {
        JFrame frame = launcherFrame;
        if (frame == null) {
            return;
        }
        frame.dispose();
        launcherFrame = null;
    }

    public static void main(String[] commandLineArgs) throws Exception {
        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("http.keepAlive", "true");
        EditorPools.register();
        CharArray alphabetBuilder = new CharArray();
        int[] alphabetCodes = new int[]{97, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 111, 112, 113, 114, 115, 116, 117, 118, 119, 120, 121, 122, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 49, 50, 51, 52, 53, 54, 55, 56, 57, 48, 46};
        for (int code : alphabetCodes) {
            alphabetBuilder.append((char)code);
        }
        if (!alphabetBuilder.toString().equals("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890.")) {
            ConsoleLog.info(ConsoleLog.integrityFailedMessage);
            Runtime.getRuntime().halt(1);
        }
        for (String arg : commandLineArgs) {
            if (arg.equals("--check") || arg.equals("--building")) {
                commandLineMode = true;
                boolean buildFailed = false;
                EditorGlobals.logDebug("Checking skin.json...");
                Lwjgl3FileHandle lwjgl3FileHandle = new Lwjgl3FileHandle("skin/skin.json", FileType.Internal);
                try {
                    new JsonReader().parse(lwjgl3FileHandle).require(SliderStyle.class.getName());
                }
                catch (Throwable skinError) {
                    buildFailed = true;
                    new RuntimeException("Error reading skin file: skin/skin.json", skinError).printStackTrace(System.out);
                }
                EditorGlobals.logDebug("Checking skin.atlas...");
                Lwjgl3FileHandle atlasFile = new Lwjgl3FileHandle("skin/skin.atlas", FileType.Internal);
                try {
                    new TextureAtlasData(atlasFile, atlasFile.parent(), false);
                }
                catch (Throwable atlasError) {
                    buildFailed = true;
                    new RuntimeException("Error reading atlas file: skin/skin.atlas", atlasError).printStackTrace(System.out);
                }
                EditorGlobals.logDebug("Checking native libraries...");
                try {
                    NativeLibraryLoader loader = new NativeLibraryLoader();
                    loader.load("gdx");
                    loader.load("gdx-freetype");
                }
                catch (Throwable nativeLibError) {
                    buildFailed = true;
                    new RuntimeException("Error loading native libraries.", nativeLibError).printStackTrace(System.out);
                }
                EditorGlobals.logDebug("Checking editor...");
                try {
                    new Editor();
                }
                catch (Throwable editorCreateError) {
                    buildFailed = true;
                    new RuntimeException("Error creating editor.", editorCreateError).printStackTrace(System.out);
                }
                if (buildFailed) {
                    throw new RuntimeException("Build failed!");
                }
                EditorGlobals.logInfo("Success!");
                return;
            }
        }
        synchronized (System.class) {
            if (System.getProperty("Rigflow", "false").equals("true")) {
                return;
            }
            System.setProperty("Rigflow", "true");
            launcherBuildVersion = launcherBuildNum;
            launcherFrame = launcherWindowRef;
            launcherVersion = launcherVersionRef;
            launcherInstance = launcherObjectRef;
            System.setProperty("java.util.logging.config.class", Object.class.getName());
            EditorGlobals.logInfo("Rigflow 1.0.0");
            EditorCommandLine commandLine = new EditorCommandLine(commandLineArgs);
            EditorGlobals.tempVec3A.set(0.0f, launcherBuildVersion, 1023.0f);
            EditorGlobals.editor = new Editor();
            int windowsIndex = EditorGlobals.getRequiredProperty("os.name").indexOf("Windows");
            if (windowsIndex > 0) {
                System.setProperty("os.name", EditorGlobals.getRequiredProperty("os.name").substring(windowsIndex));
            }
            System.setProperty("sun.java2d.d3d", "false");
            System.setProperty("sun.java2d.opengl", "false");
            System.setProperty("sun.java2d.noddraw", "true");
            System.setProperty("sun.java2d.uiScale", "1");
            UIManager.put("FileChooser.noPlacesBar", Boolean.TRUE);
            try {
                ImageIO.setUseCache(false);
            }
            catch (Throwable ignored) {
                // without the setting ImageIO only falls back to its disk cache
            }
            EditorGlobals.commandLine = commandLine;
            EditorGlobals.editor.headlessFlag = commandLine.versionOnly || commandLine.hasCleanCommands || commandLine.hasExportCommands || commandLine.hasImportCommands || commandLine.hasPackCommands || commandLine.hasUnpackCommands || commandLine.headless;
            if (!EventQueue.isDispatchThread()) {
                return;
            }
            Editor.runCommandLine(commandLine);
        }
    }

    private static void runCommandLine(EditorCommandLine editorCommandLine) throws Exception {
        GdxNativesLoader.disableNativesLoading = true;
        NativeLibraryLoader nativeLibraryLoader = new NativeLibraryLoader();
        nativeLibraryLoader.load("gdx");
        nativeLibraryLoader.load("gdx-freetype");
        if (editorCommandLine.headless) {
            EditorGlobals.editor.mainThread = Thread.currentThread();
            EditorGlobals.editor.mainThread.setName("Rigflow");
            EditorBootstrap.markPhase(EditorBootstrap.Phase.CORE_READY);
            UndoManager.setDisabled(true);
            HeadlessCommandRunner.runPendingCommands();
        } else {
            Class.forName("com.ownProject.rigflow.editor.app.LwjglEditorWindow").getDeclaredMethod("run").invoke(null);
        }
    }

    static {
        startupBanner = "";
        tempMatrix1 = new Matrix3();
        System.nanoTime();
    }
}

