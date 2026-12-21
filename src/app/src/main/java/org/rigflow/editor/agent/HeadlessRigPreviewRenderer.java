package org.rigflow.editor.agent;

import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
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
import org.rigflow.editor.puppet.PuppetRigManager;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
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

    private static final Map<BufferedImage, BufferedImage[][]> ANISO_MIP_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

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
                List<WarpDeformer> activeWarps = WarpDeformerManager.forSkeleton(skeleton.name);
                Set<String> neededMaskSources = new HashSet<>();
                for (SlotModel slot : skeleton.slots) {
                    if (slot == null || !slot.visible) continue;
                    SlotCompositingProfile prof = SlotCompositingManager.getProfile(skeleton.name, slot.name);
                    if (prof != null && prof.hasMask()) {
                        neededMaskSources.addAll(prof.maskSourceSlots());
                    }
                }
                Map<String, BufferedImage> maskBuffers = new HashMap<>();

                // Resolve dynamic Z-sorted draw order (supports PuppetRigManager SLOT_DRAW_ORDER keyforms for true 3D occlusion!)
                java.util.List<SlotModel> orderedSlots = new java.util.ArrayList<>(skeleton.slots.size);
                for (SlotModel slot : skeleton.slots) {
                    if (slot != null) orderedSlots.add(slot);
                }
                boolean hasDrawOrderShift = false;
                for (SlotModel slot : orderedSlots) {
                    if (Math.abs(PuppetRigManager.getSlotDrawOrderOffset(slot.name)) > 1.0e-4f) {
                        hasDrawOrderShift = true;
                        break;
                    }
                }
                if (hasDrawOrderShift) {
                    Map<SlotModel, Float> orderKey = new java.util.IdentityHashMap<>(orderedSlots.size());
                    for (int si = 0; si < orderedSlots.size(); si++) {
                        SlotModel sl = orderedSlots.get(si);
                        orderKey.put(sl, si + PuppetRigManager.getSlotDrawOrderOffset(sl.name));
                    }
                    orderedSlots.sort(java.util.Comparator.comparing(orderKey::get));
                }

                // Draw slot attachments (transformed PNG sprites or LBS-skinned & warped triangulated meshes)
                for (SlotModel slot : orderedSlots) {
                    if (slot == null || !slot.visible) continue;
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
                            drawSlotAttachment(lg, skeleton, slot, att, ro, opts, activeWarps, cx, cy, scale);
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
                            drawSlotAttachment(g, skeleton, slot, att, ro, opts, activeWarps, cx, cy, scale);
                        } finally {
                            g.setComposite(prevComp);
                        }
                    } else {
                        drawSlotAttachment(g, skeleton, slot, att, ro, opts, activeWarps, cx, cy, scale);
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

    private static BufferedImage selectAnisotropicMip(BufferedImage sprite, double texelsPerPxX, double texelsPerPxY) {
        int lx = texelsPerPxX >= 3.2 ? 2 : (texelsPerPxX >= 1.65 ? 1 : 0);
        int ly = texelsPerPxY >= 3.2 ? 2 : (texelsPerPxY >= 1.65 ? 1 : 0);
        if (lx == 0 && ly == 0) {
            return sprite;
        }
        if (sprite.getWidth() < 8 || sprite.getHeight() < 8) {
            return sprite;
        }
        BufferedImage[][] table = ANISO_MIP_CACHE.computeIfAbsent(sprite, s -> {
            BufferedImage[][] mips = new BufferedImage[3][3];
            mips[0][0] = s;
            return mips;
        });
        synchronized (table) {
            if (table[lx][ly] != null) {
                return table[lx][ly];
            }
            // Build separable premultiplied-alpha box-filtered mip chain cleanly (zero dark/white halo bleed!)
            BufferedImage cur = sprite;
            for (int i = 1; i <= lx; i++) {
                if (table[i][0] == null) {
                    table[i][0] = downsampleHalfX(cur);
                }
                cur = table[i][0];
            }
            for (int j = 1; j <= ly; j++) {
                if (table[lx][j] == null) {
                    table[lx][j] = downsampleHalfY(cur);
                }
                cur = table[lx][j];
            }
            return cur;
        }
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

        // Select pre-filtered anisotropic mipmap level from inverse Jacobian (eliminates Nyquist stipple/zipper aliasing
        // when crisp 2K anime lineart is minified 3x-6x horizontally on 3/4 far temples!)
        BufferedImage sampleSprite = sprite;
        double jDet = m00 * m11 - m01 * m10;
        if (Math.abs(jDet) > 1.0e-8) {
            double invDet = 1.0 / jDet;
            // Texels traversed along texture U and V axes per 1 screen pixel
            double texelsPerPxU = Math.hypot(m11 * invDet, -m01 * invDet);
            double texelsPerPxV = Math.hypot(-m10 * invDet, m00 * invDet);
            sampleSprite = selectAnisotropicMip(sprite, texelsPerPxU, texelsPerPxV);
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
            SkeletonModel skeleton,
            SlotModel slot,
            AttachmentModel att,
            RichRenderOptions ro,
            RenderOptions opts,
            List<WarpDeformer> activeWarps,
            float cx,
            float cy,
            float scale) {
        BoneModel bone = slot.bone;
        AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(bone, true);

        if (att instanceof RegionAttachmentModel reg) {
            BufferedImage sprite = ro.drawSlotTextures()
                    ? loadPng(skeleton, ro.imagesRoot(), reg.imagePath, reg.name, slot.name)
                    : null;
            List<WarpDeformer> matchingWarps = matchingWarpsForSlot(activeWarps, slot.name);
            if (!matchingWarps.isEmpty() && sprite != null) {
                // Subdivide region into a 6x6 grid, apply local child-bone animation inside anchor rest space,
                // warp through shared/hierarchical WarpDeformers, then transform by anchor/bone animated matrix!
                BoneModel anchorBone = resolveWarpAnchorBone(skeleton, matchingWarps);
                AutoRigTemplateEngine.BoneWorldTransform bindTf = AutoRigTemplateEngine.computeWorldTransform(bone, false);
                AutoRigTemplateEngine.BoneWorldTransform anchorBindTf = (anchorBone != null)
                        ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, false) : bindTf;
                AutoRigTemplateEngine.BoneWorldTransform anchorCurrTf = (anchorBone != null)
                        ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, true) : tf;
                drawWarpedRegion(g, sprite, reg, bindTf, tf, anchorBindTf, anchorCurrTf, anchorBone != null,
                        matchingWarps, cx, cy, scale);
                return;
            }
            // Exact 2D affine composition: boneWorld(a,b,c,d,wx,wy) * regionLocal(x,y,rot,sx,sy) -> screen(Y-down).
            // Properly handles non-uniform scale on arbitrarily rotated bones (e.g. 90-deg head/eye blink) with zero clamp!
            float hw = Math.max(0.25f, reg.width * 0.5f) * (reg.scaleX == 0.0f ? 1.0f : reg.scaleX);
            float hh = Math.max(0.25f, reg.height * 0.5f) * (reg.scaleY == 0.0f ? 1.0f : reg.scaleY);
            double rRad = Math.toRadians(reg.rotation);
            float rCos = (float) Math.cos(rRad);
            float rSin = (float) Math.sin(rRad);
            // Image corners in region-centered Y-up space: TL=(-hw,+hh), TR=(+hw,+hh), BL=(-hw,-hh)
            float lx00 = -rCos * hw - rSin * hh + reg.x, ly00 = -rSin * hw + rCos * hh + reg.y;
            float lx10 =  rCos * hw - rSin * hh + reg.x, ly10 =  rSin * hw + rCos * hh + reg.y;
            float lx01 = -rCos * hw + rSin * hh + reg.x, ly01 = -rSin * hw - rCos * hh + reg.y;
            double sx00 = cx + tf.localToWorldX(lx00, ly00) * scale;
            double sy00 = cy - tf.localToWorldY(lx00, ly00) * scale;
            double sx10 = cx + tf.localToWorldX(lx10, ly10) * scale;
            double sy10 = cy - tf.localToWorldY(lx10, ly10) * scale;
            double sx01 = cx + tf.localToWorldX(lx01, ly01) * scale;
            double sy01 = cy - tf.localToWorldY(lx01, ly01) * scale;
            if (sprite != null) {
                double iw = Math.max(1.0, sprite.getWidth());
                double ih = Math.max(1.0, sprite.getHeight());
                double det = ((sx10 - sx00) * (sy01 - sy00) - (sy10 - sy00) * (sx01 - sx00)) / (iw * ih);
                if (Math.abs(det) > 1.0e-5) {
                    AffineTransform xform = new AffineTransform(
                            (sx10 - sx00) / iw, (sy10 - sy00) / iw,
                            (sx01 - sx00) / ih, (sy01 - sy00) / ih,
                            sx00, sy00);
                    g.drawImage(sprite, xform, null);
                }
            } else {
                double sx11 = sx10 + (sx01 - sx00);
                double sy11 = sy10 + (sy01 - sy00);
                Path2D.Double quad = new Path2D.Double();
                quad.moveTo(sx00, sy00);
                quad.lineTo(sx10, sy10);
                quad.lineTo(sx11, sy11);
                quad.lineTo(sx01, sy01);
                quad.closePath();
                g.setColor(new Color(0x38BDF866, true));
                g.fill(quad);
                g.setColor(new Color(0x38BDF8));
                g.draw(quad);
            }
        } else if (att instanceof MeshAttachmentModel mesh && mesh.triangles != null && mesh.triangles.size >= 3) {
            float[] worldXY = computeDeformedMeshWorldVertices(slot, mesh, activeWarps);
            int vertCount = worldXY.length / 2;
            BufferedImage sprite = ro.drawSlotTextures()
                    ? loadPng(skeleton, ro.imagesRoot(), mesh.imagePath, mesh.name, slot.name)
                    : null;
            boolean canTexture = sprite != null && mesh.regionUvs != null && mesh.regionUvs.size >= vertCount * 2;
            float imgW = canTexture ? Math.max(1.0f, sprite.getWidth() - 1.0f) : 1.0f;
            float imgH = canTexture ? Math.max(1.0f, sprite.getHeight() - 1.0f) : 1.0f;

            for (int ti = 0; ti + 2 < mesh.triangles.size; ti += 3) {
                int i0 = mesh.triangles.get(ti) * 2;
                int i1 = mesh.triangles.get(ti + 1) * 2;
                int i2 = mesh.triangles.get(ti + 2) * 2;
                if (i0 + 1 >= worldXY.length || i1 + 1 >= worldXY.length || i2 + 1 >= worldXY.length) {
                    continue;
                }
                float x0 = cx + worldXY[i0] * scale;
                float y0 = cy - worldXY[i0 + 1] * scale;
                float x1 = cx + worldXY[i1] * scale;
                float y1 = cy - worldXY[i1 + 1] * scale;
                float x2 = cx + worldXY[i2] * scale;
                float y2 = cy - worldXY[i2 + 1] * scale;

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
                for (int vi = 0; vi < vertCount && vi < mesh.weights.weights.size; vi++) {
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
                    int vx = Math.round(cx + worldXY[vi * 2] * scale);
                    int vy = Math.round(cy - worldXY[vi * 2 + 1] * scale);
                    g.fillOval(vx - 3, vy - 3, 6, 6);
                }
            }
        }
    }

    /**
     * Evaluates multi-bone Linear Blend Skinning (LBS) + active {@link WarpDeformer}s
     * to compute world-space XY positions for every vertex of {@code mesh}.
     */
    public static float[] computeDeformedMeshWorldVertices(
            SlotModel slot, MeshAttachmentModel mesh, List<WarpDeformer> activeWarps) {
        int vertCount = (mesh != null && mesh.vertices != null) ? (mesh.vertices.size / 2) : 0;
        float[] worldXY = new float[vertCount * 2];
        if (vertCount == 0) {
            return worldXY;
        }
        BoneModel slotBone = slot != null ? slot.bone : null;
        AutoRigTemplateEngine.BoneWorldTransform slotBindTf = AutoRigTemplateEngine.computeWorldTransform(slotBone, false);
        AutoRigTemplateEngine.BoneWorldTransform slotCurrTf = AutoRigTemplateEngine.computeWorldTransform(slotBone, true);

        // 1) Compute rest-pose world positions (preserving child-bone local offsets inside warp anchorBone space!)
        //    and apply matching WarpDeformers (child -> parent hierarchy) BEFORE bone LBS/rotation.
        List<WarpDeformer> matched = (activeWarps != null && !activeWarps.isEmpty() && slot != null)
                ? matchingWarpsForSlot(activeWarps, slot.name) : List.of();
        BoneModel anchorBone = (!matched.isEmpty() && slot != null)
                ? resolveWarpAnchorBone(slot.skeleton, matched) : null;
        boolean hasAnchor = anchorBone != null && anchorBone != slotBone;
        AutoRigTemplateEngine.BoneWorldTransform anchorBindTf = hasAnchor
                ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, false) : slotBindTf;
        AutoRigTemplateEngine.BoneWorldTransform anchorCurrTf = hasAnchor
                ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, true) : slotCurrTf;

        float[] restWorldXY = new float[vertCount * 2];
        for (int v = 0; v < vertCount; v++) {
            float lx = mesh.vertices.get(v * 2);
            float ly = mesh.vertices.get(v * 2 + 1);
            if (hasAnchor) {
                float curWx = slotCurrTf.localToWorldX(lx, ly);
                float curWy = slotCurrTf.localToWorldY(lx, ly);
                float[] inAnchor = anchorCurrTf.worldToLocal(curWx, curWy);
                restWorldXY[v * 2] = anchorBindTf.localToWorldX(inAnchor[0], inAnchor[1]);
                restWorldXY[v * 2 + 1] = anchorBindTf.localToWorldY(inAnchor[0], inAnchor[1]);
            } else {
                restWorldXY[v * 2] = slotBindTf.localToWorldX(lx, ly);
                restWorldXY[v * 2 + 1] = slotBindTf.localToWorldY(lx, ly);
            }
        }
        // Apply per-vertex ArtMesh keyform deltas (TargetKind.MESH_VERTICES) in rest space BEFORE WarpDeformer chain!
        float[] meshDeltas = (slot != null) ? PuppetRigManager.getMeshVertexDeltas(slot.name) : null;
        if (meshDeltas != null) {
            int n = Math.min(restWorldXY.length, meshDeltas.length);
            for (int i = 0; i < n; i++) {
                restWorldXY[i] += meshDeltas[i];
            }
        }
        for (WarpDeformer d : matched) {
            d.deformVertices(restWorldXY, 0, vertCount, 2);
        }

        // 2) Transform warped rest-space vertices through Multi-Bone LBS (or rigid anchor/slot bone transform)
        boolean useLbs = !hasAnchor && mesh.weighted && mesh.weights != null
                && mesh.weights.bones != null && mesh.weights.bones.notEmpty()
                && mesh.weights.weights != null && mesh.weights.weights.size >= vertCount;

        if (useLbs) {
            int boneCount = mesh.weights.bones.size;
            AutoRigTemplateEngine.BoneWorldTransform[] bindTfs = new AutoRigTemplateEngine.BoneWorldTransform[boneCount];
            AutoRigTemplateEngine.BoneWorldTransform[] currTfs = new AutoRigTemplateEngine.BoneWorldTransform[boneCount];
            for (int k = 0; k < boneCount; k++) {
                BoneModel bm = mesh.weights.bones.get(k);
                bindTfs[k] = AutoRigTemplateEngine.computeWorldTransform(bm, false);
                currTfs[k] = AutoRigTemplateEngine.computeWorldTransform(bm, true);
            }
            for (int v = 0; v < vertCount; v++) {
                float bwx = restWorldXY[v * 2];
                float bwy = restWorldXY[v * 2 + 1];
                WeightedVertexData wd = mesh.weights.weights.get(v);
                float sumX = 0.0f, sumY = 0.0f, sumW = 0.0f;
                if (wd != null && wd.floatItems != null) {
                    int n = Math.min(boneCount, wd.floatItems.size);
                    for (int k = 0; k < n; k++) {
                        float w = wd.floatItems.get(k);
                        if (w <= 1.0e-5f) continue;
                        float[] bl = bindTfs[k].worldToLocal(bwx, bwy);
                        sumX += currTfs[k].localToWorldX(bl[0], bl[1]) * w;
                        sumY += currTfs[k].localToWorldY(bl[0], bl[1]) * w;
                        sumW += w;
                    }
                }
                if (sumW > 1.0e-5f) {
                    worldXY[v * 2] = sumX / sumW;
                    worldXY[v * 2 + 1] = sumY / sumW;
                } else {
                    float[] bl = slotBindTf.worldToLocal(bwx, bwy);
                    worldXY[v * 2] = slotCurrTf.localToWorldX(bl[0], bl[1]);
                    worldXY[v * 2 + 1] = slotCurrTf.localToWorldY(bl[0], bl[1]);
                }
            }
        } else {
            AutoRigTemplateEngine.BoneWorldTransform postBind = hasAnchor ? anchorBindTf : slotBindTf;
            AutoRigTemplateEngine.BoneWorldTransform postCurr = hasAnchor ? anchorCurrTf : slotCurrTf;
            for (int v = 0; v < vertCount; v++) {
                float[] bl = postBind.worldToLocal(restWorldXY[v * 2], restWorldXY[v * 2 + 1]);
                worldXY[v * 2] = postCurr.localToWorldX(bl[0], bl[1]);
                worldXY[v * 2 + 1] = postCurr.localToWorldY(bl[0], bl[1]);
            }
        }
        return worldXY;
    }

    private static BoneModel resolveWarpAnchorBone(SkeletonModel sk, List<WarpDeformer> warps) {
        if (sk == null || warps == null) return null;
        for (WarpDeformer d : warps) {
            if (d != null && d.anchorBoneName != null && !d.anchorBoneName.isBlank()) {
                BoneModel b = sk.findBone(d.anchorBoneName);
                if (b != null) return b;
            }
        }
        return null;
    }

    private static List<WarpDeformer> matchingWarpsForSlot(List<WarpDeformer> warps, String slotName) {
        if (warps == null || warps.isEmpty() || slotName == null) return List.of();
        java.util.ArrayList<WarpDeformer> out = null;
        java.util.Set<String> seen = null;
        for (WarpDeformer d : warps) {
            if (d == null || !d.enabled || d.controlPoints == null || d.mix <= 1.0e-5f) continue;
            if (d.targetSlotNames.contains(slotName)) {
                if (out == null) {
                    out = new java.util.ArrayList<>(2);
                    seen = new java.util.HashSet<>(4);
                }
                WarpDeformer cur = d;
                int depth = 0;
                while (cur != null && cur.enabled && cur.controlPoints != null && cur.mix > 1.0e-5f
                        && seen.add(cur.id) && depth++ < 16) {
                    out.add(cur);
                    cur = (cur.parentDeformerId != null && !cur.parentDeformerId.isBlank())
                            ? findWarpById(warps, cur.parentDeformerId) : null;
                }
            }
        }
        return out == null ? List.of() : out;
    }

    private static WarpDeformer findWarpById(List<WarpDeformer> warps, String id) {
        for (WarpDeformer w : warps) {
            if (w != null && id.equals(w.id)) return w;
        }
        return null;
    }

    private static void drawWarpedRegion(
            Graphics2D g,
            BufferedImage sprite,
            RegionAttachmentModel reg,
            AutoRigTemplateEngine.BoneWorldTransform bindTf,
            AutoRigTemplateEngine.BoneWorldTransform currTf,
            AutoRigTemplateEngine.BoneWorldTransform anchorBindTf,
            AutoRigTemplateEngine.BoneWorldTransform anchorCurrTf,
            boolean hasAnchorBone,
            List<WarpDeformer> warps,
            float cx,
            float cy,
            float scale) {
        int segs = 12;
        int cols = segs + 1;
        int vertCount = cols * cols;
        float[] localXY = new float[vertCount * 2];
        float[] uvs = new float[vertCount * 2];
        float imgW = Math.max(1.0f, sprite.getWidth() - 1.0f);
        float imgH = Math.max(1.0f, sprite.getHeight() - 1.0f);
        regionGrid(reg, segs, localXY, uvs);
        for (int i = 0; i < vertCount; i++) {
            uvs[i * 2] *= imgW;
            uvs[i * 2 + 1] *= imgH;
        }
        float[] worldXY = deformBoneLocalPoints(localXY, bindTf, currTf, anchorBindTf, anchorCurrTf, hasAnchorBone, warps);
        for (int r = 0; r < segs; r++) {
            for (int c = 0; c < segs; c++) {
                int i00 = (r * cols + c) * 2;
                int i10 = (r * cols + (c + 1)) * 2;
                int i01 = ((r + 1) * cols + c) * 2;
                int i11 = ((r + 1) * cols + (c + 1)) * 2;
                drawTexturedTriangle(g, sprite,
                        uvs[i00], uvs[i00 + 1], uvs[i10], uvs[i10 + 1], uvs[i11], uvs[i11 + 1],
                        cx + worldXY[i00] * scale, cy - worldXY[i00 + 1] * scale,
                        cx + worldXY[i10] * scale, cy - worldXY[i10 + 1] * scale,
                        cx + worldXY[i11] * scale, cy - worldXY[i11 + 1] * scale);
                drawTexturedTriangle(g, sprite,
                        uvs[i00], uvs[i00 + 1], uvs[i11], uvs[i11 + 1], uvs[i01], uvs[i01 + 1],
                        cx + worldXY[i00] * scale, cy - worldXY[i00 + 1] * scale,
                        cx + worldXY[i11] * scale, cy - worldXY[i11 + 1] * scale,
                        cx + worldXY[i01] * scale, cy - worldXY[i01 + 1] * scale);
            }
        }
    }

    /**
     * Fills a (segs+1)x(segs+1) grid over a region attachment: {@code localXY} in the slot bone's local space (y up) and
     * {@code uv01} normalized with (0,0) at the image's top-left. Row-major, top row first.
     */
    public static void regionGrid(RegionAttachmentModel reg, int segs, float[] localXY, float[] uv01) {
        int cols = segs + 1;
        float halfW = reg.width * (reg.scaleX == 0.0f ? 1.0f : reg.scaleX) * 0.5f;
        float halfH = reg.height * (reg.scaleY == 0.0f ? 1.0f : reg.scaleY) * 0.5f;
        double rad = Math.toRadians(reg.rotation);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        for (int r = 0; r <= segs; r++) {
            float v = r / (float) segs;
            float ly0 = halfH - v * (halfH * 2.0f);
            for (int c = 0; c <= segs; c++) {
                float u = c / (float) segs;
                float lx0 = -halfW + u * (halfW * 2.0f);
                int idx = (r * cols + c) * 2;
                localXY[idx] = cos * lx0 - sin * ly0 + reg.x;
                localXY[idx + 1] = sin * lx0 + cos * ly0 + reg.y;
                if (uv01 != null) {
                    uv01[idx] = u;
                    uv01[idx + 1] = v;
                }
            }
        }
    }

    /**
     * World positions of points given in {@code slot}'s bone-local space, deformed exactly as the renderer deforms a
     * region attachment: child-bone motion inside the warp anchor's rest space, then the slot's warp chain (child to
     * parent), then the anchor's (or bone's) current transform. Without matching warps this is the bone's current
     * transform. Exporters use it to sample what the viewport shows.
     */
    public static float[] deformSlotLocalPoints(SkeletonModel skeleton, SlotModel slot, float[] localXY) {
        BoneModel bone = slot.bone;
        AutoRigTemplateEngine.BoneWorldTransform currTf = AutoRigTemplateEngine.computeWorldTransform(bone, true);
        List<WarpDeformer> matching = skeleton != null
                ? matchingWarpsForSlot(WarpDeformerManager.forSkeleton(skeleton.name), slot.name) : List.of();
        if (matching.isEmpty()) {
            float[] out = new float[localXY.length];
            for (int i = 0; i + 1 < localXY.length; i += 2) {
                out[i] = currTf.localToWorldX(localXY[i], localXY[i + 1]);
                out[i + 1] = currTf.localToWorldY(localXY[i], localXY[i + 1]);
            }
            return out;
        }
        BoneModel anchorBone = resolveWarpAnchorBone(skeleton, matching);
        AutoRigTemplateEngine.BoneWorldTransform bindTf = AutoRigTemplateEngine.computeWorldTransform(bone, false);
        AutoRigTemplateEngine.BoneWorldTransform anchorBindTf = anchorBone != null
                ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, false) : bindTf;
        AutoRigTemplateEngine.BoneWorldTransform anchorCurrTf = anchorBone != null
                ? AutoRigTemplateEngine.computeWorldTransform(anchorBone, true) : currTf;
        return deformBoneLocalPoints(localXY, bindTf, currTf, anchorBindTf, anchorCurrTf, anchorBone != null, matching);
    }

    /**
     * The bone whose space a warped slot is deformed in (the warp chain's anchor bone), or null when no enabled warp
     * targets the slot or the warps name no anchor. Child-bone motion of such a slot happens inside this bone's space.
     */
    public static BoneModel warpAnchorBoneForSlot(SkeletonModel skeleton, SlotModel slot) {
        if (skeleton == null || slot == null) return null;
        List<WarpDeformer> matching = matchingWarpsForSlot(WarpDeformerManager.forSkeleton(skeleton.name), slot.name);
        return matching.isEmpty() ? null : resolveWarpAnchorBone(skeleton, matching);
    }

    /** True when at least one enabled warp deformer targets {@code slot}. */
    public static boolean isSlotWarped(SkeletonModel skeleton, SlotModel slot) {
        return skeleton != null && slot != null
                && !matchingWarpsForSlot(WarpDeformerManager.forSkeleton(skeleton.name), slot.name).isEmpty();
    }

    private static float[] deformBoneLocalPoints(
            float[] localXY,
            AutoRigTemplateEngine.BoneWorldTransform bindTf,
            AutoRigTemplateEngine.BoneWorldTransform currTf,
            AutoRigTemplateEngine.BoneWorldTransform anchorBindTf,
            AutoRigTemplateEngine.BoneWorldTransform anchorCurrTf,
            boolean hasAnchorBone,
            List<WarpDeformer> warps) {
        int vertCount = localXY.length / 2;
        float[] restWorldXY = new float[vertCount * 2];
        for (int i = 0; i < vertCount; i++) {
            float lx = localXY[i * 2], ly = localXY[i * 2 + 1];
            if (hasAnchorBone) {
                // Preserves child-bone local motion (e.g. eye iris gaze, eyelid blink) inside anchor's rest space BEFORE 3D head warp!
                float curWx = currTf.localToWorldX(lx, ly);
                float curWy = currTf.localToWorldY(lx, ly);
                float[] inAnchorLocal = anchorCurrTf.worldToLocal(curWx, curWy);
                restWorldXY[i * 2] = anchorBindTf.localToWorldX(inAnchorLocal[0], inAnchorLocal[1]);
                restWorldXY[i * 2 + 1] = anchorBindTf.localToWorldY(inAnchorLocal[0], inAnchorLocal[1]);
            } else {
                restWorldXY[i * 2] = bindTf.localToWorldX(lx, ly);
                restWorldXY[i * 2 + 1] = bindTf.localToWorldY(lx, ly);
            }
        }
        // Apply WarpDeformers (child -> parent hierarchy) in rest-pose world space BEFORE anchor/bone transform
        for (WarpDeformer d : warps) {
            d.deformVertices(restWorldXY, 0, vertCount, 2);
        }
        AutoRigTemplateEngine.BoneWorldTransform postBind = hasAnchorBone ? anchorBindTf : bindTf;
        AutoRigTemplateEngine.BoneWorldTransform postCurr = hasAnchorBone ? anchorCurrTf : currTf;
        float[] worldXY = new float[vertCount * 2];
        for (int i = 0; i < vertCount; i++) {
            float[] bl = postBind.worldToLocal(restWorldXY[i * 2], restWorldXY[i * 2 + 1]);
            worldXY[i * 2] = postCurr.localToWorldX(bl[0], bl[1]);
            worldXY[i * 2 + 1] = postCurr.localToWorldY(bl[0], bl[1]);
        }
        return worldXY;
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
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        List<WarpDeformer> warps = WarpDeformerManager.forSkeleton(skeleton.name);
        boolean foundAttachment = false;
        for (SlotModel slot : skeleton.slots) {
            if (slot == null || !slot.visible || slot.activeAttachment == null) continue;
            if (slot.animateColor != null && slot.animateColor.a <= 0.004f) continue;
            AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(slot.bone, true);
            AttachmentModel att = slot.activeAttachment;
            if (att instanceof RegionAttachmentModel reg) {
                float hw = Math.max(0.5f, reg.width * Math.abs(reg.scaleX == 0.0f ? 1.0f : reg.scaleX) * 0.5f);
                float hh = Math.max(0.5f, reg.height * Math.abs(reg.scaleY == 0.0f ? 1.0f : reg.scaleY) * 0.5f);
                double rRad = Math.toRadians(reg.rotation);
                float rCos = (float) Math.cos(rRad), rSin = (float) Math.sin(rRad);
                float[][] cs = { { -hw, -hh }, { hw, -hh }, { hw, hh }, { -hw, hh } };
                for (float[] c : cs) {
                    float lx = rCos * c[0] - rSin * c[1] + reg.x;
                    float ly = rSin * c[0] + rCos * c[1] + reg.y;
                    float wx = tf.localToWorldX(lx, ly);
                    float wy = tf.localToWorldY(lx, ly);
                    minX = Math.min(minX, wx);
                    maxX = Math.max(maxX, wx);
                    minY = Math.min(minY, wy);
                    maxY = Math.max(maxY, wy);
                }
                foundAttachment = true;
            } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices != null && mesh.vertices.size >= 2) {
                float[] wxy = computeDeformedMeshWorldVertices(slot, mesh, warps);
                for (int i = 0; i + 1 < wxy.length; i += 2) {
                    minX = Math.min(minX, wxy[i]);
                    maxX = Math.max(maxX, wxy[i]);
                    minY = Math.min(minY, wxy[i + 1]);
                    maxY = Math.max(maxY, wxy[i + 1]);
                }
                foundAttachment = true;
            }
        }
        if (includeBones || !foundAttachment) {
            for (BoneModel b : skeleton.bones) {
                if (b == null) continue;
                AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, true);
                minX = Math.min(minX, tf.worldX());
                maxX = Math.max(maxX, tf.worldX());
                minY = Math.min(minY, tf.worldY());
                maxY = Math.max(maxY, tf.worldY());
            }
        }
        return Float.isFinite(minX) ? new float[] { minX, minY, maxX, maxY } : null;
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
            AutoRigTemplateEngine.BoneWorldTransform targetTf =
                    AutoRigTemplateEngine.computeWorldTransform(ik.targetBone, true);
            float tx = targetTf.worldX();
            float ty = targetTf.worldY();
            if (ik.bones.size == 2) {
                BoneModel b1 = ik.bones.get(0);
                BoneModel b2 = ik.bones.get(1);
                AutoRigTemplateEngine.BoneWorldTransform pTf =
                        AutoRigTemplateEngine.computeWorldTransform(b1.parent, true);
                AutoRigTemplateEngine.BoneWorldTransform b1Tf =
                        AutoRigTemplateEngine.computeWorldTransform(b1, true);
                float ox = b1Tf.worldX();
                float oy = b1Tf.worldY();
                float l1 = Math.max(1.0f, b1.length * Math.abs(b1Tf.worldScaleX()));
                AutoRigTemplateEngine.BoneWorldTransform b2Tf =
                        AutoRigTemplateEngine.computeWorldTransform(b2, true);
                float l2 = Math.max(1.0f, b2.length * Math.abs(b2Tf.worldScaleX()));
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
                float targetLocal1 = normalizeAngleDeg(worldRot1 - pTf.worldRotation());
                float targetLocal2 = normalizeAngleDeg(localRot2);
                b1.animateRotation = lerpAngleDeg(b1.animateRotation, targetLocal1, mix);
                b2.animateRotation = lerpAngleDeg(b2.animateRotation, targetLocal2, mix);
            } else {
                // Multi-bone FABRIK solver (3+ bones)
                int n = ik.bones.size;
                float[] px = new float[n + 1], py = new float[n + 1], lens = new float[n];
                for (int i = 0; i < n; i++) {
                    AutoRigTemplateEngine.BoneWorldTransform tf =
                            AutoRigTemplateEngine.computeWorldTransform(ik.bones.get(i), true);
                    px[i] = tf.worldX();
                    py[i] = tf.worldY();
                    lens[i] = Math.max(1.0f, ik.bones.get(i).length);
                }
                AutoRigTemplateEngine.BoneWorldTransform lastTf =
                        AutoRigTemplateEngine.computeWorldTransform(ik.bones.get(n - 1), true);
                px[n] = lastTf.localToWorldX(ik.bones.get(n - 1).length, 0.0f);
                py[n] = lastTf.localToWorldY(ik.bones.get(n - 1).length, 0.0f);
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
                    float parentRot = AutoRigTemplateEngine.computeWorldTransform(b.parent, true).worldRotation();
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
