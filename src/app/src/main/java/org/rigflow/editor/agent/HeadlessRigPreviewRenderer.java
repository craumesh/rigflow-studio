package org.rigflow.editor.agent;

import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.live.StagePostProcessConfig;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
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
            if (skeleton != null) {
                float[] yBounds = computeVerticalWorldBounds(skeleton);
                if (yBounds != null) {
                    float minWorldY = yBounds[0];
                    float maxWorldY = yBounds[1];
                    if (cy - maxWorldY * scale < 16.0f && minWorldY >= -64.0f) {
                        cy = Math.min(h * 0.94f, maxWorldY * scale + 16.0f);
                    }
                }
            }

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
                    AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(bone, true);

                    if (att instanceof RegionAttachmentModel reg) {
                        BufferedImage sprite = ro.drawSlotTextures()
                                ? loadPng(skeleton, ro.imagesRoot(), reg.imagePath, reg.name, slot.name)
                                : null;
                        float rw = Math.max(8.0f, reg.width * reg.scaleX * Math.abs(tf.worldScaleX()) * scale);
                        float rh = Math.max(8.0f, reg.height * reg.scaleY * Math.abs(tf.worldScaleY()) * scale);
                        float wx = tf.localToWorldX(reg.x, reg.y);
                        float wy = tf.localToWorldY(reg.x, reg.y);
                        float px = cx + wx * scale;
                        float py = cy - wy * scale;
                        float totalRotRad = (float) Math.toRadians(-(tf.worldRotation() + reg.rotation));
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
                        BufferedImage sprite = ro.drawSlotTextures()
                                ? loadPng(skeleton, ro.imagesRoot(), mesh.imagePath, mesh.name, slot.name)
                                : null;
                        boolean canTexture = sprite != null && mesh.regionUvs != null && mesh.regionUvs.size >= mesh.vertices.size;
                        float imgW = canTexture ? Math.max(1.0f, sprite.getWidth() - 1.0f) : 1.0f;
                        float imgH = canTexture ? Math.max(1.0f, sprite.getHeight() - 1.0f) : 1.0f;

                        for (int ti = 0; ti + 2 < mesh.triangles.size; ti += 3) {
                            int i0 = mesh.triangles.get(ti) * 2;
                            int i1 = mesh.triangles.get(ti + 1) * 2;
                            int i2 = mesh.triangles.get(ti + 2) * 2;
                            if (i0 + 1 >= mesh.vertices.size || i1 + 1 >= mesh.vertices.size || i2 + 1 >= mesh.vertices.size) {
                                continue;
                            }
                            float x0 = cx + tf.localToWorldX(mesh.vertices.get(i0), mesh.vertices.get(i0 + 1)) * scale;
                            float y0 = cy - tf.localToWorldY(mesh.vertices.get(i0), mesh.vertices.get(i0 + 1)) * scale;
                            float x1 = cx + tf.localToWorldX(mesh.vertices.get(i1), mesh.vertices.get(i1 + 1)) * scale;
                            float y1 = cy - tf.localToWorldY(mesh.vertices.get(i1), mesh.vertices.get(i1 + 1)) * scale;
                            float x2 = cx + tf.localToWorldX(mesh.vertices.get(i2), mesh.vertices.get(i2 + 1)) * scale;
                            float y2 = cy - tf.localToWorldY(mesh.vertices.get(i2), mesh.vertices.get(i2 + 1)) * scale;

                            if (canTexture) {
                                float u0 = mesh.regionUvs.get(i0) * imgW;
                                float v0 = mesh.regionUvs.get(i0 + 1) * imgH;
                                float u1 = mesh.regionUvs.get(i1) * imgW;
                                float v1 = mesh.regionUvs.get(i1 + 1) * imgH;
                                float u2 = mesh.regionUvs.get(i2) * imgW;
                                float v2 = mesh.regionUvs.get(i2 + 1) * imgH;
                                drawTexturedTriangle(g, sprite, u0, v0, u1, v1, u2, v2, x0, y0, x1, y1, x2, y2);
                                if (opts.drawBones()) {
                                    g.setStroke(new BasicStroke(0.75f));
                                    g.setColor(new Color(0x34D39955, true));
                                    g.draw(new Line2D.Float(x0, y0, x1, y1));
                                    g.draw(new Line2D.Float(x1, y1, x2, y2));
                                    g.draw(new Line2D.Float(x2, y2, x0, y0));
                                }
                            } else {
                                int[] xs = { Math.round(x0), Math.round(x1), Math.round(x2) };
                                int[] ys = { Math.round(y0), Math.round(y1), Math.round(y2) };
                                g.setColor(new Color(0x34D39955, true));
                                g.fillPolygon(xs, ys, 3);
                                g.setColor(new Color(0x34D399));
                                g.drawPolygon(xs, ys, 3);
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
                                float wx = tf.localToWorldX(mesh.vertices.get(vi * 2), mesh.vertices.get(vi * 2 + 1));
                                float wy = tf.localToWorldY(mesh.vertices.get(vi * 2), mesh.vertices.get(vi * 2 + 1));
                                int vx = Math.round(cx + wx * scale);
                                int vy = Math.round(cy - wy * scale);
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
                        AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, true);
                        float rotRad = (float) Math.toRadians(tf.worldRotation());
                        float len = Math.max(12.0f, b.length) * scale;
                        float x0 = cx + tf.worldX() * scale;
                        float y0 = cy - tf.worldY() * scale;
                        float x1 = x0 + (float) Math.cos(rotRad) * len;
                        float y1 = y0 - (float) Math.sin(rotRad) * len;
                        if (b.parent != null) {
                            AutoRigTemplateEngine.BoneWorldTransform ptf = AutoRigTemplateEngine.computeWorldTransform(b.parent, true);
                            g.setStroke(new BasicStroke(1.0f));
                            g.setColor(new Color(0x64748B));
                            g.draw(new Line2D.Float(cx + ptf.worldX() * scale, cy - ptf.worldY() * scale, x0, y0));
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

    private static void drawTexturedTriangle(
            Graphics2D g, BufferedImage sprite,
            float u0, float v0, float u1, float v1, float u2, float v2,
            float x0, float y0, float x1, float y1, float x2, float y2) {
        double du1 = u1 - u0, dv1 = v1 - v0;
        double du2 = u2 - u0, dv2 = v2 - v0;
        double det = du1 * dv2 - du2 * dv1;
        if (Math.abs(det) < 1.0e-4) {
            return;
        }
        double dx1 = x1 - x0, dx2 = x2 - x0;
        double dy1 = y1 - y0, dy2 = y2 - y0;
        double m00 = (dx1 * dv2 - dx2 * dv1) / det;
        double m01 = (dx2 * du1 - dx1 * du2) / det;
        double m10 = (dy1 * dv2 - dy2 * dv1) / det;
        double m11 = (dy2 * du1 - dy1 * du2) / det;
        double m02 = x0 - m00 * u0 - m01 * v0;
        double m12 = y0 - m10 * u0 - m11 * v0;

        Path2D.Float clipTri = new Path2D.Float();
        clipTri.moveTo(x0, y0);
        clipTri.lineTo(x1, y1);
        clipTri.lineTo(x2, y2);
        clipTri.closePath();

        Shape prevClip = g.getClip();
        AffineTransform prevTx = g.getTransform();
        Object prevAa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        try {
            // Disable shape AA during clipped triangle blit so shared interior edges tile seamlessly;
            // outer silhouette smoothness is preserved by the sprite's own alpha channel + bilinear filtering.
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g.clip(clipTri);
            g.transform(new AffineTransform(m00, m10, m01, m11, m02, m12));
            g.drawImage(sprite, 0, 0, null);
        } finally {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    prevAa != null ? prevAa : RenderingHints.VALUE_ANTIALIAS_ON);
            g.setTransform(prevTx);
            g.setClip(prevClip);
        }
    }

    private static float[] computeVerticalWorldBounds(SkeletonModel skeleton) {
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (SlotModel slot : skeleton.slots) {
            if (slot == null || !slot.visible || slot.activeAttachment == null) continue;
            AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(slot.bone, true);
            AttachmentModel att = slot.activeAttachment;
            if (att instanceof RegionAttachmentModel reg) {
                float wy = tf.localToWorldY(reg.x, reg.y);
                float halfExtent = Math.max(reg.width * Math.abs(reg.scaleX), reg.height * Math.abs(reg.scaleY)) * 0.5f;
                minY = Math.min(minY, wy - halfExtent);
                maxY = Math.max(maxY, wy + halfExtent);
            } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices != null) {
                for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
                    float wy = tf.localToWorldY(mesh.vertices.get(i), mesh.vertices.get(i + 1));
                    minY = Math.min(minY, wy);
                    maxY = Math.max(maxY, wy);
                }
            }
        }
        for (BoneModel b : skeleton.bones) {
            if (b == null) continue;
            AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, true);
            minY = Math.min(minY, tf.worldY());
            maxY = Math.max(maxY, tf.worldY());
        }
        return Float.isFinite(minY) && Float.isFinite(maxY) ? new float[] { minY, maxY } : null;
    }

    private static float[] worldOrigin(BoneModel b) {
        AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, true);
        return new float[] { tf.worldX(), tf.worldY() };
    }

    private static float worldRotation(BoneModel b) {
        return AutoRigTemplateEngine.computeWorldTransform(b, true).worldRotation();
    }

    private static float[] worldScale(BoneModel b) {
        AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, true);
        return new float[] { tf.worldScaleX(), tf.worldScaleY() };
    }
}
