package org.rigflow.editor.agent;

import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.live.StagePostProcessConfig;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.mesh.WeightedVertexData;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Pure Java2D headless rig preview renderer (zero OpenGL required).
 * Produces anti-aliased PNG snapshots of slot sprites/meshes, bone hierarchies,
 * coordinate grids, labels, warp deformer lattices, weight heatmaps, and broadcast
 * chroma/alpha backgrounds so multimodal LLMs can visually verify rigs on headless servers.
 *
 * <p>Bones are drawn in the animate pose, which holds what puppet parameters did to the rig, and warp deformers
 * bend the art as they do in the editor viewport. Constraints are not solved.
 */
public final class HeadlessRigPreviewRenderer {
    public record RenderOptions(
            int width,
            int height,
            boolean transparentBg,
            boolean drawGrid,
            boolean drawBones,
            boolean drawLabels,
            float scale) {
        public static RenderOptions defaults() {
            return new RenderOptions(512, 512, false, true, true, true, 1.0f);
        }
    }

    public record RichRenderOptions(
            RenderOptions base,
            Path imagesRoot,
            boolean drawSlotTextures,
            boolean drawWarpGrids,
            boolean drawWeightHeatmap,
            StagePostProcessConfig.OutputMode backgroundMode) {
        public static RichRenderOptions fromBase(RenderOptions base) {
            RenderOptions b = base == null ? RenderOptions.defaults() : base;
            return new RichRenderOptions(
                    b,
                    null,
                    true,
                    true,
                    false,
                    b.transparentBg()
                            ? StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA
                            : StagePostProcessConfig.OutputMode.NORMAL);
        }
    }

    private HeadlessRigPreviewRenderer() {}

    public static BufferedImage renderToImage(SkeletonModel skeleton, RenderOptions options) {
        return renderRichToImage(skeleton, RichRenderOptions.fromBase(options));
    }

    public static Path renderToPngFile(SkeletonModel skeleton, Path outputPng, RenderOptions options) throws IOException {
        return renderRichToPng(skeleton, outputPng, RichRenderOptions.fromBase(options));
    }

    public static Path renderRichToPng(SkeletonModel skeleton, Path outputPng, RichRenderOptions options) throws IOException {
        if (outputPng.getParent() != null) {
            Files.createDirectories(outputPng.getParent());
        }
        BufferedImage img = renderRichToImage(skeleton, options);
        ImageIO.write(img, "PNG", outputPng.toFile());
        return outputPng;
    }

