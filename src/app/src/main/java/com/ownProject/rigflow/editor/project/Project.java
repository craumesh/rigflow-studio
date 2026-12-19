package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.editor.project.old.OldExportVideos;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import java.io.File;
import java.util.Locale;

public final class Project {
    @ModelField(id=4001, group="collection")
    public Array<SkeletonModel> skeletons = new Array<>();
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public String legacyName;
    @ModelField(id=5001, group="settings")
    public float fps = 30.0f;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public int legacyVersion;
    @ModelField(id=5002, group="settings")
    public boolean nonessential;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public String legacyImagesPath;
    @ModelField(id=9004, group="legacy")
    @Deprecated
    public ObjectMap legacySettings;
    @ModelField(id=5003, group="settings")
    public Vector3 viewportCameraPosition = new Vector3();
    @ModelField(id=5004, group="settings")
    public float viewportCameraZoom = 1.0f;
    @ModelField(id=9005, group="legacy")
    @Deprecated
    public Array[] legacyGroups;
    @ModelField(id=9006, group="legacy")
    @Deprecated
    public OldExportJson oldExportJson;
    @ModelField(id=9007, group="legacy")
    @Deprecated
    public OldExportBinary oldExportBinary;
    @ModelField(id=9008, group="legacy")
    @Deprecated
    public OldExportImages oldExportImages;
    @ModelField(id=5005, group="settings")
    public String versionString;
    @ModelField(id=5006, group="settings")
    public Vector3 setupCameraPosition = new Vector3();
    @ModelField(id=5007, group="settings")
    public float setupCameraZoom = 1.0f;
    @ModelField(id=5008, group="settings")
    public Vector3 animateCameraPosition = new Vector3();
    @ModelField(id=5009, group="settings")
    public float animateCameraZoom = 1.0f;
    @ModelField(id=9009, group="legacy")
    @Deprecated
    public OldExportVideos oldExportVideos;
    @ModelField(id=5010, group="settings")
    public String savedPath;
    @ModelField(id=5011, group="settings")
    public String lastExportPath;
    @ModelField(id=9010, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacySlotsFolder;
    @ModelField(id=9011, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacyAttachmentsFolder;
    @ModelField(id=9012, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacyConstraintsFolder;
    @ModelField(id=9013, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacyDrawOrderFolder;
    @ModelField(id=9014, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacySkinsFolder;
    @ModelField(id=9015, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacyAnimationsFolder;
    @ModelField(id=9016, group="legacy")
    @Deprecated
    public TreeFolderNodeModel legacyEventsFolder;
    @ModelField(id=5012, group="settings")
    public boolean limitImageScanning = true;
    @ModelField(id=4002, group="collection")
    public ObjectMap recentFilesByType = new ObjectMap();
    @ModelField(id=4003, group="collection")
    public ObjectMap recentDirsByType = new ObjectMap();
    @ModelField(id=5013, group="settings")
    public Vector3 previewSetupCameraPosition = new Vector3();
    @ModelField(id=5014, group="settings")
    public float previewSetupCameraZoom = 1.0f;
    @ModelField(id=5015, group="settings")
    public Vector3 previewAnimateCameraPosition = new Vector3();
    @ModelField(id=5016, group="settings")
    public float previewAnimateCameraZoom = 1.0f;
    @ModelField(id=5017, group="settings")
    public boolean autoKey = true;
    @ModelField(id=4004, group="collection")
    public ObjectMap savedExportSettings = new ObjectMap();
    public Array[] storedSelections = new Array[10];
    public String filePath;
    public String importDataPath;
    private final Vector3 savedViewportCameraPosition = new Vector3();
    public long backedUpStateHash;
    public long lastCheckedStateHash;
    public float fadeInProgress;
    public float fadeInAlpha;
    public final UnstableOrderedSet resizedImagePaths = new UnstableOrderedSet();

    public static Project createDefault() {
        Project project = new Project();
        SkeletonModel skeletonModel = project.addSkeleton("skeleton");
        AnimationModel animation = new AnimationModel();
        animation.skeleton = skeletonModel;
        animation.name = "animation";
        skeletonModel.animations.add(animation);
        skeletonModel.animationsRoot.addItem(animation, false);
        animation.setSelected(true);
        return project;
    }

    public SkeletonModel addSkeleton(String name) {
        SkeletonModel skeletonModel = new SkeletonModel();
        skeletonModel.project = this;
        skeletonModel.name = name;
        BoneModel bone = new BoneModel();
        bone.skeleton = skeletonModel;
        bone.name = "root";
        bone.length = 0.0f;
        bone.transformMode = TransformMode.normal;
        skeletonModel.addBone(bone);
        UndoManager.record(this.skeletons);
        this.skeletons.add(skeletonModel);
        return skeletonModel;
    }

    public void setFilePath(String path) {
        this.filePath = path == null ? null : new File(path).getAbsolutePath();
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            this.skeletons.get(j).makeImagesPathRelative();
            this.skeletons.get(j).makeAudioPathRelative();
        }
    }

    public void migrateLegacySettings() {
        if (this.legacySettings != null) {
            RecentPaths.recordRecentPath(RecentPathType.exportDir, true, (String)this.legacySettings.get("exportDir"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.exportFile, false, (String)this.legacySettings.get("export"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.exportSettings, false, (String)this.legacySettings.get("exportSave"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.importDataFile, false, (String)this.legacySettings.get("import"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.importProjectFile, false, (String)this.legacySettings.get("import"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.packInputDir, true, (String)this.legacySettings.get("packInput"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.packOutputDir, true, (String)this.legacySettings.get("packOutput"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.packSettings, false, (String)this.legacySettings.get("exportSave"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.unpackInputFile, false, (String)this.legacySettings.get("unpackInput"), this, false, true);
            RecentPaths.recordRecentPath(RecentPathType.unpackOutputDir, true, (String)this.legacySettings.get("unpackOutput"), this, false, true);
        }
        if (this.versionString != null) {
            this.versionString = this.versionString.toLowerCase(Locale.ROOT);
        }
        if (this.oldExportJson != null) {
            ExportSettings converted = this.oldExportJson.toExportJson();
            if (converted != null) {
                this.savedExportSettings.put(converted.name.toLowerCase(Locale.ROOT), converted);
            }
        }
        if (this.oldExportBinary != null) {
            ExportSettings converted = this.oldExportBinary.toExportBinary();
            if (converted != null) {
                this.savedExportSettings.put(converted.name.toLowerCase(Locale.ROOT), converted);
            }
        }
        if (this.oldExportImages != null) {
            ExportSettings converted = this.oldExportImages.toExportImage();
            if (converted != null) {
                this.savedExportSettings.put(converted.name.toLowerCase(Locale.ROOT), converted);
            }
        }
        if (this.oldExportVideos != null) {
            ExportSettings converted = this.oldExportVideos.toExportVideo();
            if (converted != null) {
                this.savedExportSettings.put(converted.name.toLowerCase(Locale.ROOT), converted);
            }
        }
    }

    public void storeViewState() {
        if (!EditorGlobals.editor.headlessFlag) {
            OrthographicCamera orthographicCamera = EditorGlobals.viewport.camera;
            this.viewportCameraPosition = orthographicCamera.position;
            this.viewportCameraZoom = orthographicCamera.zoom;
            this.setupCameraPosition = EditorGlobals.ui.viewportContainer.setupCamera.position;
            this.setupCameraZoom = EditorGlobals.ui.viewportContainer.setupCamera.zoom;
            this.animateCameraPosition = EditorGlobals.ui.viewportContainer.animateCamera.position;
            this.animateCameraZoom = EditorGlobals.ui.viewportContainer.animateCamera.zoom;
            this.previewSetupCameraPosition = EditorGlobals.ui.previewPanel.setupCamera.position;
            this.previewSetupCameraZoom = EditorGlobals.ui.previewPanel.setupCamera.zoom;
            this.previewAnimateCameraPosition = EditorGlobals.ui.previewPanel.animateCamera.position;
            this.previewAnimateCameraZoom = EditorGlobals.ui.previewPanel.animateCamera.zoom;
            this.savedViewportCameraPosition.set(this.viewportCameraPosition);
            Vector2 screenCenter = EditorGlobals.stage.stageToScreenCoordinates(EditorViewManager.getViewportCenter());
            EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(this.viewportCameraPosition.set(screenCenter.x, screenCenter.y, 0.0f)));
        }
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            this.skeletons.get(j).updateBoundsInSetupMode();
        }
    }

    public void restoreCameraPosition() {
        this.viewportCameraPosition.set(this.savedViewportCameraPosition);
    }

    public void updateSkeletons() {
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            this.skeletons.get(j).unloadResources();
        }
    }

    public SkeletonModel findSkeleton(String name) {
        Object[] skeletonItems = this.skeletons.items;
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = (SkeletonModel)skeletonItems[j];
            if (!skeletonModel.name.equals(name)) continue;
            return skeletonModel;
        }
        return null;
    }

    public Array<SkeletonModel> getExportSkeletons() {
        Array<SkeletonModel> exportSkeletons = new Array<>();
        for (SkeletonModel skeletonModel : EditorGlobals.editor.project.skeletons) {
            if (!skeletonModel.exportEnabled) continue;
            exportSkeletons.add(skeletonModel);
        }
        return exportSkeletons;
    }
}

