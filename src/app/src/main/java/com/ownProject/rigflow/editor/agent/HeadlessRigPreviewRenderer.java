package com.ownProject.rigflow.editor.agent;

import com.ownProject.rigflow.editor.deform.WarpDeformer;
import com.ownProject.rigflow.editor.deform.WarpDeformerManager;
import com.ownProject.rigflow.editor.live.StagePostProcessConfig;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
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
                // Draw slot attachments (transformed PNG sprites or triangulated meshes)
                for (SlotModel slot : skeleton.slots) {
                    if (slot == null || !slot.visible) continue;
                    AttachmentModel att = slot.activeAttachment;
                    if (att == null) continue;
                    BoneModel bone = slot.bone;
                    float[] bo = bone != null ? worldOrigin(bone) : new float[] { 0, 0 };
                    float boneRotDeg = bone != null ? worldRotation(bone) : 0.0f;
                    float[] boneScale = bone != null ? worldScale(bone) : new float[] { 1, 1 };
                    float sx = cx + bo[0] * scale;
                    float sy = cy - bo[1] * scale;

                    if (att instanceof RegionAttachmentModel reg) {
                        BufferedImage sprite = ro.drawSlotTextures()
                                ? loadPng(skeleton, ro.imagesRoot(), reg.imagePath, reg.name, slot.name)
                                : null;
                        float rw = Math.max(8.0f, reg.width * reg.scaleX * Math.abs(boneScale[0]) * scale);
                        float rh = Math.max(8.0f, reg.height * reg.scaleY * Math.abs(boneScale[1]) * scale);
                        float px = sx + reg.x * scale;
                        float py = sy - reg.y * scale;
                        float totalRotRad = (float) Math.toRadians(-(boneRotDeg + reg.rotation));
                        AffineTransform saved = g.getTransform();
                        g.translate(px, py);
                        g.rotate(totalRotRad);
                        if (sprite != null) {
                            g.drawImage(sprite, Math.round(-rw * 0.5f), Math.round(-rh * 0.5f),
                                    Math.round(rw), Math.round(rh), null);
                        } else {
                            g.setColor(new Color(0x38BDF866, true));
                            g.fillRect(Math.round(-rw * 0.5f), Math.round(-rh * 0.5f), Math.round(rw), Math.round(rh));
                            g.setColor(new Color(0x38BDF8));
                            g.drawRect(Math.round(-rw * 0.5f), Math.round(-rh * 0.5f), Math.round(rw), Math.round(rh));
                        }
                        g.setTransform(saved);
                    } else if (att instanceof MeshAttachmentModel mesh && mesh.triangles != null && mesh.triangles.size >= 3) {
                        g.setColor(new Color(0x34D39955, true));
                        for (int ti = 0; ti + 2 < mesh.triangles.size; ti += 3) {
                            int i0 = mesh.triangles.get(ti) * 2;
                            int i1 = mesh.triangles.get(ti + 1) * 2;
                            int i2 = mesh.triangles.get(ti + 2) * 2;
                            if (i2 + 1 >= mesh.vertices.size) continue;
                            int[] xs = {
                                Math.round(sx + mesh.vertices.get(i0) * scale),
                                Math.round(sx + mesh.vertices.get(i1) * scale),
                                Math.round(sx + mesh.vertices.get(i2) * scale)
                            };
                            int[] ys = {
                                Math.round(sy - mesh.vertices.get(i0 + 1) * scale),
                                Math.round(sy - mesh.vertices.get(i1 + 1) * scale),
                                Math.round(sy - mesh.vertices.get(i2 + 1) * scale)
                            };
                            g.fillPolygon(xs, ys, 3);
                            g.setColor(new Color(0x34D399));
                            g.drawPolygon(xs, ys, 3);
                            g.setColor(new Color(0x34D39955, true));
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
                                int vx = Math.round(sx + mesh.vertices.get(vi * 2) * scale);
                                int vy = Math.round(sy - mesh.vertices.get(vi * 2 + 1) * scale);
                                g.fillOval(vx - 3, vy - 3, 6, 6);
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
                        for (int r = 0; r < d.rows; r++) {
                            for (int c = 0; c < d.cols; c++) {
                                int i = (r * d.cols + c) * 2;
                                float x0 = cx + d.controlPoints[i] * scale;
                                float y0 = cy - d.controlPoints[i + 1] * scale;
                                if (c + 1 < d.cols) {
                                    int ni = (r * d.cols + (c + 1)) * 2;
                                    g.draw(new Line2D.Float(x0, y0,
                                            cx + d.controlPoints[ni] * scale, cy - d.controlPoints[ni + 1] * scale));
                                }
                                if (r + 1 < d.rows) {
                                    int ni = ((r + 1) * d.cols + c) * 2;
                                    g.draw(new Line2D.Float(x0, y0,
                                            cx + d.controlPoints[ni] * scale, cy - d.controlPoints[ni + 1] * scale));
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
                        float[] o = worldOrigin(b);
                        float rotRad = (float) Math.toRadians(worldRotation(b));
                        float len = Math.max(12.0f, b.length) * scale;
                        float x0 = cx + o[0] * scale;
                        float y0 = cy - o[1] * scale;
                        float x1 = x0 + (float) Math.cos(rotRad) * len;
                        float y1 = y0 - (float) Math.sin(rotRad) * len;
                        if (b.parent != null) {
                            float[] po = worldOrigin(b.parent);
                            g.setStroke(new BasicStroke(1.0f));
                            g.setColor(new Color(0x64748B));
                            g.draw(new Line2D.Float(cx + po[0] * scale, cy - po[1] * scale, x0, y0));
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

    private static float[] worldOrigin(BoneModel b) {
        float x = 0.0f, y = 0.0f;
        BoneModel cur = b;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            x += cur.setupX + cur.animateX;
            y += cur.setupY + cur.animateY;
            cur = cur.parent;
        }
        return new float[] { x, y };
    }

    private static float worldRotation(BoneModel b) {
        float r = 0.0f;
        BoneModel cur = b;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            r += cur.setupRotation + cur.animateRotation;
            cur = cur.parent;
        }
        return r;
    }

    private static float[] worldScale(BoneModel b) {
        float sx = 1.0f, sy = 1.0f;
        BoneModel cur = b;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            sx *= cur.setupScaleX == 0.0f ? 1.0f : cur.setupScaleX;
            sy *= cur.setupScaleY == 0.0f ? 1.0f : cur.setupScaleY;
            cur = cur.parent;
        }
        return new float[] { sx, sy };
    }
}
