import java.awt.Color;

/**
 * Color palette tokens for generating the vector UI skin atlas.
 * Designed around Obsidian Studio (Rive/Figma/Linear inspired deep charcoal + crisp 1px hairlines),
 * while remaining instantiable for future theme variants.
 */
public final class SkinPalette {
    public final Color bgBase;
    public final Color bgHeader;
    public final Color bgSurface;
    public final Color bgElevated;
    public final Color bgModal;
    public final Color bgModalFooter;
    public final Color bgInput;
    public final Color bgTooltip;
    public final Color bgTree;

    public final Color borderSubtle;
    public final Color borderDefault;
    public final Color borderControl;
    public final Color borderHover;
    public final Color borderFocus;

    public final Color btnUp;
    public final Color btnOver;
    public final Color btnDown;
    public final Color btnChecked;
    public final Color btnDisabled;
    public final Color btnPrimaryUp;
    public final Color btnPrimaryOver;
    public final Color btnPrimaryDown;
    public final Color btnDangerUp;
    public final Color btnDangerOver;
    public final Color btnDangerDown;

    public final Color accentSetup;
    public final Color accentCyan;
    public final Color accentAnimate;
    public final Color accentGreen;
    public final Color accentAmber;
    public final Color accentRed;
    public final Color accentViolet;
    public final Color accentPink;

    public final Color iconPrimary;
    public final Color iconBright;
    public final Color iconMuted;
    public final Color iconDisabled;

    public final Color shadowColor;

    public SkinPalette(
            Color bgBase, Color bgHeader, Color bgSurface, Color bgElevated,
            Color bgModal, Color bgModalFooter, Color bgInput, Color bgTooltip, Color bgTree,
            Color borderSubtle, Color borderDefault, Color borderControl, Color borderHover, Color borderFocus,
            Color btnUp, Color btnOver, Color btnDown, Color btnChecked, Color btnDisabled,
            Color btnPrimaryUp, Color btnPrimaryOver, Color btnPrimaryDown,
            Color btnDangerUp, Color btnDangerOver, Color btnDangerDown,
            Color accentSetup, Color accentCyan, Color accentAnimate,
            Color accentGreen, Color accentAmber, Color accentRed, Color accentViolet, Color accentPink,
            Color iconPrimary, Color iconBright, Color iconMuted, Color iconDisabled,
            Color shadowColor) {
        this.bgBase = bgBase;
        this.bgHeader = bgHeader;
        this.bgSurface = bgSurface;
        this.bgElevated = bgElevated;
        this.bgModal = bgModal;
        this.bgModalFooter = bgModalFooter;
        this.bgInput = bgInput;
        this.bgTooltip = bgTooltip;
        this.bgTree = bgTree;
        this.borderSubtle = borderSubtle;
        this.borderDefault = borderDefault;
        this.borderControl = borderControl;
        this.borderHover = borderHover;
        this.borderFocus = borderFocus;
        this.btnUp = btnUp;
        this.btnOver = btnOver;
        this.btnDown = btnDown;
        this.btnChecked = btnChecked;
        this.btnDisabled = btnDisabled;
        this.btnPrimaryUp = btnPrimaryUp;
        this.btnPrimaryOver = btnPrimaryOver;
        this.btnPrimaryDown = btnPrimaryDown;
        this.btnDangerUp = btnDangerUp;
        this.btnDangerOver = btnDangerOver;
        this.btnDangerDown = btnDangerDown;
        this.accentSetup = accentSetup;
        this.accentCyan = accentCyan;
        this.accentAnimate = accentAnimate;
        this.accentGreen = accentGreen;
        this.accentAmber = accentAmber;
        this.accentRed = accentRed;
        this.accentViolet = accentViolet;
        this.accentPink = accentPink;
        this.iconPrimary = iconPrimary;
        this.iconBright = iconBright;
        this.iconMuted = iconMuted;
        this.iconDisabled = iconDisabled;
        this.shadowColor = shadowColor;
    }

    public static Color hex(String rrggbb) {
        int rgb = Integer.parseInt(rrggbb.startsWith("#") ? rrggbb.substring(1) : rrggbb, 16);
        return new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
    }

    public static Color hexAlpha(String rrggbbaa) {
        String s = rrggbbaa.startsWith("#") ? rrggbbaa.substring(1) : rrggbbaa;
        long v = Long.parseLong(s, 16);
        return new Color((int) ((v >> 24) & 0xFF), (int) ((v >> 16) & 0xFF), (int) ((v >> 8) & 0xFF), (int) (v & 0xFF));
    }

    public static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    public static SkinPalette obsidian() {
        Color iconPri = hex("#CBD5E1");
        return new SkinPalette(
                hex("#0E1014"), // bgBase
                hex("#111318"), // bgHeader
                hex("#15181F"), // bgSurface
                hex("#1A1E27"), // bgElevated
                hex("#181B22"), // bgModal
                hex("#14171D"), // bgModalFooter
                hex("#0F1116"), // bgInput
                hex("#1E232E"), // bgTooltip
                hex("#12151B"), // bgTree
                hex("#1F2430"), // borderSubtle
                hex("#262C3A"), // borderDefault
                hex("#2D3445"), // borderControl
                hex("#3D475E"), // borderHover
                hex("#3B82F6"), // borderFocus
                hex("#1D212B"), // btnUp
                hex("#252B38"), // btnOver
                hex("#2E3647"), // btnDown
                hex("#1E3A5F"), // btnChecked
                hex("#161920"), // btnDisabled
                hex("#3B82F6"), // btnPrimaryUp
                hex("#4F8FF7"), // btnPrimaryOver
                hex("#2563EB"), // btnPrimaryDown
                hex("#EF4444"), // btnDangerUp
                hex("#F87171"), // btnDangerOver
                hex("#DC2626"), // btnDangerDown
                hex("#3B82F6"), // accentSetup
                hex("#38BDF8"), // accentCyan
                hex("#F97316"), // accentAnimate
                hex("#22C55E"), // accentGreen
                hex("#F59E0B"), // accentAmber
                hex("#EF4444"), // accentRed
                hex("#A855F7"), // accentViolet
                hex("#EC4899"), // accentPink
                iconPri,        // iconPrimary
                hex("#F8FAFC"), // iconBright
                hex("#64748B"), // iconMuted
                withAlpha(iconPri, 88), // iconDisabled (~34%)
                new Color(0, 0, 0, 140)
        );
    }
}
