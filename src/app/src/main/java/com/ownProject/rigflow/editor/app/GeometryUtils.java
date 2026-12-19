package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Pure math, angle, rounding, number formatting, geometry, and animation-interpolation helpers. */
public final class GeometryUtils {
    private static final DecimalFormat decimalFormat = newThousandsFormat(Locale.getDefault(Locale.Category.FORMAT));

    private GeometryUtils() {
    }

    public static float normalizeAngle(float degrees) {
        degrees -= (16384 - (int)(16384.499999999996 - degrees / 360.0f)) * 360;
        if (degrees == -180.0f) {
            degrees = 180.0f;
        }
        return degrees;
    }

    public static float positiveAngle(float degrees) {
        degrees = normalizeAngle(degrees);
        while (degrees < 0.0f) {
            degrees += 360.0f;
        }
        return degrees;
    }

    public static float roundDecimals(float value, int decimals) {
        double factor = Math.pow(10.0, decimals);
        return (float)((double)Math.round((double)value * factor) / factor);
    }

    public static String roundToString(float value, int decimals) {
        double factor = Math.pow(10.0, decimals);
        return Double.toString((double)Math.round((double)value * factor) / factor);
    }

    public static String formatRounded(float value, int decimals) {
        String text = roundToString(value, decimals);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    public static String formatRoundedDigits(float value, int decimals, int maxDigits) {
        int integerDigits = (int)Math.log10(Math.abs(value)) + 1;
        if (integerDigits > maxDigits) {
            decimals = Math.max(0, decimals - (integerDigits - maxDigits));
        }
        if (decimals == 0) {
            return Integer.toString(Math.round(value));
        }
        double factor = Math.pow(10.0, decimals);
        return Double.toString((double)Math.round((double)value * factor) / factor);
    }

    public static boolean isEqual(float a, float b, float tolerance) {
        return Math.abs(a - b) < tolerance;
    }

    public static float parseFloat(String text) {
        float value = Float.parseFloat(text.replace(',', '.'));
        if (Float.isNaN(value)) {
            value = 0.0f;
        }
        if (Float.isInfinite(value)) {
            value = 0.0f;
        }
        return value;
    }

    public static String formatThousands(int value) {
        return decimalFormat.format(value);
    }

    /**
     * "#,###" with the locale's grouping, limited to characters the UI font has: ASCII digits, a space for space-like
     * separators (U+00A0, U+202F) and ',' for any other non-ASCII separator (U+066C, U+2019). ASCII separators such as
     * '.' are kept, so the number reads the same as before.
     */
    public static DecimalFormat newThousandsFormat(Locale locale) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(locale);
        symbols.setZeroDigit('0');
        char separator = symbols.getGroupingSeparator();
        if (Character.isSpaceChar(separator)) {
            symbols.setGroupingSeparator(' ');
        } else if (separator > '~') {
            symbols.setGroupingSeparator(',');
        }
        return new DecimalFormat("#,###", symbols);
    }

    public static int computeTickStep(float size, float scale) {
        float range = size / scale;
        float exponent = (float)Math.floor(Math.log10(range));
        double magnitude = Math.pow(10.0, exponent);
        float mantissa = (int)(range / magnitude + 0.5);
        if (mantissa > 5.0) {
            mantissa = 10.0f;
        } else if (mantissa > 2.0) {
            mantissa = 5.0f;
        } else if (mantissa > 1.0) {
            mantissa = 2.0f;
        }
        int step = (int)(mantissa * magnitude);
        if (step == 0) {
            return 1;
        }
        return step;
    }

    public static boolean segmentIntersectsRect(float x, float y, float width, float height, float x1, float y1, float x2, float y2) {
        int endCode = computeOutCode(x, y, width, height, x2, y2);
        if (endCode == 0) {
            return true;
        }
        int startCode;
        while ((startCode = computeOutCode(x, y, width, height, x1, y1)) != 0) {
            if ((startCode & endCode) != 0) {
                return false;
            }
            if ((startCode & 5) != 0) {
                float edgeX = x;
                if ((startCode & 4) != 0) {
                    edgeX += width;
                }
                y1 += (edgeX - x1) * (y2 - y1) / (x2 - x1);
                x1 = edgeX;
            } else {
                float edgeY = y;
                if ((startCode & 8) != 0) {
                    edgeY += height;
                }
                x1 += (edgeY - y1) * (x2 - x1) / (y2 - y1);
                y1 = edgeY;
            }
        }
        return true;
    }

    private static int computeOutCode(float x, float y, float width, float height, float px, float py) {
        int code = 0;
        if (width <= 0.0f) {
            code |= 5;
        } else if (px < x) {
            code |= 1;
        } else if (px > x + width) {
            code |= 4;
        }
        if (height <= 0.0f) {
            code |= 0xA;
        } else if (py < y) {
            code |= 2;
        } else if (py > y + height) {
            code |= 8;
        }
        return code;
    }

