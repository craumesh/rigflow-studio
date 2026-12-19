package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.compositing.SlotCompositingManager;
import com.ownProject.rigflow.editor.deform.WarpDeformerManager;
import com.ownProject.rigflow.editor.lipsync.MouthCue;
import com.ownProject.rigflow.editor.lipsync.RhubarbLipSyncImporter;
import com.ownProject.rigflow.editor.live.AnimationStateMachine;
import com.ownProject.rigflow.editor.live.LiveStudioPanel;
import com.ownProject.rigflow.editor.live.StageCameraRig;
import com.ownProject.rigflow.editor.nla.MotionStudioPanel;
import com.ownProject.rigflow.editor.nla.NlaSequencer;
import com.ownProject.rigflow.editor.nla.NlaTrack;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Companion sidecar persistence (<project>.sidecar.json), per-project isolation,
 * and snapshot undo/redo bridge for RigFlow's non-Kryo subsystems:
 * physics, puppet, NLA, warp deformers, compositing, state machine, stage camera, and lip-sync.
 *
 * Strictly preserves legacy .rigflow golden saves: sidecar files are ONLY written when
 * at least one subsystem actually contains user data.
 */
public final class ProjectSidecarStore {
    public static final int FORMAT_VERSION = 1;
    public static final String SIDECAR_SUFFIX = ".sidecar.json";

    public record SidecarUndoEntry(String label, String beforeJson, String afterJson) {}

    private static final int MAX_UNDO_DEPTH = 64;
    private static final Map<Project, String> PROJECT_SNAPSHOTS = new IdentityHashMap<>();
    private static final Deque<SidecarUndoEntry> UNDO_STACK = new ArrayDeque<>();
    private static final Deque<SidecarUndoEntry> REDO_STACK = new ArrayDeque<>();
    private static Project activeProject;

    private ProjectSidecarStore() {}

    public static FileHandle sidecarFileFor(FileHandle projectFile) {
        if (projectFile == null) {
            return null;
        }
        return new FileHandle(projectFile.file().getAbsolutePath() + SIDECAR_SUFFIX);
    }

    public static synchronized boolean hasActiveSidecarData() {
        return !SpringPhysicsManager.all().isEmpty()
                || !PuppetRigManager.allParameters().isEmpty()
                || !PuppetRigManager.allBindings().isEmpty()
                || !MotionStudioPanel.sequencer().tracks().isEmpty()
                || !MotionStudioPanel.mouthCues().isEmpty()
                || !WarpDeformerManager.all().isEmpty()
                || !SlotCompositingManager.all().isEmpty()
                || !LiveStudioPanel.stateMachine().states().isEmpty()
                || !LiveStudioPanel.cameraRig().keyframes().isEmpty();
    }

    public static synchronized String captureCurrentJson() {
        String physics = SpringPhysicsManager.exportJson();
        String puppet = PuppetRigManager.exportJson();
        String nla = MotionStudioPanel.sequencer().toJson();
        String warps = WarpDeformerManager.exportJson();
        String compositing = SlotCompositingManager.exportJson();
        String stateMachine = LiveStudioPanel.stateMachine().toJson();
        String stageCamera = LiveStudioPanel.cameraRig().toJson();
        String lipsync = RhubarbLipSyncImporter.toJson(MotionStudioPanel.mouthCues());
        return "{\"formatVersion\":" + FORMAT_VERSION
                + ",\"physics\":" + physics
                + ",\"puppet\":" + puppet
                + ",\"nla\":" + nla
                + ",\"warps\":" + warps
                + ",\"compositing\":" + compositing
                + ",\"stateMachine\":" + stateMachine
                + ",\"stageCamera\":" + stageCamera
                + ",\"lipsync\":" + lipsync
                + "}";
    }

    public static synchronized void clearAllManagers() {
        SpringPhysicsManager.clear();
        PuppetRigManager.clear();
        MotionStudioPanel.clearAll();
        WarpDeformerManager.clear();
        SlotCompositingManager.clear();
        LiveStudioPanel.cameraRig().clearKeyframes();
        LiveStudioPanel.cameraRig().reset();
        resetStateMachine(LiveStudioPanel.stateMachine());
    }

