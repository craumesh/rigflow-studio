package com.ownProject.rigflow.test;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Builds a large synthetic project for rendering and interaction performance baselines.
 * Real projects are nowhere near this size, so the load is made up on purpose.
 * <p>
 * The generator is deterministic: a fixed seed, {@link Random} (its algorithm is specified), exact arithmetic or
 * {@link StrictMath} for the geometry, and a fixed three-decimal number format for the JSON. The same code writes the same
 * skeleton JSON and the same image pixels on every JDK. {@link Result#inputSha256} hashes exactly that (the JSON bytes and
 * the ARGB pixels of the images, not the PNG bytes, which depend on the JDK's deflater). {@link Result#projectSha256} is
 * the hash of the saved .rigflow file.
 * <p>
 * Steps: skeleton JSON and image folder in the work folder, import with SkeletonDataImporter, the project file path set
 * (the images path becomes relative to the project), saved with ProjectIO. Needs {@link TestFixtures#headless}, so it must
 * not run while the real editor is up: it flags the editor headless for its duration.
 */
public final class PerfProjectGenerator {
    public static final long SEED = 20251208L;

    /** The sizes. The defaults are the sizes the baseline is measured with. */
    public static final class Config {
        public int bones = 500;
        public int maxDepth = 12;
        public int regionSlots = 200;
        public int meshSlots = 200;
        /** A mesh is a grid of meshGrid x meshGrid vertices. */
        public int meshGrid = 20;
        public int ikConstraints = 20;
        public int transformConstraints = 20;
        public int pathConstraints = 5;
        public int extraSkins = 3;
        /** Region attachments each extra skin replaces. */
        public int skinOverrides = 15;
        public int images = 40;
        public int imageSize = 128;
        public int animations = 20;
        public double durationSeconds = 10.0;
        public int fps = 30;
        /** Bone keys (rotate, translate, scale) every this many milliseconds. */
        public int boneKeyIntervalMillis = 200;
        public int deformMeshes = 50;
        public int deformKeyIntervalMillis = 500;
        public int colorSlots = 100;
        /** Colour key intervals by animation number modulo 3 (so that the animations differ in key count). */
        public int[] colorKeyIntervalMillis = {500, 400, 300};
        /** Floats each deform key moves (a window of the mesh's deform array). */
        public int deformWindow = 48;
    }

    public static final class Result {
        public File dir;
        public File jsonFile;
        public File imagesDir;
        public File projectFile;
        public String inputSha256;
        public String projectSha256;
        public long projectBytes;
        public long jsonBytes;
        public long imageBytes;
        public long generateMillis;
        public int bones;
        public int maxBoneDepth;
        public int slots;
        public int regionAttachments;
        public int meshAttachments;
        public int meshVertices;
        public int meshInfluences;
        public int maxInfluencesPerVertex;
        public int ikConstraints;
        public int transformConstraints;
        public int pathConstraints;
        public int pathAttachments;
        public int skins;
        public int images;
        public int animations;
        public long keys;
        public Map<String, long[]> timelinesByType = new TreeMap<>();
        public String longestAnimation;
        public long longestAnimationKeys;
        public String warnings;

        /** One "name value unit [note]" line per figure, as the performance output file wants them. */
        public List<String> lines() {
            List<String> out = new ArrayList<>();
            out.add("project_file_size " + projectBytes + " bytes");
            out.add("project_source_json_size " + jsonBytes + " bytes");
            out.add("project_images_size " + imageBytes + " bytes png x" + images);
            out.add("project_bones " + bones + " count max_depth=" + maxBoneDepth);
            out.add("project_slots " + slots + " count region_attachments=" + regionAttachments + " mesh_attachments=" + meshAttachments + " path_attachments=" + pathAttachments);
            out.add("project_mesh_vertices " + meshVertices + " count weight_influences=" + meshInfluences + " max_per_vertex=" + maxInfluencesPerVertex);
            out.add("project_constraints " + (ikConstraints + transformConstraints + pathConstraints) + " count ik=" + ikConstraints + " transform=" + transformConstraints + " path=" + pathConstraints);
            out.add("project_skins " + skins + " count including default");
            out.add("project_animations " + animations + " count");
            out.add("project_keys " + keys + " count");
            for (Map.Entry<String, long[]> e : timelinesByType.entrySet())
                out.add("project_keys_" + e.getKey() + " " + e.getValue()[1] + " count timelines=" + e.getValue()[0]);
            out.add("project_longest_animation_keys " + longestAnimationKeys + " count " + longestAnimation);
            return out;
        }
    }

    private PerfProjectGenerator() {
    }

    /** Generates into the (new or empty) folder: skeleton.json, images/, perf-large.rigflow. */
    public static Result generate(File dir, Config config) throws Exception {
        long start = System.nanoTime();
        Result result = new Result();
        result.dir = dir;
        result.imagesDir = new File(dir, "images");
        result.jsonFile = new File(dir, "skeleton.json");
        result.projectFile = new File(dir, "perf-large.rigflow");
        if (!result.imagesDir.isDirectory() && !result.imagesDir.mkdirs()) throw new IOException("cannot create " + result.imagesDir);

        MessageDigest input = MessageDigest.getInstance("SHA-256");
        writeImages(result, config, input);
        byte[] jsonHash = writeSkeletonJson(result, config);
        input.update(jsonHash);
        result.inputSha256 = hex(input.digest());
        result.jsonBytes = result.jsonFile.length();

        TestFixtures.headless(() -> {
            StringBuilder warnings = new StringBuilder();
            Project project = new Project();
            SkeletonModel skeleton = new SkeletonDataImporter().importSkeleton(project, new FileHandle(result.jsonFile), "skeleton", 1.0f, warnings);
            result.warnings = warnings.toString();
            project.setFilePath(result.projectFile.getAbsolutePath()); // the images path becomes relative to the project
            count(skeleton, result);
            TestFixtures.saveProject(project, result.projectFile);
            return null;
        });
        result.projectBytes = result.projectFile.length();
        result.projectSha256 = sha256(result.projectFile);
        result.generateMillis = (System.nanoTime() - start) / 1000000L;
        return result;
    }

    // ------------------------------------------------------------------ counting what the importer built

    private static void count(SkeletonModel s, Result r) {
        r.bones = s.bones.size;
        for (com.ownProject.rigflow.editor.model.BoneModel b : s.bones) {
            int d = 0;
            for (com.ownProject.rigflow.editor.model.BoneModel p = b; p.parent != null; p = p.parent) d++;
            r.maxBoneDepth = Math.max(r.maxBoneDepth, d);
        }
        r.slots = s.slots.size;
        r.ikConstraints = s.ikConstraints.size;
        r.transformConstraints = s.transformConstraints.size;
        r.pathConstraints = s.pathConstraints.size;
        r.skins = s.skins.size + 1;
        for (AttachmentModel a : s.attachments) {
            if (a instanceof RegionAttachmentModel) r.regionAttachments++;
            else if (a instanceof MeshAttachmentModel) {
                MeshAttachmentModel mesh = (MeshAttachmentModel)a;
                r.meshAttachments++;
                r.meshVertices += mesh.vertices.size / 2;
                for (int i = 0; i < mesh.weights.weights.size; i++) {
                    int influences = 0;
                    for (int j = 0; j < mesh.weights.weights.get(i).floatItems.size; j++)
                        if (mesh.weights.weights.get(i).floatItems.get(j) != 0.0f) influences++;
                    r.meshInfluences += influences;
                    r.maxInfluencesPerVertex = Math.max(r.maxInfluencesPerVertex, influences);
                }
            } else if (a instanceof com.ownProject.rigflow.editor.model.PathAttachmentModel) r.pathAttachments++;
        }
        r.animations = s.animations.size;
        for (AnimationModel animation : s.animations) {
            long animationKeys = 0;
            for (TimelineGroupModel group : animation.timelineGroups)
                for (TimelineModel timeline : group.timelines) {
                    String type = timeline.timelineClass.getSimpleName();
                    long[] counts = r.timelinesByType.get(type);
                    if (counts == null) r.timelinesByType.put(type, counts = new long[2]);
                    counts[0]++;
                    counts[1] += timeline.keys.size;
                    animationKeys += timeline.keys.size;
                }
            r.keys += animationKeys;
            if (animationKeys > r.longestAnimationKeys) {
                r.longestAnimationKeys = animationKeys;
                r.longestAnimation = animation.name;
            }
        }
    }

    // ------------------------------------------------------------------ images

    private static void writeImages(Result r, Config c, MessageDigest input) throws IOException {
        r.images = c.images;
        int size = c.imageSize;
        byte[] row = new byte[size * 4];
        for (int i = 0; i < c.images; i++) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            double half = size / 2.0;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    // A gradient whose colours depend on the image number, inside a circle whose outer quarter fades to transparent.
                    // Only +, -, *, / and sqrt are used (exact in IEEE arithmetic), so every JVM computes the same pixels.
                    double dx = (x + 0.5 - half) / half, dy = (y + 0.5 - half) / half;
                    double d = Math.sqrt(dx * dx + dy * dy);
                    int alpha = d >= 1.0 ? 0 : d <= 0.75 ? 255 : (int)((1.0 - d) / 0.25 * 255.0 + 0.5);
                    int red = (x * 255 / (size - 1) + 6 * i) % 256;
                    int green = (y * 255 / (size - 1) + 11 * i) % 256;
                    int blue = (255 - (x + y) * 255 / (2 * (size - 1)) + 5 * i) % 256;
                    int argb = alpha << 24 | red << 16 | green << 8 | blue;
                    image.setRGB(x, y, argb);
                    int o = x * 4;
                    row[o] = (byte)(argb >>> 24);
                    row[o + 1] = (byte)(argb >>> 16);
                    row[o + 2] = (byte)(argb >>> 8);
                    row[o + 3] = (byte)argb;
                }
                input.update(row);
            }
            File file = new File(r.imagesDir, imageName(i) + ".png");
            if (!ImageIO.write(image, "png", file)) throw new IOException("no PNG writer");
            r.imageBytes += file.length();
        }
    }

    private static String imageName(int i) {
        return "img" + (i < 10 ? "0" : "") + i;
    }

    // ------------------------------------------------------------------ skeleton JSON

    /** The skeleton: bones, slots, constraints, skins and animations. Returns the SHA-256 of the JSON bytes. */
    private static byte[] writeSkeletonJson(Result r, Config c) throws Exception {
        Rig rig = new Rig(c);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (Out out = new Out(new DigestOutputStream(new BufferedOutputStream(new FileOutputStream(r.jsonFile), 1 << 20), digest))) {
            out.s("{\n\"skeleton\": { \"rigflow\": \"1.0.0\", \"fps\": ").i(c.fps).s(", \"images\": \"images\" },\n");
            rig.writeBones(out);
            rig.writeSlots(out);
            rig.writeConstraints(out);
            rig.writeSkins(out);
            out.s("\"animations\": {\n");
            for (int a = 0; a < c.animations; a++) {
                if (a > 0) out.s(",\n");
                rig.writeAnimation(out, a);
            }
            out.s("\n}\n}\n");
        }
        return digest.digest();
    }

    /** The made-up rig: every random choice comes from one seeded generator in a fixed order. */
    private static final class Rig {
        final Config c;
        final Random rnd = new Random(SEED);

        // bones
        final int boneCount;
        final int ikTargetStart = 1;
        final int transformTargetStart;
        final int chainStart; // first bone of the regular tree
        final int[] parent;
        final int[] depth;
        final float[] x, y, rotation, length;
        final double[] wx, wy, wr; // world position and rotation (degrees); scale 1, no shear anywhere
        final String[] boneName;

        // slots
        final int slotCount;
        final int[] slotBone;
        final boolean[] slotIsMesh;
        final String[] slotName;
        final String[] attachmentName;
        final int[] slotImage;
        final float[] regionWidth;
        final float[] regionHeight;
        final List<Integer> regionSlotList = new ArrayList<>();
        final List<Integer> meshSlotList = new ArrayList<>();
        final int[] meshDeformLength; // per slot: floats of the deform array of a weighted mesh (influences x 2), 0 for others
        final String[] meshJson; // per slot, the mesh attachment JSON body

        // constraints
        final List<int[]> ikBones = new ArrayList<>();
        final List<int[]> transformBones = new ArrayList<>();
        final List<int[]> pathBones = new ArrayList<>();

        Rig(Config c) {
            this.c = c;
            int reserved = c.ikConstraints + c.transformConstraints;
            boneCount = c.bones;
            transformTargetStart = ikTargetStart + c.ikConstraints;
            chainStart = 1 + reserved;
            if (boneCount < chainStart + c.maxDepth) throw new IllegalArgumentException("too few bones");
            parent = new int[boneCount];
            depth = new int[boneCount];
            x = new float[boneCount];
            y = new float[boneCount];
            rotation = new float[boneCount];
            length = new float[boneCount];
            wx = new double[boneCount];
            wy = new double[boneCount];
            wr = new double[boneCount];
            boneName = new String[boneCount];
            buildBones();
            slotCount = c.regionSlots + c.meshSlots + c.pathConstraints;
            slotBone = new int[slotCount];
            slotIsMesh = new boolean[slotCount];
            slotName = new String[slotCount];
            attachmentName = new String[slotCount];
            slotImage = new int[slotCount];
            regionWidth = new float[slotCount];
            regionHeight = new float[slotCount];
            meshDeformLength = new int[slotCount];
            meshJson = new String[slotCount];
            buildSlots();
            buildConstraints();
        }

        // ---- bones

        void buildBones() {
            parent[0] = -1;
            boneName[0] = "root";
            length[0] = 0;
            // IK and transform constraint targets: leaves of the root, spread out below and above the rig.
            for (int i = 0; i < c.ikConstraints; i++) {
                int b = ikTargetStart + i;
                boneName[b] = "ik_target_" + two(i);
                parent[b] = 0;
                x[b] = -400 + (i % 10) * 80;
                y[b] = -300 - (i / 10) * 60;
                length[b] = 10;
            }
            for (int i = 0; i < c.transformConstraints; i++) {
                int b = transformTargetStart + i;
                boneName[b] = "transform_target_" + two(i);
                parent[b] = 0;
                x[b] = -400 + (i % 10) * 80;
                y[b] = 300 + (i / 10) * 60;
                length[b] = 10;
            }
            // A chain down to the maximum depth, then random children (biased towards recent bones so the tree gets deep
            // and branches) of any bone that is not at the maximum depth yet.
            List<Integer> eligible = new ArrayList<>();
            eligible.add(0);
            for (int b = chainStart; b < boneCount; b++) {
                int p;
                if (b < chainStart + c.maxDepth) p = b == chainStart ? 0 : b - 1;
                else if (rnd.nextInt(10) < 6) p = eligible.get(Math.max(0, eligible.size() - 1 - rnd.nextInt(Math.min(30, eligible.size()))));
                else p = eligible.get(rnd.nextInt(eligible.size()));
                parent[b] = p;
                boneName[b] = "bone" + b;
                length[b] = 12 + rnd.nextInt(19);
                rotation[b] = rnd.nextInt(71) - 35;
                if (p == 0) {
                    x[b] = rnd.nextInt(61) - 30;
                    y[b] = rnd.nextInt(61) - 30;
                } else {
                    x[b] = length[p];
                    y[b] = rnd.nextInt(9) - 4;
                }
                if (depthOf(p) + 1 < c.maxDepth) eligible.add(b);
                depth[b] = depthOf(p) + 1;
            }
            for (int i = 1; i < chainStart; i++) depth[i] = 1;
            // world transforms in index order (a parent always comes before its children)
            for (int b = 0; b < boneCount; b++) {
                if (parent[b] < 0) {
                    wx[b] = x[b];
                    wy[b] = y[b];
                    wr[b] = rotation[b];
                    continue;
                }
                int p = parent[b];
                double cos = StrictMath.cos(StrictMath.toRadians(wr[p])), sin = StrictMath.sin(StrictMath.toRadians(wr[p]));
                wx[b] = wx[p] + cos * x[b] - sin * y[b];
                wy[b] = wy[p] + sin * x[b] + cos * y[b];
                wr[b] = wr[p] + rotation[b];
            }
        }

        int depthOf(int b) {
            return b == 0 ? 0 : depth[b];
        }

        void writeBones(Out out) throws IOException {
            out.s("\"bones\": [\n");
            for (int b = 0; b < boneCount; b++) {
                out.s("{ \"name\": \"").s(boneName[b]).s("\"");
                if (parent[b] >= 0) out.s(", \"parent\": \"").s(boneName[parent[b]]).s("\"");
                if (length[b] != 0) out.s(", \"length\": ").n(length[b]);
                if (x[b] != 0) out.s(", \"x\": ").n(x[b]);
                if (y[b] != 0) out.s(", \"y\": ").n(y[b]);
                if (rotation[b] != 0) out.s(", \"rotation\": ").n(rotation[b]);
                out.s(" }").s(b + 1 < boneCount ? ",\n" : "\n");
            }
            out.s("],\n");
        }

        // ---- slots, region and mesh attachments

        void buildSlots() {
            int regionIndex = 0, meshIndex = 0;
            for (int s = 0; s < c.regionSlots + c.meshSlots; s++) {
                boolean mesh = s % 2 == 1 ? meshIndex < c.meshSlots : regionIndex >= c.regionSlots;
                slotIsMesh[s] = mesh;
                slotBone[s] = chainStart + rnd.nextInt(boneCount - chainStart);
                slotImage[s] = rnd.nextInt(c.images);
                if (mesh) {
                    slotName[s] = "mesh_slot" + three(meshIndex);
                    attachmentName[s] = "mesh" + three(meshIndex);
                    meshSlotList.add(s);
                    meshIndex++;
                    buildMesh(s);
                } else {
                    slotName[s] = "region_slot" + three(regionIndex);
                    attachmentName[s] = "region" + three(regionIndex);
                    regionSlotList.add(s);
                    regionIndex++;
                    regionWidth[s] = 30 + rnd.nextInt(41);
                    regionHeight[s] = 30 + rnd.nextInt(41);
                }
            }
            for (int i = 0; i < c.pathConstraints; i++) {
                int s = c.regionSlots + c.meshSlots + i;
                slotName[s] = "path_slot" + i;
                attachmentName[s] = "path" + i;
                slotBone[s] = 0;
            }
        }

        /** A weighted mesh: a grid around the tip of the slot's bone, hull first, 1 to 4 bones per vertex, the weights fall off with distance. */
        void buildMesh(int s) {
            int n = c.meshGrid;
            int bone = slotBone[s];
            double tipX = wx[bone] + StrictMath.cos(StrictMath.toRadians(wr[bone])) * length[bone] / 2;
            double tipY = wy[bone] + StrictMath.sin(StrictMath.toRadians(wr[bone])) * length[bone] / 2;
            double size = 40 + rnd.nextInt(31);

            // the bones that may weight the mesh: the slot's bone, two ancestors, up to three children
            List<Integer> nearby = new ArrayList<>();
            nearby.add(bone);
            for (int p = parent[bone], k = 0; p >= 0 && k < 2; p = parent[p], k++) nearby.add(p);
            int children = 0;
            for (int b = chainStart; b < boneCount && children < 3; b++)
                if (parent[b] == bone) {
                    nearby.add(b);
                    children++;
                }
            int nb = nearby.size();
            double[] centerX = new double[nb], centerY = new double[nb];
            for (int k = 0; k < nb; k++) {
                int b = nearby.get(k);
                centerX[k] = wx[b] + StrictMath.cos(StrictMath.toRadians(wr[b])) * length[b] / 2;
                centerY[k] = wy[b] + StrictMath.sin(StrictMath.toRadians(wr[b])) * length[b] / 2;
            }

            // vertex order: the hull (the grid's border, in order), then the inside
            int total = n * n;
            int[] order = new int[total]; // grid cell (j * n + i) -> vertex number
            int[] cellOfVertex = new int[total];
            int v = 0;
            for (int i = 0; i < n; i++) cellOfVertex[v++] = i;
            for (int j = 1; j < n; j++) cellOfVertex[v++] = j * n + (n - 1);
            for (int i = n - 2; i >= 0; i--) cellOfVertex[v++] = (n - 1) * n + i;
            for (int j = n - 2; j >= 1; j--) cellOfVertex[v++] = j * n;
            int hull = v;
            for (int j = 1; j < n - 1; j++) for (int i = 1; i < n - 1; i++) cellOfVertex[v++] = j * n + i;
            for (int k = 0; k < total; k++) order[cellOfVertex[k]] = k;

            StringBuilder sb = new StringBuilder(32768);
            sb.append("{ \"type\": \"mesh\", \"path\": \"").append(imageName(slotImage[s])).append("\", \"width\": ").append(c.imageSize).append(", \"height\": ").append(c.imageSize);
            sb.append(",\n\"hull\": ").append(hull);
            sb.append(",\n\"uvs\": [");
            for (int k = 0; k < total; k++) {
                int cell = cellOfVertex[k], i = cell % n, j = cell / n;
                if (k > 0) sb.append(", ");
                num(sb, i / (double)(n - 1));
                sb.append(", ");
                num(sb, 1.0 - j / (double)(n - 1));
            }
            sb.append("],\n\"triangles\": [");
            boolean firstTriangle = true;
            for (int j = 0; j + 1 < n; j++)
                for (int i = 0; i + 1 < n; i++) {
                    int a = order[j * n + i], b = order[j * n + i + 1], cc = order[(j + 1) * n + i + 1], d = order[(j + 1) * n + i];
                    if (!firstTriangle) sb.append(", ");
                    firstTriangle = false;
                    sb.append(a).append(", ").append(b).append(", ").append(cc).append(", ").append(a).append(", ").append(cc).append(", ").append(d);
                }
            sb.append("],\n\"edges\": [");
            for (int k = 0; k < hull; k++) {
                if (k > 0) sb.append(", ");
                sb.append(k * 2).append(", ").append(((k + 1) % hull) * 2);
            }
            sb.append("],\n\"vertices\": [");
            int influences = 0;
            double[] distance = new double[nb];
            int[] ranked = new int[nb];
            for (int k = 0; k < total; k++) {
                int cell = cellOfVertex[k], i = cell % n, j = cell / n;
                double vx = tipX + (i / (double)(n - 1) - 0.5) * size, vy = tipY + (j / (double)(n - 1) - 0.5) * size;
                for (int q = 0; q < nb; q++) {
                    double dx = vx - centerX[q], dy = vy - centerY[q];
                    distance[q] = Math.sqrt(dx * dx + dy * dy);
                    ranked[q] = q;
                }
                for (int q = 1; q < nb; q++) { // insertion sort by distance, ties by position in the list
                    int item = ranked[q], p = q - 1;
                    while (p >= 0 && distance[ranked[p]] > distance[item]) {
                        ranked[p + 1] = ranked[p];
                        p--;
                    }
                    ranked[p + 1] = item;
                }
                int roll = rnd.nextInt(20);
                int count = roll < 12 ? 4 : roll < 16 ? 3 : roll < 19 ? 2 : 1;
                count = Math.min(count, nb);
                double sum = 0;
                double[] weight = new double[count];
                for (int q = 0; q < count; q++) {
                    double d = distance[ranked[q]] + 1.0;
                    weight[q] = 1.0 / (d * d);
                    sum += weight[q];
                }
                long[] rounded = new long[count];
                long used = 0;
                for (int q = 0; q < count; q++) {
                    rounded[q] = q + 1 == count ? 10000 - used : Math.round(weight[q] / sum * 10000.0);
                    used += rounded[q];
                }
                if (count > 1 && rounded[count - 1] < 0) {
                    long excess = -rounded[count - 1];
                    rounded[count - 1] = 0;
                    while (excess > 0) {
                        int maxIdx = 0;
                        for (int q = 1; q < count - 1; q++) {
                            if (rounded[q] > rounded[maxIdx]) maxIdx = q;
                        }
                        long take = Math.min(excess, rounded[maxIdx]);
                        rounded[maxIdx] -= take;
                        excess -= take;
                    }
                }
                if (k > 0) sb.append(", ");
                sb.append(count);
                for (int q = 0; q < count; q++) {
                    int b = nearby.get(ranked[q]);
                    double cos = StrictMath.cos(StrictMath.toRadians(wr[b])), sin = StrictMath.sin(StrictMath.toRadians(wr[b]));
                    double dx = vx - wx[b], dy = vy - wy[b];
                    sb.append(", ").append(b).append(", ");
                    num(sb, dx * cos + dy * sin);
                    sb.append(", ");
                    num(sb, -dx * sin + dy * cos);
                    sb.append(", ").append(rounded[q] / 10000).append('.');
                    String frac = Long.toString(10000 + rounded[q] % 10000).substring(1);
                    sb.append(frac);
                }
                influences += count;
            }
            sb.append("] }");
            meshJson[s] = sb.toString();
            meshDeformLength[s] = influences * 2;
        }

        void writeSlots(Out out) throws IOException {
            out.s("\"slots\": [\n");
            for (int s = 0; s < slotCount; s++) {
                out.s("{ \"name\": \"").s(slotName[s]).s("\", \"bone\": \"").s(boneName[slotBone[s]]).s("\", \"attachment\": \"").s(attachmentName[s]).s("\" }");
                out.s(s + 1 < slotCount ? ",\n" : "\n");
            }
            out.s("],\n");
        }

        // ---- constraints

        void buildConstraints() {
            boolean[] used = new boolean[boneCount];
            int regular = boneCount - chainStart;
            // shuffled list of the regular bones, and of the regular bones whose parent is regular too (for two-bone chains)
            List<Integer> singles = new ArrayList<>(), pairs = new ArrayList<>();
            for (int b = chainStart; b < boneCount; b++) {
                singles.add(b);
                if (parent[b] >= chainStart) pairs.add(b);
            }
            shuffle(singles);
            shuffle(pairs);
            int pairCursor = 0, singleCursor = 0;
            for (int i = 0; i < c.ikConstraints; i++) {
                if (i % 2 == 0) {
                    while (used[pairs.get(pairCursor)] || used[parent[pairs.get(pairCursor)]]) pairCursor++;
                    int child = pairs.get(pairCursor);
                    used[child] = used[parent[child]] = true;
                    ikBones.add(new int[]{parent[child], child});
                } else {
                    while (used[singles.get(singleCursor)]) singleCursor++;
                    int b = singles.get(singleCursor);
                    used[b] = true;
                    ikBones.add(new int[]{b});
                }
            }
            for (int i = 0; i < c.transformConstraints; i++) {
                while (used[singles.get(singleCursor)]) singleCursor++;
                int b = singles.get(singleCursor);
                used[b] = true;
                transformBones.add(new int[]{b});
            }
            for (int i = 0; i < c.pathConstraints; i++) {
                while (used[pairs.get(pairCursor)] || used[parent[pairs.get(pairCursor)]]) pairCursor++;
                int child = pairs.get(pairCursor);
                used[child] = used[parent[child]] = true;
                pathBones.add(new int[]{parent[child], child});
            }
            if (regular <= 0) throw new IllegalStateException();
        }

        void shuffle(List<Integer> list) {
            for (int i = list.size() - 1; i > 0; i--) {
                int j = rnd.nextInt(i + 1);
                Integer t = list.get(i);
                list.set(i, list.get(j));
                list.set(j, t);
            }
        }

        void writeConstraints(Out out) throws IOException {
            int order = 0;
            out.s("\"ik\": [\n");
            for (int i = 0; i < c.ikConstraints; i++) {
                out.s("{ \"name\": \"ik").s(two(i)).s("\", \"order\": ").i(order++).s(", \"bones\": ").boneList(boneName, ikBones.get(i)).s(", \"target\": \"")
                        .s(boneName[ikTargetStart + i]).s("\", \"mix\": 1, \"bendPositive\": ").s(i % 4 < 2 ? "true" : "false").s(" }").s(i + 1 < c.ikConstraints ? ",\n" : "\n");
            }
            out.s("],\n\"transform\": [\n");
            for (int i = 0; i < c.transformConstraints; i++) {
                out.s("{ \"name\": \"transform").s(two(i)).s("\", \"order\": ").i(order++).s(", \"bones\": ").boneList(boneName, transformBones.get(i)).s(", \"target\": \"")
                        .s(boneName[transformTargetStart + i]).s("\", \"rotation\": ").i(i % 7).s(", \"rotateMix\": 0.5, \"translateMix\": 0.6, \"scaleMix\": 0.4, \"shearMix\": 0.3 }")
                        .s(i + 1 < c.transformConstraints ? ",\n" : "\n");
            }
            out.s("],\n\"path\": [\n");
            for (int i = 0; i < c.pathConstraints; i++) {
                out.s("{ \"name\": \"path").s(two(i)).s("\", \"order\": ").i(order++).s(", \"bones\": ").boneList(boneName, pathBones.get(i)).s(", \"target\": \"path_slot").i(i)
                        .s("\", \"spacingMode\": \"fixed\", \"rotateMode\": \"chain\", \"rotation\": 5, \"position\": 0.25, \"spacing\": 12, \"rotateMix\": 0.9, \"translateMix\": 0.8 }")
                        .s(i + 1 < c.pathConstraints ? ",\n" : "\n");
            }
            out.s("],\n");
        }

        // ---- skins

        void writeSkins(Out out) throws IOException {
            out.s("\"skins\": [\n{ \"name\": \"default\", \"attachments\": {\n");
            for (int s = 0; s < slotCount; s++) {
                out.s("\"").s(slotName[s]).s("\": { \"").s(attachmentName[s]).s("\": ");
                if (s >= c.regionSlots + c.meshSlots) { // path attachment, shaped like the one in the fixture
                    int p = s - c.regionSlots - c.meshSlots;
                    out.s("{ \"type\": \"path\", \"vertexCount\": 6, \"lengths\": [ 0, 100 ], \"vertices\": [ 0, 0, 10, ").i(p * 5).s(", 30, 0, 70, 30, 90, 30, 100, ").i(30 + p * 5).s(" ], \"color\": \"ff00ffff\" }");
                } else if (slotIsMesh[s]) {
                    out.s(meshJson[s]);
                } else {
                    out.s("{ \"path\": \"").s(imageName(slotImage[s])).s("\", \"x\": ").i(rnd.nextInt(7) - 3).s(", \"y\": ").i(rnd.nextInt(7) - 3).s(", \"rotation\": ").i(rnd.nextInt(41) - 20)
                            .s(", \"width\": ").n(regionWidth[s]).s(", \"height\": ").n(regionHeight[s]).s(" }");
                }
                out.s(" }").s(s + 1 < slotCount ? ",\n" : "\n");
            }
            out.s("} }");
            String[] suffix = {"_a", "_b", "_c", "_d", "_e", "_f"};
            for (int k = 0; k < c.extraSkins; k++) {
                out.s(",\n{ \"name\": \"skin").s(suffix[k]).s("\", \"attachments\": {\n");
                for (int j = 0; j < c.skinOverrides; j++) {
                    int s = regionSlotList.get((k * 17 + j * 11) % regionSlotList.size());
                    out.s("\"").s(slotName[s]).s("\": { \"").s(attachmentName[s]).s("\": { \"name\": \"").s(attachmentName[s]).s(suffix[k]).s("\", \"path\": \"")
                            .s(imageName((slotImage[s] + 1 + k) % c.images)).s("\", \"width\": ").n(regionWidth[s] + 6).s(", \"height\": ").n(regionHeight[s] + 6).s(" } }")
                            .s(j + 1 < c.skinOverrides ? ",\n" : "\n");
                }
                out.s("} }");
            }
            out.s("\n],\n");
        }

        // ---- animations

        void writeAnimation(Out out, int a) throws IOException {
            Random r = new Random(SEED + 1000 + a);
            long durationMillis = Math.round(c.durationSeconds * 1000.0);
            out.s("\"anim").s(two(a)).s("\": {\n\"slots\": {\n");
            int colorInterval = c.colorKeyIntervalMillis[a % c.colorKeyIntervalMillis.length];
            for (int k = 0; k < c.colorSlots; k++) {
                int s = (k * 4 + k % 2) % (c.regionSlots + c.meshSlots);
                out.s("\"").s(slotName[s]).s("\": { \"color\": [");
                for (long t = 0; t <= durationMillis; t += colorInterval) {
                    out.s(t == 0 ? "\n" : ",\n").s("{ \"time\": ").millis(t).s(", \"color\": \"");
                    hex(out, 160 + r.nextInt(96));
                    hex(out, 160 + r.nextInt(96));
                    hex(out, 160 + r.nextInt(96));
                    hex(out, 255 - r.nextInt(40));
                    out.s("\"");
                    curve(out, r, t + colorInterval <= durationMillis);
                    out.s(" }");
                }
                out.s(" ] }").s(k + 1 < c.colorSlots ? ",\n" : "\n");
            }
            out.s("},\n\"bones\": {\n");
            int interval = c.boneKeyIntervalMillis;
            for (int b = 0; b < boneCount; b++) {
                out.s("\"").s(boneName[b]).s("\": {\n\"rotate\": [");
                for (long t = 0; t <= durationMillis; t += interval) {
                    out.s(t == 0 ? "\n" : ",\n").s("{ \"time\": ").millis(t).s(", \"angle\": ").n((r.nextDouble() - 0.5) * 24.0);
                    curve(out, r, t + interval <= durationMillis);
                    out.s(" }");
                }
                out.s(" ],\n\"translate\": [");
                for (long t = 0; t <= durationMillis; t += interval) {
                    out.s(t == 0 ? "\n" : ",\n").s("{ \"time\": ").millis(t).s(", \"x\": ").n((r.nextDouble() - 0.5) * 8.0).s(", \"y\": ").n((r.nextDouble() - 0.5) * 8.0);
                    curve(out, r, t + interval <= durationMillis);
                    out.s(" }");
                }
                out.s(" ],\n\"scale\": [");
                for (long t = 0; t <= durationMillis; t += interval) {
                    out.s(t == 0 ? "\n" : ",\n").s("{ \"time\": ").millis(t).s(", \"x\": ").n(1.0 + (r.nextDouble() - 0.5) * 0.2).s(", \"y\": ").n(1.0 + (r.nextDouble() - 0.5) * 0.2);
                    curve(out, r, t + interval <= durationMillis);
                    out.s(" }");
                }
                out.s(" ]\n}").s(b + 1 < boneCount ? ",\n" : "\n");
            }
            out.s("},\n\"deform\": { \"default\": {\n");
            for (int k = 0; k < c.deformMeshes; k++) {
                int s = meshSlotList.get(k * (c.meshSlots / Math.max(1, c.deformMeshes)));
                out.s("\"").s(slotName[s]).s("\": { \"").s(attachmentName[s]).s("\": [");
                int window = Math.min(c.deformWindow, meshDeformLength[s]);
                for (long t = 0; t <= durationMillis; t += c.deformKeyIntervalMillis) {
                    out.s(t == 0 ? "\n" : ",\n").s("{ \"time\": ").millis(t);
                    if (t != 0 && t + c.deformKeyIntervalMillis <= durationMillis) { // the first and last key leave the mesh as it is
                        int offset = r.nextInt((meshDeformLength[s] - window) / 2 + 1) * 2;
                        out.s(", \"offset\": ").i(offset).s(", \"vertices\": [");
                        for (int q = 0; q < window; q++) out.s(q > 0 ? ", " : "").n((r.nextDouble() - 0.5) * 6.0);
                        out.s("]");
                    }
                    curve(out, r, t + c.deformKeyIntervalMillis <= durationMillis);
                    out.s(" }");
                }
                out.s(" ] }").s(k + 1 < c.deformMeshes ? ",\n" : "\n");
            }
            out.s("} }\n}");
        }

        /** Linear (nothing written) for 70% of the keys, stepped for 15%, a bezier curve for 15%. The last key has no curve. */
        void curve(Out out, Random r, boolean hasNext) throws IOException {
            if (!hasNext) return;
            int roll = r.nextInt(20);
            if (roll < 14) return;
            if (roll < 17) {
                out.s(", \"curve\": \"stepped\"");
                return;
            }
            out.s(", \"curve\": ").n(0.1 + r.nextDouble() * 0.35).s(", \"c2\": ").n(-0.2 + r.nextDouble() * 0.6).s(", \"c3\": ").n(0.55 + r.nextDouble() * 0.35).s(", \"c4\": ").n(0.6 + r.nextDouble() * 0.6);
        }
    }

    // ------------------------------------------------------------------ text helpers

    private static void hex(Out out, int value) throws IOException {
        out.s(Integer.toHexString(256 + value).substring(1));
    }

    private static String two(int i) {
        return i < 10 ? "0" + i : Integer.toString(i);
    }

    private static String three(int i) {
        return i < 10 ? "00" + i : i < 100 ? "0" + i : Integer.toString(i);
    }

    /** At most three decimals, trailing zeros dropped, always '.', so the text does not depend on the JDK or the locale. */
    static void num(StringBuilder sb, double value) {
        long m = Math.round(value * 1000.0);
        if (m < 0) {
            sb.append('-');
            m = -m;
        }
        sb.append(m / 1000);
        long frac = m % 1000;
        if (frac == 0) return;
        sb.append('.');
        sb.append((char)('0' + frac / 100));
        if (frac % 100 == 0) return;
        sb.append((char)('0' + frac / 10 % 10));
        if (frac % 10 == 0) return;
        sb.append((char)('0' + frac % 10));
    }

    /** Buffered UTF-8 text output with the few formatting helpers the generator needs. */
    private static final class Out implements AutoCloseable {
        private final Writer writer;
        private final StringBuilder sb = new StringBuilder(1 << 17);

        Out(java.io.OutputStream stream) {
            writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
        }

        Out s(String text) throws IOException {
            sb.append(text);
            if (sb.length() > 1 << 16) flush();
            return this;
        }

        Out i(long value) throws IOException {
            sb.append(value);
            return this;
        }

        Out n(double value) throws IOException {
            num(sb, value);
            return this;
        }

        /** Seconds from milliseconds, e.g. 1200 -> 1.2 */
        Out millis(long millis) throws IOException {
            sb.append(millis / 1000);
            long frac = millis % 1000;
            if (frac != 0) {
                String f = Long.toString(1000 + frac).substring(1);
                int end = 3;
                while (f.charAt(end - 1) == '0') end--;
                sb.append('.').append(f, 0, end);
            }
            return this;
        }

        Out boneList(String[] names, int[] bones) throws IOException {
            sb.append("[ ");
            for (int k = 0; k < bones.length; k++) sb.append(k > 0 ? ", \"" : "\"").append(names[bones[k]]).append('"');
            sb.append(" ]");
            return this;
        }

        void flush() throws IOException {
            writer.write(sb.toString());
            sb.setLength(0);
        }

        @Override
        public void close() throws IOException {
            flush();
            writer.close();
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[1 << 16];
            int count;
            while ((count = in.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        return hex(digest.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(Integer.toHexString(256 + (b & 0xff)).substring(1));
        return sb.toString();
    }
}
