import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * High-quality 4x-supersampled Java2D vector canvas with premultiplied alpha box-downsampling.
 * Produces clean, halo-free 1x sprites for libGDX TextureAtlas packing.
 */
public final class VectorCanvas {
    public static final int SS = 4;

    private VectorCanvas() {
    }

    public static BufferedImage render(int width, int height, Consumer<Graphics2D> painter) {
        return renderScaled(width, height, SS, painter);
    }

    /** Renders on a logical (width x height) coordinate system scaled by {@code ss} and box-downsamples to 1x. */
    public static BufferedImage renderScaled(int width, int height, int ss, Consumer<Graphics2D> painter) {
        int hiW = Math.max(1, width * ss);
        int hiH = Math.max(1, height * ss);
        BufferedImage hi = new BufferedImage(hiW, hiH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = hi.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(ss, ss);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        painter.accept(g);
        g.dispose();

        if (ss == 1) {
            return hi;
        }
        return downsamplePremul(hi, width, height, ss);
    }

    private static BufferedImage downsamplePremul(BufferedImage hi, int dstW, int dstH, int ss) {
        int hiW = hi.getWidth();
        int[] srcPixels = hi.getRGB(0, 0, hiW, hi.getHeight(), null, 0, hiW);
        int[] dstPixels = new int[dstW * dstH];
        double count = ss * ss;
        for (int y = 0; y < dstH; y++) {
            int sy0 = y * ss;
            for (int x = 0; x < dstW; x++) {
                int sx0 = x * ss;
                double sumA = 0, sumR = 0, sumG = 0, sumB = 0;
                for (int dy = 0; dy < ss; dy++) {
                    int row = (sy0 + dy) * hiW + sx0;
                    for (int dx = 0; dx < ss; dx++) {
                        int argb = srcPixels[row + dx];
                        int a = (argb >>> 24) & 0xFF;
                        if (a != 0) {
                            double af = a / 255.0;
                            sumA += a;
                            sumR += ((argb >>> 16) & 0xFF) * af;
                            sumG += ((argb >>> 8) & 0xFF) * af;
                            sumB += (argb & 0xFF) * af;
                        }
                    }
                }
                int a = (int) Math.round(sumA / count);
                if (a <= 0) {
                    dstPixels[y * dstW + x] = 0;
                } else {
                    double invA = 255.0 / sumA;
                    int r = clampByte((int) Math.round(sumR * invA));
                    int gr = clampByte((int) Math.round(sumG * invA));
                    int b = clampByte((int) Math.round(sumB * invA));
                    dstPixels[y * dstW + x] = (a << 24) | (r << 16) | (gr << 8) | b;
                }
            }
        }
        BufferedImage out = new BufferedImage(dstW, dstH, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, dstW, dstH, dstPixels, 0, dstW);
        return out;
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    public static BasicStroke stroke(float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    public static BasicStroke strokeSquare(float width) {
        return new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER);
    }

    public static Path2D.Float roundedRectPath(double x, double y, double w, double h,
                                               double rTL, double rTR, double rBR, double rBL) {
        double maxR = Math.min(w, h) * 0.5;
        rTL = Math.min(Math.max(0, rTL), maxR);
        rTR = Math.min(Math.max(0, rTR), maxR);
        rBR = Math.min(Math.max(0, rBR), maxR);
        rBL = Math.min(Math.max(0, rBL), maxR);

        Path2D.Float p = new Path2D.Float();
        p.moveTo(x + rTL, y);
        p.lineTo(x + w - rTR, y);
        if (rTR > 0) p.quadTo(x + w, y, x + w, y + rTR);
        else p.lineTo(x + w, y);

        p.lineTo(x + w, y + h - rBR);
        if (rBR > 0) p.quadTo(x + w, y + h, x + w - rBR, y + h);
        else p.lineTo(x + w, y + h);

        p.lineTo(x + rBL, y + h);
        if (rBL > 0) p.quadTo(x, y + h, x, y + h - rBL);
        else p.lineTo(x, y + h);

        p.lineTo(x, y + rTL);
        if (rTL > 0) p.quadTo(x, y, x + rTL, y);
        else p.lineTo(x, y);

        p.closePath();
        return p;
    }

    public static void fillRounded(Graphics2D g, double x, double y, double w, double h,
                                   double rTL, double rTR, double rBR, double rBL, Color fill) {
        g.setColor(fill);
        g.fill(roundedRectPath(x, y, w, h, rTL, rTR, rBR, rBL));
    }

    public static void fillStrokeRounded(Graphics2D g, double x, double y, double w, double h,
                                         double radius, Color fill, Color border, float strokeWidth) {
        fillStrokeRounded(g, x, y, w, h, radius, radius, radius, radius, fill, border, strokeWidth);
    }

    public static void fillStrokeRounded(Graphics2D g, double x, double y, double w, double h,
                                         double rTL, double rTR, double rBR, double rBL,
                                         Color fill, Color border, float strokeWidth) {
        if (fill != null) {
            g.setColor(fill);
            g.fill(roundedRectPath(x, y, w, h, rTL, rTR, rBR, rBL));
        }
        if (border != null && strokeWidth > 0) {
            double inset = strokeWidth * 0.5;
            g.setColor(border);
            g.setStroke(stroke(strokeWidth));
            g.draw(roundedRectPath(x + inset, y + inset, w - strokeWidth, h - strokeWidth,
                    Math.max(0, rTL - inset), Math.max(0, rTR - inset),
                    Math.max(0, rBR - inset), Math.max(0, rBL - inset)));
        }
    }

    /** Paints soft ambient shadow layers expanding outward from the card rect. */
    public static void softShadow(Graphics2D g, double x, double y, double w, double h,
                                  double radius, int steps, int maxAlpha) {
        for (int i = steps; i >= 1; i--) {
            double t = (double) i / steps;
            int alpha = (int) Math.round(maxAlpha * Math.pow(1.0 - t, 2.2) * 0.45);
            if (alpha <= 0) continue;
            g.setColor(new Color(0, 0, 0, alpha));
            double expand = i * 1.1;
            double dy = i * 0.35;
            g.fill(new RoundRectangle2D.Double(
                    x - expand, y - expand * 0.65 + dy,
                    w + expand * 2.0, h + expand * 1.8,
                    (radius + expand) * 1.5, (radius + expand) * 1.5));
        }
    }

    public static void drawChevronDown(Graphics2D g, double cx, double cy, double size, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        GeneralPath p = new GeneralPath();
        p.moveTo(cx - size, cy - size * 0.45);
        p.lineTo(cx, cy + size * 0.55);
        p.lineTo(cx + size, cy - size * 0.45);
        g.draw(p);
    }

    public static void drawChevronRight(Graphics2D g, double cx, double cy, double size, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        GeneralPath p = new GeneralPath();
        p.moveTo(cx - size * 0.45, cy - size);
        p.lineTo(cx + size * 0.55, cy);
        p.lineTo(cx - size * 0.45, cy + size);
        g.draw(p);
    }

    public static void drawCheck(Graphics2D g, double cx, double cy, double size, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        GeneralPath p = new GeneralPath();
        p.moveTo(cx - size * 0.72, cy + size * 0.05);
        p.lineTo(cx - size * 0.18, cy + size * 0.58);
        p.lineTo(cx + size * 0.75, cy - size * 0.52);
        g.draw(p);
    }

    public static void drawPlus(Graphics2D g, double cx, double cy, double halfLen, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        g.draw(new Line2D.Double(cx - halfLen, cy, cx + halfLen, cy));
        g.draw(new Line2D.Double(cx, cy - halfLen, cx, cy + halfLen));
    }

    public static void drawCross(Graphics2D g, double cx, double cy, double halfLen, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        g.draw(new Line2D.Double(cx - halfLen, cy - halfLen, cx + halfLen, cy + halfLen));
        g.draw(new Line2D.Double(cx + halfLen, cy - halfLen, cx - halfLen, cy + halfLen));
    }

    public static void drawDiamond(Graphics2D g, double cx, double cy, double r, Color fill, Color border, float strokeW) {
        GeneralPath p = new GeneralPath();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r, cy);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r, cy);
        p.closePath();
        if (fill != null) {
            g.setColor(fill);
            g.fill(p);
        }
        if (border != null && strokeW > 0) {
            g.setColor(border);
            g.setStroke(stroke(strokeW));
            g.draw(p);
        }
    }