    public static synchronized void applyJson(String json) {
        if (json == null || json.isBlank()) {
            clearAllManagers();
            return;
        }
        JsonValue root = new JsonReader().parse(json);
        if (root == null || !root.isObject()) {
            return;
        }
        clearAllManagers();
        if (root.has("physics")) {
            SpringPhysicsManager.importJson(root.get("physics").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        if (root.has("puppet")) {
            PuppetRigManager.importJson(root.get("puppet").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        if (root.has("nla")) {
            NlaSequencer parsed = NlaSequencer.fromJson(root.get("nla").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
            for (NlaTrack t : parsed.tracks()) {
                MotionStudioPanel.sequencer().addTrack(t);
            }
        }
        if (root.has("warps")) {
            WarpDeformerManager.importJson(root.get("warps").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        if (root.has("compositing")) {
            SlotCompositingManager.importJson(root.get("compositing").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        if (root.has("stateMachine")) {
            AnimationStateMachine parsed = AnimationStateMachine.fromJson(
                    root.get("stateMachine").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
            copyStateMachineInto(parsed, LiveStudioPanel.stateMachine());
        }
        if (root.has("stageCamera")) {
            StageCameraRig cam = StageCameraRig.fromJson(
                    root.get("stageCamera").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
            StageCameraRig dst = LiveStudioPanel.cameraRig();
            dst.clearKeyframes();
            dst.currentX = cam.currentX;
            dst.currentY = cam.currentY;
            dst.currentZoom = cam.currentZoom;
            dst.currentRotationDeg = cam.currentRotationDeg;
            for (StageCameraRig.CameraKeyframe kf : cam.keyframes()) {
                dst.setKeyframe(kf);
            }
        }
        if (root.has("lipsync")) {
            List<MouthCue> cues = RhubarbLipSyncImporter.parseJson(
                    root.get("lipsync").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
            MotionStudioPanel.setMouthCues(cues);
        }
    }

    /** Returns true when current static sidecar state belongs to {@code project}. */
    public static synchronized boolean isSidecarOwnedBy(Project project) {
        if (project == null) {
            return false;
        }
        if (activeProject != null) {
            return activeProject == project;
        }
        return EditorGlobals.editor != null && EditorGlobals.editor.project == project;
    }

    /** Writes <project>.sidecar.json ONLY when {@code project} owns the active sidecar data. */
    public static synchronized boolean saveSidecarFor(Project project, FileHandle projectFile) throws IOException {
        if (project == null || projectFile == null || !isSidecarOwnedBy(project) || !hasActiveSidecarData()) {
            return false;
        }
        return saveSidecarFor(projectFile);
    }

    /** Loads <project>.sidecar.json if present alongside the project file and binds ownership to {@code project}. */
    public static synchronized boolean loadSidecarFor(Project project, FileHandle projectFile) throws IOException {
        if (projectFile == null) {
            return false;
        }
        FileHandle sidecar = sidecarFileFor(projectFile);
        if (sidecar == null || !sidecar.exists()) {
            return false;
        }
        if (project != null) {
            activeProject = project;
        }
        return loadSidecarFor(projectFile);
    }

    /** Writes <project>.sidecar.json ONLY when at least one sidecar subsystem has active data. */
    public static synchronized boolean saveSidecarFor(FileHandle projectFile) throws IOException {
        if (projectFile == null || !hasActiveSidecarData()) {
            return false;
        }
        Path target = sidecarFileFor(projectFile).file().toPath();
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        Files.writeString(target, captureCurrentJson(), StandardCharsets.UTF_8);
        return true;
    }

    /** Loads <project>.sidecar.json if present alongside the project file. */
    public static synchronized boolean loadSidecarFor(FileHandle projectFile) throws IOException {
        if (projectFile == null) {
            return false;
        }
        Path source = sidecarFileFor(projectFile).file().toPath();
        if (!Files.exists(source)) {
            return false;
        }
        applyJson(Files.readString(source, StandardCharsets.UTF_8));
        return true;
    }

    /** Switches active project isolation slot, preserving previous project's sidecars in memory. */
    public static synchronized void activateProject(Project nextProject) {
        if (activeProject == nextProject) {
            return;
        }
        if (activeProject != null) {
            if (hasActiveSidecarData()) {
                PROJECT_SNAPSHOTS.put(activeProject, captureCurrentJson());
            } else {
                PROJECT_SNAPSHOTS.remove(activeProject);
            }
        }
        activeProject = nextProject;
        UNDO_STACK.clear();
        REDO_STACK.clear();
        if (nextProject == null) {
            clearAllManagers();
            return;
        }
        String saved = PROJECT_SNAPSHOTS.get(nextProject);
        if (saved != null) {
            applyJson(saved);
        } else {
            clearAllManagers();
        }
    }

    /** Executes a sidecar mutation wrapped in snapshot undo/redo history. */
    public static synchronized void runUndoable(String label, Runnable mutation) {
        String before = captureCurrentJson();
        if (mutation != null) {
            mutation.run();
        }
        String after = captureCurrentJson();
        if (!before.equals(after)) {
            if (UNDO_STACK.size() >= MAX_UNDO_DEPTH) {
                UNDO_STACK.removeFirst();
            }
            UNDO_STACK.addLast(new SidecarUndoEntry(label == null ? "Sidecar Edit" : label, before, after));
            REDO_STACK.clear();
        }
    }

    public static synchronized boolean canUndo() {
        return !UNDO_STACK.isEmpty();
    }

    public static synchronized boolean canRedo() {
        return !REDO_STACK.isEmpty();
    }

    public static synchronized boolean undo() {
        if (UNDO_STACK.isEmpty()) {
            return false;
        }
        SidecarUndoEntry entry = UNDO_STACK.removeLast();
        REDO_STACK.addLast(entry);
        applyJson(entry.beforeJson());
        return true;
    }

    public static synchronized boolean redo() {
        if (REDO_STACK.isEmpty()) {
            return false;
        }
        SidecarUndoEntry entry = REDO_STACK.removeLast();
        UNDO_STACK.addLast(entry);
        applyJson(entry.afterJson());
        return true;
    }

    private static void resetStateMachine(AnimationStateMachine sm) {
        copyStateMachineInto(new AnimationStateMachine(), sm);
    }

    private static void copyStateMachineInto(AnimationStateMachine src, AnimationStateMachine dst) {
        try {
            for (String fieldName : new String[] { "paramTypes", "paramValues", "pendingTriggers", "states", "transitions" }) {
                var f = AnimationStateMachine.class.getDeclaredField(fieldName);
                f.setAccessible(true);
                Object srcVal = f.get(src);
                Object dstVal = f.get(dst);
                if (srcVal instanceof Map<?, ?> sm && dstVal instanceof Map dm) {
                    dm.clear();
                    dm.putAll(sm);
                } else if (srcVal instanceof List<?> sl && dstVal instanceof List dl) {
                    dl.clear();
                    dl.addAll(sl);
                }
            }
            for (String fieldName : new String[] { "entryStateId", "activeStateId", "previousStateId",
                    "stateTimeSec", "transitionElapsedSec", "transitionDurationSec" }) {
                var f = AnimationStateMachine.class.getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(dst, f.get(src));
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Failed to swap AnimationStateMachine snapshot", ex);
        }
    }
}
