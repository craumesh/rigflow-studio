package org.rigflow.editor.agent;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.autorig.AutoWeightEngine;
import org.rigflow.editor.autorig.DrivenKeyEngine;
import org.rigflow.editor.autorig.SmartMeshRemesher;
import org.rigflow.editor.deform.SculptBrushEngine;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.deform.WeightBrushAndSymmetryEngine;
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
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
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
import org.rigflow.editor.puppet.KeyformPose;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PuppetParameter;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.animation.TranslateTimeline;
import org.rigflow.editor.ui.StudioFileActions;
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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Central registry of all 39 end-to-end RigFlow LLM/MCP automation tools covering project lifecycle,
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
            if (!tool.readOnly() && !"project.undo".equals(toolName) && !"project.redo".equals(toolName)) {
                session.pushUndoSnapshot(toolName);
            }
            AgentToolResult result = tool.execute(session, args);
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
                return AgentToolResult.success("{\"kind\":\"bundle\",\"skeletons\":" + loaded.project().skeletons.size + "}");
            }
            ProjectIO io = new ProjectIO();
            Project loaded = io.loadProject(new FileHandle(path.toFile()));
            s.setProject(loaded);
            return AgentToolResult.success("{\"kind\":\"rigflow\",\"skeletons\":" + loaded.skeletons.size + "}");
        });
        add("project.save", "project", "Save active project as .rigflow-proj bundle (or .rigflow with companion sidecar).",
                obj("{\"path\":{\"type\":\"string\"},\"format\":{\"type\":\"string\"}}"), false, (s, a) -> {
            Path out = s.resolveSafePath(str(a, "path", "project.rigflow-proj"));
            String fmt = str(a, "format", "bundle").toLowerCase(Locale.ROOT);
            if ("rigflow".equals(fmt) || out.toString().endsWith(".rigflow")) {
                ProjectIO io = new ProjectIO();
                io.saveProject(s.ensureProject(), new FileHandle(out.toFile()), false);
                return AgentToolResult.success("{\"saved\":\"" + esc(out.toString()) + "\"}", List.of(), List.of(out.toString()));
            }
            var sum = SplitProjectBundleIO.saveBundle(s.ensureProject(), out, false);
            return AgentToolResult.success("{\"saved\":\"" + esc(out.toString()) + "\",\"files\":" + sum.fileCount() + "}",
                    List.of(), List.of(out.toString()));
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
        add("render.preview_snapshot", "render", "Render a headless Java2D PNG snapshot (textures, bones, warp grids, weight heatmaps, chroma/alpha) for visual LLM verification.",
                obj("{\"outputPath\":{\"type\":\"string\"},\"imagesDir\":{\"type\":\"string\"},\"width\":{\"type\":\"integer\"},\"height\":{\"type\":\"integer\"},\"transparent\":{\"type\":\"boolean\"},\"backgroundMode\":{\"type\":\"string\"},\"drawBones\":{\"type\":\"boolean\"},\"drawGrid\":{\"type\":\"boolean\"},\"showWarpGrid\":{\"type\":\"boolean\"},\"showWeights\":{\"type\":\"boolean\"},\"scale\":{\"type\":\"number\"}}"),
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
            HeadlessRigPreviewRenderer.renderRichToPng(sk, out, rich);
            return AgentToolResult.success("{\"png\":\"" + esc(out.toString()) + "\",\"width\":" + base.width()
                    + ",\"height\":" + base.height() + ",\"backgroundMode\":\"" + bgMode.name() + "\"}",
                    List.of(), List.of(out.toString()));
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
            String boneName = str(a, "bone", "root");
            BoneModel bone = findOrCreateBone(sk, boneName);
            String slotName = str(a, "slot", "image_slot");
            SlotModel slot = findOrCreateSlot(sk, slotName, bone);
            RegionAttachmentModel reg = new RegionAttachmentModel();
            reg.name = slotName;
            reg.imagePath = str(a, "imagePath", "");
            reg.width = num(a, "width", 128.0f);
            reg.height = num(a, "height", 128.0f);
            slot.activeAttachment = reg;
            return AgentToolResult.success("{\"slot\":\"" + esc(slot.name) + "\",\"bone\":\"" + esc(bone.name) + "\"}");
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
            if (slot == null) {
                slot = findOrCreateSlot(sk, slotName, sk.bones.first());
            }
            RegionAttachmentModel prevReg = (slot.activeAttachment instanceof RegionAttachmentModel r) ? r : null;
            MeshAttachmentModel prevMesh = (slot.activeAttachment instanceof MeshAttachmentModel m) ? m : null;
            String rawImg = str(a, "imagePath", "");
            BufferedImage img = null;
            String resolvedImagePath = rawImg;
            if (!rawImg.isBlank()) {
                img = ImageIO.read(s.resolveSafePath(rawImg).toFile());
            } else {
                String[] candidates = {
                    prevReg != null ? prevReg.imagePath : null,
                    prevMesh != null ? prevMesh.imagePath : null,
                    prevReg != null ? prevReg.name : null,
                    slot.name
                };
                Path foundPng = resolveSlotImageFile(s, sk, candidates);
                if (foundPng != null) {
                    img = ImageIO.read(foundPng.toFile());
                    resolvedImagePath = (prevReg != null && prevReg.imagePath != null && !prevReg.imagePath.isBlank())
                            ? prevReg.imagePath
                            : slot.name;
                }
            }
            if (img == null) {
                img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
                for (int y = 4; y < 28; y++) for (int x = 4; x < 28; x++) img.setRGB(x, y, 0xFF38BDF8);
            }
            SmartMeshRemesher.MeshGeometry geom = SmartMeshRemesher.generateFromImage(
                    img, (int) num(a, "alphaThreshold", 128), 1.5f, (int) num(a, "interiorStep", 8));
            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.slot = slot;
            mesh.name = slotName + "_mesh";
            mesh.imagePath = resolvedImagePath == null ? "" : resolvedImagePath;
            float meshW = (prevReg != null && prevReg.width > 0.0f) ? prevReg.width : img.getWidth();
            float meshH = (prevReg != null && prevReg.height > 0.0f) ? prevReg.height : img.getHeight();
            geom.applyTo(mesh, meshW, meshH);
            if (prevReg != null && mesh.vertices != null && img.getWidth() > 0 && img.getHeight() > 0) {
                float sx = (meshW / img.getWidth()) * (prevReg.scaleX == 0.0f ? 1.0f : prevReg.scaleX);
                float sy = (meshH / img.getHeight()) * (prevReg.scaleY == 0.0f ? 1.0f : prevReg.scaleY);
                double rad = Math.toRadians(prevReg.rotation);
                float cos = (float) Math.cos(rad);
                float sin = (float) Math.sin(rad);
                for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
                    float lx = mesh.vertices.get(i) * sx;
                    float ly = mesh.vertices.get(i + 1) * sy;
                    float rx = cos * lx - sin * ly + prevReg.x;
                    float ry = sin * lx + cos * ly + prevReg.y;
                    mesh.vertices.set(i, rx);
                    mesh.vertices.set(i + 1, ry);
                }
            }
            slot.activeAttachment = mesh;
            return AgentToolResult.success("{\"slot\":\"" + esc(slot.name) + "\",\"bone\":\""
                    + esc(slot.bone != null ? slot.bone.name : "") + "\",\"imagePath\":\"" + esc(mesh.imagePath)
                    + "\",\"vertices\":" + (geom.verticesXY().length / 2)
                    + ",\"triangles\":" + (geom.triangles().length / 3) + "}");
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
        add("slot.upsert", "rig", "Create or update a slot binding and visibility.",
                obj("{\"name\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"visible\":{\"type\":\"boolean\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            BoneModel b = findOrCreateBone(sk, str(a, "bone", "root"));
            SlotModel sl = findOrCreateSlot(sk, str(a, "name", "slot"), b);
            sl.visible = bool(a, "visible", sl.visible);
            return AgentToolResult.success("{\"slot\":\"" + esc(sl.name) + "\",\"bone\":\"" + esc(sl.bone.name) + "\"}");
        });
        add("ik.create_fabrik", "rig", "Create a 3+ bone FABRIK IK constraint targeting a bone chain.",
                obj("{\"name\":{\"type\":\"string\"},\"startBone\":{\"type\":\"string\"},\"chainLength\":{\"type\":\"integer\"},\"targetBone\":{\"type\":\"string\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            BoneModel start = findOrCreateBone(sk, str(a, "startBone", sk.bones.first().name));
            var chain = FabrikChainHelper.collectChainFromBone(start, (int) num(a, "chainLength", 3));
            BoneModel target = findOrCreateBone(sk, str(a, "targetBone", "ik_target"));
            IkConstraintModel ik = new IkConstraintModel();
            ik.skeleton = sk;
            ik.name = str(a, "name", "fabrik_ik");
            ik.targetBone = target;
            for (BoneModel bm : chain) ik.bones.add(bm);
            sk.ikConstraints.add(ik);
            if (!sk.constraints.contains(ik, true)) {
                sk.constraints.add(ik);
            }
            return AgentToolResult.success("{\"ik\":\"" + esc(ik.name) + "\",\"chainSize\":" + chain.size + "}");
        });
        add("weights.auto_bind", "weights", "Bind automatic top-4 normalized bone weights to a slot mesh via capsule distance heat diffusion.",
                obj("{\"slot\":{\"type\":\"string\"},\"falloffPower\":{\"type\":\"number\"}}"), false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            SlotModel sl = findSlot(sk, str(a, "slot", ""));
            if (sl == null || !(sl.activeAttachment instanceof MeshAttachmentModel mesh)) {
                return AgentToolResult.failure("Target slot does not hold a MeshAttachmentModel");
            }
            List<BoneModel> bones = new ArrayList<>();
            for (BoneModel b : sk.bones) bones.add(b);
            int verts = AutoWeightEngine.bindAutomaticWeights(mesh, bones, num(a, "falloffPower", 2.5f), 4);
            return AgentToolResult.success("{\"slot\":\"" + esc(sl.name) + "\",\"weightedVertices\":" + verts + "}");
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
        add("deform.create_warp", "deform", "Create an M x N Free-Form Warp Deformer lattice over target slots.",
                obj("{\"id\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"slot\":{\"type\":\"string\"},\"targetSlots\":{\"type\":\"array\"},\"cols\":{\"type\":\"integer\"},\"rows\":{\"type\":\"integer\"},\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"},\"width\":{\"type\":\"number\"},\"height\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String id = str(a, "id", "warp_" + (WarpDeformerManager.all().size() + 1));
            List<String> targetSlots = new ArrayList<>();
            if (a != null && a.has("slot") && !a.get("slot").isNull()) {
                String slName = a.getString("slot");
                if (!slName.isBlank()) targetSlots.add(slName);
            }
            JsonValue tsArr = a != null ? a.get("targetSlots") : null;
            if (tsArr != null && tsArr.isArray()) {
                for (JsonValue item = tsArr.child; item != null; item = item.next) {
                    String slName = item.asString();
                    if (slName != null && !slName.isBlank() && !targetSlots.contains(slName)) {
                        targetSlots.add(slName);
                    }
                }
            }
            boolean hasExplicitBounds = a != null && (a.has("x") || a.has("y") || a.has("width") || a.has("height"));
            float wx = -64.0f, wy = -64.0f, ww = 128.0f, wh = 128.0f;
            if (!hasExplicitBounds && !targetSlots.isEmpty()) {
                float[] bounds = computeSlotsWorldBounds(sk, targetSlots);
                if (bounds != null) {
                    wx = bounds[0];
                    wy = bounds[1];
                    ww = Math.max(16.0f, bounds[2] - bounds[0]);
                    wh = Math.max(16.0f, bounds[3] - bounds[1]);
                }
            }
            WarpDeformer d = WarpDeformer.createUniform(id, str(a, "name", id), sk.name,
                    (int) num(a, "cols", 3), (int) num(a, "rows", 3),
                    num(a, "x", wx), num(a, "y", wy), num(a, "width", ww), num(a, "height", wh), targetSlots);
            WarpDeformerManager.addOrUpdate(d);
            return AgentToolResult.success("{\"id\":\"" + esc(d.id) + "\",\"cols\":" + d.cols + ",\"rows\":" + d.rows
                    + ",\"targetSlots\":" + d.targetSlotNames.size() + "}");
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
                }
            }
            mesh.vertices.clear();
            mesh.vertices.addAll(arr);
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

        // --- 4. Physics & VTuber Puppet (6) ---
        add("physics.add_spring_chain", "physics", "Attach a 2D spring physics preset (HAIR_SILKY, HAIR_BOUNCY, RIBBON_CAPE, SOFT_JIGGLE, TAIL_HEAVY, EARS_SPRINGY) to bones.",
                obj("{\"id\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"bones\":{\"type\":\"array\"},\"preset\":{\"type\":\"string\"}}"),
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
            SpringPhysicsConfig cfg = SpringPhysicsConfig.fromPreset(id, str(a, "name", id), sk.name, chainBones, preset);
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
        add("puppet.bind_keyforms", "puppet", "Create a 1D parameter binding with min/mid/max keyform poses and synthesize corners if 2D.",
                obj("{\"id\":{\"type\":\"string\"},\"param\":{\"type\":\"string\"},\"targetBone\":{\"type\":\"string\"},\"minDx\":{\"type\":\"number\"},\"maxDx\":{\"type\":\"number\"},\"minDy\":{\"type\":\"number\"},\"maxDy\":{\"type\":\"number\"},\"minRot\":{\"type\":\"number\"},\"maxRot\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            PuppetRigManager.initializeStandardVtuberRig();
            String targetBone = str(a, "targetBone", "head");
            String paramName = str(a, "param", "ParamAngleX");
            String defaultId = "bind_" + targetBone + "_" + paramName;
            String bindingId = str(a, "id", defaultId);
            PuppetParameter pp = PuppetRigManager.getParameter(paramName);
            float pMin = pp != null ? pp.min() : -30.0f;
            float pMax = pp != null ? pp.max() : 30.0f;
            float pMid = pp != null ? pp.defaultValue() : 0.0f;
            boolean unipolar = Math.abs(pMid - pMin) < 1.0e-5f && pMax > pMin;
            float[] stops = unipolar
                    ? new float[] { pMin, pMin + (pMax - pMin) * 0.5f, pMax }
                    : new float[] { pMin, pMid, pMax };
            boolean hasExplicitPose = a != null && (a.has("minDx") || a.has("maxDx") || a.has("minDy") || a.has("maxDy")
                    || a.has("minRot") || a.has("maxRot"));
            float minDx = num(a, "minDx", hasExplicitPose ? 0.0f : -10.0f);
            float maxDx = num(a, "maxDx", hasExplicitPose ? 0.0f : 10.0f);
            float minDy = num(a, "minDy", 0.0f);
            float maxDy = num(a, "maxDy", 0.0f);
            float minRot = num(a, "minRot", hasExplicitPose ? 0.0f : -8.0f);
            float maxRot = num(a, "maxRot", hasExplicitPose ? 0.0f : 8.0f);
            ParameterBinding b = new ParameterBinding(
                    bindingId, ParameterBinding.TargetKind.BONE, targetBone,
                    List.of(paramName),
                    List.of(stops), 0, 0, true);
            if (unipolar) {
                b.setKeyform(KeyformPose.IDENTITY, 0);
                b.setKeyform(new KeyformPose(maxDx * 0.5f, maxDy * 0.5f, maxRot * 0.5f, 0, 0, 0, null), 1);
                b.setKeyform(new KeyformPose(maxDx, maxDy, maxRot, 0, 0, 0, null), 2);
            } else {
                b.setKeyform(new KeyformPose(minDx, minDy, minRot, 0, 0, 0, null), 0);
                b.setKeyform(KeyformPose.IDENTITY, 1);
                b.setKeyform(new KeyformPose(maxDx, maxDy, maxRot, 0, 0, 0, null), 2);
            }
            PuppetRigManager.addBinding(b);
            return AgentToolResult.success("{\"bindingId\":\"" + esc(b.id) + "\",\"totalBindings\":" + PuppetRigManager.allBindings().size() + "}");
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
        add("animation.set_keyframes", "animation", "Write rotate or translate keyframes onto an animation timeline.",
                obj("{\"animation\":{\"type\":\"string\"},\"bone\":{\"type\":\"string\"},\"channel\":{\"type\":\"string\"},\"times\":{\"type\":\"array\"},\"values\":{\"type\":\"array\"},\"t0\":{\"type\":\"number\"},\"v0\":{\"type\":\"number\"},\"t1\":{\"type\":\"number\"},\"v1\":{\"type\":\"number\"}}"),
                false, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            AnimationModel am = s.ensureAnimation(sk, str(a, "animation", "idle"));
            BoneModel b = findOrCreateBone(sk, str(a, "bone", "root"));
            int bIdx = Math.max(0, sk.bones.indexOf(b, true));
            String ch = str(a, "channel", "rotate").toLowerCase(Locale.ROOT);
            JsonValue tArr = a != null ? a.get("times") : null;
            JsonValue vArr = a != null ? a.get("values") : null;
            int framesWritten;
            if (tArr != null && tArr.isArray() && vArr != null && vArr.isArray() && tArr.size == vArr.size && tArr.size >= 1) {
                framesWritten = tArr.size;
                if ("translate".equals(ch)) {
                    TranslateTimeline tt = new TranslateTimeline(framesWritten);
                    tt.boneIndex = bIdx;
                    for (int i = 0; i < framesWritten; i++) {
                        tt.setFrame(i, tArr.getFloat(i), vArr.getFloat(i), 0);
                    }
                    am.animation.timelines.add(tt);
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
                if ("translate".equals(ch)) {
                    TranslateTimeline tt = new TranslateTimeline(2);
                    tt.boneIndex = bIdx;
                    tt.setFrame(0, num(a, "t0", 0), num(a, "v0", 0), 0);
                    tt.setFrame(1, num(a, "t1", 1), num(a, "v1", 10), 0);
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
                                    ? AutoRigTemplateEngine.computeWorldTransform(targetBm.parent, false).worldRotation()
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
                    syncAnimateFromActive(sk);
                    return AgentToolResult.success("{\"action\":\"mirror_apply\",\"pose\":\"" + esc(found.name()) + "\",\"appliedBones\":" + applied + "}");
                }
                int applied = PoseLibraryManager.applyPose(found, sk, null, blend, relative);
                syncAnimateFromActive(sk);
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
        add("export.asset", "export", "Export active skeleton/project to glb, gltf, inochi2d_inp, inochi2d_inx, rigflow_bundle, webp_vp8l, or tight_atlas_plan.",
                obj("{\"format\":{\"type\":\"string\"},\"outputPath\":{\"type\":\"string\"}}"), true, (s, a) -> {
            SkeletonModel sk = s.ensureActiveSkeleton(str(a, "skeleton", null));
            String fmt = str(a, "format", "glb").toLowerCase(Locale.ROOT);
            Path out = s.resolveSafePath(str(a, "outputPath", "output." + fmt));
            if (out.getParent() != null) Files.createDirectories(out.getParent());
            long bytes;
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
                    int w = Math.max(16, Math.min(256, (int) num(a, "width", 64)));
                    int h = Math.max(16, Math.min(256, (int) num(a, "height", 64)));
                    int frameCount = Math.max(2, Math.min(24, (int) num(a, "frameCount", 4)));
                    int durationMs = Math.max(16, (int) num(a, "durationMs", 100));
                    List<ModernMediaExportBridge.AnimationFrame> frames = new ArrayList<>(frameCount);
                    var base = new HeadlessRigPreviewRenderer.RenderOptions(w, h, true, false, true, false, 0.5f);
                    var rich = new HeadlessRigPreviewRenderer.RichRenderOptions(
                            base, null, true, false, false, StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA);
                    float prevRootRot = sk.bones.size > 0 ? sk.bones.first().animateRotation : 0.0f;
                    for (int fi = 0; fi < frameCount; fi++) {
                        if (sk.bones.size > 0) {
                            sk.bones.first().animateRotation = sk.bones.first().setupRotation
                                    + (float) Math.sin(fi * Math.PI * 2.0 / frameCount) * 10.0f;
                        }
                        BufferedImage img = HeadlessRigPreviewRenderer.renderRichToImage(sk, rich);
                        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
                        frames.add(new ModernMediaExportBridge.AnimationFrame(argb, durationMs));
                    }
                    if (sk.bones.size > 0) sk.bones.first().animateRotation = prevRootRot;
                    byte[] animWebp = ModernMediaExportBridge.encodeAnimatedWebp(w, h, frames, 0, 0x00000000);
                    Files.write(out, animWebp);
                    bytes = animWebp.length;
                }
                case "tight_atlas_plan" -> {
                    var res = PolygonTightPacker.pack(List.of(new PolygonTightPacker.PackItem(
                            sk.name, List.of(new PolygonTightPacker.Point2D(0, 0), new PolygonTightPacker.Point2D(40, 0),
                                    new PolygonTightPacker.Point2D(40, 20), new PolygonTightPacker.Point2D(0, 20)), 2)),
                            512, true);
                    String plan = "{\"width\":" + res.atlasWidth() + ",\"height\":" + res.atlasHeight()
                            + ",\"savings\":" + res.areaSavingsRatio() + "}";
                    Files.writeString(out, plan, StandardCharsets.UTF_8);
                    bytes = plan.length();
                }
                default -> {
                    return AgentToolResult.failure("Unsupported export format: " + fmt);
                }
            }
            return AgentToolResult.success("{\"format\":\"" + esc(fmt) + "\",\"path\":\"" + esc(out.toString()) + "\",\"size\":" + bytes + "}",
                    List.of(), List.of(out.toString()));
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

    private static void add(String name, String category, String desc, String schema, boolean readOnly, ToolFn fn) {
        register(new AgentTool() {
            @Override public String name() { return name; }
            @Override public String category() { return category; }
            @Override public String description() { return desc; }
            @Override public String inputSchemaJson() { return schema; }
            @Override public boolean readOnly() { return readOnly; }
            @Override public AgentToolResult execute(AgentSession s, JsonValue a) throws Exception { return fn.run(s, a); }
        });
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

    private static SlotModel findSlot(SkeletonModel sk, String name) {
        for (SlotModel s : sk.slots) {
            if (name.equals(s.name)) return s;
        }
        return null;
    }

    private static SlotModel findOrCreateSlot(SkeletonModel sk, String name, BoneModel bone) {
        SlotModel existing = findSlot(sk, name);
        if (existing != null) {
            if (bone != null) {
                AutoRigTemplateEngine.rebindSlotPreservingWorldTransform(existing, bone);
            }
            return existing;
        }
        SlotModel s = new SlotModel();
        s.skeleton = sk;
        s.name = name;
        s.bone = bone != null ? bone : sk.bones.first();
        sk.slots.add(s);
        sk.drawOrder.add(s);
        return s;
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

    private static void syncAnimateFromActive(SkeletonModel sk) {
        if (sk == null) return;
        for (BoneModel b : sk.bones) {
            if (b == null) continue;
            b.animateX = b.getActiveX();
            b.animateY = b.getActiveY();
            b.animateRotation = b.getActiveRotation();
            b.animateScaleX = b.getActiveScaleX();
            b.animateScaleY = b.getActiveScaleY();
            b.animateShearX = b.getActiveShearX();
            b.animateShearY = b.getActiveShearY();
        }
    }

    private static float[] computeSlotsWorldBounds(SkeletonModel sk, List<String> slotNames) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (String sn : slotNames) {
            SlotModel sl = findSlot(sk, sn);
            if (sl == null || sl.activeAttachment == null) continue;
            AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(sl.bone, false);
            AttachmentModel att = sl.activeAttachment;
            if (att instanceof RegionAttachmentModel reg) {
                float wx = tf.localToWorldX(reg.x, reg.y);
                float wy = tf.localToWorldY(reg.x, reg.y);
                float hw = Math.max(8.0f, reg.width * Math.abs(reg.scaleX) * Math.abs(tf.worldScaleX()) * 0.5f);
                float hh = Math.max(8.0f, reg.height * Math.abs(reg.scaleY) * Math.abs(tf.worldScaleY()) * 0.5f);
                minX = Math.min(minX, wx - hw);
                maxX = Math.max(maxX, wx + hw);
                minY = Math.min(minY, wy - hh);
                maxY = Math.max(maxY, wy + hh);
            } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices != null) {
                for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
                    float wx = tf.localToWorldX(mesh.vertices.get(i), mesh.vertices.get(i + 1));
                    float wy = tf.localToWorldY(mesh.vertices.get(i), mesh.vertices.get(i + 1));
                    minX = Math.min(minX, wx);
                    maxX = Math.max(maxX, wx);
                    minY = Math.min(minY, wy);
                    maxY = Math.max(maxY, wy);
                }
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
