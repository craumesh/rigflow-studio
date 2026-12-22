package org.rigflow.editor.puppet;

/**
 * Turns the flat front view of a head: each part gets a depth relative to the face, the point is rotated in 3D,
 * and the result is projected back. Pure arithmetic; {@link HeadTurnRigBuilder} bakes it into warp keyforms.
 *
 * <p>Coordinates are world units with y up. All lengths scale with the half width and half height of the face art.
 * Positive yaw moves the face to the right, positive pitch moves it up. The two angles make one rotation about the
 * axis perpendicular to {@code (yaw, pitch)}, so a diagonal turn splits its tilt between the eye line and the head
 * axis instead of putting all of it on one of them.
 *
 * <p>The ratios of chin, forehead, eyes, and mouth follow a standard face mesh; the rest were chosen by eye.
 */
public final class HeadDepthModel {
    public enum Role {
        FACE, NOSE, MOUTH, EYE, BROW, EAR, HAIR_FRONT, HAIR_SIDE, HAIR_BACK, NECK
    }

    /** Depth of the face bulge at its center. */
    private static final double FACE_DEPTH = 0.80;
    /** The bangs are a shell this much in front of the face. */
    private static final double BANGS_OFFSET = 0.12;
    /** The rotation axis is this far behind the plane of the ears. */
    private static final double AXIS_DEPTH = 0.15;
    /** Height of the rotation axis below the face center: the top of the neck. */
    private static final double AXIS_DROP = 0.85;
    /**
     * Eyes and brows sit where the face curves away steeply. Following the curve in full slants them by 25 degrees at
     * a pitch of 30, which reads as an angry or sad expression, so only this share of the depth change across the part
     * is used for horizontal and vertical motion. The eye on the far side keeps more of it, or it would reach past the
     * outline of the face.
     */
    private static final double NEAR_EYE_SLOPE_X = 0.5;
    private static final double FAR_EYE_SLOPE_X = 0.7;
    private static final double EYE_SLOPE_Y = 0.15;
    /** Ribbons and horns are things of their own, not a print on the hair, and keep most of their shape. */
    private static final double ORNAMENT_SLOPE = 0.3;
    /** The neck's top follows the chin's sideways motion by this share. */
    private static final double NECK_SWAY = 0.55;
    /** A chin that goes down passes in front of the neck and pushes it down only by this share. */
    private static final double NECK_PRESS = 0.5;
    /** Back hair below the shoulders follows the head by this share; the spring physics of the hair does the rest. */
    private static final double HAIR_BACK_LOW_FOLLOW = 0.25;

    private final double cx;
    private final double cy;
    private final double halfW;
    private final double halfH;
    private final double depth;
    private final double perspective;

    /**
     * @param depth       scales every depth; 1 is the tuned look, 0 leaves a flat card
     * @param perspective size change of near and far parts; 0 is orthographic
     */
    public HeadDepthModel(double centerX, double centerY, double halfWidth, double halfHeight, double depth, double perspective) {
        if (!(halfWidth > 0.0) || !(halfHeight > 0.0)) {
            throw new IllegalArgumentException("The face must have a size: " + halfWidth + " x " + halfHeight);
        }
        this.cx = centerX;
        this.cy = centerY;
        this.halfW = halfWidth;
        this.halfH = halfHeight;
        this.depth = depth;
        this.perspective = perspective;
    }

    /**
     * The part a point belongs to: a whole warp group at rest.
     *
     * @param ornament something that sits on the part named by {@code role} instead of being it
     * @param leftX    with {@code refY}, the point an eye, brow, or ornament takes its depth from; for points left of the
     *                 face center
     * @param rightX   the same for the other side; differs from {@code leftX} when both eyes are in one group
     */
    public record Part(Role role, boolean ornament, double minY, double maxY, double leftX, double rightX, double refY) {}

    /** Where the point {@code (x, y)} of the front view goes, in degrees of head rotation. Writes {@code x, y} to {@code out}. */
    public void project(Part part, double x, double y, double yawDegrees, double pitchDegrees, double[] out) {
        if (part.role() == Role.NECK) {
            double follow = this.neckFollow(part, y);
            double chinY = this.cy - this.halfH;
            this.rotate(Role.FACE, null, this.cx, chinY, yawDegrees, pitchDegrees, out);
            out[0] = x + (out[0] - this.cx) * follow * NECK_SWAY;
            double rise = out[1] - chinY;
            out[1] = y + (rise < 0.0 ? rise * NECK_PRESS : rise) * follow;
            return;
        }
        this.rotate(part.role(), part, x, y, yawDegrees, pitchDegrees, out);
        if (part.role() == Role.HAIR_BACK) {
            double rise = clamp01((y - (this.cy - 1.75 * this.halfH)) / (1.43 * this.halfH));
            double follow = HAIR_BACK_LOW_FOLLOW + (1.0 - HAIR_BACK_LOW_FOLLOW) * rise;
            out[0] = x + (out[0] - x) * follow;
            out[1] = y + (out[1] - y) * follow;
        }
    }

