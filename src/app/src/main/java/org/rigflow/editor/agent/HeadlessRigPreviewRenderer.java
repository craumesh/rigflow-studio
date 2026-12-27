package org.rigflow.editor.agent;

import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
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
import org.rigflow.editor.puppet.PosedSlot;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    /** Cells along each side of a region that a warp deformer bends. */
    private static final int WARPED_REGION_SEGMENTS = 12;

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
        return renderRichToImage(skeleton, richOpts, null);
    }

    /**
     * Renders with an optional fixed camera {@code fixedCamera = {cx, cy, scale}} so multi-frame
     * animation exports keep a rock-solid ground plane with zero per-frame camera bounce.
     */
    public static BufferedImage renderRichToImage(
            SkeletonModel skeleton, RichRenderOptions richOpts, float[] fixedCamera) {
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

            float cx;
            float cy;
            float scale;
            if (fixedCamera != null && fixedCamera.length >= 3) {
                cx = fixedCamera[0];
                cy = fixedCamera[1];
                scale = Math.max(0.05f, fixedCamera[2]);
            } else {
                cx = w * 0.5f;
                cy = h * 0.72f;
                scale = Math.max(0.05f, opts.scale());
                if (skeleton != null) {
                    float[] bounds = computeWorldBounds(skeleton, opts.drawBones());
                    if (bounds != null) {
                        float minWorldY = bounds[1];
                        float maxWorldY = bounds[3];
                        float topPad = (h >= 600) ? Math.max(24.0f, h * 0.045f) : 16.0f;
                        if (cy - maxWorldY * scale < topPad && minWorldY >= -64.0f) {
                            if (h >= 600) {
                                float worldSpanY = Math.max(1.0f, maxWorldY - Math.min(0.0f, minWorldY));
                                float availH = Math.max(64.0f, h - topPad * 1.6f);
                                if (worldSpanY * scale > availH) {
                                    scale = Math.max(0.05f, availH / worldSpanY);
                                }
                            }
                            cy = Math.min(h * 0.96f, maxWorldY * scale + topPad);
                        }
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
                PosedSlot posed = new PosedSlot(skeleton);
                BoneWorldMatrix world = posed.bones();
                Set<String> neededMaskSources = new HashSet<>();
                for (SlotModel slot : skeleton.slots) {
                    if (slot == null || !slot.visible) continue;
                    SlotCompositingProfile prof = SlotCompositingManager.getProfile(skeleton.name, slot.name);
                    if (prof != null && prof.hasMask()) {
                        neededMaskSources.addAll(prof.maskSourceSlots());
                    }
                }
                Map<String, BufferedImage> maskBuffers = new HashMap<>();

                // Draw slot attachments (transformed PNG sprites or triangulated meshes)
                for (SlotModel slot : PosedSlot.backToFront(skeleton)) {
                    if (!slot.visible) continue;
                    AttachmentModel att = slot.activeAttachment;
                    if (att == null) continue;
                    float slotAlpha = slot.animateColor != null ? Math.max(0.0f, Math.min(1.0f, slot.animateColor.a)) : 1.0f;
                    if (slotAlpha <= 0.004f) continue;
                    SlotCompositingProfile compProfile = SlotCompositingManager.getProfile(skeleton.name, slot.name);
                    boolean needsMaskCapture = slot.name != null && neededMaskSources.contains(slot.name);
                    boolean needsOffscreenComp = compProfile != null
                            && (compProfile.hasMask() || compProfile.hasExtendedBlend());

                    if (needsOffscreenComp || needsMaskCapture) {
                        BufferedImage layerImg = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D lg = layerImg.createGraphics();
                        try {
                            lg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                            lg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                            if (slotAlpha < 0.999f) {
                                lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, slotAlpha));
                            }
                            drawSlotAttachment(lg, posed, skeleton, slot, att, ro, opts, cx, cy, scale);
                        } finally {
                            lg.dispose();
                        }
                        if (needsMaskCapture) {
                            maskBuffers.put(slot.name, layerImg);
                        }
                        if (needsOffscreenComp) {
                            compositeLayerWithProfile(img, layerImg, compProfile, maskBuffers);
                        } else {
                            g.drawImage(layerImg, 0, 0, null);
                        }
                    } else if (slotAlpha < 0.999f) {
                        Composite prevComp = g.getComposite();
                        try {
                            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, slotAlpha));
                            drawSlotAttachment(g, posed, skeleton, slot, att, ro, opts, cx, cy, scale);
                        } finally {
                            g.setComposite(prevComp);
                        }
                    } else {
                        drawSlotAttachment(g, posed, skeleton, slot, att, ro, opts, cx, cy, scale);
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
                        float[] motion = WarpDeformerManager.anchorMotion(d, posed::worldOf);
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
        Path skelBase = sk != null ? sk.imagesFolder() : null;
        for (String name : candidates) {
            if (name == null || name.isBlank()) continue;
            for (String suffix : new String[] { "", ".png" }) {
                String rel = name.endsWith(".png") && !suffix.isEmpty() ? name : name + suffix;
                Path[] paths = {
                    explicitRoot != null ? explicitRoot.resolve(rel) : null,
                    skelBase != null ? skelBase.resolve(rel) : null,
                    Path.of(rel)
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

    /** Draws an image over triangles, one affine map each. */
    private static void drawTexturedTriangles(Graphics2D g, BufferedImage image, float[] pts, float[] uvs, short[] triangles) {
        float w = image.getWidth();
        float h = image.getHeight();
        // The image made smaller, when a triangle needs it: [halvings of the width][halvings of the height].
        BufferedImage[][] mips = new BufferedImage[3][3];
        mips[0][0] = image;
        for (int t = 0; t + 2 < triangles.length; t += 3) {
            int i0 = (triangles[t] & 0xFFFF) * 2;
            int i1 = (triangles[t + 1] & 0xFFFF) * 2;
            int i2 = (triangles[t + 2] & 0xFFFF) * 2;
            if (Math.max(i0, Math.max(i1, i2)) + 1 >= pts.length) continue;
            drawTexturedTriangle(g, mips,
                    uvs[i0] * w, uvs[i0 + 1] * h, uvs[i1] * w, uvs[i1 + 1] * h, uvs[i2] * w, uvs[i2 + 1] * h,
                    pts[i0], pts[i0 + 1], pts[i1], pts[i1 + 1], pts[i2], pts[i2 + 1]);
        }
    }

    private static BufferedImage selectAnisotropicMip(BufferedImage[][] mips, double texelsPerPxX, double texelsPerPxY) {
        BufferedImage sprite = mips[0][0];
        int lx = texelsPerPxX >= 3.2 ? 2 : (texelsPerPxX >= 1.65 ? 1 : 0);
        int ly = texelsPerPxY >= 3.2 ? 2 : (texelsPerPxY >= 1.65 ? 1 : 0);
        if (lx == 0 && ly == 0) {
            return sprite;
        }
        if (sprite.getWidth() < 8 || sprite.getHeight() < 8) {
            return sprite;
        }
        if (mips[lx][ly] == null) {
            // Build separable premultiplied-alpha box-filtered mip chain cleanly (zero dark/white halo bleed!)
            BufferedImage cur = sprite;
            for (int i = 1; i <= lx; i++) {
                if (mips[i][0] == null) mips[i][0] = downsampleHalfX(cur);
                cur = mips[i][0];
            }
            for (int j = 1; j <= ly; j++) {
                if (mips[lx][j] == null) mips[lx][j] = downsampleHalfY(cur);
                cur = mips[lx][j];
            }
        }
        return mips[lx][ly];
    }

    private static BufferedImage downsampleHalfX(BufferedImage src) {
        int sw = src.getWidth(), sh = src.getHeight();
        int dw = Math.max(1, (sw + 1) / 2);
        if (dw == sw) return src;
        int[] in = src.getRGB(0, 0, sw, sh, null, 0, sw);
        int[] out = new int[dw * sh];
        for (int y = 0; y < sh; y++) {
            int sRow = y * sw, dRow = y * dw;
            for (int x = 0; x < dw; x++) {
                int x0 = x * 2;
                int x1 = Math.min(sw - 1, x0 + 1);
                out[dRow + x] = avgPremul2(in[sRow + x0], in[sRow + x1]);
            }
        }
        BufferedImage dst = new BufferedImage(dw, sh, BufferedImage.TYPE_INT_ARGB);
        dst.setRGB(0, 0, dw, sh, out, 0, dw);
        return dst;
    }

    private static BufferedImage downsampleHalfY(BufferedImage src) {
        int sw = src.getWidth(), sh = src.getHeight();
        int dh = Math.max(1, (sh + 1) / 2);
        if (dh == sh) return src;
        int[] in = src.getRGB(0, 0, sw, sh, null, 0, sw);
        int[] out = new int[sw * dh];
        for (int y = 0; y < dh; y++) {
            int y0 = y * 2;
            int y1 = Math.min(sh - 1, y0 + 1);
            int sRow0 = y0 * sw, sRow1 = y1 * sw, dRow = y * sw;
            for (int x = 0; x < sw; x++) {
                out[dRow + x] = avgPremul2(in[sRow0 + x], in[sRow1 + x]);
            }
        }
        BufferedImage dst = new BufferedImage(sw, dh, BufferedImage.TYPE_INT_ARGB);
        dst.setRGB(0, 0, sw, dh, out, 0, sw);
        return dst;
    }

    private static int avgPremul2(int p0, int p1) {
        int a0 = (p0 >>> 24) & 0xFF, a1 = (p1 >>> 24) & 0xFF;
        int aSum = a0 + a1;
        if (aSum == 0) return 0;
        int outA = (aSum + 1) >>> 1;
        int r = (((p0 >>> 16) & 0xFF) * a0 + ((p1 >>> 16) & 0xFF) * a1 + (aSum >>> 1)) / aSum;
        int g = (((p0 >>> 8) & 0xFF) * a0 + ((p1 >>> 8) & 0xFF) * a1 + (aSum >>> 1)) / aSum;
        int b = ((p0 & 0xFF) * a0 + (p1 & 0xFF) * a1 + (aSum >>> 1)) / aSum;
        return (outA << 24) | (r << 16) | (g << 8) | b;
    }

    private static void drawTexturedTriangle(
            Graphics2D g, BufferedImage[][] mips,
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

        // Select pre-filtered anisotropic mipmap level from inverse Jacobian (eliminates Nyquist stipple/zipper aliasing
        // when crisp 2K anime lineart is minified 3x-6x horizontally on 3/4 far temples!)
        BufferedImage sprite = mips[0][0];
        BufferedImage sampleSprite = sprite;
        double jDet = m00 * m11 - m01 * m10;
        if (Math.abs(jDet) > 1.0e-8) {
            double invDet = 1.0 / jDet;
            // Texels traversed along texture U and V axes per 1 screen pixel
            double texelsPerPxU = Math.hypot(m11 * invDet, -m01 * invDet);
            double texelsPerPxV = Math.hypot(-m10 * invDet, m00 * invDet);
            sampleSprite = selectAnisotropicMip(mips, texelsPerPxU, texelsPerPxV);
            if (sampleSprite != sprite) {
                double sx = sprite.getWidth() / (double) sampleSprite.getWidth();
                double sy = sprite.getHeight() / (double) sampleSprite.getHeight();
                m00 *= sx;
                m10 *= sx;
                m01 *= sy;
                m11 *= sy;
            }
        }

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
            // outer silhouette smoothness is preserved by the sprite's own alpha channel + pre-filtered bilinear sampling.
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g.clip(clipTri);
            g.transform(new AffineTransform(m00, m10, m01, m11, m02, m12));
            g.drawImage(sampleSprite, 0, 0, null);
        } finally {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    prevAa != null ? prevAa : RenderingHints.VALUE_ANTIALIAS_ON);
            g.setTransform(prevTx);
            g.setClip(prevClip);
        }
    }

    private static void drawSlotAttachment(
            Graphics2D g,
            PosedSlot posed,
            SkeletonModel skeleton,
            SlotModel slot,
            AttachmentModel att,
            RichRenderOptions ro,
            RenderOptions opts,
            float cx,
            float cy,
            float scale) {
        if (att instanceof RegionAttachmentModel reg) {
            BufferedImage sprite = ro.drawSlotTextures()
                    ? loadPng(skeleton, ro.imagesRoot(), reg.imagePath, reg.name, slot.name)
                    : null;
            int segments = sprite != null && PosedSlot.isWarped(slot) ? WARPED_REGION_SEGMENTS : 1;
            float[] pts = posed.region(slot, reg, segments);
            toImage(pts, cx, cy, scale);
            if (sprite == null) {
                Path2D quad = polygon(pts, 0, 1, 3, 2);
                g.setColor(new Color(0x38BDF866, true));
                g.fill(quad);
                g.setColor(new Color(0x38BDF8));
                g.draw(quad);
            } else if (segments > 1) {
                drawTexturedTriangles(g, sprite, pts, PosedSlot.gridUvs(segments), PosedSlot.gridTriangles(segments));
            } else {
                double w = sprite.getWidth();
                double h = sprite.getHeight();
                AffineTransform map = new AffineTransform((pts[2] - pts[0]) / w, (pts[3] - pts[1]) / w,
                        (pts[4] - pts[0]) / h, (pts[5] - pts[1]) / h, pts[0], pts[1]);
                if (Math.abs(map.getDeterminant()) > 1.0e-5) g.drawImage(sprite, map, null);
            }
        } else if (att instanceof MeshAttachmentModel mesh && mesh.triangles != null && mesh.triangles.size >= 3) {
            BufferedImage sprite = ro.drawSlotTextures()
                    && mesh.regionUvs != null && mesh.regionUvs.size >= mesh.vertices.size
                    ? loadPng(skeleton, ro.imagesRoot(), mesh.imagePath, mesh.name, slot.name)
                    : null;
            float[] pts = posed.mesh(slot, mesh);
            toImage(pts, cx, cy, scale);
            if (sprite != null) {
                drawTexturedTriangles(g, sprite, pts, mesh.regionUvs.toArray(), mesh.triangles.toArray());
            }
            if (sprite == null || opts.drawBones()) {
                g.setStroke(new BasicStroke(sprite == null ? 1.0f : 0.75f));
                for (int ti = 0; ti + 2 < mesh.triangles.size; ti += 3) {
                    int i0 = mesh.triangles.get(ti) & 0xFFFF;
                    int i1 = mesh.triangles.get(ti + 1) & 0xFFFF;
                    int i2 = mesh.triangles.get(ti + 2) & 0xFFFF;
                    if (Math.max(i0, Math.max(i1, i2)) * 2 + 1 >= pts.length) continue;
                    Path2D triangle = polygon(pts, i0, i1, i2);
                    g.setColor(new Color(0x34D39955, true));
                    if (sprite == null) {
                        g.fill(triangle);
                        g.setColor(new Color(0x34D399));
                    }
                    g.draw(triangle);
                }
            }
            if (ro.drawWeightHeatmap() && mesh.weighted && mesh.weights != null && mesh.weights.weights != null) {
                for (int vi = 0; vi * 2 < pts.length && vi < mesh.weights.weights.size; vi++) {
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

    private static void compositeLayerWithProfile(
            BufferedImage dst,
            BufferedImage src,
            SlotCompositingProfile prof,
            Map<String, BufferedImage> maskBuffers) {
        int w = dst.getWidth();
        int h = dst.getHeight();
        int[] dstPx = dst.getRGB(0, 0, w, h, null, 0, w);
        int[] srcPx = src.getRGB(0, 0, w, h, null, 0, w);
        int[] maskAlpha = null;
        if (prof.hasMask()) {
            maskAlpha = new int[w * h];
            for (String mName : prof.maskSourceSlots()) {
                BufferedImage mb = maskBuffers.get(mName);
                if (mb == null) continue;
                int[] mp = mb.getRGB(0, 0, w, h, null, 0, w);
                for (int i = 0; i < mp.length; i++) {
                    maskAlpha[i] = Math.max(maskAlpha[i], (mp[i] >>> 24) & 0xFF);
                }
            }
        }
        ExtendedBlendMode mode = prof.blendMode();
        for (int i = 0; i < srcPx.length; i++) {
            int sp = srcPx[i];
            int sa = (sp >>> 24) & 0xFF;
            if (sa == 0) continue;
            if (maskAlpha != null) {
                int ma = prof.invertMask() ? (255 - maskAlpha[i]) : maskAlpha[i];
                sa = (sa * ma) / 255;
                if (sa == 0) continue;
            }
            float sr = ((sp >>> 16) & 0xFF) / 255.0f;
            float sg = ((sp >>> 8) & 0xFF) / 255.0f;
            float sb = (sp & 0xFF) / 255.0f;
            float saf = sa / 255.0f;

            int dp = dstPx[i];
            float da = ((dp >>> 24) & 0xFF) / 255.0f;
            float dr = ((dp >>> 16) & 0xFF) / 255.0f;
            float dg = ((dp >>> 8) & 0xFF) / 255.0f;
            float db = (dp & 0xFF) / 255.0f;

            float br, bg, bb;
            switch (mode) {
                case MULTIPLY -> { br = sr * dr; bg = sg * dg; bb = sb * db; }
                case SCREEN -> { br = 1 - (1 - sr) * (1 - dr); bg = 1 - (1 - sg) * (1 - dg); bb = 1 - (1 - sb) * (1 - db); }
                case ADDITIVE, GLOW -> { br = Math.min(1, sr + dr); bg = Math.min(1, sg + dg); bb = Math.min(1, sb + db); }
                case OVERLAY -> {
                    br = dr < 0.5f ? (2 * sr * dr) : (1 - 2 * (1 - sr) * (1 - dr));
                    bg = dg < 0.5f ? (2 * sg * dg) : (1 - 2 * (1 - sg) * (1 - dg));
                    bb = db < 0.5f ? (2 * sb * db) : (1 - 2 * (1 - sb) * (1 - db));
                }
                case SOFT_LIGHT -> {
                    br = (1 - 2 * sr) * dr * dr + 2 * sr * dr;
                    bg = (1 - 2 * sg) * dg * dg + 2 * sg * dg;
                    bb = (1 - 2 * sb) * db * db + 2 * sb * db;
                }
                default -> { br = sr; bg = sg; bb = sb; }
            }
            float outA = saf + da * (1.0f - saf);
            if (outA <= 1.0e-5f) continue;
            float outR = (br * saf + dr * da * (1.0f - saf)) / outA;
            float outG = (bg * saf + dg * da * (1.0f - saf)) / outA;
            float outB = (bb * saf + db * da * (1.0f - saf)) / outA;
            int ia = Math.max(0, Math.min(255, Math.round(outA * 255.0f)));
            int ir = Math.max(0, Math.min(255, Math.round(outR * 255.0f)));
            int ig = Math.max(0, Math.min(255, Math.round(outG * 255.0f)));
            int ib = Math.max(0, Math.min(255, Math.round(outB * 255.0f)));
            dstPx[i] = (ia << 24) | (ir << 16) | (ig << 8) | ib;
        }
        dst.setRGB(0, 0, w, h, dstPx, 0, w);
    }

    /** Returns {minX, minY, maxX, maxY} world bounds of visible attachments (and optionally bones). */
    public static float[] computeWorldBounds(SkeletonModel skeleton) {
        return computeWorldBounds(skeleton, false);
    }

    public static float[] computeWorldBounds(SkeletonModel skeleton, boolean includeBones) {
        if (skeleton == null) return null;
        float[] bounds = { Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY };
        PosedSlot posed = new PosedSlot(skeleton);
        boolean foundAttachment = false;
        for (SlotModel slot : skeleton.slots) {
            if (slot == null || !slot.visible || slot.activeAttachment == null) continue;
            if (slot.animateColor != null && slot.animateColor.a <= 0.004f) continue;
            if (slot.activeAttachment instanceof RegionAttachmentModel reg) {
                include(bounds, posed.region(slot, reg, PosedSlot.isWarped(slot) ? WARPED_REGION_SEGMENTS : 1));
                foundAttachment = true;
            } else if (slot.activeAttachment instanceof MeshAttachmentModel mesh && mesh.vertices != null && mesh.vertices.size >= 2) {
                include(bounds, posed.mesh(slot, mesh));
                foundAttachment = true;
            }
        }
        if (includeBones || !foundAttachment) {
            for (BoneModel b : skeleton.bones) {
                if (b == null) continue;
                float[] m = posed.bones().of(b);
                include(bounds, m[4], m[5]);
            }
        }
        return Float.isFinite(bounds[0]) ? bounds : null;
    }

    private static void include(float[] bounds, float... points) {
        for (int i = 0; i + 1 < points.length; i += 2) {
            bounds[0] = Math.min(bounds[0], points[i]);
            bounds[1] = Math.min(bounds[1], points[i + 1]);
            bounds[2] = Math.max(bounds[2], points[i]);
            bounds[3] = Math.max(bounds[3], points[i + 1]);
        }
    }

    /**
     * Evaluates active 2-bone analytic IK / multi-bone FABRIK constraints in {@code skeleton.ikConstraints}
     * directly onto bone {@code animateRotation} values for headless rendering and animation export.
     */
    public static void solveActiveIkConstraints(SkeletonModel skeleton) {
        if (skeleton == null || skeleton.ikConstraints == null || skeleton.ikConstraints.isEmpty()) {
            return;
        }
        for (var ik : skeleton.ikConstraints) {
            if (ik == null || ik.targetBone == null || ik.bones == null || ik.bones.size < 2) continue;
            float mix = ik.setupMix;
            if (mix <= 1.0e-4f) continue;
            BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
            float tx = world.of(ik.targetBone)[4];
            float ty = world.of(ik.targetBone)[5];
            if (ik.bones.size == 2) {
                BoneModel b1 = ik.bones.get(0);
                BoneModel b2 = ik.bones.get(1);
                float[] m1 = world.of(b1);
                float ox = m1[4];
                float oy = m1[5];
                float l1 = worldLength(b1, m1);
                float l2 = worldLength(b2, world.of(b2));
                float dx = tx - ox;
                float dy = ty - oy;
                float dist = (float) Math.hypot(dx, dy);
                float clamped = Math.max(Math.abs(l1 - l2) + 1.0e-3f, Math.min(l1 + l2 - 1.0e-3f, dist));
                float baseAng = (float) Math.atan2(dy, dx);
                float cosA1 = Math.max(-1.0f, Math.min(1.0f, (l1 * l1 + clamped * clamped - l2 * l2) / (2.0f * l1 * clamped)));
                float cosA2 = Math.max(-1.0f, Math.min(1.0f, (l1 * l1 + l2 * l2 - clamped * clamped) / (2.0f * l1 * l2)));
                float bendSign = ik.setupBendDirection >= 0 ? 1.0f : -1.0f;
                float worldRot1 = (float) Math.toDegrees(baseAng - bendSign * Math.acos(cosA1));
                float localRot2 = (float) Math.toDegrees(bendSign * (Math.PI - Math.acos(cosA2)));
                float targetLocal1 = normalizeAngleDeg(worldRot1 - worldRotation(world.of(b1.parent)));
                float targetLocal2 = normalizeAngleDeg(localRot2);
                b1.animateRotation = lerpAngleDeg(b1.animateRotation, targetLocal1, mix);
                b2.animateRotation = lerpAngleDeg(b2.animateRotation, targetLocal2, mix);
            } else {
                // Multi-bone FABRIK solver (3+ bones)
                int n = ik.bones.size;
                float[] px = new float[n + 1], py = new float[n + 1], lens = new float[n];
                for (int i = 0; i < n; i++) {
                    float[] m = world.of(ik.bones.get(i));
                    px[i] = m[4];
                    py[i] = m[5];
                    lens[i] = Math.max(1.0f, ik.bones.get(i).length);
                }
                float[] last = world.of(ik.bones.get(n - 1));
                px[n] = last[4] + last[0] * ik.bones.get(n - 1).length;
                py[n] = last[5] + last[2] * ik.bones.get(n - 1).length;
                float rootX = px[0], rootY = py[0];
                for (int iter = 0; iter < 10; iter++) {
                    px[n] = tx; py[n] = ty;
                    for (int i = n - 1; i >= 0; i--) {
                        float d = Math.max(1.0e-4f, (float) Math.hypot(px[i] - px[i + 1], py[i] - py[i + 1]));
                        px[i] = px[i + 1] + (px[i] - px[i + 1]) * (lens[i] / d);
                        py[i] = py[i + 1] + (py[i] - py[i + 1]) * (lens[i] / d);
                    }
                    px[0] = rootX; py[0] = rootY;
                    for (int i = 0; i < n; i++) {
                        float d = Math.max(1.0e-4f, (float) Math.hypot(px[i + 1] - px[i], py[i + 1] - py[i]));
                        px[i + 1] = px[i] + (px[i + 1] - px[i]) * (lens[i] / d);
                        py[i + 1] = py[i] + (py[i + 1] - py[i]) * (lens[i] / d);
                    }
                }
                for (int i = 0; i < n; i++) {
                    BoneModel b = ik.bones.get(i);
                    // The bones before this one have just been turned.
                    float parentRot = worldRotation(new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE).of(b.parent));
                    float worldAng = (float) Math.toDegrees(Math.atan2(py[i + 1] - py[i], px[i + 1] - px[i]));
                    b.animateRotation = lerpAngleDeg(b.animateRotation, normalizeAngleDeg(worldAng - parentRot), mix);
                }
            }
        }
    }

    private static float normalizeAngleDeg(float deg) {
        float r = deg % 360.0f;
        if (r > 180.0f) r -= 360.0f;
        if (r < -180.0f) r += 360.0f;
        return r;
    }

    private static float lerpAngleDeg(float a, float b, float t) {
        float diff = normalizeAngleDeg(b - a);
        return a + diff * t;
    }

    /** Degrees that the bone's x axis is turned in the world. */
    private static float worldRotation(float[] m) {
        return (float) Math.toDegrees(Math.atan2(m[2], m[0]));
    }

    private static float worldLength(BoneModel bone, float[] m) {
        return Math.max(1.0f, bone.length * (float) Math.hypot(m[0], m[2]));
    }
}
