package org.rigflow.editor.ui.command;

import com.badlogic.gdx.utils.OrderedMap;
import org.rigflow.editor.action.ActionContextFlags;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.graph.EasingPreset;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.ConstraintModel;
import org.rigflow.editor.model.EventModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnAction;
import org.rigflow.editor.puppet.HeadTurnRigBuilder;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;
import org.rigflow.editor.ui.pane.ViewRegistry;
import org.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import org.rigflow.editor.ui.studio.WorkspaceLayoutPreset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Extensible registry indexing Workspace Presets, Dockable Views, Editor Actions,
 * live Skeleton objects, and custom extension commands for the Command Palette.
 */
public final class CommandRegistry {
    private record ScoredCommand(StudioCommand command, int score) {}

    private static final CopyOnWriteArrayList<StudioCommand> CUSTOM_COMMANDS = new CopyOnWriteArrayList<>();

    private CommandRegistry() {
    }

    public static void register(StudioCommand command) {
        if (command == null || command.id().isBlank()) {
            return;
        }
        unregister(command.id());
        CUSTOM_COMMANDS.add(command);
    }

    public static boolean unregister(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return CUSTOM_COMMANDS.removeIf(c -> id.equals(c.id()));
    }

    public static void clearCustom() {
        CUSTOM_COMMANDS.clear();
    }

    public static List<StudioCommand> getCustomCommands() {
        return List.copyOf(CUSTOM_COMMANDS);
    }

    public static List<StudioCommand> search(List<StudioCommand> commands, String query, int maxResults) {
        if (commands == null || commands.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(1, maxResults);
        List<ScoredCommand> scored = new ArrayList<>();
        for (StudioCommand cmd : commands) {
            int s = FuzzyMatcher.score(query, cmd);
            if (s >= 0) {
                scored.add(new ScoredCommand(cmd, s));
            }
        }
        scored.sort(Comparator.comparingInt(ScoredCommand::score).reversed()
                .thenComparing(sc -> sc.command().title(), String.CASE_INSENSITIVE_ORDER));
        int count = Math.min(limit, scored.size());
        List<StudioCommand> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(scored.get(i).command());
        }
        return List.copyOf(result);
    }

