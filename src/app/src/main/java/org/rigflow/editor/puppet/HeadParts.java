package org.rigflow.editor.puppet;

import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sorts the slots of a skeleton into the parts of a head, reading the setup pose and changing nothing.
 *
 * <p>What a slot shows is decided by the first of these that says something: the caller, the slot's name, the
 * nearest folder (a bone, after a PSD import) with a telling name, and where the art lies. Left and right always come
 * from the position, never from the name: artists disagree about whose left it is.
 */
public final class HeadParts {
    /** Axis-aligned world bounds of art in the setup pose, y up. */
    public record Box(float minX, float minY, float maxX, float maxY) {
        public float width() {
            return this.maxX - this.minX;
        }

        public float height() {
            return this.maxY - this.minY;
        }

        public float centerX() {
            return (this.minX + this.maxX) * 0.5f;
        }

        public float centerY() {
            return (this.minY + this.maxY) * 0.5f;
        }

        float area() {
            return this.width() * this.height();
        }

        boolean contains(float x, float y) {
            return x > this.minX && x < this.maxX && y > this.minY && y < this.maxY;
        }

        public Box union(Box o) {
            return new Box(Math.min(this.minX, o.minX), Math.min(this.minY, o.minY),
                    Math.max(this.maxX, o.maxX), Math.max(this.maxY, o.maxY));
        }

        /** Null when they do not overlap. */
        Box intersect(Box o) {
            Box b = new Box(Math.max(this.minX, o.minX), Math.max(this.minY, o.minY), Math.min(this.maxX, o.maxX), Math.min(this.maxY, o.maxY));
            return b.width() <= 0.0f || b.height() <= 0.0f ? null : b;
        }

        /** Share of this box that the other one covers. */
        float coveredBy(Box o) {
            float w = Math.min(this.maxX, o.maxX) - Math.max(this.minX, o.minX);
            float h = Math.min(this.maxY, o.maxY) - Math.max(this.minY, o.minY);
            return w <= 0.0f || h <= 0.0f || this.area() <= 0.0f ? 0.0f : w * h / this.area();
        }
    }

    /**
     * Slots that bend together on one lattice.
     *
     * @param key       unique within the head, for example {@code eye_L}
     * @param ornament  ornaments on the hair: they take their depth from {@code role} but keep their shape
     * @param part      the group for the depth model
     */
    public record Group(String key, HeadDepthModel.Role role, boolean ornament, List<SlotModel> slots, Box box, HeadDepthModel.Part part) {}

    /**
     * What a name says. HAIR is hair without front or back, HEAD belongs to the head but does not say where, and
     * ORNAMENT is a thing on the head or on the clothes.
     */
    private enum Kind { ROLE, HAIR, HEAD, ORNAMENT, NOT_HEAD, UNKNOWN }

    private record Named(Kind kind, HeadDepthModel.Role role) {
        static final Named UNKNOWN = new Named(Kind.UNKNOWN, null);
        static final Named HAIR = new Named(Kind.HAIR, null);
        static final Named HEAD = new Named(Kind.HEAD, null);
        static final Named ORNAMENT = new Named(Kind.ORNAMENT, null);
        static final Named NOT_HEAD = new Named(Kind.NOT_HEAD, null);

        static Named of(HeadDepthModel.Role role) {
            return new Named(Kind.ROLE, role);
        }

        /** Part of the head above the neck. */
        boolean inHead() {
            return switch (this.kind) {
                case HAIR, HEAD -> true;
                case ROLE -> this.role != HeadDepthModel.Role.NECK;
                default -> false;
            };
        }
    }

    private final SlotModel face;
    private final Box faceBox;
    private final List<Group> groups;
    private final List<SlotModel> still;
    private final List<String> notes;

    private HeadParts(SlotModel face, Box faceBox, List<Group> groups, List<SlotModel> still, List<String> notes) {
        this.face = face;
        this.faceBox = faceBox;
        this.groups = List.copyOf(groups);
        this.still = List.copyOf(still);
        this.notes = List.copyOf(notes);
    }

    public SlotModel face() {
        return this.face;
    }

    public Box faceBox() {
        return this.faceBox;
    }

    public List<Group> groups() {
        return this.groups;
    }

    /** Slots with art that is no part of the head: clothes, the backdrop. */
    List<SlotModel> still() {
        return this.still;
    }

