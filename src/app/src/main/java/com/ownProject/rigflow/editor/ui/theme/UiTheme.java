package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable design-token definition and theme registry for RigFlow's modern studio UI.
 * All UI surfaces, accents, dopesheet/graph palettes, and viewport defaults source tokens here,
 * enabling clean runtime theme switching and future preset additions.
 */
public final class UiTheme {
    public static final class DopesheetColors {
        public final Color gridLine;
        public final Color headerGridLine;
        public final Color frameLabel;
        public final Color animationRow;
        public final Color groupRow;
        public final Color highlightedGroupRow;
        public final Color dimmedGroupRow;
        public final Color timelineRow;
        public final Color highlightedTimelineRow;
        public final Color dimmedTimelineRow;
        public final Color loopRangeLabel;
        public final Color loopMarker;
        public final Color playheadNeedle;
        public final Color keyOutline;
        public final Color curve;
        public final Color selectedCurve;
        public final Color selectionFill;
        public final Color selectionBorder;
        public final Color durationLine;
        public final Color emptyAttachment;

        public DopesheetColors(
                Color gridLine, Color headerGridLine, Color frameLabel,
                Color animationRow, Color groupRow, Color highlightedGroupRow, Color dimmedGroupRow,
                Color timelineRow, Color highlightedTimelineRow, Color dimmedTimelineRow,
                Color loopRangeLabel, Color loopMarker, Color playheadNeedle, Color keyOutline,
                Color curve, Color selectedCurve, Color selectionFill, Color selectionBorder,
                Color durationLine, Color emptyAttachment) {
            this.gridLine = gridLine;
            this.headerGridLine = headerGridLine;
            this.frameLabel = frameLabel;
            this.animationRow = animationRow;
            this.groupRow = groupRow;
            this.highlightedGroupRow = highlightedGroupRow;
            this.dimmedGroupRow = dimmedGroupRow;
            this.timelineRow = timelineRow;
            this.highlightedTimelineRow = highlightedTimelineRow;
            this.dimmedTimelineRow = dimmedTimelineRow;
            this.loopRangeLabel = loopRangeLabel;
            this.loopMarker = loopMarker;
            this.playheadNeedle = playheadNeedle;
            this.keyOutline = keyOutline;
            this.curve = curve;
            this.selectedCurve = selectedCurve;
            this.selectionFill = selectionFill;
            this.selectionBorder = selectionBorder;
            this.durationLine = durationLine;
            this.emptyAttachment = emptyAttachment;
        }
    }

    public static final class GraphColors {
        public final Color background;
        public final Color gridLine;
        public final Color majorGridLine;
        public final Color border;
        public final Color axisLabel;
        public final Color rangeFill;
        public final Color unselectedKey;
        public final Color selectedCurve;

        public GraphColors(
                Color background, Color gridLine, Color majorGridLine, Color border,
                Color axisLabel, Color rangeFill, Color unselectedKey, Color selectedCurve) {
            this.background = background;
            this.gridLine = gridLine;
            this.majorGridLine = majorGridLine;
            this.border = border;
            this.axisLabel = axisLabel;
            this.rangeFill = rangeFill;
            this.unselectedKey = unselectedKey;
            this.selectedCurve = selectedCurve;
        }
    }

    public static final class ViewportColors {
        public final Color canvasBackground;
        public final Color canvasChecker;
        public final Color canvasGradient;
        public final Color rulerBackground;
        public final Color rulerBorder;
        public final Color rulerTick;
        public final Color rulerText;

        public ViewportColors(
                Color canvasBackground, Color canvasChecker, Color canvasGradient,
                Color rulerBackground, Color rulerBorder, Color rulerTick, Color rulerText) {
            this.canvasBackground = canvasBackground;
            this.canvasChecker = canvasChecker;
            this.canvasGradient = canvasGradient;
            this.rulerBackground = rulerBackground;
            this.rulerBorder = rulerBorder;
            this.rulerTick = rulerTick;
            this.rulerText = rulerText;
        }
    }

    public final String id;
    public final String displayName;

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

    public final Color textPrimary;
    public final Color textSecondary;
    public final Color textMuted;
    public final Color textDisabled;

    public final Color accentSetup;
    public final Color accentCyan;
    public final Color accentAnimate;
    public final Color accentGreen;
    public final Color accentAmber;
    public final Color accentRed;
    public final Color accentViolet;
    public final Color accentPink;

    public final Color selection;
    public final Color hover;
    public final Color dialogScrim;

    public final DopesheetColors dopesheet;
    public final GraphColors graph;
    public final ViewportColors viewport;

    private static final Map<String, UiTheme> REGISTRY = new LinkedHashMap<>();
    private static final Array<UiThemeListener> LISTENERS = new Array<>();

    public static final UiTheme OBSIDIAN = createObsidianTheme();
    private static UiTheme currentTheme = OBSIDIAN;

    static {
        register(OBSIDIAN);
    }

    public UiTheme(
            String id, String displayName,
            Color bgBase, Color bgHeader, Color bgSurface, Color bgElevated,
            Color bgModal, Color bgModalFooter, Color bgInput, Color bgTooltip, Color bgTree,
            Color borderSubtle, Color borderDefault, Color borderControl, Color borderHover, Color borderFocus,
            Color textPrimary, Color textSecondary, Color textMuted, Color textDisabled,
            Color accentSetup, Color accentCyan, Color accentAnimate,
            Color accentGreen, Color accentAmber, Color accentRed, Color accentViolet, Color accentPink,
            Color selection, Color hover, Color dialogScrim,
            DopesheetColors dopesheet, GraphColors graph, ViewportColors viewport) {
        this.id = id;
        this.displayName = displayName;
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
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.textDisabled = textDisabled;
        this.accentSetup = accentSetup;
        this.accentCyan = accentCyan;
        this.accentAnimate = accentAnimate;
        this.accentGreen = accentGreen;
        this.accentAmber = accentAmber;
        this.accentRed = accentRed;
        this.accentViolet = accentViolet;
        this.accentPink = accentPink;
        this.selection = selection;
        this.hover = hover;
        this.dialogScrim = dialogScrim;
        this.dopesheet = dopesheet;
        this.graph = graph;
        this.viewport = viewport;
    }

