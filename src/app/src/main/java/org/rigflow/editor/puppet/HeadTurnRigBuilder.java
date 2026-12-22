package org.rigflow.editor.puppet;

import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.mesh.GridMeshConverter;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.ModelChangeScope;

import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.undo.UndoManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds a 2.5D head turn from front-view art: {@link HeadDepthModel} says where each part goes at a grid of
 * angles, and the result is stored as ordinary warp deformers with two-axis keyforms on ParamAngleX and ParamAngleY.
 * Nothing is computed from depth at playback, so the rig can be edited by hand and exported to runtimes that only
 * blend keyforms.
 */
public final class HeadTurnRigBuilder {
    /** {@link ParameterBinding#generator} of the keyforms made here. */
    public static final String GENERATOR = "head_turn";
    private static final String ID_PREFIX = "headturn_";
    private static final String TILT_SUFFIX = "_roll";
    private static final float[] KNOTS = { -30.0f, -15.0f, 0.0f, 15.0f, 30.0f };
    private static final float PARAM_LIMIT = 30.0f;
    private static final int MAX_ROWS = 13;
    /** Head tilt at a ParamAngleZ of 30. */
    private static final float MAX_ROLL = 20.0f;

    /**
     * @param maxVisualDeg how far the head turns to the side at a parameter value of 30. Up and down it stops at 35
     *                     degrees and diagonally at 45 in total: front-view art has no underside of the chin to show
     * @param depth        1 is the tuned look, less is flatter
     * @param perspective  0 is orthographic
     */
    public record Settings(float maxVisualDeg, float depth, float perspective) {
        public static final float MAX_VISUAL_DEG = 45.0f;
        private static final double MAX_PITCH_DEG = 35.0;
        private static final double MAX_TOTAL_DEG = 45.0;

        public Settings {
            if (!(maxVisualDeg >= 1.0f && maxVisualDeg <= MAX_VISUAL_DEG)) {
                throw new IllegalArgumentException("maxVisualDeg must be 1 to " + MAX_VISUAL_DEG + ": " + maxVisualDeg);
            }
            if (!(depth >= 0.0f && depth <= 1.5f)) throw new IllegalArgumentException("depth must be 0 to 1.5: " + depth);
            if (!(perspective >= 0.0f && perspective <= 0.5f)) {
                throw new IllegalArgumentException("perspective must be 0 to 0.5: " + perspective);
            }
        }

        public static Settings defaults() {
            return new Settings(30.0f, 1.0f, 0.12f);
        }

        /** The widest turn. */
        public static Settings wide() {
            return new Settings(MAX_VISUAL_DEG, 1.0f, 0.12f);
        }

        /** Degrees of yaw and pitch shown at values of ParamAngleX and ParamAngleY. */
        double[] visualAngles(double angleX, double angleY) {
            double yaw = angleX / PARAM_LIMIT * this.maxVisualDeg;
            double pitch = angleY / PARAM_LIMIT * Math.min(this.maxVisualDeg, MAX_PITCH_DEG);
            double scale = Math.min(1.0, MAX_TOTAL_DEG / Math.max(1.0E-9, Math.hypot(yaw, pitch)));
            return new double[] { yaw * scale, pitch * scale };
        }
    }

    public record Part(String name, List<String> slots) {}

    /** {@code error} is null on success; nothing was changed otherwise. */
    public record Report(String error, String headBone, boolean headBoneCreated, int slotsMoved, int meshesMade,
            List<Part> parts, List<String> notes) {
        public boolean ok() {
            return this.error == null;
        }

        private static Report failure(String error) {
            return new Report(error, null, false, 0, 0, List.of(), List.of());
        }
    }

    private record Baked(HeadParts.Group group, WarpDeformer warp, ParameterBinding binding) {}

    private HeadTurnRigBuilder() {
    }

