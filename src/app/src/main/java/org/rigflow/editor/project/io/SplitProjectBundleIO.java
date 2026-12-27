package org.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.deform.WarpAnchors;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.nla.MotionStudioPanel;
import org.rigflow.editor.nla.NlaSequencer;
import org.rigflow.editor.nla.NlaTrack;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.puppet.PuppetRigManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Git-friendly split JSON folder project bundle (.rigflow-proj) IO with SHA-256 manifest checksums,
 * sidecar persistence (physics, puppet, nla, warps, compositing), and optional lossless Kryo
 * binary snapshot bridge (project.rigflow).
 */
public final class SplitProjectBundleIO {
    public static final int FORMAT_VERSION = 1;
    public static final String BUNDLE_EXTENSION = ".rigflow-proj";

    public record BundleSummary(Path bundleDir, int skeletonCount, int animationFileCount, boolean hasBinarySnapshot, int fileCount) {}

    public record LoadedBundle(Project project, Map<String, String> sidecars, boolean restoredFromBinarySnapshot) {}

    /** Editor-free runtime view of a split bundle for {@code rigflow-runtime.jar} consumers. */
    public record RuntimeBundle(SkeletonModel skeleton, Map<String, String> sidecars) {}

    private SplitProjectBundleIO() {}

    public static BundleSummary saveBundle(Project project, Path bundleDir, boolean includeBinarySnapshot) throws IOException {
        if (project == null) {
            throw new IllegalArgumentException("project must not be null");
        }
        Files.createDirectories(bundleDir);
        Path skelRoot = bundleDir.resolve("skeletons");
        Path sidecarsDir = bundleDir.resolve("sidecars");
        Files.createDirectories(skelRoot);
        Files.createDirectories(sidecarsDir);

        Map<String, String> checksums = new TreeMap<>();
        int animFiles = 0;

        // 1. project.json
        StringBuilder projJson = new StringBuilder(256);
        projJson.append("{\n")
                .append("  \"formatVersion\": ").append(FORMAT_VERSION).append(",\n")
                .append("  \"fps\": ").append(project.fps).append(",\n")
                .append("  \"nonessential\": ").append(project.nonessential).append(",\n")
                .append("  \"skeletons\": [");
        int skelCount = project.skeletons == null ? 0 : project.skeletons.size;
        for (int i = 0; i < skelCount; i++) {
            SkeletonModel sk = project.skeletons.get(i);
            String safeName = sanitizeSegment(sk != null && sk.name != null ? sk.name : "skeleton_" + i);
            if (i > 0) projJson.append(", ");
            projJson.append('"').append(esc(safeName)).append('"');
        }
        projJson.append("]\n}\n");
        writeAndHash(bundleDir, "project.json", projJson.toString(), checksums);

        // 2. Per-skeleton JSON + per-animation JSON files
        for (int i = 0; i < skelCount; i++) {
            SkeletonModel sk = project.skeletons.get(i);
            if (sk == null) continue;
            String safeSk = sanitizeSegment(sk.name != null ? sk.name : "skeleton_" + i);
            Path skDir = skelRoot.resolve(safeSk);
            Path animDir = skDir.resolve("animations");
            Files.createDirectories(animDir);

            String skRel = "skeletons/" + safeSk + "/skeleton.json";
            writeAndHash(bundleDir, skRel, serializeSkeleton(sk), checksums);

            if (sk.animations != null) {
                for (int ai = 0; ai < sk.animations.size; ai++) {
                    AnimationModel am = sk.animations.get(ai);
                    if (am == null) continue;
                    String safeAnim = sanitizeSegment(am.name != null ? am.name : "anim_" + ai);
                    String animRel = "skeletons/" + safeSk + "/animations/" + safeAnim + ".json";
                    String animJson = "{\n  \"name\": \"" + esc(am.name == null ? safeAnim : am.name)
                            + "\",\n  \"loop\": " + am.loopEnabled
                            + ",\n  \"export\": " + am.exportEnabled + "\n}\n";
                    writeAndHash(bundleDir, animRel, animJson, checksums);
                    animFiles++;
                }
            }
        }

        // 3. Sidecar managers (canonical JSON files)
        writeAndHash(bundleDir, "sidecars/physics.json", SpringPhysicsManager.exportJson(), checksums);
        writeAndHash(bundleDir, "sidecars/puppet.json", PuppetRigManager.exportJson(), checksums);
        writeAndHash(bundleDir, "sidecars/nla.json", MotionStudioPanel.sequencer().toJson(), checksums);
        writeAndHash(bundleDir, "sidecars/warps.json", WarpDeformerManager.exportJson(), checksums);
        writeAndHash(bundleDir, "sidecars/compositing.json", SlotCompositingManager.exportJson(), checksums);
        if (!org.rigflow.editor.live.LiveStudioPanel.stateMachine().states().isEmpty()) {
            writeAndHash(bundleDir, "sidecars/stateMachine.json",
                    org.rigflow.editor.live.LiveStudioPanel.stateMachine().toJson(), checksums);
        }

        // 4. Optional lossless Kryo snapshot (.rigflow)
        boolean wroteBinary = false;
        if (includeBinarySnapshot) {
            Path binPath = bundleDir.resolve("project.rigflow");
            try {
                ProjectIO io = new ProjectIO();
                io.saveProject(project, new FileHandle(binPath.toFile()), false);
                if (Files.exists(binPath)) {
                    checksums.put("project.rigflow", sha256Hex(Files.readAllBytes(binPath)));
                    wroteBinary = true;
                }
            } catch (Throwable ignored) {
                // Headless or partial test fixtures may lack full Kryo graph wiring; JSON files remain complete
            }
        }

        // 5. manifest.json (sorted deterministic SHA-256 checksums)
        StringBuilder manifest = new StringBuilder(512);
        manifest.append("{\n  \"formatVersion\": ").append(FORMAT_VERSION)
                .append(",\n  \"hasBinarySnapshot\": ").append(wroteBinary)
                .append(",\n  \"files\": {\n");
        int fi = 0;
        for (Map.Entry<String, String> e : checksums.entrySet()) {
            if (fi++ > 0) manifest.append(",\n");
            manifest.append("    \"").append(esc(e.getKey())).append("\": \"").append(e.getValue()).append('"');
        }
        manifest.append("\n  }\n}\n");
        Files.writeString(bundleDir.resolve("manifest.json"), manifest.toString(), StandardCharsets.UTF_8);

        return new BundleSummary(bundleDir, skelCount, animFiles, wroteBinary, checksums.size() + 1);
    }

