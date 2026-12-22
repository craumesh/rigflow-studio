package org.rigflow.editor.puppet;

import com.badlogic.gdx.utils.JsonReader;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.agent.AgentToolRegistry;
import org.rigflow.editor.agent.AgentToolResult;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.importer.layered.LayerNode;
import org.rigflow.editor.importer.layered.LayeredDocument;
import org.rigflow.editor.importer.layered.LayeredSkeletonBuilder;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.test.TestFixtures;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** Three layered characters and the steps shared by the head turn tests. */
public final class HeadTurnScenes {
    static final Color SKIN = new Color(0xFFE3D3);

    /** One layer of a picture: its place on the canvas (y down) and a plain shape that fills it. */
    public record Layer(String name, String group, int left, int top, int width, int height, boolean clip) {
        public static Layer of(String name, String group, int left, int top, int width, int height) {
            return new Layer(name, group, left, top, width, height, false);
        }

        /** The name the importer gives the slot. */
        public String slot() {
            return this.name.replace(' ', '_');
        }

        /** An ellipse with the empty margin of 2 pixels that a cropped layer has; a backdrop is a full rectangle. */
        BufferedImage image() {
            BufferedImage image = new BufferedImage(this.width, this.height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean face = this.name.equals("face") || this.name.equals("얼굴");
            g.setColor(face ? SKIN : Color.getHSBColor((this.name.hashCode() & 0xFF) / 256.0f, 0.7f, 0.7f));
            if (this.name.equals("배경")) g.fillRect(0, 0, this.width, this.height);
            else g.fill(new Ellipse2D.Double(2, 2, this.width - 4, this.height - 4));
            g.dispose();
            return image;
        }

        private LayerNode node() {
            BufferedImage image = this.image();
            byte[] rgba = new byte[this.width * this.height * 4];
            int o = 0;
            for (int y = 0; y < this.height; y++) {
                for (int x = 0; x < this.width; x++) {
                    int c = image.getRGB(x, y);
                    rgba[o++] = (byte) (c >> 16);
                    rgba[o++] = (byte) (c >> 8);
                    rgba[o++] = (byte) c;
                    rgba[o++] = (byte) (c >>> 24);
                }
            }
            return new LayerNode(this.name, this.group, this.left, this.top, this.width, this.height,
                    1.0f, true, "norm", this.clip, false, rgba);
        }
    }

    public record Picture(int width, int height, List<Layer> layers) {
        public Layer layer(String slot) {
            return this.layers.stream().filter(l -> l.slot().equals(slot)).findFirst()
                    .orElseThrow(() -> new AssertionError("no layer " + slot));
        }

        /** World x of the middle of a layer. */
        public float centerX(String slot) {
            Layer l = this.layer(slot);
            return l.left() + l.width() * 0.5f - this.width * 0.5f;
        }

        public float topY(String slot) {
            return this.height - this.layer(slot).top();
        }

        public float bottomY(String slot) {
            Layer l = this.layer(slot);
            return this.height - l.top() - l.height();
        }
    }

    /** A narrow face in the middle of the canvas, English names, no folders. */
    public static final Picture FIRST = new Picture(1024, 1024, List.of(
            Layer.of("hair_back", "", 280, 146, 464, 636),
            Layer.of("neck", "", 436, 549, 152, 205),
            Layer.of("body", "", 206, 711, 612, 301),
            Layer.of("ear_L", "", 330, 411, 52, 80),
            Layer.of("ear_R", "", 642, 411, 52, 80),
            Layer.of("face", "", 351, 226, 322, 400),
            Layer.of("nose", "", 504, 496, 15, 26),
            Layer.of("mouth", "", 474, 552, 76, 26),
            Layer.of("eye_L", "", 386, 405, 96, 89),
            Layer.of("brow_L", "", 393, 372, 82, 22),
            Layer.of("eye_R", "", 542, 405, 96, 89),
            Layer.of("brow_R", "", 549, 372, 82, 22),
            Layer.of("hair_side_L", "", 329, 296, 63, 368),
            Layer.of("hair_side_R", "", 632, 296, 63, 368),
            Layer.of("hair_front", "", 333, 165, 358, 243)));

