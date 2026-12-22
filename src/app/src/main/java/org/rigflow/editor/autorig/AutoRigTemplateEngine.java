package org.rigflow.editor.autorig;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.HeadParts;
import org.rigflow.editor.puppet.LayerNames;
import org.rigflow.editor.puppet.PuppetRigManager;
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

    /** Share of the height that the face takes in {@link Template#VTUBER_BUST_25D}. */
    private static final float BUST_FACE_HEIGHT = 0.32f;

    private AutoRigTemplateEngine() {}

    /**
     * Adds the bones of a template that the skeleton does not have yet and, with {@code bindSlots}, moves slots to
     * the bones their names ask for. The art stays where it is in the setup pose; the animate pose is reset to it.
     *
     * @param heightPx height of the figure; {@link Template#VTUBER_BUST_25D} takes it from the face art instead when
     *                 there is a slot that shows one
     */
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
                HeadParts head = HeadParts.find(skeleton);
                if (head != null) {
                    created += placeBustOnArt(skeleton, byName, head.faceBox());
                    break;
                }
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
                if (slot != null && slot.bone == null) slot.bone = byName.get("root");
            }
            skeleton.setToSetupPose();
            // changeBone reads the runtime bones, which know neither the new bones nor the setup pose yet.
            // Only the editor can update them: in the runtime SDK a skeleton has no slots here.
            if (skeleton.slots.notEmpty()) skeleton.updateWorldTransform();
            for (SlotModel slot : skeleton.slots) {
                if (slot == null || slot.name == null) continue;
                String targetBone = matchSemanticBoneName(slot.name);
                BoneModel bm = targetBone != null ? byName.get(targetBone) : null;
                if (bm != null) {
                    if (slot.bone != bm) slot.changeBone(bm);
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

    /** The bones of {@link Template#VTUBER_BUST_25D}, each at the art it will carry. */
    private static int placeBustOnArt(SkeletonModel skeleton, Map<String, BoneModel> byName, HeadParts.Box face) {
        Map<String, HeadParts.Box> art = new LinkedHashMap<>();
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        for (SlotModel slot : skeleton.slots) {
            String bone = matchSemanticBoneName(slot.name);
            HeadParts.Box box = bone == null ? null : HeadParts.artBox(world, slot);
            if (box != null) art.merge(bone, box, HeadParts.Box::union);
        }
        float h = face.height() / BUST_FACE_HEIGHT;
        float x = face.centerX();
        float chin = face.minY();
        HeadParts.Box neck = art.get("neck");
        float neckX = neck == null ? x : neck.centerX();
        float neckY = neck == null ? chin - h * 0.08f : Math.min(neck.minY(), chin);
        int created = 0;
        created += ensureBoneAt(skeleton, byName, "torso", "root", neckX, neckY - h * 0.3f, 90, h * 0.3f);
        created += ensureBoneAt(skeleton, byName, "neck", "torso", neckX, neckY, 90, Math.max(1.0f, chin - neckY));
        created += ensureBoneAt(skeleton, byName, "head", "neck", x, chin, 90, face.height());
        created += ensureBoneOn(skeleton, byName, "eye_L", art, x - h * 0.07f, chin + h * 0.16f, h * 0.03f);
        created += ensureBoneOn(skeleton, byName, "eye_R", art, x + h * 0.07f, chin + h * 0.16f, h * 0.03f);
        created += ensureBoneOn(skeleton, byName, "brow_L", art, x - h * 0.07f, chin + h * 0.21f, h * 0.02f);
        created += ensureBoneOn(skeleton, byName, "brow_R", art, x + h * 0.07f, chin + h * 0.21f, h * 0.02f);
        created += ensureBoneOn(skeleton, byName, "mouth", art, x, chin + h * 0.08f, h * 0.03f);
        created += ensureHairBone(skeleton, byName, "hair_front", art, x, chin + h * 0.28f, h * 0.2f);
        created += ensureHairBone(skeleton, byName, "hair_side_L", art, x - h * 0.12f, chin + h * 0.22f, h * 0.25f);
        created += ensureHairBone(skeleton, byName, "hair_side_R", art, x + h * 0.12f, chin + h * 0.22f, h * 0.25f);
        created += ensureHairBone(skeleton, byName, "hair_back", art, x, chin + h * 0.24f, h * 0.36f);
        return created;
    }

    /** A bone in the center of its art, or at the given place without art. */
    private static int ensureBoneOn(SkeletonModel sk, Map<String, BoneModel> byName, String name,
            Map<String, HeadParts.Box> art, float worldX, float worldY, float length) {
        HeadParts.Box box = art.get(name);
        return box == null ? ensureBoneAt(sk, byName, name, "head", worldX, worldY, 90, length)
                : ensureBoneAt(sk, byName, name, "head", box.centerX(), box.centerY(), 90, length);
    }

    /** A bone that hangs from the top of its art, or from the given place without art. */
    private static int ensureHairBone(SkeletonModel sk, Map<String, BoneModel> byName, String name,
            Map<String, HeadParts.Box> art, float worldX, float worldY, float length) {
        HeadParts.Box box = art.get(name);
        return box == null ? ensureBoneAt(sk, byName, name, "head", worldX, worldY, -90, length)
                : ensureBoneAt(sk, byName, name, "head", box.centerX(), box.maxY(), -90, box.height());
    }

    /** Matches English and Korean layer/slot names to canonical template bone names. */
    public static String matchSemanticBoneName(String rawName) {
        if (rawName == null || rawName.isBlank()) return null;
        // "왼쪽 눈썹" and "왼쪽_눈썹" are the "왼쪽눈썹" below.
        String n = rawName.toLowerCase(Locale.ROOT).replaceAll("(?<=[가-힣])[\\s_-]+(?=[가-힣])", "");
        if (containsAny(n, "hair_front", "bangs", "앞머리")) return "hair_front";
        if (containsAny(n, "hair_side_l", "side_hair_l", "왼쪽옆머리")) return "hair_side_L";
        if (containsAny(n, "hair_side_r", "side_hair_r", "오른쪽옆머리")) return "hair_side_R";
        if (containsAny(n, "hair_back", "back_hair", "뒷머리", "hair", "머리칼")) return "hair_back";
        if (containsAny(n, "brow_l", "eyebrow_l", "왼쪽눈썹", "왼눈썹")) return "brow_L";
        if (containsAny(n, "brow_r", "eyebrow_r", "오른쪽눈썹", "오른눈썹")) return "brow_R";
        if (containsAny(n, "eyelash", "iris", "pupil", "sclera", "eye_white", "eyewhite", "속눈썹", "눈동자", "흰자")) {
            return LayerNames.isLeft(rawName) ? "eye_L" : "eye_R";
        }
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
        // Short words that are also parts of others, such as 코 in 코트, count only as whole words.
        for (String word : List.of("ear", "nose", "cheek", "귀", "코", "볼")) {
            if (LayerNames.containsWord(rawName, word)) return "head";
        }
        return null;
    }

    private static boolean containsAny(String s, String... tokens) {
        for (String t : tokens) {
            if (s.contains(t)) return true;
        }
        return false;
    }

    /** Like {@link #ensureBone}, with the place and rotation in world space. */
    private static int ensureBoneAt(
            SkeletonModel sk, Map<String, BoneModel> byName,
            String name, String parentName, float worldX, float worldY, float worldRotation, float length) {
        if (byName.containsKey(name)) return 0;
        float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(byName.get(parentName));
        float det = m[0] * m[3] - m[1] * m[2];
        float dx = worldX - m[4];
        float dy = worldY - m[5];
        float rotation = worldRotation - (float) Math.toDegrees(Math.atan2(m[2], m[0]));
        return ensureBone(sk, byName, name, parentName, (dx * m[3] - dy * m[1]) / det, (dy * m[0] - dx * m[2]) / det,
                EditorGlobals.normalizeAngle(rotation), length);
    }

    private static int ensureBone(
            SkeletonModel sk, Map<String, BoneModel> byName,
            String name, String parentName, float x, float y, float rot, float length) {
        if (byName.containsKey(name)) return 0;
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
        b.parent = parentName != null ? byName.get(parentName) : null;
        b.setupX = x;
        b.setupY = y;
        b.setupRotation = rot;
        b.animateX = x;
        b.animateY = y;
        b.animateRotation = rot;
        b.length = length;
        sk.bones.add(b);
        byName.put(name, b);
        return 1;
    }
}