    /** What the user should know: guesses, and art that stays still. */
    public List<String> notes() {
        return this.notes;
    }

    /** The slots of the neck, or of everything above it. */
    List<SlotModel> slots(boolean neck) {
        List<SlotModel> out = new ArrayList<>();
        for (Group g : this.groups) {
            if ((g.role() == HeadDepthModel.Role.NECK) == neck) out.addAll(g.slots());
        }
        return out;
    }

    /** Null when no slot shows a face. */
    public static HeadParts find(SkeletonModel skeleton) {
        return find(skeleton, Map.of());
    }

    /**
     * @param roles slot name to role, for art whose name or place misleads: a {@link HeadDepthModel.Role} in any case,
     *              "ornament" for a thing that keeps its shape, or "none" for art that must stay still
     */
    public static HeadParts find(SkeletonModel skeleton, Map<String, String> roles) {
        Map<SlotModel, Box> boxes = new IdentityHashMap<>();
        Map<SlotModel, Named> kinds = new IdentityHashMap<>();
        List<SlotModel> art = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        for (SlotModel slot : BoneWorldMatrix.slotsBackToFront(skeleton)) {
            if (slot.activeAttachment != null && slot.activeAttachment.slot != slot) {
                notes.add("'" + slot.name + "' shows an image that is not registered with the skeleton and stays still");
                continue;
            }
            Box box = artBox(world, slot);
            if (box == null) continue;
            art.add(slot);
            boxes.put(slot, box);
            String role = roles.get(slot.name);
            kinds.put(slot, role == null ? classify(slot.name) : parseRole(slot.name, role));
        }
        for (String name : roles.keySet()) {
            if (skeleton.findSlot(name) == null) throw new IllegalArgumentException("roles: there is no slot '" + name + "'");
        }
        SlotModel face = findFace(art, boxes, kinds, roles);
        return face == null ? null : new Sorter(art, boxes, kinds, roles, face, notes).sort();
    }

    /** True for the name of a folder that holds the head or a part of it above the neck. */
    static boolean isHeadFolder(String name) {
        return classify(name).inHead();
    }

    /** True for the name of a folder that holds the neck, the body, or clothes. */
    static boolean isBodyFolder(String name) {
        Named named = classify(name);
        return named.kind() == Kind.NOT_HEAD || named.role() == HeadDepthModel.Role.NECK;
    }

    private static Named parseRole(String slot, String role) {
        String name = role.trim().toUpperCase(Locale.ROOT);
        if (name.equals("NONE")) return Named.NOT_HEAD;
        if (name.equals("ORNAMENT")) return Named.ORNAMENT;
        for (HeadDepthModel.Role r : HeadDepthModel.Role.values()) {
            if (r.name().equals(name)) return Named.of(r);
        }
        throw new IllegalArgumentException("roles: '" + role + "' for slot '" + slot + "' is not one of none, ornament, "
                + String.join(", ", Arrays.stream(HeadDepthModel.Role.values()).map(r -> r.name().toLowerCase(Locale.ROOT)).toList()));
    }

