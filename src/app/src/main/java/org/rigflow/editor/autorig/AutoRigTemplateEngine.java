package org.rigflow.editor.autorig;

import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.PuppetRigManager;
import java.util.ArrayList;
import java.util.Collections;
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

    /** 2D affine world transform for a bone in RigFlow's Y-up right-handed coordinate space. */
    public record BoneWorldTransform(
            float a, float b, float c, float d,
            float worldX, float worldY,
            float worldRotation,
            float worldScaleX, float worldScaleY) {
        public static final BoneWorldTransform IDENTITY =
                new BoneWorldTransform(1.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f);

        public float localToWorldX(float lx, float ly) {
            return a * lx + b * ly + worldX;
        }

        public float localToWorldY(float lx, float ly) {
            return c * lx + d * ly + worldY;
        }

        public float[] worldToLocal(float wx, float wy) {
            float dx = wx - worldX;
            float dy = wy - worldY;
            float det = a * d - b * c;
            if (Math.abs(det) < 1.0e-6f) {
                return new float[] { dx, dy };
            }
            return new float[] {
                    (d * dx - b * dy) / det,
                    (-c * dx + a * dy) / det
            };
        }
    }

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
                    rebindSlotPreservingWorldTransform(slot, bm);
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
        if (containsAny(n, "hair_front", "front_hair", "bangs", "앞머리")) return "hair_front";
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
        b.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
        b.parent = parentName != null ? byName.get(parentName) : null;
        b.setupX = x;
        b.setupY = y;
        b.setupRotation = rot;
        b.animateX = x;
        b.animateY = y;
        b.animateRotation = rot;
        b.length = length;
        b.index = sk.bones.size;
        sk.bones.add(b);
        byName.put(name, b);
        return 1;
    }

    /** Computes full 2D forward-kinematics world transform from root down to {@code bone}. */
    public static BoneWorldTransform computeWorldTransform(BoneModel bone, boolean useAnimatePose) {
        if (bone == null) {
            return BoneWorldTransform.IDENTITY;
        }
        List<BoneModel> chain = new ArrayList<>(16);
        BoneModel cur = bone;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            chain.add(cur);
            cur = cur.parent;
        }
        Collections.reverse(chain);

        float pa = 1.0f, pb = 0.0f, pc = 0.0f, pd = 1.0f;
        float pwx = 0.0f, pwy = 0.0f;
        float pRot = 0.0f;
        float pSx = 1.0f, pSy = 1.0f;

        for (BoneModel node : chain) {
            boolean animActive = useAnimatePose && (
                    node.animateX != 0.0f || node.animateY != 0.0f || node.animateRotation != 0.0f
                            || node.animateScaleX != 1.0f || node.animateScaleY != 1.0f);
            float lx = animActive ? node.animateX : node.setupX;
            float ly = animActive ? node.animateY : node.setupY;
            float lrot = animActive ? node.animateRotation : node.setupRotation;
            float lsx = animActive
                    ? (node.animateScaleX == 0.0f ? 1.0f : node.animateScaleX)
                    : (node.setupScaleX == 0.0f ? 1.0f : node.setupScaleX);
            float lsy = animActive
                    ? (node.animateScaleY == 0.0f ? 1.0f : node.animateScaleY)
                    : (node.setupScaleY == 0.0f ? 1.0f : node.setupScaleY);

            float nwx = pa * lx + pb * ly + pwx;
            float nwy = pc * lx + pd * ly + pwy;

            double rad = Math.toRadians(lrot);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float la = cos * lsx;
            float lb = -sin * lsy;
            float lc = sin * lsx;
            float ld = cos * lsy;

            float na = pa * la + pb * lc;
            float nb = pa * lb + pb * ld;
            float nc = pc * la + pd * lc;
            float nd = pc * lb + pd * ld;

            pa = na; pb = nb; pc = nc; pd = nd;
            pwx = nwx; pwy = nwy;
            pRot += lrot;
            pSx *= lsx;
            pSy *= lsy;
        }
        return new BoneWorldTransform(pa, pb, pc, pd, pwx, pwy, pRot, pSx, pSy);
    }

    /**
     * Rebinds {@code slot} to {@code targetBone} while converting its active attachment's
     * local transform/vertices from the previous bone's space into {@code targetBone}'s local space
     * so visual world placement is preserved seamlessly.
     */
    public static void rebindSlotPreservingWorldTransform(SlotModel slot, BoneModel targetBone) {
        if (slot == null || targetBone == null) {
            return;
        }
        BoneModel oldBone = slot.bone;
        if (oldBone == targetBone) {
            return;
        }
        AttachmentModel att = slot.activeAttachment;
        if (att != null) {
            BoneWorldTransform oldTf = computeWorldTransform(oldBone, false);
            BoneWorldTransform newTf = computeWorldTransform(targetBone, false);
            if (att instanceof RegionAttachmentModel reg) {
                float wx = oldTf.localToWorldX(reg.x, reg.y);
                float wy = oldTf.localToWorldY(reg.x, reg.y);
                float[] local = newTf.worldToLocal(wx, wy);
                reg.x = local[0];
                reg.y = local[1];
                float worldRot = oldTf.worldRotation() + reg.rotation;
                reg.rotation = normalizeAngleDeg(worldRot - newTf.worldRotation());
                if (Math.abs(newTf.worldScaleX()) > 1.0e-4f) {
                    reg.scaleX = (reg.scaleX * oldTf.worldScaleX()) / newTf.worldScaleX();
                }
                if (Math.abs(newTf.worldScaleY()) > 1.0e-4f) {
                    reg.scaleY = (reg.scaleY * oldTf.worldScaleY()) / newTf.worldScaleY();
                }
            } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices != null) {
                for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
                    float wx = oldTf.localToWorldX(mesh.vertices.get(i), mesh.vertices.get(i + 1));
                    float wy = oldTf.localToWorldY(mesh.vertices.get(i), mesh.vertices.get(i + 1));
                    float[] local = newTf.worldToLocal(wx, wy);
                    mesh.vertices.set(i, local[0]);
                    mesh.vertices.set(i + 1, local[1]);
                }
            }
        }
        slot.bone = targetBone;
    }

    private static float normalizeAngleDeg(float deg) {
        float r = deg % 360.0f;
        if (r > 180.0f) r -= 360.0f;
        if (r <= -180.0f) r += 360.0f;
        return r;
    }
}