    private static UiTheme createObsidianTheme() {
        return new UiTheme(
                "obsidian", "Obsidian Studio",
                new Color(0x0E1014FF), // bgBase
                new Color(0x111318FF), // bgHeader
                new Color(0x15181FFF), // bgSurface
                new Color(0x1A1E27FF), // bgElevated
                new Color(0x181B22FF), // bgModal
                new Color(0x14171DFF), // bgModalFooter
                new Color(0x0F1116FF), // bgInput
                new Color(0x1E232EFF), // bgTooltip
                new Color(0x12151BFF), // bgTree
                new Color(0x1F2430FF), // borderSubtle
                new Color(0x262C3AFF), // borderDefault
                new Color(0x2D3445FF), // borderControl
                new Color(0x3D475EFF), // borderHover
                new Color(0x3B82F6FF), // borderFocus
                new Color(0xF1F5F9FF), // textPrimary
                new Color(0xCBD5E1FF), // textSecondary
                new Color(0x64748BFF), // textMuted
                new Color(0x475569FF), // textDisabled
                new Color(0x3B82F6FF), // accentSetup
                new Color(0x38BDF8FF), // accentCyan
                new Color(0xF97316FF), // accentAnimate
                new Color(0x22C55EFF), // accentGreen
                new Color(0xF59E0BFF), // accentAmber
                new Color(0xEF4444FF), // accentRed
                new Color(0xA855F7FF), // accentViolet
                new Color(0xEC4899FF), // accentPink
                new Color(0.231f, 0.510f, 0.965f, 0.24f), // selection
                new Color(1.0f, 1.0f, 1.0f, 0.07f),       // hover
                new Color(0.035f, 0.043f, 0.059f, 0.68f), // dialogScrim
                new DopesheetColors(
                        new Color(0x1B1F29FF), // gridLine
                        new Color(0x262C3AFF), // headerGridLine
                        new Color(0x64748BFF), // frameLabel
                        new Color(0x1E293BFF), // animationRow
                        new Color(0x181E29FF), // groupRow
                        new Color(0x212B3BFF), // highlightedGroupRow
                        new Color(0x141922FF), // dimmedGroupRow
                        new Color(0x12151BFF), // timelineRow
                        new Color(0x1C222EFF), // highlightedTimelineRow
                        new Color(0x101218FF), // dimmedTimelineRow
                        new Color(0x166534FF), // loopRangeLabel
                        new Color(0x22C55EFF), // loopMarker
                        new Color(0x38BDF8FF), // playheadNeedle
                        new Color(0x0E1014FF), // keyOutline
                        new Color(0x64748BFF), // curve
                        new Color(0x38BDF8FF), // selectedCurve
                        new Color(0.220f, 0.741f, 0.973f, 0.20f), // selectionFill
                        new Color(0x38BDF8FF), // selectionBorder
                        new Color(0xF97316FF), // durationLine
                        new Color(0x334155FF)  // emptyAttachment
                ),
                new GraphColors(
                        new Color(0x111318FF), // background
                        new Color(0x1B1F29FF), // gridLine
                        new Color(0x252B38FF), // majorGridLine
                        new Color(0x262C3AFF), // border
                        new Color(0x64748BFF), // axisLabel
                        new Color(0x1E293BFF), // rangeFill
                        new Color(0x64748BFF), // unselectedKey
                        new Color(0x38BDF8FF)  // selectedCurve
                ),
                new ViewportColors(
                        new Color(0x181B22FF), // canvasBackground
                        new Color(0x1F242EFF), // canvasChecker
                        new Color(0x12151BFF), // canvasGradient
                        new Color(0x111318FF), // rulerBackground
                        new Color(0x262C3AFF), // rulerBorder
                        new Color(0x475569FF), // rulerTick
                        new Color(0x64748BFF)  // rulerText
                )
        );
    }

    public static synchronized void register(UiTheme theme) {
        if (theme == null || theme.id == null || theme.id.isBlank()) {
            throw new IllegalArgumentException("theme and theme.id must be non-blank");
        }
        REGISTRY.put(theme.id, theme);
    }

    public static synchronized UiTheme find(String id) {
        return REGISTRY.get(id);
    }

    public static synchronized Map<String, UiTheme> all() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(REGISTRY));
    }

    public static synchronized UiTheme current() {
        return currentTheme;
    }

    public static void setCurrent(UiTheme theme) {
        if (theme == null) {
            throw new IllegalArgumentException("theme cannot be null");
        }
        UiThemeListener[] snapshot;
        synchronized (UiTheme.class) {
            if (!REGISTRY.containsKey(theme.id)) {
                REGISTRY.put(theme.id, theme);
            }
            if (currentTheme == theme) {
                return;
            }
            currentTheme = theme;
            snapshot = LISTENERS.toArray(UiThemeListener.class);
        }
        for (UiThemeListener listener : snapshot) {
            listener.onThemeChanged(theme);
        }
    }

    public static synchronized void addListener(UiThemeListener listener) {
        if (listener != null && !LISTENERS.contains(listener, true)) {
            LISTENERS.add(listener);
        }
    }

    public static synchronized void removeListener(UiThemeListener listener) {
        LISTENERS.removeValue(listener, true);
    }
}