    public static boolean segmentsIntersect(Vector2 aStart, Vector2 aEnd, Vector2 bStart, Vector2 bEnd) {
        float bEndY = bEnd.y;
        float bStartY = bStart.y;
        float aEndX = aEnd.x;
        float aStartX = aStart.x;
        float bEndX = bEnd.x;
        float bStartX = bStart.x;
        float aEndY = aEnd.y;
        float aStartY = aStart.y;
        float denominator = (bEndY - bStartY) * (aEndX - aStartX) - (bEndX - bStartX) * (aEndY - aStartY);
        if (denominator == 0.0f) {
            return false;
        }
        float dy = aStartY - bStartY;
        float dx = aStartX - bStartX;
        float ub = ((bEndX - bStartX) * dy - (bEndY - bStartY) * dx) / denominator;
        if (ub <= 1.0E-5f || ub >= 0.99999f) {
            return false;
        }
        float ua = ((aEndX - aStartX) * dy - (aEndY - aStartY) * dx) / denominator;
        return !(ua <= 1.0E-5f) && !(ua >= 0.99999f);
    }

    public static boolean segmentsIntersect(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        float denominator = (y4 - y3) * (x2 - x1) - (x4 - x3) * (y2 - y1);
        if (denominator == 0.0f) {
            return false;
        }
        float dy = y1 - y3;
        float dx = x1 - x3;
        float ub = ((x4 - x3) * dy - (y4 - y3) * dx) / denominator;
        if (ub <= 1.0E-5f || ub >= 0.99999f) {
            return false;
        }
        float ua = ((x2 - x1) * dy - (y2 - y1) * dx) / denominator;
        return !(ua <= 1.0E-5f) && !(ua >= 0.99999f);
    }

    public static float moveTowards(float current, float target, float maxStep) {
        float distance = target - current;
        return current + Math.min(Math.abs(distance), maxStep) * Math.signum(distance);
    }

    public static float ceilSnap(float value) {
        if (Math.abs(value - (int)value) < 0.001f) {
            return (int)value;
        }
        return (float)Math.ceil(value);
    }

    public static float floorSnap(float value) {
        if (Math.abs(value - ((int)value + 1)) < 0.001f) {
            return (int)(value + 1.0f);
        }
        return (float)Math.floor(value);
    }

    public static float round(float value) {
        return Math.round(value);
    }

    public static void animateTowards(Vector2 current, Vector2 target, float minSpeed, float maxSpeed, float distanceRange, float delta) {
        if (Float.isNaN(target.x)) {
            target.x = 0.0f;
        }
        if (Float.isNaN(target.y)) {
            target.y = 0.0f;
        }
        if (current.x == target.x && current.y == target.y) {
            return;
        }
        float dx = target.x - current.x;
        float dy = target.y - current.y;
        float slope = dx == 0.0f || dy == 0.0f ? 1.0f : dy / dx;
        float xFactor = MathUtils.clamp(Math.abs(dx / slope) / distanceRange, 0.0f, 1.0f);
        float yFactor = MathUtils.clamp(Math.abs(dy * slope) / distanceRange, 0.0f, 1.0f);
        float xSpeed = Interpolation.pow2In.apply(minSpeed, maxSpeed, xFactor) * delta;
        float ySpeed = Interpolation.pow2In.apply(minSpeed, maxSpeed, yFactor) * delta;
        current.x = dx > 0.0f ? Math.min(target.x, current.x + xSpeed) : Math.max(target.x, current.x - xSpeed);
        current.y = dy > 0.0f ? Math.min(target.y, current.y + ySpeed) : Math.max(target.y, current.y - ySpeed);
        if (Gdx.graphics != null) {
            Gdx.graphics.requestRendering();
        }
    }

    public static float animateTowards(float current, float target, float minSpeed, float maxSpeed, float distanceRange, float delta) {
        if (Float.isNaN(target)) {
            target = 0.0f;
        }
        if (current == target) {
            return current;
        }
        if (Gdx.graphics != null) {
            Gdx.graphics.requestRendering();
        }
        float speed = Interpolation.pow2In.apply(minSpeed, maxSpeed, MathUtils.clamp(Math.abs(target - current) / distanceRange, 0.0f, 1.0f)) * delta;
        if (current < target) {
            return Math.min(target, current + speed);
        }
        return Math.max(target, current - speed);
    }

    public static Vector2 rotateVector(Vector2 vector, float degrees) {
        double radians = degrees * Math.PI / 180.0;
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        float rotatedX = (float)(vector.x * cos - vector.y * sin);
        float rotatedY = (float)(vector.x * sin + vector.y * cos);
        vector.x = rotatedX;
        vector.y = rotatedY;
        return vector;
    }

    /** Screen coordinates for Camera.unproject as the editor's older libGDX computed them (y was one pixel lower). */
    public static Vector3 legacyScreenCoords(Vector3 screenCoords) {
        screenCoords.y += 1.0f;
        return screenCoords;
    }
}