    /** A wide face off the middle, Korean names, folders, clothes and a backdrop. */
    public static final Picture SECOND = new Picture(1200, 1500, List.of(
            Layer.of("배경", "", 0, 0, 1200, 1500),
            Layer.of("뒷머리", "머리", 228, 235, 624, 1030),
            Layer.of("목", "몸", 476, 678, 128, 149),
            Layer.of("코트", "몸", 315, 795, 450, 525),
            Layer.of("재킷", "몸", 396, 801, 288, 392),
            Layer.of("넥타이", "몸", 491, 807, 98, 220),
            Layer.of("왼쪽 귀", "머리", 285, 516, 60, 88),
            Layer.of("오른쪽 귀", "머리", 735, 516, 60, 88),
            Layer.of("얼굴", "머리", 307, 320, 466, 400),
            Layer.of("볼", "머리", 353, 608, 374, 38),
            Layer.of("코", "머리", 531, 593, 16, 26),
            Layer.of("입", "머리", 501, 644, 78, 32),
            Layer.of("이", "입", 520, 654, 40, 12),
            Layer.of("왼쪽 흰자", "머리/눈", 368, 478, 120, 116),
            new Layer("왼쪽 눈동자", "머리/눈", 386, 480, 84, 112, true),
            Layer.of("왼쪽 속눈썹", "머리/눈", 362, 466, 132, 52),
            Layer.of("왼쪽 눈썹", "머리/눈", 378, 423, 100, 25),
            Layer.of("오른쪽 흰자", "머리/눈", 592, 478, 120, 116),
            new Layer("오른쪽 눈동자", "머리/눈", 610, 480, 84, 112, true),
            Layer.of("오른쪽 속눈썹", "머리/눈", 586, 466, 132, 52),
            Layer.of("오른쪽 눈썹", "머리/눈", 602, 423, 100, 25),
            Layer.of("하이라이트", "눈", 658, 553, 18, 18),
            Layer.of("프레임", "장식", 346, 456, 388, 158),
            Layer.of("왼쪽 옆머리", "머리", 272, 396, 81, 468),
            Layer.of("오른쪽 옆머리", "머리", 727, 396, 81, 468),
            Layer.of("앞머리", "머리", 282, 250, 516, 275),
            Layer.of("리본", "머리", 434, 205, 212, 88),
            Layer.of("리본 끈", "머리", 466, 251, 148, 124),
            Layer.of("음영 복사", "머리", 328, 305, 424, 97),
            Layer.of("레이어 12", "머리", 691, 207, 128, 92)));

    /** {@link #SECOND} without its folders. */
    public static final Picture SECOND_FLAT = new Picture(1200, 1500, SECOND.layers().stream()
            .map(l -> new Layer(l.name(), "", l.left(), l.top(), l.width(), l.height(), l.clip())).toList());

    private static final List<Layer> THIRD = List.of(
            Layer.of("hair_back", "", 295, 275, 410, 625),
            Layer.of("neck", "", 436, 638, 128, 149),
            Layer.of("torso", "", 285, 750, 430, 446),
            Layer.of("ear_L", "", 326, 466, 48, 98),
            Layer.of("ear_R", "", 626, 466, 48, 98),
            Layer.of("face", "", 345, 317, 310, 366),
            Layer.of("nose", "", 491, 555, 16, 28),
            Layer.of("mouth", "", 471, 610, 58, 24),
            Layer.of("eye_L", "", 390, 484, 80, 80),
            Layer.of("brow_L", "", 394, 446, 72, 20),
            Layer.of("eye_R", "", 530, 484, 80, 80),
            Layer.of("brow_R", "", 534, 446, 72, 20),
            Layer.of("hair_side_L", "", 326, 376, 59, 348),
            Layer.of("hair_side_R", "", 615, 376, 59, 348),
            Layer.of("hair_front", "", 324, 267, 352, 238));

    static final Picture THIRD_BAND = third(Layer.of("headband", "", 321, 304, 358, 141));
    static final Picture THIRD_PHONES = third(Layer.of("headphones", "", 309, 282, 382, 290));
    static final Picture THIRD_HAT = third(Layer.of("hat", "", 285, 70, 430, 350));
    static final Picture THIRD_CAP = third(Layer.of("cap", "", 310, 230, 380, 207));
    static final Picture THIRD_HORNS = third(Layer.of("horn_L", "", 366, 176, 93, 163), Layer.of("horn_R", "", 541, 176, 93, 163));
    static final Picture THIRD_EARRINGS = third(Layer.of("earring_L", "", 331, 548, 30, 60), Layer.of("earring_R", "", 639, 548, 30, 60));
    static final Picture THIRD_CAT_EARS = third(Layer.of("cat_ear_L", "", 350, 166, 124, 188), Layer.of("cat_ear_R", "", 526, 166, 124, 188));

