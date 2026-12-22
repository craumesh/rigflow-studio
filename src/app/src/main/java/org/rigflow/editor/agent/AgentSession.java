package org.rigflow.editor.agent;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.autorig.DrivenKeyEngine;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectIO;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe sandboxed session holding active project/skeleton/animation state,
 * workspace path-traversal guard, snapshot undo/redo history, driven keys, and tool audit log.
 */
public final class AgentSession {
    public record AuditEntry(long timestampMs, String toolName, boolean ok, String error) {}

    private record SessionSnapshot(String label, String sidecarJson, String drivenKeysJson, int boneCount, int slotCount) {}

    private static final int MAX_UNDO = 32;
    private Path workspaceRoot;
    private boolean allowExternalPaths;
    private Project project;
    private String activeSkeletonName = "skeleton";
    private String activeAnimationName = "idle";
    private final DrivenKeyEngine drivenKeys = new DrivenKeyEngine();
    private final Deque<SessionSnapshot> undoStack = new ArrayDeque<>();
    private final Deque<SessionSnapshot> redoStack = new ArrayDeque<>();
    private final List<AuditEntry> auditLog = new ArrayList<>();
    private final AtomicLong stateRevision = new AtomicLong(1);

    public AgentSession(Path workspaceRoot) {
        this.workspaceRoot = (workspaceRoot != null ? workspaceRoot : Path.of(".")).toAbsolutePath().normalize();
        this.allowExternalPaths = false;
        // Moving a slot to another bone copies models with the editor's ProjectIO, which only the GUI creates.
        if (EditorGlobals.editor != null && EditorGlobals.editor.headlessFlag && EditorGlobals.editor.projectIO == null) {
            EditorGlobals.editor.projectIO = new ProjectIO();
        }
    }

    public synchronized Path workspaceRoot() {
        return this.workspaceRoot;
    }

    public synchronized void setWorkspaceRoot(Path root) {
        if (root != null) {
            this.workspaceRoot = root.toAbsolutePath().normalize();
        }
    }

    public synchronized void setAllowExternalPaths(boolean allow) {
        this.allowExternalPaths = allow;
    }

    /** Resolves a user/LLM path strictly inside the workspace sandbox unless external access is allowed. */
    public synchronized Path resolveSafePath(String rawPath) throws IOException {
        if (rawPath == null || rawPath.isBlank()) {
            throw new IOException("Path must not be empty");
        }
        Path p = Path.of(rawPath);
        Path resolved = (p.isAbsolute() ? p : this.workspaceRoot.resolve(p)).toAbsolutePath().normalize();
        if (!this.allowExternalPaths && !resolved.startsWith(this.workspaceRoot)) {
            throw new SecurityException("Path escapes workspace sandbox: " + rawPath);
        }
        return resolved;
    }

    public synchronized Project ensureProject() {
        if (this.project == null) {
            this.project = new Project();
            this.project.fps = 30.0f;
            ProjectSidecarStore.activateProject(this.project);
        }
        return this.project;
    }

    public synchronized Project project() {
        return this.project;
    }

    public synchronized void setProject(Project project) {
        this.project = project;
        ProjectSidecarStore.activateProject(project);
        if (project != null && project.skeletons.notEmpty() && project.skeletons.first().name != null) {
            this.activeSkeletonName = project.skeletons.first().name;
        }
        this.stateRevision.incrementAndGet();
    }

    public synchronized SkeletonModel ensureActiveSkeleton(String optionalName) {
        Project proj = ensureProject();
        String wanted = (optionalName != null && !optionalName.isBlank()) ? optionalName.trim() : this.activeSkeletonName;
        for (SkeletonModel sk : proj.skeletons) {
            if (sk != null && wanted.equals(sk.name)) {
                this.activeSkeletonName = sk.name;
                return sk;
            }
        }
        if (proj.skeletons.notEmpty() && (optionalName == null || optionalName.isBlank())) {
            SkeletonModel first = proj.skeletons.first();
            this.activeSkeletonName = first.name == null ? "skeleton" : first.name;
            return first;
        }
        SkeletonModel sk = new SkeletonModel();
        sk.project = proj;
        sk.name = wanted;
        BoneModel root = new BoneModel();
        root.skeleton = sk;
        root.name = "root";
        root.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
        sk.bones.add(root);
        proj.skeletons.add(sk);
        this.activeSkeletonName = sk.name;
        this.stateRevision.incrementAndGet();
        return sk;
    }

