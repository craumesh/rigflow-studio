package org.rigflow.editor.puppet;

import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SelectableModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.undo.UndoManager;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Keeps warp deformers and parameter bindings, which refer to skeletons, bones, and slots by name, on renamed items.
 * Undo and redo run it again after they have put the other names back.
 */
public final class RigNameLink extends DeferredAction {
    /** The items with the names that the references had when this last ran. */
    private final Map<SelectableModel, String> linkedNames = new IdentityHashMap<>();

    private RigNameLink() {
        super(true);
    }

    /** Like {@link #follow(Map)} for one item. */
    public static void follow(SelectableModel item, String oldName) {
        Map<SelectableModel, String> one = new IdentityHashMap<>();
        one.put(item, oldName);
        follow(one);
    }

    /**
     * Call after renaming items, within the undo step of the renaming. Pass items renamed together in one call: one
     * may have taken the name another one had.
     *
     * @param oldNames items with their old names; other kinds than skeletons, bones, and slots are ignored
     */
    public static void follow(Map<SelectableModel, String> oldNames) {
        RigNameLink link = new RigNameLink();
        for (Map.Entry<SelectableModel, String> e : oldNames.entrySet()) {
            SelectableModel item = e.getKey();
            if (item instanceof SkeletonModel || item instanceof BoneModel || item instanceof SlotModel) {
                link.linkedNames.put(item, e.getValue());
            }
        }
        if (link.linkedNames.isEmpty()) return;
        link.execute();
        UndoManager.record(link);
    }

    @Override
    public void execute() {
        Map<String, String> skeletons = new HashMap<>();
        Map<SkeletonModel, Map<String, String>> bones = new IdentityHashMap<>();
        Map<SkeletonModel, Map<String, String>> slots = new IdentityHashMap<>();
        for (Map.Entry<SelectableModel, String> e : this.linkedNames.entrySet()) {
            SelectableModel item = e.getKey();
            SkeletonModel skeleton = item.getActiveSkeleton();
            String old = e.getValue();
            String name = item.getItemName();
            if (name.equals(old)) continue;
            ProjectSidecarStore.claimFor(skeleton.project);
            if (item instanceof SkeletonModel) skeletons.put(old, name);
            else (item instanceof BoneModel ? bones : slots).computeIfAbsent(skeleton, k -> new HashMap<>()).put(old, name);
            e.setValue(name);
        }
        for (WarpDeformer d : WarpDeformerManager.all()) {
            d.skeletonName = skeletons.getOrDefault(d.skeletonName, d.skeletonName);
        }
        bones.forEach((skeleton, names) -> {
            for (WarpDeformer d : WarpDeformerManager.forSkeleton(skeleton.name)) {
                if (d.anchorBone != null) d.anchorBone = names.getOrDefault(d.anchorBone, d.anchorBone);
            }
            retarget(skeleton, ParameterBinding.TargetKind.BONE, names);
        });
        slots.forEach((skeleton, names) -> {
            for (WarpDeformer d : WarpDeformerManager.forSkeleton(skeleton.name)) {
                d.targetSlotNames.replaceAll(s -> names.getOrDefault(s, s));
            }
            retarget(skeleton, ParameterBinding.TargetKind.SLOT_OPACITY, names);
            retarget(skeleton, ParameterBinding.TargetKind.MESH_VERTICES, names);
            retarget(skeleton, ParameterBinding.TargetKind.SLOT_DRAW_ORDER, names);
        });
    }

    /**
     * Bindings do not say which skeleton they mean, so they stay when another one has a bone or slot of the old name.
     * The skeleton of a head turn's tilt is known.
     */
    private static void retarget(SkeletonModel skeleton, ParameterBinding.TargetKind kind, Map<String, String> names) {
        PuppetRigManager.retargetBindings(kind, names, b -> {
            String owner = PuppetRigManager.skeletonOfTilt(b);
            if (owner != null) return owner.equals(skeleton.name);
            for (SkeletonModel other : skeleton.project.skeletons) {
                if (other != skeleton && (kind == ParameterBinding.TargetKind.BONE
                        ? other.findBone(b.targetId) != null : other.findSlot(b.targetId) != null)) return false;
            }
            return true;
        });
    }
}