    public static LoadedBundle loadBundle(Path bundleDir, boolean applySidecars) throws Exception {
        if (bundleDir == null || !Files.isDirectory(bundleDir)) {
            throw new IOException("Bundle directory not found: " + bundleDir);
        }
        Path projJsonPath = bundleDir.resolve("project.json");
        if (!Files.exists(projJsonPath)) {
            throw new IOException("Missing project.json in bundle: " + bundleDir);
        }
        // Reading the snapshot already makes its project the active one. When the bundle turns out to be unreadable, the
        // project that was open stays open, and its warp deformers and bindings have to be there.
        Project previous = ProjectSidecarStore.activeProject();
        try {
            return readBundle(bundleDir, projJsonPath, applySidecars);
        } catch (Throwable e) {
            ProjectSidecarStore.activateProject(previous);
            throw e;
        }
    }

    private static LoadedBundle readBundle(Path bundleDir, Path projJsonPath, boolean applySidecars) throws Exception {
        // First what most likely cannot be read, before anything is made active.
        Map<String, String> sidecars = readSidecars(bundleDir);
        if (applySidecars) {
            for (String json : sidecars.values()) new JsonReader().parse(json);
        }

        // Load optional lossless Kryo snapshot first if available
        Project project = null;
        boolean restoredBinary = false;
        Path binPath = bundleDir.resolve("project.rigflow");
        if (Files.exists(binPath)) {
            try {
                ProjectIO io = new ProjectIO();
                project = io.loadProject(new FileHandle(binPath.toFile()));
                restoredBinary = (project != null);
            } catch (Throwable ignored) {
                project = null;
            }
        }

        if (project == null) {
            project = new Project();
            JsonValue projRoot = new JsonReader().parse(Files.readString(projJsonPath, StandardCharsets.UTF_8));
            project.fps = projRoot.getFloat("fps", 30.0f);
            project.nonessential = projRoot.getBoolean("nonessential", false);
            JsonValue skArr = projRoot.get("skeletons");
            if (skArr != null && skArr.isArray()) {
                for (JsonValue s = skArr.child; s != null; s = s.next) {
                    String safeSk = sanitizeSegment(s.asString());
                    Path skFile = bundleDir.resolve("skeletons").resolve(safeSk).resolve("skeleton.json");
                    if (Files.exists(skFile)) {
                        SkeletonModel sk = deserializeSkeleton(Files.readString(skFile, StandardCharsets.UTF_8), project);
                        Path animDir = bundleDir.resolve("skeletons").resolve(safeSk).resolve("animations");
                        if (Files.isDirectory(animDir)) {
                            try (var stream = Files.list(animDir)) {
                                for (Path af : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                                    JsonValue ar = new JsonReader().parse(Files.readString(af, StandardCharsets.UTF_8));
                                    AnimationModel am = new AnimationModel();
                                    am.skeleton = sk;
                                    am.name = ar.getString("name", af.getFileName().toString().replace(".json", ""));
                                    am.loopEnabled = ar.getBoolean("loop", true);
                                    am.exportEnabled = ar.getBoolean("export", true);
                                    sk.animations.add(am);
                                }
                            }
                        }
                        project.skeletons.add(sk);
                    }
                }
            }
        }

        if (applySidecars) {
            ProjectSidecarStore.activateProject(project); // sets the data of the project that was active aside
            for (Map.Entry<String, String> sidecar : sidecars.entrySet()) {
                String json = sidecar.getValue();
                switch (sidecar.getKey()) {
                    case "physics" -> SpringPhysicsManager.importJson(json);
                    case "puppet" -> {
                        // The snapshot has brought the same bindings, and all bindings of a target add up.
                        PuppetRigManager.removeBindings(binding -> true);
                        PuppetRigManager.importJson(json);
                    }
                    case "nla" -> {
                        NlaSequencer parsed = NlaSequencer.fromJson(json);
                        MotionStudioPanel.sequencer().clear();
                        for (NlaTrack t : parsed.tracks()) {
                            MotionStudioPanel.sequencer().addTrack(t);
                        }
                    }
                    case "warps" -> WarpDeformerManager.importJson(json);
                    case "compositing" -> SlotCompositingManager.importJson(json);
                    case "stateMachine" -> org.rigflow.editor.live.LiveStudioPanel.stateMachine()
                            .replaceFrom(org.rigflow.editor.live.AnimationStateMachine.fromJson(json));
                }
            }
            WarpAnchors.resolve(project.skeletons);
            PuppetRigManager.evaluateGeneratedWarps();
        }

        return new LoadedBundle(project, sidecars, restoredBinary);
    }

