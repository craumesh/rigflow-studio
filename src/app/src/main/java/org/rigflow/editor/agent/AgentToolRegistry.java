package org.rigflow.editor.agent;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.autorig.AutoWeightEngine;
import org.rigflow.editor.autorig.DrivenKeyEngine;
import org.rigflow.editor.autorig.SmartMeshRemesher;
import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.SculptBrushEngine;
import org.rigflow.editor.deform.WarpAnchors;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.deform.WeightBrushAndSymmetryEngine;
import org.rigflow.editor.export.encoder.HeadlessGifEncoder;
import org.rigflow.editor.export.gltf.Gltf2DExporter;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.graph.modifiers.CurveModifier;
import org.rigflow.editor.images.BatchAssetRelinker;
import org.rigflow.editor.importer.layered.LayeredDocument;
import org.rigflow.editor.importer.layered.LayeredSkeletonBuilder;
import org.rigflow.editor.lipsync.MouthCue;
import org.rigflow.editor.lipsync.RhubarbLipSyncImporter;
import org.rigflow.editor.live.AnimationStateMachine;
import org.rigflow.editor.live.LiveStudioPanel;
import org.rigflow.editor.live.StageCameraRig;
import org.rigflow.editor.live.StagePostProcessConfig;
import org.rigflow.editor.mesh.NewAttachment;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.IkConstraintModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.nla.MotionStudioPanel;
import org.rigflow.editor.nla.NlaClip;
import org.rigflow.editor.nla.NlaTrack;
import org.rigflow.editor.physics.FabrikChainHelper;
import org.rigflow.editor.physics.PhysicsBaker;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.pipeline.ModernMediaExportBridge;
import org.rigflow.editor.pipeline.PolygonTightPacker;
import org.rigflow.editor.pose.BonePoseEntry;
import org.rigflow.editor.pose.PoseAsset;
import org.rigflow.editor.pose.PoseLibraryManager;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectIO;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.project.io.SplitProjectBundleIO;
import org.rigflow.editor.puppet.HeadTurnRigBuilder;
import org.rigflow.editor.puppet.KeyformPose;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PoseSnapshot;
import org.rigflow.editor.puppet.PuppetParameter;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.ColorTimeline;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.animation.ScaleTimeline;
import org.rigflow.editor.runtime.animation.Timeline;
import org.rigflow.editor.runtime.animation.TranslateTimeline;
import org.rigflow.editor.ui.StudioFileActions;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.editor.validation.RigIssue;
import org.rigflow.editor.validation.RigValidator;
import org.rigflow.editor.deform.VertexGlueLink;
import org.rigflow.editor.deform.VertexGlueManager;
import org.rigflow.editor.graph.KeyframeSimplifier;
import org.rigflow.editor.lipsync.AudioLipSyncAnalyzer;
import org.rigflow.editor.pose.PoseMirrorMapper;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;

/**
 * Central registry of all 43 end-to-end RigFlow LLM/MCP automation tools covering project lifecycle,
 * ingestion, auto-rigging, meshes, weights, warps, driven keys, physics, VTuber puppetry,
 * animation, NLA, lip-sync, state machines, stage output, validation, headless rendering, and export.
 * Also exports MCP, OpenAI, and Gemini function-calling JSON schemas.
 */
public final class AgentToolRegistry {
    private static final Map<String, AgentTool> TOOLS = new LinkedHashMap<>();

    static {
        registerBuiltInTools();
    }

    private AgentToolRegistry() {}

    public static synchronized void register(AgentTool tool) {
        if (tool != null && tool.name() != null && !tool.name().isBlank()) {
            TOOLS.put(tool.name(), tool);
        }
    }

    public static synchronized void unregister(String name) {
        if (name != null) TOOLS.remove(name);
    }

    public static synchronized AgentTool find(String name) {
        return name == null ? null : TOOLS.get(name);
    }

    public static synchronized List<AgentTool> all() {
        return Collections.unmodifiableList(new ArrayList<>(TOOLS.values()));
    }

    public static AgentToolResult invoke(AgentSession session, String toolName, JsonValue args) {
        AgentTool tool = find(toolName);
        if (tool == null) {
            session.recordAudit(toolName, false, "Unknown tool: " + toolName);
            return AgentToolResult.failure("Unknown tool: " + toolName);
        }
        try {
            // The steps of a recipe come through here one by one.
            boolean onModelThread = tool instanceof BuiltInTool && !"workflow.run_recipe".equals(toolName);
            AgentToolResult result = onModelThread(() -> {
                if (session.project() != null) {
                    ProjectSidecarStore.claimFor(session.project()); // or the tool would work on the rig of the project open in the editor
                }
                if (!tool.readOnly() && !"project.undo".equals(toolName) && !"project.redo".equals(toolName)) {
                    session.pushUndoSnapshot(toolName);
                }
                return onModelThread ? tool.execute(session, args) : null;
            });
            if (!onModelThread) {
                // The tool of a plugin may hand work to the main thread and wait for it, so it must not be on it.
                result = tool.execute(session, args);
            }
            session.bumpRevision();
            session.recordAudit(toolName, result.ok(), result.error());
            return result;
        } catch (Throwable ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            session.recordAudit(toolName, false, msg);
            return AgentToolResult.failure(msg);
        }
    }