    public static BufferedImage renderRichToImage(SkeletonModel skeleton, RichRenderOptions richOpts) {
        RichRenderOptions ro = richOpts == null ? RichRenderOptions.fromBase(null) : richOpts;
        RenderOptions opts = ro.base() == null ? RenderOptions.defaults() : ro.base();
        int w = Math.max(64, Math.min(2048, opts.width()));
        int h = Math.max(64, Math.min(2048, opts.height()));
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            StagePostProcessConfig.OutputMode bgMode = ro.backgroundMode() == null
                    ? (opts.transparentBg() ? StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA : StagePostProcessConfig.OutputMode.NORMAL)
                    : ro.backgroundMode();
            if (bgMode == StagePostProcessConfig.OutputMode.CHROMA_GREEN) {
                g.setColor(new Color(0, 255, 0, 255));
                g.fillRect(0, 0, w, h);
            } else if (bgMode == StagePostProcessConfig.OutputMode.CHROMA_MAGENTA) {
                g.setColor(new Color(255, 0, 255, 255));
                g.fillRect(0, 0, w, h);
            } else if (bgMode != StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA && !opts.transparentBg()) {
                g.setColor(new Color(0x0F172A));
                g.fillRect(0, 0, w, h);
            }

            float cx = w * 0.5f;
            float cy = h * 0.72f;
            float scale = Math.max(0.05f, opts.scale());

            if (opts.drawGrid() && bgMode == StagePostProcessConfig.OutputMode.NORMAL && !opts.transparentBg()) {
                g.setColor(new Color(0x1E293B));
                int step = 32;
                for (int x = 0; x < w; x += step) g.drawLine(x, 0, x, h);
                for (int y = 0; y < h; y += step) g.drawLine(0, y, w, y);
                g.setColor(new Color(0x334155));
                g.drawLine(Math.round(cx), 0, Math.round(cx), h);
                g.drawLine(0, Math.round(cy), w, Math.round(cy));
            }

            if (skeleton != null) {
                BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
                WarpDeformerManager.BonePose bones = name -> {
                    BoneModel bone = skeleton.findBone(name);
                    return bone == null ? null : world.of(bone);
                };
                // Draw slot attachments (transformed PNG sprites or triangulated meshes)
                for (SlotModel slot : BoneWorldMatrix.slotsBackToFront(skeleton)) {
                    if (slot == null || !slot.visible) continue;
                    AttachmentModel att = slot.activeAttachment;
                    if (att == null) continue;

                    if (att instanceof RegionAttachmentModel reg) {
                        BufferedImage sprite = ro.drawSlotTextures()
                                ? loadPng(skeleton, ro.imagesRoot(), reg.imagePath, reg.name, slot.name)
                                : null;
                        float[] pts = world.regionCorners(slot, reg);
                        WarpDeformerManager.applyToSlotVertices(skeleton.name, slot.name, pts, 0, 4, 2, bones);
                        toImage(pts, cx, cy, scale);
                        if (sprite != null) {
                            drawTexturedTriangles(g, sprite, pts, REGION_UVS, REGION_TRIANGLES);
                        } else {
                            Path2D quad = polygon(pts, 0, 1, 2, 3);
                            g.setColor(new Color(0x38BDF866, true));
                            g.fill(quad);
                            g.setColor(new Color(0x38BDF8));
                            g.draw(quad);
                        }
                    } else if (att instanceof MeshAttachmentModel mesh && mesh.triangles != null && mesh.triangles.size >= 3) {
                        BufferedImage sprite = ro.drawSlotTextures()
                                && mesh.regionUvs != null && mesh.regionUvs.size == mesh.vertices.size
                                ? loadPng(skeleton, ro.imagesRoot(), mesh.imagePath, mesh.name, slot.name)
                                : null;
                        float[] pts = world.meshVertices(slot, mesh);
                        WarpDeformerManager.applyToSlotVertices(skeleton.name, slot.name, pts, 0, pts.length / 2, 2, bones);
                        toImage(pts, cx, cy, scale);
                        if (sprite != null) {
                            drawTexturedTriangles(g, sprite, pts, mesh.regionUvs.toArray(), mesh.triangles.toArray());
                        } else {
                            for (int ti = 0; ti + 2 < mesh.triangles.size; ti += 3) {
                                int i0 = mesh.triangles.get(ti);
                                int i1 = mesh.triangles.get(ti + 1);
                                int i2 = mesh.triangles.get(ti + 2);
                                if (Math.max(i0, Math.max(i1, i2)) * 2 + 1 >= pts.length) continue;
                                Path2D triangle = polygon(pts, i0, i1, i2);
                                g.setColor(new Color(0x34D39955, true));
                                g.fill(triangle);
                                g.setColor(new Color(0x34D399));
                                g.draw(triangle);
                            }
                        }
                        if (ro.drawWeightHeatmap() && mesh.weighted && mesh.weights != null && mesh.weights.weights != null) {
                            int vCount = mesh.vertices.size / 2;
                            for (int vi = 0; vi < vCount && vi < mesh.weights.weights.size; vi++) {
                                WeightedVertexData wd = mesh.weights.weights.get(vi);
                                float topW = 0.0f;
                                if (wd != null && wd.floatItems != null) {
                                    for (int bi = 0; bi < wd.floatItems.size; bi++) {
                                        topW = Math.max(topW, wd.floatItems.get(bi));
                                    }
                                }
                                float t = Math.max(0.0f, Math.min(1.0f, topW));
                                Color heat = new Color(Math.round(255 * t), Math.round(120 + 135 * (1 - t)), Math.round(255 * (1 - t)));
                                g.setColor(heat);
                                g.fillOval(Math.round(pts[vi * 2]) - 3, Math.round(pts[vi * 2 + 1]) - 3, 6, 6);
                            }
                        }
                    }
                }

                // Draw active warp deformer lattice overlays
                if (ro.drawWarpGrids()) {
                    List<WarpDeformer> warps = WarpDeformerManager.forSkeleton(skeleton.name);
                    g.setStroke(new BasicStroke(1.2f));
                    for (WarpDeformer d : warps) {
                        if (d == null || !d.enabled || d.controlPoints == null) continue;
                        g.setColor(new Color(0x38BDF8AA, true));
                        float[] lattice = d.controlPoints;
                        float[] motion = WarpDeformerManager.anchorMotion(d, bones);
                        if (motion != null) {
                            lattice = lattice.clone();
                            BoneWorldMatrix.transform(motion, lattice);
                        }
                        for (int r = 0; r < d.rows; r++) {
                            for (int c = 0; c < d.cols; c++) {
                                int i = (r * d.cols + c) * 2;
                                float x0 = cx + lattice[i] * scale;
                                float y0 = cy - lattice[i + 1] * scale;
                                if (c + 1 < d.cols) {
                                    int ni = (r * d.cols + (c + 1)) * 2;
                                    g.draw(new Line2D.Float(x0, y0,
                                            cx + lattice[ni] * scale, cy - lattice[ni + 1] * scale));
                                }
                                if (r + 1 < d.rows) {
                                    int ni = ((r + 1) * d.cols + c) * 2;
                                    g.draw(new Line2D.Float(x0, y0,
                                            cx + lattice[ni] * scale, cy - lattice[ni + 1] * scale));
                                }
                                g.fillOval(Math.round(x0 - 2), Math.round(y0 - 2), 4, 4);
                            }
                        }
                    }
                }

                // Draw bone hierarchy overlay
                if (opts.drawBones()) {
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                    for (BoneModel b : skeleton.bones) {
                        if (b == null) continue;
                        float[] m = world.of(b);
                        double rotRad = Math.atan2(m[2], m[0]);
                        float len = Math.max(12.0f, b.length) * scale;
                        float x0 = cx + m[4] * scale;
                        float y0 = cy - m[5] * scale;
                        float x1 = x0 + (float) Math.cos(rotRad) * len;
                        float y1 = y0 - (float) Math.sin(rotRad) * len;
                        if (b.parent != null) {
                            float[] pm = world.of(b.parent);
                            g.setStroke(new BasicStroke(1.0f));
                            g.setColor(new Color(0x64748B));
                            g.draw(new Line2D.Float(cx + pm[4] * scale, cy - pm[5] * scale, x0, y0));
                        }
                        g.setStroke(new BasicStroke(2.2f));
                        g.setColor(new Color(0x22D3EE));
                        g.draw(new Line2D.Float(x0, y0, x1, y1));
                        g.setColor(new Color(0xF8FAFC));
                        g.fillOval(Math.round(x0 - 3), Math.round(y0 - 3), 6, 6);
                        if (opts.drawLabels() && b.name != null) {
                            g.setColor(new Color(0xE2E8F0));
                            g.drawString(b.name, x0 + 5, y0 - 4);
                        }
                    }
                }
            }
        } finally {
            g.dispose();
        }
        return img;
    }

    private static BufferedImage loadPng(SkeletonModel sk, Path explicitRoot, String imagePath, String attName, String slotName) {
        String[] candidates = { imagePath, attName, slotName };
        Path skelBase = (sk != null && sk.imagesPath != null && !sk.imagesPath.isBlank()) ? Path.of(sk.imagesPath) : null;
        for (String name : candidates) {
            if (name == null || name.isBlank()) continue;
            for (String suffix : new String[] { "", ".png" }) {
                String rel = name.endsWith(".png") && !suffix.isEmpty() ? name : name + suffix;
                Path[] paths = {
                    Path.of(rel),
                    explicitRoot != null ? explicitRoot.resolve(rel) : null,
                    skelBase != null ? skelBase.resolve(rel) : null
                };
                for (Path cand : paths) {
                    if (cand == null) continue;
                    try {
                        if (Files.isRegularFile(cand)) {
                            BufferedImage loaded = ImageIO.read(cand.toFile());
                            if (loaded != null) return loaded;
                        }
                    } catch (IOException ignored) {
                        // try next candidate
                    }
                }
            }
        }
        return null;
    }

    /** Corners in {@link BoneWorldMatrix#regionCorners} order: bottom left, bottom right, top right, top left. */
    private static final float[] REGION_UVS = { 0, 1, 1, 1, 1, 0, 0, 0 };
    private static final short[] REGION_TRIANGLES = { 0, 1, 2, 2, 3, 0 };

    /** World {@code x, y} pairs (y up) to image pixels (y down), in place. */
    private static void toImage(float[] pts, float cx, float cy, float scale) {
        for (int i = 0; i + 1 < pts.length; i += 2) {
            pts[i] = cx + pts[i] * scale;
            pts[i + 1] = cy - pts[i + 1] * scale;
        }
    }

    private static Path2D polygon(float[] pts, int... indices) {
        Path2D path = new Path2D.Float();
        for (int i = 0; i < indices.length; i++) {
            float x = pts[indices[i] * 2];
            float y = pts[indices[i] * 2 + 1];
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.closePath();
        return path;
    }

    /** Draws an image over triangles, one affine map each. A quad that is still a parallelogram needs only one. */
    private static void drawTexturedTriangles(Graphics2D g, BufferedImage image, float[] pts, float[] uvs, short[] triangles) {
        if (triangles == REGION_TRIANGLES
                && Math.abs(pts[0] + pts[4] - pts[2] - pts[6]) < 0.01f
                && Math.abs(pts[1] + pts[5] - pts[3] - pts[7]) < 0.01f) {
            AffineTransform map = imageToTriangle(image, pts, uvs, 0, 1, 2);
            if (map != null) g.drawImage(image, map, null);
            return;
        }
        // Clip shapes are not antialiased, so neighbouring triangles neither overlap nor leave a blended seam.
        Shape clip = g.getClip();
        for (int t = 0; t + 2 < triangles.length; t += 3) {
            int i0 = triangles[t] & 0xFFFF;
            int i1 = triangles[t + 1] & 0xFFFF;
            int i2 = triangles[t + 2] & 0xFFFF;
            if (Math.max(i0, Math.max(i1, i2)) * 2 + 1 >= pts.length) continue;
            AffineTransform map = imageToTriangle(image, pts, uvs, i0, i1, i2);
            if (map == null) continue;
            g.setClip(clip);
            g.clip(polygon(pts, i0, i1, i2));
            g.drawImage(image, map, null);
        }
        g.setClip(clip);
    }

    /** The affine map from image pixels to the triangle, or null when the triangle covers no image area. */
    private static AffineTransform imageToTriangle(BufferedImage image, float[] pts, float[] uvs, int i0, int i1, int i2) {
        double w = image.getWidth();
        double h = image.getHeight();
        double u0 = uvs[i0 * 2] * w, v0 = uvs[i0 * 2 + 1] * h;
        double u1 = uvs[i1 * 2] * w - u0, v1 = uvs[i1 * 2 + 1] * h - v0;
        double u2 = uvs[i2 * 2] * w - u0, v2 = uvs[i2 * 2 + 1] * h - v0;
        double det = u1 * v2 - u2 * v1;
        if (Math.abs(det) < 1.0E-9) return null;
        double x0 = pts[i0 * 2], y0 = pts[i0 * 2 + 1];
        double x1 = pts[i1 * 2] - x0, y1 = pts[i1 * 2 + 1] - y0;
        double x2 = pts[i2 * 2] - x0, y2 = pts[i2 * 2 + 1] - y0;
        double m00 = (x1 * v2 - x2 * v1) / det;
        double m01 = (x2 * u1 - x1 * u2) / det;
        double m10 = (y1 * v2 - y2 * v1) / det;
        double m11 = (y2 * u1 - y1 * u2) / det;
        return new AffineTransform(m00, m10, m01, m11, x0 - m00 * u0 - m01 * v0, y0 - m10 * u0 - m11 * v0);
    }
}