    /**
     * Loads the first skeleton and raw sidecar JSON maps from a split bundle without instantiating
     * editor-only {@link Project} types, keeping {@code rigflow-runtime.jar} self-contained.
     */
    public static RuntimeBundle loadRuntimeBundle(Path bundleDir) throws IOException {
        Path projJsonPath = bundleDir.resolve("project.json");
        if (!Files.exists(projJsonPath)) {
            throw new IOException("Missing project.json in bundle: " + bundleDir);
        }
        SkeletonModel firstSkeleton = null;
        JsonValue projRoot = new JsonReader().parse(Files.readString(projJsonPath, StandardCharsets.UTF_8));
        JsonValue skArr = projRoot.get("skeletons");
        if (skArr != null && skArr.isArray() && skArr.child != null) {
            String safeSk = sanitizeSegment(skArr.child.asString());
            Path skFile = bundleDir.resolve("skeletons").resolve(safeSk).resolve("skeleton.json");
            if (Files.exists(skFile)) {
                firstSkeleton = deserializeSkeleton(Files.readString(skFile, StandardCharsets.UTF_8), null);
                Path animDir = bundleDir.resolve("skeletons").resolve(safeSk).resolve("animations");
                if (Files.isDirectory(animDir)) {
                    try (var stream = Files.list(animDir)) {
                        for (Path af : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                            JsonValue ar = new JsonReader().parse(Files.readString(af, StandardCharsets.UTF_8));
                            AnimationModel am = new AnimationModel();
                            am.skeleton = firstSkeleton;
                            am.name = ar.getString("name", af.getFileName().toString().replace(".json", ""));
                            am.loopEnabled = ar.getBoolean("loop", true);
                            am.exportEnabled = ar.getBoolean("export", true);
                            firstSkeleton.animations.add(am);
                        }
                    }
                }
            }
        }
        return new RuntimeBundle(firstSkeleton, readSidecars(bundleDir));
    }

    private static Map<String, String> readSidecars(Path bundleDir) throws IOException {
        Map<String, String> sidecars = new LinkedHashMap<>();
        for (String name : new String[] { "physics", "puppet", "nla", "warps", "compositing", "stateMachine" }) {
            Path f = bundleDir.resolve("sidecars").resolve(name + ".json");
            if (Files.exists(f)) {
                sidecars.put(name, Files.readString(f, StandardCharsets.UTF_8));
            }
        }
        return sidecars;
    }