    public static void drawCircle(Graphics2D g, double cx, double cy, double r, Color fill, Color border, float strokeW) {
        Ellipse2D.Double c = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        if (fill != null) {
            g.setColor(fill);
            g.fill(c);
        }
        if (border != null && strokeW > 0) {
            g.setColor(border);
            g.setStroke(stroke(strokeW));
            g.draw(c);
        }
    }

    public static void drawArc(Graphics2D g, double cx, double cy, double r, double startDeg, double extentDeg, float strokeW, Color color) {
        g.setColor(color);
        g.setStroke(stroke(strokeW));
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, startDeg, extentDeg, Arc2D.OPEN));
    }

    /** Converts straight-alpha ARGB image pixels to premultiplied-alpha RGB (r,g,b <= a). */
    public static BufferedImage toPremultiplied(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] px = src.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            int argb = px[i];
            int a = (argb >>> 24) & 0xFF;
            if (a == 0) {
                px[i] = 0;
            } else if (a < 255) {
                int r = (((argb >>> 16) & 0xFF) * a + 127) / 255;
                int g = (((argb >>> 8) & 0xFF) * a + 127) / 255;
                int b = ((argb & 0xFF) * a + 127) / 255;
                px[i] = (a << 24) | (Math.min(r, a) << 16) | (Math.min(g, a) << 8) | Math.min(b, a);
            }
        }
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        dst.setRGB(0, 0, w, h, px, 0, w);
        return dst;
    }
}
