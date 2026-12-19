import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Generates crisp 4x-supersampled 1.5px-stroke vector icons for all 328 icon-* regions
 * and icon-like chrome buttons (button-setup, button-animate, button-pane*, button-dot*, button-eye, button-key)
 * plus optional extended studio icons.
 */
public final class VectorIconRenderer {
    private static final Set<String> KEEP_OFFSET_EXACT = Set.of(
            "icon-overlay-failed", "icon-overlay-missing", "icon-overlay-warning",
            "icon-slot-color",
            "button-dot-checked", "button-dot-disabled", "button-dot-over", "button-dot-up",
            "button-eye", "button-key",
            "button-paneMenu-up", "button-paneMenu-over", "button-paneMenu-down",
            "button-paneNewAnimation", "button-paneNewSkin", "button-paneSettings",
            "button-setup", "button-animate"
    );

    private static final Set<String> WHITE_TINT_BASES = Set.of(
            "icon-zoom-magnifier", "icon-zoom-fit", "icon-rulers", "icon-refresh",
            "icon-imageRoot", "icon-folder", "icon-rotate", "icon-translate", "icon-scale", "icon-poseBones",
            "icon-dialogClose", "icon-constraintIK", "icon-path", "icon-point", "icon-constraintPath",
            "icon-boundingBox", "icon-clipping", "icon-constraintTransform",
            "icon-welcomeOpen", "icon-welcomeNew", "icon-new", "icon-arrowRight-large",
            "icon-search-next", "icon-search-prev", "icon-log", "icon-key",
            "icon-slot-color", "icon-slot-colored", "icon-x",
            "icon-mode-setup", "icon-mode-animate"
    );

    public static final class IconSpec {
        public final String name;
        public final int w, h;
        public final String offsets;

        public IconSpec(String name, int w, int h, String offsets) {
            this.name = name;
            this.w = w;
            this.h = h;
            this.offsets = offsets;
        }
    }

    private final SkinPalette p;

    public VectorIconRenderer(SkinPalette palette) {
        this.p = palette;
    }

    public List<ChromeRenderer.GeneratedRegion> renderAll(List<IconSpec> specs) {
        List<ChromeRenderer.GeneratedRegion> out = new ArrayList<>(specs.size() + 16);
        Set<String> seen = new HashSet<>();
        for (IconSpec spec : specs) {
            seen.add(spec.name);
            out.add(renderSingle(spec));
        }
        // Extended modern studio UI icons
        addExtraIcon(out, seen, "icon-modern-welcome-docs", 16, 16);
        addExtraIcon(out, seen, "icon-modern-chevrons-updown", 16, 16);
        addExtraIcon(out, seen, "icon-modern-sliders", 16, 16);
        addExtraIcon(out, seen, "icon-modern-home", 16, 16);
        addExtraIcon(out, seen, "icon-modern-home-over", 16, 16);
        addExtraIcon(out, seen, "icon-mode-setup", 14, 14);
        addExtraIcon(out, seen, "icon-mode-animate", 14, 14);
        addExtraIcon(out, seen, "icon-tabInspector", 16, 16);
        addExtraIcon(out, seen, "icon-tabInspector-inactive", 16, 16);
        return out;
    }

    private void addExtraIcon(List<ChromeRenderer.GeneratedRegion> out, Set<String> seen, String name, int w, int h) {
        if (!seen.contains(name)) {
            out.add(renderSingle(new IconSpec(name, w, h, null)));
        }
    }

    private ChromeRenderer.GeneratedRegion renderSingle(IconSpec spec) {
        String name = spec.name;
        boolean keepExact = KEEP_OFFSET_EXACT.contains(name) || spec.offsets == null || spec.offsets.equals("-");
        int canvasW = spec.w;
        int canvasH = spec.h;
        String outOffsets = keepExact ? (spec.offsets != null && !spec.offsets.equals("-") ? spec.offsets : null) : null;

        if (!keepExact && spec.offsets != null && !spec.offsets.equals("-")) {
            String[] parts = spec.offsets.split(",");
            int ow = Integer.parseInt(parts[2].trim());
            int oh = Integer.parseInt(parts[3].trim());
            if (ow >= spec.w && oh >= spec.h && ow <= 48 && oh <= 48) {
                canvasW = ow;
                canvasH = oh;
                outOffsets = null;
            } else {
                outOffsets = spec.offsets;
            }
        }

        final int fw = canvasW;
        final int fh = canvasH;
        BufferedImage img = VectorCanvas.render(fw, fh, g -> {
            if (name.startsWith("button-")) {
                paintChromeButtonIcon(g, name, fw, fh);
            } else {
                paintIcon(g, name, fw, fh);
            }
        });
        return new ChromeRenderer.GeneratedRegion(name, img, null, null, outOffsets);
    }

    private void paintChromeButtonIcon(Graphics2D g, String name, int w, int h) {
        double cx = w * 0.5, cy = h * 0.5;
        switch (name) {
            case "button-setup" -> {
                // Crisp bone-wrench/rig figure inside 37x38
                g.setColor(Color.WHITE);
                g.setStroke(VectorCanvas.stroke(2.0f));
                VectorCanvas.drawCircle(g, cx, cy - 8, 3.5, null, Color.WHITE, 2.0f);
                g.draw(new Line2D.Double(cx, cy - 4.5, cx, cy + 5));
                g.draw(new Line2D.Double(cx - 8, cy - 2, cx + 8, cy - 2));
                g.draw(new Line2D.Double(cx, cy + 5, cx - 5.5, cy + 12));
                g.draw(new Line2D.Double(cx, cy + 5, cx + 5.5, cy + 12));
            }
            case "button-animate" -> {
                // Crisp running motion + keyframe silhouette inside 38x38
                g.setColor(Color.WHITE);
                g.setStroke(VectorCanvas.stroke(2.0f));
                VectorCanvas.drawCircle(g, cx + 4, cy - 8.5, 3.2, null, Color.WHITE, 2.0f);
                g.draw(new Line2D.Double(cx + 2, cy - 5, cx - 2, cy + 4));
                g.draw(new Line2D.Double(cx - 6, cy - 2, cx + 8, cy - 1));
                g.draw(new Line2D.Double(cx - 2, cy + 4, cx + 6, cy + 11));
                g.draw(new Line2D.Double(cx - 2, cy + 4, cx - 8, cy + 10));
            }
            case "button-dot-up" -> VectorCanvas.drawCircle(g, cx, cy, 2.8, null, p.iconMuted, 1.3f);
            case "button-dot-over" -> VectorCanvas.drawCircle(g, cx, cy, 3.1, p.iconBright, null, 0);
            case "button-dot-checked" -> VectorCanvas.drawCircle(g, cx, cy, 3.1, p.accentCyan, null, 0);
            case "button-dot-disabled" -> VectorCanvas.drawCircle(g, cx, cy, 2.5, null, p.iconDisabled, 1.2f);
            case "button-eye" -> drawEye(g, 13, 13, Color.WHITE, false);
            case "button-key" -> VectorCanvas.drawDiamond(g, cx, cy, 4.3, Color.WHITE, null, 0);
            case "button-paneMenu-up" -> drawHamburger(g, w, h, p.iconMuted);
            case "button-paneMenu-over" -> drawHamburger(g, w, h, p.iconBright);
            case "button-paneMenu-down" -> drawHamburger(g, w, h, p.accentCyan);
            case "button-paneNewAnimation" -> {
                fit16(g, w, h);
                drawClapper(g, Color.WHITE, Color.WHITE);
                VectorCanvas.drawPlus(g, 12.2, 12.2, 2.3, 1.6f, p.accentCyan);
            }
            case "button-paneNewSkin" -> {
                fit16(g, w, h);
                drawShirt(g, Color.WHITE);
                VectorCanvas.drawPlus(g, 12.2, 12.2, 2.3, 1.6f, p.accentCyan);
            }
            case "button-paneSettings" -> {
                fit16(g, w, h);
                drawSliders(g, Color.WHITE, Color.WHITE);
            }
        }
    }

