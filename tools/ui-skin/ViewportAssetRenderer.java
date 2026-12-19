import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.GlyphVector;
import java.awt.geom.Arc2D;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates 100% pure procedural Java2D vector assets for RigFlow's viewport sprite pages
 * (skin2.png, skin3.png) and UI bone icons (bone-* on skin.png).
 */
public final class ViewportAssetRenderer {
    public record TailRegionSpec(String page, String name, int w, int h, String split) {}

    private static final Color VP_FILL = new Color(255, 255, 255, 236);
    private static final Color VP_FILL_SOLID = new Color(255, 255, 255, 255);
    private static final Color VP_OUTLINE = new Color(18, 24, 34, 224);
    private static final Color VP_SUBTLE_FILL = new Color(255, 255, 255, 68);
    private static final Color VP_HALO = new Color(255, 255, 255, 115);
    private static final Color UI_ICON_INK = new Color(214, 223, 236, 255);
    private static final Color UI_ICON_SOFT = new Color(214, 223, 236, 150);

    private ViewportAssetRenderer() {
    }

    public static List<TailRegionSpec> parseTailSpecs(Path atlasPath) throws IOException {
        List<String> lines = Files.readAllLines(atlasPath, StandardCharsets.UTF_8);
        List<TailRegionSpec> specs = new ArrayList<>(140);
        String page = null;
        String currentName = null;
        int w = 0;
        int h = 0;
        String split = null;

        for (String raw : lines) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.endsWith(".png")) {
                if (currentName != null) {
                    specs.add(new TailRegionSpec(page, currentName, w, h, split));
                    currentName = null;
                    split = null;
                }
                page = trimmed;
                continue;
            }
            if (trimmed.startsWith("size:") || trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                continue;
            }
            if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                if (currentName != null) {
                    specs.add(new TailRegionSpec(page, currentName, w, h, split));
                    split = null;
                }
                currentName = trimmed;
            } else if (raw.startsWith(" ") && currentName != null) {
                int colon = trimmed.indexOf(':');
                if (colon > 0) {
                    String key = trimmed.substring(0, colon).trim();
                    String val = trimmed.substring(colon + 1).trim();
                    if ("bounds".equals(key)) {
                        String[] parts = val.split(",");
                        w = Integer.parseInt(parts[2].trim());
                        h = Integer.parseInt(parts[3].trim());
                    } else if ("split".equals(key)) {
                        split = val;
                    }
                }
            }
        }
        if (currentName != null) {
            specs.add(new TailRegionSpec(page, currentName, w, h, split));
        }
        return specs;
    }

    /** Renders a straight-alpha UI bone icon (bone-*) for skin.png. */
    public static ChromeRenderer.GeneratedRegion renderUiBoneIcon(String name, int w, int h, String offsets) {
        String shape = name.startsWith("bone-") ? name.substring(5) : name;
        BufferedImage img = VectorCanvas.render(Math.max(1, w), Math.max(1, h), g ->
                drawBoneShape(g, shape, Math.max(1, w), Math.max(1, h), false));
        return new ChromeRenderer.GeneratedRegion(name, img, null, null, offsets);
    }

    /** Renders a premultiplied-alpha viewport region for skin2.png or skin3.png. */
    public static ChromeRenderer.GeneratedRegion renderViewportRegion(TailRegionSpec spec) {
        String name = spec.name();
        int w = spec.w();
        int h = spec.h();
        BufferedImage straight = VectorCanvas.render(w, h, g -> paintViewportSprite(g, name, w, h));
        return new ChromeRenderer.GeneratedRegion(name, VectorCanvas.toPremultiplied(straight), spec.split(), null, null);
    }

    private static void paintViewportSprite(Graphics2D g, String name, int w, int h) {
        if ("line/line-dashed".equals(name)) {
            paintDashedLine(g, w, h);
            return;
        }
        if (name.startsWith("editor/bone-outline-")) {
            paintPrismBone(g, w, h, true);
            return;
        }
        if ("editor/bone-150".equals(name) || "editor/bone-300".equals(name) || "editor/bone-600".equals(name)) {
            paintPrismBone(g, w, h, false);
            return;
        }
        if (name.startsWith("editor/rim-")) {
            paintRim(g, w, h);
            return;
        }
        if (name.startsWith("editor/null-short-")) {
            paintNullBar(g, w, h, true);
            return;
        }
        if (name.startsWith("editor/null-")) {
            paintNullBar(g, w, h, false);
            return;
        }
        if (name.startsWith("editor/bone-") && (name.endsWith("-large") || name.endsWith("-small"))) {
            String shape = name.substring("editor/bone-".length());
            shape = shape.endsWith("-large")
                    ? shape.substring(0, shape.length() - "-large".length())
                    : shape.substring(0, shape.length() - "-small".length());
            drawBoneShape(g, shape, w, h, true);
            return;
        }
        switch (name) {
            case "editor/line" -> paintLineStrip(g, w, h);
            case "editor/line-arrow" -> paintLineArrow(g, w, h);
            case "editor/pathConstraint" -> paintPathConstraint(g, w, h);
            case "editor/pie-small", "editor/pie-large" -> paintPie(g, w, h, false, false);
            case "editor/pie-small-selected", "editor/pie-large-selected" -> paintPie(g, w, h, true, false);
            case "editor/pie-linked-small", "editor/pie-linked-large" -> paintPie(g, w, h, false, true);
            case "editor/point-small", "editor/point-large" -> paintPointMarker(g, w, h);
            case "editor/tool-length" -> paintToolLength(g, w, h);
            case "editor/tool-origin" -> paintToolOrigin(g, w, h, false);
            case "editor/tool-originOver" -> paintToolOrigin(g, w, h, true);
            case "editor/tool-pose" -> paintToolPose(g, w, h);
            case "editor/tool-rotate" -> paintToolRotate(g, w, h);
            case "editor/tool-scale" -> paintToolScale(g, w, h);
            case "editor/tool-shear-circle" -> paintToolShearCircle(g, w, h);
            case "editor/tool-shear-line" -> paintToolShearLine(g, w, h, false);
            case "editor/tool-shear-line-shadow" -> paintToolShearLine(g, w, h, true);
            case "editor/tool-translate" -> paintToolTranslate(g, w, h);
            case "editor/vertex-round" -> paintVertexRound(g, w, h, false);
            case "editor/vertex-round-selected" -> paintVertexRound(g, w, h, true);
            case "editor/vertex-square" -> paintVertexSquare(g, w, h, false);
            case "editor/vertex-square-selected" -> paintVertexSquare(g, w, h, true);
            case "editor/vertex-linked" -> paintVertexLinked(g, w, h, false);
            case "editor/vertex-linked-selected" -> paintVertexLinked(g, w, h, true);
            case "editor/vertex-triangle" -> paintVertexTriangle(g, w, h, false);
            case "editor/vertex-triangle-selected" -> paintVertexTriangle(g, w, h, true);
            default -> throw new IllegalArgumentException("Unhandled viewport sprite: " + name);
        }
    }

    private static void paintPrismBone(Graphics2D g, int w, int h, boolean hollow) {
        double pad = Math.min(2.5, Math.min(w, h) * 0.09);
        double x0 = pad;
        double x1 = w - pad;
        double len = x1 - x0;
        double xs = Math.max(x0 + len * 0.12, Math.min(x1 - len * 0.25, x0 + Math.min(len * 0.18, h * 0.65)));
        double cy = h * 0.5;
        double hw = Math.max(2.0, h * 0.5 - pad);
        double y0 = hw * 0.42;
        double yt = Math.min(hw * 0.25, Math.max(1.2, hw * 0.09));

        GeneralPath body = new GeneralPath();
        body.moveTo(x0, cy - y0);
        body.lineTo(xs, cy - hw);
        body.lineTo(x1, cy - yt);
        body.lineTo(x1, cy + yt);
        body.lineTo(xs, cy + hw);
        body.lineTo(x0, cy + y0);
        body.closePath();

        float outlineW = (float) Math.max(1.4, Math.min(3.2, h * 0.065));
        if (hollow) {
            g.setColor(new Color(255, 255, 255, 42));
            g.fill(body);
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke(outlineW * 2.2f));
            g.draw(body);
            g.setColor(VP_FILL_SOLID);
            g.setStroke(VectorCanvas.stroke(outlineW * 1.4f));
            g.draw(body);
        } else {
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke(outlineW * 1.8f));
            g.draw(body);
            g.setColor(VP_FILL);
            g.fill(body);
            g.setColor(VP_FILL_SOLID);
            g.setStroke(VectorCanvas.stroke((float) Math.max(1.0, hw * 0.08)));
            g.draw(new Line2D.Double(xs, cy, x0 + len * 0.80, cy));
        }
    }

    private static void paintRim(Graphics2D g, int w, int h) {
        double s = Math.min(w, h);
        double cx = w * 0.5;
        double cy = h * 0.5;
        double rRing = s * 0.34;
        float ringW = (float) Math.max(1.6, s * 0.20);
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(ringW + 2.0f));
        g.draw(new Ellipse2D.Double(cx - rRing, cy - rRing, rRing * 2, rRing * 2));
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke(ringW));
        g.draw(new Ellipse2D.Double(cx - rRing, cy - rRing, rRing * 2, rRing * 2));
        double dotR = Math.max(0.9, s * 0.085);
        g.fill(new Ellipse2D.Double(cx - dotR, cy - dotR, dotR * 2, dotR * 2));
    }

    private static void paintNullBar(Graphics2D g, int w, int h, boolean shortBar) {
        double hy = h * (shortBar ? 0.38 : 0.46);
        double cy = h * 0.5;
        if (w <= 2) {
            g.setColor(VP_FILL_SOLID);
            g.setStroke(VectorCanvas.strokeSquare(Math.max(1.0f, w)));
            g.draw(new Line2D.Double(w * 0.5, cy - hy, w * 0.5, cy + hy));
            return;
        }
        double rx = Math.max(1.0, w * 0.24);
        RoundRectangle2D pill = new RoundRectangle2D.Double(w * 0.5 - rx, cy - hy, rx * 2, hy * 2, rx * 2, rx * 2);
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke((float) Math.max(1.2, w * 0.16)));
        g.draw(pill);
        g.setColor(VP_FILL_SOLID);
        g.fill(pill);
    }

    private static void paintLineStrip(Graphics2D g, int w, int h) {
        for (int y = 0; y < h; y++) {
            double dist = Math.abs(y - (h - 1) * 0.5) / ((h - 1) * 0.5);
            double alpha = dist <= 0.16 ? 1.0 : Math.pow(Math.max(0.0, 1.0 - (dist - 0.16) / 0.84), 1.6);
            int a = (int) Math.round(255.0 * alpha);
            if (a > 0) {
                g.setColor(new Color(255, 255, 255, a));
                g.fill(new Rectangle2D.Double(0, y, w, 1.0));
            }
        }
    }

    private static void paintDashedLine(Graphics2D g, int w, int h) {
        int period = 9;
        int dash = 5;
        for (int x = 0; x < w; x++) {
            int xm = x % period;
            double xMask = xm < dash ? 1.0 : 0.0;
            if (xm == dash) xMask = 0.25;
            if (xm == period - 1) xMask = 0.25;
            if (xMask <= 0.0) continue;
            for (int y = 0; y < h; y++) {
                double dist = Math.abs(y - (h - 1) * 0.5) / ((h - 1) * 0.5);
                double yMask = dist <= 0.16 ? 1.0 : Math.pow(Math.max(0.0, 1.0 - (dist - 0.16) / 0.84), 1.6);
                int a = (int) Math.round(255.0 * xMask * yMask);
                if (a > 0) {
                    g.setColor(new Color(255, 255, 255, a));
                    g.fill(new Rectangle2D.Double(x, y, 1.0, 1.0));
                }
            }
        }
    }

    private static void paintLineArrow(Graphics2D g, int w, int h) {
        GeneralPath p = new GeneralPath();
        p.moveTo(w * 0.12, h * 0.15);
        p.lineTo(w * 0.90, h * 0.50);
        p.lineTo(w * 0.12, h * 0.85);
        p.lineTo(w * 0.30, h * 0.50);
        p.closePath();
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(2.0f));
        g.draw(p);
        g.setColor(VP_FILL_SOLID);
        g.fill(p);
    }

    private static void paintPathConstraint(Graphics2D g, int w, int h) {
        CubicCurve2D curve = new CubicCurve2D.Double(w * 0.14, h * 0.72, w * 0.28, h * 0.18, w * 0.72, h * 0.18, w * 0.86, h * 0.72);
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(4.2f));
        g.draw(curve);
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke(2.2f));
        g.draw(curve);
        VectorCanvas.drawDiamond(g, w * 0.50, h * 0.30, w * 0.10, VP_FILL_SOLID, VP_OUTLINE, 1.5f);
        VectorCanvas.drawCircle(g, w * 0.16, h * 0.72, w * 0.08, VP_FILL_SOLID, VP_OUTLINE, 1.3f);
        VectorCanvas.drawCircle(g, w * 0.84, h * 0.72, w * 0.08, VP_FILL_SOLID, VP_OUTLINE, 1.3f);
    }

    private static void paintPie(Graphics2D g, int w, int h, boolean selected, boolean linked) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        double s = Math.min(w, h);
        if (selected) {
            VectorCanvas.drawCircle(g, cx, cy, s * 0.44, VP_HALO, VP_FILL_SOLID, (float) (s * 0.07));
        }
        double r = selected ? s * 0.33 : s * 0.42;
        VectorCanvas.drawCircle(g, cx, cy, r, VP_FILL, VP_OUTLINE, (float) Math.max(1.2, s * 0.08));
        if (linked) {
            VectorCanvas.drawCircle(g, cx, cy, r * 0.56, null, VP_OUTLINE, (float) Math.max(1.0, s * 0.07));
        }
    }

    private static void paintPointMarker(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        double s = Math.min(w, h);
        double r = s * 0.25;
        float sw = (float) Math.max(1.5, s * 0.065);
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(sw + 1.8f));
        g.draw(new Line2D.Double(cx - s * 0.40, cy, cx + s * 0.40, cy));
        g.draw(new Line2D.Double(cx, cy - s * 0.40, cx, cy + s * 0.40));
        VectorCanvas.drawCircle(g, cx, cy, r, VP_FILL_SOLID, VP_OUTLINE, sw);
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke(sw * 0.85f));
        g.draw(new Line2D.Double(cx - s * 0.38, cy, cx - r * 0.7, cy));
        g.draw(new Line2D.Double(cx + r * 0.7, cy, cx + s * 0.38, cy));
        g.draw(new Line2D.Double(cx, cy - s * 0.38, cx, cy - r * 0.7));
        g.draw(new Line2D.Double(cx, cy + r * 0.7, cx, cy + s * 0.38));
    }

    private static void paintToolLength(Graphics2D g, int w, int h) {
        GeneralPath p = new GeneralPath();
        p.moveTo(w * 0.5, h * 0.06);
        p.lineTo(w * 0.86, h * 0.32);
        p.lineTo(w * 0.68, h * 0.94);
        p.lineTo(w * 0.32, h * 0.94);
        p.lineTo(w * 0.14, h * 0.32);
        p.closePath();
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(2.0f));
        g.draw(p);
        g.setColor(VP_FILL_SOLID);
        g.fill(p);
    }

    private static void paintToolOrigin(Graphics2D g, int w, int h, boolean over) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        if (over) {
            VectorCanvas.drawCircle(g, cx, cy, w * 0.43, VP_HALO, VP_FILL_SOLID, 1.5f);
            return;
        }
        VectorCanvas.drawCircle(g, cx, cy, w * 0.34, null, VP_OUTLINE, 3.2f);
        VectorCanvas.drawCircle(g, cx, cy, w * 0.34, null, VP_FILL_SOLID, 1.8f);
        VectorCanvas.drawCircle(g, cx, cy, w * 0.12, VP_FILL_SOLID, VP_OUTLINE, 1.0f);
    }

    private static void paintToolPose(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        VectorCanvas.drawDiamond(g, cx, cy, w * 0.40, VP_FILL, VP_OUTLINE, 2.0f);
        VectorCanvas.drawCircle(g, cx, cy, w * 0.15, VP_FILL_SOLID, VP_OUTLINE, 1.1f);
    }

    private static void paintToolRotate(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        double r = w * 0.38;
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(5.2f));
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 115, 310, Arc2D.OPEN));
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke(3.0f));
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 115, 310, Arc2D.OPEN));

        GeneralPath tip = new GeneralPath();
        tip.moveTo(cx + 2, cy - r - 6);
        tip.lineTo(cx + 12, cy - r + 2);
        tip.lineTo(cx + 1, cy - r + 7);
        tip.closePath();
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(1.8f));
        g.draw(tip);
        g.setColor(VP_FILL_SOLID);
        g.fill(tip);
    }

    private static void paintToolScale(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        double stemW = 4.2;
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke((float) (stemW + 2.2)));
        g.draw(new Line2D.Double(cx, 8.0, cx, 27.0));
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke((float) stemW));
        g.draw(new Line2D.Double(cx, 8.0, cx, 27.0));

        double capS = 11.0;
        RoundRectangle2D cap = new RoundRectangle2D.Double(cx - capS * 0.5, 2.0, capS, capS, 2.5, 2.5);
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(2.0f));
        g.draw(cap);
        g.setColor(VP_FILL_SOLID);
        g.fill(cap);
    }

    private static void paintToolShearCircle(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        VectorCanvas.drawCircle(g, cx, cy, w * 0.45, new Color(255, 255, 255, 36), new Color(255, 255, 255, 160), 2.0f);
    }

    private static void paintToolShearLine(Graphics2D g, int w, int h, boolean shadow) {
        double cx = w * 0.5;
        double rx = shadow ? w * 0.25 : w * 0.16;
        double top = shadow ? 6.0 : 4.0;
        RoundRectangle2D bar = new RoundRectangle2D.Double(cx - rx, top, rx * 2, h - top * 2, rx * 2, rx * 2);
        if (shadow) {
            g.setColor(new Color(0, 0, 0, 110));
            g.fill(bar);
        } else {
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke(2.0f));
            g.draw(bar);
            g.setColor(VP_FILL_SOLID);
            g.fill(bar);
        }
    }

    private static void paintToolTranslate(Graphics2D g, int w, int h) {
        double cx = w * 0.5;
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(6.0f));
        g.draw(new Line2D.Double(cx, 13.0, cx, 33.5));
        g.setColor(VP_FILL_SOLID);
        g.setStroke(VectorCanvas.stroke(3.6f));
        g.draw(new Line2D.Double(cx, 13.0, cx, 33.5));

        GeneralPath head = new GeneralPath();
        head.moveTo(cx, 2.0);
        head.lineTo(w - 2.0, 16.0);
        head.lineTo(2.0, 16.0);
        head.closePath();
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(2.0f));
        g.draw(head);
        g.setColor(VP_FILL_SOLID);
        g.fill(head);
    }

    private static void paintVertexRound(Graphics2D g, int w, int h, boolean selected) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        double r = (Math.min(w, h) - (selected ? 2.6 : 1.8)) * 0.5;
        if (selected) {
            VectorCanvas.drawCircle(g, cx, cy, r, VP_FILL_SOLID, VP_OUTLINE, 1.4f);
        } else {
            VectorCanvas.drawCircle(g, cx, cy, r, VP_FILL, VP_OUTLINE, 1.1f);
        }
    }

    private static void paintVertexSquare(Graphics2D g, int w, int h, boolean selected) {
        double pad = selected ? 1.5 : 1.1;
        VectorCanvas.fillStrokeRounded(g, pad, pad, w - pad * 2, h - pad * 2, 1.2,
                selected ? VP_FILL_SOLID : VP_FILL, VP_OUTLINE, selected ? 1.4f : 1.0f);
    }

    private static void paintVertexLinked(Graphics2D g, int w, int h, boolean selected) {
        double cx = w * 0.5;
        double cy = h * 0.5;
        double r = Math.min(w, h) * 0.36;
        VectorCanvas.drawDiamond(g, cx, cy, r, selected ? VP_FILL_SOLID : VP_FILL, VP_OUTLINE, selected ? 1.6f : 1.2f);
        VectorCanvas.drawCircle(g, cx, cy, r * 0.36, VP_OUTLINE, null, 0f);
    }

    private static void paintVertexTriangle(Graphics2D g, int w, int h, boolean selected) {
        GeneralPath tri = new GeneralPath();
        tri.moveTo(w * 0.50, h * 0.08);
        tri.lineTo(w * 0.92, h * 0.25);
        tri.lineTo(w * 0.50, h * 0.42);
        tri.closePath();
        g.setColor(VP_OUTLINE);
        g.setStroke(VectorCanvas.stroke(selected ? 2.2f : 1.6f));
        g.draw(tri);
        g.setColor(selected ? VP_FILL_SOLID : VP_FILL);
        g.fill(tri);
    }

    private static void drawBoneShape(Graphics2D g, String shape, double w, double h, boolean viewportStyle) {
        double s = Math.min(w, h);
        double cx = w * 0.5;
        double cy = h * 0.5;
        double pad = viewportStyle ? s * 0.14 : Math.max(1.2, s * 0.10);
        double rw = Math.max(2.0, w - pad * 2);
        double rh = Math.max(2.0, h - pad * 2);
        double r = Math.min(rw, rh) * 0.5;
        Color ink = viewportStyle ? VP_FILL : UI_ICON_INK;
        Color solid = viewportStyle ? VP_FILL_SOLID : UI_ICON_INK;
        float strokeW = (float) Math.max(1.3, s * (viewportStyle ? 0.105 : 0.10));

        if (viewportStyle && shape.startsWith("roman")) {
            String numeral = shape.substring("roman".length());
            drawVectorText(g, numeral, cx, cy, h * 0.72, w * 0.88, true);
            return;
        }
        if (!viewportStyle && shape.startsWith("roman")) {
            String numeral = shape.substring("roman".length());
            drawVectorText(g, numeral, cx, cy, h * 0.78, w * 0.92, false);
            return;
        }

        switch (shape) {
            case "T" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.85, cy - r * 0.65);
                p.lineTo(cx + r * 0.85, cy - r * 0.65);
                p.moveTo(cx, cy - r * 0.65);
                p.lineTo(cx, cy + r * 0.75);
                strokeWithBackdrop(g, p, strokeW * 1.3f, viewportStyle, ink);
            }
            case "straightLine" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - rw * 0.45, cy);
                p.lineTo(cx + rw * 0.45, cy);
                strokeWithBackdrop(g, p, strokeW * 1.35f, viewportStyle, ink);
            }
            case "chevron" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.55, cy - r * 0.65);
                p.lineTo(cx + r * 0.05, cy);
                p.lineTo(cx - r * 0.55, cy + r * 0.65);
                p.moveTo(cx + r * 0.05, cy - r * 0.65);
                p.lineTo(cx + r * 0.65, cy);
                p.lineTo(cx + r * 0.05, cy + r * 0.65);
                strokeWithBackdrop(g, p, strokeW * 1.1f, viewportStyle, solid);
            }
            case "circle" -> {
                Ellipse2D c = new Ellipse2D.Double(cx - r * 0.85, cy - r * 0.85, r * 1.7, r * 1.7);
                if (viewportStyle) {
                    g.setColor(VP_SUBTLE_FILL);
                    g.fill(c);
                }
                strokeWithBackdrop(g, c, strokeW * 1.05f, viewportStyle, solid);
                Line2D tick = new Line2D.Double(cx + r * 0.35, cy, cx + r * 0.85, cy);
                strokeWithBackdrop(g, tick, strokeW * 0.9f, viewportStyle, solid);
            }
            case "square" -> {
                RoundRectangle2D sq = new RoundRectangle2D.Double(cx - r * 0.82, cy - r * 0.82, r * 1.64, r * 1.64, r * 0.22, r * 0.22);
                if (viewportStyle) {
                    g.setColor(VP_SUBTLE_FILL);
                    g.fill(sq);
                }
                strokeWithBackdrop(g, sq, strokeW * 1.05f, viewportStyle, solid);
            }
            case "triangle" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx + r * 0.85, cy);
                p.lineTo(cx - r * 0.65, cy - r * 0.78);
                p.lineTo(cx - r * 0.65, cy + r * 0.78);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW);
            }
            case "diamond" -> {
                GeneralPath p = diamondPath(cx, cy, r * 0.88, r * 0.88);
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW);
            }
            case "diamondB" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.50, cy - r * 0.65);
                p.lineTo(cx + r * 0.50, cy - r * 0.65);
                p.lineTo(cx + r * 0.88, cy - r * 0.15);
                p.lineTo(cx, cy + r * 0.82);
                p.lineTo(cx - r * 0.88, cy - r * 0.15);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW);
            }
            case "arrowLeft" -> fillAndStrokeWithBackdrop(g, arrowPath(cx, cy, r * 0.85, Math.PI), viewportStyle, ink, strokeW * 0.8f);
            case "arrowRight" -> fillAndStrokeWithBackdrop(g, arrowPath(cx, cy, r * 0.85, 0.0), viewportStyle, ink, strokeW * 0.8f);
            case "arrowUp" -> fillAndStrokeWithBackdrop(g, arrowPath(cx, cy, r * 0.85, -Math.PI * 0.5), viewportStyle, ink, strokeW * 0.8f);
            case "arrowDown" -> fillAndStrokeWithBackdrop(g, arrowPath(cx, cy, r * 0.85, Math.PI * 0.5), viewportStyle, ink, strokeW * 0.8f);
            case "arrowLeftRight" -> fillAndStrokeWithBackdrop(g, doubleArrowPath(cx, cy, r * 0.90, true), viewportStyle, ink, strokeW * 0.8f);
            case "arrowUpDown" -> fillAndStrokeWithBackdrop(g, doubleArrowPath(cx, cy, r * 0.90, false), viewportStyle, ink, strokeW * 0.8f);
            case "arrows", "arrowsB" -> {
                GeneralPath p = fourWayArrowPath(cx, cy, r * 0.90, "arrowsB".equals(shape));
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.75f);
            }
            case "asterisk" -> {
                GeneralPath p = new GeneralPath();
                for (int i = 0; i < 3; i++) {
                    double a = i * Math.PI / 3.0;
                    p.moveTo(cx + Math.cos(a) * r * 0.82, cy + Math.sin(a) * r * 0.82);
                    p.lineTo(cx - Math.cos(a) * r * 0.82, cy - Math.sin(a) * r * 0.82);
                }
                strokeWithBackdrop(g, p, strokeW * 1.25f, viewportStyle, solid);
            }
            case "gear" -> fillAndStrokeWithBackdrop(g, gearPath(cx, cy, r * 0.88, r * 0.62, r * 0.30, 8), viewportStyle, ink, strokeW * 0.8f);
            case "star" -> fillAndStrokeWithBackdrop(g, starPath(cx, cy, r * 0.90, r * 0.38, 5), viewportStyle, ink, strokeW * 0.8f);
            case "particles" -> {
                fillAndStrokeWithBackdrop(g, starPath(cx - rw * 0.16, cy - rh * 0.16, r * 0.44, r * 0.15, 4), viewportStyle, solid, strokeW * 0.6f);
                fillAndStrokeWithBackdrop(g, starPath(cx + rw * 0.20, cy + rh * 0.16, r * 0.38, r * 0.13, 4), viewportStyle, ink, strokeW * 0.55f);
                fillAndStrokeWithBackdrop(g, starPath(cx + rw * 0.14, cy - rh * 0.24, r * 0.26, r * 0.09, 4), viewportStyle, ink, strokeW * 0.5f);
            }
            case "ik" -> {
                Ellipse2D c = new Ellipse2D.Double(cx - r * 0.62, cy - r * 0.62, r * 1.24, r * 1.24);
                if (viewportStyle) {
                    g.setColor(VP_SUBTLE_FILL);
                    g.fill(c);
                }
                GeneralPath p = new GeneralPath(c);
                p.moveTo(cx - r * 0.90, cy);
                p.lineTo(cx - r * 0.35, cy);
                p.moveTo(cx + r * 0.35, cy);
                p.lineTo(cx + r * 0.90, cy);
                p.moveTo(cx, cy - r * 0.90);
                p.lineTo(cx, cy - r * 0.35);
                p.moveTo(cx, cy + r * 0.35);
                p.lineTo(cx, cy + r * 0.90);
                strokeWithBackdrop(g, p, strokeW, viewportStyle, solid);
            }
            case "rotate" -> {
                Arc2D arc = new Arc2D.Double(cx - r * 0.72, cy - r * 0.72, r * 1.44, r * 1.44, 45, 270, Arc2D.OPEN);
                strokeWithBackdrop(g, arc, strokeW * 1.2f, viewportStyle, solid);
                GeneralPath head = new GeneralPath();
                head.moveTo(cx + r * 0.55, cy - r * 0.85);
                head.lineTo(cx + r * 0.92, cy - r * 0.35);
                head.lineTo(cx + r * 0.32, cy - r * 0.30);
                head.closePath();
                fillAndStrokeWithBackdrop(g, head, viewportStyle, solid, strokeW * 0.6f);
            }
            case "shield" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.72, cy - r * 0.65);
                p.lineTo(cx, cy - r * 0.88);
                p.lineTo(cx + r * 0.72, cy - r * 0.65);
                p.quadTo(cx + r * 0.74, cy + r * 0.25, cx, cy + r * 0.88);
                p.quadTo(cx - r * 0.74, cy + r * 0.25, cx - r * 0.72, cy - r * 0.65);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.85f);
            }
            case "sword" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - rw * 0.44, cy - rh * 0.14);
                p.lineTo(cx - rw * 0.22, cy - rh * 0.14);
                p.lineTo(cx - rw * 0.22, cy - rh * 0.36);
                p.lineTo(cx - rw * 0.12, cy - rh * 0.36);
                p.lineTo(cx - rw * 0.12, cy - rh * 0.18);
                p.lineTo(cx + rw * 0.32, cy - rh * 0.18);
                p.lineTo(cx + rw * 0.46, cy);
                p.lineTo(cx + rw * 0.32, cy + rh * 0.18);
                p.lineTo(cx - rw * 0.12, cy + rh * 0.18);
                p.lineTo(cx - rw * 0.12, cy + rh * 0.36);
                p.lineTo(cx - rw * 0.22, cy + rh * 0.36);
                p.lineTo(cx - rw * 0.22, cy + rh * 0.14);
                p.lineTo(cx - rw * 0.44, cy + rh * 0.14);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "gun" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.80, cy - r * 0.42);
                p.lineTo(cx + r * 0.85, cy - r * 0.42);
                p.lineTo(cx + r * 0.85, cy - r * 0.05);
                p.lineTo(cx - r * 0.20, cy - r * 0.05);
                p.lineTo(cx - r * 0.42, cy + r * 0.65);
                p.lineTo(cx - r * 0.80, cy + r * 0.55);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "muzzleFlash" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - r * 0.80, cy);
                p.lineTo(cx - r * 0.20, cy - r * 0.55);
                p.lineTo(cx + r * 0.05, cy - r * 0.22);
                p.lineTo(cx + r * 0.85, cy - r * 0.38);
                p.lineTo(cx + r * 0.40, cy);
                p.lineTo(cx + r * 0.85, cy + r * 0.38);
                p.lineTo(cx + r * 0.05, cy + r * 0.22);
                p.lineTo(cx - r * 0.20, cy + r * 0.55);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.75f);
            }
            case "eye" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - rw * 0.45, cy);
                p.quadTo(cx, cy - rh * 0.62, cx + rw * 0.45, cy);
                p.quadTo(cx, cy + rh * 0.62, cx - rw * 0.45, cy);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.85f);
                Ellipse2D pupil = new Ellipse2D.Double(cx - r * 0.30, cy - r * 0.30, r * 0.60, r * 0.60);
                g.setColor(viewportStyle ? VP_OUTLINE : new Color(25, 32, 42));
                g.fill(pupil);
            }
            case "mouth" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - rw * 0.45, cy);
                p.quadTo(cx - rw * 0.15, cy - rh * 0.42, cx, cy - rh * 0.22);
                p.quadTo(cx + rw * 0.15, cy - rh * 0.42, cx + rw * 0.45, cy);
                p.quadTo(cx, cy + rh * 0.45, cx - rw * 0.45, cy);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "speechBubble" -> {
                GeneralPath p = new GeneralPath();
                RoundRectangle2D rr = new RoundRectangle2D.Double(cx - r * 0.82, cy - r * 0.72, r * 1.64, r * 1.15, r * 0.45, r * 0.45);
                p.append(rr, false);
                GeneralPath tail = new GeneralPath();
                tail.moveTo(cx - r * 0.22, cy + r * 0.35);
                tail.lineTo(cx - r * 0.55, cy + r * 0.82);
                tail.lineTo(cx + r * 0.12, cy + r * 0.40);
                tail.closePath();
                fillAndStrokeWithBackdrop(g, tail, viewportStyle, ink, strokeW * 0.7f);
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "warning" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx, cy - r * 0.82);
                p.lineTo(cx + r * 0.85, cy + r * 0.75);
                p.lineTo(cx - r * 0.85, cy + r * 0.75);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.85f);
                g.setColor(viewportStyle ? VP_OUTLINE : new Color(25, 32, 42));
                g.setStroke(VectorCanvas.stroke(strokeW));
                g.draw(new Line2D.Double(cx, cy - r * 0.28, cx, cy + r * 0.22));
                g.fill(new Ellipse2D.Double(cx - strokeW * 0.55, cy + r * 0.40, strokeW * 1.1, strokeW * 1.1));
            }
            case "fire" -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(cx, cy - r * 0.86);
                p.curveTo(cx + r * 0.65, cy - r * 0.20, cx + r * 0.75, cy + r * 0.65, cx, cy + r * 0.84);
                p.curveTo(cx - r * 0.75, cy + r * 0.65, cx - r * 0.65, cy - r * 0.20, cx, cy - r * 0.86);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "foot", "footLeft", "footRight" -> {
                boolean flip = "footRight".equals(shape);
                double dir = flip ? -1.0 : 1.0;
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - dir * r * 0.35, cy + r * 0.80);
                p.curveTo(cx - dir * r * 0.55, cy, cx - dir * r * 0.40, cy - r * 0.65, cx + dir * r * 0.15, cy - r * 0.75);
                p.curveTo(cx + dir * r * 0.55, cy - r * 0.65, cx + dir * r * 0.45, cy + r * 0.20, cx + dir * r * 0.20, cy + r * 0.80);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "handLeft", "handRight" -> {
                boolean flip = "handRight".equals(shape);
                double dir = flip ? -1.0 : 1.0;
                GeneralPath p = new GeneralPath();
                p.moveTo(cx - dir * r * 0.45, cy + r * 0.78);
                p.lineTo(cx - dir * r * 0.55, cy - r * 0.35);
                p.lineTo(cx - dir * r * 0.18, cy - r * 0.75);
                p.lineTo(cx + dir * r * 0.18, cy - r * 0.78);
                p.lineTo(cx + dir * r * 0.50, cy - r * 0.45);
                p.lineTo(cx + dir * r * 0.58, cy + r * 0.20);
                p.lineTo(cx + dir * r * 0.30, cy + r * 0.78);
                p.closePath();
                fillAndStrokeWithBackdrop(g, p, viewportStyle, ink, strokeW * 0.8f);
            }
            case "spiral" -> {
                GeneralPath p = new GeneralPath();
                int steps = 42;
                double maxR = r * 0.85;
                for (int i = 0; i <= steps; i++) {
                    double t = (double) i / steps;
                    double ang = t * Math.PI * 3.5;
                    double rad = t * maxR;
                    double px = cx + Math.cos(ang) * rad;
                    double py = cy + Math.sin(ang) * rad;
                    if (i == 0) p.moveTo(px, py);
                    else p.lineTo(px, py);
                }
                strokeWithBackdrop(g, p, strokeW * 1.1f, viewportStyle, solid);
            }
            default -> fillAndStrokeWithBackdrop(g, diamondPath(cx, cy, r * 0.75, r * 0.75), viewportStyle, ink, strokeW);
        }
    }

    private static void drawVectorText(Graphics2D g, String text, double cx, double cy, double targetH, double maxW, boolean viewportStyle) {
        Font font = new Font(Font.SERIF, Font.BOLD, 64);
        GlyphVector gv = font.createGlyphVector(g.getFontRenderContext(), text);
        java.awt.Shape raw = gv.getOutline();
        Rectangle2D b = raw.getBounds2D();
        double scale = Math.min(targetH / Math.max(1.0, b.getHeight()), maxW / Math.max(1.0, b.getWidth()));
        java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
        at.translate(cx - b.getCenterX() * scale, cy - b.getCenterY() * scale);
        at.scale(scale, scale);
        java.awt.Shape glyph = at.createTransformedShape(raw);
        if (viewportStyle) {
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke((float) Math.max(1.5, targetH * 0.08)));
            g.draw(glyph);
            g.setColor(VP_FILL_SOLID);
            g.fill(glyph);
        } else {
            g.setColor(UI_ICON_INK);
            g.fill(glyph);
        }
    }

    private static void strokeWithBackdrop(Graphics2D g, java.awt.Shape shape, float sw, boolean viewportStyle, Color fg) {
        if (viewportStyle) {
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke(sw + Math.max(1.4f, sw * 0.65f)));
            g.draw(shape);
        }
        g.setColor(fg);
        g.setStroke(VectorCanvas.stroke(sw));
        g.draw(shape);
    }

    private static void fillAndStrokeWithBackdrop(Graphics2D g, java.awt.Shape shape, boolean viewportStyle, Color fill, float sw) {
        if (viewportStyle) {
            g.setColor(VP_OUTLINE);
            g.setStroke(VectorCanvas.stroke(sw + 1.0f));
            g.draw(shape);
            g.setColor(fill);
            g.fill(shape);
            g.setColor(VP_FILL_SOLID);
            g.setStroke(VectorCanvas.stroke(Math.max(1.0f, sw * 0.55f)));
            g.draw(shape);
        } else {
            g.setColor(fill);
            g.fill(shape);
        }
    }

    private static GeneralPath diamondPath(double cx, double cy, double rx, double ry) {
        GeneralPath p = new GeneralPath();
        p.moveTo(cx, cy - ry);
        p.lineTo(cx + rx, cy);
        p.lineTo(cx, cy + ry);
        p.lineTo(cx - rx, cy);
        p.closePath();
        return p;
    }

    private static GeneralPath arrowPath(double cx, double cy, double r, double angleRad) {
        GeneralPath p = new GeneralPath();
        p.moveTo(r, 0);
        p.lineTo(0, -r * 0.72);
        p.lineTo(0, -r * 0.28);
        p.lineTo(-r, -r * 0.28);
        p.lineTo(-r, r * 0.28);
        p.lineTo(0, r * 0.28);
        p.lineTo(0, r * 0.72);
        p.closePath();
        java.awt.geom.AffineTransform at = java.awt.geom.AffineTransform.getTranslateInstance(cx, cy);
        at.rotate(angleRad);
        p.transform(at);
        return p;
    }

    private static GeneralPath doubleArrowPath(double cx, double cy, double r, boolean horizontal) {
        GeneralPath p = new GeneralPath();
        p.moveTo(r, 0);
        p.lineTo(r * 0.35, -r * 0.62);
        p.lineTo(r * 0.35, -r * 0.22);
        p.lineTo(-r * 0.35, -r * 0.22);
        p.lineTo(-r * 0.35, -r * 0.62);
        p.lineTo(-r, 0);
        p.lineTo(-r * 0.35, r * 0.62);
        p.lineTo(-r * 0.35, r * 0.22);
        p.lineTo(r * 0.35, r * 0.22);
        p.lineTo(r * 0.35, r * 0.62);
        p.closePath();
        if (!horizontal) {
            java.awt.geom.AffineTransform at = java.awt.geom.AffineTransform.getTranslateInstance(cx, cy);
            at.rotate(Math.PI * 0.5);
            p.transform(at);
        } else {
            p.transform(java.awt.geom.AffineTransform.getTranslateInstance(cx, cy));
        }
        return p;
    }

    private static GeneralPath fourWayArrowPath(double cx, double cy, double r, boolean hollowCenter) {
        GeneralPath p = new GeneralPath();
        double s = r * 0.22;
        double h = r * 0.45;
        p.moveTo(cx, cy - r);
        p.lineTo(cx + h, cy - h);
        p.lineTo(cx + s, cy - h);
        p.lineTo(cx + s, cy - s);
        p.lineTo(cx + h, cy - s);
        p.lineTo(cx + h, cy - h);
        p.lineTo(cx + r, cy);
        p.lineTo(cx + h, cy + h);
        p.lineTo(cx + h, cy + s);
        p.lineTo(cx + s, cy + s);
        p.lineTo(cx + s, cy + h);
        p.lineTo(cx + h, cy + h);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - h, cy + h);
        p.lineTo(cx - s, cy + h);
        p.lineTo(cx - s, cy + s);
        p.lineTo(cx - h, cy + s);
        p.lineTo(cx - h, cy + h);
        p.lineTo(cx - r, cy);
        p.lineTo(cx - h, cy - h);
        p.lineTo(cx - h, cy - s);
        p.lineTo(cx - s, cy - s);
        p.lineTo(cx - s, cy - h);
        p.lineTo(cx - h, cy - h);
        p.closePath();
        if (hollowCenter) {
            p.append(diamondPath(cx, cy, s * 0.9, s * 0.9), false);
        }
        return p;
    }

    private static GeneralPath gearPath(double cx, double cy, double rOut, double rIn, double rHole, int teeth) {
        GeneralPath p = new GeneralPath();
        p.setWindingRule(GeneralPath.WIND_EVEN_ODD);
        int pts = teeth * 4;
        for (int i = 0; i < pts; i++) {
            double ang = i * (Math.PI * 2.0 / pts);
            double r = ((i % 4) < 2) ? rOut : rIn;
            double x = cx + Math.cos(ang) * r;
            double y = cy + Math.sin(ang) * r;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.closePath();
        p.append(new Ellipse2D.Double(cx - rHole, cy - rHole, rHole * 2, rHole * 2), false);
        return p;
    }

    private static GeneralPath starPath(double cx, double cy, double rOut, double rIn, int points) {
        GeneralPath p = new GeneralPath();
        int total = points * 2;
        for (int i = 0; i < total; i++) {
            double ang = -Math.PI * 0.5 + i * (Math.PI / points);
            double r = (i % 2 == 0) ? rOut : rIn;
            double x = cx + Math.cos(ang) * r;
            double y = cy + Math.sin(ang) * r;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }
}