    /**
     * Makes or remakes the head turn of a skeleton in one undo step.
     *
     * @param roles see {@link HeadParts#find(SkeletonModel, Map)}
     */
    public static Report build(SkeletonModel skeleton, Settings settings, Map<String, String> roles) {
        if (skeleton == null || skeleton.project == null) return Report.failure("There is no skeleton.");
        if (EditorGlobals.editor.animateMode) return Report.failure("Head Turn works in Setup mode only.");
        HeadParts parts = HeadParts.find(skeleton, roles);
        if (parts == null) return Report.failure("No slot with an image is named face, head, 얼굴, or 머리.");
        List<String> notes = new ArrayList<>(parts.notes());
        // Warp deformers and bindings live outside the project and are saved with the one that owns them.
        ProjectSidecarStore.claimFor(skeleton.project);

        HeadBone.Plan bonePlan = HeadBone.plan(skeleton, parts);
        HeadParts.Box face = parts.faceBox();
        HeadDepthModel depth = new HeadDepthModel(face.centerX(), face.centerY(), face.width() * 0.5, face.height() * 0.5,
                settings.depth(), settings.perspective());
        List<Baked> baked = new ArrayList<>();
        for (HeadParts.Group group : parts.groups()) {
            baked.add(bake(skeleton, group, face.width(), depth, settings, notes));
        }

        UndoManager.beginGroup();
        Swap swap = new Swap(skeleton.project);
        int meshes = 0;
        HeadBone.Applied head;
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            skeleton.updateWorldTransform();
            head = HeadBone.apply(skeleton, parts, bonePlan);
            for (HeadParts.Group group : parts.groups()) {
                for (SlotModel slot : group.slots()) meshes += makeBendable(slot, face, notes);
            }
            skeleton.updateWorldTransform();
            BoneModel neckAnchor = head.bone();
            for (HeadParts.Group group : parts.groups()) {
                if (group.role() == HeadDepthModel.Role.NECK && !hangOnHead(group, head.bone(), depth, notes)) {
                    neckAnchor = group.slots().getFirst().bone;
                }
            }
            install(skeleton, head.bone(), neckAnchor, baked, swap);
        }
        UndoManager.record(swap);
        UndoManager.commitGroup();
        for (String name : head.movedOut()) {
            notes.add("'" + name + "' is no part of the head and moved from bone '" + head.bone().name + "' to '" + head.bone().parent.name + "'");
        }
        reportConflicts(head.bone(), baked, notes);
        PuppetRigManager.evaluateAndApply(skeleton);

