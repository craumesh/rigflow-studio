package com.ownProject.rigflow.editor.autorig;

import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.physics.SpringPhysicsConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parametric auto-rig template generator supporting 5 standard 2D & VTuber presets,
 * Korean + English semantic slot-to-bone auto-binding, automatic spring physics chains
 * on hair/ribbon/tail bones, and optional 16-parameter VTuber rig initialization.
 */
public final class AutoRigTemplateEngine {
    public enum Template {
        HUMANOID_GAME_2D,
        VTUBER_BUST_25D,
        VTUBER_FULL_BODY,
        CHIBI_SPRITE,
        QUADRUPED
    }

    public record RigReport(Template template, int bonesCreated, int slotsBound, int physicsChainsAdded, boolean vtuberParamsInitialized) {}

    private AutoRigTemplateEngine() {}

    public static RigReport applyTemplate(
            SkeletonModel skeleton, Template template, float heightPx, boolean bindSlots, boolean attachPhysics) {
        if (skeleton == null || template == null) {
            return new RigReport(template, 0, 0, 0, false);
        }
        float h = Math.max(64.0f, Float.isFinite(heightPx) ? heightPx : 400.0f);
        Map<String, BoneModel> byName = new LinkedHashMap<>();
        for (BoneModel b : skeleton.bones) {
            if (b != null && b.name != null) byName.put(b.name, b);
        }
        int created = 0;
        created += ensureBone(skeleton, byName, "root", null, 0, 0, 0, 0);

        switch (template) {
            case HUMANOID_GAME_2D, VTUBER_FULL_BODY -> {
                created += ensureBone(skeleton, byName, "hips", "root", 0, h * 0.45f, 90, h * 0.1f);
                created += ensureBone(skeleton, byName, "torso", "hips", h * 0.1f, 0, 0, h * 0.2f);
                created += ensureBone(skeleton, byName, "neck", "torso", h * 0.2f, 0, 0, h * 0.06f);
                created += ensureBone(skeleton, byName, "head", "neck", h * 0.06f, 0, 0, h * 0.18f);
                created += ensureBone(skeleton, byName, "eye_L", "head", h * 0.09f, h * 0.04f, 0, h * 0.02f);
                created += ensureBone(skeleton, byName, "eye_R", "head", h * 0.09f, -h * 0.04f, 0, h * 0.02f);
                created += ensureBone(skeleton, byName, "mouth", "head", h * 0.04f, 0, 0, h * 0.02f);
                created += ensureBone(skeleton, byName, "hair_front", "head", h * 0.14f, 0, 180, h * 0.12f);
                created += ensureBone(skeleton, byName, "hair_back", "head", h * 0.12f, 0, 180, h * 0.22f);
                created += ensureBone(skeleton, byName, "arm_L_upper", "torso", h * 0.18f, h * 0.09f, 165, h * 0.16f);
                created += ensureBone(skeleton, byName, "arm_L_lower", "arm_L_upper", h * 0.16f, 0, 10, h * 0.14f);
                created += ensureBone(skeleton, byName, "arm_R_upper", "torso", h * 0.18f, -h * 0.09f, -165, h * 0.16f);
                created += ensureBone(skeleton, byName, "arm_R_lower", "arm_R_upper", h * 0.16f, 0, -10, h * 0.14f);
                created += ensureBone(skeleton, byName, "leg_L_upper", "hips", 0, h * 0.06f, 180, h * 0.22f);
                created += ensureBone(skeleton, byName, "leg_L_lower", "leg_L_upper", h * 0.22f, 0, 0, h * 0.22f);
                created += ensureBone(skeleton, byName, "leg_R_upper", "hips", 0, -h * 0.06f, 180, h * 0.22f);
                created += ensureBone(skeleton, byName, "leg_R_lower", "leg_R_upper", h * 0.22f, 0, 0, h * 0.22f);
            }
            case VTUBER_BUST_25D -> {
                created += ensureBone(skeleton, byName, "torso", "root", 0, h * 0.25f, 90, h * 0.3f);
                created += ensureBone(skeleton, byName, "neck", "torso", h * 0.3f, 0, 0, h * 0.08f);
                created += ensureBone(skeleton, byName, "head", "neck", h * 0.08f, 0, 0, h * 0.32f);
                created += ensureBone(skeleton, byName, "eye_L", "head", h * 0.16f, h * 0.07f, 0, h * 0.03f);
                created += ensureBone(skeleton, byName, "eye_R", "head", h * 0.16f, -h * 0.07f, 0, h * 0.03f);
                created += ensureBone(skeleton, byName, "brow_L", "head", h * 0.21f, h * 0.07f, 0, h * 0.02f);
                created += ensureBone(skeleton, byName, "brow_R", "head", h * 0.21f, -h * 0.07f, 0, h * 0.02f);
                created += ensureBone(skeleton, byName, "mouth", "head", h * 0.08f, 0, 0, h * 0.03f);
                created += ensureBone(skeleton, byName, "hair_front", "head", h * 0.28f, 0, 180, h * 0.2f);
                created += ensureBone(skeleton, byName, "hair_side_L", "head", h * 0.22f, h * 0.12f, 180, h * 0.25f);
                created += ensureBone(skeleton, byName, "hair_side_R", "head", h * 0.22f, -h * 0.12f, 180, h * 0.25f);
                created += ensureBone(skeleton, byName, "hair_back", "head", h * 0.24f, 0, 180, h * 0.36f);
            }
            case CHIBI_SPRITE -> {
                created += ensureBone(skeleton, byName, "torso", "root", 0, h * 0.3f, 90, h * 0.25f);
                created += ensureBone(skeleton, byName, "head", "torso", h * 0.25f, 0, 0, h * 0.42f);
                created += ensureBone(skeleton, byName, "arm_L_upper", "torso", h * 0.18f, h * 0.12f, 145, h * 0.16f);
                created += ensureBone(skeleton, byName, "arm_R_upper", "torso", h * 0.18f, -h * 0.12f, -145, h * 0.16f);
                created += ensureBone(skeleton, byName, "leg_L_upper", "torso", 0, h * 0.08f, 180, h * 0.18f);
                created += ensureBone(skeleton, byName, "leg_R_upper", "torso", 0, -h * 0.08f, 180, h * 0.18f);
            }
            case QUADRUPED -> {
                created += ensureBone(skeleton, byName, "torso", "root", 0, h * 0.5f, 0, h * 0.6f);
                created += ensureBone(skeleton, byName, "neck", "torso", h * 0.6f, 0, 50, h * 0.2f);
                created += ensureBone(skeleton, byName, "head", "neck", h * 0.2f, 0, -30, h * 0.2f);
                created += ensureBone(skeleton, byName, "tail_1", "torso", 0, 0, 150, h * 0.2f);
                created += ensureBone(skeleton, byName, "tail_2", "tail_1", h * 0.2f, 0, 15, h * 0.2f);
                created += ensureBone(skeleton, byName, "leg_FL", "torso", h * 0.5f, 0, -90, h * 0.4f);
                created += ensureBone(skeleton, byName, "leg_FR", "torso", h * 0.45f, 0, -90, h * 0.4f);
                created += ensureBone(skeleton, byName, "leg_BL", "torso", h * 0.1f, 0, -90, h * 0.4f);
                created += ensureBone(skeleton, byName, "leg_BR", "torso", h * 0.05f, 0, -90, h * 0.4f);
            }
        }

        int bound = 0;
        if (bindSlots && skeleton.slots != null) {
            for (SlotModel slot : skeleton.slots) {
                if (slot == null || slot.name == null) continue;
                String targetBone = matchSemanticBoneName(slot.name);
                BoneModel bm = targetBone != null ? byName.get(targetBone) : null;
                if (bm != null) {
                    slot.bone = bm;
                    bound++;
                }
            }
        }

        int chains = 0;
        if (attachPhysics) {
            String skName = skeleton.name == null ? "skeleton" : skeleton.name;
            if (byName.containsKey("hair_front")) {
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        skName + "_hair_front", "Hair Front", skName,
                        List.of("hair_front"), SpringPhysicsConfig.Preset.HAIR_SILKY));
                chains++;
            }
            if (byName.containsKey("hair_back")) {
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        skName + "_hair_back", "Hair Back", skName,
                        List.of("hair_back"), SpringPhysicsConfig.Preset.HAIR_BOUNCY));
                chains++;
            }
            if (byName.containsKey("tail_1") && byName.containsKey("tail_2")) {
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        skName + "_tail", "Tail", skName,
                        List.of("tail_1", "tail_2"), SpringPhysicsConfig.Preset.TAIL_HEAVY));
                chains++;
            }
        }

        boolean vtuberInit = false;
        if (template == Template.VTUBER_BUST_25D || template == Template.VTUBER_FULL_BODY) {
            PuppetRigManager.initializeStandardVtuberRig();
            vtuberInit = true;
        }
        return new RigReport(template, created, bound, chains, vtuberInit);
    }

    /** Matches English and Korean layer/slot names to canonical template bone names. */
    public static String matchSemanticBoneName(String rawName) {
        if (rawName == null || rawName.isBlank()) return null;
        String n = rawName.toLowerCase(Locale.ROOT);
        if (containsAny(n, "hair_front", "bangs", "앞머리")) return "hair_front";
        if (containsAny(n, "hair_side_l", "side_hair_l", "왼쪽옆머리")) return "hair_side_L";
        if (containsAny(n, "hair_side_r", "side_hair_r", "오른쪽옆머리")) return "hair_side_R";
        if (containsAny(n, "hair_back", "back_hair", "뒷머리", "hair", "머리칼")) return "hair_back";
        if (containsAny(n, "brow_l", "eyebrow_l", "왼쪽눈썹", "왼눈썹")) return "brow_L";
        if (containsAny(n, "brow_r", "eyebrow_r", "오른쪽눈썹", "오른눈썹")) return "brow_R";
        if (containsAny(n, "eye_l", "left_eye", "왼눈", "왼쪽눈")) return "eye_L";
        if (containsAny(n, "eye_r", "right_eye", "오른눈", "오른쪽눈", "eye", "눈")) return "eye_R";
        if (containsAny(n, "mouth", "lip", "입술", "입")) return "mouth";
        if (containsAny(n, "head", "face", "머리", "얼굴")) return "head";
        if (containsAny(n, "neck", "목")) return "neck";
        if (containsAny(n, "arm_l", "left_arm", "왼팔", "왼쪽팔")) return "arm_L_upper";
        if (containsAny(n, "arm_r", "right_arm", "오른팔", "오른쪽팔", "arm", "팔")) return "arm_R_upper";
        if (containsAny(n, "leg_l", "left_leg", "왼다리", "왼쪽다리")) return "leg_L_upper";
        if (containsAny(n, "leg_r", "right_leg", "오른다리", "오른쪽다리", "leg", "다리")) return "leg_R_upper";
        if (containsAny(n, "tail", "꼬리")) return "tail_1";
        if (containsAny(n, "hip", "pelvis", "골반", "허리")) return "hips";
        if (containsAny(n, "torso", "body", "chest", "몸통", "상체", "가슴")) return "torso";
        return null;
    }

    private static boolean containsAny(String s, String... tokens) {
        for (String t : tokens) {
            if (s.contains(t)) return true;
        }
        return false;
    }

    private static int ensureBone(
            SkeletonModel sk, Map<String, BoneModel> byName,
            String name, String parentName, float x, float y, float rot, float length) {
        if (byName.containsKey(name)) return 0;
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.transformMode = com.ownProject.rigflow.editor.runtime.constraint.TransformMode.normal;
        b.parent = parentName != null ? byName.get(parentName) : null;
        b.setupX = x;
        b.setupY = y;
        b.setupRotation = rot;
        b.length = length;
        sk.bones.add(b);
        byName.put(name, b);
        return 1;
    }
}