    /** A narrow, long face with English names and the given ornaments on top. */
    static Picture third(Layer... ornaments) {
        List<Layer> layers = new ArrayList<>(THIRD);
        layers.addAll(List.of(ornaments));
        return new Picture(1000, 1200, List.copyOf(layers));
    }

    public static final Map<String, Picture> PICTURES = pictures();

    private static Map<String, Picture> pictures() {
        Map<String, Picture> m = new LinkedHashMap<>();
        m.put("first", FIRST);
        m.put("second with folders", SECOND);
        m.put("second without folders", SECOND_FLAT);
        return m;
    }

    /** A 1000 x 1000 picture of the given layers. */
    static Picture picture(Layer... layers) {
        return new Picture(1000, 1000, List.of(layers));
    }

    public interface Body {
        void run(Path workspace) throws Exception;
    }

    private HeadTurnScenes() {
    }

    /** Runs the body headless with a temporary folder and empty static managers, and cleans up both afterwards. */
    public static void isolated(Body body) throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-headturn");
            Project openProject = EditorGlobals.editor.project; // other tests may have left one
            try {
                EditorGlobals.editor.project = null;
                reset();
                body.run(ws);
            } finally {
                reset();
                EditorGlobals.editor.project = openProject;
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    /** {@link #isolated} with an empty undo history that records. Open the skeleton's project with {@link #loadIntoEditor}. */
    static void isolatedWithUndo(Body body) throws Exception {
        isolated(ws -> {
            UndoManager.setDisabled(false);
            UndoManager.clearHistory();
            try {
                body.run(ws);
            } finally {
                UndoManager.clearHistory();
                UndoManager.setDisabled(true);
            }
        });
    }

    private static void reset() {
        ProjectSidecarStore.clearAllManagers();
        ProjectSidecarStore.activateProject(null);
        WarpDeformerManager.clear();
        PuppetRigManager.clear();
    }

    /** The picture imported into a new session of its own project. */
    static SkeletonModel load(Path ws, Picture picture) throws Exception {
        return load(new AgentSession(ws), ws, picture);
    }

    /** Like {@link #load}, as the project open in the editor, whose skeletons undo and redo bring up to date. */
    static SkeletonModel loadIntoEditor(Path ws, Picture picture) throws Exception {
        SkeletonModel sk = load(ws, picture);
        EditorGlobals.editor.project = sk.project;
        return sk;
    }

    public static SkeletonModel load(AgentSession session, Path ws, Picture picture) throws Exception {
        SkeletonModel sk = session.ensureActiveSkeleton("avatar");
        importInto(sk, Files.createTempDirectory(ws, "layers"), picture);
        return sk;
    }

    static void importInto(SkeletonModel sk, Path images, Picture picture) throws Exception {
        LayeredSkeletonBuilder.importToProject(new LayeredDocument("picture", picture.width(), picture.height(),
                picture.layers().stream().map(Layer::node).toList(), "psd"), images, sk, true);
        assertEquals("imported slots", picture.layers().size(), sk.slots.size);
    }

    public static AgentToolResult call(AgentSession session, String tool, String json) {
        AgentToolResult result = AgentToolRegistry.invoke(session, tool, new JsonReader().parse(json));
        assertTrue(tool + " succeeds: " + result.error(), result.ok());
        return result;
    }

    public static HeadTurnRigBuilder.Report build(SkeletonModel sk, float maxVisualDeg) {
        HeadTurnRigBuilder.Report report = HeadTurnRigBuilder.build(sk,
                new HeadTurnRigBuilder.Settings(maxVisualDeg, 1.0f, 0.12f), Map.of());
        assertTrue("head turn succeeds: " + report.error(), report.ok());
        return report;
    }

    static void pose(SkeletonModel sk, float x, float y, float z) {
        PuppetRigManager.setParameterValue("ParamAngleX", x);
        PuppetRigManager.setParameterValue("ParamAngleY", y);
        PuppetRigManager.setParameterValue("ParamAngleZ", z);
        PuppetRigManager.evaluateAndApply(sk);
    }

    static WarpDeformer faceWarp(SkeletonModel sk) {
        return WarpDeformerManager.get("headturn_" + sk.name + "_face");
    }

    // ------------------------------------------------------------------ where the art is

    /** World outline of a slot's art in the pose, before warps: region corners or mesh vertices. */
    static float[] art(SlotModel slot, BoneWorldMatrix world) {
        return slot.activeAttachment instanceof RegionAttachmentModel region ? world.regionCorners(slot, region)
                : world.meshVertices(slot, (MeshAttachmentModel) slot.activeAttachment);
    }

    /** World points of a slot after its warps, with the bones in the given pose. */
    static float[] bend(SkeletonModel sk, String slot, float[] points, BoneWorldMatrix world) {
        float[] out = points.clone();
        WarpDeformerManager.applyToSlotVertices(sk.name, slot, out, 0, out.length / 2, 2, name -> {
            BoneModel bone = sk.findBone(name);
            return bone == null ? null : world.of(bone);
        });
        return out;
    }

    /** Four corners of every image in the setup pose, also when the image has become a mesh. */
    public static Map<String, float[]> corners(SkeletonModel sk) {
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        Map<String, float[]> out = new LinkedHashMap<>();
        for (SlotModel slot : sk.slots) out.put(slot.name, corners(slot, world));
        return out;
    }

    /** Bottom left, bottom right, top right, top left. */
    static float[] corners(SlotModel slot, BoneWorldMatrix world) {
        float[] points = art(slot, world);
        if (slot.activeAttachment instanceof RegionAttachmentModel) return points;
        MeshAttachmentModel mesh = (MeshAttachmentModel) slot.activeAttachment;
        float[] uvs = { 0, 1, 1, 1, 1, 0, 0, 0 };
        float[] out = new float[8];
        for (int c = 0; c < 8; c += 2) {
            int found = -1;
            for (int i = 0; i < points.length; i += 2) {
                if (mesh.regionUvs.get(i) == uvs[c] && mesh.regionUvs.get(i + 1) == uvs[c + 1]) found = i;
            }
            assertTrue("mesh of " + slot.name + " has a vertex in each corner", found >= 0);
            out[c] = points[found];
            out[c + 1] = points[found + 1];
        }
        return out;
    }

    public static float largestMove(Map<String, float[]> a, Map<String, float[]> b) {
        assertEquals("same slots", a.keySet(), b.keySet());
        float max = 0.0f;
        for (Map.Entry<String, float[]> e : a.entrySet()) max = Math.max(max, difference(e.getValue(), b.get(e.getKey())));
        return max;
    }

    static float difference(float[] a, float[] b) {
        assertEquals("same number of coordinates", a.length, b.length);
        float max = 0.0f;
        for (int i = 0; i < a.length; i++) max = Math.max(max, Math.abs(a[i] - b[i]));
        return max;
    }

    static float[] restGrid(WarpDeformer warp) {
        WarpDeformer copy = warp.copy();
        copy.resetToRest();
        return copy.controlPoints;
    }

    static int meshes(SkeletonModel sk) {
        int count = 0;
        for (SlotModel slot : sk.slots) {
            if (slot.activeAttachment instanceof MeshAttachmentModel) count++;
        }
        return count;
    }

    static Map<String, String> bonesOfSlots(SkeletonModel sk) {
        Map<String, String> out = new LinkedHashMap<>();
        for (SlotModel slot : sk.slots) out.put(slot.name, slot.bone.name);
        return out;
    }

    /** Everything a head turn may change, for tests that expect it to change nothing. */
    static List<Object> everything(SkeletonModel sk) {
        List<Object> out = new ArrayList<>();
        for (BoneModel b : sk.bones) {
            out.add(b.name + " under " + (b.parent == null ? "-" : b.parent.name) + " at " + b.setupX + "," + b.setupY + "," + b.setupRotation);
        }
        out.add(bonesOfSlots(sk));
        for (SlotModel slot : sk.slots) out.add(System.identityHashCode(slot.activeAttachment));
        out.add(sk.attachments.size);
        out.add(WarpDeformerManager.exportJson());
        out.add(PuppetRigManager.exportJson());
        return out;
    }
}