        List<Part> made = new ArrayList<>();
        for (Baked b : baked) {
            made.add(new Part(b.group().key(), b.group().slots().stream().map(s -> s.name).toList()));
        }
        return new Report(null, head.bone().name, head.created(), head.slotsMoved(), meshes, made, notes);
    }

    private static Baked bake(SkeletonModel skeleton, HeadParts.Group group, float faceWidth, HeadDepthModel depth,
            Settings settings, List<String> notes) {
        HeadParts.Box box = group.box();
        // The lattice reaches a little past the art: its border is where the curve through the points is weakest.
        float padX = 1.0f + 0.01f * box.width();
        float padY = 1.0f + 0.01f * box.height();
        boolean large = box.width() > 0.5f * faceWidth || !group.ornament() && switch (group.role()) {
            case FACE, HAIR_FRONT, HAIR_SIDE, HAIR_BACK, NECK -> true;
            default -> false;
        };
        int cols = large ? 7 : 4;
        // Hair down to the waist needs the same density along its length.
        int rows = Math.max(cols, Math.min(MAX_ROWS, Math.round((cols - 1) * box.height() / box.width()) + 1));
        String id = ID_PREFIX + skeleton.name + "_" + group.key();
        while (WarpDeformerManager.get(id) != null && !WarpDeformerManager.get(id).skeletonName.equals(skeleton.name)) {
            id += "_"; // left by a skeleton that had this name once
        }
        WarpDeformer warp = WarpDeformer.createUniform(id, "Head Turn " + group.key(), skeleton.name, cols, rows,
                box.minX() - padX, box.minY() - padY, box.width() + 2.0f * padX, box.height() + 2.0f * padY,
                group.slots().stream().map(s -> s.name).toList());
        ParameterBinding binding = new ParameterBinding(id, ParameterBinding.TargetKind.WARP_DEFORMER, id,
                List.of("ParamAngleX", "ParamAngleY"), List.of(KNOTS, KNOTS), cols, rows, false);
        binding.generator = GENERATOR;

        double[] out = new double[2];
        int scaled = 0;
        for (int ix = 0; ix < KNOTS.length; ix++) {
            for (int iy = 0; iy < KNOTS.length; iy++) {
                double[] turn = settings.visualAngles(KNOTS[ix], KNOTS[iy]);
                float[] deltas = new float[cols * rows * 2];
                for (int i = 0; i < deltas.length; i += 2) {
                    double x = warp.controlPoints[i];
                    double y = warp.controlPoints[i + 1];
                    depth.project(group.part(), x, y, turn[0], turn[1], out);
                    deltas[i] = (float) (out[0] - x);
                    deltas[i + 1] = (float) (out[1] - y);
                }
                WarpFoldLimiter.Result limited = WarpFoldLimiter.limit(cols, rows, warp.restWidth, warp.restHeight, deltas);
                if (limited == WarpFoldLimiter.Result.SCALED_DOWN) scaled++;
                binding.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, deltas), ix, iy);
            }
        }
        if (scaled > 0) notes.add(group.key() + " turns less than the rest in " + scaled + " keyforms, or it would fold");
        return new Baked(group, warp, binding);
    }

    /** Regions have four vertices, too few to bend. Returns the number of meshes made. */
    private static int makeBendable(SlotModel slot, HeadParts.Box face, List<String> notes) {
        AttachmentModel att = slot.activeAttachment;
        float cell = 0.07f * face.width();
        for (AttachmentModel other : slot.skeleton.attachments) {
            if (other.slot == slot && other != att) {
                notes.add("'" + slot.name + "': attachment '" + other.name + "' is not shown and was not made bendable");
            }
        }
        AttachmentModel mesh = GridMeshConverter.toGrid(att, cell);
        if (mesh == null) {
            if (att instanceof MeshAttachmentModel m && m.vertices.size <= 8) {
                notes.add("'" + slot.name + "': the mesh has too few vertices to bend smoothly");
            }
            return 0;
        }
        slot.skeleton.replaceAttachment(att, mesh);
        slot.syncRuntimeSlot();
        return 1;
    }

    /**
     * Ties the top of the neck to the head bone with mesh weights, so that it stays behind the chin however the head
     * bone is tilted. Returns false when the neck has weights of its own, which are left alone.
     */
    private static boolean hangOnHead(HeadParts.Group neck, BoneModel head, HeadDepthModel depth, List<String> notes) {
        for (SlotModel slot : neck.slots()) {
            if (slot.activeAttachment instanceof MeshAttachmentModel mesh && !mesh.isLinkedMesh()
                    && (!mesh.weighted || mesh.weights.hasBone(head))) continue;
            notes.add("'" + slot.name + "' has weights of its own or is a linked mesh: the neck does not tilt with the head");
            return false;
        }
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        for (SlotModel slot : neck.slots()) {
            MeshAttachmentModel mesh = (MeshAttachmentModel) slot.activeAttachment;
            if (mesh.weighted) continue;
            float[] points = world.meshVertices(slot, mesh);
            UndoManager.record(mesh);
            mesh.setDeformEnabled(true);
            mesh.weights.addDeformBone(head);
            mesh.weights.addBone(head, 0.0f, true);
            for (int i = 0; i < mesh.weights.weights.size; i++) {
                float follow = (float) depth.neckFollow(neck.part(), points[i * 2 + 1]);
                FloatArray shares = mesh.weights.weights.get(i).floatItems;
                shares.set(0, 1.0f - follow);
                shares.set(1, follow);
            }
            mesh.updateTriangleOrder();
            mesh.updateAttachment();
        }
        return true;
    }

    /**
     * Name of the skeleton whose head a binding tilts, or null for other bindings. Bindings refer to bones by name
     * only, and two skeletons may use the same one; the face warp, whose id is part of the binding's, knows its skeleton.
     */
    static String skeletonOfTilt(ParameterBinding b) {
        if (!GENERATOR.equals(b.generator) || b.targetKind != ParameterBinding.TargetKind.BONE || !b.id.endsWith(TILT_SUFFIX)) return null;
        WarpDeformer face = WarpDeformerManager.get(b.id.substring(0, b.id.length() - TILT_SUFFIX.length()));
        return face == null ? null : face.skeletonName;
    }

    private static void install(SkeletonModel skeleton, BoneModel head, BoneModel neckAnchor, List<Baked> baked, Swap swap) {
        for (PuppetParameter p : PuppetParameter.standardVtuberSet()) {
            if (p.id().startsWith("ParamAngle") && PuppetRigManager.getParameter(p.id()) == null) {
                PuppetRigManager.registerParameter(p);
            }
        }
        List<WarpDeformer> warps = new ArrayList<>();
        List<ParameterBinding> bindings = new ArrayList<>();
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        for (Baked b : baked) {
            BoneModel anchor = b.group().role() == HeadDepthModel.Role.NECK ? neckAnchor : head;
            b.warp().setAnchor(anchor.name, world.of(anchor));
            warps.add(b.warp());
            bindings.add(b.binding());
        }
        String faceId = baked.stream().filter(b -> b.group().role() == HeadDepthModel.Role.FACE).findFirst().orElseThrow().warp().id;
        ParameterBinding roll = new ParameterBinding(faceId + TILT_SUFFIX, ParameterBinding.TargetKind.BONE,
                head.name, List.of("ParamAngleZ"), List.of(new float[] { -PARAM_LIMIT, 0.0f, PARAM_LIMIT }), 0, 0, false);
        roll.generator = GENERATOR;
        roll.setKeyform(new KeyformPose(0, 0, -MAX_ROLL, 0, 0, 0, null), 0);
        roll.setKeyform(KeyformPose.IDENTITY, 1);
        roll.setKeyform(new KeyformPose(0, 0, MAX_ROLL, 0, 0, 0, null), 2);
        bindings.add(roll);

        List<WarpDeformer> oldWarps = new ArrayList<>();
        List<ParameterBinding> oldBindings = new ArrayList<>();
        for (WarpDeformer d : WarpDeformerManager.all()) {
            if (d.id.startsWith(ID_PREFIX) && d.skeletonName.equals(skeleton.name)) oldWarps.add(d);
        }
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            if (!GENERATOR.equals(b.generator)) continue;
            String owner = skeletonOfTilt(b);
            if (owner != null ? owner.equals(skeleton.name)
                    : b.targetId.equals(head.name) || oldWarps.stream().anyMatch(d -> d.id.equals(b.targetId))) oldBindings.add(b);
        }
        swap.replace(oldWarps, oldBindings, warps, bindings);
    }

    /**
     * Undo and redo restore the skeleton only; this exchanges the warp deformers and bindings of the head turn with
     * the ones that belong to the restored skeleton.
     */
    private static final class Swap extends DeferredAction {
        private List<WarpDeformer> inWarps;
        private List<ParameterBinding> inBindings;
        private List<WarpDeformer> outWarps;
        private List<ParameterBinding> outBindings;
        private final Project project;

        Swap(Project project) {
            super(false);
            this.project = project;
        }

        void replace(List<WarpDeformer> oldWarps, List<ParameterBinding> oldBindings, List<WarpDeformer> warps, List<ParameterBinding> bindings) {
            this.inWarps = oldWarps;
            this.inBindings = oldBindings;
            this.outWarps = warps;
            this.outBindings = bindings;
            this.execute();
        }

        @Override
        public void execute() {
            ProjectSidecarStore.claimFor(this.project);
            // A rename or an edit may have put other objects under the same ids since.
            List<WarpDeformer> warps = new ArrayList<>();
            for (WarpDeformer d : this.inWarps) {
                if (WarpDeformerManager.get(d.id) != null) warps.add(WarpDeformerManager.get(d.id));
                WarpDeformerManager.remove(d.id);
            }
            List<String> ids = this.inBindings.stream().map(b -> b.id).toList();
            List<ParameterBinding> bindings = PuppetRigManager.allBindings().stream().filter(b -> ids.contains(b.id)).toList();
            PuppetRigManager.removeBindings(b -> ids.contains(b.id));
            this.outWarps.forEach(WarpDeformerManager::addOrUpdate);
            this.outBindings.forEach(PuppetRigManager::addBinding);
            this.inWarps = this.outWarps;
            this.inBindings = this.outBindings;
            this.outWarps = warps;
            this.outBindings = bindings;
            PuppetRigManager.evaluateGeneratedWarps();
        }
    }

    /** Bindings overwrite each other, so a second one on the same bone or an older head motion shows up as a fight. */
    private static void reportConflicts(BoneModel head, List<Baked> baked, List<String> notes) {
        List<String> bones = new ArrayList<>();
        for (BoneModel b = head; b != null; b = b.parent) bones.add(b.name);
        for (Baked b : baked) {
            for (SlotModel slot : b.group().slots()) bones.add(slot.bone.name);
        }
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            if (GENERATOR.equals(b.generator) || b.targetKind != ParameterBinding.TargetKind.BONE || !bones.contains(b.targetId)) continue;
            for (String p : b.paramIds) {
                if (p.startsWith("ParamAngle")) {
                    notes.add("Binding '" + b.id + "' also moves bone '" + b.targetId + "' with " + p + "; remove it if the head moves twice");
                    break;
                }
            }
        }
    }
}