    private static void registerBuiltInTools() {
        // --- 1. Project, Inspect, Render (7) ---
        add("project.create", "project", "Create a new empty RigFlow project and default skeleton.",
                obj("{\"name\":{\"type\":\"string\"},\"fps\":{\"type\":\"number\"}}"), false, (s, a) -> {
            Project p = new Project();
            p.fps = num(a, "fps", 30.0f);
            s.setProject(p);
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "name", "skeleton"));
            return AgentToolResult.success("{\"skeleton\":\"" + esc(sk.name) + "\",\"fps\":" + p.fps + "}");
        });
        add("project.open", "project", "Open a .rigflow project file or .rigflow-proj split JSON bundle.",
                obj("{\"path\":{\"type\":\"string\"}}"), false, (s, a) -> {
            Path path = s.resolveSafePath(str(a, "path", ""));
            if (Files.isDirectory(path)) {
                var loaded = SplitProjectBundleIO.loadBundle(path, true);
                s.setProject(loaded.project());
                loaded.project().skeletons.forEach(SkeletonModel::setToSetupPose);
                return AgentToolResult.success("{\"kind\":\"bundle\",\"skeletons\":" + loaded.project().skeletons.size + "}");
            }
            ProjectIO io = new ProjectIO();
            Project loaded = io.loadProject(new FileHandle(path.toFile()));
            s.setProject(loaded);
            loaded.skeletons.forEach(SkeletonModel::setToSetupPose);
            return AgentToolResult.success("{\"kind\":\"rigflow\",\"skeletons\":" + loaded.skeletons.size + "}");
        });
        add("project.save", "project", "Save active project to path: a .rigflow file with its sidecar, or a .rigflow-proj bundle for any other name (a bundle does not keep pictures and meshes). Without path it is project.rigflow.",
                obj("{\"path\":{\"type\":\"string\"},\"format\":{\"type\":\"string\"}}"), false, (s, a) -> {
            String path = str(a, "path", null);
            String fmt = str(a, "format", path == null ? "rigflow" : "bundle").toLowerCase(Locale.ROOT);
            if (path == null) path = "rigflow".equals(fmt) ? "project.rigflow" : "project" + SplitProjectBundleIO.BUNDLE_EXTENSION;
            Path out = s.resolveSafePath(path);
            if ("rigflow".equals(fmt) || out.toString().endsWith(".rigflow")) {
                ProjectIO io = new ProjectIO();
                FileHandle file = new FileHandle(out.toFile());
                if (!io.saveProject(s.ensureProject(), file, false)) {
                    return AgentToolResult.failure("Unable to write " + out);
                }
                if (!io.sidecarSaved) {
                    return AgentToolResult.failure("Wrote " + out + " but not " + out.getFileName() + ProjectSidecarStore.SIDECAR_SUFFIX
                            + ": the warp deformers, parameters, physics, and other sidecar data are not saved");
                }
                Path aside;
                try {
                    aside = ProjectSidecarStore.setStaleSidecarAside(s.ensureProject(), file);
                } catch (IOException e) {
                    return AgentToolResult.failure("Wrote " + out + ", but the sidecar file that was there could not be renamed and would be loaded with it: " + e);
                }
                return AgentToolResult.success("{\"saved\":\"" + esc(out.toString()) + "\"}",
                        aside == null ? List.of() : List.of("This project has no warp deformers, parameters, or other sidecar data. The sidecar file that was there is now " + aside.getFileName() + "."),
                        List.of(out.toString()));
            }
            var sum = SplitProjectBundleIO.saveBundle(s.ensureProject(), out, false);
            int left = 0;
            for (SkeletonModel sk : s.ensureProject().skeletons) left += sk.attachments.size;
            return AgentToolResult.success("{\"saved\":\"" + esc(out.toString()) + "\",\"files\":" + sum.fileCount() + "}",
                    left == 0 ? List.of() : List.of("A .rigflow-proj bundle does not keep pictures and meshes: " + left
                            + " attachments are not in it. Save to a path that ends in .rigflow to keep them."),
                    List.of(out.toString()));
        });
        add("project.inspect", "project", "Inspect active project state, skeletons, bones, slots, animations, and sidecars.",
                obj("{}"), true, (s, a) -> AgentToolResult.success(s.inspectStateJson()));
        add("project.undo", "project", "Undo the last sidecar/session mutation.",
                obj("{}"), false, (s, a) -> {
            boolean ok = s.undo();
            return AgentToolResult.success("{\"undone\":" + ok + "}");
        });
        add("project.redo", "project", "Redo a previously undone sidecar/session mutation.",
                obj("{}"), false, (s, a) -> {
            boolean ok = s.redo();
            return AgentToolResult.success("{\"redone\":" + ok + "}");
        });
        add("render.preview_snapshot", "render", "Render a headless Java2D PNG snapshot (textures, bones, warp grids, weight heatmaps, chroma/alpha) for visual LLM verification. Optional viewBounds [minX,minY,maxX,maxY] (world units) fixes the camera so snapshots of different poses line up.",
                obj("{\"outputPath\":{\"type\":\"string\"},\"imagesDir\":{\"type\":\"string\"},\"width\":{\"type\":\"integer\"},\"height\":{\"type\":\"integer\"},\"transparent\":{\"type\":\"boolean\"},\"backgroundMode\":{\"type\":\"string\"},\"drawBones\":{\"type\":\"boolean\"},\"drawGrid\":{\"type\":\"boolean\"},\"showWarpGrid\":{\"type\":\"boolean\"},\"showWeights\":{\"type\":\"boolean\"},\"scale\":{\"type\":\"number\"},\"viewBounds\":{\"type\":\"array\"}}"),
                true, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            Path out = s.resolveSafePath(str(a, "outputPath", "preview.png"));
            String imgDirStr = str(a, "imagesDir", "");
            Path imgRoot = imgDirStr.isBlank() ? null : s.resolveSafePath(imgDirStr);
            boolean transparent = bool(a, "transparent", false);
            String bgRaw = str(a, "backgroundMode", transparent ? "TRANSPARENT_ALPHA" : "NORMAL").toUpperCase(Locale.ROOT);
            StagePostProcessConfig.OutputMode bgMode = StagePostProcessConfig.OutputMode.valueOf(bgRaw);
            var base = new HeadlessRigPreviewRenderer.RenderOptions(
                    (int) num(a, "width", 512), (int) num(a, "height", 512),
                    transparent || bgMode == StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA,
                    bool(a, "drawGrid", true), bool(a, "drawBones", true), true, num(a, "scale", 1.0f));
            var rich = new HeadlessRigPreviewRenderer.RichRenderOptions(
                    base, imgRoot, true, bool(a, "showWarpGrid", true), bool(a, "showWeights", false), bgMode);
            List<String> warnings = new ArrayList<>();
            int outW = Math.max(64, Math.min(2048, base.width()));
            int outH = Math.max(64, Math.min(2048, base.height()));
            if (outW != base.width() || outH != base.height()) {
                warnings.add("size " + base.width() + "x" + base.height() + " clamped to " + outW + "x" + outH + " (allowed 64..2048)");
            }
            float[] view = readViewBounds(a);
            float[] camera = null;
            if (view != null) {
                float vw = view[2] - view[0], vh = view[3] - view[1];
                float sc = a.has("scale") ? num(a, "scale", 1.0f) : Math.min(outW / vw, outH / vh);
                camera = new float[] { outW * 0.5f - (view[0] + view[2]) * 0.5f * sc, outH * 0.5f + (view[1] + view[3]) * 0.5f * sc, sc };
            }
            BufferedImage img;
            try (PoseSnapshot before = PoseSnapshot.of(sk)) {
                HeadlessRigPreviewRenderer.solveActiveIkConstraints(sk);
                img = HeadlessRigPreviewRenderer.renderRichToImage(sk, rich, camera);
            }
            if (out.getParent() != null) Files.createDirectories(out.getParent());
            ImageIO.write(img, "PNG", out.toFile());
            return AgentToolResult.success("{\"png\":\"" + esc(out.toString()) + "\",\"width\":" + img.getWidth()
                    + ",\"height\":" + img.getHeight() + ",\"backgroundMode\":\"" + bgMode.name() + "\"}",
                    warnings, List.of(out.toString()));
        });

        // --- 2. Ingestion & Meshes (5) ---
        add("import.psd_or_kra", "import", "Import layered PSD or Krita KRA artwork into PNG assets, grouped bones, slots, and clipping masks.",
                obj("{\"path\":{\"type\":\"string\"},\"imagesDir\":{\"type\":\"string\"},\"autoLinkMasks\":{\"type\":\"boolean\"}}"), false, (s, a) -> {
            Path src = s.resolveSafePath(str(a, "path", ""));
            Path imgDir = s.resolveSafePath(str(a, "imagesDir", "layers_out"));
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            LayeredDocument doc = StudioFileActions.readLayeredDocument(src);
            var rep = LayeredSkeletonBuilder.importToProject(doc, imgDir, sk, bool(a, "autoLinkMasks", true));
            return AgentToolResult.success("{\"layers\":" + rep.layersImported() + ",\"pngs\":" + rep.pngsWritten()
                    + ",\"masks\":" + rep.maskLinksCreated() + ",\"groups\":" + rep.groupsCreated() + "}",
                    List.of(), List.of(imgDir.toString()));
        });
        add("import.svg", "import", "Parse an SVG vector file into triangulated mesh attachments.",
                obj("{\"path\":{\"type\":\"string\"},\"curveSegments\":{\"type\":\"integer\"}}"), false, (s, a) -> {
            Path src = s.resolveSafePath(str(a, "path", ""));
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            int count = StudioFileActions.importSvgIntoSkeleton(src, sk, (int) num(a, "curveSegments", 6));
            return AgentToolResult.success("{\"shapesImported\":" + count + "}");
        });
        add("import.image_attachment", "import", "Attach a PNG/image path as a region attachment on a slot.",
                obj("{\"slot\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"imagePath\":{\"type\":\"string\"},\"width\":{\"type\":\"number\"},\"height\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String slotName = str(a, "slot", "image_slot");
            List<String> warnings = new ArrayList<>();
            String image = str(a, "imagePath", "");
            String imagePath = image.isBlank() ? slotName : pathInImagesFolder(s, sk, image, warnings);
            SlotModel slot = findSlot(sk, slotName);
            String boneName = str(a, "bone", slot == null ? "root" : slot.bone.name);
            BoneModel bone = findOrCreateBone(sk, boneName);
            if (slot == null) {
                slot = findOrCreateSlot(sk, slotName, bone);
            } else {
                moveSlot(slot, bone, warnings);
            }
            RegionAttachmentModel reg = NewAttachment.placeFor(slot);
            reg.name = slotName;
            reg.width = num(a, "width", 128.0f);
            reg.height = num(a, "height", 128.0f);
            NewAttachment.addTo(slot, reg);
            reg.setImagePath(imagePath);
            return AgentToolResult.success("{\"slot\":\"" + esc(slot.name) + "\",\"bone\":\"" + esc(bone.name)
                    + "\",\"attachment\":\"" + esc(reg.name) + "\"}", warnings, List.of());
        });
        add("assets.relink_missing", "import", "Scan a directory and automatically relink moved or renamed image attachments.",
                obj("{\"imagesDir\":{\"type\":\"string\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            Path dir = s.resolveSafePath(str(a, "imagesDir", sk.imagesPath == null ? "." : sk.imagesPath));
            BatchAssetRelinker.RelinkReport rep = BatchAssetRelinker.relinkMissingAttachments(sk, dir, true);
            return AgentToolResult.success("{\"scanned\":" + rep.scanned() + ",\"relinked\":" + rep.relinked() + "}");
        });
        add("mesh.generate_smart_mesh", "mesh", "Convert a PNG/slot image into a Delaunay-triangulated smart mesh using alpha boundary tracing.",
                obj("{\"slot\":{\"type\":\"string\"},\"imagePath\":{\"type\":\"string\"},\"alphaThreshold\":{\"type\":\"integer\"},\"interiorStep\":{\"type\":\"integer\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String slotName = str(a, "slot", sk.slots.notEmpty() ? sk.slots.first().name : "mesh_slot");
            SlotModel slot = findSlot(sk, slotName);
            List<String> warnings = new ArrayList<>();
            String rawImg = str(a, "imagePath", "");
            BufferedImage img = null;
            String imagePath = "";
            if (!rawImg.isBlank()) {
                img = ImageIO.read(s.resolveSafePath(rawImg).toFile());
                if (img == null) return AgentToolResult.failure("Not a picture that can be read: " + rawImg);
                imagePath = pathInImagesFolder(s, sk, rawImg, warnings);
            } else {
                // Without a path, the picture that the slot shows or that has its name.
                AttachmentModel shown = slot == null ? null : slot.activeAttachment;
                String shownPath = shown instanceof RegionAttachmentModel r ? r.imagePath
                        : shown instanceof MeshAttachmentModel m ? m.imagePath : null;
                Path found = resolveSlotImageFile(s, sk, new String[] { shownPath, shown == null ? null : shown.name, slotName });
                if (found != null) {
                    img = ImageIO.read(found.toFile());
                    if (img == null) return AgentToolResult.failure("Not a picture that can be read: " + found);
                    imagePath = shownPath != null && !shownPath.isBlank() ? shownPath
                            : pathInImagesFolder(s, sk, found.toAbsolutePath().toString(), warnings);
                }
            }
            if (img == null) {
                img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
                for (int y = 4; y < 28; y++) for (int x = 4; x < 28; x++) img.setRGB(x, y, 0xFF38BDF8);
            }
            SmartMeshRemesher.MeshGeometry geom = SmartMeshRemesher.generateFromImage(
                    img, (int) num(a, "alphaThreshold", 128), 1.5f, (int) num(a, "interiorStep", 8));
            if (geom.triangles().length == 0) {
                return AgentToolResult.failure("No mesh: the opaque part of the picture is less than two pixels wide or high");
            }
            if (geom.droppedSpecks() > 0) {
                warnings.add(geom.droppedSpecks() + " specks of less than 12 opaque pixels are not part of the mesh");
            }
            if (slot == null) slot = findOrCreateSlot(sk, slotName, sk.bones.first());
            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.slot = slot;
            mesh.name = slotName + "_mesh";
            mesh.imagePath = imagePath;
            geom.applyTo(mesh, img.getWidth(), img.getHeight());
            NewAttachment.moveTo(NewAttachment.placeFor(slot), mesh, img.getWidth(), img.getHeight());
            NewAttachment.addTo(slot, mesh);
            return AgentToolResult.success("{\"slot\":\"" + esc(slot.name) + "\",\"bone\":\"" + esc(slot.bone.name)
                    + "\",\"attachment\":\"" + esc(mesh.name) + "\",\"imagePath\":\"" + esc(mesh.imagePath)
                    + "\",\"vertices\":" + (geom.verticesXY().length / 2)
                    + ",\"triangles\":" + (geom.triangles().length / 3) + "}", warnings, List.of());
        });

        // --- 3. Rigging, Constraints, Weights & Deformers (10) ---
        add("rig.apply_template", "rig", "Apply a parametric rig template (HUMANOID_GAME_2D, VTUBER_BUST_25D, VTUBER_FULL_BODY, CHIBI_SPRITE, QUADRUPED) with KO/EN slot auto-binding.",
                obj("{\"template\":{\"type\":\"string\"},\"height\":{\"type\":\"number\"},\"bindSlots\":{\"type\":\"boolean\"},\"attachPhysics\":{\"type\":\"boolean\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            AutoRigTemplateEngine.Template tpl = AutoRigTemplateEngine.Template.valueOf(
                    str(a, "template", "VTUBER_BUST_25D").toUpperCase(Locale.ROOT));
            var rep = AutoRigTemplateEngine.applyTemplate(
                    sk, tpl, num(a, "height", 450.0f), bool(a, "bindSlots", true), bool(a, "attachPhysics", true));
            return AgentToolResult.success("{\"template\":\"" + rep.template().name()
                    + "\",\"bonesCreated\":" + rep.bonesCreated()
                    + ",\"slotsBound\":" + rep.slotsBound()
                    + ",\"physicsChains\":" + rep.physicsChainsAdded()
                    + ",\"vtuberParamsInit\":" + rep.vtuberParamsInitialized() + "}");
        });
        add("bone.upsert", "rig", "Create or update a bone transform and parent link.",
                obj("{\"name\":{\"type\":\"string\"},\"parent\":{\"type\":\"string\"},\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"},\"rotation\":{\"type\":\"number\"},\"length\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String name = str(a, "name", "bone");
            BoneModel b = findOrCreateBone(sk, name);
            String parent = str(a, "parent", null);
            if (parent != null && !parent.isBlank() && !parent.equals(name)) {
                b.parent = findOrCreateBone(sk, parent);
            }
            if (a != null && a.has("x")) { b.setupX = num(a, "x", b.setupX); b.animateX = b.setupX; }
            if (a != null && a.has("y")) { b.setupY = num(a, "y", b.setupY); b.animateY = b.setupY; }
            if (a != null && a.has("rotation")) { b.setupRotation = num(a, "rotation", b.setupRotation); b.animateRotation = b.setupRotation; }
            if (a != null && a.has("length")) b.length = num(a, "length", b.length);
            refreshAnimatePose(sk, b);
            return AgentToolResult.success("{\"bone\":\"" + esc(b.name) + "\",\"totalBones\":" + sk.bones.size + "}");
        });
        add("bone.delete", "rig", "Delete a named non-root bone from the active skeleton.",
                obj("{\"name\":{\"type\":\"string\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String name = str(a, "name", "");
            boolean removed = false;
            for (int i = sk.bones.size - 1; i >= 0; i--) {
                BoneModel b = sk.bones.get(i);
                if (name.equals(b.name) && b.parent != null) {
                    sk.bones.removeIndex(i);
                    removed = true;
                }
            }
            return AgentToolResult.success("{\"removed\":" + removed + ",\"totalBones\":" + sk.bones.size + "}");
        });
        add("slot.upsert", "rig", "Create or update a slot binding, visibility, opacity, and optional extended blend mode.",
                obj("{\"name\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"visible\":{\"type\":\"boolean\"},\"opacity\":{\"type\":\"number\"},\"alpha\":{\"type\":\"number\"},\"blendMode\":{\"type\":\"string\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            BoneModel b = findOrCreateBone(sk, str(a, "bone", "root"));
            SlotModel sl = findOrCreateSlot(sk, str(a, "name", "slot"), b);
            List<String> warnings = new ArrayList<>();
            moveSlot(sl, b, warnings);
            sl.visible = bool(a, "visible", sl.visible);
            if (a != null && (a.has("opacity") || a.has("alpha"))) {
                float alpha = Math.max(0.0f, Math.min(1.0f, a.has("opacity") ? num(a, "opacity", 1.0f) : num(a, "alpha", 1.0f)));
                sl.setupColor.a = alpha;
                sl.animateColor.a = alpha;
            }
            if (a != null && (a.has("blendMode") || a.has("maskSlots"))) {
                SlotCompositingProfile cur = SlotCompositingManager.getProfile(sk.name, sl.name);
                ExtendedBlendMode bm = cur != null ? cur.blendMode() : ExtendedBlendMode.NORMAL;
                if (a.has("blendMode")) {
                    bm = ExtendedBlendMode.valueOf(str(a, "blendMode", "NORMAL").toUpperCase(Locale.ROOT));
                }
                List<String> masks = cur != null ? cur.maskSourceSlots() : List.of();
                boolean invMask = cur != null && cur.invertMask();
                JsonValue mArr = a.get("maskSlots");
                if (mArr != null && mArr.isArray()) {
                    List<String> nextMasks = new ArrayList<>();
                    for (JsonValue mv = mArr.child; mv != null; mv = mv.next) {
                        String mn = mv.asString();
                        if (mn != null && !mn.isBlank()) nextMasks.add(mn);
                    }
                    masks = nextMasks;
                    invMask = bool(a, "invertMask", false);
                }
                SlotCompositingProfile next = new SlotCompositingProfile(
                        sk.name, sl.name, bm, masks, invMask,
                        cur != null ? cur.emissiveTexturePath() : "",
                        cur != null ? cur.emissiveStrength() : 0.0f,
                        cur != null ? cur.normalMapPath() : "",
                        cur != null ? cur.rimLightStrength() : 0.0f);
                SlotCompositingManager.setProfile(next);
            }
            return AgentToolResult.success("{\"slot\":\"" + esc(sl.name) + "\",\"bone\":\"" + esc(sl.bone.name)
                    + "\",\"opacity\":" + sl.setupColor.a + "}", warnings, List.of());
        });
        add("ik.create_fabrik", "rig", "Create a 2-bone analytic / 3+ bone FABRIK IK constraint targeting a bone chain.",
                obj("{\"name\":{\"type\":\"string\"},\"startBone\":{\"type\":\"string\"},\"chainLength\":{\"type\":\"integer\"},\"targetBone\":{\"type\":\"string\"},\"bendPositive\":{\"type\":\"boolean\"},\"mix\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            BoneModel start = findOrCreateBone(sk, str(a, "startBone", sk.bones.first().name));
            var chain = FabrikChainHelper.collectChainFromBone(start, (int) num(a, "chainLength", 3));
            String targetName = str(a, "targetBone", "ik_target");
            boolean existed = sk.findBone(targetName) != null;
            BoneModel target = findOrCreateBone(sk, targetName);
            if (!existed && !chain.isEmpty()) {
                // Place newly created target bone at the chain's exact rest-pose tip instead of (0,0)!
                BoneModel last = chain.get(chain.size - 1);
                BoneWorldMatrix pose = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
                float[] m = pose.of(last);
                float[] parent = pose.of(target.parent);
                float[] localTip = BoneWorldMatrix.isFlat(parent) ? new float[2]
                        : BoneWorldMatrix.toLocal(parent, m[4] + m[0] * last.length, m[5] + m[2] * last.length);
                target.setupX = localTip[0];
                target.setupY = localTip[1];
                target.animateX = localTip[0];
                target.animateY = localTip[1];
            }
            IkConstraintModel ik = new IkConstraintModel();
            ik.skeleton = sk;
            ik.name = str(a, "name", "fabrik_ik");
            ik.targetBone = target;
            ik.setupBendDirection = bool(a, "bendPositive", true) ? 1 : -1;
            ik.setupMix = num(a, "mix", 1.0f);
            for (BoneModel bm : chain) ik.bones.add(bm);
            sk.ikConstraints.add(ik);
            if (!sk.constraints.contains(ik, true)) {
                sk.constraints.add(ik);
            }
            return AgentToolResult.success("{\"ik\":\"" + esc(ik.name) + "\",\"chainSize\":" + chain.size + "}");
        });
        add("weights.auto_bind", "weights", "Bind automatic top-4 normalized bone weights to a slot mesh via capsule distance heat diffusion.",
                obj("{\"slot\":{\"type\":\"string\"},\"bones\":{\"type\":\"array\"},\"falloffPower\":{\"type\":\"number\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            SlotModel sl = findSlot(sk, str(a, "slot", ""));
            if (sl == null || !(sl.activeAttachment instanceof MeshAttachmentModel mesh)) {
                return AgentToolResult.failure("Target slot does not hold a MeshAttachmentModel");
            }
            List<BoneModel> bones = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            JsonValue bArr = a != null ? a.get("bones") : null;
            if (bArr != null && bArr.isArray()) {
                for (JsonValue item = bArr.child; item != null; item = item.next) {
                    String bn = resolveBoneNameOrAlias(sk, item.asString());
                    BoneModel found = sk.findBone(bn);
                    if (found == null) {
                        warnings.add("There is no bone '" + item.asString() + "'.");
                    } else if (!bones.contains(found)) {
                        bones.add(found);
                    }
                }
            }
            if (bones.isEmpty()) {
                for (BoneModel b : sk.bones) bones.add(b);
                // A root that is only an origin has no part of the art to carry when other bones do.
                boolean sized = bones.stream().anyMatch(b -> b.length > 0.5f);
                if (sized) bones.removeIf(b -> b.length <= 0.5f && b.parent == null);
            }
            int verts = AutoWeightEngine.bindAutomaticWeights(mesh, bones, num(a, "falloffPower", 2.5f), 4);
            return AgentToolResult.success("{\"slot\":\"" + esc(sl.name) + "\",\"bonesUsed\":" + bones.size()
                    + ",\"weightedVertices\":" + verts + "}", warnings, List.of());
        });
        add("weights.edit", "weights", "Prune mesh vertex influences to maxBonesPerVertex (default 4) or mirror weights across X.",
                obj("{\"slot\":{\"type\":\"string\"},\"op\":{\"type\":\"string\"},\"maxBones\":{\"type\":\"integer\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            SlotModel sl = findSlot(sk, str(a, "slot", ""));
            if (sl == null || !(sl.activeAttachment instanceof MeshAttachmentModel mesh) || mesh.weights == null) {
                return AgentToolResult.failure("Weighted mesh not found on slot");
            }
            int changed = WeightBrushAndSymmetryEngine.pruneToMaxBones(mesh.weights, (int) num(a, "maxBones", 4));
            return AgentToolResult.success("{\"changedVertices\":" + changed + "}");
        });
        add("deform.create_warp", "deform", "Create an M x N Free-Form Warp Deformer lattice over target slots. It goes along with anchorBone; without one, with the bone of parentDeformer or the closest bone that carries all target slots.",
                obj("{\"id\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"slot\":{\"type\":\"string\"},\"slots\":{\"type\":\"array\"},\"targetSlots\":{\"type\":\"array\"},\"anchorBone\":{\"type\":\"string\"},\"parentDeformer\":{\"type\":\"string\"},\"cols\":{\"type\":\"integer\"},\"rows\":{\"type\":\"integer\"},\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"},\"width\":{\"type\":\"number\"},\"height\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String id = str(a, "id", "warp_" + (WarpDeformerManager.all().size() + 1));
            List<String> targetSlots = new ArrayList<>();
            if (a != null && a.has("slot") && !a.get("slot").isNull()) {
                String slName = a.getString("slot");
                if (!slName.isBlank()) targetSlots.add(slName);
            }
            for (String arrKey : new String[] { "targetSlots", "slots" }) {
                JsonValue tsArr = a != null ? a.get(arrKey) : null;
                if (tsArr != null && tsArr.isArray()) {
                    for (JsonValue item = tsArr.child; item != null; item = item.next) {
                        String slName = item.asString();
                        if (slName != null && !slName.isBlank() && !targetSlots.contains(slName)) {
                            targetSlots.add(slName);
                        }
                    }
                }
            }
            boolean hasExplicitBounds = a != null && (a.has("x") || a.has("y") || a.has("width") || a.has("height"));
            float wx = -64.0f, wy = -64.0f, ww = 128.0f, wh = 128.0f;
            if (!hasExplicitBounds && !targetSlots.isEmpty()) {
                float[] bounds = computeSlotsWorldBounds(sk, targetSlots);
                if (bounds != null) {
                    float pad = num(a, "pad", 0.0f);
                    ww = Math.max(16.0f, (bounds[2] - bounds[0]) + pad * 2.0f);
                    wh = Math.max(16.0f, (bounds[3] - bounds[1]) + pad * 2.0f);
                    wx = (bounds[0] + bounds[2] - ww) * 0.5f;
                    wy = (bounds[1] + bounds[3] - wh) * 0.5f;
                }
            }
            WarpDeformer d = WarpDeformer.createUniform(id, str(a, "name", id), sk.name,
                    (int) num(a, "cols", 3), (int) num(a, "rows", 3),
                    num(a, "x", wx), num(a, "y", wy), num(a, "width", ww), num(a, "height", wh), targetSlots);
            String parentDef = str(a, "parentDeformer", str(a, "parentDeformerId", str(a, "parentWarp", "")));
            if (!parentDef.isBlank()) d.parentDeformerId = parentDef;
            String anchorBone = str(a, "anchorBone", "");
            BoneModel anchor = anchorBone.isBlank() ? WarpAnchors.defaultBone(sk, d) : sk.findBone(anchorBone);
            if (anchor == null && !anchorBone.isBlank()) {
                return AgentToolResult.failure("anchorBone not found: " + anchorBone);
            }
            if (anchor != null && !WarpAnchors.anchorTo(d, anchor)) {
                return AgentToolResult.failure("Bone '" + anchor.name + "' is scaled to nothing and cannot carry a warp deformer");
            }
            WarpDeformerManager.addOrUpdate(d);
            return AgentToolResult.success("{\"id\":\"" + esc(d.id) + "\",\"cols\":" + d.cols + ",\"rows\":" + d.rows
                    + ",\"parentDeformer\":\"" + esc(d.parentDeformerId != null ? d.parentDeformerId : "")
                    + "\",\"anchorBone\":\"" + esc(d.anchorBone != null ? d.anchorBone : "")
                    + "\",\"targetSlots\":" + d.targetSlotNames.size() + "}");
        });
        add("deform.sculpt_and_glue", "deform", "Apply a SculptBrushEngine stroke (GRAB/INFLATE/PINCH/SMOOTH) and optional VertexGlue seam stitching between two mesh slots.",
                obj("{\"slot\":{\"type\":\"string\"},\"mode\":{\"type\":\"string\"},\"falloff\":{\"type\":\"string\"},\"cx\":{\"type\":\"number\"},\"cy\":{\"type\":\"number\"},\"dx\":{\"type\":\"number\"},\"dy\":{\"type\":\"number\"},\"radius\":{\"type\":\"number\"},\"strength\":{\"type\":\"number\"},\"symmetryX\":{\"type\":\"boolean\"},\"symmetryAxisX\":{\"type\":\"number\"},\"glueTargetSlot\":{\"type\":\"string\"},\"glueMaxDist\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            SlotModel sl = findSlot(sk, str(a, "slot", ""));
            if (sl == null || !(sl.activeAttachment instanceof MeshAttachmentModel mesh)) {
                return AgentToolResult.failure("Mesh slot not found");
            }
            float[] arr = mesh.vertices.toArray();
            SculptBrushEngine.BrushType brushType = SculptBrushEngine.BrushType.valueOf(
                    str(a, "mode", "INFLATE").toUpperCase(Locale.ROOT));
            SculptBrushEngine.FalloffCurve falloff = SculptBrushEngine.FalloffCurve.valueOf(
                    str(a, "falloff", "SMOOTHSTEP").toUpperCase(Locale.ROOT));
            SculptBrushEngine.BrushSettings settings = new SculptBrushEngine.BrushSettings(
                    brushType, falloff,
                    num(a, "radius", 50), num(a, "strength", 0.5f),
                    bool(a, "symmetryX", false), num(a, "symmetryAxisX", 0));
            int affected = SculptBrushEngine.applyStroke(
                    arr, 2, mesh.triangles != null ? mesh.triangles.toArray() : new short[0],
                    num(a, "cx", 0), num(a, "cy", 0), num(a, "dx", 0), num(a, "dy", 0), settings);
            int glued = 0;
            String glueTarget = str(a, "glueTargetSlot", "");
            if (!glueTarget.isBlank()) {
                SlotModel slB = findSlot(sk, glueTarget);
                if (slB != null && slB.activeAttachment instanceof MeshAttachmentModel meshB) {
                    float[] arrB = meshB.vertices.toArray();
                    List<VertexGlueLink> links = VertexGlueManager.autoGlueSeam(
                            sk.name, sl.name, arr, 2, slB.name, arrB, 2,
                            num(a, "glueMaxDist", 8.0f), 0.5f);
                    glued = VertexGlueManager.solveGlue(arr, 2, arrB, 2, links);
                    meshB.vertices.clear();
                    meshB.vertices.addAll(arrB);
                    new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).bindPositions(meshB);
                }
            }
            mesh.vertices.clear();
            mesh.vertices.addAll(arr);
            new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).bindPositions(mesh);
            return AgentToolResult.success("{\"mode\":\"" + brushType.name() + "\",\"vertices\":" + (arr.length / 2)
                    + ",\"affected\":" + affected + ",\"gluedVertices\":" + glued + "}");
        });
        add("driven_key.upsert", "rig", "Register a curve-driven key rule mapping a source bone/parameter to a target bone property.",
                obj("{\"id\":{\"type\":\"string\"},\"source\":{\"type\":\"string\"},\"sourceIsParam\":{\"type\":\"boolean\"},\"targetBone\":{\"type\":\"string\"},\"in0\":{\"type\":\"number\"},\"out0\":{\"type\":\"number\"},\"in1\":{\"type\":\"number\"},\"out1\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            var rule = new DrivenKeyEngine.DrivenKeyRule(
                    str(a, "id", "dk_1"),
                    str(a, "source", "ParamAngleX"),
                    DrivenKeyEngine.Property.ROTATION,
                    bool(a, "sourceIsParam", true),
                    str(a, "targetBone", "head"),
                    DrivenKeyEngine.Property.TRANSLATE_Y,
                    true, true,
                    List.of(new DrivenKeyEngine.CurvePoint(num(a, "in0", -30), num(a, "out0", -5)),
                            new DrivenKeyEngine.CurvePoint(num(a, "in1", 30), num(a, "out1", 5))));
            s.drivenKeys().addOrUpdate(rule);
            return AgentToolResult.success("{\"id\":\"" + esc(rule.id()) + "\",\"totalRules\":" + s.drivenKeys().all().size() + "}");
        });

        // --- 4. Physics & VTuber Puppet (7) ---
        add("physics.add_spring_chain", "physics", "Attach a 2D spring physics preset (HAIR_SILKY, HAIR_BOUNCY, RIBBON_CAPE, SOFT_JIGGLE, TAIL_HEAVY, EARS_SPRINGY) to bones. Optional overrides: inertia, strength, damping, mass, minAngleDeg, maxAngleDeg, rotateMix.",
                obj("{\"id\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"bones\":{\"type\":\"array\"},\"preset\":{\"type\":\"string\"},\"inertia\":{\"type\":\"number\"},\"strength\":{\"type\":\"number\"},\"damping\":{\"type\":\"number\"},\"mass\":{\"type\":\"number\"},\"minAngleDeg\":{\"type\":\"number\"},\"maxAngleDeg\":{\"type\":\"number\"},\"rotateMix\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            List<String> chainBones = new ArrayList<>();
            JsonValue bArr = a != null ? a.get("bones") : null;
            if (bArr != null && bArr.isArray()) {
                for (JsonValue item = bArr.child; item != null; item = item.next) {
                    String bn = resolveBoneNameOrAlias(sk, item.asString());
                    if (bn != null && !bn.isBlank() && !chainBones.contains(bn)) {
                        chainBones.add(bn);
                    }
                }
            }
            if (chainBones.isEmpty()) {
                String fallbackBone = sk.bones.notEmpty() ? sk.bones.first().name : "root";
                chainBones.add(resolveBoneNameOrAlias(sk, str(a, "bone", fallbackBone)));
            }
            SpringPhysicsConfig.Preset preset = SpringPhysicsConfig.Preset.valueOf(
                    str(a, "preset", "HAIR_SILKY").toUpperCase(Locale.ROOT));
            String id = str(a, "id", "phys_" + chainBones.get(0));
            SpringPhysicsConfig p = SpringPhysicsConfig.fromPreset(id, str(a, "name", id), sk.name, chainBones, preset);
            // Optional per-chain tuning on top of the preset (the record's compact constructor clamps every value).
            SpringPhysicsConfig cfg = new SpringPhysicsConfig(p.id(), p.name(), p.skeletonName(), p.boneNames(), p.enabled(),
                    p.order(), num(a, "inertia", p.inertia()), num(a, "strength", p.strength()), num(a, "damping", p.damping()),
                    num(a, "mass", p.mass()), p.gravityX(), p.gravityY(), p.windX(), p.windY(), p.windFrequency(),
                    num(a, "minAngleDeg", p.minAngleDeg()), num(a, "maxAngleDeg", p.maxAngleDeg()),
                    num(a, "rotateMix", p.rotateMix()), p.translateMix(), p.scaleMix(), p.limitTranslation(), p.stepRate());
            SpringPhysicsManager.addOrUpdate(cfg);
            return AgentToolResult.success("{\"id\":\"" + esc(cfg.id()) + "\",\"preset\":\"" + preset.name()
                    + "\",\"bones\":" + cfg.boneNames().size() + "}");
        });
        add("physics.bake_to_animation", "physics", "Bake active spring physics simulation into simplified animation keyframes.",
                obj("{\"animation\":{\"type\":\"string\"},\"durationSec\":{\"type\":\"number\"},\"fps\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            AnimationModel am = s.ensureAnimation(sk, str(a, "animation", "physics_bake"));
            List<SpringPhysicsConfig> cfgs = SpringPhysicsManager.forSkeleton(sk.name);
            if (cfgs.isEmpty()) {
                return AgentToolResult.success("{\"bakedKeys\":0}");
            }
            float fps = Math.max(1.0f, num(a, "fps", 30.0f));
            float endFrame = Math.max(1.0f, num(a, "durationSec", 1.0f) * fps);
            var res = PhysicsBaker.bakeToKeyframes(sk, am, cfgs, 0.0f, endFrame, 1.0f, 0.5f, false);
            return AgentToolResult.success("{\"animation\":\"" + esc(am.name) + "\",\"bakedKeys\":" + res.keysWritten() + "}");
        });
        add("puppet.init_vtuber_params", "puppet", "Initialize the 16 standard VTuber/2.5D puppet parameters.",
                obj("{}"), false, (s, a) -> {
            PuppetRigManager.initializeStandardVtuberRig();
            return AgentToolResult.success("{\"parameters\":" + PuppetRigManager.allParameters().size() + "}");
        });
        add("puppet.bind_keyforms", "puppet", "Create a 1D or 2D parameter binding (bone, slot opacity, slot draw-order, ArtMesh vertex morph, or hierarchical WarpDeformer) with keyform poses.",
                obj("{\"id\":{\"type\":\"string\"},\"param\":{\"type\":\"string\"},\"paramX\":{\"type\":\"string\"},\"paramY\":{\"type\":\"string\"},\"targetBone\":{\"type\":\"string\"},\"targetSlot\":{\"type\":\"string\"},\"targetDrawOrderSlot\":{\"type\":\"string\"},\"targetMeshSlot\":{\"type\":\"string\"},\"meshMode\":{\"type\":\"string\"},\"targetWarp\":{\"type\":\"string\"},\"warpMode\":{\"type\":\"string\"},\"strength\":{\"type\":\"number\"},\"maxYawDeg\":{\"type\":\"number\"},\"maxPitchDeg\":{\"type\":\"number\"},\"depthScale\":{\"type\":\"number\"},\"zOffset\":{\"type\":\"number\"},\"pivotYFrac\":{\"type\":\"number\"},\"nearFill\":{\"type\":\"number\"},\"sideBias\":{\"type\":\"number\"},\"rootZScale\":{\"type\":\"number\"},\"anchorNx\":{\"type\":\"number\"},\"anchorNy\":{\"type\":\"number\"},\"stops\":{\"type\":\"array\"},\"minOpacity\":{\"type\":\"number\"},\"midOpacity\":{\"type\":\"number\"},\"maxOpacity\":{\"type\":\"number\"},\"minOrder\":{\"type\":\"number\"},\"midOrder\":{\"type\":\"number\"},\"maxOrder\":{\"type\":\"number\"},\"minDx\":{\"type\":\"number\"},\"maxDx\":{\"type\":\"number\"},\"minDy\":{\"type\":\"number\"},\"maxDy\":{\"type\":\"number\"},\"minRot\":{\"type\":\"number\"},\"maxRot\":{\"type\":\"number\"},\"minScaleX\":{\"type\":\"number\"},\"maxScaleX\":{\"type\":\"number\"},\"minScaleY\":{\"type\":\"number\"},\"maxScaleY\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            PuppetRigManager.initializeStandardVtuberRig();
            String paramName = str(a, "param", "ParamAngleX");
            String targetWarp = str(a, "targetWarp", "");
            String targetSlot = str(a, "targetSlot", "");
            String targetDrawOrderSlot = str(a, "targetDrawOrderSlot", "");
            String targetMeshSlot = str(a, "targetMeshSlot", "");
            PuppetParameter pp = PuppetRigManager.getParameter(paramName);
            float pMin = pp != null ? pp.min() : -30.0f;
            float pMax = pp != null ? pp.max() : 30.0f;
            float pMid = pp != null ? pp.defaultValue() : 0.0f;
            boolean lowerUnipolar = Math.abs(pMid - pMin) < 1.0e-5f && pMax > pMin;
            boolean upperUnipolar = !lowerUnipolar && Math.abs(pMid - pMax) < 1.0e-5f && pMax > pMin;
            float[] stops = (lowerUnipolar || upperUnipolar)
                    ? new float[] { pMin, pMin + (pMax - pMin) * 0.5f, pMax }
                    : new float[] { pMin, pMid, pMax };
            JsonValue stopsArr = a != null ? a.get("stops") : null;
            if (stopsArr != null && stopsArr.isArray() && stopsArr.size == 3) {
                stops = new float[] { stopsArr.getFloat(0), stopsArr.getFloat(1), stopsArr.getFloat(2) };
            }

            if (!targetDrawOrderSlot.isBlank()) {
                String bindingId = str(a, "id", "bind_order_" + targetDrawOrderSlot + "_" + paramName);
                float minOrd = num(a, "minOrder", 0.0f);
                float midOrd = num(a, "midOrder", 0.0f);
                float maxOrd = num(a, "maxOrder", 0.0f);
                ParameterBinding b = new ParameterBinding(
                        bindingId, ParameterBinding.TargetKind.SLOT_DRAW_ORDER, targetDrawOrderSlot,
                        List.of(paramName), List.of(stops), 0, 0, true);
                b.setKeyform(new KeyformPose(minOrd, 0, 0, 0, 0, 0, null), 0);
                b.setKeyform(new KeyformPose(midOrd, 0, 0, 0, 0, 0, null), 1);
                b.setKeyform(new KeyformPose(maxOrd, 0, 0, 0, 0, 0, null), 2);
                PuppetRigManager.addBinding(b);
                return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"targetKind\":\"SLOT_DRAW_ORDER\",\"totalBindings\":"
                        + PuppetRigManager.allBindings().size() + "}");
            }

            if (!targetMeshSlot.isBlank()) {
                SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
                SlotModel sl = findSlot(sk, targetMeshSlot);
                if (sl == null || !(sl.activeAttachment instanceof MeshAttachmentModel mesh) || mesh.vertices == null) {
                    return AgentToolResult.failure("Mesh slot not found for MESH_VERTICES binding: " + targetMeshSlot);
                }
                String meshMode = str(a, "meshMode", "face_jaw_3565").toLowerCase(Locale.ROOT);
                float strength = num(a, "strength", 1.0f);
                String bindingId = str(a, "id", "bind_mesh_" + targetMeshSlot + "_" + paramName);
                float[] minVd = buildArtMeshKeyformDelta(sl, mesh, meshMode, -1.0f * strength);
                float[] maxVd = buildArtMeshKeyformDelta(sl, mesh, meshMode, 1.0f * strength);
                ParameterBinding b = new ParameterBinding(
                        bindingId, ParameterBinding.TargetKind.MESH_VERTICES, targetMeshSlot,
                        List.of(paramName), List.of(stops), 0, 0, true);
                b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, minVd), 0);
                b.setKeyform(KeyformPose.IDENTITY, 1);
                b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, maxVd), 2);
                PuppetRigManager.addBinding(b);
                return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"targetKind\":\"MESH_VERTICES\",\"vertices\":"
                        + (mesh.vertices.size / 2) + ",\"totalBindings\":" + PuppetRigManager.allBindings().size() + "}");
            }

            if (!targetSlot.isBlank()) {
                String bindingId = str(a, "id", "bind_slot_" + targetSlot + "_" + paramName);
                float minOp = num(a, "minOpacity", 0.0f);
                float midOp = num(a, "midOpacity", 0.0f);
                float maxOp = num(a, "maxOpacity", 0.0f);
                ParameterBinding b = new ParameterBinding(
                        bindingId, ParameterBinding.TargetKind.SLOT_OPACITY, targetSlot,
                        List.of(paramName), List.of(stops), 0, 0, true);
                b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, minOp, null), 0);
                b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, midOp, null), 1);
                b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, maxOp, null), 2);
                PuppetRigManager.addBinding(b);
                return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"targetKind\":\"SLOT_OPACITY\",\"totalBindings\":"
                        + PuppetRigManager.allBindings().size() + "}");
            }

            if (!targetWarp.isBlank()) {
                WarpDeformer wd = WarpDeformerManager.get(targetWarp);
                if (wd == null) {
                    return AgentToolResult.failure("WarpDeformer not found: " + targetWarp);
                }
                String warpMode = str(a, "warpMode", "yaw_25d").toLowerCase(Locale.ROOT);
                float strength = num(a, "strength", 1.0f);
                String paramX = str(a, "paramX", "");
                String paramY = str(a, "paramY", "");
                // True 2D coupled (ParamAngleX x ParamAngleY) 3D Multi-Depth Head Projection (9 exact 3D-rotated keyforms!):
                // supports sphere_head_25d / face_contour_25d / hair_layer_25d, loomis_* modes, AND flagship cylindrical
                // high-range-of-motion live25d_* modes (live25d_face, live25d_features, live25d_hair, live25d_cranium)!
                boolean isCoupled3dMode = "sphere_head_25d".equals(warpMode)
                        || "head_3d".equals(warpMode)
                        || "face_contour_25d".equals(warpMode)
                        || "hair_layer_25d".equals(warpMode)
                        || "loomis_head_25d".equals(warpMode)
                        || "loomis_face_25d".equals(warpMode)
                        || "loomis_hair_25d".equals(warpMode)
                        || "live25d_face".equals(warpMode)
                        || "live25d_features".equals(warpMode)
                        || "live25d_hair".equals(warpMode)
                        || "live25d_cranium".equals(warpMode)
                        || "live25d_accessory".equals(warpMode)
                        || "live25d_occiput_3565".equals(warpMode)
                        || "live25d_face_3565".equals(warpMode)
                        || "live25d_features_3565".equals(warpMode)
                        || "live25d_hair_3565".equals(warpMode)
                        || "live25d_eye_child".equals(warpMode)
                        || "live25d_mouth_child".equals(warpMode);
                if (!paramX.isBlank() && !paramY.isBlank() && isCoupled3dMode) {
                    PuppetParameter px = PuppetRigManager.getParameter(paramX);
                    PuppetParameter py = PuppetRigManager.getParameter(paramY);
                    float[] stopsX = px != null ? new float[] { px.min(), px.defaultValue(), px.max() } : new float[] { -30f, 0f, 30f };
                    float[] stopsY = py != null ? new float[] { py.min(), py.defaultValue(), py.max() } : new float[] { -30f, 0f, 30f };
                    float maxYawDeg = num(a, "maxYawDeg", 24.0f) * strength;
                    float maxPitchDeg = num(a, "maxPitchDeg", 18.0f) * strength;
                    float depthScale = num(a, "depthScale", 0.85f);
                    float zOffset = num(a, "zOffset", 0.0f);
                    float pivotYFrac = num(a, "pivotYFrac", 0.5f);
                    float nearFill = num(a, "nearFill", 0.58f);
                    float sideBias = num(a, "sideBias", 0.0f);
                    float rootZScale = num(a, "rootZScale", 0.25f);
                    float anchorNx = num(a, "anchorNx", 0.0f);
                    float anchorNy = num(a, "anchorNy", 0.0f);
                    float minFarScaleX = num(a, "minFarScaleX", 0.56f);
                    String bindingId = str(a, "id", "bind_warp2d_" + targetWarp + "_" + paramX + "_" + paramY);
                    ParameterBinding b2d = new ParameterBinding(
                            bindingId, ParameterBinding.TargetKind.WARP_DEFORMER, targetWarp,
                            List.of(paramX, paramY), List.of(stopsX, stopsY), wd.cols, wd.rows, true);
                    float[] dirs = { -1.0f, 0.0f, 1.0f };
                    for (int ix = 0; ix < 3; ix++) {
                        for (int iy = 0; iy < 3; iy++) {
                            if (ix == 1 && iy == 1) {
                                b2d.setKeyform(KeyformPose.IDENTITY, ix, iy);
                            } else {
                                float[] delta = buildSphereHead3dDelta(
                                        wd,
                                        warpMode,
                                        (float) Math.toRadians(dirs[ix] * maxYawDeg),
                                        (float) Math.toRadians(dirs[iy] * maxPitchDeg),
                                        depthScale, zOffset, pivotYFrac, nearFill, sideBias, rootZScale,
                                        anchorNx, anchorNy, minFarScaleX);
                                b2d.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, delta), ix, iy);
                            }
                        }
                    }
                    PuppetRigManager.addBinding(b2d);
                    return AgentToolResult.success("{\"bindingId\":\"" + esc(b2d.id)
                            + "\",\"targetKind\":\"WARP_DEFORMER\",\"dims\":2,\"warpMode\":\"" + esc(warpMode)
                            + "\",\"keyforms\":9,\"totalBindings\":"
                            + PuppetRigManager.allBindings().size() + "}");
                }
                String bindingId = str(a, "id", "bind_warp_" + targetWarp + "_" + paramName);
                float[] minDelta = build25dWarpDelta(wd, warpMode, -1.0f * strength);
                float[] maxDelta = build25dWarpDelta(wd, warpMode, 1.0f * strength);
                ParameterBinding b = new ParameterBinding(
                        bindingId, ParameterBinding.TargetKind.WARP_DEFORMER, targetWarp,
                        List.of(paramName), List.of(stops), 0, 0, true);
                if (lowerUnipolar) {
                    float[] midDelta = build25dWarpDelta(wd, warpMode, 0.5f * strength);
                    b.setKeyform(KeyformPose.IDENTITY, 0);
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, midDelta), 1);
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, maxDelta), 2);
                } else if (upperUnipolar) {
                    float[] midDelta = build25dWarpDelta(wd, warpMode, -0.5f * strength);
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, minDelta), 0);
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, midDelta), 1);
                    b.setKeyform(KeyformPose.IDENTITY, 2);
                } else {
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, minDelta), 0);
                    b.setKeyform(KeyformPose.IDENTITY, 1);
                    b.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, maxDelta), 2);
                }
                PuppetRigManager.addBinding(b);
                return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"targetKind\":\"WARP_DEFORMER\",\"warpMode\":\""
                        + esc(warpMode) + "\",\"totalBindings\":" + PuppetRigManager.allBindings().size() + "}");
            }

            String targetBone = str(a, "targetBone", "head");
            String defaultId = "bind_" + targetBone + "_" + paramName;
            String bindingId = str(a, "id", defaultId);
            boolean hasExplicitPose = a != null && (a.has("minDx") || a.has("maxDx") || a.has("minDy") || a.has("maxDy")
                    || a.has("minRot") || a.has("maxRot") || a.has("minScaleX") || a.has("maxScaleX")
                    || a.has("minScaleY") || a.has("maxScaleY"));
            float minDx = num(a, "minDx", hasExplicitPose ? 0.0f : -10.0f);
            float maxDx = num(a, "maxDx", hasExplicitPose ? 0.0f : 10.0f);
            float minDy = num(a, "minDy", 0.0f);
            float maxDy = num(a, "maxDy", 0.0f);
            float minRot = num(a, "minRot", hasExplicitPose ? 0.0f : -8.0f);
            float maxRot = num(a, "maxRot", hasExplicitPose ? 0.0f : 8.0f);
            float minSx = num(a, "minScaleX", 0.0f);
            float maxSx = num(a, "maxScaleX", 0.0f);
            float minSy = num(a, "minScaleY", 0.0f);
            float maxSy = num(a, "maxScaleY", 0.0f);
            ParameterBinding b = new ParameterBinding(
                    bindingId, ParameterBinding.TargetKind.BONE, targetBone,
                    List.of(paramName),
                    List.of(stops), 0, 0, true);
            if (lowerUnipolar) {
                b.setKeyform(KeyformPose.IDENTITY, 0);
                b.setKeyform(new KeyformPose(maxDx * 0.5f, maxDy * 0.5f, maxRot * 0.5f, maxSx * 0.5f, maxSy * 0.5f, 0, null), 1);
                b.setKeyform(new KeyformPose(maxDx, maxDy, maxRot, maxSx, maxSy, 0, null), 2);
            } else if (upperUnipolar) {
                b.setKeyform(new KeyformPose(minDx, minDy, minRot, minSx, minSy, 0, null), 0);
                b.setKeyform(new KeyformPose(minDx * 0.5f, minDy * 0.5f, minRot * 0.5f, minSx * 0.5f, minSy * 0.5f, 0, null), 1);
                b.setKeyform(KeyformPose.IDENTITY, 2);
            } else {
                b.setKeyform(new KeyformPose(minDx, minDy, minRot, minSx, minSy, 0, null), 0);
                b.setKeyform(KeyformPose.IDENTITY, 1);
                b.setKeyform(new KeyformPose(maxDx, maxDy, maxRot, maxSx, maxSy, 0, null), 2);
            }
            PuppetRigManager.addBinding(b);
            return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"totalBindings\":" + PuppetRigManager.allBindings().size() + "}");
        });
        add("puppet.build_head_turn", "puppet", "Turn front-view head art into a 2.5D head: warp deformers with 5x5 keyforms on ParamAngleX/Y and a tilt on ParamAngleZ. Parts are found by slot and folder names (KO/EN) and position; 'warnings' lists the guesses, 'roles' corrects them (slot name to face, nose, mouth, eye, brow, ear, hair_front, hair_side, hair_back, neck, ornament, or none). maxVisualDeg (1 to 45, default 30) is the turn to the side at a parameter value of 30; up and down it stops at 35, diagonally at 45 in total. Run it again to rebuild.",
                obj("{\"maxVisualDeg\":{\"type\":\"number\"},\"depth\":{\"type\":\"number\"},\"perspective\":{\"type\":\"number\"},\"roles\":{\"type\":\"object\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            HeadTurnRigBuilder.Settings def = HeadTurnRigBuilder.Settings.defaults();
            HeadTurnRigBuilder.Settings settings = new HeadTurnRigBuilder.Settings(num(a, "maxVisualDeg", def.maxVisualDeg()),
                    num(a, "depth", def.depth()), num(a, "perspective", def.perspective()));
            Map<String, String> roles = new LinkedHashMap<>();
            if (a != null && a.has("roles")) {
                for (JsonValue r = a.get("roles").child; r != null; r = r.next) roles.put(r.name, r.asString());
            }
            HeadTurnRigBuilder.Report rep = HeadTurnRigBuilder.build(sk, settings, roles);
            if (!rep.ok()) return AgentToolResult.failure(rep.error());
            StringBuilder parts = new StringBuilder();
            for (HeadTurnRigBuilder.Part p : rep.parts()) {
                if (!parts.isEmpty()) parts.append(',');
                parts.append('"').append(esc(p.name())).append("\":[")
                        .append(String.join(",", p.slots().stream().map(n -> "\"" + esc(n) + "\"").toList())).append(']');
            }
            return AgentToolResult.success("{\"headBone\":\"" + esc(rep.headBone()) + "\",\"headBoneCreated\":" + rep.headBoneCreated()
                    + ",\"slotsMoved\":" + rep.slotsMoved() + ",\"meshesMade\":" + rep.meshesMade()
                    + ",\"parts\":{" + parts + "}}", rep.notes(), List.of());
        });
        add("puppet.set_params_and_expression", "puppet", "Set puppet parameter value(s) and optionally evaluate onto the active skeleton.",
                obj("{\"param\":{\"type\":\"string\"},\"value\":{\"type\":\"number\"},\"params\":{\"type\":\"object\"},\"autoBreath\":{\"type\":\"boolean\"},\"apply\":{\"type\":\"boolean\"}}"),
                false, (s, a) -> {
            int updated = 0;
            if (a != null && a.has("param")) {
                PuppetRigManager.setParameterValue(str(a, "param", "ParamAngleX"), num(a, "value", 0.0f));
                updated++;
            }
            JsonValue paramsObj = a != null ? a.get("params") : null;
            if (paramsObj != null && paramsObj.isObject()) {
                for (JsonValue p = paramsObj.child; p != null; p = p.next) {
                    if (p.isNumber()) {
                        PuppetRigManager.setParameterValue(p.name, p.asFloat());
                        updated++;
                    }
                }
            }
            if (a != null && a.has("autoBreath")) {
                PuppetRigManager.driver().enabled = bool(a, "autoBreath", false);
            }
            boolean apply = bool(a, "apply", true);
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            if (apply) {
                PuppetRigManager.evaluateAndApply(sk);
            }
            return AgentToolResult.success("{\"applied\":" + apply + ",\"updatedParams\":" + updated
                    + ",\"autoEnabled\":" + PuppetRigManager.driver().enabled + "}");
        });
        add("tracking.simulate_input", "puppet", "Inject a simulated MediaPipe/ARKit JSON tracking frame into LiveStudioPanel.receiver().",
                obj("{\"headYaw\":{\"type\":\"number\"},\"headPitch\":{\"type\":\"number\"},\"mouthOpen\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            PuppetRigManager.initializeStandardVtuberRig();
            var rx = LiveStudioPanel.receiver();
            rx.smoothingAlpha = 1.0f;
            rx.deadzone = 0.0f;
            String frame = "{\"headYaw\":" + num(a, "headYaw", 0)
                    + ",\"headPitch\":" + num(a, "headPitch", 0)
                    + ",\"mouthOpen\":" + num(a, "mouthOpen", 0) + "}";
            int count = rx.ingestJsonFrame(frame);
            return AgentToolResult.success("{\"paramsUpdated\":" + count + "}");
        });

        // --- 5. Animation, Poses, NLA, Modifiers, Lip-Sync, State Machine & Stage (9) ---
        add("animation.upsert", "animation", "Create or retrieve a named animation on the active skeleton.",
                obj("{\"name\":{\"type\":\"string\"},\"loop\":{\"type\":\"boolean\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            AnimationModel am = s.ensureAnimation(sk, str(a, "name", "idle"));
            am.loopEnabled = bool(a, "loop", am.loopEnabled);
            return AgentToolResult.success("{\"animation\":\"" + esc(am.name) + "\",\"loop\":" + am.loopEnabled + "}");
        });
        add("animation.set_keyframes", "animation", "Write rotate, translate (x/y), scale, or slot_alpha keyframes onto an animation timeline.",
                obj("{\"animation\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"slot\":{\"type\":\"string\"},\"channel\":{\"type\":\"string\"},\"times\":{\"type\":\"array\"},\"values\":{\"type\":\"array\"},\"valuesX\":{\"type\":\"array\"},\"valuesY\":{\"type\":\"array\"},\"t0\":{\"type\":\"number\"},\"v0\":{\"type\":\"number\"},\"t1\":{\"type\":\"number\"},\"v1\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            AnimationModel am = s.ensureAnimation(sk, str(a, "animation", "idle"));
            String ch = str(a, "channel", "rotate").toLowerCase(Locale.ROOT);
            JsonValue tArr = a != null ? a.get("times") : null;
            JsonValue vArr = a != null ? a.get("values") : null;
            JsonValue vxArr = a != null ? a.get("valuesX") : null;
            JsonValue vyArr = a != null ? a.get("valuesY") : null;
            if ("slot_alpha".equals(ch) || "opacity".equals(ch) || "alpha".equals(ch)) {
                String slotName = str(a, "slot", str(a, "bone", ""));
                SlotModel sm = findSlot(sk, slotName);
                if (sm == null) {
                    return AgentToolResult.failure("Slot not found for slot_alpha timeline: " + slotName);
                }
                int sIdx = Math.max(0, sk.slots.indexOf(sm, true));
                int nFrames = (tArr != null && tArr.isArray() && vArr != null && vArr.isArray() && tArr.size == vArr.size && tArr.size >= 1)
                        ? tArr.size : 2;
                ColorTimeline ct = new ColorTimeline(nFrames);
                ct.slotIndex = sIdx;
                if (tArr != null && tArr.isArray() && vArr != null && vArr.isArray() && tArr.size == vArr.size && tArr.size >= 1) {
                    for (int i = 0; i < nFrames; i++) {
                        float alpha = Math.max(0.0f, Math.min(1.0f, vArr.getFloat(i)));
                        ct.setFrame(i, tArr.getFloat(i), sm.setupColor.r, sm.setupColor.g, sm.setupColor.b, alpha);
                    }
                } else {
                    ct.setFrame(0, num(a, "t0", 0), sm.setupColor.r, sm.setupColor.g, sm.setupColor.b, num(a, "v0", 0));
                    ct.setFrame(1, num(a, "t1", 1), sm.setupColor.r, sm.setupColor.g, sm.setupColor.b, num(a, "v1", 1));
                }
                am.animation.timelines.add(ct);
                return AgentToolResult.success("{\"animation\":\"" + esc(am.name) + "\",\"slot\":\"" + esc(sm.name)
                        + "\",\"frames\":" + nFrames + ",\"timelines\":" + am.animation.timelines.size + "}");
            }
            BoneModel b = findOrCreateBone(sk, str(a, "bone", "root"));
            int bIdx = Math.max(0, sk.bones.indexOf(b, true));
            int framesWritten;
            boolean hasArray = tArr != null && tArr.isArray() && tArr.size >= 1
                    && ((vArr != null && vArr.isArray() && vArr.size == tArr.size)
                    || (vxArr != null && vxArr.isArray() && vxArr.size == tArr.size)
                    || (vyArr != null && vyArr.isArray() && vyArr.size == tArr.size));
            if (hasArray) {
                framesWritten = tArr.size;
                if ("translate".equals(ch) || "translate_x".equals(ch) || "translate_y".equals(ch)) {
                    // Replace existing TranslateTimeline on the same bone unless merging X+Y
                    TranslateTimeline tt = new TranslateTimeline(framesWritten);
                    tt.boneIndex = bIdx;
                    for (int i = 0; i < framesWritten; i++) {
                        float xVal;
                        float yVal;
                        if ("translate_y".equals(ch)) {
                            xVal = (vxArr != null && vxArr.isArray() && vxArr.size == framesWritten) ? vxArr.getFloat(i) : 0.0f;
                            yVal = (vyArr != null && vyArr.isArray() && vyArr.size == framesWritten) ? vyArr.getFloat(i)
                                    : (vArr != null ? vArr.getFloat(i) : 0.0f);
                        } else {
                            xVal = (vxArr != null && vxArr.isArray() && vxArr.size == framesWritten) ? vxArr.getFloat(i)
                                    : (vArr != null ? vArr.getFloat(i) : 0.0f);
                            yVal = (vyArr != null && vyArr.isArray() && vyArr.size == framesWritten) ? vyArr.getFloat(i) : 0.0f;
                        }
                        tt.setFrame(i, tArr.getFloat(i), xVal, yVal);
                    }
                    am.animation.timelines.add(tt);
                } else if ("scale".equals(ch)) {
                    ScaleTimeline st = new ScaleTimeline(framesWritten);
                    st.boneIndex = bIdx;
                    for (int i = 0; i < framesWritten; i++) {
                        float sx = (vxArr != null && vxArr.isArray() && vxArr.size == framesWritten) ? vxArr.getFloat(i)
                                : (vArr != null ? vArr.getFloat(i) : 1.0f);
                        float sy = (vyArr != null && vyArr.isArray() && vyArr.size == framesWritten) ? vyArr.getFloat(i) : sx;
                        st.setFrame(i, tArr.getFloat(i), sx, sy);
                    }
                    am.animation.timelines.add(st);
                } else {
                    RotateTimeline rt = new RotateTimeline(framesWritten);
                    rt.boneIndex = bIdx;
                    for (int i = 0; i < framesWritten; i++) {
                        rt.setFrame(i, tArr.getFloat(i), vArr.getFloat(i));
                    }
                    am.animation.timelines.add(rt);
                }
            } else {
                framesWritten = 2;
                if ("translate".equals(ch) || "translate_x".equals(ch) || "translate_y".equals(ch)) {
                    TranslateTimeline tt = new TranslateTimeline(2);
                    tt.boneIndex = bIdx;
                    if ("translate_y".equals(ch)) {
                        tt.setFrame(0, num(a, "t0", 0), 0, num(a, "v0", 0));
                        tt.setFrame(1, num(a, "t1", 1), 0, num(a, "v1", 10));
                    } else {
                        tt.setFrame(0, num(a, "t0", 0), num(a, "v0", 0), 0);
                        tt.setFrame(1, num(a, "t1", 1), num(a, "v1", 10), 0);
                    }
                    am.animation.timelines.add(tt);
                } else {
                    RotateTimeline rt = new RotateTimeline(2);
                    rt.boneIndex = bIdx;
                    rt.setFrame(0, num(a, "t0", 0), num(a, "v0", 0));
                    rt.setFrame(1, num(a, "t1", 1), num(a, "v1", 15));
                    am.animation.timelines.add(rt);
                }
            }
            return AgentToolResult.success("{\"animation\":\"" + esc(am.name) + "\",\"frames\":" + framesWritten
                    + ",\"timelines\":" + am.animation.timelines.size + "}");
        });
        add("animation.simplify_curves", "animation", "Simplify real animation timelines (or caller-provided times/values arrays) using RDP tolerance.",
                obj("{\"animation\":{\"type\":\"string\"},\"times\":{\"type\":\"array\"},\"values\":{\"type\":\"array\"},\"epsilon\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            float eps = num(a, "epsilon", 0.1f);
            JsonValue tArr = a != null ? a.get("times") : null;
            JsonValue vArr = a != null ? a.get("values") : null;
            if (tArr != null && tArr.isArray() && vArr != null && vArr.isArray() && tArr.size == vArr.size && tArr.size >= 2) {
                float[] times = new float[tArr.size];
                float[][] vals = new float[1][vArr.size];
                for (int i = 0; i < tArr.size; i++) {
                    times[i] = tArr.getFloat(i);
                    vals[0][i] = vArr.getFloat(i);
                }
                boolean[] keep = KeyframeSimplifier.computeKeepMask(times, vals, new boolean[times.length], eps);
                int kept = 0;
                for (boolean k : keep) if (k) kept++;
                return AgentToolResult.success("{\"mode\":\"array\",\"inputKeys\":" + times.length + ",\"keptKeys\":" + kept + "}");
            }
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String animName = str(a, "animation", "");
            AnimationModel am = null;
            if (!animName.isBlank()) {
                for (AnimationModel cand : sk.animations) {
                    if (cand != null && animName.equals(cand.name)) { am = cand; break; }
                }
            }
            if (am == null && sk.animations.size > 0) {
                am = sk.animations.first();
            }
            if (am == null) {
                return AgentToolResult.failure("No animation found to simplify");
            }
            int removed = KeyframeSimplifier.simplifyAnimation(am, eps, false);
            if (removed == 0 && am.animation != null && am.animation.timelines != null) {
                for (int ti = 0; ti < am.animation.timelines.size; ti++) {
                    var tl = am.animation.timelines.get(ti);
                    if (tl instanceof RotateTimeline rt && rt.getFrameCount() > 2) {
                        int n = rt.getFrameCount();
                        float[] times = new float[n];
                        float[] vals = new float[n];
                        for (int i = 0; i < n; i++) {
                            times[i] = rt.frames[i * 2];
                            vals[i] = rt.frames[i * 2 + 1];
                        }
                        boolean[] keep = KeyframeSimplifier.computeKeepMask(times, new float[][] { vals }, new boolean[n], eps);
                        int kept = 0;
                        for (boolean k : keep) if (k) kept++;
                        if (kept < n) {
                            RotateTimeline nr = new RotateTimeline(kept);
                            nr.boneIndex = rt.boneIndex;
                            int w = 0;
                            for (int i = 0; i < n; i++) {
                                if (keep[i]) nr.setFrame(w++, times[i], vals[i]);
                            }
                            am.animation.timelines.set(ti, nr);
                            removed += (n - kept);
                        }
                    } else if (tl instanceof TranslateTimeline tt && tt.getFrameCount() > 2) {
                        int n = tt.getFrameCount();
                        float[] times = new float[n];
                        float[] vx = new float[n];
                        float[] vy = new float[n];
                        for (int i = 0; i < n; i++) {
                            times[i] = tt.frames[i * 3];
                            vx[i] = tt.frames[i * 3 + 1];
                            vy[i] = tt.frames[i * 3 + 2];
                        }
                        boolean[] keep = KeyframeSimplifier.computeKeepMask(times, new float[][] { vx, vy }, new boolean[n], eps);
                        int kept = 0;
                        for (boolean k : keep) if (k) kept++;
                        if (kept < n) {
                            TranslateTimeline nt = new TranslateTimeline(kept);
                            nt.boneIndex = tt.boneIndex;
                            int w = 0;
                            for (int i = 0; i < n; i++) {
                                if (keep[i]) nt.setFrame(w++, times[i], vx[i], vy[i]);
                            }
                            am.animation.timelines.set(ti, nt);
                            removed += (n - kept);
                        }
                    }
                }
            }
            return AgentToolResult.success("{\"mode\":\"animation\",\"animation\":\"" + esc(am.name)
                    + "\",\"removedKeys\":" + removed + ",\"timelines\":" + (am.animation != null ? am.animation.timelines.size : 0) + "}");
        });
        add("pose.save_or_apply", "animation", "Save, blend-apply, or mirror-apply bone poses via PoseLibraryManager.",
                obj("{\"action\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"blend\":{\"type\":\"number\"},\"relative\":{\"type\":\"boolean\"},\"mirrorX\":{\"type\":\"boolean\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String action = str(a, "action", "save").toLowerCase(Locale.ROOT);
            String poseName = str(a, "name", "rest_pose");
            if ("apply".equals(action) || "mirror_apply".equals(action)) {
                PoseAsset found = null;
                for (PoseAsset p : PoseLibraryManager.allPoses()) {
                    if (poseName.equals(p.name()) || poseName.equals(p.id())) {
                        found = p;
                        break;
                    }
                }
                if (found == null) {
                    return AgentToolResult.failure("Pose not found: " + poseName);
                }
                float blend = num(a, "blend", 1.0f);
                boolean relative = bool(a, "relative", false);
                if ("mirror_apply".equals(action)) {
                    boolean mirrorX = bool(a, "mirrorX", true);
                    List<BonePoseEntry> mirrored = new ArrayList<>(found.entries().size());
                    for (BonePoseEntry e : found.entries()) {
                        String mName = PoseMirrorMapper.findMirrorName(e.boneName());
                        if (mName != null && sk.findBone(mName) != null) {
                            BoneModel targetBm = sk.findBone(mName);
                            float parentWorldRot = targetBm.parent != null
                                    ? worldRotation(new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(targetBm.parent))
                                    : 0.0f;
                            double rad = Math.toRadians(parentWorldRot);
                            boolean verticalParent = Math.abs(Math.sin(rad)) > Math.abs(Math.cos(rad));
                            if (mirrorX && verticalParent) {
                                mirrored.add(new BonePoseEntry(mName, e.x(), -e.y(), -e.rotation(),
                                        e.scaleX(), e.scaleY(), -e.shearX(), e.shearY()));
                            } else {
                                BonePoseEntry me = e.mirrored(mirrorX, true);
                                mirrored.add(new BonePoseEntry(mName, me.x(), me.y(), me.rotation(),
                                        me.scaleX(), me.scaleY(), me.shearX(), me.shearY()));
                            }
                        } else {
                            // Keep unpaired centerline torso bones upright instead of inverting vertical setup angles
                            mirrored.add(e);
                        }
                    }
                    PoseAsset mirrorAsset = new PoseAsset(found.id() + "_mirror", found.name() + "_mirror", found.category(), found.createdAtMs(), mirrored);
                    int applied = PoseLibraryManager.applyPose(mirrorAsset, sk, null, blend, relative);
                    if (!EditorGlobals.editor.animateMode) refreshAnimatePose(sk, sk.bones.toArray(BoneModel.class));
                    return AgentToolResult.success("{\"action\":\"mirror_apply\",\"pose\":\"" + esc(found.name()) + "\",\"appliedBones\":" + applied + "}");
                }
                int applied = PoseLibraryManager.applyPose(found, sk, null, blend, relative);
                if (!EditorGlobals.editor.animateMode) refreshAnimatePose(sk, sk.bones.toArray(BoneModel.class));
                return AgentToolResult.success("{\"action\":\"apply\",\"pose\":\"" + esc(found.name()) + "\",\"appliedBones\":" + applied + "}");
            }
            List<BonePoseEntry> entries = new ArrayList<>();
            for (BoneModel b : sk.bones) {
                entries.add(new BonePoseEntry(b.name, b.getActiveX(), b.getActiveY(), b.getActiveRotation(),
                        b.getActiveScaleX(), b.getActiveScaleY(), b.getActiveShearX(), b.getActiveShearY()));
            }
            PoseAsset asset = new PoseAsset(poseName, poseName, "agent", System.currentTimeMillis(), entries);
            PoseLibraryManager.addPose(asset);
            return AgentToolResult.success("{\"action\":\"save\",\"pose\":\"" + esc(asset.name()) + "\",\"bones\":" + entries.size() + "}");
        });
        add("nla.configure_sequence", "animation", "Add an NLA track and clip into MotionStudioPanel.sequencer().",
                obj("{\"trackId\":{\"type\":\"string\"},\"track\":{\"type\":\"string\"},\"animation\":{\"type\":\"string\"},\"clip\":{\"type\":\"string\"},\"start\":{\"type\":\"number\"},\"duration\":{\"type\":\"number\"},\"additive\":{\"type\":\"boolean\"}}"),
                false, (s, a) -> {
            String tid = str(a, "trackId", str(a, "track", "track_1"));
            String animName = str(a, "animation", str(a, "clip", "idle"));
            NlaTrack t = new NlaTrack(tid, tid);
            t.addClip(new NlaClip("clip_" + tid, animName,
                    num(a, "start", 0), num(a, "duration", 2), 1.0f, 0.2f, 0.2f, 1.0f, true,
                    bool(a, "additive", false) ? NlaClip.MixMode.ADDITIVE : NlaClip.MixMode.OVERRIDE));
            MotionStudioPanel.sequencer().addTrack(t);
            return AgentToolResult.success("{\"trackId\":\"" + esc(tid) + "\",\"animation\":\"" + esc(animName)
                    + "\",\"tracks\":" + MotionStudioPanel.sequencer().tracks().size() + "}");
        });
        add("curve.add_modifier", "animation", "Attach a procedural curve modifier (SINE_WAVE, NOISE, SPRING_OVERSHOOT, CYCLE).",
                obj("{\"id\":{\"type\":\"string\"},\"type\":{\"type\":\"string\"},\"amplitude\":{\"type\":\"number\"},\"frequency\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            CurveModifier.Type type = CurveModifier.Type.valueOf(str(a, "type", "SINE_WAVE").toUpperCase(Locale.ROOT));
            MotionStudioPanel.curveModifiers().add(new CurveModifier(
                    str(a, "id", "mod_1"), type, true, num(a, "amplitude", 5), num(a, "frequency", 1), 0, 2, 1, 1, 1));
            return AgentToolResult.success("{\"modifiers\":" + MotionStudioPanel.curveModifiers().all().size() + "}");
        });
        add("lipsync.import_or_analyze", "animation", "Analyze a 16-bit PCM WAV file or import Rhubarb JSON/TSV lip-sync cues and sync active playhead to puppet mouth.",
                obj("{\"wavPath\":{\"type\":\"string\"},\"cuesText\":{\"type\":\"string\"},\"playheadSec\":{\"type\":\"number\"},\"windowMs\":{\"type\":\"integer\"},\"silenceThreshold\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            String wavPathStr = str(a, "wavPath", "");
            if (!wavPathStr.isBlank()) {
                Path wavPath = s.resolveSafePath(wavPathStr);
                WavPcmData wav = readPcm16Wav(wavPath);
                int windowMs = Math.max(10, (int) num(a, "windowMs", 40));
                float silence = num(a, "silenceThreshold", 0.03f);
                List<MouthCue> cues = AudioLipSyncAnalyzer.analyzePcm16(wav.samples(), wav.sampleRate(), windowMs, silence);
                float[] beats = AudioLipSyncAnalyzer.detectBeats(wav.samples(), wav.sampleRate(), 20.0f, 1.35f);
                MotionStudioPanel.setMouthCues(cues);
                MotionStudioPanel.setBeatMarkers(beats);
                MotionStudioPanel.setPlayheadSec(num(a, "playheadSec", 0.25f));
                int synced = MotionStudioPanel.syncPuppetMouthAtPlayhead();
                String viseme = MotionStudioPanel.currentMouthCue() != null ? MotionStudioPanel.currentMouthCue().viseme() : "X";
                return AgentToolResult.success("{\"source\":\"wav\",\"sampleRate\":" + wav.sampleRate()
                        + ",\"durationSec\":" + (wav.samples().length / (float) wav.sampleRate())
                        + ",\"cueCount\":" + cues.size() + ",\"beatCount\":" + beats.length
                        + ",\"viseme\":\"" + esc(viseme) + "\",\"puppetParamsSynced\":" + synced + "}");
            }
            String raw = str(a, "cuesText", "{\"mouthCues\":[{\"start\":0,\"end\":0.3,\"value\":\"X\"},{\"start\":0.3,\"end\":0.8,\"value\":\"D\"}]}");
            List<MouthCue> cues = RhubarbLipSyncImporter.parseAuto(raw);
            MotionStudioPanel.setMouthCues(cues);
            MotionStudioPanel.setPlayheadSec(num(a, "playheadSec", 0.4f));
            int synced = MotionStudioPanel.syncPuppetMouthAtPlayhead();
            return AgentToolResult.success("{\"source\":\"rhubarb\",\"cueCount\":" + cues.size()
                    + ",\"viseme\":\"" + MotionStudioPanel.currentMouthCue().viseme()
                    + "\",\"puppetParamsSynced\":" + synced + "}");
        });
        add("state_machine.configure", "animation", "Configure LiveStudioPanel animation state machine from JSON or ensure default states.",
                obj("{\"json\":{\"type\":\"string\"}}"), false, (s, a) -> {
            String raw = str(a, "json", "");
            if (!raw.isBlank()) {
                AnimationStateMachine sm = AnimationStateMachine.fromJson(raw);
                LiveStudioPanel.stateMachine().replaceFrom(sm);
                return AgentToolResult.success("{\"states\":" + LiveStudioPanel.stateMachine().states().size()
                        + ",\"transitions\":" + LiveStudioPanel.stateMachine().transitions().size()
                        + ",\"activeState\":\"" + esc(LiveStudioPanel.stateMachine().activeStateId()) + "\"}");
            }
            LiveStudioPanel.ensureDefaultPreviewStates();
            return AgentToolResult.success("{\"states\":" + LiveStudioPanel.stateMachine().states().size() + "}");
        });
        add("stage.configure_camera_and_output", "stage", "Configure 2D stage camera rig and broadcast output mode (NORMAL/TRANSPARENT_ALPHA/CHROMA_GREEN/CHROMA_MAGENTA).",
                obj("{\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"},\"zoom\":{\"type\":\"number\"},\"outputMode\":{\"type\":\"string\"}}"),
                false, (s, a) -> {
            StageCameraRig cam = LiveStudioPanel.cameraRig();
            cam.currentX = num(a, "x", cam.currentX);
            cam.currentY = num(a, "y", cam.currentY);
            cam.currentZoom = num(a, "zoom", cam.currentZoom);
            if (a != null && a.has("outputMode")) {
                StagePostProcessConfig.active().outputMode = StagePostProcessConfig.OutputMode.valueOf(
                        str(a, "outputMode", "NORMAL").toUpperCase(Locale.ROOT));
            }
            return AgentToolResult.success("{\"outputMode\":\"" + StagePostProcessConfig.active().outputMode.name() + "\"}");
        });

        // --- 6. Validation & Multi-Format Export (2) ---
        add("rig.validate_and_autofix", "validation", "Validate active skeleton and optionally apply safe auto-fixes.",
                obj("{\"autoFix\":{\"type\":\"boolean\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            List<RigIssue> issues = RigValidator.validate(sk);
            int fixed = bool(a, "autoFix", false) ? RigValidator.fixAll(issues) : 0;
            return AgentToolResult.success("{\"issueCount\":" + issues.size() + ",\"fixed\":" + fixed + "}");
        });
        add("export.asset", "export", "Export active skeleton/project to glb, gltf, inochi2d_inp, inochi2d_inx, rigflow_bundle, webp_vp8l, webp_anim, gif (animated GIF89a; animation or puppetTrack, optional viewBounds framing), or tight_atlas_plan.",
                obj("{\"format\":{\"type\":\"string\"},\"outputPath\":{\"type\":\"string\"}}"), true, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String fmt = str(a, "format", "glb").toLowerCase(Locale.ROOT);
            Path out = s.resolveSafePath(str(a, "outputPath", "output." + fmt));
            if (out.getParent() != null) Files.createDirectories(out.getParent());
            long bytes;
            List<String> exportWarnings = new ArrayList<>();
            switch (fmt) {
                case "glb" -> {
                    byte[] data = Gltf2DExporter.exportGlb(sk, Gltf2DExporter.ExportOptions.defaults());
                    Files.write(out, data);
                    bytes = data.length;
                }
                case "gltf" -> {
                    String json = Gltf2DExporter.exportGltfJson(sk, Gltf2DExporter.ExportOptions.defaults());
                    Files.writeString(out, json, StandardCharsets.UTF_8);
                    bytes = json.length();
                }
                case "inochi2d_inp", "inp" -> {
                    byte[] data = Inochi2DExporter.exportInpAutoTextures(sk, "RigFlow", Map.of());
                    Files.write(out, data);
                    bytes = data.length;
                }
                case "inochi2d_inx", "inx" -> {
                    String json = Inochi2DExporter.exportInxJson(sk, "RigFlow");
                    Files.writeString(out, json, StandardCharsets.UTF_8);
                    bytes = json.length();
                }
                case "rigflow_bundle", "bundle" -> {
                    var sum = SplitProjectBundleIO.saveBundle(s.ensureProject(), out, false);
                    bytes = sum.fileCount();
                }
                case "webp_vp8l", "webp" -> {
                    int[] px = { 0xFF38BDF8, 0xFF0F172A, 0xFF34D399, 0xFFFFFFFF };
                    byte[] webp = ModernMediaExportBridge.encodeWebpVp8lContainer(2, 2, px, true);
                    Files.write(out, webp);
                    bytes = webp.length;
                }
                case "webp_anim" -> {
                    AnimationExportSpec spec = parseAnimationExportSpec(a, 1024, 96, exportWarnings);
                    List<ModernMediaExportBridge.AnimationFrame> frames = new ArrayList<>(spec.frameCount());
                    renderAnimationExportFrames(sk, a, spec,
                            (argb, ms) -> frames.add(new ModernMediaExportBridge.AnimationFrame(argb, ms)));
                    byte[] animWebp = ModernMediaExportBridge.encodeAnimatedWebp(
                            spec.width(), spec.height(), frames, 0, 0x00000000);
                    Files.write(out, animWebp);
                    bytes = animWebp.length;
                }
                case "gif", "gif_anim" -> {
                    // Frames stream straight into the file, so memory stays at one frame however long the GIF is.
                    AnimationExportSpec spec = parseAnimationExportSpec(a, 1024, 600, exportWarnings);
                    var gifOptions = new HeadlessGifEncoder.Options(
                            (int) num(a, "maxColors", 256), num(a, "dither", 0.5f), (int) num(a, "quantizeSpeed", 3),
                            (int) num(a, "loopCount", 0), spec.transparent(), (int) num(a, "alphaThreshold", 128),
                            (int) num(a, "temporalTolerance", 3));
                    Path partial = out.resolveSibling(out.getFileName() + ".part");
                    try (var fileOut = new java.io.BufferedOutputStream(Files.newOutputStream(partial), 1 << 16);
                         var gifEnc = new HeadlessGifEncoder(fileOut, spec.width(), spec.height(), gifOptions)) {
                        renderAnimationExportFrames(sk, a, spec, gifEnc::addFrame);
                        gifEnc.finish();
                    } catch (Throwable e) { // includes OutOfMemoryError: never leave a half-written .part behind
                        try {
                            Files.deleteIfExists(partial);
                        } catch (IOException suppressed) {
                            e.addSuppressed(suppressed);
                        }
                        throw e;
                    }
                    Files.move(partial, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    bytes = Files.size(out);
                }
                case "tight_atlas_plan" -> {
                    List<PolygonTightPacker.PackItem> items = new ArrayList<>();
                    for (SlotModel sl : sk.slots) {
                        if (sl == null || !sl.visible || sl.activeAttachment == null) continue;
                        if (sl.activeAttachment instanceof RegionAttachmentModel reg) {
                            float rw = Math.max(8.0f, reg.width);
                            float rh = Math.max(8.0f, reg.height);
                            items.add(new PolygonTightPacker.PackItem(sl.name, List.of(
                                    new PolygonTightPacker.Point2D(0, 0), new PolygonTightPacker.Point2D(rw, 0),
                                    new PolygonTightPacker.Point2D(rw, rh), new PolygonTightPacker.Point2D(0, rh)), 2));
                        } else if (sl.activeAttachment instanceof MeshAttachmentModel mesh && mesh.vertices != null && mesh.vertices.size >= 6) {
                            float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
                            float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
                            for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
                                minX = Math.min(minX, mesh.vertices.get(i));
                                maxX = Math.max(maxX, mesh.vertices.get(i));
                                minY = Math.min(minY, mesh.vertices.get(i + 1));
                                maxY = Math.max(maxY, mesh.vertices.get(i + 1));
                            }
                            int hullPts = Math.max(3, Math.min(mesh.hullLength / 2, mesh.vertices.size / 2));
                            List<PolygonTightPacker.Point2D> poly = new ArrayList<>(hullPts);
                            for (int i = 0; i < hullPts; i++) {
                                poly.add(new PolygonTightPacker.Point2D(
                                        mesh.vertices.get(i * 2) - minX,
                                        mesh.vertices.get(i * 2 + 1) - minY));
                            }
                            items.add(new PolygonTightPacker.PackItem(sl.name, poly, 2));
                        }
                    }
                    if (items.isEmpty()) {
                        items.add(new PolygonTightPacker.PackItem(
                                sk.name, List.of(new PolygonTightPacker.Point2D(0, 0), new PolygonTightPacker.Point2D(40, 0),
                                        new PolygonTightPacker.Point2D(40, 20), new PolygonTightPacker.Point2D(0, 20)), 2));
                    }
                    int maxAtlas = Math.max(512, (int) num(a, "maxSize", 2048));
                    var res = PolygonTightPacker.pack(items, maxAtlas, true);
                    String plan = "{\"items\":" + items.size() + ",\"width\":" + res.atlasWidth() + ",\"height\":" + res.atlasHeight()
                            + ",\"savings\":" + res.areaSavingsRatio() + "}";
                    Files.writeString(out, plan, StandardCharsets.UTF_8);
                    bytes = plan.length();
                }
                default -> {
                    return AgentToolResult.failure("Unsupported export format: " + fmt);
                }
            }
            return AgentToolResult.success("{\"format\":\"" + esc(fmt) + "\",\"path\":\"" + esc(out.toString()) + "\",\"size\":" + bytes + "}",
                    exportWarnings, List.of(out.toString()));
        });
        add("workflow.run_recipe", "automation", "Execute a built-in workflow template (psd_to_vtuber_inp, psd_to_game_glb, audio_to_lipsync_puppet) or inline JSON recipe.",
                obj("{\"template\":{\"type\":\"string\"},\"recipeJson\":{\"type\":\"string\"},\"variables\":{\"type\":\"object\"}}"),
                false, (s, a) -> {
            String inline = str(a, "recipeJson", "");
            String template = str(a, "template", "audio_to_lipsync_puppet");
            String recipe = inline.isBlank() ? WorkflowRecipeRunner.builtInRecipe(template) : inline;
            if (recipe == null || recipe.isBlank()) {
                return AgentToolResult.failure("Unknown workflow template: " + template);
            }
            Map<String, String> vars = new LinkedHashMap<>();
            JsonValue vNode = a != null ? a.get("variables") : null;
            if (vNode != null && vNode.isObject()) {
                for (JsonValue c = vNode.child; c != null; c = c.next) {
                    vars.put(c.name, c.asString());
                }
            }
            WorkflowRecipeRunner.RecipeReport rep = WorkflowRecipeRunner.runJson(s, recipe, vars);
            return rep.ok()
                    ? AgentToolResult.success(rep.toJson())
                    : AgentToolResult.failure(rep.toJson());
        });
        add("plugin.list", "plugin", "List loaded RigFlow plugins and registered local AI inference providers.",
                obj("{}"), true, (s, a) -> {
            StringBuilder sb = new StringBuilder("{\"plugins\":[");
            var plugins = org.rigflow.editor.plugin.PluginManager.loadedPlugins();
            for (int i = 0; i < plugins.size(); i++) {
                if (i > 0) sb.append(',');
                var p = plugins.get(i);
                sb.append("{\"id\":\"").append(esc(p.id()))
                        .append("\",\"name\":\"").append(esc(p.displayName()))
                        .append("\",\"version\":\"").append(esc(p.version())).append("\"}");
            }
            sb.append("],\"aiProviders\":[");
            var providers = org.rigflow.editor.live.AiInferenceRegistry.providers();
            for (int i = 0; i < providers.size(); i++) {
                if (i > 0) sb.append(',');
                var pr = providers.get(i);
                sb.append("{\"id\":\"").append(esc(pr.id()))
                        .append("\",\"priority\":").append(pr.priority())
                        .append(",\"face\":").append(pr.supportsFaceTracking())
                        .append(",\"audio\":").append(pr.supportsAudioPhonemes()).append('}');
            }
            sb.append("]}");
            return AgentToolResult.success(sb.toString());
        });
        add("runtime.export_player", "export", "Export standalone starter runtime player packages for unity, godot, web, or all.",
                obj("{\"target\":{\"type\":\"string\"},\"outputDir\":{\"type\":\"string\"}}"),
                true, (s, a) -> {
            String target = str(a, "target", "all").toLowerCase(Locale.ROOT);
            Path outDir = s.resolveSafePath(str(a, "outputDir", "runtime_export"));
            Project proj = s.ensureProject();
            var sum = switch (target) {
                case "unity" -> org.rigflow.runtime.CrossEngineRuntimeExporter.exportUnity(proj, outDir);
                case "godot" -> org.rigflow.runtime.CrossEngineRuntimeExporter.exportGodot(proj, outDir);
                case "web" -> org.rigflow.runtime.CrossEngineRuntimeExporter.exportWeb(proj, outDir);
                case "all" -> org.rigflow.runtime.CrossEngineRuntimeExporter.exportAll(proj, outDir);
                default -> null;
            };
            if (sum == null) {
                return AgentToolResult.failure("Unsupported runtime target: " + target);
            }
            return AgentToolResult.success("{\"target\":\"" + esc(target) + "\",\"outputDir\":\"" + esc(outDir.toString())
                    + "\",\"fileCount\":" + sum.fileCount() + "}", List.of(), sum.files());
        });
    }

    public static String exportMcpToolsListJson() {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("{\"tools\":[");
        List<AgentTool> list = all();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            AgentTool t = list.get(i);
            sb.append("{\"name\":\"").append(esc(t.name()))
                    .append("\",\"description\":\"").append(esc(t.description()))
                    .append("\",\"inputSchema\":").append(t.inputSchemaJson()).append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    public static String exportOpenAiToolsJson() {
        StringBuilder sb = new StringBuilder(4096);
        sb.append('[');
        List<AgentTool> list = all();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            AgentTool t = list.get(i);
            sb.append("{\"type\":\"function\",\"function\":{\"name\":\"")
                    .append(esc(t.name().replace('.', '_')))
                    .append("\",\"description\":\"").append(esc(t.description()))
                    .append("\",\"parameters\":").append(t.inputSchemaJson()).append("}}");
        }
        sb.append(']');
        return sb.toString();
    }

    public static String exportGeminiToolsJson() {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("[{\"functionDeclarations\":[");
        List<AgentTool> list = all();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            AgentTool t = list.get(i);
            sb.append("{\"name\":\"").append(esc(t.name().replace('.', '_')))
                    .append("\",\"description\":\"").append(esc(t.description()))
                    .append("\",\"parameters\":").append(t.inputSchemaJson()).append('}');
        }
        sb.append("]}]");
        return sb.toString();
    }

    public static String exportMcpClientConfigJson() {
        return "{\"mcpServers\":{\"rigflow\":{\"command\":\"java\",\"args\":[\"--enable-native-access=ALL-UNNAMED\",\"-Dorg.lwjgl.system.memoryBackend=ffm\",\"-XX:+UseCompactObjectHeaders\",\"-jar\",\"rigflow-launcher.jar\",\"--mcp\"]}}}";
    }

    public static void exportSchemaBundle(Path outDir) throws IOException {
        Files.createDirectories(outDir);
        Files.writeString(outDir.resolve("mcp-tools.json"), exportMcpToolsListJson(), StandardCharsets.UTF_8);
        Files.writeString(outDir.resolve("mcp-client-config.json"), exportMcpClientConfigJson(), StandardCharsets.UTF_8);
        Files.writeString(outDir.resolve("openai-tools.json"), exportOpenAiToolsJson(), StandardCharsets.UTF_8);
        Files.writeString(outDir.resolve("gemini-tools.json"), exportGeminiToolsJson(), StandardCharsets.UTF_8);
    }

    @FunctionalInterface
    private interface ToolFn {
        AgentToolResult run(AgentSession session, JsonValue args) throws Exception;
    }

    private record BuiltInTool(String name, String category, String description, String inputSchemaJson, boolean readOnly,
            ToolFn fn) implements AgentTool {
        @Override public AgentToolResult execute(AgentSession s, JsonValue a) throws Exception { return this.fn.run(s, a); }
    }

    private static void add(String name, String category, String desc, String schema, boolean readOnly, ToolFn fn) {
        register(new BuiltInTool(name, category, desc, schema, readOnly, fn));
    }

    private static String obj(String propsJson) {
        return "{\"type\":\"object\",\"properties\":" + propsJson + "}";
    }

    private static String str(JsonValue a, String key, String fallback) {
        return (a != null && a.has(key) && !a.get(key).isNull()) ? a.getString(key) : fallback;
    }

    private static float num(JsonValue a, String key, float fallback) {
        return (a != null && a.has(key) && a.get(key).isNumber()) ? a.getFloat(key) : fallback;
    }

    private static boolean bool(JsonValue a, String key, boolean fallback) {
        return (a != null && a.has(key) && a.get(key).isBoolean()) ? a.getBoolean(key) : fallback;
    }

    private static String esc(String s) {
        return AgentToolResult.escape(s);
    }

    /**
     * Runs work on a session's project on the main thread, when a GUI is up. There is one set of warps, bindings, and
     * the like for all projects, which the editor changes on that thread too: a tool on another thread could take it
     * over halfway through a change, or lose it to the editor halfway through its own.
     * The session has its own project, so nothing goes into the editor's undo history meanwhile.
     */
    static <T> T onModelThread(Callable<T> work) throws Exception {
        Callable<T> unrecorded = () -> {
            UndoManager.pauseRecording();
            try {
                return work.call();
            } finally {
                UndoManager.resumeRecording();
            }
        };
        if (EditorGlobals.editor == null || EditorGlobals.editor.headlessFlag || EditorGlobals.editor.mainThread == Thread.currentThread()) {
            return unrecorded.call();
        }
        FutureTask<T> task = new FutureTask<>(unrecorded);
        EditorGlobals.runOnMainThreadAndWait(task);
        try {
            return task.get();
        } catch (ExecutionException e) {
            throw e.getCause() instanceof Exception cause ? cause : e;
        }
    }

    /**
     * Brings the animate pose, which the headless preview draws, up to date after a tool changed the setup pose of
     * the given bones: they return to their setup transform, then the current puppet parameter values apply again.
     */
    private static void refreshAnimatePose(SkeletonModel sk, BoneModel... changed) {
        for (BoneModel b : changed) {
            b.animateX = b.setupX;
            b.animateY = b.setupY;
            b.animateRotation = b.setupRotation;
            b.animateScaleX = b.setupScaleX;
            b.animateScaleY = b.setupScaleY;
            b.animateShearX = b.setupShearX;
            b.animateShearY = b.setupShearY;
        }
        PuppetRigManager.evaluateAndApply(sk);
    }

    private static BoneModel findOrCreateBone(SkeletonModel sk, String name) {
        for (BoneModel b : sk.bones) {
            if (name.equals(b.name)) return b;
        }
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
        b.parent = sk.bones.notEmpty() ? sk.bones.first() : null;
        b.index = sk.bones.size;
        sk.bones.add(b);
        return b;
    }

    /**
     * The path an attachment keeps for a picture of the workspace. The editor looks for it from the images folder of
     * the skeleton; a skeleton without one gets the folder of the picture. A picture that is not in the images folder
     * keeps its path and adds a warning, because the editor will not find it.
     */
    private static String pathInImagesFolder(AgentSession s, SkeletonModel sk, String raw, List<String> warnings) {
        Path file;
        try {
            file = s.workspaceRoot().resolve(raw).normalize();
        } catch (InvalidPathException e) {
            warnings.add("'" + raw + "' is not a file path, so the editor will show the picture as missing.");
            return raw;
        }
        if ((sk.imagesPath == null || sk.imagesPath.isBlank()) && file.startsWith(s.workspaceRoot()) && Files.isRegularFile(file)) {
            sk.imagesPath = file.getParent().toString();
        }
        // After saving, the folder is relative to the project file.
        Path base = sk.project == null || sk.project.filePath == null ? s.workspaceRoot() : Path.of(sk.project.filePath).getParent();
        Path images = base.resolve(sk.imagesPath == null ? "" : sk.imagesPath).normalize();
        if (file.startsWith(images)) return images.relativize(file).toString().replace('\\', '/');
        Path inFolder = images.resolve(raw).normalize();
        if (!inFolder.startsWith(images) || !Files.isRegularFile(inFolder) && !Files.isRegularFile(images.resolve(raw + ".png"))) {
            warnings.add("The editor looks for pictures in " + images + " and will show '" + raw + "' as missing. Put the file there.");
        }
        return raw;
    }

    private static SlotModel findSlot(SkeletonModel sk, String name) {
        for (SlotModel s : sk.slots) {
            if (name.equals(s.name)) return s;
        }
        return null;
    }

    private static SlotModel findOrCreateSlot(SkeletonModel sk, String name, BoneModel bone) {
        SlotModel existing = findSlot(sk, name);
        if (existing != null) return existing;
        SlotModel s = new SlotModel();
        s.skeleton = sk;
        s.name = name;
        s.bone = bone != null ? bone : sk.bones.first();
        sk.slots.add(s);
        sk.drawOrder.add(s);
        return s;
    }

    /** Moves a slot to another bone. The art that it has stays where it is in the setup pose. */
    private static void moveSlot(SlotModel slot, BoneModel bone, List<String> warnings) {
        if (slot.bone == bone) return;
        // changeBone reads the runtime bones, which follow the animated pose in Animate mode.
        boolean animateMode = EditorGlobals.editor.animateMode;
        EditorGlobals.editor.animateMode = false;
        try {
            slot.skeleton.updateWorldTransform();
            slot.changeBone(bone);
        } finally {
            EditorGlobals.editor.animateMode = animateMode;
        }
        for (WarpDeformer d : WarpDeformerManager.resolveChainForSlot(slot.skeleton.name, slot.name)) {
            if (d.anchorBone == null) continue;
            BoneModel carrier = bone;
            while (carrier != null && !carrier.name.equals(d.anchorBone)) carrier = carrier.parent;
            if (carrier == null) {
                warnings.add("Warp deformer '" + d.id + "' still goes along with bone '" + d.anchorBone + "', which does not carry bone '"
                        + bone.name + "'. Make it again with deform.create_warp to let it follow slot '" + slot.name + "'.");
            }
        }
    }

    private static Path resolveSlotImageFile(AgentSession session, SkeletonModel sk, String[] candidates) {
        Path skelImages = (sk != null && sk.imagesPath != null && !sk.imagesPath.isBlank())
                ? Path.of(sk.imagesPath) : null;
        Path wsRoot = session != null ? session.workspaceRoot() : null;
        for (String name : candidates) {
            if (name == null || name.isBlank()) continue;
            for (String suffix : new String[] { "", ".png" }) {
                String rel = name.endsWith(".png") && !suffix.isEmpty() ? name : name + suffix;
                Path[] paths = {
                    skelImages != null ? skelImages.resolve(rel) : null,
                    wsRoot != null ? wsRoot.resolve(rel) : null,
                    wsRoot != null ? wsRoot.resolve("layers").resolve(rel) : null,
                    Path.of(rel)
                };
                for (Path p : paths) {
                    if (p != null && Files.isRegularFile(p)) {
                        return p;
                    }
                }
            }
        }
        return null;
    }

    private static String resolveBoneNameOrAlias(SkeletonModel sk, String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return sk != null && sk.bones.notEmpty() ? sk.bones.first().name : "root";
        }
        if (sk != null && sk.findBone(rawName) != null) {
            return rawName;
        }
        String alias = AutoRigTemplateEngine.matchSemanticBoneName(rawName);
        if (alias != null && sk != null && sk.findBone(alias) != null) {
            return alias;
        }
        return rawName;
    }

    private static AnimationModel resolveExportAnimation(SkeletonModel sk, String requestedName) {
        if (sk == null || sk.animations == null || sk.animations.isEmpty()) return null;
        if (requestedName != null && !requestedName.isBlank()) {
            for (AnimationModel am : sk.animations) {
                if (am != null && requestedName.equals(am.name)) return am;
            }
        }
        // Prefer first non-physics animation that has real timelines or baked keys
        for (AnimationModel am : sk.animations) {
            if (am == null) continue;
            if (am.name != null && am.name.toLowerCase(Locale.ROOT).contains("physics")) continue;
            if (hasKeyframes(am)) return am;
        }
        for (AnimationModel am : sk.animations) {
            if (am != null && hasKeyframes(am)) return am;
        }
        return null;
    }

    private static AnimationModel findBakedPhysicsAnimation(SkeletonModel sk, AnimationModel primary) {
        if (sk == null || sk.animations == null) return null;
        for (AnimationModel am : sk.animations) {
            if (am == null || am == primary) continue;
            if (am.name != null && am.name.toLowerCase(Locale.ROOT).contains("physics") && hasKeyframes(am)) {
                return am;
            }
        }
        return null;
    }

    private static boolean hasKeyframes(AnimationModel am) {
        if (am == null) return false;
        if (am.animation != null && am.animation.timelines != null && am.animation.timelines.notEmpty()) return true;
        if (am.timelineGroups != null) {
            for (var tg : am.timelineGroups) {
                if (tg != null && tg.timelines != null) {
                    for (var tl : tg.timelines) {
                        if (tl != null && tl.keys != null && tl.keys.notEmpty()) return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Builds exact coupled 3D multi-depth ellipsoidal surface projection control-point deltas for genuine 3/4 2.5D head turns
     * ({@code R_x(pitch) * R_y(yaw)} + focal perspective) around a shared 3D cranial pivot {@code (0, pivotY, 0)}.
     * Supports:
     * <ul>
     *   <li>{@code sphere_head_25d}: shared facial features / nose / eyes at configurable {@code zOffset} depth plane</li>
     *   <li>{@code face_contour_25d}: anime 3/4 cheek-bone convex curve, subtle far temple tuck, and 3D chin sweep</li>
     *   <li>{@code hair_layer_25d}: front bangs root-to-tip Z-arch, side-lock near fullness / far tuck, and negative-Z back hair</li>
     * </ul>
     * Guarantees 0.000px error at rest (0,0), rounded crown roll-over on pitch down, and smooth lower-hair damping.
     */
    private static float[] buildSphereHead3dDelta(
            WarpDeformer wd,
            String warpMode,
            float yawRad,
            float pitchRad,
            float depthScale,
            float zOffset,
            float pivotYFrac,
            float nearFill,
            float sideBias,
            float rootZScale,
            float anchorNx,
            float anchorNy,
            float minFarScaleX) {
        int cols = wd.cols;
        int rows = wd.rows;
        float rx = Math.max(1.0f, wd.restWidth * 0.5f);
        float pYFrac = Math.max(0.15f, Math.min(0.85f, pivotYFrac));
        // Head vertical radius covers the skull from pivotYFrac up to top (1.0), leaving any lower draping hair
        // below the chin cleanly inside [0,1]^2 with smoothly damped motion (zero wild bottom-row extrapolation!).
        float headRy = Math.max(1.0f, wd.restHeight * Math.min(pYFrac, 1.0f - pYFrac));
        float rz = rx * 0.78f;
        float focal = rx * 5.0f;
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);
        float absSinY = Math.abs(sinY);
        float yawSign = Math.signum(yawRad);
        float cosP = (float) Math.cos(pitchRad);
        float sinP = (float) Math.sin(pitchRad);
        if (warpMode != null && warpMode.startsWith("live25d_")) {
            return buildCylindricalLive25dDelta(
                    wd, warpMode, yawRad, pitchRad, depthScale, zOffset, pivotYFrac, sideBias, rootZScale,
                    anchorNx, anchorNy, minFarScaleX);
        }
        boolean isLoomis = warpMode != null && warpMode.startsWith("loomis_");
        boolean isFaceContour = "face_contour_25d".equals(warpMode) || "loomis_face_25d".equals(warpMode);
        boolean isHairLayer = "hair_layer_25d".equals(warpMode) || "loomis_hair_25d".equals(warpMode);
        if (isLoomis) {
            rz = rx * 0.62f;
            focal = rx * 6.2f; // natural portrait telephoto lens (zero fish-eye balloon bulge!)
        }
        float[] delta = new float[cols * rows * 2];
        for (int r = 0; r < rows; r++) {
            float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
            float py = (v0 - pYFrac) * wd.restHeight;
            float ny = py / headRy; // 0 = eyes/head center, +1 = crown, -1 = below chin, < -1 = draping side locks
            // Smoothly damp draping hair tips well below the chin so they stay gracefully anchored over collar/shoulders
            float belowFade = (ny < -0.95f) ? Math.max(0.18f, 1.0f - (-0.95f - ny) * 0.65f) : 1.0f;
            float crownZone = Math.max(0.0f, (ny - 0.30f) / 0.70f);
            float faceBand = (float) Math.exp(-Math.pow((ny + 0.10f) / 0.75f, 2.0));
            for (int c = 0; c < cols; c++) {
                float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                float nx = (u0 - 0.5f) * 2.0f; // -1 = left, +1 = right
                float nyClamped = Math.max(-1.05f, Math.min(1.05f, ny));
                float dome;
                if (isLoomis) {
                    // Anatomical Loomis-plane human/anime skull:
                    //   - Broad planar frontal mask across |nx|<=0.52 (eyes/cheeks/mouth/chin stay solid, NO beach-ball bulge!)
                    //   - Crisp temple/zygomatic bevel turning back onto the side planes of the skull for |nx|>0.55
                    //   - Protruding 3D mandible/chin (ny down to -0.88 stays full front-face depth so chin aligns with mouth!)
                    float absNx = Math.min(1.0f, Math.abs(nx));
                    float maskX = (float) Math.pow(Math.max(0.0, 1.0 - Math.pow(absNx, 2.75)), 0.54);
                    float maskY = (ny >= 0.0f)
                            ? (float) Math.pow(Math.max(0.0, 1.0 - Math.pow(Math.min(1.0f, ny), 2.30) * 0.72), 0.65)
                            : (1.0f - Math.min(1.0f, Math.max(0.0f, (-ny - 0.88f) / 0.35f)) * 0.32f);
                    dome = maskX * maskY;
                } else {
                    float r2 = Math.min(1.0f, nx * nx + nyClamped * nyClamped * 0.52f);
                    dome = (float) Math.pow(Math.max(0.0, 1.0 - r2), 0.78);
                }
                float zEff = zOffset;
                if (isHairLayer && zOffset > 0.0f && Math.abs(sideBias) < 0.05f) {
                    // Front bangs arch out from the scalp part (ny=+1) over the forehead (ny=0..0.55),
                    // keeping the crown root fused seamlessly while bang tips sweep cleanly across the brows!
                    float rootFrac = Math.max(0.0f, Math.min(1.0f, (ny - 0.52f) / 0.48f));
                    float rootTaper = 1.0f - rootFrac * (1.0f - Math.max(0.0f, Math.min(1.0f, rootZScale)));
                    zEff = zOffset * rootTaper;
                }
                float nz = (dome * depthScale + zEff) * belowFade;
                float px = nx * rx;
                float pz = nz * rz;
                // 3D yaw (around Y) then pitch (around X) around the shared 3D cervical/cranial pivot
                float x1 = px * cosY + pz * sinY;
                float z1 = -px * sinY + pz * cosY;
                float y2 = py * cosP + z1 * sinP;
                float z2 = -py * sinP + z1 * cosP;
                // Preserve full rounded skull silhouette on the near outer side rotating into view
                float nearSide = (yawRad >= 0.0f) ? Math.max(0.0f, -nx) : Math.max(0.0f, nx);
                float farSide = (yawRad >= 0.0f) ? Math.max(0.0f, nx) : Math.max(0.0f, -nx);
                float nearFillX = -yawSign * (1.0f - cosY) * rx * nearFill * nearSide * nearSide;
                // Spherical crown roll-over on pitch down so the upper head stays round (never flattens at 12:00!)
                float crownRollY = (pitchRad < 0.0f && zOffset >= -0.25f)
                        ? (-sinP) * headRy * 0.22f * crownZone * crownZone * Math.max(0.25f, 1.0f - nx * nx * 0.65f)
                        : 0.0f;
                float sculptX = 0.0f;
                float sculptY = 0.0f;
                float widthPreserve = 1.0f;
                float heightPreserve = 1.0f;
                if (isLoomis) {
                    // Solid 3D cranium width preservation (spatially uniform — ZERO nearSide stretch ramp so star clip,
                    // braid, and near eyebrow NEVER stretch horizontally, keeping turned skull width at ~98-100% of rest!).
                    float lostCosY = Math.max(0.0f, 1.0f - cosY);
                    float lostCosP = Math.max(0.0f, 1.0f - cosP);
                    widthPreserve = 1.0f + lostCosY * (isHairLayer ? 0.56f : 0.68f);
                    // Preserve vertical head & eye height on pitch-up so look-up NEVER pancakes or squashes eyes into slits!
                    if (pitchRad > 0.0f) {
                        heightPreserve = 1.0f + lostCosP * 0.78f;
                    }
                    if (isFaceContour) {
                        if (absSinY > 1.0e-4f) {
                            // Sleek anime 3/4 cheekbone & far-jaw taper (zero bowl-shaped near-jaw bloat!)
                            float cheekBell = (float) Math.exp(-Math.pow((ny + 0.30f) / 0.24f, 2.0));
                            float templeBell = (float) Math.exp(-Math.pow((ny - 0.14f) / 0.22f, 2.0));
                            float farJawBell = (float) Math.exp(-Math.pow((ny + 0.62f) / 0.24f, 2.0));
                            sculptX += yawSign * absSinY * rx * 0.036f * farSide * farSide * cheekBell;
                            sculptX -= yawSign * absSinY * rx * 0.030f * farSide * farSide * templeBell;
                            sculptX -= yawSign * absSinY * rx * 0.038f * farSide * farJawBell;
                        }
                        // Pitch down narrows chin slightly in perspective; pitch up keeps sleek jaw (never widens into pancake!)
                        if (sinP < -1.0e-4f) {
                            float lowerJaw = Math.max(0.0f, Math.min(1.0f, (-ny - 0.25f) / 0.65f));
                            sculptX += sinP * px * 0.06f * lowerJaw;
                        } else if (sinP > 1.0e-4f) {
                            float lowerJaw = Math.max(0.0f, Math.min(1.0f, (-ny - 0.20f) / 0.70f));
                            sculptX -= sinP * px * 0.04f * lowerJaw;
                        }
                    } else if (isHairLayer && Math.abs(sideBias) > 0.05f && absSinY > 1.0e-4f) {
                        // Gentle far-side lock hug only; near-side hair & braid stay natural with zero horizontal bloat!
                        if (sideBias * yawRad > 0.0f) {
                            sculptX -= yawSign * absSinY * rx * 0.025f * faceBand;
                        }
                    }
                } else if (isFaceContour && absSinY > 1.0e-4f) {
                    // Legacy face_contour_25d sculpting
                    float cheekBell = (float) Math.exp(-Math.pow((ny + 0.32f) / 0.25f, 2.0));
                    float templeBell = (float) Math.exp(-Math.pow((ny - 0.22f) / 0.24f, 2.0));
                    float chinBell = (float) Math.exp(-Math.pow((ny + 0.80f) / 0.25f, 2.0))
                            * Math.max(0.0f, 1.0f - nx * nx * 2.0f);
                    float farJawBell = (float) Math.exp(-Math.pow((ny + 0.64f) / 0.22f, 2.0));
                    sculptX += yawSign * absSinY * rx * 0.085f * farSide * farSide * cheekBell;
                    sculptX -= yawSign * absSinY * rx * 0.075f * farSide * farSide * templeBell;
                    sculptX += sinY * rx * 0.13f * chinBell;
                    sculptX -= yawSign * absSinY * rx * 0.065f * farSide * farJawBell;
                } else if (isHairLayer && Math.abs(sideBias) > 0.05f && absSinY > 1.0e-4f) {
                    // Independent side-lock 3D wrap: near lock expands to show side of skull; far lock hugs far cheek
                    if (sideBias * yawRad < 0.0f) {
                        sculptX -= yawSign * absSinY * rx * 0.085f * faceBand * nearSide;
                    } else {
                        sculptX -= yawSign * absSinY * rx * 0.085f * faceBand;
                    }
                }
                float persp0 = focal / Math.max(rx * 1.8f, focal - pz);
                float persp = focal / Math.max(rx * 1.8f, focal - z2);
                float pScale = persp / persp0;
                float projX = (x1 * widthPreserve + (isLoomis ? 0.0f : nearFillX) + sculptX) * pScale;
                float projY = (y2 * heightPreserve + crownRollY + sculptY) * pScale;
                int idx = (r * cols + c) * 2;
                delta[idx] = (projX - px) * belowFade;
                delta[idx + 1] = (projY - py) * belowFade;
            }
        }
        return delta;
    }

    /**
     * Flagship High-Range-of-Motion 2.5D Cylindrical-Arc 3D Skull Projection ({@code live25d_face}, {@code live25d_features},
     * {@code live25d_hair}, {@code live25d_cranium}).
     * <p>
     * Unlike linear flat-card rotation ({@code x*cos + z*sin}), which keeps the chin near 50% and squeezes total width by
     * {@code cos(yaw)}, true angular cylindrical mapping ({@code phi = asin(nx * sin(phiMax)) -> phi' = phi + theta})
     * produces authentic commercial 3/4 anime asymmetry (~62% expansive near cheek / ~38% contoured far cheek),
     * keeps total skull and face width ~100% solid (zero squished egg, zero near-side balloon bloat), swings the hair-part,
     * nose, mouth, and chin tip cohesively to the far edge of the neck, and sweeps a clean diagonal near jawline!
     */
    private static float[] buildCylindricalLive25dDelta(
            WarpDeformer wd,
            String warpMode,
            float yawRad,
            float pitchRad,
            float depthScale,
            float zOffset,
            float pivotYFrac,
            float sideBias,
            float rootZScale,
            float anchorNx,
            float anchorNy,
            float minFarScaleX) {
        int cols = wd.cols;
        int rows = wd.rows;
        float rx = Math.max(1.0f, wd.restWidth * 0.5f);
        float pYFrac = Math.max(0.15f, Math.min(0.85f, pivotYFrac));
        float headRy = Math.max(1.0f, wd.restHeight * Math.min(pYFrac, 1.0f - pYFrac));
        float sinY = (float) Math.sin(yawRad);
        float absSinY = Math.abs(sinY);
        float yawSign = Math.signum(yawRad);
        float cosP = (float) Math.cos(pitchRad);
        float sinP = (float) Math.sin(pitchRad);
        float lostCosP = Math.max(0.0f, 1.0f - cosP);
        float phiMax = 1.54f; // ~88.2 deg
        float lim = 1.40f;    // ~80.2 deg soft horizon clamp (strictly monotonic, zero vertex folding!)
        boolean isEyeChild = "live25d_eye_child".equals(warpMode);
        boolean isMouthChild = "live25d_mouth_child".equals(warpMode);
        if (isEyeChild) {
            // Hierarchical per-eye child deformer (evaluated BEFORE parent head warp!):
            // - Near eye stays bright, big, open, and round (~98% width, +2% height — ZERO squished/cramped near eye!)
            // - Far eye foreshortens naturally (~86% child * ~82% parent sphere = ~70% final width, 100% height)
            // - Crisp 3D spherical pitch curvature on upper & lower lids on look_up & lean_forward!
            float[] eyeDelta = new float[cols * rows * 2];
            boolean isFarEye = (sideBias * yawRad > 0.0f);
            // Exact blue eye-box progression from user 3-angle blueprint:
            // - Far eye foreshortens cleanly (1.00 -> 0.80 -> 0.70x) pinned near far oval edge (~7% of RED_UP)
            // - Near eye stays crisp (~0.98x rest, zero taffy stretch) inside sleek egg-oval (~58..94% of RED_UP)
            float scaleX = isFarEye
                    ? Math.min(1.20f, 1.0f + absSinY * 0.28f * depthScale)
                    : Math.max(0.95f, 1.0f - absSinY * 0.04f * depthScale);
            float scaleY = isFarEye
                    ? (1.0f - absSinY * 0.02f * depthScale)
                    : (1.0f + absSinY * 0.02f * depthScale);
            // Compact rigid translation keeps near eye cleanly inside sleek tilted egg-oval without widening eye gap
            float eyeShiftX = isFarEye
                    ? (sinY * rx * 0.05f * depthScale)
                    : (-sinY * rx * 0.14f * depthScale);
            float ry = Math.max(1.0f, wd.restHeight * 0.5f);
            for (int r = 0; r < rows; r++) {
                float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
                float nyL = (v0 - 0.5f) * 2.0f;
                float pyL = nyL * ry;
                for (int c = 0; c < cols; c++) {
                    float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                    float nxL = (u0 - 0.5f) * 2.0f;
                    float pxL = nxL * rx;
                    float outerFrac = (sideBias < 0.0f) ? Math.max(0.0f, -nxL) : Math.max(0.0f, nxL);
                    float orbitalTiltY = isFarEye
                            ? -absSinY * ry * 0.045f * outerFrac * depthScale
                            : absSinY * ry * 0.020f * outerFrac * depthScale;
                    // Smooth 3D spherical pitch curvature:
                    // - look_up (sinP > 0): lower lid gently lifts to hug iris bottom (eliminates startled sanpaku sclera!)
                    // - lean_forward (sinP < 0): upper lid softens gently over iris
                    float lidPitchGain = (sinP >= 0.0f)
                            ? ((nyL >= 0.0f) ? 0.11f : 0.28f)
                            : ((nyL >= 0.0f) ? 0.16f : 0.08f);
                    float pitchArcY = sinP * ry * lidPitchGain * (1.0f - nxL * nxL * 0.65f);
                    float projX = pxL * scaleX + eyeShiftX;
                    float projY = pyL * scaleY + orbitalTiltY + pitchArcY;
                    int idx = (r * cols + c) * 2;
                    eyeDelta[idx] = projX - pxL;
                    eyeDelta[idx + 1] = projY - pyL;
                }
            }
            return eyeDelta;
        }
        if (isMouthChild) {
            // Hierarchical mouth child deformer (evaluated BEFORE parent head warp!):
            // Authentic 3/4 asymmetric far-lip foreshortening + strict collinearity under the nose tip!
            float[] mouthDelta = new float[cols * rows * 2];
            float ry = Math.max(1.0f, wd.restHeight * 0.5f);
            for (int r = 0; r < rows; r++) {
                float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
                float nyL = (v0 - 0.5f) * 2.0f;
                float pyL = nyL * ry;
                for (int c = 0; c < cols; c++) {
                    float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                    float nxL = (u0 - 0.5f) * 2.0f;
                    float pxL = nxL * rx;
                    boolean isFarHalf = (nxL * yawSign > 0.0f);
                    // True 3D cylindrical muzzle wrap: far half foreshortens cleanly (~62% of near half),
                    // balanced naturally between nose and crisp V-chin (never floating too high or drifting to far cheek on diag_up_right!)
                    float sx = isFarHalf
                            ? Math.max(0.54f, 1.0f - absSinY * 0.60f * depthScale)
                            : Math.max(0.86f, 1.0f - absSinY * 0.16f * depthScale);
                    // Law 3 (User 4-Law Formula): Mouth sits at ~29-31% along tilted face axis (behind nose ~22%, slightly ahead of chin ~35%)
                    float centerFollowX = -sinY * rx * 0.08f * depthScale;
                    float sy = 1.0f - absSinY * 0.12f * depthScale;
                    float compactLiftY = absSinY * ry * 0.02f * depthScale;
                    float pitchLipArcY = sinP * ry * 0.24f * (1.0f - nxL * nxL * 0.90f);
                    float projX = pxL * sx + centerFollowX;
                    float projY = pyL * sy + compactLiftY + (isFarHalf ? absSinY * ry * 0.015f * Math.abs(nxL) : 0.0f) + pitchLipArcY;
                    int idx = (r * cols + c) * 2;
                    mouthDelta[idx] = projX - pxL;
                    mouthDelta[idx + 1] = projY - pyL;
                }
            }
            return mouthDelta;
        }
        if (warpMode != null && warpMode.endsWith("_3565")) {
            return buildCommercial3565Live25dDelta(
                    wd, warpMode, yawRad, pitchRad, depthScale, zOffset, pivotYFrac, sideBias, rootZScale);
        }
        boolean isFace = "live25d_face".equals(warpMode);
        boolean isHair = "live25d_hair".equals(warpMode);
        boolean isCranium = "live25d_cranium".equals(warpMode);
        boolean isAccessory = "live25d_accessory".equals(warpMode);
        boolean isFeatures = !isFace && !isHair && !isCranium && !isAccessory;
        if (isAccessory) {
            // Rigid 3D-anchored accessory mode (hairpins, clips, bows, earrings):
            // Cohesively locked onto the live25d_hair_3565 cylinder (rCyl = 0.84) with genuine 3D plane perspective tilt
            // and clean bounded foreshortening (never floats onto outer silhouette edge or crushes into a vertical sliver!).
            float rCylAcc = 0.90f;
            float uRawA = anchorNx / rCylAcc;
            float uCylA = Math.max(-0.99f, Math.min(0.99f, uRawA));
            float uExcA = uRawA - uCylA;
            float phiA = (float) Math.asin(uCylA);
            float crownA = Math.max(0.0f, Math.min(1.0f, (anchorNy - 0.22f) / 0.78f));
            float vertA = (anchorNy > 0.45f) ? (1.0f - Math.min(1.0f, (anchorNy - 0.45f) / 0.55f) * 0.12f) : 1.0f;
            float thetaA = yawRad * (0.76f * depthScale + zOffset * 0.42f) * vertA;
            float phiRotA = phiA + thetaA;
            float phiEffA = (phiRotA > lim)
                    ? lim + (phiMax - lim) * (float) Math.tanh((phiRotA - lim) / (phiMax - lim))
                    : ((phiRotA < -lim)
                        ? -lim - (phiMax - lim) * (float) Math.tanh((-phiRotA - lim) / (phiMax - lim))
                        : phiRotA);
            float nearA = (yawRad >= 0.0f) ? Math.max(0.0f, -anchorNx) : Math.max(0.0f, anchorNx);
            float lostNearA = Math.max(0.0f, 1.0f - (float) Math.cos(Math.abs(thetaA)));
            float nearExpA = -yawSign * (lostNearA * 0.24f * nearA + absSinY * 0.05f * nearA);
            float neckShiftA = -sinY * (0.29f * depthScale);
            float ax = anchorNx * rx;
            float ay = anchorNy * headRy;
            float axProj = (rCylAcc * ((float) Math.sin(phiEffA) + uExcA) + nearExpA + neckShiftA) * rx;
            float cosPhiA = (float) Math.cos(phiEffA);
            float domeZA = cosPhiA * (0.82f * depthScale) * (1.0f - (float) Math.pow(crownA, 1.45) * 0.80f)
                    + zOffset * 0.85f * (1.0f - crownA * 0.55f);
            float yRotA = ay * cosP + (domeZA * headRy * 0.56f) * sinP;
            float fhA = (pitchRad > 0.0f) ? (1.0f + lostCosP * 0.38f * (1.0f - crownA * 0.35f)) : 1.0f;
            float upA = (pitchRad > 0.0f) ? sinP * headRy * 0.09f * (0.45f + 0.55f * crownA) : 0.0f;
            float rollA = (pitchRad < 0.0f) ? (-sinP) * headRy * 0.065f * crownA * (0.55f + 0.45f * Math.max(0.0f, cosPhiA)) : 0.0f;
            float ayProj = yRotA * fhA + upA + rollA;
            // Bounded rigid 3D plane perspective (readable foreshortened star on far turn + authentic 3D tilt on near turn!)
            float farFloor = Math.max(0.42f, Math.min(0.95f, minFarScaleX));
            float farSlope = (1.0f - farFloor) / 0.58f;
            boolean isFarAcc = (anchorNx * yawRad > 0.0f);
            float scaleX = isFarAcc
                    ? Math.max(farFloor, 1.0f - absSinY * farSlope)
                    : (1.0f - absSinY * 0.045f);
            float scaleY = 1.0f - lostCosP * 0.08f;
            float planeShearY = -yawSign * absSinY * (isFarAcc ? 0.10f : 0.14f);
            float projXAcc = axProj;
            float projYAcc = ayProj;
            // Law 1 (User 4-Law Formula): Cohesive facial-plane yaw-coupled roll tilt (0 -> ~5.8 -> ~9.3 deg) around neck/chin pivot!
            float rollAcc = yawRad * 0.350f * depthScale;
            float pivotRollYA = -0.34f * headRy;
            float cosRA = (float) Math.cos(rollAcc);
            float sinRA = (float) Math.sin(rollAcc);
            float dyAccP = projYAcc - pivotRollYA;
            float axFinal = projXAcc * cosRA - dyAccP * sinRA;
            float ayFinal = pivotRollYA + projXAcc * sinRA + dyAccP * cosRA;
            float[] accDelta = new float[cols * rows * 2];
            for (int r = 0; r < rows; r++) {
                float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
                float py = (v0 - pYFrac) * wd.restHeight;
                for (int c = 0; c < cols; c++) {
                    float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                    float px = (u0 - 0.5f) * 2.0f * rx;
                    float dxLocal = (px - ax) * scaleX;
                    float dyLocal = (py - ay) * scaleY + planeShearY * (px - ax);
                    float rxL = dxLocal * cosRA - dyLocal * sinRA;
                    float ryL = dxLocal * sinRA + dyLocal * cosRA;
                    float projX = axFinal + rxL;
                    float projY = ayFinal + ryL;
                    int idx = (r * cols + c) * 2;
                    accDelta[idx] = projX - px;
                    accDelta[idx + 1] = projY - py;
                }
            }
            return accDelta;
        }
        // Face & facial features sit on the inner cranial cylinder (rCyl = 0.78);
        // outer side-hair locks & cranium dome wrap around the wider outer hair volume (rCyl = 0.94)
        // so far side-hair frames cleanly outside the far cheek instead of collapsing into a 2px vertical needle!
        float rCyl = (isHair || isCranium) ? 0.94f : 0.78f;
        float softLimit = 0.94f;
        float[] delta = new float[cols * rows * 2];

        for (int r = 0; r < rows; r++) {
            float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
            float py = (v0 - pYFrac) * wd.restHeight;
            float ny = py / headRy; // 0 = eyes/mid-face, +1 = crown top, -0.78 = chin tip, < -0.95 = draping chest hair
            // Smooth C1 damping for draping lower side-hair tails (zero sharp bend kink at ny=-0.95!)
            float belowFade = (ny < -0.78f)
                    ? Math.max(0.24f, 1.0f - (float) Math.pow((-0.78f - ny) / 1.15f, 1.25) * 0.72f)
                    : 1.0f;
            float crownZone = Math.max(0.0f, Math.min(1.0f, (ny - 0.28f) / 0.72f));
            float faceBand = (float) Math.exp(-Math.pow((ny + 0.12f) / 0.78f, 2.0));
            // Subtle vertical depth taper only at the very top of crown (keeps mandible/chin full 100% front depth!)
            float vertTurnWeight = (ny > 0.40f)
                    ? (1.0f - Math.min(1.0f, (ny - 0.40f) / 0.60f) * 0.16f)
                    : 1.0f;
            for (int c = 0; c < cols; c++) {
                float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                float nx = (u0 - 0.5f) * 2.0f;
                float px = nx * rx;

                float zEff = zOffset;
                if (isHair && zOffset > 0.0f && Math.abs(sideBias) < 0.05f) {
                    float rootFrac = Math.max(0.0f, Math.min(1.0f, (ny - 0.52f) / 0.48f));
                    zEff = zOffset * (1.0f - rootFrac * (1.0f - Math.max(0.0f, Math.min(1.0f, rootZScale))));
                }

                // 1) True 3D Cranial-Cylinder Horizontal Rotation (phi' = phi + theta) with C1 smooth outer-hair overhang!
                float uRaw = nx / rCyl;
                float absURaw = Math.abs(uRaw);
                float uCyl;
                if (absURaw <= softLimit) {
                    uCyl = uRaw;
                } else {
                    float sgn = Math.signum(uRaw);
                    float span = 0.995f - softLimit;
                    uCyl = sgn * (softLimit + span * (float) Math.tanh((absURaw - softLimit) / span));
                }
                float uExcess = uRaw - uCyl; // 0 everywhere inside |nx| <= rCyl * softLimit
                float phi = (float) Math.asin(uCyl);
                float thetaGain = (isHair || isCranium) ? 0.90f : 1.00f;
                float theta = yawRad * (thetaGain * depthScale + zEff * 0.52f) * vertTurnWeight * belowFade;
                float phiRot = phi + theta;
                float effLim = isHair ? 1.16f : lim;
                float effMax = isHair ? 1.32f : phiMax;
                float phiEff;
                if (phiRot > effLim) {
                    phiEff = effLim + (effMax - effLim) * (float) Math.tanh((phiRot - effLim) / (effMax - effLim));
                } else if (phiRot < -effLim) {
                    phiEff = -effLim - (effMax - effLim) * (float) Math.tanh((-phiRot - effLim) / (effMax - effLim));
                } else {
                    phiEff = phiRot;
                }
                // Compress far-side outer hair overhang gently while preserving full near-side volume (1.0 at rest!)
                float excessScale = (uExcess * yawSign > 0.0f)
                        ? Math.max(0.45f, (float) Math.cos(Math.min(1.10f, Math.abs(theta) * 0.95f)))
                        : 1.0f;
                float nxCyl = rCyl * ((float) Math.sin(phiEff) + uExcess * excessScale);

                // 2) Solid-Cranium Near-Side Volume Continuity + In-Place Cervical Neck-Pivot Centering:
                //    - Face skin gets lush near-cheek breadth (nearGain=0.165)
                //    - Eyes/brows/mouth (isFeatures) get minimal near expansion (0.015) so the near eye stays ~1.02x natural width!
                //    - Side-hair & cranium share matched outer-crown volume (zero detached crescent, zero star-clip stretch!)
                float nearSide = (yawRad >= 0.0f) ? Math.max(0.0f, -nx) : Math.max(0.0f, nx);
                float farSide = (yawRad >= 0.0f) ? Math.max(0.0f, nx) : Math.max(0.0f, -nx);
                float faceNear = Math.min(1.0f, nearSide / 0.58f);
                float faceFar = Math.min(1.0f, farSide / 0.58f);
                float lostNear = Math.max(0.0f, 1.0f - (float) Math.cos(Math.abs(theta)));
                float nearLostWeight = isFeatures ? 0.16f : (isFace ? 0.68f : 0.42f);
                float nearGain = isFeatures ? 0.015f : (isCranium ? 0.08f : (isFace ? 0.165f : 0.105f));
                float nearExpand = -yawSign * (lostNear * nearLostWeight * nearSide * nearSide
                        + absSinY * nearGain * nearSide * belowFade);
                float neckCenterShift = -sinY * (0.28f * depthScale) * belowFade;
                float projX = (nxCyl + nearExpand + neckCenterShift) * rx;

                // 3) Sculpted 3/4 Anime Face Contour (far S-curve, far-offset V-chin, ~30 deg diagonal near jawline!)
                float sculptX = 0.0f;
                float sculptY = 0.0f;
                if (isFace && absSinY > 1.0e-4f) {
                    float eyeSocketBell = (float) Math.exp(-Math.pow((ny - 0.06f) / 0.18f, 2.0));
                    float cheekBell = (float) Math.exp(-Math.pow((ny + 0.30f) / 0.22f, 2.0));
                    float farJawBell = (float) Math.exp(-Math.pow((ny + 0.62f) / 0.22f, 2.0));
                    float nearJawBand = (float) Math.exp(-Math.pow((ny + 0.62f) / 0.25f, 2.0))
                            * Math.max(0.0f, Math.min(1.0f, (-ny - 0.14f) / 0.28f));
                    float chinCenter = (float) Math.exp(-Math.pow((ny + 0.78f) / 0.18f, 2.0))
                            * (float) Math.exp(-Math.pow(nx / 0.26f, 2.0));
                    // Far side: crisp anime 3/4 S-curve (eye-socket tuck -> soft cute cheekbone puff -> sleek taper to chin)
                    sculptX -= yawSign * absSinY * rx * 0.052f * faceFar * faceFar * eyeSocketBell;
                    sculptX += yawSign * absSinY * rx * 0.058f * faceFar * faceFar * cheekBell;
                    sculptX -= yawSign * absSinY * rx * 0.048f * faceFar * faceFar * farJawBell;
                    // Far-shifted V-chin apex + sweeping ~30 deg upward diagonal near jawline across the neck!
                    sculptX += sinY * rx * 0.052f * chinCenter;
                    sculptY -= absSinY * headRy * 0.025f * chinCenter;
                    sculptY += absSinY * headRy * 0.135f * faceNear * (0.35f + 0.65f * faceNear) * nearJawBand;
                } else if (isHair && Math.abs(sideBias) > 0.05f && absSinY > 1.0e-4f) {
                    // Cohesive rigid side-hair framing shift (smooth across cheek/jaw height, 0 at top crown!):
                    // - Near lock opens gracefully back around the rosy near cheek (keeps seamless cheek-to-hair flow!)
                    // - Far lock hugs cleanly OUTSIDE the far cheek/temple instead of cutting across the far eye!
                    float cheekOpenBand = (float) Math.exp(-Math.pow((ny + 0.28f) / 0.46f, 2.0)) * (1.0f - crownZone);
                    float farClearBand = (1.0f - crownZone * 0.75f) * belowFade;
                    if (sideBias * yawRad < 0.0f) {
                        sculptX -= yawSign * absSinY * rx * 0.068f * cheekOpenBand;
                    } else {
                        sculptX += yawSign * absSinY * rx * 0.085f * farClearBand;
                    }
                } else if (isFeatures && pitchRad < 0.0f) {
                    // Subtle downward outer-corner brow arch when looking down / leaning forward
                    float browBand = Math.max(0.0f, 1.0f - Math.abs(ny - 0.18f) / 0.18f);
                    sculptY += sinP * headRy * 0.042f * Math.min(1.0f, Math.abs(nx) / 0.44f) * browBand;
                }
                // Pitch down narrows chin slightly; pitch up keeps sleek jaw (never widens into pancake!)
                if (isFace && Math.abs(sinP) > 1.0e-4f) {
                    float lowerJaw = Math.max(0.0f, Math.min(1.0f, (-ny - 0.22f) / 0.68f));
                    sculptX += (sinP < 0.0f ? 0.06f : -0.04f) * sinP * px * lowerJaw;
                }

                // 4) True 3D Pitch Up/Down:
                //    - Crown depth tapers toward 0 at the top apex (eliminates 12:00 M-shaped pinch dent on lean_forward!)
                //    - Pitch up compresses/foreshortens the receding upper crown while preserving facial feature height!
                //    - Pitch down rolls a smooth lush convex dome across 10:30-1:30!
                float cosPhiEff = (float) Math.cos(phiEff);
                float crownZFade = 1.0f - (float) Math.pow(crownZone, 1.45) * 0.86f;
                float domeZ = (cosPhiEff * (0.82f * depthScale) * crownZFade
                        + zEff * 0.85f * (1.0f - crownZone * 0.55f)) * belowFade;
                float rzPitch = headRy * 0.56f;
                float yRot = py * cosP + (domeZ * rzPitch) * sinP;
                float faceHeightPreserve = (pitchRad > 0.0f)
                        ? (1.0f + lostCosP * 0.72f * (1.0f - crownZone))
                        : 1.0f;
                float crownUpForeshorten = (pitchRad > 0.0f)
                        ? -sinP * headRy * 0.16f * crownZone * crownZone
                        : 0.0f;
                float crownRollY = (pitchRad < 0.0f && zOffset >= -0.25f)
                        ? (-sinP) * headRy * 0.22f * crownZone * (0.35f + 0.65f * Math.max(0.0f, cosPhiEff))
                        : 0.0f;
                // Subtle organic perspective eye-line curve on combined diagonal yaw + pitch
                float diagArcY = -absSinY * sinP * headRy * 0.04f * farSide * faceBand;
                float projY = yRot * faceHeightPreserve + crownUpForeshorten + crownRollY + sculptY + diagArcY;

                int idx = (r * cols + c) * 2;
                delta[idx] = (projX + sculptX - px) * belowFade;
                delta[idx + 1] = (projY - py) * belowFade;
            }
        }
        // Strict monotonic positive-Jacobian guarantee on hair & cranium warp rows (MATHEMATICALLY prevents far-temple
        // triangle foldover AND harsh horizontal over-compression on ALL yaw & diagonal poses!)
        if ((isHair || isCranium) && cols >= 3) {
            float restStep = wd.restWidth / (float) (cols - 1);
            float minStep = restStep * 0.42f;
            int mid = cols / 2;
            for (int r = 0; r < rows; r++) {
                float[] xs = new float[cols];
                for (int c = 0; c < cols; c++) {
                    float u0 = c / (float) (cols - 1);
                    float px = (u0 - 0.5f) * 2.0f * rx;
                    xs[c] = px + delta[(r * cols + c) * 2];
                }
                for (int c = mid + 1; c < cols; c++) {
                    if (xs[c] < xs[c - 1] + minStep) xs[c] = xs[c - 1] + minStep;
                }
                for (int c = mid - 1; c >= 0; c--) {
                    if (xs[c] > xs[c + 1] - minStep) xs[c] = xs[c + 1] - minStep;
                }
                for (int c = 0; c < cols; c++) {
                    float u0 = c / (float) (cols - 1);
                    float px = (u0 - 0.5f) * 2.0f * rx;
                    delta[(r * cols + c) * 2] = xs[c] - px;
                }
            }
        }
        return delta;
    }

    /**
     * Commercial High-ROM 35:65 3D Skull Engine ({@code live25d_occiput_3565}, {@code live25d_face_3565},
     * {@code live25d_features_3565}, {@code live25d_hair_3565}).
     * <p>
     * Models true commercial Live2D 3/4 head-turn anatomy:
     * <ul>
     *   <li>35:65 crown hair-part shift with lush rounded parietal/occipital back-of-head volume blooming behind the near ear</li>
     *   <li>Sculpted V-chin swinging cleanly PAST the far edge of the neck, with a long ~32 deg straight-diagonal near jawline</li>
     *   <li>Cute anime far-cheek S-curve right beside the foreshortened far eye and broad expansive rosy near cheek</li>
     *   <li>Designed to compose cleanly as parent above tight child eye/mouth perspective deformers!</li>
     * </ul>
     */
    private static float[] buildCommercial3565Live25dDelta(
            WarpDeformer wd,
            String warpMode,
            float yawRad,
            float pitchRad,
            float depthScale,
            float zOffset,
            float pivotYFrac,
            float sideBias,
            float rootZScale) {
        int cols = wd.cols;
        int rows = wd.rows;
        float rx = Math.max(1.0f, wd.restWidth * 0.5f);
        float pYFrac = Math.max(0.15f, Math.min(0.85f, pivotYFrac));
        float headRy = Math.max(1.0f, wd.restHeight * Math.min(pYFrac, 1.0f - pYFrac));
        float sinY = (float) Math.sin(yawRad);
        float absSinY = Math.abs(sinY);
        float yawSign = Math.signum(yawRad);
        float cosP = (float) Math.cos(pitchRad);
        float sinP = (float) Math.sin(pitchRad);
        float lostCosP = Math.max(0.0f, 1.0f - cosP);
        float phiMax = 1.54f;
        float lim = 1.40f;
        boolean isOcciput = "live25d_occiput_3565".equals(warpMode);
        boolean isFace = "live25d_face_3565".equals(warpMode);
        boolean isHair = "live25d_hair_3565".equals(warpMode);
        boolean isFeatures = "live25d_features_3565".equals(warpMode);
        // Cohesive UNIFIED 3D Ellipsoidal Skull with TRUE Forehead-to-Chin Vertical Facial Relief (Ref 1 & Ref 2):
        //   - Features wrap around a tighter facial cylinder (rCyl = 0.70) so the far eye hugs the indented orbital socket
        //     and the proud nose creates genuine ~1.75:1 near-vs-far eye parallax!
        //   - Forehead curves convexly, eye sockets indent, cheekbones/nose protrude proudest, and chin RECEDES cleanly
        //     (destroying the flat slanted pentagon/wedge card look completely!)
        // Wider outer hair cylinder (rCyl = 0.90) eliminates far-temple mesh compression stippling/zipper folds!
        float rCyl = isHair ? 0.90f : (isOcciput ? 0.84f : (isFeatures ? 0.78f : 0.76f));
        float softLimit = 0.94f;
        float[] delta = new float[cols * rows * 2];

        for (int r = 0; r < rows; r++) {
            float v0 = rows > 1 ? (r / (float) (rows - 1)) : 0.5f;
            float py = (v0 - pYFrac) * wd.restHeight;
            float ny = py / headRy; // 0 = eye line, +1 = crown apex, -0.55..-0.80 = V-chin tip, < -0.85 = draping lower hair
            float belowFade = (ny < -0.82f)
                    ? Math.max(0.28f, 1.0f - (float) Math.pow((-0.82f - ny) / 1.10f, 1.25) * 0.68f)
                    : 1.0f;
            float crownZone = Math.max(0.0f, Math.min(1.0f, (ny - 0.22f) / 0.78f));
            // True 3D vertical facial relief profile Z(ny) aligned to REAL cranial warp landmarks:
            //   ny=+0.81 crown, +0.45 forehead, +0.03 eye socket, -0.09 high cheek/nose, -0.24 mouth, -0.41 chin!
            //   - midFaceMound: cheekbone & nasal bridge protrude proudest forward (+Z peak right below eye!)
            //   - lowerJawRecede: starts right below high cheek (-0.10) -> full 1.0 at chin (-0.45) so chin RECEDES cleanly
            //     back toward the front edge of the neck (KILLS the flat slanted '/' wedge & anchors diag_up_right!)
            float midFaceMound = (float) Math.exp(-Math.pow((ny + 0.08f) / 0.15f, 2.0));
            float lowerJawRecede = Math.max(0.0f, Math.min(1.0f, (-ny - 0.10f) / 0.36f));
            // Balanced spherical upper-parietal dome flowing smoothly into side-hair (ZERO rear balloon or step notch!)
            float upperBackDome = Math.max(0.0f, Math.min(1.0f, (ny + 0.06f) / 0.56f));
            upperBackDome = upperBackDome * upperBackDome * (3.0f - 2.0f * upperBackDome);
            float lowerNeckTaper = (ny < 0.08f)
                    ? Math.max(0.16f, 1.0f - Math.min(1.0f, (0.08f - ny) / 0.74f) * 0.84f)
                    : 1.0f;
            for (int c = 0; c < cols; c++) {
                float u0 = cols > 1 ? (c / (float) (cols - 1)) : 0.5f;
                float nx = (u0 - 0.5f) * 2.0f;
                float px = nx * rx;

                float nearSide = (yawRad >= 0.0f) ? Math.max(0.0f, -nx) : Math.max(0.0f, nx);
                float farSide = (yawRad >= 0.0f) ? Math.max(0.0f, nx) : Math.max(0.0f, -nx);
                float faceNear = Math.min(1.0f, nearSide / 0.52f);
                float faceFar = Math.min(1.0f, farSide / 0.52f);

                float zEff = zOffset;
                if (isHair && zOffset > 0.0f && Math.abs(sideBias) < 0.05f) {
                    float rootFrac = Math.max(0.0f, Math.min(1.0f, (ny - 0.55f) / 0.45f));
                    zEff = zOffset * (1.0f - rootFrac * (1.0f - Math.max(0.35f, Math.min(1.0f, rootZScale))));
                }
                float uRaw = nx / rCyl;
                float absURaw = Math.abs(uRaw);
                float uCyl;
                if (absURaw <= softLimit) {
                    uCyl = uRaw;
                } else {
                    float sgn = Math.signum(uRaw);
                    float span = 0.995f - softLimit;
                    uCyl = sgn * (softLimit + span * (float) Math.tanh((absURaw - softLimit) / span));
                }
                float uExcess = uRaw - uCyl;
                float phi = (float) Math.asin(uCyl);
                // True 3D Spherical Latitude Pole Taper (North Pole / 정수리):
                //   On a true 3D sphere, x = R*cos(lat)*sin(lon): bangs/eyes at the equator turn full 100%,
                //   while the top crown apex (정수리, ny=+0.35..+0.88) tapers smoothly toward the vertical axis
                //   so 정수리 NEVER slides forward over the forehead and the back-of-head stays plump & spherical!
                float poleLat = Math.max(0.0f, Math.min(1.0f, (ny - 0.30f) / 0.56f));
                poleLat = poleLat * poleLat * (3.0f - 2.0f * poleLat);
                float thetaGain;
                if (isOcciput) {
                    thetaGain = (0.80f - 0.18f * poleLat);
                } else if (isHair) {
                    if (Math.abs(sideBias) > 0.05f) {
                        thetaGain = (sideBias * yawRad < 0.0f) ? 0.78f : 0.83f;
                    } else {
                        // Smooth C1 egg-oval latitude gradient (0.86 forehead -> 0.67 crown apex: centered crown, ZERO 2:00/10:00 temple pinch!)
                        thetaGain = 0.86f * (1.0f - 0.22f * poleLat);
                    }
                } else if (isFace) {
                    // Mid-face/high cheekbone leads proudest (+0.07), while lower jaw & chin stay aligned on the Ref-1 3/4 midline
                    // with natural subtle anatomical 3D recession (-0.11) — neither lagging behind nor jutting too sharp!
                    thetaGain = 0.96f * (1.0f + 0.07f * midFaceMound - 0.11f * lowerJawRecede * lowerJawRecede);
                } else {
                    // Eyes, nose & mouth track cleanly together along one cohesive 3D facial midline!
                    thetaGain = 1.02f * (1.0f + 0.05f * midFaceMound - 0.05f * lowerJawRecede * lowerJawRecede);
                }
                float topApexZone = Math.max(0.0f, Math.min(1.0f, (ny - 0.52f) / 0.44f));
                float farCrownDamp = (isHair && Math.abs(sideBias) < 0.05f)
                        ? (1.0f - 0.14f * farSide * topApexZone)
                        : 1.0f;
                float theta = yawRad * (thetaGain * depthScale + zEff * 0.42f) * farCrownDamp * belowFade;
                float phiRot = phi + theta;
                float effLim = isHair ? 1.16f : lim;
                float effMax = isHair ? 1.32f : phiMax;
                float phiEff;
                if (phiRot > effLim) {
                    phiEff = effLim + (effMax - effLim) * (float) Math.tanh((phiRot - effLim) / (effMax - effLim));
                } else if (phiRot < -effLim) {
                    phiEff = -effLim - (effMax - effLim) * (float) Math.tanh((-phiRot - effLim) / (effMax - effLim));
                } else {
                    phiEff = phiRot;
                }
                float excessScale = (uExcess * yawSign > 0.0f)
                        ? Math.max(0.48f, (float) Math.cos(Math.min(1.05f, Math.abs(theta) * 0.92f)))
                        : 1.0f;
                float nxCyl = rCyl * ((float) Math.sin(phiEff) + uExcess * excessScale);

                // Sleek Tilted Egg-Oval Cranium & Neck-Aligned Near Jaw (User 3-Angle Blueprint):
                //   - Crown stays a sleek vertical egg-oval (<= 0.96x rest width, NEVER ballooning into a wide horizontal globe!)
                //   - Face cheek width (RED_UP) narrows naturally (1.00 -> 0.90 -> 0.82x) with near cheek stopping cleanly
                //     at +0.36..0.45 NW past the right green neck edge (zero bloated empty near cheek!)
                //   - Occiput & near side-hair share exact C1 eye-level tangent so outer hair contour flows unbroken!
                float lostNear = Math.max(0.0f, 1.0f - (float) Math.cos(Math.abs(theta)));
                float nearExpand;
                if (isOcciput) {
                    // Unified C1-smooth sleek tilted egg-oval matching hair_front & hair_side (zero 2:00/10:00 step bump!)
                    nearExpand = -yawSign * (lostNear * 0.30f * nearSide
                            + absSinY * 0.075f * (float) Math.pow(nearSide, 0.74) * belowFade);
                } else if (isHair) {
                    if (Math.abs(sideBias) > 0.05f) {
                        // Exact C1 tangent match with hair_front across temple & cheek (zero mushroom-cap overhang notch!)
                        float templeSmooth = (ny < -0.18f)
                                ? Math.max(0.35f, 1.0f - Math.min(1.0f, (-0.18f - ny) / 0.65f) * 0.65f)
                                : 1.0f;
                        nearExpand = -yawSign * (lostNear * 0.30f * nearSide * templeSmooth
                                + absSinY * 0.080f * (float) Math.pow(nearSide, 0.74) * templeSmooth * belowFade);
                    } else {
                        // Uniform sleek tilted egg-oval cranium (~0.94x rest width, single unbroken smooth outer contour!)
                        nearExpand = -yawSign * (lostNear * 0.30f * nearSide
                                + absSinY * 0.080f * (float) Math.pow(nearSide, 0.74) * belowFade);
                    }
                } else if (isFace) {
                    // Natural 3/4 cheek foreshortening (1.00 -> 0.90 -> 0.82x) with near jaw meeting the right green neck line cleanly!
                    float jawCompact = 1.0f - 0.28f * lowerJawRecede;
                    nearExpand = -yawSign * (lostNear * 0.32f * nearSide * jawCompact
                            + absSinY * 0.055f * nearSide * jawCompact * belowFade);
                } else {
                    // ZERO horizontal taffy stretching on near eye/features — rigid positioning is handled cleanly in live25d_eye_child!
                    nearExpand = -yawSign * (lostNear * 0.06f * nearSide * nearSide);
                }
                // True cervical neck-axis head pivot (0.31*sinY across ALL cranial layers keeps head centered directly
                // over the neck and chin right near the neck's front edge like Ref 1 & Ref 2 — ZERO forward-jutting head!)
                float neckShiftGain = isOcciput ? 0.31f : 0.31f;
                float neckCenterShift = -sinY * neckShiftGain * depthScale * belowFade;
                // Pitch-up narrows the ENTIRE upper head/temples cleanly (ZERO mushroom/jellyfish sideways puff on look_up!)
                float upperHeadZone = Math.max(0.0f, Math.min(1.0f, (ny + 0.28f) / 1.10f));
                float pitchCrownWidth = (pitchRad > 0.0f)
                        ? (1.0f - sinP * 0.19f * upperHeadZone)
                        : (1.0f + (-sinP) * 0.04f * crownZone);
                float projX = (nxCyl + nearExpand + neckCenterShift) * rx * pitchCrownWidth;

                // True Sculpted 3/4 Anime Face Contour with Forehead-to-Chin Undulation (Ref 1 & Ref 2):
                //   1) Concave orbital hollow right beside the far eye (eyeSocketBell)
                //   2) Lush round CONVEX far cheek puff directly beneath the far eye (cheekBell)
                //   3) Deep smooth convex taper along far lower jaw -> PETITE, RECEDED chin (ZERO forward-jutting flat wedge!)
                //   4) Softly curved mandibular/gonial near jawline (NOT a straight ruler-flat diagonal pentagon!)
                float sculptX = 0.0f;
                float sculptY = 0.0f;
                if (isFace && absSinY > 1.0e-4f) {
                    // Landmark-exact Ref 1/2 3D facial relief (soft convex far cheek + gentle low curved near jawline 20-24 deg!):
                    float eyeSocketBell = (float) Math.exp(-Math.pow((ny - 0.04f) / 0.085f, 2.0));
                    float cheekBell = (float) Math.exp(-Math.pow((ny + 0.14f) / 0.130f, 2.0));
                    float farJawBell = (float) Math.exp(-Math.pow((ny + 0.30f) / 0.125f, 2.0));
                    float nearJawBand = (float) Math.exp(-Math.pow((ny + 0.30f) / 0.18f, 2.0))
                            * Math.max(0.0f, Math.min(1.0f, (-ny - 0.08f) / 0.18f));
                    float nearGonialBell = (float) Math.exp(-Math.pow((ny + 0.26f) / 0.20f, 2.0));
                    float chinCenter = (float) Math.exp(-Math.pow((ny + 0.41f) / 0.14f, 2.0))
                            * (float) Math.exp(-Math.pow(nx / 0.34f, 2.0));
                    // 1) Law 2 & Law 4 (User 4-Law Formula): Full upper cheek (0.97-0.99x) + clean asymmetric V-jaw (far 50 deg, near 18 deg via Law 1 roll!)
                    float pitchCheekCalm = (sinP > 0.0f) ? Math.max(0.32f, 1.0f - sinP * 1.45f) : 1.0f;
                    sculptX -= yawSign * absSinY * rx * 0.055f * faceFar * (0.35f + 0.65f * faceFar) * eyeSocketBell;
                    sculptX += yawSign * absSinY * rx * 0.075f * pitchCheekCalm * faceFar * (0.40f + 0.60f * faceFar) * cheekBell;
                    sculptX -= yawSign * absSinY * rx * 0.088f * faceFar * (0.40f + 0.60f * faceFar) * farJawBell;
                    // 2) Clean V-chin apex at ~35-37% along lower jaw bar (receded behind nose 22% & mouth 29%)
                    sculptX += sinY * rx * 0.008f * chinCenter;
                    sculptY -= absSinY * headRy * 0.004f * chinCenter;
                    // 3) Near jawline slope (~18 deg) arises cleanly from Law 1 cohesive facial-plane roll + gentle organic curve (zero artificial droop!)
                    float pitchNearCalm = (sinP > 0.0f) ? Math.max(0.45f, 1.0f - sinP * 1.15f) : 1.0f;
                    sculptY += absSinY * headRy * 0.010f * pitchNearCalm * faceNear * (0.28f + 0.72f * faceNear) * nearJawBand;
                    sculptY -= absSinY * headRy * 0.010f * faceNear * (0.35f + 0.65f * faceNear) * nearGonialBell;
                } else if (isOcciput && absSinY > 1.0e-4f) {
                    float rearDomeArc = (float) Math.sin(Math.min(1.0f, nearSide * 1.08f) * Math.PI * 0.85f);
                    sculptX -= yawSign * absSinY * rx * 0.055f * farSide * topApexZone;
                    sculptY += absSinY * headRy * (0.036f * rearDomeArc - 0.055f * farSide * (0.35f + 0.65f * farSide)) * crownZone;
                } else if (isHair && absSinY > 1.0e-4f) {
                    if (Math.abs(sideBias) > 0.05f) {
                        float cheekOpenBand = (float) Math.exp(-Math.pow((ny + 0.08f) / 0.56f, 2.0)) * (1.0f - crownZone * 0.65f);
                        float farTuckBand = (1.0f - crownZone * 0.45f) * belowFade;
                        if (sideBias * yawRad < 0.0f) {
                            sculptX -= yawSign * absSinY * rx * 0.018f * cheekOpenBand;
                        } else {
                            sculptX -= yawSign * absSinY * rx * 0.042f * farTuckBand;
                        }
                    } else {
                        // Sleek vertical tilted egg-oval cranium (centered crown apex, smooth rear arc, zero side bloat!)
                        float farForeheadArch = (float) Math.exp(-Math.pow((ny - 0.30f) / 0.22f, 2.0));
                        float farOrbitalTuck = (float) Math.exp(-Math.pow((ny - 0.03f) / 0.12f, 2.0));
                        sculptX += yawSign * absSinY * rx * 0.018f * farSide * farForeheadArch;
                        sculptX -= yawSign * absSinY * rx * 0.040f * farSide * farOrbitalTuck;
                        sculptX -= yawSign * absSinY * rx * 0.052f * farSide * topApexZone;
                        float rearDomeArc = (float) Math.sin(Math.min(1.0f, (nearSide + 0.12f) * 1.02f) * Math.PI * 0.85f);
                        sculptY += absSinY * headRy * (0.042f * rearDomeArc
                                - 0.055f * farSide * (0.30f + 0.70f * farSide)) * crownZone;
                    }
                } else if (isFeatures && zOffset >= 0.50f && absSinY > 1.0e-4f) {
                    // Keep protruding 3/4 nose dot cleanly seated along the tilted red upper cheek bar (clear of far lower lash!)
                    sculptY -= absSinY * headRy * 0.018f;
                }
                // Authentic 3D cylindrical pitch curvature on bangs/brows/eyes/mouth:
                if ((isFeatures || (isHair && Math.abs(sideBias) < 0.05f)) && Math.abs(sinP) > 1.0e-4f) {
                    float centerCylCurve = Math.max(0.0f, 1.0f - nx * nx * 1.55f);
                    sculptY += sinP * headRy * 0.072f * centerCylCurve * (1.0f - crownZone * 0.65f);
                }
                if (isFace && Math.abs(sinP) > 1.0e-4f) {
                    float lowerJaw = Math.max(0.0f, Math.min(1.0f, (-ny - 0.10f) / 0.40f));
                    if (sinP > 0.0f) {
                        // Look UP: clean 3D upward chin-lift & sleek diagonal jaw taper (ZERO cheek ballooning or stretched neck on diag_up_right!)
                        float yawEase = 1.0f - absSinY * 0.50f;
                        sculptX -= sinP * px * 0.038f * lowerJaw * absSinY;
                        sculptY += sinP * headRy * 0.118f * lowerJaw * yawEase;
                    } else {
                        // Lean FORWARD / Look DOWN: V-chin narrows & drops gently downward (NEVER squashed wide U-chin!)
                        sculptX += 0.095f * sinP * px * lowerJaw;
                        sculptY -= (-sinP) * headRy * 0.055f * lowerJaw;
                    }
                }

                // True 3D Pitch Up/Down with genuinely rounded crown dome:
                //   - Pitch UP (look_up): unmistakable 3D upward chin-lift & crown recession!
                //   - Pitch DOWN (lean_forward): sleek balanced dome roll without swollen helmet crown!
                float cosPhiEff = (float) Math.cos(phiEff);
                float crownZFade = (pitchRad > 0.0f)
                        ? (1.0f - (float) Math.pow(crownZone, 1.80) * 0.42f)
                        : (1.0f - (float) Math.pow(crownZone, 1.45) * 0.82f);
                float domeZ = (cosPhiEff * (0.82f * depthScale) * crownZFade
                        + zEff * 0.85f * (1.0f - crownZone * 0.55f)) * belowFade;
                float rzPitch = headRy * 0.62f;
                float yRot = py * cosP + (domeZ * rzPitch) * sinP;
                float faceHeightPreserve = (pitchRad > 0.0f)
                        ? (1.0f + lostCosP * 0.38f * (1.0f - crownZone * 0.35f))
                        : 1.0f;
                float crownUpDomeArc = (pitchRad > 0.0f)
                        ? sinP * headRy * 0.090f * (float) Math.cos(Math.min(1.42f, Math.abs(nx) * 1.45f)) * crownZone
                        : 0.0f;
                float crownRollY = (pitchRad < 0.0f && zOffset >= -0.25f)
                        ? (-sinP) * headRy * 0.065f * crownZone * (0.65f + 0.35f * Math.max(0.0f, cosPhiEff))
                        : 0.0f;
                float diagArcY = -absSinY * sinP * headRy * 0.04f * farSide;
                float projY = yRot * faceHeightPreserve + crownUpDomeArc + crownRollY + sculptY + diagArcY;

                float finalX = projX + sculptX;
                float finalY = projY;
                // Law 1 (User 4-Law Geometric Formula): Cohesive facial-plane yaw-coupled roll tilt
                // (0 deg front -> ~5.8 deg mid-turn -> ~9.3 deg full 3/4, Y-up clockwise on left turn, pivoted near neck/chin!)
                // Keeps blue eye lines, red cheek/jaw bars, and asymmetric yellow V-jaw (50 deg far / 18 deg near) 100% parallel!
                float rollRad = yawRad * 0.350f * depthScale * belowFade;
                float pivotRollY = -0.34f * headRy;
                float cosR = (float) Math.cos(rollRad);
                float sinR = (float) Math.sin(rollRad);
                float dyP = finalY - pivotRollY;
                float rotX = finalX * cosR - dyP * sinR;
                float rotY = pivotRollY + finalX * sinR + dyP * cosR;

                int idx = (r * cols + c) * 2;
                delta[idx] = (rotX - px) * belowFade;
                delta[idx + 1] = (rotY - py) * belowFade;
            }
        }
        // Strict monotonic positive-Jacobian guarantee on hair & occiput warp rows (MATHEMATICALLY prevents far-temple
        // triangle foldover AND harsh horizontal over-compression on ALL yaw & diagonal poses!)
        if ((isHair || isOcciput) && cols >= 3) {
            float restStep = wd.restWidth / (float) (cols - 1);
            float minStep = restStep * 0.42f;
            int mid = cols / 2;
            for (int r = 0; r < rows; r++) {
                float[] xs = new float[cols];
                for (int c = 0; c < cols; c++) {
                    float u0 = c / (float) (cols - 1);
                    float px = (u0 - 0.5f) * 2.0f * rx;
                    xs[c] = px + delta[(r * cols + c) * 2];
                }
                for (int c = mid + 1; c < cols; c++) {
                    if (xs[c] < xs[c - 1] + minStep) xs[c] = xs[c - 1] + minStep;
                }
                for (int c = mid - 1; c >= 0; c--) {
                    if (xs[c] > xs[c + 1] - minStep) xs[c] = xs[c + 1] - minStep;
                }
                for (int c = 0; c < cols; c++) {
                    float u0 = c / (float) (cols - 1);
                    float px = (u0 - 0.5f) * 2.0f * rx;
                    delta[(r * cols + c) * 2] = xs[c] - px;
                }
            }
        }
        return delta;
    }

    /**
     * Builds direct per-vertex ArtMesh rest-space sculpting deltas ({@code TargetKind.MESH_VERTICES}) for surgical
     * 3/4 jawline/chin contour morphing ({@code face_jaw_3565}) or asymmetric 3/4 mouth foreshortening ({@code mouth_34_asym}).
     */
    private static float[] buildArtMeshKeyformDelta(SlotModel slot, MeshAttachmentModel mesh, String meshMode, float dir) {
        int vertCount = mesh.vertices.size / 2;
        float[] vd = new float[vertCount * 2];
        if (vertCount == 0 || Math.abs(dir) < 1.0e-5f) {
            return vd;
        }
        float[] world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).meshVertices(slot, mesh);
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        float[] wx = new float[vertCount];
        float[] wy = new float[vertCount];
        for (int i = 0; i < vertCount; i++) {
            wx[i] = world[i * 2];
            wy[i] = world[i * 2 + 1];
            if (wx[i] < minX) minX = wx[i];
            if (wx[i] > maxX) maxX = wx[i];
            if (wy[i] < minY) minY = wy[i];
            if (wy[i] > maxY) maxY = wy[i];
        }
        float cx = (minX + maxX) * 0.5f;
        float cy = (minY + maxY) * 0.5f;
        float halfW = Math.max(1.0f, (maxX - minX) * 0.5f);
        float halfH = Math.max(1.0f, (maxY - minY) * 0.5f);
        float sgn = Math.signum(dir);
        float mag = Math.abs(dir);
        for (int i = 0; i < vertCount; i++) {
            float nx = (wx[i] - cx) / halfW; // -1..+1
            float ny = (wy[i] - cy) / halfH; // -1 (chin/bottom) .. +1 (forehead/top)
            float dx = 0.0f;
            float dy = 0.0f;
            if ("mouth_34_asym".equals(meshMode)) {
                boolean isFar = (nx * sgn > 0.0f);
                dx = isFar ? (-nx * halfW * 0.42f * mag) : (-nx * halfW * 0.04f * mag);
                dy = isFar ? (-Math.abs(nx) * halfH * 0.10f * mag) : 0.0f;
            } else {
                // face_jaw_3565 aligned to REAL face_skin bbox landmarks:
                //   ny_mesh: -0.23 eye socket, -0.43 HIGH far cheek right under eye, -0.78 far lower jaw, -1.00 chin!
                float nearSide = (sgn >= 0.0f) ? Math.max(0.0f, -nx) : Math.max(0.0f, nx);
                float farSide = (sgn >= 0.0f) ? Math.max(0.0f, nx) : Math.max(0.0f, -nx);
                float lowerWeight = Math.max(0.0f, Math.min(1.0f, (-ny - 0.35f) / 0.65f));
                float chinFocus = (float) Math.exp(-Math.pow((ny + 1.00f) / 0.24f, 2.0))
                        * (float) Math.exp(-Math.pow(nx / 0.38f, 2.0));
                float farOrbitalIndent = (float) Math.exp(-Math.pow((ny + 0.22f) / 0.14f, 2.0)) * farSide * farSide;
                float farCheekPuff = (float) Math.exp(-Math.pow((ny + 0.50f) / 0.18f, 2.0)) * farSide * farSide;
                float farJawTuck = (float) Math.exp(-Math.pow((ny + 0.82f) / 0.16f, 2.0)) * farSide * farSide;
                float nearGonialSoft = (float) Math.exp(-Math.pow((ny + 0.66f) / 0.26f, 2.0)) * nearSide * (0.40f + 0.60f * nearSide);
                // Law 4 (User 4-Law Geometric Formula): Asymmetric V-jaw compression (far 0.63x -> ~50 deg, near 1.15x -> ~18 deg with Law 1 roll!)
                dx = (+sgn * halfW * 0.024f * chinFocus
                        - sgn * halfW * 0.032f * nearSide * lowerWeight
                        - sgn * halfW * 0.075f * farOrbitalIndent
                        + sgn * halfW * 0.065f * farCheekPuff
                        - sgn * halfW * 0.095f * farJawTuck) * mag;
                dy = (-halfH * 0.004f * chinFocus + halfH * 0.010f * nearSide * lowerWeight - halfH * 0.008f * nearGonialSoft) * mag;
            }
            vd[i * 2] = dx;
            vd[i * 2 + 1] = dy;
        }
        return vd;
    }

    /** Builds procedural 2.5D perspective & parallax WarpDeformer control-point deltas for VTuber head/body XYZ tracking. */
    private static float[] build25dWarpDelta(WarpDeformer wd, String mode, float dir) {
        int cols = wd.cols;
        int rows = wd.rows;
        float w = wd.restWidth;
        float h = wd.restHeight;
        float[] delta = new float[cols * rows * 2];
        for (int r = 0; r < rows; r++) {
            float v = rows > 1 ? (r / (float) (rows - 1)) : 0.5f; // 0 = bottom, 1 = top (Y-up)
            float vc = v - 0.5f;
            for (int c = 0; c < cols; c++) {
                float u = cols > 1 ? (c / (float) (cols - 1)) : 0.5f; // 0 = left, 1 = right
                float uc = u - 0.5f;
                float centerBellU = (float) Math.sin(u * Math.PI); // 0 at edges, 1 at center
                float centerBellV = (float) Math.sin(v * Math.PI);
                float dx = 0.0f;
                float dy = 0.0f;
                switch (mode) {
                    case "yaw_25d" -> {
                        // 2.5D head yaw (left/right turn): cylindrical feature parallax + asymmetric far-cheek foreshortening
                        // Keep outer lower chin anchored while upper/center facial plane turns smoothly in 3D!
                        float faceHeightWeight = 0.35f + 0.65f * (float) Math.sin(Math.min(1.0f, Math.max(0.0f, v)) * Math.PI * 0.85f);
                        float parallax = dir * (0.11f * w) * centerBellU * faceHeightWeight;
                        // Far side compresses inward toward center, near side widens slightly
                        float sideDir = (dir >= 0.0f) ? (u - 0.5f) : (0.5f - u);
                        float foreshortenX = -dir * (0.055f * w) * Math.max(0.0f, sideDir * 2.0f) * faceHeightWeight;
                        // Subtle perspective vertical taper on the receding side
                        float taperY = -Math.abs(dir) * (0.045f * h) * vc * Math.max(0.0f, sideDir * 2.0f);
                        dx = parallax + foreshortenX;
                        dy = taperY;
                    }
                    case "pitch_25d" -> {
                        // 2.5D head pitch (up/down nod & forward/back tilt): vertical feature shift + forehead/chin perspective
                        float parallaxY = dir * (0.095f * h) * centerBellV * (0.55f + 0.45f * centerBellU);
                        // Looking down (dir < 0): crown widens toward camera, chin narrows; looking up (dir > 0): inverse
                        float perspX = -dir * (0.085f * w) * uc * vc * 2.0f;
                        dx = perspX;
                        dy = parallaxY;
                    }
                    case "body_yaw_25d" -> {
                        // Clean 3D ribcage/collar turn (zero S-curve rubber shear, zero boxy near-shoulder shelf!):
                        // Upper chest/collar/bowtie shift smoothly with the turn while far shoulder gently recedes
                        // and waist/skirt follow monotonically in the same direction.
                        float upperChest = Math.max(0.0f, Math.min(1.0f, (v - 0.34f) / 0.66f));
                        float chestSmooth = upperChest * upperChest * (3.0f - 2.0f * upperChest);
                        float skirtFollow = Math.max(0.0f, Math.min(1.0f, (v - 0.10f) / 0.90f));
                        float farEdge = (dir >= 0.0f) ? Math.max(0.0f, (u - 0.5f) * 2.0f) : Math.max(0.0f, (0.5f - u) * 2.0f);
                        float nearEdge = (dir >= 0.0f) ? Math.max(0.0f, (0.5f - u) * 2.0f) : Math.max(0.0f, (u - 0.5f) * 2.0f);
                        // Center chest/collar/placket turn smoothly; far shoulder foreshortens gently; near shoulder stays sleek & curved!
                        dx = dir * (0.048f * w) * (0.28f * skirtFollow + 0.72f * chestSmooth) * (0.40f + 0.60f * centerBellU)
                                - dir * (0.032f * w) * chestSmooth * farEdge * farEdge
                                - dir * (0.006f * w) * chestSmooth * nearEdge * nearEdge;
                        // Subtle natural far-shoulder perspective dip (zero upward corner shelf on near shoulder!)
                        dy = -Math.abs(dir) * (0.010f * h) * chestSmooth * farEdge;
                    }
                    case "body_lean_25d", "lean_25d" -> {
                        // Authentic 3D forward/backward body lean: clear shoulder/chest perspective expansion & forward foreshortening!
                        float upper = Math.max(0.0f, (v - 0.22f) / 0.78f);
                        float upperSmooth = upper * upper * (3.0f - 2.0f * upper);
                        dx = dir * (0.165f * w) * uc * upperSmooth;
                        dy = -dir * (0.042f * h) * upperSmooth;
                    }
                    default -> {
                        dx = dir * (0.08f * w) * centerBellU;
                    }
                }
                int idx = (r * cols + c) * 2;
                delta[idx] = dx;
                delta[idx + 1] = dy;
            }
        }
        return delta;
    }

    /** Size, length and background of an animated export ({@code webp_anim}, {@code gif}), clamped to the format limits. */
    private record AnimationExportSpec(int width, int height, int frameCount, int durationMs,
                                       StagePostProcessConfig.OutputMode bgMode) {
        boolean transparent() {
            return bgMode == StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA;
        }
    }

    /** Receives each rendered frame (ARGB, row-major) in order, so encoders can stream instead of buffering every frame. */
    @FunctionalInterface
    private interface ExportFrameSink {
        void accept(int[] argb, int durationMs) throws IOException;
    }

    private static AnimationExportSpec parseAnimationExportSpec(JsonValue a, int maxSize, int maxFrames, List<String> warnings) {
        int reqW = (int) num(a, "width", 256), reqH = (int) num(a, "height", 256);
        int reqFrames = (int) num(a, "frameCount", 12), reqMs = (int) num(a, "durationMs", 80);
        int w = Math.max(16, Math.min(maxSize, reqW));
        int h = Math.max(16, Math.min(maxSize, reqH));
        int frameCount = Math.max(2, Math.min(maxFrames, reqFrames));
        int durationMs = Math.max(16, reqMs);
        if (w != reqW || h != reqH) {
            warnings.add("size " + reqW + "x" + reqH + " clamped to " + w + "x" + h + " (allowed 16.." + maxSize + ")");
        }
        if (frameCount != reqFrames) {
            warnings.add("frameCount " + reqFrames + " clamped to " + frameCount + " (allowed 2.." + maxFrames + ")");
        }
        if (durationMs != reqMs) {
            warnings.add("durationMs " + reqMs + " raised to " + durationMs);
        }
        String bgRaw = str(a, "backgroundMode", "TRANSPARENT_ALPHA").toUpperCase(Locale.ROOT);
        return new AnimationExportSpec(w, h, frameCount, durationMs, StagePostProcessConfig.OutputMode.valueOf(bgRaw));
    }

    /**
     * Renders an animation, a puppet parameter track, or the built-in idle sway into ARGB frames with one locked camera and
     * hands each one to {@code sink}. Non-destructive: bone, slot alpha and puppet state are restored afterwards.
     */
    private static void renderAnimationExportFrames(SkeletonModel sk, JsonValue a, AnimationExportSpec spec,
                                                    ExportFrameSink sink) throws IOException {
        int w = spec.width();
        int h = spec.height();
        int frameCount = spec.frameCount();
        int durationMs = spec.durationMs();
        StagePostProcessConfig.OutputMode bgMode = spec.bgMode();
        boolean drawBones = bool(a, "drawBones", false);
        String animName = str(a, "animation", "");
        String physAnimName = str(a, "physicsAnimation", "");
        JsonValue puppetTrack = a != null ? a.get("puppetTrack") : null;
        boolean usePuppetTrack = puppetTrack != null && puppetTrack.isArray() && puppetTrack.size >= 2;
        AnimationModel primaryAnim = usePuppetTrack ? null : resolveExportAnimation(sk, animName);
        AnimationModel physicsAnim = (!usePuppetTrack && !physAnimName.isBlank())
                ? resolveExportAnimation(sk, physAnimName) : null;
        float fps = (sk.project != null && sk.project.fps > 0.0f) ? sk.project.fps : 60.0f;

        // Collect live spring physics chains whose bones are not manually keyframed in primaryAnim
        List<LiveExportSpringChain> liveSprings = buildLiveExportSprings(sk, primaryAnim, physicsAnim != null);
        float dtSec = Math.max(0.004f, durationMs / 1000.0f);

        try (PoseSnapshot before = PoseSnapshot.of(sk)) {
            boolean hasAnyAnim = usePuppetTrack || primaryAnim != null || physicsAnim != null;
            float totalSec = (frameCount * durationMs) / 1000.0f;

            // Warm up live spring chains for one full cycle so looped exports start smoothly in phase
            if (!liveSprings.isEmpty()) {
                for (int fi = 0; fi < frameCount; fi++) {
                    float timeSec = (fi * durationMs) / 1000.0f;
                    float phase = (float) (fi * Math.PI * 2.0 / frameCount);
                    evaluateExportFramePose(sk, before, usePuppetTrack, puppetTrack, primaryAnim, physicsAnim,
                            hasAnyAnim, timeSec, totalSec, phase, fps);
                    stepLiveExportSprings(liveSprings, dtSec, timeSec);
                }
            }

            float[] fixedView = readViewBounds(a);
            // Pass 1: Fast global attachment envelope pre-pass across ALL frames so the camera
            // (fixedCx, fixedCy, renderScale) is 100% LOCKED — zero vertical ground bounce!
            float envMinX = Float.POSITIVE_INFINITY, envMinY = Float.POSITIVE_INFINITY;
            float envMaxX = Float.NEGATIVE_INFINITY, envMaxY = Float.NEGATIVE_INFINITY;
            for (int fi = 0; fi < frameCount; fi++) {
                float timeSec = (fi * durationMs) / 1000.0f;
                float phase = (float) (fi * Math.PI * 2.0 / frameCount);
                evaluateExportFramePose(sk, before, usePuppetTrack, puppetTrack, primaryAnim, physicsAnim,
                        hasAnyAnim, timeSec, totalSec, phase, fps);
                stepLiveExportSprings(liveSprings, dtSec, timeSec);
                if (fixedView != null) continue; // the shot is given: no need to measure the envelope
                float[] fb = HeadlessRigPreviewRenderer.computeWorldBounds(sk, drawBones);
                if (fb != null) {
                    envMinX = Math.min(envMinX, fb[0]);
                    envMinY = Math.min(envMinY, fb[1]);
                    envMaxX = Math.max(envMaxX, fb[2]);
                    envMaxY = Math.max(envMaxY, fb[3]);
                }
            }
            float renderScale;
            float fixedCx = w * 0.5f;
            float fixedCy = h * 0.72f;
            if (Float.isFinite(envMinX)) {
                float bw = Math.max(32.0f, envMaxX - envMinX);
                float bh = Math.max(32.0f, envMaxY - envMinY);
                renderScale = (a != null && a.has("scale"))
                        ? num(a, "scale", 1.0f)
                        : Math.min(1.0f, Math.min((w * 0.90f) / bw, (h * 0.90f) / bh));
                float midX = (envMinX + envMaxX) * 0.5f;
                float midY = (envMinY + envMaxY) * 0.5f;
                fixedCx = w * 0.5f - midX * renderScale;
                fixedCy = h * 0.5f + midY * renderScale;
            } else {
                renderScale = (a != null && a.has("scale")) ? num(a, "scale", 1.0f) : 0.5f;
            }
            // Optional fixed framing (e.g. a VTuber bust-up shot): world-space [minX, minY, maxX, maxY] fitted to the frame.
            float[] view = fixedView;
            if (view != null) {
                float vw = view[2] - view[0];
                float vh = view[3] - view[1];
                renderScale = (a.has("scale")) ? num(a, "scale", 1.0f) : Math.min(w / vw, h / vh);
                fixedCx = w * 0.5f - (view[0] + view[2]) * 0.5f * renderScale;
                fixedCy = h * 0.5f + (view[1] + view[3]) * 0.5f * renderScale;
            }
            float[] lockedCam = new float[] { fixedCx, fixedCy, renderScale };
            var base = new HeadlessRigPreviewRenderer.RenderOptions(
                    w, h, bgMode == StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA,
                    false, drawBones, false, renderScale);
            var rich = new HeadlessRigPreviewRenderer.RichRenderOptions(
                    base, null, true, false, false, bgMode);

            // Pass 2: Render every frame using the single locked world camera
            for (int fi = 0; fi < frameCount; fi++) {
                float timeSec = (fi * durationMs) / 1000.0f;
                float phase = (float) (fi * Math.PI * 2.0 / frameCount);
                evaluateExportFramePose(sk, before, usePuppetTrack, puppetTrack, primaryAnim, physicsAnim,
                        hasAnyAnim, timeSec, totalSec, phase, fps);
                stepLiveExportSprings(liveSprings, dtSec, timeSec);
                BufferedImage img = HeadlessRigPreviewRenderer.renderRichToImage(sk, rich, lockedCam);
                sink.accept(img.getRGB(0, 0, w, h, null, 0, w), durationMs);
            }
        }
    }

    /**
     * Reads {@code viewBounds} ([minX, minY, maxX, maxY], world units) for animated exports. Swapped corners are put in
     * order; returns null when absent. Throws when the array is malformed, not finite, or (near) zero in size.
     */
    private static float[] readViewBounds(JsonValue a) {
        JsonValue vb = a != null ? a.get("viewBounds") : null;
        if (vb == null) return null;
        if (!vb.isArray() || vb.size != 4) {
            throw new IllegalArgumentException("viewBounds must be [minX, minY, maxX, maxY]");
        }
        float x0 = vb.getFloat(0), y0 = vb.getFloat(1), x1 = vb.getFloat(2), y1 = vb.getFloat(3);
        if (!Float.isFinite(x0) || !Float.isFinite(y0) || !Float.isFinite(x1) || !Float.isFinite(y1)) {
            throw new IllegalArgumentException("viewBounds must be finite numbers");
        }
        float[] r = { Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1) };
        if (r[2] - r[0] < 1.0f || r[3] - r[1] < 1.0f) {
            throw new IllegalArgumentException("viewBounds must span at least 1 world unit on each axis");
        }
        return r;
    }

    /**
     * Poses the skeleton for one frame. An animation moves the pose that the puppet parameters give; without animation and
     * track, the pose from before the export sways.
     */
    private static void evaluateExportFramePose(
            SkeletonModel sk,
            PoseSnapshot before,
            boolean usePuppetTrack,
            JsonValue puppetTrack,
            AnimationModel primaryAnim,
            AnimationModel physicsAnim,
            boolean hasAnyAnim,
            float timeSec,
            float totalSec,
            float phase,
            float fps) {
        if (hasAnyAnim) {
            before.restoreBones(); // Deleted bones have no parameters to pose them again: they keep the pose they had.
            for (BoneModel bm : sk.bones) {
                bm.animateX = bm.setupX;
                bm.animateY = bm.setupY;
                bm.animateRotation = bm.setupRotation;
                bm.animateScaleX = bm.setupScaleX;
                bm.animateScaleY = bm.setupScaleY;
                bm.animateShearX = bm.setupShearX;
                bm.animateShearY = bm.setupShearY;
            }
            for (SlotModel sm : sk.slots) {
                if (sm != null && sm.animateColor != null && sm.setupColor != null) sm.animateColor.a = sm.setupColor.a;
            }
            if (usePuppetTrack) {
                applyPuppetTrackAtTime(sk, puppetTrack, timeSec, totalSec);
            } else {
                PuppetRigManager.evaluateAndApply(sk);
                Map<BoneModel, float[]> start = new IdentityHashMap<>();
                for (BoneModel bm : before.bones()) {
                    start.put(bm, new float[] { bm.animateRotation, bm.animateScaleX, bm.animateScaleY });
                }
                if (primaryAnim != null) {
                    applyAnimationAtTime(sk, start, primaryAnim, timeSec, totalSec, fps, false);
                }
                if (physicsAnim != null && physicsAnim != primaryAnim) {
                    applyAnimationAtTime(sk, start, physicsAnim, timeSec, totalSec, fps, primaryAnim != null);
                }
            }
        } else {
            before.restore();
            BoneModel torso = sk.findBone("torso");
            BoneModel head = sk.findBone("head");
            if (torso != null) {
                torso.animateRotation += (float) Math.sin(phase) * 2.0f;
                torso.animateY += (float) Math.sin(phase) * 3.0f;
            }
            if (head != null) {
                head.animateRotation += (float) Math.sin(phase - 0.5) * 4.5f;
            } else if (sk.bones.size > 0 && torso == null) {
                sk.bones.first().animateRotation += (float) Math.sin(phase) * 5.0f;
            }
        }
        HeadlessRigPreviewRenderer.solveActiveIkConstraints(sk);
    }

    private static void applyPuppetTrackAtTime(SkeletonModel sk, JsonValue track, float timeSec, float totalSec) {
        int n = track.size;
        if (n <= 0) return;
        float maxT = track.get(n - 1).getFloat("t", totalSec);
        float t = (maxT > 1.0e-4f) ? (timeSec % maxT) : 0.0f;
        // Collect all referenced parameter names
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        float[] times = new float[n];
        for (int i = 0; i < n; i++) {
            JsonValue kf = track.get(i);
            times[i] = kf.getFloat("t", (i * totalSec) / Math.max(1, n - 1));
            JsonValue pObj = kf.get("params");
            if (pObj != null && pObj.isObject()) {
                for (JsonValue p = pObj.child; p != null; p = p.next) {
                    if (p.isNumber()) names.add(p.name);
                }
            }
        }
        for (String name : names) {
            float[] flat = new float[n * 2];
            for (int i = 0; i < n; i++) {
                JsonValue pObj = track.get(i).get("params");
                flat[i * 2] = times[i];
                flat[i * 2 + 1] = (pObj != null && pObj.has(name)) ? pObj.getFloat(name, 0.0f) : 0.0f;
            }
            float val = sampleFloatTrack(flat, 2, 1, t, true);
            PuppetRigManager.setParameterValue(name, val);
        }
        PuppetRigManager.evaluateAndApply(sk);
    }

    /** {@code start}: rotation and scale of each bone that the keys, which are relative, are added to. */
    private static void applyAnimationAtTime(
            SkeletonModel sk, Map<BoneModel, float[]> start, AnimationModel am, float timeSec, float fallbackDurSec, float fps, boolean additive) {
        if (sk == null || am == null) return;
        boolean loop = am.loopEnabled;
        // 1) Runtime timelines (times in seconds)
        if (am.animation != null && am.animation.timelines != null && am.animation.timelines.notEmpty()) {
            float maxT = 0.0f;
            for (Timeline tl : am.animation.timelines) {
                if (tl instanceof RotateTimeline rt && rt.frames.length >= 2) {
                    maxT = Math.max(maxT, rt.frames[rt.frames.length - 2]);
                } else if (tl instanceof TranslateTimeline tt && tt.frames.length >= 3) {
                    maxT = Math.max(maxT, tt.frames[tt.frames.length - 3]);
                } else if (tl instanceof ScaleTimeline st && st.frames.length >= 3) {
                    maxT = Math.max(maxT, st.frames[st.frames.length - 3]);
                }
            }
            float t = (loop && maxT > 1.0e-4f) ? (timeSec % maxT) : Math.min(timeSec, maxT > 0 ? maxT : fallbackDurSec);
            for (Timeline tl : am.animation.timelines) {
                if (tl instanceof RotateTimeline rt && rt.boneIndex >= 0 && rt.boneIndex < sk.bones.size && rt.frames.length >= 2) {
                    BoneModel b = sk.bones.get(rt.boneIndex);
                    float ang = sampleFloatTrack(rt.frames, 2, 1, t, loop);
                    b.animateRotation = (additive ? b.animateRotation : start.get(b)[0]) + ang;
                } else if (tl instanceof TranslateTimeline tt && tt.boneIndex >= 0 && tt.boneIndex < sk.bones.size && tt.frames.length >= 3) {
                    BoneModel b = sk.bones.get(tt.boneIndex);
                    float dx = sampleFloatTrack(tt.frames, 3, 1, t, loop);
                    float dy = sampleFloatTrack(tt.frames, 3, 2, t, loop);
                    // Additive across multiple TranslateTimelines on the same bone (e.g. separate translate_x & translate_y)
                    b.animateX += dx;
                    b.animateY += dy;
                } else if (tl instanceof ScaleTimeline st && st.boneIndex >= 0 && st.boneIndex < sk.bones.size && st.frames.length >= 3) {
                    BoneModel b = sk.bones.get(st.boneIndex);
                    b.animateScaleX = start.get(b)[1] * sampleFloatTrack(st.frames, 3, 1, t, loop);
                    b.animateScaleY = start.get(b)[2] * sampleFloatTrack(st.frames, 3, 2, t, loop);
                } else if (tl instanceof ColorTimeline ct && ct.slotIndex >= 0 && ct.slotIndex < sk.slots.size && ct.frames.length >= 5) {
                    SlotModel sm = sk.slots.get(ct.slotIndex);
                    if (sm != null && sm.animateColor != null) {
                        float alpha = sampleLinearTrack(ct.frames, 5, 4, t);
                        sm.animateColor.a = Math.max(0.0f, Math.min(1.0f, alpha));
                    }
                }
            }
        }
        // 2) Editor TimelineModel keys (e.g., PhysicsBaker output stored in frame units)
        if (am.timelineGroups != null && am.timelineGroups.notEmpty()) {
            float framePos = timeSec * Math.max(1.0f, fps);
            for (var tg : am.timelineGroups) {
                if (tg == null || tg.bone == null || tg.timelines == null) continue;
                for (var tl : tg.timelines) {
                    if (tl == null || tl.keys == null || tl.keys.isEmpty()) continue;
                    if (tl.timelineClass == RotateTimeline.class) {
                        float maxFrame = tl.keys.peek().time;
                        float f = (loop && maxFrame > 1.0e-4f) ? (framePos % maxFrame) : Math.min(framePos, maxFrame);
                        float ang = sampleKeyAngle(tl.keys, f);
                        tg.bone.animateRotation = (additive ? tg.bone.animateRotation : start.get(tg.bone)[0]) + ang;
                    }
                }
            }
        }
    }

    private static final class LiveExportSpringChain {
        final SpringPhysicsConfig cfg;
        final List<BoneModel> bones;
        final float[] angleOffsetDeg;
        final float[] angularVelDeg;
        final float[] prevParentX;
        final float[] prevParentY;
        final float[] prevParentRot;
        boolean initialized;

        LiveExportSpringChain(SpringPhysicsConfig cfg, List<BoneModel> bones) {
            this.cfg = cfg;
            this.bones = bones;
            int n = bones.size();
            this.angleOffsetDeg = new float[n];
            this.angularVelDeg = new float[n];
            this.prevParentX = new float[n];
            this.prevParentY = new float[n];
            this.prevParentRot = new float[n];
        }
    }

    private static List<LiveExportSpringChain> buildLiveExportSprings(
            SkeletonModel sk, AnimationModel primaryAnim, boolean hasExplicitPhysicsAnim) {
        if (sk == null || hasExplicitPhysicsAnim) return List.of();
        List<SpringPhysicsConfig> cfgs = SpringPhysicsManager.forSkeleton(sk.name);
        if (cfgs.isEmpty()) return List.of();
        java.util.Set<Integer> manuallyRotated = new java.util.HashSet<>();
        if (primaryAnim != null && primaryAnim.animation != null && primaryAnim.animation.timelines != null) {
            for (var tl : primaryAnim.animation.timelines) {
                if (tl instanceof RotateTimeline rt) manuallyRotated.add(rt.boneIndex);
            }
        }
        List<LiveExportSpringChain> out = new ArrayList<>();
        for (SpringPhysicsConfig cfg : cfgs) {
            if (cfg == null || !cfg.enabled() || cfg.boneNames().isEmpty()) continue;
            List<BoneModel> chain = new ArrayList<>();
            for (String bn : cfg.boneNames()) {
                BoneModel b = sk.findBone(bn);
                if (b == null) continue;
                int bIdx = sk.bones.indexOf(b, true);
                if (manuallyRotated.contains(bIdx)) continue;
                chain.add(b);
            }
            if (!chain.isEmpty()) {
                out.add(new LiveExportSpringChain(cfg, chain));
            }
        }
        return out;
    }

    private static void stepLiveExportSprings(List<LiveExportSpringChain> chains, float dt, float timeSec) {
        if (chains == null || chains.isEmpty() || dt <= 1.0e-5f) return;
        for (LiveExportSpringChain sc : chains) {
            SpringPhysicsConfig cfg = sc.cfg;
            float stiffness = Math.max(4.0f, cfg.strength() * 3.0f);
            float damp = Math.max(0.05f, Math.min(0.95f, cfg.damping()));
            float inertia = Math.max(0.05f, cfg.inertia());
            float maxAbs = Math.min(18.0f, Math.max(4.0f, Math.min(Math.abs(cfg.minAngleDeg()), Math.abs(cfg.maxAngleDeg())) * 0.35f));
            for (int i = 0; i < sc.bones.size(); i++) {
                BoneModel b = sc.bones.get(i);
                float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE).of(b); // the bones before it have just moved
                float px = m[4];
                float py = m[5];
                float pRot = worldRotation(m);
                if (!sc.initialized) {
                    sc.prevParentX[i] = px;
                    sc.prevParentY[i] = py;
                    sc.prevParentRot[i] = pRot;
                } else {
                    float vx = (px - sc.prevParentX[i]) / dt;
                    float vRot = (pRot - sc.prevParentRot[i]) / dt;
                    if (vRot > 180.0f / dt) vRot -= 360.0f / dt;
                    if (vRot < -180.0f / dt) vRot += 360.0f / dt;
                    sc.prevParentX[i] = px;
                    sc.prevParentY[i] = py;
                    sc.prevParentRot[i] = pRot;
                    float breeze = (float) Math.sin(timeSec * 2.6 + i * 0.8) * 1.2f;
                    float drive = (-vx * 0.045f - vRot * 0.35f) * inertia + breeze;
                    float accel = -stiffness * (sc.angleOffsetDeg[i] - drive) - (damp * 14.0f) * sc.angularVelDeg[i];
                    sc.angularVelDeg[i] += accel * dt;
                    sc.angleOffsetDeg[i] += sc.angularVelDeg[i] * dt;
                    sc.angleOffsetDeg[i] = Math.max(-maxAbs, Math.min(maxAbs, sc.angleOffsetDeg[i]));
                }
                b.animateRotation += sc.angleOffsetDeg[i] * cfg.rotateMix();
            }
            sc.initialized = true;
        }
    }

    private static float sampleLinearTrack(float[] frames, int stride, int valOffset, float t) {
        int count = frames.length / stride;
        if (count <= 0) return 1.0f;
        if (count == 1 || t <= frames[0]) return frames[valOffset];
        int lastIdx = (count - 1) * stride;
        if (t >= frames[lastIdx]) return frames[lastIdx + valOffset];
        for (int i = 0; i < count - 1; i++) {
            float t0 = frames[i * stride];
            float t1 = frames[(i + 1) * stride];
            if (t >= t0 && t <= t1) {
                float u = (t1 > t0) ? ((t - t0) / (t1 - t0)) : 0.0f;
                return frames[i * stride + valOffset] + (frames[(i + 1) * stride + valOffset] - frames[i * stride + valOffset]) * u;
            }
        }
        return frames[lastIdx + valOffset];
    }

    /** C1-continuous Catmull-Rom Hermite interpolation (preserves smooth velocity through passing keyframes, zero robotic stop-start!). */
    private static float sampleFloatTrack(float[] frames, int stride, int valOffset, float t, boolean loop) {
        int count = frames.length / stride;
        if (count <= 0) return 0.0f;
        if (count == 1 || t <= frames[0]) return frames[valOffset];
        int lastIdx = (count - 1) * stride;
        if (t >= frames[lastIdx]) return frames[lastIdx + valOffset];
        for (int i = 0; i < count - 1; i++) {
            float t0 = frames[i * stride];
            float t1 = frames[(i + 1) * stride];
            if (t >= t0 && t <= t1) {
                float dt = t1 - t0;
                if (dt <= 1.0e-6f) return frames[i * stride + valOffset];
                float u = (t - t0) / dt;
                float v0 = frames[i * stride + valOffset];
                float v1 = frames[(i + 1) * stride + valOffset];
                if (count == 2) {
                    float smooth = u * u * (3.0f - 2.0f * u);
                    return v0 + (v1 - v0) * smooth;
                }
                // Neighbor indices for C1 Catmull-Rom tangents (periodic wrap for closed loops)
                int iPrev = (i > 0) ? (i - 1) : (loop ? Math.max(0, count - 2) : 0);
                int iNext = (i + 2 < count) ? (i + 2) : (loop ? Math.min(count - 1, 1) : (count - 1));
                float vPrev = frames[iPrev * stride + valOffset];
                float vNext = frames[iNext * stride + valOffset];
                float m0 = (i == 0 && !loop) ? (v1 - v0) : 0.5f * (v1 - vPrev);
                float m1 = (i + 1 == count - 1 && !loop) ? (v1 - v0) : 0.5f * (vNext - v0);
                // Clamp tangents softly to avoid wild overshoots on sharp action strikes while keeping fluid momentum
                float span = Math.abs(v1 - v0);
                float maxSlope = Math.max(span * 1.65f, 1.0e-3f);
                m0 = Math.max(-maxSlope, Math.min(maxSlope, m0));
                m1 = Math.max(-maxSlope, Math.min(maxSlope, m1));
                float u2 = u * u;
                float u3 = u2 * u;
                float h00 = 2.0f * u3 - 3.0f * u2 + 1.0f;
                float h10 = u3 - 2.0f * u2 + u;
                float h01 = -2.0f * u3 + 3.0f * u2;
                float h11 = u3 - u2;
                return h00 * v0 + h10 * m0 + h01 * v1 + h11 * m1;
            }
        }
        return frames[lastIdx + valOffset];
    }

    private static float sampleKeyAngle(com.badlogic.gdx.utils.Array<org.rigflow.editor.model.AnimationKey> keys, float frame) {
        if (keys.size == 0) return 0.0f;
        if (keys.size == 1 || frame <= keys.first().time) return keys.first().value1;
        if (frame >= keys.peek().time) return keys.peek().value1;
        for (int i = 0; i < keys.size - 1; i++) {
            var k0 = keys.get(i);
            var k1 = keys.get(i + 1);
            if (frame >= k0.time && frame <= k1.time) {
                float u = (k1.time > k0.time) ? ((frame - k0.time) / (k1.time - k0.time)) : 0.0f;
                return k0.value1 + (k1.value1 - k0.value1) * u;
            }
        }
        return keys.peek().value1;
    }

    /** Degrees that the x axis of a bone with this world matrix is turned. */
    private static float worldRotation(float[] m) {
        return (float) Math.toDegrees(Math.atan2(m[2], m[0]));
    }

    private static float[] computeSlotsWorldBounds(SkeletonModel sk, List<String> slotNames) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        BoneWorldMatrix pose = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        for (String sn : slotNames) {
            SlotModel sl = findSlot(sk, sn);
            if (sl == null || sl.activeAttachment == null) continue;
            float[] points;
            if (sl.activeAttachment instanceof RegionAttachmentModel reg) points = pose.regionCorners(sl, reg);
            else if (sl.activeAttachment instanceof MeshAttachmentModel mesh) points = pose.meshVertices(sl, mesh);
            else continue;
            for (int i = 0; i + 1 < points.length; i += 2) {
                minX = Math.min(minX, points[i]);
                maxX = Math.max(maxX, points[i]);
                minY = Math.min(minY, points[i + 1]);
                maxY = Math.max(maxY, points[i + 1]);
            }
        }
        return Float.isFinite(minX) ? new float[] { minX, minY, maxX, maxY } : null;
    }

    private record WavPcmData(int sampleRate, short[] samples) {}

    private static WavPcmData readPcm16Wav(Path wavPath) throws IOException {
        byte[] bytes = Files.readAllBytes(wavPath);
        if (bytes.length < 44
                || bytes[0] != 'R' || bytes[1] != 'I' || bytes[2] != 'F' || bytes[3] != 'F'
                || bytes[8] != 'W' || bytes[9] != 'A' || bytes[10] != 'V' || bytes[11] != 'E') {
            throw new IOException("Invalid RIFF/WAVE header: " + wavPath);
        }
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int channels = 1;
        int sampleRate = 16000;
        int bitsPerSample = 16;
        int dataOffset = -1;
        int dataLen = 0;
        int pos = 12;
        while (pos + 8 <= bytes.length) {
            String chunkId = new String(bytes, pos, 4, StandardCharsets.US_ASCII);
            int chunkSize = buf.getInt(pos + 4);
            int body = pos + 8;
            if (chunkSize < 0 || body + chunkSize > bytes.length) {
                break;
            }
            if ("fmt ".equals(chunkId) && chunkSize >= 16) {
                int audioFormat = buf.getShort(body) & 0xFFFF;
                if (audioFormat != 1) {
                    throw new IOException("Only uncompressed PCM WAV is supported (format=" + audioFormat + ")");
                }
                channels = Math.max(1, buf.getShort(body + 2) & 0xFFFF);
                sampleRate = Math.max(1, buf.getInt(body + 4));
                bitsPerSample = buf.getShort(body + 14) & 0xFFFF;
            } else if ("data".equals(chunkId)) {
                dataOffset = body;
                dataLen = chunkSize;
                break;
            }
            pos = body + chunkSize + (chunkSize & 1);
        }
        if (dataOffset < 0 || bitsPerSample != 16) {
            throw new IOException("WAV requires 16-bit PCM data chunk (bits=" + bitsPerSample + ")");
        }
        int frameBytes = 2 * channels;
        int frames = dataLen / frameBytes;
        short[] mono = new short[frames];
        for (int i = 0; i < frames; i++) {
            int sum = 0;
            int base = dataOffset + i * frameBytes;
            for (int c = 0; c < channels; c++) {
                sum += buf.getShort(base + c * 2);
            }
            mono[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sum / channels));
        }
        return new WavPcmData(sampleRate, mono);
    }
}