    public static boolean verifyManifest(Path bundleDir) throws IOException {
        Path manifestPath = bundleDir.resolve("manifest.json");
        if (!Files.exists(manifestPath)) return false;
        JsonValue root = new JsonReader().parse(Files.readString(manifestPath, StandardCharsets.UTF_8));
        JsonValue files = root.get("files");
        if (files == null || !files.isObject()) return false;
        for (JsonValue f = files.child; f != null; f = f.next) {
            Path target = bundleDir.resolve(f.name);
            if (!Files.exists(target)) return false;
            String actual = sha256Hex(Files.readAllBytes(target));
            if (!actual.equals(f.asString())) return false;
        }
        return true;
    }

    private static String serializeSkeleton(SkeletonModel sk) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\n  \"name\": \"").append(esc(sk.name == null ? "skeleton" : sk.name))
                .append("\",\n  \"imagesPath\": \"").append(esc(sk.imagesPath == null ? "" : sk.imagesPath))
                .append("\",\n  \"bones\": [");
        if (sk.bones != null) {
            for (int i = 0; i < sk.bones.size; i++) {
                BoneModel b = sk.bones.get(i);
                if (i > 0) sb.append(',');
                sb.append("\n    {\"name\":\"").append(esc(b.name == null ? "bone_" + i : b.name))
                        .append("\",\"parent\":\"").append(esc(b.parent != null && b.parent.name != null ? b.parent.name : ""))
                        .append("\",\"x\":").append(b.setupX)
                        .append(",\"y\":").append(b.setupY)
                        .append(",\"rotation\":").append(b.setupRotation)
                        .append(",\"length\":").append(b.length).append('}');
            }
        }
        sb.append("\n  ],\n  \"slots\": [");
        if (sk.slots != null) {
            for (int i = 0; i < sk.slots.size; i++) {
                SlotModel s = sk.slots.get(i);
                if (i > 0) sb.append(',');
                sb.append("\n    {\"name\":\"").append(esc(s.name == null ? "slot_" + i : s.name))
                        .append("\",\"bone\":\"").append(esc(s.bone != null && s.bone.name != null ? s.bone.name : ""))
                        .append("\",\"visible\":").append(s.visible).append('}');
            }
        }
        sb.append("\n  ]\n}\n");
        return sb.toString();
    }

    private static SkeletonModel deserializeSkeleton(String json, Project project) {
        JsonValue root = new JsonReader().parse(json);
        SkeletonModel sk = new SkeletonModel();
        sk.project = project;
        sk.name = root.getString("name", "skeleton");
        sk.imagesPath = root.getString("imagesPath", "");
        Map<String, BoneModel> byName = new LinkedHashMap<>();
        Map<BoneModel, String> pendingParents = new LinkedHashMap<>();
        JsonValue bones = root.get("bones");
        if (bones != null && bones.isArray()) {
            for (JsonValue bn = bones.child; bn != null; bn = bn.next) {
                BoneModel b = new BoneModel();
                b.skeleton = sk;
                b.name = bn.getString("name", "bone");
                b.setupX = bn.getFloat("x", 0.0f);
                b.setupY = bn.getFloat("y", 0.0f);
                b.setupRotation = bn.getFloat("rotation", 0.0f);
                b.animateX = b.setupX;
                b.animateY = b.setupY;
                b.animateRotation = b.setupRotation;
                b.length = bn.getFloat("length", 0.0f);
                sk.bones.add(b);
                byName.put(b.name, b);
                String parent = bn.getString("parent", "");
                if (!parent.isEmpty()) pendingParents.put(b, parent);
            }
        }
        for (Map.Entry<BoneModel, String> e : pendingParents.entrySet()) {
            e.getKey().parent = byName.get(e.getValue());
        }
        JsonValue slots = root.get("slots");
        if (slots != null && slots.isArray()) {
            for (JsonValue sn = slots.child; sn != null; sn = sn.next) {
                SlotModel s = new SlotModel();
                s.skeleton = sk;
                s.name = sn.getString("name", "slot");
                s.bone = byName.get(sn.getString("bone", ""));
                s.visible = sn.getBoolean("visible", true);
                sk.slots.add(s);
            }
        }
        return sk;
    }

    private static void writeAndHash(Path root, String rel, String content, Map<String, String> checksums) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Path target = root.resolve(rel);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        checksums.put(rel, sha256Hex(bytes));
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sanitizeSegment(String name) {
        String clean = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.isBlank() ? "item" : clean;
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