    public synchronized AnimationModel ensureAnimation(SkeletonModel sk, String name) {
        String wanted = (name != null && !name.isBlank()) ? name.trim() : this.activeAnimationName;
        for (AnimationModel am : sk.animations) {
            if (am != null && wanted.equals(am.name)) {
                this.activeAnimationName = am.name;
                return am;
            }
        }
        AnimationModel am = new AnimationModel();
        am.skeleton = sk;
        am.name = wanted;
        sk.animations.add(am);
        this.activeAnimationName = wanted;
        this.stateRevision.incrementAndGet();
        return am;
    }

    public synchronized DrivenKeyEngine drivenKeys() {
        return this.drivenKeys;
    }

    public synchronized long stateRevision() {
        return this.stateRevision.get();
    }

    public synchronized void bumpRevision() {
        this.stateRevision.incrementAndGet();
    }

    public synchronized void pushUndoSnapshot(String label) {
        Project p = ensureProject();
        int bones = p.skeletons.notEmpty() ? p.skeletons.first().bones.size : 0;
        int slots = p.skeletons.notEmpty() ? p.skeletons.first().slots.size : 0;
        if (this.undoStack.size() >= MAX_UNDO) {
            this.undoStack.removeFirst();
        }
        this.undoStack.addLast(new SessionSnapshot(
                label, ProjectSidecarStore.captureCurrentJson(), this.drivenKeys.toJson(), bones, slots));
        this.redoStack.clear();
    }

    public synchronized boolean undo() {
        if (this.undoStack.isEmpty()) return false;
        Project p = ensureProject();
        int bones = p.skeletons.notEmpty() ? p.skeletons.first().bones.size : 0;
        int slots = p.skeletons.notEmpty() ? p.skeletons.first().slots.size : 0;
        this.redoStack.addLast(new SessionSnapshot(
                "redo", ProjectSidecarStore.captureCurrentJson(), this.drivenKeys.toJson(), bones, slots));
        SessionSnapshot snap = this.undoStack.removeLast();
        ProjectSidecarStore.applyJson(snap.sidecarJson());
        restoreDrivenKeys(snap.drivenKeysJson());
        this.stateRevision.incrementAndGet();
        return true;
    }

    public synchronized boolean redo() {
        if (this.redoStack.isEmpty()) return false;
        Project p = ensureProject();
        int bones = p.skeletons.notEmpty() ? p.skeletons.first().bones.size : 0;
        int slots = p.skeletons.notEmpty() ? p.skeletons.first().slots.size : 0;
        this.undoStack.addLast(new SessionSnapshot(
                "undo", ProjectSidecarStore.captureCurrentJson(), this.drivenKeys.toJson(), bones, slots));
        SessionSnapshot snap = this.redoStack.removeLast();
        ProjectSidecarStore.applyJson(snap.sidecarJson());
        restoreDrivenKeys(snap.drivenKeysJson());
        this.stateRevision.incrementAndGet();
        return true;
    }

    private void restoreDrivenKeys(String json) {
        this.drivenKeys.clear();
        DrivenKeyEngine parsed = DrivenKeyEngine.fromJson(json);
        for (DrivenKeyEngine.DrivenKeyRule r : parsed.all()) {
            this.drivenKeys.addOrUpdate(r);
        }
    }

    public synchronized void recordAudit(String toolName, boolean ok, String error) {
        this.auditLog.add(new AuditEntry(System.currentTimeMillis(), toolName, ok, error == null ? "" : error));
    }

    public synchronized List<AuditEntry> auditLog() {
        return List.copyOf(this.auditLog);
    }

    public synchronized String inspectStateJson() {
        Project p = ensureProject();
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"revision\":").append(this.stateRevision.get())
                .append(",\"fps\":").append(p.fps)
                .append(",\"workspace\":\"").append(AgentToolResult.escape(this.workspaceRoot.toString()))
                .append("\",\"undoDepth\":").append(this.undoStack.size())
                .append(",\"redoDepth\":").append(this.redoStack.size())
                .append(",\"skeletons\":[");
        for (int i = 0; i < p.skeletons.size; i++) {
            SkeletonModel sk = p.skeletons.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"name\":\"").append(AgentToolResult.escape(sk.name))
                    .append("\",\"bones\":").append(sk.bones.size)
                    .append(",\"slots\":").append(sk.slots.size)
                    .append(",\"animations\":").append(sk.animations.size)
                    .append(",\"ikConstraints\":").append(sk.ikConstraints.size)
                    .append(",\"imagesPath\":\"").append(AgentToolResult.escape(sk.imagesPath == null ? "" : sk.imagesPath))
                    .append("\"}");
        }
        sb.append("]}");
        return sb.toString();
    }
}