    private void drawHamburger(Graphics2D g, int w, int h, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.3f));
        for (int i = -1; i <= 1; i++) {
            double y = h * 0.5 + i * 3.0;
            g.draw(new Line2D.Double(1.2, y, w - 1.2, y));
        }
    }

    private void paintIcon(Graphics2D g, String fullName, int w, int h) {
        String state = "normal";
        String base = fullName;
        if (base.endsWith("-disabled")) {
            state = "disabled";
            base = base.substring(0, base.length() - 9);
        } else if (base.endsWith("-inactive")) {
            state = "inactive";
            base = base.substring(0, base.length() - 9);
        } else if (base.endsWith("-over")) {
            state = "over";
            base = base.substring(0, base.length() - 5);
        } else if (base.endsWith("-checked")) {
            state = "checked";
            base = base.substring(0, base.length() - 8);
        } else if (base.endsWith("-active")) {
            state = "active";
            base = base.substring(0, base.length() - 7);
        }

        Color fg;
        if (WHITE_TINT_BASES.contains(base) && state.equals("normal")) {
            fg = Color.WHITE;
        } else {
            fg = switch (state) {
                case "disabled" -> p.iconDisabled;
                case "inactive" -> SkinPalette.withAlpha(p.iconPrimary, 145);
                case "over" -> p.iconBright;
                case "checked", "active" -> p.accentCyan;
                default -> SkinPalette.hex("#E2E8F0");
            };
        }
        Color accent = switch (state) {
            case "disabled" -> p.iconDisabled;
            case "inactive" -> SkinPalette.withAlpha(p.accentCyan, 130);
            case "checked", "active" -> p.accentCyan;
            default -> p.accentCyan;
        };

        // Special non-16x16 regions handled natively
        if (base.equals("icon-tabInsert")) {
            drawTabInsert(g, w, h, p.accentCyan);
            return;
        }
        if (base.startsWith("icon-overlay-")) {
            drawOverlayBadge(g, w, h, base);
            return;
        }

        fit16(g, w, h);
        paintGlyph16(g, base, state, fg, accent);
    }

    private void fit16(Graphics2D g, int w, int h) {
        double s = Math.min(w, h) / 16.0;
        double ox = (w - 16.0 * s) * 0.5;
        double oy = (h - 16.0 * s) * 0.5;
        g.translate(ox, oy);
        g.scale(s, s);
        g.setStroke(VectorCanvas.stroke(1.45f));
    }

    private void drawTabInsert(Graphics2D g, int w, int h, Color c) {
        double cx = w * 0.5;
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.8f));
        g.draw(new Line2D.Double(cx, 3, cx, h - 3));
        GeneralPath top = new GeneralPath();
        top.moveTo(cx - 4, 2);
        top.lineTo(cx + 4, 2);
        top.lineTo(cx, 7);
        top.closePath();
        g.fill(top);
        GeneralPath bot = new GeneralPath();
        bot.moveTo(cx - 4, h - 2);
        bot.lineTo(cx + 4, h - 2);
        bot.lineTo(cx, h - 7);
        bot.closePath();
        g.fill(bot);
    }

    private void drawOverlayBadge(Graphics2D g, int w, int h, String base) {
        double cx = w * 0.5, cy = h * 0.5, r = Math.min(w, h) * 0.44;
        if (base.equals("icon-overlay-failed")) {
            VectorCanvas.drawCircle(g, cx, cy, r, p.accentRed, p.bgBase, 0.8f);
            VectorCanvas.drawCross(g, cx, cy, r * 0.42, 1.3f, Color.WHITE);
        } else if (base.equals("icon-overlay-warning")) {
            GeneralPath tri = new GeneralPath();
            tri.moveTo(cx, 1.0);
            tri.lineTo(w - 0.8, h - 1.0);
            tri.lineTo(0.8, h - 1.0);
            tri.closePath();
            g.setColor(p.accentAmber);
            g.fill(tri);
            g.setColor(p.bgBase);
            g.setStroke(VectorCanvas.stroke(1.2f));
            g.draw(new Line2D.Double(cx, 3.8, cx, 6.2));
            VectorCanvas.drawCircle(g, cx, 7.8, 0.65, p.bgBase, null, 0);
        } else {
            VectorCanvas.drawCircle(g, cx, cy, r, p.accentAnimate, p.bgBase, 0.8f);
            g.setColor(Color.WHITE);
            g.setStroke(VectorCanvas.stroke(1.2f));
            g.draw(new Line2D.Double(cx, cy - 2.3, cx, cy + 0.6));
            VectorCanvas.drawCircle(g, cx, cy + 2.2, 0.65, Color.WHITE, null, 0);
        }
    }

    private void paintGlyph16(Graphics2D g, String base, String state, Color fg, Color accent) {
        boolean isNormal = state.equals("normal");
        Color green = isNormal ? p.accentGreen : fg;
        Color amber = isNormal ? p.accentAmber : fg;
        Color orange = isNormal ? p.accentAnimate : fg;
        Color red = isNormal ? p.accentRed : fg;
        Color violet = isNormal ? p.accentViolet : fg;

        switch (base) {
            // === Transform Tools ===
            case "icon-rotate" -> drawRotate(g, fg);
            case "icon-translate" -> drawTranslate(g, fg);
            case "icon-scale" -> drawScale(g, fg);
            case "icon-shear" -> drawShear(g, amber);
            case "icon-poseBones" -> drawPose(g, fg);
            case "icon-weights" -> drawWeights(g, isNormal ? p.accentCyan : fg);
            case "icon-drawBones" -> drawDrawBones(g, fg, accent);

            // === Axis / Compensate ===
            case "icon-axisLocal" -> drawAxisSpace(g, fg, accent, 0);
            case "icon-axisParent" -> drawAxisSpace(g, fg, green, 1);
            case "icon-axisWorld" -> drawGlobe(g, fg, accent);
            case "icon-boneComp" -> { drawBone(g, fg, accent); drawLockPinBadge(g, accent); }
            case "icon-attachmentComp" -> { drawImageFrame(g, fg, accent); drawLockPinBadge(g, green); }

            // === Tree Hierarchy & Items ===
            case "icon-bone", "icon-boneIcon" -> drawBone(g, fg, accent);
            case "icon-boneConstrained" -> { drawBone(g, fg, orange); drawBadgeDot(g, 13, 3, orange); }
            case "icon-boneDisabled" -> drawBone(g, SkinPalette.withAlpha(fg, 120), SkinPalette.withAlpha(fg, 120));
            case "icon-boneLength" -> {
                drawBone(g, fg, accent);
                g.setColor(accent);
                g.setStroke(VectorCanvas.stroke(1.2f));
                g.draw(new Line2D.Double(2, 13.5, 13.5, 13.5));
            }
            case "icon-slot", "icon-slot-colored" -> drawSlotFrame(g, fg, isNormal ? p.accentCyan : fg);
            case "icon-slotRoot" -> drawLayeredStack(g, accent, fg);
            case "icon-slot-color" -> VectorCanvas.fillStrokeRounded(g, 2.5, 2.5, 11, 11, 3, Color.WHITE, null, 0);
            case "icon-slot-orderUp" -> { drawSlotFrame(g, fg, green); VectorCanvas.drawChevronDown(g, 12.2, 4, -2.3, 1.5f, green); }
            case "icon-slot-orderDown" -> { drawSlotFrame(g, fg, orange); VectorCanvas.drawChevronDown(g, 12.2, 4, 2.3, 1.5f, orange); }
            case "icon-addSlot" -> { drawSlotFrame(g, fg, accent); drawPlusBadge(g, green); }
            case "icon-attachment" -> drawPaperclip(g, fg);
            case "icon-region" -> drawImageFrame(g, fg, accent);
            case "icon-mesh" -> drawMeshTriangle(g, isNormal ? p.accentCyan : fg, fg);
            case "icon-mesh-linked" -> { drawMeshTriangle(g, accent, fg); drawChainLink(g, 11.5, 11.5, green); }
            case "icon-mesh-source" -> { drawMeshTriangle(g, green, fg); VectorCanvas.drawCircle(g, 12, 12, 2.2, green, p.bgBase, 0.7f); }
            case "icon-meshUnlink" -> { drawChainLink(g, 8, 8, fg); g.setColor(red); g.draw(new Line2D.Double(3, 13, 13, 3)); }
            case "icon-boundingBox" -> drawDashedBox(g, fg);
            case "icon-clipping" -> drawScissorsClip(g, fg);
            case "icon-path" -> drawBezierPath(g, fg);
            case "icon-point" -> drawCrosshairPoint(g, fg);
            case "icon-skeleton" -> drawSkeletonFig(g, fg, accent);
            case "icon-skeletonAttachment" -> { drawSkeletonFig(g, fg, accent); drawChainLink(g, 12, 12, accent); }
            case "icon-newSkeleton" -> { drawSkeletonFig(g, fg, accent); drawPlusBadge(g, green); }
            case "icon-constraints" -> drawSliders(g, fg, orange);
            case "icon-constraintIK" -> drawConstraintElbow(g, fg, true);
            case "icon-constraintIKTarget" -> drawTargetCrosshair(g, orange);
            case "icon-constraintPath" -> drawBezierPath(g, fg);
            case "icon-constraintPathTarget" -> drawTargetCrosshair(g, amber);
            case "icon-constraintTransform" -> drawTransformLink(g, fg);
            case "icon-constraintTransformTarget" -> drawTargetCrosshair(g, green);
            case "icon-constraintTarget" -> drawTargetCrosshair(g, fg);
            case "icon-drawOrderRoot" -> drawLayeredStack(g, accent, fg);
            case "icon-skinsRoot", "icon-skin" -> drawShirt(g, fg);
            case "icon-skinAdd" -> { drawShirt(g, fg); drawPlusBadge(g, green); }
            case "icon-skinRemove" -> { drawShirt(g, fg); drawMinusBadge(g, red); }
            case "icon-skinPlaceholder" -> drawPlaceholderDashed(g, orange);
            case "icon-eventRoot", "icon-event" -> drawFlag(g, violet);
            case "icon-event-audio" -> { drawFlag(g, green); drawSpeakerWaves(g, green); }
            case "icon-eventFloat" -> drawHashNum(g, accent, true);
            case "icon-eventInteger" -> drawHashNum(g, amber, false);
            case "icon-eventString" -> drawQuoteGlyph(g, green);
            case "icon-newEvent" -> { drawFlag(g, violet); drawPlusBadge(g, green); }
            case "icon-animationRoot", "icon-animation" -> drawClapper(g, fg, accent);
            case "icon-imageRoot", "icon-folder" -> drawFolder(g, fg);
            case "icon-image" -> drawImageFrame(g, fg, accent);
            case "icon-imagePath" -> { drawFolder(g, fg); drawBadgeDot(g, 12.5, 4, accent); }
            case "icon-imageUnused" -> drawBrokenSquare(g, fg, amber);
            case "icon-audioRoot", "icon-audio" -> drawNoteMusic(g, fg, green);
            case "icon-audioMute" -> { drawSpeaker(g, fg); g.setColor(red); g.draw(new Line2D.Double(3, 13, 13, 3)); }
            case "icon-audioPath" -> { drawFolder(g, amber); drawBadgeDot(g, 12.5, 4, green); }
            case "icon-audioUnused" -> { drawNoteMusic(g, fg, amber); drawBadgeDot(g, 12.5, 3.5, amber); }

            // === Mesh / Path / Bounds / Clipping Edit Modes ===
            case "icon-editMesh", "icon-editMeshModify" -> drawMeshTriangle(g, accent, fg);
            case "icon-editMeshNew" -> { drawMeshTriangle(g, accent, fg); drawPlusBadge(g, green); }
            case "icon-editMeshCreate" -> { drawMeshTriangle(g, fg, accent); VectorCanvas.drawCircle(g, 4, 4, 1.5, green, null, 0); }
            case "icon-editMeshDelete" -> { drawMeshTriangle(g, fg, red); drawMinusBadge(g, red); }
            case "icon-editMeshGenerate" -> drawGridMesh(g, accent);
            case "icon-editMeshTrace" -> drawSparkTrace(g, accent, green);
            case "icon-editBounds" -> drawDashedBox(g, green);
            case "icon-editBoundsNew" -> { drawDashedBox(g, green); drawPlusBadge(g, green); }
            case "icon-editBoundsCreate" -> { drawDashedBox(g, green); drawBadgeDot(g, 3, 3, accent); }
            case "icon-editBoundsDelete" -> { drawDashedBox(g, fg); drawMinusBadge(g, red); }
            case "icon-editClipping" -> drawScissorsClip(g, red);
            case "icon-editClippingNew" -> { drawScissorsClip(g, red); drawPlusBadge(g, green); }
            case "icon-editClippingCreate" -> { drawScissorsClip(g, fg); drawBadgeDot(g, 3, 3, accent); }
            case "icon-editClippingDelete" -> { drawScissorsClip(g, fg); drawMinusBadge(g, red); }
            case "icon-editPath" -> drawBezierPath(g, amber);
            case "icon-editPathNew" -> { drawBezierPath(g, amber); drawPlusBadge(g, green); }
            case "icon-editPathCreate" -> { drawBezierPath(g, amber); drawBadgeDot(g, 3, 3, accent); }
            case "icon-editPathDelete" -> { drawBezierPath(g, fg); drawMinusBadge(g, red); }
            case "icon-selectVerts" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(3, 12, 8, 3));
                g.draw(new Line2D.Double(8, 3, 13, 12));
                VectorCanvas.drawCircle(g, 3, 12, 1.8, accent, p.bgBase, 0.5f);
                VectorCanvas.drawCircle(g, 8, 3, 1.8, accent, p.bgBase, 0.5f);
                VectorCanvas.drawCircle(g, 13, 12, 1.8, accent, p.bgBase, 0.5f);
            }
            case "icon-selectBones" -> drawBoxSelect(g, fg, accent);
            case "icon-weightAdd" -> { drawWeights(g, fg); drawPlusBadge(g, green); }
            case "icon-weightRemove" -> { drawWeights(g, fg); drawMinusBadge(g, red); }
            case "icon-weightReplace" -> { drawWeights(g, fg); drawArrowsSwap(g, 11.5, 11.5, accent); }
            case "icon-weightDirect" -> drawTargetCrosshair(g, accent);

            // === Curves, Keyframes, Playback ===
            case "icon-curveLinear" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(2.5, 13.5, 13.5, 2.5));
                VectorCanvas.drawCircle(g, 2.5, 13.5, 1.6, accent, null, 0);
                VectorCanvas.drawCircle(g, 13.5, 2.5, 1.6, accent, null, 0);
            }
            case "icon-curveBezier" -> {
                g.setColor(fg);
                GeneralPath b = new GeneralPath();
                b.moveTo(2.5, 13.5);
                b.curveTo(9, 13.5, 7, 2.5, 13.5, 2.5);
                g.draw(b);
                VectorCanvas.drawCircle(g, 2.5, 13.5, 1.6, accent, null, 0);
                VectorCanvas.drawCircle(g, 13.5, 2.5, 1.6, accent, null, 0);
            }
            case "icon-curveStepped", "icon-stepped" -> {
                g.setColor(fg);
                GeneralPath s = new GeneralPath();
                s.moveTo(2.5, 13.5);
                s.lineTo(8, 13.5);
                s.lineTo(8, 2.5);
                s.lineTo(13.5, 2.5);
                g.draw(s);
            }
            case "icon-interpolated" -> {
                g.setColor(accent);
                GeneralPath b = new GeneralPath();
                b.moveTo(2.5, 13);
                b.curveTo(6, 13, 10, 3, 13.5, 3);
                g.draw(b);
            }
            case "icon-holdPrevious" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(3, 8, 11, 8));
                VectorCanvas.drawDiamond(g, 12.5, 8, 2.2, amber, null, 0);
            }
            case "icon-key" -> VectorCanvas.drawDiamond(g, 8, 8, 4.5, fg, null, 0);
            case "icon-autoKey", "icon-autoKey-checked" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5.5, isNormal ? SkinPalette.withAlpha(red, 55) : null, red, 1.5f);
                VectorCanvas.drawCircle(g, 8, 8, 2.6, red, null, 0);
            }
            case "icon-keyAdjust", "icon-keyAdjust-checked" -> drawSliders(g, fg, isNormal ? orange : fg);
            case "icon-keyOffset" -> {
                VectorCanvas.drawDiamond(g, 6, 8, 3.3, null, fg, 1.4f);
                g.setColor(accent);
                g.draw(new Line2D.Double(10, 8, 14.5, 8));
                g.draw(new Line2D.Double(12.2, 5.8, 14.5, 8));
                g.draw(new Line2D.Double(12.2, 10.2, 14.5, 8));
            }
            case "icon-keyShift" -> {
                VectorCanvas.drawDiamond(g, 4.5, 8, 2.6, fg, null, 0);
                VectorCanvas.drawDiamond(g, 11.5, 8, 2.6, accent, null, 0);
                g.setColor(fg);
                g.draw(new Line2D.Double(7, 8, 9, 8));
            }
            case "icon-keyFirst" -> drawStepArrow(g, fg, true, true);
            case "icon-keyLast" -> drawStepArrow(g, fg, false, true);
            case "icon-keyPrev" -> drawTriangle(g, fg, true);
            case "icon-keyNext" -> drawTriangle(g, fg, false);
            case "icon-playForward" -> drawPlayTriangle(g, fg, false);
            case "icon-playBackward" -> drawPlayTriangle(g, fg, true);
            case "icon-repeat" -> drawLoopArrows(g, fg);
            case "icon-playbackOptions" -> drawSliders(g, fg, accent);

            // === Standard Actions / Edit / Dialog / TitleBar ===
            case "icon-titleOpen", "icon-welcomeOpen" -> drawFolder(g, fg);
            case "icon-titleSave", "icon-save" -> drawSaveDisk(g, fg);
            case "icon-saveAs" -> { drawSaveDisk(g, fg); drawPlusBadge(g, accent); }
            case "icon-titleUndo", "icon-arrowLeft" -> drawUndoArrow(g, fg, true);
            case "icon-titleRedo", "icon-arrowRight" -> drawUndoArrow(g, fg, false);
            case "icon-arrowUp" -> drawArrowVert(g, fg, true);
            case "icon-arrowDown" -> drawArrowVert(g, fg, false);
            case "icon-arrowRight-large" -> VectorCanvas.drawChevronRight(g, 8, 8, 4.3, 1.8f, fg);
            case "icon-chevron-right" -> VectorCanvas.drawChevronRight(g, 8, 8, 3.0, 1.5f, fg);
            case "icon-arrowReplace", "icon-replace" -> drawArrowsSwap(g, 8, 8, fg);
            case "icon-new", "icon-welcomeNew", "icon-newProject" -> drawFilePlus(g, fg, accent);
            case "icon-importProject" -> drawImportBox(g, fg, accent);
            case "icon-importData" -> drawImportBox(g, fg, green);
            case "icon-export" -> drawExportBox(g, fg, accent);
            case "icon-load" -> drawDownload(g, fg, accent);
            case "icon-recentProjects", "icon-clock" -> drawClock(g, fg);
            case "icon-favorite" -> drawStar(g, isNormal ? SkinPalette.withAlpha(amber, 190) : fg, isNormal ? amber : fg);
            case "icon-favorite-checked" -> drawStar(g, amber, amber);
            case "icon-favorite-over" -> drawStar(g, SkinPalette.withAlpha(amber, 110), Color.WHITE);
            case "icon-pin" -> drawPin(g, fg);
            case "icon-pin-checked" -> drawPin(g, accent);
            case "icon-pin-over" -> drawPin(g, p.iconBright);
            case "icon-browse" -> drawFolder(g, fg);
            case "icon-clear" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5.5, new Color(255, 255, 255, 25), null, 0);
                VectorCanvas.drawCross(g, 8, 8, 2.7, 1.4f, fg);
            }
            case "icon-clear-over" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5.5, new Color(255, 255, 255, 50), null, 0);
                VectorCanvas.drawCross(g, 8, 8, 2.7, 1.5f, p.iconBright);
            }
            case "icon-dialogClose", "icon-x", "icon-cancel" -> VectorCanvas.drawCross(g, 8, 8, 4.2, 1.6f, fg);
            case "icon-ok" -> VectorCanvas.drawCheck(g, 8, 8, 4.8, 1.8f, isNormal ? green : fg);
            case "icon-discard" -> drawTrash(g, red);
            case "icon-delete" -> drawTrash(g, fg);
            case "icon-cut" -> drawScissorsClip(g, fg);
            case "icon-copy", "icon-duplicate" -> drawCopySheets(g, fg);
            case "icon-duplicate-linked" -> { drawCopySheets(g, fg); drawBadgeDot(g, 12.5, 3.5, accent); }
            case "icon-paste" -> drawClipboard(g, fg);
            case "icon-rename" -> drawCursorEdit(g, fg);
            case "icon-edit" -> drawPencil(g, fg);
            case "icon-cleanUp" -> drawSparkTrace(g, fg, green);
            case "icon-prune" -> drawFilterFunnel(g, red);
            case "icon-smooth" -> {
                g.setColor(fg);
                GeneralPath wv = new GeneralPath();
                wv.moveTo(2, 11);
                wv.curveTo(5, 3, 11, 13, 14, 5);
                g.draw(wv);
            }
            case "icon-split" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(2, 8, 7, 8));
                g.draw(new Line2D.Double(7, 8, 13, 3));
                g.draw(new Line2D.Double(7, 8, 13, 13));
            }
            case "icon-reverse" -> drawUndoArrow(g, fg, true);
            case "icon-reset", "icon-refresh", "icon-refreshFolder" -> drawRefresh(g, fg);
            case "icon-defaults" -> drawSliders(g, fg, accent);
            case "icon-help" -> drawQuestionCircle(g, fg);
            case "icon-credits" -> drawUsers(g, fg);
            case "icon-log", "icon-logOut" -> drawDocLines(g, fg);
            case "icon-otherVersion", "icon-updateBindings" -> drawArrowsSwap(g, 8, 8, fg);
            case "icon-pack" -> drawPackageBox(g, fg, accent);
            case "icon-unpack" -> drawPackageBox(g, fg, orange);
            case "icon-packSettings" -> drawGear(g, fg);

            // === Filters, Views, Navigation, Search ===
            case "icon-filter" -> drawFilterFunnel(g, fg);
            case "icon-filter-active" -> drawFilterFunnel(g, accent);
            case "icon-expand" -> drawExpandArrows(g, fg, true);
            case "icon-collapse" -> drawExpandArrows(g, fg, false);
            case "icon-focus", "icon-match" -> drawTargetCrosshair(g, accent);
            case "icon-search-magnifier", "icon-zoom-magnifier" -> drawMagnifier(g, fg);
            case "icon-search-prev" -> VectorCanvas.drawChevronDown(g, 8, 8, -3.5, 1.6f, fg);
            case "icon-search-next" -> VectorCanvas.drawChevronDown(g, 8, 8, 3.5, 1.6f, fg);
            case "icon-zoom-fit" -> drawZoomFit(g, fg);
            case "icon-rulers" -> drawRuler(g, fg);
            case "icon-lock" -> drawPadlock(g, fg);
            case "icon-views" -> drawLayoutGrid(g, fg);
            case "icon-viewsMinimize" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(3, 12.5, 13, 12.5));
                g.draw(new Line2D.Double(8, 3, 8, 10));
                VectorCanvas.drawChevronDown(g, 8, 8.5, 2.5, 1.5f, fg);
            }

            // === Properties & Viewport Options ===
            case "icon-all" -> drawLayoutGrid(g, fg);
            case "icon-auto" -> drawSparkTrace(g, accent, fg);
            case "icon-balance" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(8, 3, 8, 13));
                g.draw(new Line2D.Double(3, 6, 13, 4));
                VectorCanvas.drawCircle(g, 3, 10, 1.8, accent, null, 0);
                VectorCanvas.drawCircle(g, 13, 8, 1.8, accent, null, 0);
            }
            case "icon-bind" -> drawChainLink(g, 8, 8, fg);
            case "icon-blending" -> {
                VectorCanvas.drawCircle(g, 6.2, 8, 3.8, SkinPalette.withAlpha(accent, 90), fg, 1.3f);
                VectorCanvas.drawCircle(g, 9.8, 8, 3.8, SkinPalette.withAlpha(violet, 90), fg, 1.3f);
            }
            case "icon-checkers" -> {
                g.setColor(fg);
                g.drawRect(3, 3, 10, 10);
                g.fillRect(3, 3, 5, 5);
                g.fillRect(8, 8, 5, 5);
            }
            case "icon-color" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5.2, null, fg, 1.3f);
                VectorCanvas.drawCircle(g, 6.5, 6.5, 1.6, accent, null, 0);
                VectorCanvas.drawCircle(g, 9.8, 7.0, 1.4, red, null, 0);
                VectorCanvas.drawCircle(g, 8.0, 10.2, 1.4, green, null, 0);
            }
            case "icon-currentToolFilter" -> drawTargetCrosshair(g, fg);
            case "icon-flipX" -> drawFlip(g, fg, accent, true);
            case "icon-flipY" -> drawFlip(g, fg, accent, false);
            case "icon-freeze" -> {
                g.setColor(accent);
                g.draw(new Line2D.Double(8, 2, 8, 14));
                g.draw(new Line2D.Double(2.8, 5, 13.2, 11));
                g.draw(new Line2D.Double(13.2, 5, 2.8, 11));
            }
            case "icon-ghosting" -> {
                VectorCanvas.drawCircle(g, 6.5, 8, 4.0, null, SkinPalette.withAlpha(fg, 140), 1.3f);
                VectorCanvas.drawCircle(g, 10.0, 8, 4.0, null, fg, 1.4f);
            }
            case "icon-graphPresets" -> {
                g.setColor(fg);
                GeneralPath pth = new GeneralPath();
                pth.moveTo(2, 12);
                pth.curveTo(5, 12, 5, 4, 8, 4);
                pth.curveTo(11, 4, 11, 12, 14, 12);
                g.draw(pth);
            }
            case "icon-ikMix" -> drawPercent(g, fg);
            case "icon-ikSoftness" -> {
                g.setColor(fg);
                GeneralPath pth = new GeneralPath();
                pth.moveTo(2, 12);
                pth.quadTo(8, 12, 14, 4);
                g.draw(pth);
            }
            case "icon-inherit" -> {
                VectorCanvas.drawCircle(g, 5, 4, 2, null, fg, 1.3f);
                g.setColor(fg);
                g.draw(new Line2D.Double(5, 6, 5, 12));
                g.draw(new Line2D.Double(5, 11, 10, 11));
                VectorCanvas.drawCircle(g, 12, 11, 2, accent, null, 0);
            }
            case "icon-none" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5.2, null, fg, 1.4f);
                g.draw(new Line2D.Double(4.5, 11.5, 11.5, 4.5));
            }
            case "icon-null" -> VectorCanvas.drawCircle(g, 8, 8, 4.5, null, fg, 1.4f);
            case "icon-options", "icon-optionsVisibility" -> drawEye(g, 16, 16, fg, false);
            case "icon-optionsName" -> drawTagLabel(g, fg);
            case "icon-optionsSelect" -> drawCursorArrow(g, fg);
            case "icon-pathLength" -> drawRuler(g, fg);
            case "icon-position" -> drawCrosshairPoint(g, fg);
            case "icon-previewAdditive" -> drawPlusBadge(g, accent);
            case "icon-previewRemove" -> drawMinusBadge(g, red);
            case "icon-setParent" -> {
                VectorCanvas.drawCircle(g, 4.5, 11.5, 2.2, null, fg, 1.4f);
                VectorCanvas.drawCircle(g, 11.5, 4.5, 2.2, accent, null, 0);
                g.setColor(fg);
                g.draw(new Line2D.Double(6, 10, 10, 6));
            }
            case "icon-spacing" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(3, 3, 3, 13));
                g.draw(new Line2D.Double(13, 3, 13, 13));
                g.draw(new Line2D.Double(5.5, 8, 10.5, 8));
            }
            case "icon-volume" -> drawSpeakerWaves(g, fg);

            // === File types & Platforms ===
            case "icon-file-project" -> { drawDoc(g, fg); VectorCanvas.drawCircle(g, 8, 9.5, 2.0, accent, null, 0); }
            case "icon-file-data" -> { drawDoc(g, fg); g.setColor(amber); g.draw(new Line2D.Double(5.5, 8.5, 10.5, 8.5)); g.draw(new Line2D.Double(5.5, 11, 8.5, 11)); }
            case "icon-file-atlas" -> { drawDoc(g, fg); g.setColor(green); g.draw(new Rectangle2D.Double(5.5, 7, 5, 5)); }
            case "icon-file-media" -> { drawDoc(g, fg); drawPlayTriangleScaled(g, 8, 9.5, 2.5, accent); }
            case "icon-file-settings" -> drawGear(g, fg);
            case "icon-mac" -> drawMonitor(g, fg, "M");
            case "icon-windows", "icon-windowsLinux" -> drawLayoutGrid(g, fg);
            case "icon-mainToolbarDrag", "icon-mainToolbarDrag-up" -> drawGripDots(g, fg);

            // === View Tabs ===
            case "icon-tabTree" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(4, 3, 4, 12.5));
                g.draw(new Line2D.Double(4, 6, 12, 6));
                g.draw(new Line2D.Double(4, 11.5, 12, 11.5));
                VectorCanvas.drawCircle(g, 4, 3.5, 1.5, accent, null, 0);
            }
            case "icon-tabOutline" -> {
                VectorCanvas.drawCircle(g, 8, 8, 5, null, fg, 1.4f);
                VectorCanvas.drawCircle(g, 8, 8, 2.2, null, accent, 1.2f);
            }
            case "icon-tabSkins" -> drawShirt(g, fg);
            case "icon-tabAnimations" -> drawClapper(g, fg, accent);
            case "icon-tabAudio" -> drawNoteMusic(g, fg, accent);
            case "icon-tabDopesheet" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(2.5, 5, 13.5, 5));
                g.draw(new Line2D.Double(2.5, 11, 13.5, 11));
                VectorCanvas.drawDiamond(g, 6, 5, 2.0, accent, null, 0);
                VectorCanvas.drawDiamond(g, 11, 11, 2.0, green, null, 0);
            }
            case "icon-tabTimeline" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(2, 8, 14, 8));
                g.setColor(accent);
                g.draw(new Line2D.Double(8, 2.5, 8, 13.5));
            }
            case "icon-tabGhosting" -> {
                VectorCanvas.drawCircle(g, 6, 8, 3.6, null, SkinPalette.withAlpha(fg, 140), 1.3f);
                VectorCanvas.drawCircle(g, 10, 8, 3.6, null, fg, 1.4f);
            }
            case "icon-tabGraph" -> {
                g.setColor(fg);
                GeneralPath b = new GeneralPath();
                b.moveTo(2.5, 12.5);
                b.curveTo(7, 12.5, 9, 3.5, 13.5, 3.5);
                g.draw(b);
                VectorCanvas.drawCircle(g, 8, 8, 1.6, accent, null, 0);
            }
            case "icon-tabMeshTools" -> drawMeshTriangle(g, accent, fg);
            case "icon-tabMetrics" -> {
                g.setColor(fg);
                g.draw(new Line2D.Double(2, 11, 5, 11));
                g.draw(new Line2D.Double(5, 11, 7, 4));
                g.draw(new Line2D.Double(7, 4, 9.5, 13));
                g.draw(new Line2D.Double(9.5, 13, 11.5, 8));
                g.draw(new Line2D.Double(11.5, 8, 14, 8));
            }
            case "icon-tabOverview" -> drawLayoutGrid(g, fg);
            case "icon-tabPlayback" -> drawPlayTriangle(g, fg, false);
            case "icon-tabPreview" -> drawEye(g, 16, 16, fg, false);
            case "icon-tabSlotColor" -> {
                VectorCanvas.fillStrokeRounded(g, 3, 3, 10, 10, 3, SkinPalette.withAlpha(accent, 90), fg, 1.3f);
            }
            case "icon-tabWeights" -> drawWeights(g, accent);
            case "icon-tabInspector" -> drawSliders(g, fg, accent);

            // === Studio Extension Icons ===
            case "icon-modern-welcome-docs" -> drawDocLines(g, fg);
            case "icon-modern-chevrons-updown" -> {
                VectorCanvas.drawChevronDown(g, 8, 5, -2.5, 1.4f, fg);
                VectorCanvas.drawChevronDown(g, 8, 11, 2.5, 1.4f, fg);
            }
            case "icon-modern-sliders" -> drawSliders(g, fg, accent);
            case "icon-modern-home" -> {
                Color homeColor = state.equals("over") ? Color.WHITE : p.iconPrimary;
                g.setColor(homeColor);
                g.setStroke(VectorCanvas.stroke(1.45f));
                GeneralPath roof = new GeneralPath();
                roof.moveTo(2.0, 7.8);
                roof.lineTo(8.0, 2.4);
                roof.lineTo(14.0, 7.8);
                g.draw(roof);
                GeneralPath body = new GeneralPath();
                body.moveTo(3.6, 6.7);
                body.lineTo(3.6, 13.5);
                body.lineTo(6.4, 13.5);
                body.lineTo(6.4, 9.6);
                body.lineTo(9.6, 9.6);
                body.lineTo(9.6, 13.5);
                body.lineTo(12.4, 13.5);
                body.lineTo(12.4, 6.7);
                g.draw(body);
            }
            case "icon-mode-setup" -> {
                g.setStroke(VectorCanvas.stroke(1.45f));
                GeneralPath bone = new GeneralPath();
                bone.moveTo(4.6, 11.4);
                bone.lineTo(7.4, 6.8);
                bone.lineTo(11.4, 4.6);
                bone.lineTo(9.2, 8.6);
                bone.closePath();
                g.setColor(SkinPalette.withAlpha(fg, 55));
                g.fill(bone);
                g.setColor(fg);
                g.draw(bone);
                VectorCanvas.drawCircle(g, 4.1, 11.9, 1.9, p.bgHeader, fg, 1.35f);
                VectorCanvas.drawCircle(g, 11.9, 4.1, 1.6, p.bgHeader, fg, 1.35f);
            }
            case "icon-mode-animate" -> drawPlayTriangle(g, fg, false);

            default -> VectorCanvas.drawCircle(g, 8, 8, 4.0, null, fg, 1.4f);
        }
    }

    // === Reusable crisp geometric primitives (normalized 16x16 coordinate grid) ===

    private void drawRotate(Graphics2D g, Color c) {
        VectorCanvas.drawArc(g, 8, 8, 5.0, 45, 270, 1.6f, c);
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        GeneralPath head = new GeneralPath();
        head.moveTo(11.5, 2.2);
        head.lineTo(12.2, 5.4);
        head.lineTo(9.0, 5.0);
        g.draw(head);
    }

    private void drawTranslate(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        g.draw(new Line2D.Double(8, 2, 8, 14));
        g.draw(new Line2D.Double(2, 8, 14, 8));
        // Arrow tips
        g.draw(new Line2D.Double(6, 4, 8, 2));
        g.draw(new Line2D.Double(10, 4, 8, 2));
        g.draw(new Line2D.Double(6, 12, 8, 14));
        g.draw(new Line2D.Double(10, 12, 8, 14));
        g.draw(new Line2D.Double(4, 6, 2, 8));
        g.draw(new Line2D.Double(4, 10, 2, 8));
        g.draw(new Line2D.Double(12, 6, 14, 8));
        g.draw(new Line2D.Double(12, 10, 14, 8));
    }

    private void drawScale(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        g.draw(new RoundRectangle2D.Double(2.5, 5.5, 8, 8, 1.5, 1.5));
        g.draw(new Line2D.Double(9.5, 6.5, 13.5, 2.5));
        g.draw(new Line2D.Double(10.5, 2.5, 13.5, 2.5));
        g.draw(new Line2D.Double(13.5, 2.5, 13.5, 5.5));
    }

    private void drawShear(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        GeneralPath pth = new GeneralPath();
        pth.moveTo(5.5, 3);
        pth.lineTo(13.5, 3);
        pth.lineTo(10.5, 13);
        pth.lineTo(2.5, 13);
        pth.closePath();
        g.draw(pth);
    }

    private void drawPose(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.55f));
        VectorCanvas.drawCircle(g, 8, 3.3, 1.7, null, c, 1.5f);
        g.draw(new Line2D.Double(8, 5, 8, 10));
        g.draw(new Line2D.Double(3.5, 7, 12.5, 7));
        g.draw(new Line2D.Double(8, 10, 5, 14));
        g.draw(new Line2D.Double(8, 10, 11, 14));
    }

    private void drawWeights(Graphics2D g, Color c) {
        VectorCanvas.drawArc(g, 8, 4.5, 1.8, 0, 360, 1.4f, c);
        GeneralPath trap = new GeneralPath();
        trap.moveTo(4.2, 6.8);
        trap.lineTo(11.8, 6.8);
        trap.lineTo(13.2, 13.5);
        trap.lineTo(2.8, 13.5);
        trap.closePath();
        g.setColor(SkinPalette.withAlpha(c, 55));
        g.fill(trap);
        g.setColor(c);
        g.draw(trap);
    }

    private void drawDrawBones(Graphics2D g, Color fg, Color accent) {
        drawBone(g, fg, accent);
        drawPlusBadge(g, accent);
    }

    private void drawBone(Graphics2D g, Color c, Color jointColor) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        GeneralPath body = new GeneralPath();
        body.moveTo(3.5, 12.5);
        body.lineTo(10.5, 3.0);
        body.lineTo(13.0, 5.5);
        body.closePath();
        g.draw(body);
        VectorCanvas.drawCircle(g, 3.5, 12.5, 1.9, jointColor, p.bgBase, 0.7f);
    }

    private void drawSlotFrame(Graphics2D g, Color c, Color accent) {
        VectorCanvas.fillStrokeRounded(g, 3, 3, 10, 10, 2.5, SkinPalette.withAlpha(accent, 35), c, 1.4f);
        VectorCanvas.drawCircle(g, 8, 8, 1.6, accent, null, 0);
    }

    private void drawLayeredStack(Graphics2D g, Color topColor, Color baseColor) {
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.setColor(topColor);
        GeneralPath top = new GeneralPath();
        top.moveTo(8, 2.5);
        top.lineTo(13.5, 5.5);
        top.lineTo(8, 8.5);
        top.lineTo(2.5, 5.5);
        top.closePath();
        g.draw(top);
        g.setColor(baseColor);
        GeneralPath mid = new GeneralPath();
        mid.moveTo(2.5, 8.5);
        mid.lineTo(8, 11.5);
        mid.lineTo(13.5, 8.5);
        g.draw(mid);
        GeneralPath bot = new GeneralPath();
        bot.moveTo(2.5, 11.3);
        bot.lineTo(8, 14.3);
        bot.lineTo(13.5, 11.3);
        g.draw(bot);
    }

    private void drawImageFrame(Graphics2D g, Color border, Color mountain) {
        VectorCanvas.fillStrokeRounded(g, 2.2, 2.8, 11.6, 10.4, 2.0, null, border, 1.4f);
        g.setColor(mountain);
        GeneralPath m = new GeneralPath();
        m.moveTo(3.2, 12.2);
        m.lineTo(6.5, 7.8);
        m.lineTo(9.0, 10.5);
        m.lineTo(11.2, 8.4);
        m.lineTo(13.2, 12.2);
        g.draw(m);
        VectorCanvas.drawCircle(g, 11.0, 5.4, 1.0, mountain, null, 0);
    }

    private void drawPaperclip(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        GeneralPath clip = new GeneralPath();
        clip.moveTo(11.5, 6.0);
        clip.lineTo(6.5, 11.0);
        clip.quadTo(4.0, 13.5, 6.2, 11.8);
        clip.lineTo(12.0, 6.0);
        clip.curveTo(13.5, 4.5, 11.5, 2.2, 9.8, 3.8);
        clip.lineTo(4.2, 9.4);
        clip.curveTo(2.5, 11.1, 4.8, 14.2, 7.2, 12.0);
        clip.lineTo(12.5, 6.7);
        g.draw(clip);
    }

    private void drawMeshTriangle(Graphics2D g, Color meshColor, Color edgeColor) {
        g.setColor(edgeColor);
        g.setStroke(VectorCanvas.stroke(1.35f));
        GeneralPath tri = new GeneralPath();
        tri.moveTo(8, 2.5);
        tri.lineTo(13.5, 13);
        tri.lineTo(2.5, 13);
        tri.closePath();
        g.draw(tri);
        g.setColor(meshColor);
        g.draw(new Line2D.Double(8, 2.5, 8, 9.5));
        g.draw(new Line2D.Double(2.5, 13, 8, 9.5));
        g.draw(new Line2D.Double(13.5, 13, 8, 9.5));
    }

    private void drawDashedBox(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1.0f, new float[]{2.5f, 2.2f}, 0));
        g.draw(new Rectangle2D.Double(2.5, 2.5, 11, 11));
        g.setStroke(VectorCanvas.stroke(1.4f));
    }

    private void drawScissorsClip(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        VectorCanvas.drawCircle(g, 4.5, 11.5, 2.0, null, c, 1.4f);
        VectorCanvas.drawCircle(g, 11.5, 11.5, 2.0, null, c, 1.4f);
        g.draw(new Line2D.Double(5.8, 10.0, 12.2, 3.0));
        g.draw(new Line2D.Double(10.2, 10.0, 3.8, 3.0));
    }

    private void drawBezierPath(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        GeneralPath pth = new GeneralPath();
        pth.moveTo(2.5, 12.5);
        pth.curveTo(5.5, 3, 10.5, 13, 13.5, 3.5);
        g.draw(pth);
        VectorCanvas.drawCircle(g, 2.5, 12.5, 1.6, c, null, 0);
        VectorCanvas.drawCircle(g, 13.5, 3.5, 1.6, c, null, 0);
    }

    private void drawCrosshairPoint(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 8, 8, 3.2, SkinPalette.withAlpha(c, 55), c, 1.5f);
        VectorCanvas.drawCircle(g, 8, 8, 1.2, c, null, 0);
    }

    private void drawSkeletonFig(Graphics2D g, Color c, Color joint) {
        VectorCanvas.drawCircle(g, 8, 3.2, 1.8, null, c, 1.4f);
        g.setColor(c);
        g.draw(new Line2D.Double(8, 5.2, 8, 10.0));
        g.draw(new Line2D.Double(3.8, 7.0, 12.2, 7.0));
        g.draw(new Line2D.Double(8, 10.0, 5.0, 14.0));
        g.draw(new Line2D.Double(8, 10.0, 11.0, 14.0));
        VectorCanvas.drawCircle(g, 8, 7.0, 1.2, joint, null, 0);
    }

    private void drawConstraintElbow(Graphics2D g, Color c, boolean withTarget) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        g.draw(new Line2D.Double(3, 12.5, 7, 4));
        g.draw(new Line2D.Double(7, 4, 13, 9.5));
        VectorCanvas.drawCircle(g, 7, 4, 1.5, p.accentAnimate, null, 0);
        if (withTarget) VectorCanvas.drawCircle(g, 13, 9.5, 1.7, p.accentCyan, null, 0);
    }

    private void drawTransformLink(Graphics2D g, Color c) {
        g.setColor(c);
        g.draw(new Rectangle2D.Double(2.5, 2.5, 5, 5));
        g.draw(new Rectangle2D.Double(8.5, 8.5, 5, 5));
        g.setColor(p.accentGreen);
        g.draw(new Line2D.Double(8.5, 4.5, 11.5, 4.5));
        g.draw(new Line2D.Double(11.5, 4.5, 11.5, 7.5));
    }

    private void drawTargetCrosshair(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 8, 8, 4.6, null, c, 1.4f);
        g.setColor(c);
        g.draw(new Line2D.Double(8, 1.5, 8, 4.2));
        g.draw(new Line2D.Double(8, 11.8, 8, 14.5));
        g.draw(new Line2D.Double(1.5, 8, 4.2, 8));
        g.draw(new Line2D.Double(11.8, 8, 14.5, 8));
        VectorCanvas.drawCircle(g, 8, 8, 1.4, c, null, 0);
    }

    private void drawShirt(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        GeneralPath s = new GeneralPath();
        s.moveTo(5.5, 3);
        s.lineTo(10.5, 3);
        s.lineTo(14, 6);
        s.lineTo(12, 8.5);
        s.lineTo(11, 7.5);
        s.lineTo(11, 13.5);
        s.lineTo(5, 13.5);
        s.lineTo(5, 7.5);
        s.lineTo(4, 8.5);
        s.lineTo(2, 6);
        s.closePath();
        g.draw(s);
    }

    private void drawFlag(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        g.draw(new Line2D.Double(3.5, 2.5, 3.5, 14));
        GeneralPath fl = new GeneralPath();
        fl.moveTo(3.5, 3);
        fl.lineTo(13, 5.8);
        fl.lineTo(3.5, 8.8);
        fl.closePath();
        g.setColor(SkinPalette.withAlpha(c, 85));
        g.fill(fl);
        g.setColor(c);
        g.draw(fl);
    }

    private void drawClapper(Graphics2D g, Color body, Color top) {
        VectorCanvas.fillStrokeRounded(g, 2.2, 5.2, 11.6, 8.2, 1.6, null, body, 1.4f);
        g.setColor(top);
        g.draw(new Line2D.Double(2.2, 5.2, 13.4, 2.6));
        g.draw(new Line2D.Double(5.5, 4.4, 7.0, 6.2));
        g.draw(new Line2D.Double(9.5, 3.5, 11.0, 5.4));
    }

    private void drawFolder(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        GeneralPath f = new GeneralPath();
        f.moveTo(2, 4);
        f.lineTo(6.2, 4);
        f.lineTo(7.6, 5.5);
        f.lineTo(13.8, 5.5);
        f.lineTo(13.8, 13);
        f.lineTo(2, 13);
        f.closePath();
        g.setColor(SkinPalette.withAlpha(c, 45));
        g.fill(f);
        g.setColor(c);
        g.draw(f);
    }

    private void drawNoteMusic(Graphics2D g, Color c, Color accent) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.draw(new Line2D.Double(6.5, 11, 6.5, 3.5));
        g.draw(new Line2D.Double(12.5, 9.5, 12.5, 2.5));
        g.draw(new Line2D.Double(6.5, 3.5, 12.5, 2.5));
        VectorCanvas.drawCircle(g, 4.8, 11.8, 1.9, accent, c, 1.0f);
        VectorCanvas.drawCircle(g, 10.8, 10.5, 1.9, accent, c, 1.0f);
    }

    private void drawSpeaker(Graphics2D g, Color c) {
        g.setColor(c);
        GeneralPath sp = new GeneralPath();
        sp.moveTo(2.5, 6.2);
        sp.lineTo(5.2, 6.2);
        sp.lineTo(9.0, 3.2);
        sp.lineTo(9.0, 12.8);
        sp.lineTo(5.2, 9.8);
        sp.lineTo(2.5, 9.8);
        sp.closePath();
        g.draw(sp);
    }

    private void drawSpeakerWaves(Graphics2D g, Color c) {
        drawSpeaker(g, c);
        VectorCanvas.drawArc(g, 9.2, 8.0, 2.6, -55, 110, 1.3f, c);
        VectorCanvas.drawArc(g, 9.2, 8.0, 4.8, -55, 110, 1.3f, c);
    }

    private void drawSliders(Graphics2D g, Color bar, Color knob) {
        g.setStroke(VectorCanvas.stroke(1.4f));
        double[] ys = {4.2, 8.0, 11.8};
        double[] kx = {10.5, 5.5, 9.5};
        for (int i = 0; i < 3; i++) {
            g.setColor(bar);
            g.draw(new Line2D.Double(2.5, ys[i], 13.5, ys[i]));
            VectorCanvas.drawCircle(g, kx[i], ys[i], 1.7, knob, p.bgBase, 0.7f);
        }
    }

    private void drawSaveDisk(Graphics2D g, Color c) {
        VectorCanvas.fillStrokeRounded(g, 2.5, 2.5, 11, 11, 1.8, null, c, 1.4f);
        g.setColor(c);
        g.draw(new Rectangle2D.Double(5, 2.5, 6, 4));
        g.draw(new Rectangle2D.Double(4.5, 9.0, 7, 4.5));
    }

    private void drawUndoArrow(Graphics2D g, Color c, boolean left) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        if (left) {
            VectorCanvas.drawArc(g, 8.5, 9.5, 4.5, -20, 165, 1.5f, c);
            g.draw(new Line2D.Double(3.5, 5.5, 3.5, 9.0));
            g.draw(new Line2D.Double(3.5, 9.0, 7.0, 8.5));
        } else {
            VectorCanvas.drawArc(g, 7.5, 9.5, 4.5, 15, 165, 1.5f, c);
            g.draw(new Line2D.Double(12.5, 5.5, 12.5, 9.0));
            g.draw(new Line2D.Double(12.5, 9.0, 9.0, 8.5));
        }
    }

    private void drawArrowVert(Graphics2D g, Color c, boolean up) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.5f));
        g.draw(new Line2D.Double(8, 3, 8, 13));
        if (up) {
            g.draw(new Line2D.Double(4.5, 6.5, 8, 3));
            g.draw(new Line2D.Double(11.5, 6.5, 8, 3));
        } else {
            g.draw(new Line2D.Double(4.5, 9.5, 8, 13));
            g.draw(new Line2D.Double(11.5, 9.5, 8, 13));
        }
    }

    private void drawArrowsSwap(Graphics2D g, double cx, double cy, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        double r = cx < 9 && cy < 9 ? 5.0 : 3.2;
        g.draw(new Line2D.Double(cx - r, cy - r * 0.45, cx + r, cy - r * 0.45));
        g.draw(new Line2D.Double(cx + r * 0.45, cy - r * 0.9, cx + r, cy - r * 0.45));
        g.draw(new Line2D.Double(cx - r, cy + r * 0.45, cx + r, cy + r * 0.45));
        g.draw(new Line2D.Double(cx - r * 0.45, cy + r * 0.9, cx - r, cy + r * 0.45));
    }

    private void drawRefresh(Graphics2D g, Color c) {
        VectorCanvas.drawArc(g, 8, 8, 4.8, 35, 290, 1.5f, c);
        g.setColor(c);
        g.draw(new Line2D.Double(11.0, 2.8, 12.6, 5.4));
        g.draw(new Line2D.Double(9.8, 5.6, 12.6, 5.4));
    }

    private void drawFilterFunnel(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        GeneralPath f = new GeneralPath();
        f.moveTo(2.5, 3);
        f.lineTo(13.5, 3);
        f.lineTo(9.4, 8.2);
        f.lineTo(9.4, 13.5);
        f.lineTo(6.6, 12.0);
        f.lineTo(6.6, 8.2);
        f.closePath();
        g.draw(f);
    }

    private void drawMagnifier(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 6.8, 6.8, 4.0, null, c, 1.5f);
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.6f));
        g.draw(new Line2D.Double(9.8, 9.8, 13.5, 13.5));
    }

    private void drawZoomFit(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        double d = 2.6, l = 3.2;
        g.draw(new Line2D.Double(d, d + l, d, d));
        g.draw(new Line2D.Double(d, d, d + l, d));
        g.draw(new Line2D.Double(16 - d - l, d, 16 - d, d));
        g.draw(new Line2D.Double(16 - d, d, 16 - d, d + l));
        g.draw(new Line2D.Double(d, 16 - d - l, d, 16 - d));
        g.draw(new Line2D.Double(d, 16 - d, d + l, 16 - d));
        g.draw(new Line2D.Double(16 - d - l, 16 - d, 16 - d, 16 - d));
        g.draw(new Line2D.Double(16 - d, 16 - d, 16 - d, 16 - d - l));
    }

    private void drawRuler(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.draw(new RoundRectangle2D.Double(4, 2, 8, 12, 1.2, 1.2));
        g.draw(new Line2D.Double(4, 5.2, 7.2, 5.2));
        g.draw(new Line2D.Double(4, 8.0, 6.2, 8.0));
        g.draw(new Line2D.Double(4, 10.8, 7.2, 10.8));
    }

    private void drawPadlock(Graphics2D g, Color c) {
        VectorCanvas.fillStrokeRounded(g, 3.5, 7, 9, 6.5, 1.6, SkinPalette.withAlpha(c, 45), c, 1.4f);
        VectorCanvas.drawArc(g, 8, 6.8, 2.8, 0, 180, 1.45f, c);
    }

    private void drawLayoutGrid(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.35f));
        g.draw(new RoundRectangle2D.Double(2.5, 2.5, 4.5, 4.5, 1, 1));
        g.draw(new RoundRectangle2D.Double(9.0, 2.5, 4.5, 4.5, 1, 1));
        g.draw(new RoundRectangle2D.Double(2.5, 9.0, 4.5, 4.5, 1, 1));
        g.draw(new RoundRectangle2D.Double(9.0, 9.0, 4.5, 4.5, 1, 1));
    }

    private void drawEye(Graphics2D g, int w, int h, Color c, boolean closed) {
        double cx = w * 0.5, cy = h * 0.5;
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(w <= 13 ? 1.25f : 1.45f));
        double rx = w * 0.38, ry = h * 0.28;
        GeneralPath eye = new GeneralPath();
        eye.moveTo(cx - rx, cy);
        eye.quadTo(cx, cy - ry * 1.4, cx + rx, cy);
        eye.quadTo(cx, cy + ry * 1.4, cx - rx, cy);
        eye.closePath();
        g.draw(eye);
        VectorCanvas.drawCircle(g, cx, cy, Math.max(1.5, w * 0.13), c, null, 0);
    }

    private void drawTrash(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.draw(new Line2D.Double(3, 4.5, 13, 4.5));
        g.draw(new Line2D.Double(6.2, 2.6, 9.8, 2.6));
        g.draw(new RoundRectangle2D.Double(4.2, 4.5, 7.6, 9.0, 1.5, 1.5));
        g.draw(new Line2D.Double(6.8, 6.8, 6.8, 11.2));
        g.draw(new Line2D.Double(9.2, 6.8, 9.2, 11.2));
    }

    private void drawCopySheets(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.35f));
        g.draw(new RoundRectangle2D.Double(5.5, 2.5, 8, 9.5, 1.5, 1.5));
        g.draw(new RoundRectangle2D.Double(2.5, 5.5, 8, 8.5, 1.5, 1.5));
    }

    private void drawClipboard(Graphics2D g, Color c) {
        VectorCanvas.fillStrokeRounded(g, 3.2, 3.5, 9.6, 10.5, 1.6, null, c, 1.4f);
        VectorCanvas.fillRounded(g, 5.5, 2.0, 5.0, 2.6, 1, 1, 1, 1, c);
    }

    private void drawDoc(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        GeneralPath d = new GeneralPath();
        d.moveTo(3.5, 2.2);
        d.lineTo(9.8, 2.2);
        d.lineTo(12.8, 5.2);
        d.lineTo(12.8, 13.8);
        d.lineTo(3.5, 13.8);
        d.closePath();
        g.draw(d);
    }

    private void drawDocLines(Graphics2D g, Color c) {
        drawDoc(g, c);
        g.setColor(c);
        g.draw(new Line2D.Double(5.5, 7.5, 10.5, 7.5));
        g.draw(new Line2D.Double(5.5, 10.5, 9.5, 10.5));
    }

    private void drawFilePlus(Graphics2D g, Color c, Color accent) {
        drawDoc(g, c);
        VectorCanvas.drawPlus(g, 8.2, 9.4, 2.3, 1.5f, accent);
    }

    private void drawImportBox(Graphics2D g, Color c, Color accent) {
        VectorCanvas.fillStrokeRounded(g, 2.5, 3.5, 11, 10, 2, null, c, 1.4f);
        g.setColor(accent);
        g.draw(new Line2D.Double(8, 1.8, 8, 9.5));
        VectorCanvas.drawChevronDown(g, 8, 8.0, 2.5, 1.5f, accent);
    }

    private void drawExportBox(Graphics2D g, Color c, Color accent) {
        VectorCanvas.fillStrokeRounded(g, 2.5, 4.5, 11, 9, 2, null, c, 1.4f);
        g.setColor(accent);
        g.draw(new Line2D.Double(8, 1.8, 8, 9.2));
        VectorCanvas.drawChevronDown(g, 8, 3.2, -2.5, 1.5f, accent);
    }

    private void drawDownload(Graphics2D g, Color c, Color accent) {
        g.setColor(accent);
        g.draw(new Line2D.Double(8, 2.5, 8, 10.5));
        VectorCanvas.drawChevronDown(g, 8, 9.0, 2.8, 1.5f, accent);
        g.setColor(c);
        g.draw(new Line2D.Double(3, 13.5, 13, 13.5));
    }

    private void drawPackageBox(Graphics2D g, Color c, Color accent) {
        g.setColor(c);
        GeneralPath pth = new GeneralPath();
        pth.moveTo(8, 2.2);
        pth.lineTo(13.5, 5.2);
        pth.lineTo(13.5, 11.0);
        pth.lineTo(8, 14.0);
        pth.lineTo(2.5, 11.0);
        pth.lineTo(2.5, 5.2);
        pth.closePath();
        g.draw(pth);
        g.setColor(accent);
        g.draw(new Line2D.Double(2.5, 5.2, 8, 8.2));
        g.draw(new Line2D.Double(13.5, 5.2, 8, 8.2));
        g.draw(new Line2D.Double(8, 8.2, 8, 14.0));
    }

    private void drawClock(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 8, 8, 5.4, null, c, 1.45f);
        g.setColor(c);
        g.draw(new Line2D.Double(8, 4.8, 8, 8.2));
        g.draw(new Line2D.Double(8, 8.2, 10.5, 9.8));
    }

    private void drawStar(Graphics2D g, Color fill, Color border) {
        GeneralPath star = new GeneralPath();
        double cx = 8, cy = 8.2, outer = 5.8, inner = 2.6;
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            double r = (i % 2 == 0) ? outer : inner;
            double px = cx + Math.cos(ang) * r;
            double py = cy + Math.sin(ang) * r;
            if (i == 0) star.moveTo(px, py);
            else star.lineTo(px, py);
        }
        star.closePath();
        if (fill != null) {
            g.setColor(fill);
            g.fill(star);
        }
        g.setColor(border);
        g.setStroke(VectorCanvas.stroke(1.25f));
        g.draw(star);
    }

    private void drawPin(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.draw(new Line2D.Double(5, 3, 11, 3));
        g.draw(new Line2D.Double(6, 3, 5, 8));
        g.draw(new Line2D.Double(10, 3, 11, 8));
        g.draw(new Line2D.Double(4, 8, 12, 8));
        g.draw(new Line2D.Double(8, 8, 8, 14));
    }

    private void drawGear(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 8, 8, 2.2, null, c, 1.4f);
        VectorCanvas.drawCircle(g, 8, 8, 4.4, null, c, 1.4f);
        g.setColor(c);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            g.draw(new Line2D.Double(8 + Math.cos(a) * 4.4, 8 + Math.sin(a) * 4.4,
                    8 + Math.cos(a) * 6.0, 8 + Math.sin(a) * 6.0));
        }
    }

    private void drawQuestionCircle(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 8, 8, 5.5, null, c, 1.4f);
        VectorCanvas.drawArc(g, 8, 6.2, 1.9, -15, 200, 1.35f, c);
        VectorCanvas.drawCircle(g, 8, 11.2, 0.75, c, null, 0);
    }

    private void drawUsers(Graphics2D g, Color c) {
        VectorCanvas.drawCircle(g, 6.2, 5.5, 2.0, null, c, 1.35f);
        VectorCanvas.drawArc(g, 6.2, 13.5, 3.8, 15, 150, 1.35f, c);
        VectorCanvas.drawCircle(g, 11.2, 6.0, 1.6, null, c, 1.3f);
        VectorCanvas.drawArc(g, 11.2, 13.5, 3.0, 20, 110, 1.3f, c);
    }

    private void drawPencil(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        GeneralPath pth = new GeneralPath();
        pth.moveTo(3, 13);
        pth.lineTo(4.2, 9.6);
        pth.lineTo(11.4, 2.4);
        pth.lineTo(13.6, 4.6);
        pth.lineTo(6.4, 11.8);
        pth.closePath();
        g.draw(pth);
    }

    private void drawCursorEdit(Graphics2D g, Color c) {
        VectorCanvas.fillStrokeRounded(g, 2.2, 4.5, 11.6, 7.0, 1.6, null, c, 1.35f);
        g.setColor(p.accentCyan);
        g.draw(new Line2D.Double(6, 6.5, 6, 9.5));
    }

    private void drawExpandArrows(Graphics2D g, Color c, boolean expand) {
        if (expand) {
            VectorCanvas.drawChevronDown(g, 8, 6, -3.0, 1.45f, c);
            VectorCanvas.drawChevronDown(g, 8, 10.5, 3.0, 1.45f, c);
        } else {
            VectorCanvas.drawChevronDown(g, 8, 4.5, 3.0, 1.45f, c);
            VectorCanvas.drawChevronDown(g, 8, 11.5, -3.0, 1.45f, c);
        }
    }

    private void drawPlayTriangle(Graphics2D g, Color c, boolean backward) {
        GeneralPath pth = new GeneralPath();
        if (!backward) {
            pth.moveTo(4.5, 3);
            pth.lineTo(12.8, 8);
            pth.lineTo(4.5, 13);
        } else {
            pth.moveTo(11.5, 3);
            pth.lineTo(3.2, 8);
            pth.lineTo(11.5, 13);
        }
        pth.closePath();
        g.setColor(SkinPalette.withAlpha(c, 50));
        g.fill(pth);
        g.setColor(c);
        g.draw(pth);
    }

    private void drawPlayTriangleScaled(Graphics2D g, double cx, double cy, double r, Color c) {
        GeneralPath pth = new GeneralPath();
        pth.moveTo(cx - r * 0.6, cy - r);
        pth.lineTo(cx + r, cy);
        pth.lineTo(cx - r * 0.6, cy + r);
        pth.closePath();
        g.setColor(c);
        g.fill(pth);
    }

    private void drawTriangle(Graphics2D g, Color c, boolean left) {
        GeneralPath pth = new GeneralPath();
        if (left) {
            pth.moveTo(11, 3.8);
            pth.lineTo(4.5, 8);
            pth.lineTo(11, 12.2);
        } else {
            pth.moveTo(5, 3.8);
            pth.lineTo(11.5, 8);
            pth.lineTo(5, 12.2);
        }
        pth.closePath();
        g.setColor(c);
        g.fill(pth);
    }

    private void drawStepArrow(Graphics2D g, Color c, boolean first, boolean bar) {
        drawTriangle(g, c, first);
        if (bar) {
            g.setColor(c);
            g.setStroke(VectorCanvas.stroke(1.6f));
            double bx = first ? 3.2 : 12.8;
            g.draw(new Line2D.Double(bx, 3.8, bx, 12.2));
        }
    }

    private void drawLoopArrows(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        g.draw(new RoundRectangle2D.Double(3, 4.5, 10, 7, 3.5, 3.5));
        g.draw(new Line2D.Double(10.5, 2.8, 12.6, 4.6));
        g.draw(new Line2D.Double(3.4, 11.4, 5.5, 13.2));
    }

    private void drawChainLink(Graphics2D g, double cx, double cy, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        g.draw(new RoundRectangle2D.Double(cx - 4.2, cy - 1.8, 4.8, 3.6, 2.5, 2.5));
        g.draw(new RoundRectangle2D.Double(cx - 0.6, cy - 1.8, 4.8, 3.6, 2.5, 2.5));
    }

    private void drawPlusBadge(Graphics2D g, Color c) {
        VectorCanvas.drawPlus(g, 12.2, 12.2, 2.4, 1.7f, c);
    }

    private void drawMinusBadge(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.8f));
        g.draw(new Line2D.Double(9.8, 12.2, 14.6, 12.2));
    }

    private void drawBadgeDot(Graphics2D g, double cx, double cy, Color c) {
        VectorCanvas.drawCircle(g, cx, cy, 2.1, c, p.bgBase, 0.7f);
    }

    private void drawLockPinBadge(Graphics2D g, Color c) {
        VectorCanvas.fillRounded(g, 9.6, 9.6, 5.2, 5.2, 1.5, 1.5, 1.5, 1.5, c);
    }

    private void drawAxisSpace(Graphics2D g, Color fg, Color axisAccent, int mode) {
        g.setStroke(VectorCanvas.stroke(1.45f));
        if (mode == 0) {
            g.setColor(axisAccent);
            g.draw(new Line2D.Double(4, 12, 4, 3.5));
            g.setColor(p.accentAnimate);
            g.draw(new Line2D.Double(4, 12, 12.5, 12));
            VectorCanvas.drawCircle(g, 4, 12, 1.5, fg, null, 0);
        } else {
            g.setColor(fg);
            g.draw(new Line2D.Double(3.5, 3.5, 12.5, 3.5));
            g.setColor(axisAccent);
            g.draw(new Line2D.Double(8, 3.5, 8, 12.5));
            VectorCanvas.drawCircle(g, 8, 12.5, 1.8, axisAccent, null, 0);
        }
    }

    private void drawGlobe(Graphics2D g, Color c, Color merid) {
        VectorCanvas.drawCircle(g, 8, 8, 5.4, null, c, 1.4f);
        g.setColor(merid);
        g.draw(new Ellipse2D.Double(5.6, 2.6, 4.8, 10.8));
        g.draw(new Line2D.Double(2.6, 8, 13.4, 8));
    }

    private void drawGridMesh(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.25f));
        g.drawRect(3, 3, 10, 10);
        g.draw(new Line2D.Double(3, 8, 13, 8));
        g.draw(new Line2D.Double(8, 3, 8, 13));
    }

    private void drawSparkTrace(Graphics2D g, Color primary, Color secondary) {
        g.setColor(primary);
        g.setStroke(VectorCanvas.stroke(1.4f));
        g.draw(new Line2D.Double(8, 2, 8, 14));
        g.draw(new Line2D.Double(2, 8, 14, 8));
        g.setColor(secondary);
        g.draw(new Line2D.Double(4.2, 4.2, 11.8, 11.8));
        g.draw(new Line2D.Double(11.8, 4.2, 4.2, 11.8));
    }

    private void drawBrokenSquare(Graphics2D g, Color c, Color warn) {
        drawDashedBox(g, c);
        VectorCanvas.drawCircle(g, 11.5, 4.5, 2.1, warn, p.bgBase, 0.7f);
    }

    private void drawPlaceholderDashed(Graphics2D g, Color c) {
        drawDashedBox(g, c);
        VectorCanvas.drawCircle(g, 8, 8, 1.8, c, null, 0);
    }

    private void drawHashNum(Graphics2D g, Color c, boolean decimal) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.35f));
        g.draw(new Line2D.Double(5.5, 3, 4.5, 13));
        g.draw(new Line2D.Double(10.5, 3, 9.5, 13));
        g.draw(new Line2D.Double(2.5, 6, 13, 6));
        g.draw(new Line2D.Double(2.5, 10, 13, 10));
        if (decimal) VectorCanvas.drawCircle(g, 12.8, 12.5, 1.2, c, null, 0);
    }

    private void drawQuoteGlyph(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.45f));
        g.draw(new Line2D.Double(3.5, 5, 12.5, 5));
        g.draw(new Line2D.Double(8, 5, 8, 12.5));
    }

    private void drawBoxSelect(Graphics2D g, Color box, Color dot) {
        drawDashedBox(g, box);
        VectorCanvas.drawCircle(g, 8, 8, 2.0, dot, null, 0);
    }

    private void drawFlip(Graphics2D g, Color fg, Color accent, boolean horiz) {
        g.setColor(accent);
        g.setStroke(VectorCanvas.stroke(1.3f));
        if (horiz) {
            g.draw(new Line2D.Double(8, 2.5, 8, 13.5));
            g.setColor(fg);
            drawTri3(g, 2.5, 4.5, 6.2, 8, 2.5, 11.5);
            drawTri3(g, 13.5, 4.5, 9.8, 8, 13.5, 11.5);
        } else {
            g.draw(new Line2D.Double(2.5, 8, 13.5, 8));
            g.setColor(fg);
            drawTri3(g, 4.5, 2.5, 8, 6.2, 11.5, 2.5);
            drawTri3(g, 4.5, 13.5, 8, 9.8, 11.5, 13.5);
        }
    }

    private static void drawTri3(Graphics2D g, double x1, double y1, double x2, double y2, double x3, double y3) {
        GeneralPath p = new GeneralPath();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.closePath();
        g.draw(p);
    }

    private void drawPercent(Graphics2D g, Color c) {
        g.setColor(c);
        g.setStroke(VectorCanvas.stroke(1.4f));
        VectorCanvas.drawCircle(g, 4.5, 4.5, 1.7, null, c, 1.3f);
        VectorCanvas.drawCircle(g, 11.5, 11.5, 1.7, null, c, 1.3f);
        g.draw(new Line2D.Double(3.5, 12.5, 12.5, 3.5));
    }

    private void drawTagLabel(Graphics2D g, Color c) {
        g.setColor(c);
        GeneralPath tag = new GeneralPath();
        tag.moveTo(2.5, 8);
        tag.lineTo(7.5, 3);
        tag.lineTo(13.5, 3);
        tag.lineTo(13.5, 9);
        tag.lineTo(8.5, 14);
        tag.closePath();
        g.draw(tag);
        VectorCanvas.drawCircle(g, 10.6, 5.8, 1.0, c, null, 0);
    }

    private void drawCursorArrow(Graphics2D g, Color c) {
        GeneralPath cur = new GeneralPath();
        cur.moveTo(4, 2.5);
        cur.lineTo(12.5, 8.8);
        cur.lineTo(8.2, 9.5);
        cur.lineTo(6.5, 13.5);
        cur.closePath();
        g.setColor(SkinPalette.withAlpha(c, 55));
        g.fill(cur);
        g.setColor(c);
        g.draw(cur);
    }

    private void drawMonitor(Graphics2D g, Color c, String letter) {
        VectorCanvas.fillStrokeRounded(g, 2, 3, 12, 8.5, 1.5, null, c, 1.35f);
        g.setColor(c);
        g.draw(new Line2D.Double(6, 13.5, 10, 13.5));
    }

    private void drawGripDots(Graphics2D g, Color c) {
        for (int row = 0; row < 3; row++) {
            double y = 4.5 + row * 3.5;
            VectorCanvas.drawCircle(g, 5.8, y, 1.0, c, null, 0);
            VectorCanvas.drawCircle(g, 10.2, y, 1.0, c, null, 0);
        }
    }
}