    public static List<StudioCommand> collectLiveCommands() {
        List<StudioCommand> out = new ArrayList<>(256);

        // 1. Workspace Layout Presets
        for (WorkspaceLayoutPreset preset : WorkspaceLayoutPreset.values()) {
            out.add(new StudioCommand(
                    "preset." + preset.id,
                    StudioCommand.CAT_PRESET,
                    "Layout: " + preset.displayName,
                    preset.description,
                    "",
                    "workspace layout preset " + preset.id,
                    () -> {
                        if (EditorGlobals.ui != null) {
                            EditorGlobals.ui.applyWorkspacePreset(preset);
                        }
                    }));
        }

        // 2. Dockable Studio Views
        for (EditorView view : EditorView.values()) {
            if (view == EditorView.editor) {
                continue;
            }
            String shortcut = EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null
                    ? EditorGlobals.editor.hotkeyManager.getShortcut(view.itemName + " View")
                    : "";
            String title = "View: " + EditorGlobals.localizeName(view.itemName);
            out.add(new StudioCommand(
                    "view." + view.name(),
                    StudioCommand.CAT_VIEW,
                    title,
                    view.mode.name().toLowerCase(),
                    shortcut,
                    view.itemName + " dock panel",
                    () -> EditorViewManager.showView(view)));
        }

        for (WorkspaceViewDescriptor dynView : ViewRegistry.allDynamicViews()) {
            out.add(new StudioCommand(
                    "view.dynamic." + dynView.id(),
                    StudioCommand.CAT_VIEW,
                    "View: " + dynView.displayName(),
                    dynView.modeId(),
                    "",
                    dynView.id() + " " + dynView.displayName() + " dynamic dock panel",
                    () -> EditorViewManager.showDynamicView(dynView)));
        }

        // 3. Animate Timeline & Easing presets
        if (EditorGlobals.editor != null && EditorGlobals.editor.animateMode) {
            out.add(new StudioCommand(
                    "timeline.keys",
                    StudioCommand.CAT_ANIMATION,
                    "Timeline: Keys (Dopesheet)",
                    "Bottom Timeline Studio",
                    "",
                    "dopesheet keyframes timeline",
                    () -> EditorViewManager.showView(EditorView.dopesheet)));
            out.add(new StudioCommand(
                    "timeline.curves",
                    StudioCommand.CAT_ANIMATION,
                    "Timeline: Curves (Graph)",
                    "Bottom Timeline Studio",
                    "",
                    "graph curve editor timeline",
                    () -> EditorViewManager.showView(EditorView.graph)));
            for (EasingPreset preset : EasingPreset.values()) {
                out.add(new StudioCommand(
                        "easing." + preset.name().toLowerCase(),
                        StudioCommand.CAT_ANIMATION,
                        "Easing: " + preset.displayName,
                        "Apply curve to selected keys",
                        "",
                        "curve easing interpolation " + preset.displayName,
                        () -> {
                            if (EditorGlobals.ui != null && EditorGlobals.ui.graphControlsPanel != null) {
                                EditorGlobals.ui.graphControlsPanel.applyEasingPreset(preset);
                            }
                        }));
            }
        }

        // 3.5 Workflow Productivity Commands
        out.add(new StudioCommand(
                "motion.trails.toggle",
                StudioCommand.CAT_VIEW,
                "Viewport: Toggle Motion Trails",
                "Velocity-colored arc overlay for selected bones",
                "",
                "motion trail arc spacing velocity",
                () -> {
                    boolean on = org.rigflow.editor.viewport.MotionTrailSettings.toggle();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(on ? "Motion trails enabled." : "Motion trails hidden.");
                    }
                }));
        out.add(new StudioCommand(
                "pose.mirror",
                StudioCommand.CAT_ACTION,
                "Pose: Mirror Selected Bones",
                "Flip L/R paired limbs and center bones",
                "",
                "mirror flip symmetry pose",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
                        return;
                    }
                    List<BoneModel> bones = new ArrayList<>();
                    SkeletonModel skel = null;
                    for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                        if (item instanceof BoneModel b) {
                            bones.add(b);
                            if (skel == null) skel = b.skeleton;
                        }
                    }
                    if (skel == null && EditorGlobals.editor.project.skeletons.notEmpty()) {
                        skel = EditorGlobals.editor.project.skeletons.first();
                        for (int i = 0; i < skel.bones.size; i++) {
                            bones.add(skel.bones.get(i));
                        }
                    }
                    int count = org.rigflow.editor.pose.PoseMirrorMapper.mirrorBones(skel, bones, true);
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Mirrored " + count + " bones.");
                    }
                }));
        out.add(new StudioCommand(
                "rig.validate",
                StudioCommand.CAT_VIEW,
                "Rig: Open Rig Validator",
                "Scan weights, topology, slots, and keys",
                "",
                "lint validator audit weights orphan",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView("rigflow.view.rigValidator");
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        if (EditorGlobals.editor != null && EditorGlobals.editor.animateMode) {
            out.add(new StudioCommand(
                    "anim.simplifyKeys",
                    StudioCommand.CAT_ANIMATION,
                    "Animation: Simplify Keyframes (RDP)",
                    "Reduce dense baked keys while preserving stepped cuts",
                    "",
                    "simplify reduce rdp curve optimize keyframes",
                    () -> {
                        if (EditorGlobals.editor != null && EditorGlobals.editor.project != null
                                && EditorGlobals.editor.project.skeletons.notEmpty()) {
                            SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
                            AnimationModel anim = skel.getSelectedAnimation(true);
                            if (anim != null) {
                                int removed = org.rigflow.editor.graph.KeyframeSimplifier.simplifyAnimation(anim, 0.5f, true);
                                if (EditorGlobals.ui != null) {
                                    EditorGlobals.ui.showToast("Simplified " + removed + " keyframe(s).");
                                }
                            }
                        }
                    }));
        }
        out.add(new StudioCommand(
                "physics.studio",
                StudioCommand.CAT_VIEW,
                "Physics: Open Physics Studio",
                "Manage 2D spring chains, wind, live preview, and baking",
                "",
                "physics spring verlet hair ribbon secondary wind",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView("rigflow.view.physicsStudio");
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "physics.toggleLive",
                StudioCommand.CAT_VIEW,
                "Physics: Toggle Live Preview",
                "Enable or pause real-time spring simulation in viewport",
                "",
                "physics live simulation toggle preview",
                () -> {
                    boolean next = !org.rigflow.editor.physics.SpringPhysicsManager.isLivePreviewEnabled();
                    org.rigflow.editor.physics.SpringPhysicsManager.setLivePreviewEnabled(next);
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(next ? "Live physics enabled." : "Live physics paused.");
                    }
                }));
        out.add(new StudioCommand(
                "physics.addChain",
                StudioCommand.CAT_ACTION,
                "Physics: Add Spring Chain to Selected Bone",
                "Attach a silky hair spring-damper chain starting from selected bone",
                "",
                "physics add chain hair spring bone",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
                        return;
                    }
                    for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                        if (item instanceof BoneModel b) {
                            org.rigflow.editor.physics.SpringPhysicsManager.createChainFromBone(
                                    b, 4, org.rigflow.editor.physics.SpringPhysicsConfig.Preset.HAIR_SILKY);
                            b.skeleton.updateWorldTransform();
                            if (EditorGlobals.ui != null) {
                                EditorGlobals.ui.showToast("Added spring chain on " + b.name + ".");
                            }
                            return;
                        }
                    }
                }));
        out.add(new StudioCommand(
                "physics.bake",
                StudioCommand.CAT_ANIMATION,
                "Physics: Bake Chains to Keyframes",
                "Simulate and bake all spring physics chains with RDP cleanup",
                "",
                "physics bake keyframes simplify export",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                            || EditorGlobals.editor.project.skeletons.isEmpty()) {
                        return;
                    }
                    SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
                    AnimationModel anim = skel.getSelectedAnimation(true);
                    if (anim != null) {
                        List<org.rigflow.editor.physics.SpringPhysicsConfig> configs =
                                org.rigflow.editor.physics.SpringPhysicsManager.forSkeleton(skel.name);
                        float endFrame = Math.max(30.0f, anim.getLastKeyTime());
                        org.rigflow.editor.physics.PhysicsBaker.BakeResult res =
                                org.rigflow.editor.physics.PhysicsBaker.bakeToKeyframes(
                                        skel, anim, configs, 0.0f, endFrame, 1.0f, 0.35f, true);
                        if (EditorGlobals.ui != null) {
                            EditorGlobals.ui.showToast("Baked " + res.bonesBaked() + " bone(s).");
                        }
                    }
                }));
        out.add(new StudioCommand(
                "ik.fabrikChain",
                StudioCommand.CAT_ACTION,
                "Rig: Create Multi-Bone FABRIK IK",
                "Create a 3+-bone deterministic FABRIK IK chain with squash-and-stretch",
                "",
                "fabrik ik multi bone chain squash stretch",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
                        return;
                    }
                    for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                        if (item instanceof BoneModel b) {
                            com.badlogic.gdx.utils.Array<BoneModel> chain =
                                    org.rigflow.editor.physics.FabrikChainHelper.collectChainFromBone(b, 5);
                            if (chain.size >= 3 && b.skeleton.bones.notEmpty()) {
                                org.rigflow.editor.physics.FabrikChainHelper.createFabrikChain(
                                        b.skeleton, chain, b.skeleton.bones.first(), b.name + "_fabrik", 0.35f, -120.0f, 120.0f, true);
                            }
                            return;
                        }
                    }
                }));
        out.add(new StudioCommand(
                "images.batchRelink",
                StudioCommand.CAT_ACTION,
                "Images: Batch Relink Missing Attachments",
                "Scan skeleton images folder and remap moved or renamed textures",
                "",
                "relink images missing path texture batch",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                            || EditorGlobals.editor.project.skeletons.isEmpty()) {
                        return;
                    }
                    SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
                    if (skel.imagesPath != null && !skel.imagesPath.isBlank()) {
                        try {
                            org.rigflow.editor.images.BatchAssetRelinker.RelinkReport rep =
                                    org.rigflow.editor.images.BatchAssetRelinker.relinkMissingAttachments(
                                            skel, java.nio.file.Path.of(skel.imagesPath), true);
                            if (EditorGlobals.ui != null) {
                                EditorGlobals.ui.showToast("Relinked " + rep.relinked() + " attachment(s).");
                            }
                        } catch (java.io.IOException ignored) {
                        }
                    }
                }));
        out.add(new StudioCommand(
                "import.layered",
                StudioCommand.CAT_ACTION,
                "Import: PSD / Krita Layered Artwork",
                "Convert layered .psd/.kra files into PNGs, bones, slots, and masks",
                "",
                "import psd krita kra layered photoshop vtuber live2d",
                () -> {
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Layered PSD/KRA importer ready (select file via File menu).");
                    }
                }));
        out.add(new StudioCommand(
                "deform.warpStudio",
                StudioCommand.CAT_VIEW,
                "Deform: Open Warp & Sculpt Studio",
                "Manage hierarchical M×N warp cages, sculpt brushes, and heatmap",
                "",
                "warp deformer lattice cage sculpt brush mesh vtuber",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView("rigflow.view.warpStudio");
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "weights.heatmapToggle",
                StudioCommand.CAT_VIEW,
                "Weights: Toggle Heatmap Overlay",
                "Toggle perceptual 5-stop bone influence heatmap visualization",
                "",
                "weight heatmap overlay influence bone",
                () -> {
                    boolean on = org.rigflow.editor.deform.WeightHeatmapOverlay.toggle();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(on ? "Weight heatmap enabled." : "Weight heatmap hidden.");
                    }
                }));
        out.add(new StudioCommand(
                "weights.prune4",
                StudioCommand.CAT_ACTION,
                "Weights: Prune Mesh Weights to <= 4 Bones",
                "Limit every vertex to the top 4 bone influences for GPU skinning",
                "",
                "prune weights 4 gpu skinning optimize",
                () -> {
                    if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
                        return;
                    }
                    int changed = 0;
                    for (int i = 0; i < EditorGlobals.editor.project.skeletons.size; i++) {
                        SkeletonModel skel = EditorGlobals.editor.project.skeletons.get(i);
                        for (int j = 0; j < skel.attachments.size; j++) {
                            if (skel.attachments.get(j) instanceof org.rigflow.editor.model.MeshAttachmentModel m
                                    && m.weighted && m.weights != null) {
                                changed += org.rigflow.editor.deform.WeightBrushAndSymmetryEngine.pruneToMaxBones(m.weights, 4);
                            }
                        }
                    }
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Pruned " + changed + " vertex weight list(s).");
                    }
                }));
        out.add(new StudioCommand(
                "puppet.studio",
                StudioCommand.CAT_VIEW,
                "Puppet: Open Puppet Studio",
                "Open 2D Joystick controller, 16-param rig, expressions, and auto-blink",
                "",
                "puppet vtuber joystick parameter live2d expression blink breath",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView("rigflow.view.puppetStudio");
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "puppet.initVtuberParams",
                StudioCommand.CAT_ACTION,
                "Puppet: Initialize VTuber Parameters (16)",
                "Load the 16 standard head/eye/brow/mouth/body/breath tracking parameters",
                "",
                "init vtuber parameters head eye mouth breath",
                () -> {
                    org.rigflow.editor.puppet.PuppetRigManager.initializeStandardVtuberRig();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Initialized 16 VTuber/puppet parameters.");
                    }
                }));
        out.add(new StudioCommand(
                "puppet.toggleAutoDrivers",
                StudioCommand.CAT_ACTION,
                "Puppet: Toggle Auto-Breath & Auto-Blink",
                "Enable or pause deterministic procedural breathing and blinking",
                "",
                "auto blink breath procedural puppet",
                () -> {
                    boolean next = !org.rigflow.editor.puppet.PuppetRigManager.driver().enabled;
                    org.rigflow.editor.puppet.PuppetRigManager.driver().enabled = next;
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(next ? "Auto breath/blink enabled." : "Auto breath/blink paused.");
                    }
                }));
        out.add(new StudioCommand(
                "puppet.headTurn",
                StudioCommand.CAT_ACTION,
                "Puppet: Build Head Turn (30 degrees)",
                "Turn front-view art into a 2.5D head that follows Head X/Y/Z",
                "",
                "head turn angle 2.5d vtuber face yaw pitch roll warp keyform",
                () -> HeadTurnAction.run(HeadTurnRigBuilder.Settings.defaults())));
        out.add(new StudioCommand(
                "puppet.headTurnWide",
                StudioCommand.CAT_ACTION,
                "Puppet: Build Wide Head Turn (45 degrees)",
                "Like Build Head Turn, with 45 degrees to the sides and 35 up and down",
                "",
                "wide head turn angle 2.5d vtuber face yaw pitch roll warp keyform",
                () -> HeadTurnAction.run(HeadTurnRigBuilder.Settings.wide())));
        out.add(new StudioCommand(
                "puppet.synthesizeCorners",
                StudioCommand.CAT_ANIMATION,
                "Puppet: Synthesize 4-Corner Keyforms",
                "Generate diagonal 2D parameter corners from center + cardinal poses",
                "",
                "synthesize corners 4-corner parameter keyform",
                () -> {
                    int count = org.rigflow.editor.puppet.PuppetRigManager.synthesizeAllCorners();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Synthesized " + count + " corner keyform(s).");
                    }
                }));
        out.add(new StudioCommand(
                "motion.nlaStudio",
                StudioCommand.CAT_VIEW,
                "Motion: Open Motion Studio (NLA & Lip-Sync)",
                "Open multi-track NLA sequencer, procedural curve modifiers, lip-sync cues, and beat markers",
                "",
                "nla sequencer track clip curve modifier noise spring cycle rhubarb lipsync beat",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView(
                            org.rigflow.editor.nla.MotionStudioPanel.VIEW_ID);
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "lipsync.applyRhubarb",
                StudioCommand.CAT_ANIMATION,
                "Lip-Sync: Apply Active Viseme to Puppet Mouth",
                "Sync ParamMouthOpenY and ParamMouthForm from the active lip-sync cue at the Motion Studio playhead",
                "",
                "lipsync rhubarb viseme mouth puppet audio cue",
                () -> {
                    int updated = org.rigflow.editor.nla.MotionStudioPanel.syncPuppetMouthAtPlayhead();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(updated > 0
                                ? "Synced " + updated + " mouth parameter(s)."
                                : "Load lip-sync cues and initialize puppet parameters first.");
                    }
                }));
        out.add(new StudioCommand(
                "live.studio",
                StudioCommand.CAT_VIEW,
                "Live: Open Live Studio (Tracking & Stage)",
                "Open VMC/ARKit/MediaPipe UDP receiver, state machine previewer, camera rig, and OBS output controls",
                "",
                "live tracking vmc arkit mediapipe osc obs chroma state machine camera",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView(
                            org.rigflow.editor.live.LiveStudioPanel.VIEW_ID);
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "live.toggleTransparentBg",
                StudioCommand.CAT_ACTION,
                "Live: Toggle Transparent Broadcast Background",
                "Switch stage output between NORMAL and TRANSPARENT_ALPHA for OBS capture",
                "",
                "obs transparent alpha chroma background broadcast live",
                () -> {
                    org.rigflow.editor.live.StagePostProcessConfig cfg =
                            org.rigflow.editor.live.StagePostProcessConfig.active();
                    cfg.outputMode = cfg.outputMode == org.rigflow.editor.live.StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA
                            ? org.rigflow.editor.live.StagePostProcessConfig.OutputMode.NORMAL
                            : org.rigflow.editor.live.StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA;
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Output background: " + cfg.outputMode.name());
                    }
                }));
        out.add(new StudioCommand(
                "live.stateMachineReset",
                StudioCommand.CAT_ANIMATION,
                "Live: Reset Animation State Machine",
                "Return the live preview state machine to its entry state and clear pending triggers",
                "",
                "state machine reset trigger preview live",
                () -> {
                    org.rigflow.editor.live.LiveStudioPanel.ensureDefaultPreviewStates();
                    org.rigflow.editor.live.LiveStudioPanel.stateMachine().reset();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("State machine reset to entry state.");
                    }
                }));
        out.add(new StudioCommand(
                "import.layeredPsdOrKra",
                StudioCommand.CAT_ACTION,
                "Import: PSD / Krita Layered Artwork",
                "Open a native file dialog to import .psd or .kra layers with clipping masks",
                "",
                "import psd kra krita photoshop layers",
                org.rigflow.editor.ui.StudioFileActions::importLayeredPsdOrKra));
        out.add(new StudioCommand(
                "export.gltf2d",
                StudioCommand.CAT_ACTION,
                "Export: glTF 2.0 / GLB (2D Rig)",
                "Open a save dialog to export active skeleton as standard glTF 2.0 / GLB",
                "",
                "export gltf glb 2d skeletal skin animation",
                org.rigflow.editor.ui.StudioFileActions::exportGltfOrGlb));
        out.add(new StudioCommand(
                "export.inochi2d",
                StudioCommand.CAT_ACTION,
                "Export: Inochi2D Puppet (.inp / .inx)",
                "Open a save dialog to export active skeleton as open Inochi2D puppet container",
                "",
                "export inochi2d inp inx vtuber puppet",
                org.rigflow.editor.ui.StudioFileActions::exportInochi2D));
        out.add(new StudioCommand(
                "project.saveSplitBundle",
                StudioCommand.CAT_ACTION,
                "Project: Save Split JSON Bundle (.rigflow-proj)",
                "Choose a folder to save Git-friendly split JSON project bundle with SHA-256 manifest",
                "",
                "project save split json bundle git rigflow-proj",
                org.rigflow.editor.ui.StudioFileActions::saveSplitProjectBundle));
        out.add(new StudioCommand(
                "project.openSplitBundle",
                StudioCommand.CAT_ACTION,
                "Project: Open Split JSON Bundle (.rigflow-proj)",
                "Open a Git-friendly split JSON bundle folder with all sidecars",
                "",
                "project open load split json bundle git rigflow-proj",
                org.rigflow.editor.ui.StudioFileActions::openSplitProjectBundle));
        out.add(new StudioCommand(
                "import.svgVector",
                StudioCommand.CAT_ACTION,
                "Import: SVG Vector Mesh",
                "Open a file dialog to parse SVG paths/shapes into triangulated mesh attachments",
                "",
                "import svg vector path bezier mesh triangulate",
                org.rigflow.editor.ui.StudioFileActions::importSvgVector));
        out.add(new StudioCommand(
                "sidecar.undo",
                StudioCommand.CAT_ACTION,
                "Sidecar: Undo Sidecar Change",
                "Undo last physics, puppet, warp, NLA, compositing, or stage change",
                "",
                "undo sidecar physics puppet warp nla",
                () -> {
                    boolean ok = org.rigflow.editor.project.io.ProjectSidecarStore.undo();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(ok ? "Undid sidecar change." : "Nothing to undo in sidecar history.");
                    }
                }));
        out.add(new StudioCommand(
                "sidecar.redo",
                StudioCommand.CAT_ACTION,
                "Sidecar: Redo Sidecar Change",
                "Redo previously undone sidecar change",
                "",
                "redo sidecar physics puppet warp nla",
                () -> {
                    boolean ok = org.rigflow.editor.project.io.ProjectSidecarStore.redo();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast(ok ? "Redid sidecar change." : "Nothing to redo in sidecar history.");
                    }
                }));
        out.add(new StudioCommand(
                "agent.studio",
                StudioCommand.CAT_VIEW,
                "AI Agent: Open MCP / Automation Studio",
                "Inspect all 39 LLM automation tools and toggle loopback MCP HTTP server",
                "",
                "ai agent mcp llm automation tool server",
                () -> {
                    WorkspaceViewDescriptor desc = ViewRegistry.findDynamicView(
                            org.rigflow.editor.agent.AgentStudioPanel.VIEW_ID);
                    if (desc != null) {
                        EditorViewManager.showDynamicView(desc);
                    }
                }));
        out.add(new StudioCommand(
                "agent.exportSchemas",
                StudioCommand.CAT_ACTION,
                "AI Agent: Export MCP / OpenAI / Gemini Tool Schemas",
                "Write tool schema JSON bundle into rigflow-schemas/",
                "",
                "export schema openai gemini mcp json tools",
                () -> {
                    try {
                        java.nio.file.Path dir = java.nio.file.Path.of("rigflow-schemas");
                        org.rigflow.editor.agent.AgentToolRegistry.exportSchemaBundle(dir);
                        if (EditorGlobals.ui != null) {
                            EditorGlobals.ui.showToast("Exported schemas to " + dir);
                        }
                    } catch (java.io.IOException ex) {
                        if (EditorGlobals.ui != null) {
                            EditorGlobals.ui.showToast("Schema export failed: " + ex.getMessage());
                        }
                    }
                }));

        // 4. Registered custom commands (plugins / tools)
        out.addAll(CUSTOM_COMMANDS);

        // 4. Live Editor Actions
        if (EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null) {
            boolean animate = EditorGlobals.editor.animateMode;
            OrderedMap<String, EditorAction> allActions = EditorGlobals.editor.hotkeyManager.getAllActions();
            for (OrderedMap.Entry<String, EditorAction> entry : allActions.entries()) {
                String actionName = entry.key;
                EditorAction action = entry.value;
                if (actionName == null || action == null) {
                    continue;
                }
                if (actionName.endsWith(" View")) {
                    continue;
                }
                if (!animate && action.context == ActionContextFlags.ANIMATE) {
                    continue;
                }
                if (animate && action.context == ActionContextFlags.SETUP) {
                    continue;
                }
                String shortcut = EditorGlobals.editor.hotkeyManager.getShortcut(actionName);
                String localized = EditorGlobals.localize(actionName);
                out.add(new StudioCommand(
                        "action." + actionName,
                        StudioCommand.CAT_ACTION,
                        localized,
                        "",
                        shortcut,
                        actionName,
                        () -> {
                            if (EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null) {
                                EditorGlobals.editor.hotkeyManager.executeAction(actionName);
                            }
                        }));
            }
        }

        // 5. Live Skeleton Objects
        if (EditorGlobals.editor != null && EditorGlobals.editor.project != null) {
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) {
                if (skeleton == null) {
                    continue;
                }
                String skelName = safeName(skeleton.name, "Skeleton");
                for (BoneModel bone : skeleton.bones) {
                    addModelCommand(out, "bone." + System.identityHashCode(bone),
                            StudioCommand.CAT_BONE, safeName(bone.name, "Bone"), skelName, bone, false);
                }
                for (SlotModel slot : skeleton.slots) {
                    addModelCommand(out, "slot." + System.identityHashCode(slot),
                            StudioCommand.CAT_SLOT, safeName(slot.name, "Slot"), skelName, slot, false);
                }
                for (AttachmentModel attachment : skeleton.attachments) {
                    addModelCommand(out, "attach." + System.identityHashCode(attachment),
                            StudioCommand.CAT_ATTACHMENT, safeName(attachment.name, "Attachment"), skelName, attachment, false);
                }
                for (AnimationModel anim : skeleton.animations) {
                    addModelCommand(out, "anim." + System.identityHashCode(anim),
                            StudioCommand.CAT_ANIMATION, safeName(anim.name, "Animation"), skelName, anim, true);
                }
                for (SkinModel skin : skeleton.skins) {
                    addModelCommand(out, "skin." + System.identityHashCode(skin),
                            StudioCommand.CAT_SKIN, safeName(skin.name, "Skin"), skelName, skin, false);
                }
                for (ConstraintModel constraint : skeleton.constraints) {
                    addModelCommand(out, "constraint." + System.identityHashCode(constraint),
                            StudioCommand.CAT_CONSTRAINT, safeName(constraint.name, "Constraint"), skelName, constraint, false);
                }
                for (EventModel ev : skeleton.events) {
                    addModelCommand(out, "event." + System.identityHashCode(ev),
                            StudioCommand.CAT_EVENT, safeName(ev.name, "Event"), skelName, ev, false);
                }
            }
        }
        return out;
    }

    private static void addModelCommand(
            List<StudioCommand> out,
            String id,
            String category,
            String title,
            String skeletonName,
            Object model,
            boolean requiresAnimateMode) {
        if (model == null) {
            return;
        }
        out.add(new StudioCommand(
                id,
                category,
                title,
                skeletonName,
                "",
                skeletonName + " " + title,
                () -> {
                    if (requiresAnimateMode && EditorGlobals.editor != null && !EditorGlobals.editor.animateMode && EditorGlobals.ui != null) {
                        EditorGlobals.ui.enterAnimateMode();
                    }
                    selectModelInTree(model);
                }));
    }

    public static void selectModelInTree(Object model) {
        if (model == null || EditorGlobals.tree == null || EditorGlobals.selectionHistory == null) {
            return;
        }
        ItemTreeNode node = EditorGlobals.selectionHistory.findNode(model);
        if (node == null && model instanceof SlotModel slotModel && slotModel.drawOrderPart != null) {
            node = EditorGlobals.selectionHistory.findNode(slotModel.drawOrderPart);
        }
        if (node == null) {
            return;
        }
        EditorGlobals.tree.uiSelection.clear();
        EditorGlobals.tree.addSelectedNode(node);
        EditorGlobals.tree.syncSelectionState();
        if (EditorGlobals.actions != null) {
            EditorGlobals.actions.onSelectionChanged();
        }
        EditorGlobals.tree.scrollToSelection(false);
    }

    private static String safeName(String name, String fallback) {
        return (name == null || name.isBlank()) ? fallback : name;
    }
}