    /** World bounds of the image or mesh a slot shows in the setup pose, or null when it shows neither. */
    public static Box artBox(BoneWorldMatrix world, SlotModel slot) {
        AttachmentModel att = slot.activeAttachment;
        float[] pts;
        if (att instanceof RegionAttachmentModel region) {
            pts = world.regionCorners(slot, region);
        } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices.size >= 6) {
            pts = world.meshVertices(slot, mesh);
        } else {
            return null;
        }
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < pts.length; i += 2) {
            minX = Math.min(minX, pts[i]);
            maxX = Math.max(maxX, pts[i]);
            minY = Math.min(minY, pts[i + 1]);
            maxY = Math.max(maxY, pts[i + 1]);
        }
        return new Box(minX, minY, maxX, maxY);
    }

    /** The order matters: "eyelash" has an eye in it, "속눈썹" a brow, "hair_ribbon" hair, "ponytail" a tail, "머리카락" a head. */
    private static Named classify(String name) {
        if (name == null || name.isBlank()) return Named.UNKNOWN;
        String n = name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]+", "");
        if (any(n, "eyelash", "iris", "pupil", "sclera", "eyewhite", "속눈썹", "눈동자", "흰자", "동공")
                || word(name, "lash", "lashes")) return Named.of(HeadDepthModel.Role.EYE);
        if (any(n, "eyebrow", "눈썹") || word(name, "brow", "brows")) return Named.of(HeadDepthModel.Role.BROW);
        // Glasses turn like the eyes behind them, or the eyes would slip out of the frames.
        if (any(n, "glasses", "goggles", "안경", "고글")) return Named.of(HeadDepthModel.Role.EYE);
        if (any(n, "earring", "귀걸이", "귀고리")) return Named.of(HeadDepthModel.Role.EAR);
        if (any(n, "ribbon", "hairpin", "hairclip", "hairband", "headband", "headphone", "headset", "crown", "tiara", "halo",
                "리본", "모자", "머리띠", "머리핀", "머리끈", "왕관", "헤드폰", "헤드셋")
                || word(name, "bow", "hat", "cap", "horn", "horns", "뿔")) return Named.ORNAMENT;
        if (word(name, "chair", "의자")) return Named.NOT_HEAD;
        if (any(n, "hairfront", "fronthair", "bangs", "fringe", "앞머리")) return Named.of(HeadDepthModel.Role.HAIR_FRONT);
        if (any(n, "hairside", "sidehair", "옆머리")) return Named.of(HeadDepthModel.Role.HAIR_SIDE);
        if (any(n, "hairback", "backhair", "뒷머리", "뒤머리")) return Named.of(HeadDepthModel.Role.HAIR_BACK);
        if (any(n, "hair", "ponytail", "pigtail", "twintail", "braid", "머리칼", "머리카락", "포니테일", "트윈테일", "양갈래", "가발")) return Named.HAIR;
        if (any(n, "necktie", "necklace", "choker", "scarf", "collar", "cloth", "dress", "shirt", "skirt", "jacket", "background", "backdrop",
                "넥타이", "목걸이", "목도리", "옷", "의상", "재킷", "자켓", "코트", "셔츠", "치마", "바지", "배경")
                || word(name, "coat", "tie", "bg")) return Named.NOT_HEAD;
        if (any(n, "eye", "눈")) return Named.of(HeadDepthModel.Role.EYE);
        if (any(n, "mouth", "teeth", "tongue", "입", "이빨") || word(name, "lip", "lips", "tooth", "이", "혀")) return Named.of(HeadDepthModel.Role.MOUTH);
        if (word(name, "ear", "ears", "귀")) return Named.of(HeadDepthModel.Role.EAR);
        if (word(name, "nose", "코")) return Named.of(HeadDepthModel.Role.NOSE);
        if (any(n, "face", "cheek", "blush", "얼굴", "볼터치", "홍조") || word(name, "볼")) return Named.of(HeadDepthModel.Role.FACE);
        if (word(name, "neck", "목")) return Named.of(HeadDepthModel.Role.NECK);
        if (any(n, "torso", "body", "chest", "shoulder", "pelvis", "몸", "상체", "하체", "가슴", "어깨", "골반", "허리", "다리", "꼬리")
                || word(name, "arm", "arms", "hand", "hands", "leg", "legs", "foot", "feet", "hip", "hips", "tail", "팔", "손", "발")) return Named.NOT_HEAD;
        if (any(n, "accessor", "ornament", "장식", "액세서리", "악세사리")) return Named.ORNAMENT;
        if (any(n, "head", "머리")) return Named.HEAD;
        return Named.UNKNOWN;
    }

    private static boolean any(String s, String... parts) {
        for (String p : parts) {
            if (s.contains(p)) return true;
        }
        return false;
    }

    private static boolean word(String name, String... words) {
        for (String w : words) {
            if (LayerNames.containsWord(name, w)) return true;
        }
        return false;
    }

    /** The nearest ancestor whose name says what is in it. The root is not a folder. */
    private static BoneModel tellingFolder(BoneModel bone) {
        int guard = 0;
        for (BoneModel b = bone; b != null && b.parent != null && guard++ < 256; b = b.parent) {
            if (classify(b.name).kind() != Kind.UNKNOWN) return b;
        }
        return null;
    }

    /**
     * The largest art of the best kind there is: a role from the caller, a face or an English "head", a Korean "머리"
     * (which is just as often the hair), and art without a telling name in a folder of the face.
     */
    private static SlotModel findFace(List<SlotModel> art, Map<SlotModel, Box> boxes, Map<SlotModel, Named> kinds, Map<String, String> roles) {
        SlotModel best = null;
        int bestRank = 0;
        float bestArea = 0.0f;
        for (SlotModel slot : art) {
            Named named = kinds.get(slot);
            String lower = slot.name.toLowerCase(Locale.ROOT);
            int rank = 0;
            if (roles.containsKey(slot.name)) {
                if (named.role() == HeadDepthModel.Role.FACE) rank = 4;
            } else if (named.role() == HeadDepthModel.Role.FACE && any(lower, "face", "얼굴")
                    || named.kind() == Kind.HEAD && word(slot.name, "head")) {
                rank = 3;
            } else if (word(slot.name, "머리")) {
                rank = 2;
            } else if (named.kind() == Kind.UNKNOWN) {
                BoneModel folder = tellingFolder(slot.bone);
                if (folder != null && classify(folder.name).role() == HeadDepthModel.Role.FACE) rank = 1;
            }
            Box box = boxes.get(slot);
            float area = box.width() * box.height();
            if (rank > bestRank || rank > 0 && rank == bestRank && area > bestArea) {
                best = slot;
                bestRank = rank;
                bestArea = area;
            }
        }
        return best;
    }

    private static final class Sorter {
        /** Art lies on what is under at least this share of it. One of two eyes can never be under half of the glasses. */
        private static final float RESTS_ON = 0.5f;

        private static final class Members {
            HeadDepthModel.Role role;
            final boolean ornament;
            final List<SlotModel> slots = new ArrayList<>();

            Members(HeadDepthModel.Role role, boolean ornament) {
                this.role = role;
                this.ornament = ornament;
            }
        }

        private final List<SlotModel> art;
        private final Map<SlotModel, Box> boxes;
        private final Map<SlotModel, Named> kinds;
        private final Map<String, String> roles;
        private final SlotModel face;
        private final Box faceBox;
        private final int faceIndex;
        private final List<String> notes;
        private final Map<String, Members> groups = new LinkedHashMap<>();
        private final List<Members> ornaments = new ArrayList<>();

        Sorter(List<SlotModel> art, Map<SlotModel, Box> boxes, Map<SlotModel, Named> kinds, Map<String, String> roles,
                SlotModel face, List<String> notes) {
            this.art = art;
            this.boxes = boxes;
            this.kinds = kinds;
            this.roles = roles;
            this.face = face;
            this.faceBox = boxes.get(face);
            this.faceIndex = art.indexOf(face);
            this.notes = notes;
        }

        HeadParts sort() {
            this.group(HeadDepthModel.Role.FACE, "").slots.add(this.face);
            List<SlotModel> loose = new ArrayList<>();
            List<SlotModel> placed = new ArrayList<>();
            for (SlotModel slot : this.art) {
                if (slot == this.face) continue;
                Named named = this.kinds.get(slot);
                BoneModel folder = this.roles.containsKey(slot.name) ? null : tellingFolder(slot.bone);
                Named around = folder == null ? Named.UNKNOWN : classify(folder.name);
                String from = null;
                if (named.kind() == Kind.UNKNOWN && around.kind() != Kind.UNKNOWN) {
                    named = around;
                    from = "folder " + folder.name;
                } else if (named.kind() == Kind.ORNAMENT && around.kind() == Kind.NOT_HEAD) {
                    named = around; // a ribbon in a folder of clothes
                } else if (named.kind() == Kind.HEAD && word(slot.name, "head")) {
                    named = Named.of(HeadDepthModel.Role.FACE);
                } else if (named.kind() == Kind.HEAD && word(slot.name, "머리") && !word(this.face.name, "머리")) {
                    named = Named.HAIR; // next to a face, art named just "머리" is the hair
                } else if (named.role() == HeadDepthModel.Role.EAR && !this.roles.containsKey(slot.name)
                        && this.boxes.get(slot).centerY() > this.faceBox.maxY()) {
                    named = Named.ORNAMENT; // ears of a cat
                }
                this.kinds.put(slot, named);
                switch (named.kind()) {
                    case ROLE -> this.add(slot, named.role(), from);
                    case HAIR -> this.add(slot, this.art.indexOf(slot) < this.faceIndex
                            ? HeadDepthModel.Role.HAIR_BACK : HeadDepthModel.Role.HAIR_FRONT, "the drawing order");
                    case HEAD -> loose.add(slot);
                    case ORNAMENT -> (this.roles.containsKey(slot.name) || around.inHead() ? loose : placed).add(slot);
                    case UNKNOWN -> placed.add(slot);
                    case NOT_HEAD -> {
                    }
                }
            }
            Box head = this.headAboveChin();
            for (SlotModel slot : placed) {
                if (this.liesOnHead(slot, head)) loose.add(slot);
                else this.notes.add("'" + slot.name + "' lies outside the head and stays still");
            }
            Map<SlotModel, String> hosts = new LinkedHashMap<>();
            for (SlotModel slot : loose) hosts.put(slot, this.host(slot));
            for (Map.Entry<SlotModel, String> e : hosts.entrySet()) this.attach(e.getKey(), e.getValue());
            for (int i = 0; i < this.ornaments.size(); i++) this.groups.put("ornament_" + (i + 1), this.ornaments.get(i));

            List<Group> out = new ArrayList<>();
            List<SlotModel> still = new ArrayList<>(this.art);
            for (Map.Entry<String, Members> e : this.groups.entrySet()) {
                Members m = e.getValue();
                out.add(new Group(e.getKey(), m.role, m.ornament, List.copyOf(m.slots), this.bounds(m), this.part(m)));
                still.removeAll(m.slots);
            }
            return new HeadParts(this.face, this.faceBox, out, still, this.notes);
        }

        private HeadDepthModel.Part part(Members m) {
            Box box = this.bounds(m);
            float leftX = box.centerX();
            float rightX = leftX;
            float y = box.centerY();
            if (m.ornament) {
                // The middle of a tall hat is in the air; its depth is that of the hair it touches.
                Members hair = this.groups.get(HeadDepthModel.Role.HAIR_FRONT.name().toLowerCase(Locale.ROOT));
                Box seat = hair == null ? null : box.intersect(this.bounds(hair));
                if (seat != null) {
                    leftX = rightX = seat.centerX();
                    y = seat.centerY();
                }
            } else if ((m.role == HeadDepthModel.Role.EYE || m.role == HeadDepthModel.Role.BROW) && this.spansBothSides(box)) {
                // Both eyes in one image: each half has a center of its own.
                Members left = this.groups.get("eye_L");
                Members right = this.groups.get("eye_R");
                leftX = left != null ? this.bounds(left).centerX() : (this.faceBox.centerX() + box.minX()) * 0.5f;
                rightX = right != null ? this.bounds(right).centerX() : (this.faceBox.centerX() + box.maxX()) * 0.5f;
                if (m.role == HeadDepthModel.Role.EYE && left != null && right != null) {
                    y = (this.bounds(left).centerY() + this.bounds(right).centerY()) * 0.5f;
                }
            }
            return new HeadDepthModel.Part(m.role, m.ornament, box.minY(), box.maxY(), leftX, rightX, y);
        }

        private Box bounds(Members m) {
            Box box = this.boxes.get(m.slots.getFirst());
            for (SlotModel slot : m.slots) box = box.union(this.boxes.get(slot));
            return box;
        }

        private Members group(HeadDepthModel.Role role, String side) {
            String key = role.name().toLowerCase(Locale.ROOT) + (side.isEmpty() ? "" : "_" + side);
            return this.groups.computeIfAbsent(key, k -> new Members(role, false));
        }

        private void add(SlotModel slot, HeadDepthModel.Role role, String from) {
            String side = "";
            Box box = this.boxes.get(slot);
            boolean paired = switch (role) {
                case EYE, BROW, EAR, HAIR_SIDE -> true;
                default -> false;
            };
            if (paired) {
                if (!this.spansBothSides(box)) side = box.centerX() < this.faceBox.centerX() ? "L" : "R";
            }
            this.group(role, side).slots.add(slot);
            if (from != null) {
                this.notes.add("'" + slot.name + "' is taken as " + role.name().toLowerCase(Locale.ROOT) + " because of " + from);
            }
        }

        private boolean spansBothSides(Box box) {
            float centerX = this.faceBox.centerX();
            return box.width() > this.faceBox.width() * 0.5f && box.minX() < centerX && box.maxX() > centerX;
        }

        /** Bounds of the known head parts, cut off at the chin so that long hair does not reach down to the clothes. */
        private Box headAboveChin() {
            Box out = this.faceBox;
            for (Members m : this.groups.values()) {
                if (m.role != HeadDepthModel.Role.NECK) out = out.union(this.bounds(m));
            }
            return new Box(out.minX(), this.faceBox.minY(), out.maxX(), out.maxY());
        }

        /** Hats and bows may be larger than the head, but unlike clothes and backdrops they end near the chin. */
        private boolean liesOnHead(SlotModel slot, Box head) {
            Box box = this.boxes.get(slot);
            return box.centerY() > this.faceBox.minY()
                    && box.minY() >= this.faceBox.minY() - 0.25f * this.faceBox.height()
                    && box.coveredBy(head) > 0.0f;
        }

        /**
         * The group the art lies on: the last one drawn below it that is under half of it or more. Without one, the
         * group that covers most of it. Art over the face never belongs to the hair behind it.
         */
        private String host(SlotModel slot) {
            int index = this.art.indexOf(slot);
            Box box = this.boxes.get(slot);
            String under = null;
            int underIndex = -1;
            String most = null;
            float mostCovered = -1.0f;
            for (Map.Entry<String, Members> e : this.groups.entrySet()) {
                HeadDepthModel.Role role = e.getValue().role;
                if (role == HeadDepthModel.Role.NECK || role == HeadDepthModel.Role.HAIR_BACK && index > this.faceIndex) continue;
                for (SlotModel other : e.getValue().slots) {
                    float covered = box.coveredBy(this.boxes.get(other));
                    int otherIndex = this.art.indexOf(other);
                    if (covered >= RESTS_ON && otherIndex < index && otherIndex > underIndex) {
                        underIndex = otherIndex;
                        under = e.getKey();
                    }
                    if (covered > mostCovered) {
                        mostCovered = covered;
                        most = e.getKey();
                    }
                }
            }
            return under != null ? under : most;
        }

        private void attach(SlotModel slot, String hostKey) {
            Members host = this.groups.get(hostKey);
            boolean known = this.kinds.get(slot).kind() == Kind.ORNAMENT;
            Box box = this.boxes.get(slot);
            boolean onHair = switch (host.role) {
                case HAIR_FRONT, HAIR_SIDE, HAIR_BACK -> true;
                default -> false;
            };
            String with = hostKey;
            if (this.isOverBothEyes(slot)) {
                this.group(HeadDepthModel.Role.EYE, "").slots.add(slot);
                with = "the eyes";
            } else if (onHair && (known && !this.spansBothSides(box) || box.coveredBy(this.bounds(host)) < RESTS_ON)) {
                // Not a band or a cap: they follow the curve of the head and would slide on the hair.
                this.addOrnament(slot, host.role);
                with = "the head and keeps its shape";
            } else {
                host.slots.add(slot);
            }
            if (!known) this.notes.add("'" + slot.name + "' has no known name: it moves with " + with);
        }

        /** Glasses by another name: over the centers of both eyes, but not over the whole face. */
        private boolean isOverBothEyes(SlotModel slot) {
            Members left = this.groups.get("eye_L");
            Members right = this.groups.get("eye_R");
            Box box = this.boxes.get(slot);
            if (left == null || right == null || box.height() > 0.5f * this.faceBox.height()) return false;
            Box l = this.bounds(left);
            Box r = this.bounds(right);
            return box.contains(l.centerX(), l.centerY()) && box.contains(r.centerX(), r.centerY())
                    && this.art.indexOf(slot) > this.art.indexOf(left.slots.getLast())
                    && this.art.indexOf(slot) > this.art.indexOf(right.slots.getLast());
        }

        /** Ornaments that overlap are drawn as one thing, such as a hat and its band, and share a lattice so as not to come apart. */
        private void addOrnament(SlotModel slot, HeadDepthModel.Role host) {
            Members own = new Members(host, true);
            own.slots.add(slot);
            Box box = this.boxes.get(slot);
            for (Members other : new ArrayList<>(this.ornaments)) {
                if (other.slots.stream().noneMatch(s -> box.coveredBy(this.boxes.get(s)) > 0.0f)) continue;
                if (this.bounds(other).area() > this.bounds(own).area()) own.role = other.role;
                own.slots.addAll(0, other.slots);
                this.ornaments.remove(other);
            }
            this.ornaments.add(own);
        }
    }
}