    private void rotate(Role role, Part part, double x, double y, double yawDegrees, double pitchDegrees, double[] out) {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double angle = Math.hypot(yaw, pitch);
        if (angle < 1.0E-9) {
            out[0] = x;
            out[1] = y;
            return;
        }
        double dirX = yaw / angle;
        double dirY = pitch / angle;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double px = x - this.cx;
        double py = y - (this.cy - AXIS_DROP * this.halfH);
        double z = this.depthOf(role, x, y);
        double zx = z;
        double zy = z;
        if (part != null && (part.ornament() || role == Role.EYE || role == Role.BROW)) {
            // Glasses span both eyes. Their middle takes half of each, whichever side rounding puts it on.
            double right = clamp01(0.5 + (x - this.cx) / (0.02 * this.halfW));
            zx = 0.0;
            zy = 0.0;
            for (int side = 0; side < 2; side++) {
                double share = side == 0 ? 1.0 - right : right;
                double refX = side == 0 ? part.leftX() : part.rightX();
                double refZ = this.depthOf(role, refX, part.refY());
                boolean far = (refX - this.cx) * yaw > 0.0;
                zx += share * (refZ + (part.ornament() ? ORNAMENT_SLOPE : far ? FAR_EYE_SLOPE_X : NEAR_EYE_SLOPE_X) * (z - refZ));
                zy += share * (refZ + (part.ornament() ? ORNAMENT_SLOPE : EYE_SLOPE_Y) * (z - refZ));
            }
        }
        double axisZ = AXIS_DEPTH * this.halfW;

        // The front view has no side of the head to show, so toward the rim the art narrows like an ellipsoid
        // (never to zero) instead of like a card.
        double rim = Math.min(1.0, sq(px / this.halfW) + sq((y - this.cy) / this.halfH));
        double bulge = FACE_DEPTH * this.depth;
        double shrink = cos + (Math.sqrt(cos * cos + bulge * bulge * sin * sin) - cos) * rim;

        double along = px * dirX + py * dirY;
        double flat = along * shrink - along;
        double movedX = px + (flat + (zx + axisZ) * sin) * dirX;
        double movedY = py + (flat + (zy + axisZ) * sin) * dirY;
        double depthChange = (z + axisZ) * cos - along * sin - (z + axisZ);
        double size = 1.0 + this.perspective * 0.5 * depthChange / this.halfW;
        out[0] = x + movedX * size - px;
        out[1] = y + movedY * size - py;
    }

    /** Depth toward the viewer in world units; 0 is the plane through the ears. */
    private double depthOf(Role role, double x, double y) {
        double d = switch (role) {
            case FACE -> {
                // The forehead follows the bangs so that it does not show above them when the head tips back.
                double t = smooth((y - this.cy - 0.15 * this.halfH) / (0.6 * this.halfH));
                double skin = this.faceSurface(x, y);
                yield skin * (1.0 - t) + Math.min(skin, this.bangsSurface(x, y) - BANGS_OFFSET) * t;
            }
            case NOSE -> this.faceSurface(x, y) + 0.20;
            case MOUTH -> this.faceSurface(x, y) + 0.03;
            case EYE -> this.faceSurface(x, y) - 0.03;
            case BROW -> this.faceSurface(x, y) + 0.04;
            case EAR -> -0.10;
            case HAIR_FRONT -> this.bangsSurface(x, y);
            case HAIR_SIDE -> 0.10 + 0.30 * (1.0 - sq((x - this.cx) / (1.25 * this.halfW)));
            case HAIR_BACK -> -0.45 * Math.max(0.0, 1.0 - sq((x - this.cx) / (1.45 * this.halfW)) - sq((y - this.cy) / (1.45 * this.halfH)));
            case NECK -> 0.0;
        };
        return d * this.depth * this.halfW;
    }

    /** Horizontal bulge that keeps 0.87 of its depth at the chin and 0.90 at the forehead. */
    private double faceSurface(double x, double y) {
        double u2 = sq((x - this.cx) / this.halfW);
        double v = (y - this.cy) / this.halfH;
        double across = u2 < 1.0 ? 1.0 - u2 : -(u2 - 1.0) / u2;
        double down = 1.0 - (v < 0.0 ? 0.13 : 0.10) * Math.min(1.5, v * v);
        return FACE_DEPTH * across * down;
    }

    private double bangsSurface(double x, double y) {
        double up = Math.max(0.0, (y - this.cy) / (1.32 * this.halfH));
        return (FACE_DEPTH + BANGS_OFFSET) * Math.max(-0.4, (1.0 - sq((x - this.cx) / (1.18 * this.halfW))) * (1.0 - up * up));
    }

    /**
     * How much of the head's motion the neck takes on at a height of the front view: all of it at the top, which stays
     * behind the chin, and none in the lowest fifth, under the collar.
     */
    public double neckFollow(Part neck, double y) {
        double base = neck.minY() + 0.2 * (neck.maxY() - neck.minY());
        return smooth((y - base) / (neck.maxY() - base));
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double clamp01(double t) {
        return Math.max(0.0, Math.min(1.0, t));
    }

    private static double smooth(double t) {
        double c = clamp01(t);
        return c * c * (3.0 - 2.0 * c);
    }
}
