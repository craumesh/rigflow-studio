import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates all modern Obsidian Studio 9-patch surfaces, buttons, inputs, sliders, scrollbars, tabs,
 * tree chrome, dopesheet widgets, window controls, logo, and extensible semantic chrome.
 */
public final class ChromeRenderer {
    public static final int HEADER_HEIGHT = 40;

    public static final class GeneratedRegion {
        public final String name;
        public final BufferedImage image;
        public final String split;
        public final String pad;
        public final String offsets;

        public GeneratedRegion(String name, BufferedImage image, String split, String pad, String offsets) {
            this.name = name;
            this.image = image;
            this.split = split;
            this.pad = pad;
            this.offsets = offsets;
        }
    }

    private final SkinPalette p;

    public ChromeRenderer(SkinPalette palette) {
        this.p = palette;
    }

    public List<GeneratedRegion> renderAll() {
        List<GeneratedRegion> out = new ArrayList<>();

        // Core utility & separators
        out.add(solid("white", 3, 3, Color.WHITE, null, null, null));
        out.add(blankRegion("blank", 1, 1, "2, 0, 3, 3"));
        out.add(solid("bg-separatorFilled", 1, 1, p.borderDefault, "0, 0, 0, 0", null, null));
        out.add(solid("bg-separatorHoriz", 3, 1, p.borderSubtle, "0, 0, 0, 0", null, null));
        out.add(solid("bg-separatorHoriz-light", 3, 1, p.borderControl, "0, 0, 0, 0", null, null));
        out.add(solid("bg-separatorVert", 1, 3, p.borderSubtle, "0, 0, 0, 0", null, null));
        out.add(solid("bg-separatorVert-light", 1, 3, p.borderControl, "0, 0, 0, 0", null, null));

        // Main window chrome (top bar background + thin 1px frame, transparent center)
        out.add(renderBgEditor());
        out.add(renderBgDim());

        // Modal & floating dialogs (no slanted cyan ribbons, no neon outer glow)
        out.add(renderBgDialog());
        out.add(renderBgNoButtons());
        out.add(renderBgDialogRight());
        out.add(transparent("bg-dialog-blue", 26, 28, "4, 21, 0, 28", "-1, -1, 0, 1"));
        out.add(transparent("bg-dialog-gray", 26, 28, "4, 21, 0, 28", "-1, -1, 0, 1"));

        // Dock panels, containers, groups, menus & tooltips
        out.add(rect9("bg-pane", 7, 7, p.bgHeader, p.borderDefault, 0, "1, 1, 1, 1", null));
        out.add(renderPaneContentSurface());
        out.add(rect9("bg-paneInner", 9, 9, p.bgTree, p.borderSubtle, 2, "2, 2, 2, 2", null));
        out.add(renderBgPaneInnerLeft());
        out.add(renderBgPaneDrop());
        out.add(rect9("bg-panel", 14, 14, p.bgSurface, p.borderSubtle, 5, "5, 5, 5, 5", "0, 0, 0, 0"));
        out.add(renderPanelRight());
        out.add(rect9("bg-panel-dark", 21, 21, p.bgTree, p.borderSubtle, 6, "6, 6, 6, 6", "6, 6, 0, 2"));
        out.add(rect9("bg-panel-white", 14, 14, Color.WHITE, null, 4, "5, 5, 5, 5", "0, 0, 0, 0"));
        out.add(rect9("bg-dark-border", 21, 21, p.bgInput, p.borderControl, 5, "5, 4, 5, 5", "-1, -1, 0, 2"));
        out.add(rect9("bg-group", 15, 15, p.bgElevated, p.borderDefault, 5, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-group-top", 15, 15, p.bgElevated, p.borderDefault, 5, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-group-bottom", 15, 15, p.bgSurface, p.borderDefault, 5, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-group-white", 15, 15, Color.WHITE, null, 5, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-white", 15, 15, Color.WHITE, null, 5, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-highlight", 11, 11, SkinPalette.withAlpha(p.accentCyan, 42), p.accentCyan, 3, "5, 5, 5, 5", null));
        out.add(rect9("bg-treeHighlight", 14, 14, Color.WHITE, null, 5, "5, 5, 5, 5", "0, 0, 0, 0"));
        out.add(rect9("bg-treeSearchHighlight", 14, 14, Color.WHITE, null, 5, "5, 5, 5, 5", "0, 0, 0, 0"));
        out.add(rect9("bg-labelLeft", 15, 15, p.bgSurface, p.borderSubtle, 4, "5, 5, 3, 5", null));
        out.add(renderPopover("bg-mainMenu", 22, 22, "7, 7, 7, 7", "6, 6, 6, 6"));
        out.add(rect9("bg-mainToolbar", 15, 15, p.bgElevated, p.borderControl, 6, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-options", 11, 11, p.bgElevated, p.borderDefault, 4, "5, 5, 5, 5", "-1, -1, 5, 3"));
        out.add(rect9("bg-graph", 9, 9, p.bgHeader, p.borderDefault, 3, "4, 4, 4, 4", "1, 1, 1, 1"));
        out.add(rect9("bg-round", 11, 9, null, Color.WHITE, 3.0, "4, 4, 4, 4", null));
        out.add(rect9("bg-showKey", 15, 15, SkinPalette.withAlpha(p.accentCyan, 38), p.accentCyan, 4, "4, 4, 4, 4", "-1, -1, 1, 1"));
        out.add(rect9("bg-drag", 15, 15, p.btnOver, p.borderHover, 4, "4, 4, 4, 4", null));
        out.add(rect9("bg-version", 20, 16, p.bgElevated, p.borderControl, 5, "7, 10, 5, 8", null));
        out.add(rect9("bg-tooltip", 11, 9, p.bgTooltip, p.borderControl, 4, "4, 4, 3, 3", null));
        out.add(renderTooltipArrow("bg-tooltipArrowLeft", true));
        out.add(renderTooltipArrow("bg-tooltipArrowRight", false));

        // Legacy pane tabs
        out.add(renderBgTab());
        out.add(renderButtonTabUp());
        out.add(renderButtonTabRightUp());
        out.add(renderMiniTab("tab-left-up", false, true));
        out.add(renderMiniTab("tab-left-checked", true, true));
        out.add(renderMiniTab("tab-center-up", false, false));
        out.add(renderMiniTab("tab-center-checked", true, false));
        out.add(renderMiniTab("tab-straight", true, false));

        // Buttons (default / left / center / right / square)
        out.add(transparent("button-blank", 17, 17, "0, 0, 0, 0", "5, 5, 0, 2"));
        out.add(transparent("button-default-blank", 17, 17, "5, 5, 5, 5", "5, 5, 0, 2"));
        out.add(rect9("button-glow", 21, 21, SkinPalette.withAlpha(p.accentSetup, 70), p.accentCyan, 6, "10, 9, 10, 9", "8, 7, 8, 7"));
        renderButtonGroup(out, "default", true, true, "5, 5, 5, 5", "5, 5, 0, 2", 4.5);
        renderButtonGroup(out, "left", true, false, "5, 9, 5, 5", "5, 5, 0, 2", 4.5);
        renderButtonGroup(out, "center", false, false, "5, 9, 5, 5", "5, 5, 0, 2", 0.0);
        renderButtonGroup(out, "right", false, true, "9, 5, 5, 5", "6, 5, 0, 2", 4.5);
        renderSquareButtons(out);

        // Keyframe buttons
        renderKeyButtons(out, "key");
        renderKeyButtons(out, "keyLeft");

        // Window titlebar controls
        renderWindowButtons(out);

        // Dopesheet frame button
        out.add(renderTimelineFrameButton("button-timelineFrame-up", p.btnUp, p.borderDefault));
        out.add(renderTimelineFrameButton("button-timelineFrame-over", p.btnOver, p.borderHover));
        out.add(renderTimelineFrameButton("button-timelineFrame-down", p.btnDown, p.accentSetup));

        // Text fields & cursor
        out.add(solid("textField-cursor", 3, 5, p.accentCyan, "1, 1, 2, 2", null, null));
        out.add(rect9("textField-round", 21, 21, p.bgInput, p.borderDefault, 5, "5, 5, 5, 5", "-1, -1, 0, 2"));
        out.add(rect9("textField-round-error", 21, 21, p.bgInput, p.accentRed, 5, "5, 5, 5, 5", "-1, -1, 0, 2"));
        out.add(rect9Stroke("textField-round-focus", 21, 21, p.bgInput, p.borderFocus, 1.4f, 5, "8, 8, 9, 8", "5, 5, 0, 2"));
        out.add(renderTextFieldJoin("textField-round-left", true, false, false));
        out.add(renderTextFieldJoin("textField-round-left-focus", true, true, false));
        out.add(renderTextFieldJoin("textField-round-left-open", true, false, false));
        out.add(renderTextFieldJoin("textField-round-left-open-focus", true, true, false));
        out.add(renderTextFieldJoin("textField-round-right", false, false, true));
        out.add(renderTextFieldJoin("textField-round-right-focus", false, true, true));
        out.add(rect9("textField-square", 13, 21, p.bgInput, p.borderDefault, 3.5, "4, 6, 5, 5", "4, 6, 0, 2"));
        out.add(rect9Stroke("textField-square-focus", 13, 21, p.bgInput, p.borderFocus, 1.35f, 3.5, "4, 6, 5, 5", "4, 6, 0, 2"));

        // SelectBoxes (dark flat dropdowns, NO loud cyan fill)
        out.add(renderSelectBox("selectBox-closed", p.bgHeader, p.borderControl, p.iconPrimary, "7, 17, 0, 2"));
        out.add(renderSelectBox("selectBox-over", p.bgElevated, p.borderHover, p.iconBright, "7, 17, 0, 2"));
        out.add(renderSelectBox("selectBox-open", p.bgHeader, p.borderFocus, p.accentCyan, "7, 17, 0, 2"));
        out.add(renderPopover("selectBox-list", 20, 21, "6, 13, 5, 13", "6, 13, 6, 14"));

        out.add(renderIconSelectBox("iconSelectBox-blank", false, null, null, p.iconPrimary, "6, 18, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBox-closed", true, p.bgHeader, p.borderControl, p.iconPrimary, "6, 17, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBox-over", true, p.bgElevated, p.borderHover, p.iconBright, "6, 17, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBox-open", true, p.bgHeader, p.borderFocus, p.accentCyan, "6, 17, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBox-disabled", true, p.btnDisabled, p.borderSubtle, p.iconDisabled, "6, 17, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBoxDark-over", true, p.btnOver, p.borderHover, p.iconBright, "6, 18, 0, 2"));
        out.add(renderIconSelectBox("iconSelectBoxDark-open", true, p.btnChecked, p.borderFocus, p.accentCyan, "6, 18, 0, 2"));

        // Checkboxes & Radio
        out.add(renderCheckbox("checkbox-off", false, false, false));
        out.add(renderCheckbox("checkbox-on", true, false, false));
        out.add(renderCheckbox("checkbox-offDisabled", false, true, false));
        out.add(renderCheckbox("checkbox-onDisabled", true, true, false));
        out.add(renderCheckbox("checkboxLight-off", false, false, true));
        out.add(renderCheckbox("checkboxLight-on", true, false, true));
        out.add(renderRadio("radio-off", false, false));
        out.add(renderRadio("radio-on", true, false));
        out.add(renderRadio("radio-over", false, true));

        // Sliders & Zoom
        out.add(renderSliderTrackBg("slider-horiz-tall-bg", 31, 23, "4, 6, 9, 9", "0, 1, -1, -1", false));
        out.add(renderSliderFill("slider-horiz-tall-knobBefore", 8, 23, p.accentSetup, "3, 3, 9, 9", "0, 1, -1, -1"));
        out.add(renderSliderNoTrackBg("slider-horiz-notrack-bg", 30, 23, 3.0, "6, 6, 7, 7", "1, 2, -1, -1"));
        out.add(renderSliderNoTrackBg("slider-horiz-notrack-round-bg", 31, 23, 5.0, "7, 6, 9, 9", "3, 2, -1, -1"));
        out.add(renderSliderNoTrackFill("slider-horiz-notrack-knobBefore", 6, 19));
        out.add(renderSliderHandle("slider-horiz-tall-handle", 6, 17));
        out.add(renderProgressBg("slider-progress-bg", 30, 11));
        out.add(renderProgressFill("slider-progress-knobBefore", 12, 11, false));
        out.add(renderProgressFill("slider-progress-knobBefore-fade", 13, 11, true));
        out.add(renderZoomBgVertical());
        out.add(renderZoomBgHoriz());
        out.add(renderZoomHandle());

        // Scrollbars & fades
        out.add(renderScrollHandleH("scrollpane-horiz-handle", 30, 12, 5, 2.5, "4, 25, 7, 4"));
        out.add(renderScrollHandleH("scrollpane-horiz-handle-small", 11, 12, 4, 2.0, "4, 4, 7, 4"));
        out.add(renderScrollHandleH("scrollpane-horiz-handleWide", 30, 18, 7, 3.5, "5, 24, 13, 4"));
        out.add(renderScrollHandleH("scrollpane-roundHoriz-handle", 30, 12, 5, 2.5, "4, 25, 7, 4"));
        out.add(renderScrollHandleV("scrollpane-vert-handle", 12, 30, 5, 2.5, "7, 4, 25, 4"));
        out.add(renderScrollHandleV("scrollpane-vert-handle-small", 12, 11, 4, 2.0, "7, 4, 4, 4"));
        out.add(renderScrollHandleV("scrollpane-vert-handleWide", 14, 31, 7, 3.5, "9, 4, 25, 5"));
        out.add(renderScrollHandleV("scrollpane-roundVert-handle", 12, 30, 5, 2.5, "7, 4, 25, 4"));
        out.add(renderFadeV("scrollpane-horiz-fade", 44, 3, new Color(14, 16, 20, 120), new Color(14, 16, 20, 0), null));
        out.add(renderFadeV("scrollpane-horiz-fade2", 11, 3, new Color(14, 16, 20, 110), new Color(14, 16, 20, 0), "0, 0, 0, 3"));
        out.add(renderFadeV("scrollpane-horiz-fadeLight", 11, 3, new Color(255, 255, 255, 18), new Color(255, 255, 255, 0), "0, 0, 0, 3"));
        out.add(renderFadeV("scrollpane-horiz-fadeDark", 11, 3, new Color(10, 12, 16, 130), new Color(10, 12, 16, 0), "0, 0, 0, 3"));
        out.add(renderFadeV("scrollpane-horiz-fadeDarkLarge", 1, 31, new Color(10, 12, 16, 140), new Color(10, 12, 16, 0), null));
        out.add(renderFadeH("scrollpane-vert-fadeDark", 3, 11, new Color(10, 12, 16, 130), new Color(10, 12, 16, 0), "0, 3, 0, 0"));
        out.add(renderFadeH("scrollpane-vert-fadeLight", 3, 11, new Color(255, 255, 255, 18), new Color(255, 255, 255, 0), "0, 3, 0, 0"));

        // Tree chrome
        out.add(renderTreeBg());
        out.add(renderFadeV("tree-bgScrollFade", 44, 3, new Color(18, 21, 27, 150), new Color(18, 21, 27, 0), null));
        out.add(renderTreePlus());
        out.add(renderTreeMinus());
        out.add(renderTreeToggleArrow("tree-collapse", true));
        out.add(renderTreeToggleArrow("tree-expand", false));
        out.add(renderTreeDrag());
        out.add(renderTreeSeparator("tree-separator-left", true));
        out.add(renderTreeSeparator("tree-separator-right", false));

        // Dopesheet & Graph handle sprites
        renderDopesheetSprites(out);
        renderGraphHandles(out);

        // RigFlow Logo + subtle Glow + Rotated labels (kept for compatibility)
        out.add(renderLogo(false));
        out.add(renderLogo(true));
        out.add(renderVerticalLabel("label-tools", "TOOLS", 8, 29, "0, 17, 8, 65"));
        out.add(renderVerticalLabel("label-transform", "TRANSFORM", 8, 59, "0, 3, 8, 65"));
        out.add(renderVerticalLabel("label-axes", "AXES", 8, 28, "0, 20, 8, 65"));
        out.add(renderVerticalLabel("label-compensate", "COMPENSATE", 10, 65, null));
        out.add(renderVerticalLabel("label-options", "OPTIONS", 10, 43, "0, 11, 10, 65"));
        out.add(renderVerticalLabel("label-skinning", "SKINNING", 10, 46, "0, 9, 10, 65"));

        // === EXTENSIBLE SEMANTIC REGIONS ===
        renderModernExtensionRegions(out);

        return out;
    }

    private GeneratedRegion renderBgEditor() {
        // 15x49: split 6, 6, 40, 6; pad 2, 2, 0, 2
        // Top 40px: dark header (#111318) with 1px outer border and bottom hairline;
        // Row 40..42: transparent middle with 1px left/right border;
        // Row 43..48: bottom frame with 1px bottom border.
        int w = 15, h = 49;
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgHeader);
            g.fillRect(0, 0, w, HEADER_HEIGHT - 1);
            g.setColor(p.borderDefault);
            // Outer 1px border
            g.fillRect(0, 0, w, 1);
            g.fillRect(0, h - 1, w, 1);
            g.fillRect(0, 0, 1, h);
            g.fillRect(w - 1, 0, 1, h);
            // Header bottom hairline at y = HEADER_HEIGHT - 1
            g.fillRect(0, HEADER_HEIGHT - 1, w, 1);
        });
        return new GeneratedRegion("bg-editor", img, "6, 6, 40, 6", "2, 2, 0, 2", null);
    }

    private GeneratedRegion renderBgDim() {
        // 15x48: split 6, 6, 39, 6 — full-rect dim scrim preserving split geometry
        BufferedImage img = VectorCanvas.renderScaled(15, 48, 1, g -> {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 15, 48);
        });
        return new GeneratedRegion("bg-dim", img, "6, 6, 39, 6", null, null);
    }

    private GeneratedRegion renderBgDialog() {
        // 55x103, split: 27, 27, 42, 60, pad: 14, 13, 41, 14
        int w = 55, h = 103;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            // Card lies at x=[8..46] (padLeft=14 covers 8+6px inner pad), y=[6..92]
            double cx = 8, cy = 6, cw = 39, ch = 86;
            VectorCanvas.softShadow(g, cx, cy, cw, ch, 10, 7, 130);
            VectorCanvas.fillRounded(g, cx, cy, cw, ch, 10, 10, 10, 10, p.bgModal);
            // Footer band (y=44..92 inside bottomSplit=60, aligns cleanly with buttonTable height 45 + pad 14 = 59)
            java.awt.Shape oldClip = g.getClip();
            g.clip(VectorCanvas.roundedRectPath(cx, cy, cw, ch, 10, 10, 10, 10));
            g.setColor(p.bgModalFooter);
            g.fillRect(0, 44, w, 50);
            g.setColor(p.borderDefault);
            g.fill(new Rectangle2D.Double(cx, 41, cw, 1));
            g.fill(new Rectangle2D.Double(cx, 44, cw, 1));
            g.setClip(oldClip);
            VectorCanvas.fillStrokeRounded(g, cx, cy, cw, ch, 10, null, p.borderControl, 1.0f);
        });
        return new GeneratedRegion("bg-dialog", img, "27, 27, 42, 60", "14, 13, 41, 14", null);
    }

    private GeneratedRegion renderPaneContentSurface() {
        BufferedImage img = VectorCanvas.renderScaled(9, 9, 1, g -> {
            g.setColor(p.bgSurface);
            g.fillRect(0, 0, 9, 9);
            g.setColor(p.borderDefault);
            g.fillRect(0, 0, 9, 1);
        });
        return new GeneratedRegion("bg-paneContent", img, "1, 1, 2, 1", "0, 0, 1, 0", null);
    }

    private GeneratedRegion renderBgNoButtons() {
        int w = 55, h = 69;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double cx = 8, cy = 6, cw = 39, ch = 52;
            VectorCanvas.softShadow(g, cx, cy, cw, ch, 10, 7, 130);
            VectorCanvas.fillRounded(g, cx, cy, cw, ch, 10, 10, 10, 10, p.bgModal);
            java.awt.Shape oldClip = g.getClip();
            g.clip(VectorCanvas.roundedRectPath(cx, cy, cw, ch, 10, 10, 10, 10));
            g.setColor(p.borderDefault);
            g.fill(new Rectangle2D.Double(cx, 41, cw, 1));
            g.setClip(oldClip);
            VectorCanvas.fillStrokeRounded(g, cx, cy, cw, ch, 10, null, p.borderControl, 1.0f);
        });
        return new GeneratedRegion("bg-noButtons", img, "27, 27, 42, 26", "18, 17, 46, 18", null);
    }

    private GeneratedRegion renderBgDialogRight() {
        int w = 20, h = 37;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double cx = 0, cy = 5, cw = 13, ch = 22;
            VectorCanvas.softShadow(g, cx - 4, cy, cw + 4, ch, 8, 5, 110);
            VectorCanvas.fillStrokeRounded(g, cx, cy, cw, ch, 0, 8, 8, 0, p.bgModalFooter, p.borderControl, 1.0f);
        });
        return new GeneratedRegion("bg-dialogRight", img, "1, 18, 17, 19", "0, 13, 12, 14", null);
    }

    private GeneratedRegion renderBgPaneInnerLeft() {
        BufferedImage img = VectorCanvas.renderScaled(10, 7, 1, g -> {
            g.setColor(p.bgTree);
            g.fillRect(0, 0, 10, 7);
            g.setColor(p.borderDefault);
            g.fillRect(0, 0, 1, 7);
            g.fillRect(0, 0, 10, 1);
            g.fillRect(0, 6, 10, 1);
        });
        return new GeneratedRegion("bg-paneInnerLeft", img, "4, 5, 3, 3", null, null);
    }

    private GeneratedRegion renderBgPaneDrop() {
        BufferedImage img = VectorCanvas.render(30, 30, g -> {
            VectorCanvas.fillStrokeRounded(g, 1, 1, 28, 28, 6, SkinPalette.withAlpha(p.accentSetup, 52), p.accentCyan, 2.0f);
        });
        return new GeneratedRegion("bg-paneDrop", img, "13, 13, 13, 13", null, null);
    }

    private GeneratedRegion renderPopover(String name, int w, int h, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.softShadow(g, 2, 2, w - 4, h - 4, 7, 3, 95);
            VectorCanvas.fillStrokeRounded(g, 2, 2, w - 4, h - 4, 7, p.bgModal, p.borderControl, 1.0f);
        });
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion renderTooltipArrow(String name, boolean leftArrow) {
        int w = 24, h = 24;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double ty = 0.5, by = h - 0.5, r = 5.0, cy = h * 0.5;
            GeneralPath bubble = new GeneralPath();
            if (leftArrow) {
                double ax = 1.0, bx = 7.5, rx = w - 0.5;
                bubble.moveTo(bx, cy - 4.2);
                bubble.lineTo(bx, ty + r);
                bubble.quadTo(bx, ty, bx + r, ty);
                bubble.lineTo(rx - r, ty);
                bubble.quadTo(rx, ty, rx, ty + r);
                bubble.lineTo(rx, by - r);
                bubble.quadTo(rx, by, rx - r, by);
                bubble.lineTo(bx + r, by);
                bubble.quadTo(bx, by, bx, by - r);
                bubble.lineTo(bx, cy + 4.2);
                bubble.lineTo(ax, cy);
                bubble.closePath();
            } else {
                double lx = 0.5, bx = w - 7.5, ax = w - 1.0;
                bubble.moveTo(bx, cy - 4.2);
                bubble.lineTo(ax, cy);
                bubble.lineTo(bx, cy + 4.2);
                bubble.lineTo(bx, by - r);
                bubble.quadTo(bx, by, bx - r, by);
                bubble.lineTo(lx + r, by);
                bubble.quadTo(lx, by, lx, by - r);
                bubble.lineTo(lx, ty + r);
                bubble.quadTo(lx, ty, lx + r, ty);
                bubble.lineTo(bx - r, ty);
                bubble.quadTo(bx, ty, bx, ty + r);
                bubble.closePath();
            }
            g.setColor(p.bgTooltip);
            g.fill(bubble);
            g.setColor(p.borderHover);
            g.setStroke(VectorCanvas.stroke(1.0f));
            g.draw(bubble);
        });
        String split = leftArrow ? "13, 6, 0, 24" : "6, 13, 0, 24";
        String pad = leftArrow ? "15, 9, 6, 5" : "9, 15, 6, 5";
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion renderBgTab() {
        BufferedImage img = VectorCanvas.render(23, 21, g -> {
            VectorCanvas.fillRounded(g, 0, 0, 23, 21, 6, 6, 0, 0, p.bgSurface);
            g.setColor(p.borderDefault);
            g.setStroke(VectorCanvas.stroke(1.0f));
            g.draw(VectorCanvas.roundedRectPath(0.5, 0.5, 22, 21, 5.5, 5.5, 0, 0));
            // 2px crisp blue top accent on active tab
            g.setColor(p.accentSetup);
            g.fill(new Rectangle2D.Double(4, 0, 15, 2));
        });
        return new GeneratedRegion("bg-tab", img, "5, 5, 5, 0", "6, 6, 5, 3", null);
    }

    private GeneratedRegion renderButtonTabUp() {
        BufferedImage img = VectorCanvas.render(23, 21, g -> {
            VectorCanvas.fillRounded(g, 0, 1, 23, 20, 5, 5, 0, 0, p.bgHeader);
            g.setColor(p.borderSubtle);
            g.fill(new Rectangle2D.Double(0, 20, 23, 1));
        });
        return new GeneratedRegion("button-tab-up", img, "5, 5, 5, 6", "-1, -1, 4, 4", null);
    }

    private GeneratedRegion renderButtonTabRightUp() {
        BufferedImage img = VectorCanvas.render(20, 21, g -> {
            VectorCanvas.fillRounded(g, 0, 1, 19, 20, 0, 5, 0, 0, p.bgHeader);
            g.setColor(p.borderSubtle);
            g.fill(new Rectangle2D.Double(0, 20, 20, 1));
        });
        return new GeneratedRegion("button-tabRight-up", img, "5, 1, 1, 5", null, null);
    }

    private GeneratedRegion renderMiniTab(String name, boolean checked, boolean leftRound) {
        int w = leftRound ? 16 : 21, h = 14;
        if (name.equals("tab-straight")) w = 11;
        int fw = w;
        BufferedImage img = VectorCanvas.renderScaled(fw, h, 1, g -> {
            if (checked) {
                g.setColor(p.bgSurface);
                g.fillRect(0, 0, fw, h);
                g.setColor(p.accentSetup);
                g.fillRect(0, h - 2, fw, 2);
            } else {
                g.setColor(p.borderDefault);
                g.fillRect(0, h - 1, fw, 1);
            }
        });
        String split = leftRound ? "4, 9, 4, 7" : (name.equals("tab-straight") ? "4, 4, 4, 7" : "9, 9, 4, 7");
        String pad = leftRound ? "4, 10, 0, 2" : (name.equals("tab-straight") ? "4, 5, 0, 2" : "9, 10, 0, 2");
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private void renderButtonGroup(List<GeneratedRegion> out, String kind, boolean roundLeft, boolean roundRight,
                                   String split, String pad, double r) {
        String prefix = "button-" + kind + "-";
        double rL = roundLeft ? r : 0;
        double rR = roundRight ? r : 0;
        out.add(pillButton(prefix + "up", 17, 17, rL, rR, p.btnUp, p.borderDefault, roundRight, split, pad));
        out.add(pillButton(prefix + "over", 17, 17, rL, rR, p.btnOver, p.borderHover, roundRight, split, pad));
        out.add(pillButton(prefix + "down", 17, 17, rL, rR, p.btnDown, p.borderFocus, roundRight, split, pad));
        out.add(pillButton(prefix + "disabled", 17, 17, rL, rR, p.btnDisabled, p.borderSubtle, roundRight, split, pad));
        if (!kind.equals("center")) {
            out.add(pillButton(prefix + "checked", 17, 17, rL, rR, p.btnChecked, p.accentSetup, roundRight, split, pad));
        }
        if (kind.equals("default")) {
            out.add(pillButton(prefix + "flash", 17, 17, rL, rR, SkinPalette.hex("#451A03"), p.accentAmber, true, split, pad));
        }
    }

    private GeneratedRegion pillButton(String name, int w, int h, double rL, double rR,
                                       Color fill, Color border, boolean drawRightEdge, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillRounded(g, 0, 0, w, h, rL, rR, rR, rL, fill);
            g.setColor(border);
            g.setStroke(VectorCanvas.stroke(1.0f));
            if (drawRightEdge) {
                g.draw(VectorCanvas.roundedRectPath(0.5, 0.5, w - 1, h - 1,
                        Math.max(0, rL - 0.5), Math.max(0, rR - 0.5),
                        Math.max(0, rR - 0.5), Math.max(0, rL - 0.5)));
            } else {
                // Open right side with 1px divider
                g.draw(VectorCanvas.roundedRectPath(0.5, 0.5, w, h - 1,
                        Math.max(0, rL - 0.5), 0, 0, Math.max(0, rL - 0.5)));
                g.setColor(p.borderSubtle);
                g.fill(new Rectangle2D.Double(w - 1, 1, 1, h - 2));
            }
        });
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private void renderSquareButtons(List<GeneratedRegion> out) {
        String s = "1, 3, 1, 1", pd = "6, 6, 0, 2";
        out.add(rect9("button-square-up", 17, 17, p.btnUp, p.borderDefault, 2.5, s, pd));
        out.add(rect9("button-square-over", 17, 17, p.btnOver, p.borderHover, 2.5, s, pd));
        out.add(rect9("button-square-down", 17, 17, p.btnDown, p.borderFocus, 2.5, s, pd));
        out.add(rect9("button-square-disabled", 17, 17, p.btnDisabled, p.borderSubtle, 2.5, s, pd));
    }

    private void renderKeyButtons(List<GeneratedRegion> out, String kind) {
        boolean isLeft = kind.equals("keyLeft");
        double rL = isLeft ? 0.0 : 4.5;
        double rR = 4.5;
        String s = "10, 5, 4, 4", pd = "1, 1, 0, 0";
        out.add(pillButton("button-" + kind + "-disabled", 17, 17, rL, rR, p.btnDisabled, p.borderSubtle, true, s, pd));

        out.add(pillButton("button-" + kind + "None-up", 17, 17, rL, rR, p.btnUp, p.borderDefault, true, s, pd));
        out.add(pillButton("button-" + kind + "None-over", 17, 17, rL, rR, p.btnOver, p.borderHover, true, s, pd));
        out.add(pillButton("button-" + kind + "None-down", 17, 17, rL, rR, p.btnDown, p.borderFocus, true, s, pd));

        Color setFill = SkinPalette.hex("#143B27");
        Color setOver = SkinPalette.hex("#1A4D33");
        Color setDown = SkinPalette.hex("#226141");
        out.add(pillButton("button-" + kind + "Set-up", 17, 17, rL, rR, setFill, p.accentGreen, true, s, pd));
        out.add(pillButton("button-" + kind + "Set-over", 17, 17, rL, rR, setOver, p.accentGreen, true, s, pd));
        out.add(pillButton("button-" + kind + "Set-down", 17, 17, rL, rR, setDown, p.accentGreen, true, s, pd));

        Color editFill = SkinPalette.hex("#4C220D");
        Color editOver = SkinPalette.hex("#612C12");
        Color editDown = SkinPalette.hex("#783717");
        out.add(pillButton("button-" + kind + "Edit-up", 17, 17, rL, rR, editFill, p.accentAnimate, true, s, pd));
        out.add(pillButton("button-" + kind + "Edit-over", 17, 17, rL, rR, editOver, p.accentAnimate, true, s, pd));
        out.add(pillButton("button-" + kind + "Edit-down", 17, 17, rL, rR, editDown, p.accentAnimate, true, s, pd));
    }

    private void renderWindowButtons(List<GeneratedRegion> out) {
        Color overBg = new Color(255, 255, 255, 23);
        Color downBg = new Color(255, 255, 255, 41);
        Color restFg = SkinPalette.withAlpha(p.iconPrimary, 204);
        Color closeOver = SkinPalette.hex("#E11D48");
        Color closeDown = SkinPalette.hex("#BE123C");

        out.add(windowBtn("button-minimize-up", 32, 26, null, restFg, "min"));
        out.add(windowBtn("button-minimize-over", 32, 26, overBg, Color.WHITE, "min"));
        out.add(windowBtn("button-minimize-down", 32, 26, downBg, Color.WHITE, "min"));

        out.add(windowBtn("button-maximize-up", 32, 26, null, restFg, "max"));
        out.add(windowBtn("button-maximize-over", 32, 26, overBg, Color.WHITE, "max"));
        out.add(windowBtn("button-maximize-down", 32, 26, downBg, Color.WHITE, "max"));

        out.add(windowBtn("button-full-up", 32, 26, null, restFg, "full"));
        out.add(windowBtn("button-full-over", 32, 26, overBg, Color.WHITE, "full"));
        out.add(windowBtn("button-full-down", 32, 26, downBg, Color.WHITE, "full"));

        out.add(windowBtn("button-close-up", 40, 26, null, restFg, "close"));
        out.add(windowBtn("button-close-over", 40, 26, closeOver, Color.WHITE, "close"));
        out.add(windowBtn("button-close-down", 40, 26, closeDown, Color.WHITE, "close"));
    }

    private GeneratedRegion windowBtn(String name, int w, int h, Color bg, Color fg, String kind) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            if (bg != null) {
                VectorCanvas.fillRounded(g, 2, 1, w - 4, h - 2, 4, 4, 4, 4, bg);
            }
            double cx = w * 0.5, cy = h * 0.5;
            g.setColor(fg);
            g.setStroke(VectorCanvas.stroke(1.25f));
            switch (kind) {
                case "min" -> g.draw(new Line2D.Double(cx - 4.5, cy + 2.0, cx + 4.5, cy + 2.0));
                case "max" -> g.draw(new Rectangle2D.Double(cx - 4.2, cy - 4.2, 8.4, 8.4));
                case "full" -> {
                    double r = 4.2, l = 2.6;
                    g.draw(new Line2D.Double(cx - r, cy - r + l, cx - r, cy - r));
                    g.draw(new Line2D.Double(cx - r, cy - r, cx - r + l, cy - r));
                    g.draw(new Line2D.Double(cx + r - l, cy - r, cx + r, cy - r));
                    g.draw(new Line2D.Double(cx + r, cy - r, cx + r, cy - r + l));
                    g.draw(new Line2D.Double(cx - r, cy + r - l, cx - r, cy + r));
                    g.draw(new Line2D.Double(cx - r, cy + r, cx - r + l, cy + r));
                    g.draw(new Line2D.Double(cx + r - l, cy + r, cx + r, cy + r));
                    g.draw(new Line2D.Double(cx + r, cy + r, cx + r, cy + r - l));
                }
                case "close" -> VectorCanvas.drawCross(g, cx, cy, 4.0, 1.35f, fg);
            }
        });
        return new GeneratedRegion(name, img, null, null, null);
    }

    private GeneratedRegion renderTimelineFrameButton(String name, Color fill, Color border) {
        BufferedImage img = VectorCanvas.render(21, 13, g -> {
            VectorCanvas.fillStrokeRounded(g, 0, 0, 21, 13, 3.0, fill, border, 1.0f);
            g.setColor(p.borderHover);
            g.setStroke(VectorCanvas.stroke(1.0f));
            g.draw(new Line2D.Double(10.5, 3, 10.5, 10));
        });
        return new GeneratedRegion(name, img, null, null, null);
    }

    private GeneratedRegion renderTextFieldJoin(String name, boolean leftRound, boolean focus, boolean rightRound) {
        String s = leftRound ? (focus ? "7, 4, 9, 8" : "5, 4, 5, 5") : (focus ? "5, 7, 7, 7" : "4, 5, 5, 5");
        String pd = leftRound ? "6, 4, 0, 2" : "4, 6, 0, 2";
        double rL = leftRound ? 5.0 : 0.0;
        double rR = rightRound ? 5.0 : 0.0;
        BufferedImage img = VectorCanvas.render(21, 21, g -> {
            Color border = focus ? p.borderFocus : p.borderDefault;
            float sw = focus ? 1.4f : 1.0f;
            VectorCanvas.fillStrokeRounded(g, 0, 0, 21, 21, rL, rR, rR, rL, p.bgInput, border, sw);
        });
        return new GeneratedRegion(name, img, s, pd, null);
    }

    private GeneratedRegion renderSelectBox(String name, Color fill, Color border, Color chevronColor, String pad) {
        BufferedImage img = VectorCanvas.render(28, 21, g -> {
            VectorCanvas.fillStrokeRounded(g, 0, 0, 28, 21, 5.0, fill, border, 1.0f);
            g.setColor(p.borderSubtle);
            g.draw(new Line2D.Double(11.5, 3, 11.5, 18));
            VectorCanvas.drawChevronDown(g, 19.5, 10.5, 3.0, 1.4f, chevronColor);
        });
        return new GeneratedRegion(name, img, "6, 17, 5, 10", pad, null);
    }

    private GeneratedRegion renderIconSelectBox(String name, boolean hasBox, Color fill, Color border, Color chevronColor, String pad) {
        BufferedImage img = VectorCanvas.render(28, 21, g -> {
            if (hasBox) {
                VectorCanvas.fillStrokeRounded(g, 0, 0, 28, 21, 5.0, fill, border, 1.0f);
            }
            VectorCanvas.drawChevronDown(g, 20.5, 10.5, 2.8, 1.35f, chevronColor);
        });
        return new GeneratedRegion(name, img, "6, 17, 5, 10", pad, null);
    }

    private GeneratedRegion renderCheckbox(String name, boolean checked, boolean disabled, boolean light) {
        BufferedImage img = VectorCanvas.render(16, 16, g -> {
            Color fill = checked ? (disabled ? SkinPalette.withAlpha(p.accentSetup, 95) : p.accentSetup)
                    : (disabled ? p.btnDisabled : p.bgInput);
            Color border = checked ? (disabled ? SkinPalette.withAlpha(p.accentSetup, 110) : p.accentSetup)
                    : (light ? p.iconPrimary : (disabled ? p.borderSubtle : p.borderHover));
            VectorCanvas.fillStrokeRounded(g, 1, 1, 14, 14, 4.0, fill, border, 1.25f);
            if (checked) {
                VectorCanvas.drawCheck(g, 8, 8, 4.4, 1.85f, disabled ? p.iconDisabled : Color.WHITE);
            }
        });
        return new GeneratedRegion(name, img, null, null, "0, 0, 19, 18");
    }

    private GeneratedRegion renderRadio(String name, boolean checked, boolean over) {
        int w = checked || over ? 16 : 14;
        int h = checked || over ? 16 : 15;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double cx = w * 0.5, cy = h * 0.5, r = 6.2;
            Color fill = checked ? p.accentSetup : (over ? p.bgElevated : p.bgInput);
            Color border = checked ? p.accentSetup : (over ? p.borderHover : p.borderControl);
            VectorCanvas.drawCircle(g, cx, cy, r, fill, border, 1.25f);
            if (checked) {
                VectorCanvas.drawCircle(g, cx, cy, 2.6, Color.WHITE, null, 0);
            }
        });
        return new GeneratedRegion(name, img, null, null, "0, 0, 19, 17");
    }

    private GeneratedRegion renderSliderTrackBg(String name, int w, int h, String split, String pad, boolean flat) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double ty = (h - 5.0) * 0.5;
            VectorCanvas.fillStrokeRounded(g, 0, ty, w, 5.0, 2.5, p.bgInput, p.borderControl, 1.0f);
        });
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion renderSliderFill(String name, int w, int h, Color fill, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double ty = (h - 5.0) * 0.5;
            VectorCanvas.fillRounded(g, 0, ty, w, 5.0, 2.5, 2.5, 2.5, 2.5, fill);
        });
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion renderSliderNoTrackBg(String name, int w, int h, double r, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillStrokeRounded(g, 0, 2, w, h - 4, r, p.bgInput, p.borderDefault, 1.0f);
        });
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion renderSliderNoTrackFill(String name, int w, int h) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillRounded(g, 0, 2, w, h - 4, 2.5, 0, 0, 2.5, SkinPalette.withAlpha(p.accentSetup, 200));
        });
        return new GeneratedRegion(name, img, "5, 0, 9, 9", null, null);
    }

    private GeneratedRegion renderSliderHandle(String name, int w, int h) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillStrokeRounded(g, 0.5, 1.5, w - 1, h - 3, 2.5, Color.WHITE, p.borderControl, 0.8f);
        });
        return new GeneratedRegion(name, img, "0, 6, 8, 8", null, null);
    }

    private GeneratedRegion renderProgressBg(String name, int w, int h) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillStrokeRounded(g, 0, 3, w, 5, 2.5, p.bgInput, p.borderControl, 1.0f);
        });
        return new GeneratedRegion(name, img, "3, 3, 0, 11", "0, 0, -1, -1", null);
    }

    private GeneratedRegion renderProgressFill(String name, int w, int h, boolean fade) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            if (fade) {
                g.setPaint(new GradientPaint(0, 0, p.accentSetup, w, 0, SkinPalette.withAlpha(p.accentCyan, 40)));
                g.fill(VectorCanvas.roundedRectPath(0, 3.5, w, 4, 2, 2, 2, 2));
            } else {
                VectorCanvas.fillRounded(g, 0, 3.5, w, 4, 2, 2, 2, 2, p.accentSetup);
            }
        });
        return new GeneratedRegion(name, img, fade ? "6, 6, 0, 11" : "2, 2, 0, 11", "0, 0, -1, -1", null);
    }

    private GeneratedRegion renderZoomBgVertical() {
        BufferedImage img = VectorCanvas.render(19, 94, g -> {
            VectorCanvas.fillStrokeRounded(g, 1, 1, 17, 92, 8.0, p.bgSurface, p.borderDefault, 1.0f);
            g.setColor(p.borderControl);
            g.setStroke(VectorCanvas.stroke(1.5f));
            g.draw(new Line2D.Double(9.5, 16, 9.5, 78));
            // Subtle + / - marks
            VectorCanvas.drawPlus(g, 9.5, 9.0, 2.3, 1.2f, p.iconMuted);
            g.setColor(p.iconMuted);
            g.draw(new Line2D.Double(7.2, 85.0, 11.8, 85.0));
        });
        return new GeneratedRegion("zoom-bg", img, "0, 0, 0, 0", "-1, -1, 9, 4", null);
    }

    private GeneratedRegion renderZoomBgHoriz() {
        BufferedImage img = VectorCanvas.render(42, 13, g -> {
            VectorCanvas.fillStrokeRounded(g, 4, 4.5, 34, 4, 2.0, p.bgInput, p.borderDefault, 1.0f);
        });
        return new GeneratedRegion("zoom-horiz-bg", img, "20, 20, 0, 13", "15, 15, -1, -1", null);
    }

    private GeneratedRegion renderZoomHandle() {
        BufferedImage img = VectorCanvas.render(11, 11, g -> {
            VectorCanvas.drawCircle(g, 5.5, 5.5, 4.3, p.accentCyan, p.bgBase, 1.0f);
            VectorCanvas.drawCircle(g, 5.5, 5.5, 1.6, Color.WHITE, null, 0);
        });
        return new GeneratedRegion("zoom-handle", img, null, null, null);
    }

    private GeneratedRegion renderScrollHandleH(String name, int w, int h, int barH, double r, String split) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double y = (h - barH) * 0.5;
            VectorCanvas.fillRounded(g, 2, y, w - 4, barH, r, r, r, r, new Color(148, 163, 184, 90));
        });
        return new GeneratedRegion(name, img, split, null, null);
    }

    private GeneratedRegion renderScrollHandleV(String name, int w, int h, int barW, double r, String split) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double x = (w - barW) * 0.5;
            VectorCanvas.fillRounded(g, x, 2, barW, h - 4, r, r, r, r, new Color(148, 163, 184, 90));
        });
        return new GeneratedRegion(name, img, split, null, null);
    }

    private GeneratedRegion renderFadeV(String name, int w, int h, Color top, Color bottom, String split) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 2, g -> {
            g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
            g.fillRect(0, 0, w, h);
        });
        return new GeneratedRegion(name, img, split, null, null);
    }

    private GeneratedRegion renderFadeH(String name, int w, int h, Color left, Color right, String split) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 2, g -> {
            g.setPaint(new GradientPaint(0, 0, left, w, 0, right));
            g.fillRect(0, 0, w, h);
        });
        return new GeneratedRegion(name, img, split, null, null);
    }

    private GeneratedRegion renderTreeBg() {
        int w = 16, h = 16;
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgTree);
            g.fillRect(0, 0, w, h);
            g.setColor(p.borderSubtle);
            g.fillRect(0, 0, w, 1);
        });
        return new GeneratedRegion("tree-bg", img, "4, 4, 2, 2", "0, 0, 1, 0", null);
    }

    private GeneratedRegion renderTreePlus() {
        BufferedImage img = VectorCanvas.render(7, 8, g -> {
            VectorCanvas.drawChevronRight(g, 3.6, 4.0, 2.3, 1.35f, Color.WHITE);
        });
        return new GeneratedRegion("tree-plus", img, null, null, "1, 0, 8, 8");
    }

    private GeneratedRegion renderTreeMinus() {
        BufferedImage img = VectorCanvas.render(8, 6, g -> {
            VectorCanvas.drawChevronDown(g, 4.0, 3.0, 2.3, 1.35f, Color.WHITE);
        });
        return new GeneratedRegion("tree-minus", img, null, null, null);
    }

    private GeneratedRegion renderTreeToggleArrow(String name, boolean up) {
        BufferedImage img = VectorCanvas.render(16, 18, g -> {
            g.setColor(p.iconMuted);
            g.setStroke(VectorCanvas.stroke(1.4f));
            GeneralPath path = new GeneralPath();
            if (up) {
                path.moveTo(4, 11);
                path.lineTo(8, 7);
                path.lineTo(12, 11);
            } else {
                path.moveTo(4, 7);
                path.lineTo(8, 11);
                path.lineTo(12, 7);
            }
            g.draw(path);
        });
        return new GeneratedRegion(name, img, null, null, "7, 5, 28, 36");
    }

    private GeneratedRegion renderTreeDrag() {
        BufferedImage img = VectorCanvas.render(9, 14, g -> {
            for (int row = 0; row < 3; row++) {
                double y = 3.5 + row * 3.5;
                VectorCanvas.drawCircle(g, 2.8, y, 0.9, p.iconMuted, null, 0);
                VectorCanvas.drawCircle(g, 6.2, y, 0.9, p.iconMuted, null, 0);
            }
        });
        return new GeneratedRegion("tree-drag", img, null, null, null);
    }

    private GeneratedRegion renderTreeSeparator(String name, boolean left) {
        BufferedImage img = VectorCanvas.renderScaled(6, 6, 1, g -> {
            g.setColor(p.borderSubtle);
            g.fillRect(0, 0, 6, 6);
        });
        return new GeneratedRegion(name, img, left ? "4, 1, 0, 6" : "1, 4, 0, 6", null, null);
    }

    private void renderDopesheetSprites(List<GeneratedRegion> out) {
        out.add(renderFadeH("dopesheet-fade", 8, 3, new Color(17, 19, 24, 180), new Color(17, 19, 24, 0), null));
        out.add(renderFadeH("dopesheet-timelineFade", 15, 3, new Color(17, 19, 24, 210), new Color(17, 19, 24, 0), null));

        // Playhead arrow handle
        out.add(new GeneratedRegion("dopesheet-frameArrow", VectorCanvas.render(11, 6, g -> {
            GeneralPath pth = new GeneralPath();
            pth.moveTo(1.0, 0.0);
            pth.lineTo(10.0, 0.0);
            pth.lineTo(10.0, 2.0);
            pth.lineTo(5.5, 5.8);
            pth.lineTo(1.0, 2.0);
            pth.closePath();
            g.setColor(p.accentCyan);
            g.fill(pth);
        }), null, null, null));

        // Keyframe outline (hollow 1px white frame so keyTypeDrawables underneath are never occluded)
        out.add(new GeneratedRegion("dopesheet-key", VectorCanvas.renderScaled(5, 5, 1, g -> {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 5, 1);
            g.fillRect(0, 4, 5, 1);
            g.fillRect(0, 1, 1, 3);
            g.fillRect(4, 1, 1, 3);
        }), "1, 1, 1, 1", null, null));

        out.add(new GeneratedRegion("dopesheet-keySmall", VectorCanvas.renderScaled(5, 5, 1, g -> {
            g.setColor(Color.WHITE);
            g.fillRect(1, 0, 3, 1);
            g.fillRect(1, 4, 3, 1);
            g.fillRect(0, 1, 1, 3);
            g.fillRect(4, 1, 1, 3);
        }), "1, 1, 1, 1", null, null));

        out.add(new GeneratedRegion("dopesheet-keyLine", VectorCanvas.render(9, 9, g -> {
            VectorCanvas.fillRounded(g, 0, 3, 9, 3, 1.5, 1.5, 1.5, 1.5, Color.WHITE);
        }), "3, 3, 0, 9", null, null));

        out.add(new GeneratedRegion("dopesheet-keyLineDashed", VectorCanvas.renderScaled(120, 1, 1, g -> {
            g.setColor(Color.WHITE);
            for (int x = 0; x < 120; x += 6) {
                g.fillRect(x, 0, 3, 1);
            }
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-timelineKey", VectorCanvas.render(11, 11, g -> {
            VectorCanvas.drawDiamond(g, 5.5, 5.5, 3.6, Color.WHITE, p.bgBase, 0.9f);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-round", VectorCanvas.render(13, 13, g -> {
            // Outer corners mask square Dopesheet background to match bg-paneContent (#15181F).
            g.setColor(p.bgSurface);
            g.fillRect(0, 0, 13, 13);
            // Punch out the interior cleanly so center pixel (6,6) and entire interior have alpha == 0.
            java.awt.Composite prev = g.getComposite();
            g.setComposite(java.awt.AlphaComposite.Clear);
            g.fill(new java.awt.geom.RoundRectangle2D.Double(1.0, 1.0, 11.0, 11.0, 8.0, 8.0));
            g.setComposite(prev);
            // Crisp 1px hairline border framing the rounded dopesheet container.
            g.setColor(p.borderDefault);
            g.setStroke(VectorCanvas.stroke(1.0f));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(0.5, 0.5, 12.0, 12.0, 9.0, 9.0));
        }), "6, 6, 6, 6", null, null));

        out.add(new GeneratedRegion("dopesheet-loopStartArrow", VectorCanvas.render(6, 6, g -> {
            GeneralPath pth = new GeneralPath();
            pth.moveTo(1, 0);
            pth.lineTo(5.5, 3);
            pth.lineTo(1, 6);
            pth.closePath();
            g.setColor(p.accentGreen);
            g.fill(pth);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-loopEndArrow", VectorCanvas.render(6, 6, g -> {
            GeneralPath pth = new GeneralPath();
            pth.moveTo(5, 0);
            pth.lineTo(0.5, 3);
            pth.lineTo(5, 6);
            pth.closePath();
            g.setColor(p.accentGreen);
            g.fill(pth);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-noAttachment", VectorCanvas.render(5, 5, g -> {
            VectorCanvas.drawCross(g, 2.5, 2.5, 1.8, 1.1f, p.iconMuted);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-noAttachment-selected", VectorCanvas.render(5, 5, g -> {
            VectorCanvas.drawCross(g, 2.5, 2.5, 1.8, 1.1f, p.iconBright);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-plus", VectorCanvas.render(8, 8, g -> {
            VectorCanvas.drawPlus(g, 4.0, 4.0, 3.0, 1.4f, Color.WHITE);
        }), null, null, null));

        out.add(new GeneratedRegion("dopesheet-minus", VectorCanvas.render(8, 4, g -> {
            g.setColor(Color.WHITE);
            g.setStroke(VectorCanvas.stroke(1.4f));
            g.draw(new Line2D.Double(1.0, 2.0, 7.0, 2.0));
        }), null, null, "0, 2, 8, 8"));
    }

    private void renderGraphHandles(List<GeneratedRegion> out) {
        out.add(new GeneratedRegion("graphHandle-up", VectorCanvas.render(7, 7, g -> {
            VectorCanvas.drawCircle(g, 3.5, 3.5, 2.8, Color.WHITE, p.accentCyan, 1.0f);
        }), null, null, null));
        out.add(new GeneratedRegion("graphHandle-over", VectorCanvas.render(7, 7, g -> {
            VectorCanvas.drawCircle(g, 3.5, 3.5, 3.0, p.accentCyan, Color.WHITE, 1.0f);
        }), null, null, null));
        out.add(new GeneratedRegion("graphHandle-disabled", VectorCanvas.render(7, 7, g -> {
            VectorCanvas.drawCircle(g, 3.5, 3.5, 2.5, p.iconMuted, p.borderDefault, 0.8f);
        }), null, null, null));
        out.add(new GeneratedRegion("graphHandle-arrowUp", VectorCanvas.render(10, 8, g -> {
            GeneralPath pth = new GeneralPath();
            pth.moveTo(2, 6);
            pth.lineTo(5, 2);
            pth.lineTo(8, 6);
            g.setColor(p.iconPrimary);
            g.setStroke(VectorCanvas.stroke(1.4f));
            g.draw(pth);
        }), null, null, null));
        out.add(new GeneratedRegion("graphHandle-arrowDown", VectorCanvas.render(10, 8, g -> {
            GeneralPath pth = new GeneralPath();
            pth.moveTo(2, 2);
            pth.lineTo(5, 6);
            pth.lineTo(8, 2);
            g.setColor(p.iconPrimary);
            g.setStroke(VectorCanvas.stroke(1.4f));
            g.draw(pth);
        }), null, null, null));
    }

    private GeneratedRegion renderLogo(boolean glow) {
        int w = 89, h = 29;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            double ax = 7, ay = 8, bx = 17, by = 14.5, cx = 7, cy = 21;
            if (glow) {
                for (int r = 5; r >= 1; r--) {
                    int a = 14 * (6 - r);
                    g.setColor(SkinPalette.withAlpha(p.accentCyan, a));
                    double rad = 2.5 + r * 1.4;
                    VectorCanvas.drawCircle(g, bx, by, rad, SkinPalette.withAlpha(p.accentCyan, a), null, 0);
                    VectorCanvas.drawCircle(g, ax, ay, rad * 0.85, SkinPalette.withAlpha(p.accentSetup, a), null, 0);
                    VectorCanvas.drawCircle(g, cx, cy, rad * 0.85, SkinPalette.withAlpha(p.accentSetup, a), null, 0);
                }
            }
            // Modern geometric bone-rig node mark
            g.setColor(p.accentSetup);
            g.setStroke(VectorCanvas.stroke(2.0f));
            g.draw(new Line2D.Double(ax, ay, bx, by));
            g.draw(new Line2D.Double(bx, by, cx, cy));
            g.setColor(p.accentCyan);
            g.draw(new Line2D.Double(ax, ay, cx, cy));

            VectorCanvas.drawCircle(g, ax, ay, 2.3, p.accentCyan, p.bgHeader, 0.8f);
            VectorCanvas.drawCircle(g, bx, by, 2.6, Color.WHITE, p.accentSetup, 1.0f);
            VectorCanvas.drawCircle(g, cx, cy, 2.3, p.accentSetup, p.bgHeader, 0.8f);

            // Clean sans-serif wordmark "RigFlow"
            Font font = new Font("SansSerif", Font.BOLD, 12);
            g.setFont(font.deriveFont(12.8f));
            FontMetrics fm = g.getFontMetrics();
            int baseY = (h - fm.getHeight()) / 2 + fm.getAscent();
            String rig = "Rig";
            String flow = "Flow";
            int textX = 25;
            g.setColor(glow ? SkinPalette.withAlpha(Color.WHITE, 235) : p.iconBright);
            g.drawString(rig, textX, baseY);
            int rigW = fm.stringWidth(rig);
            g.setColor(p.accentCyan);
            g.drawString(flow, textX + rigW, baseY);
        });
        return new GeneratedRegion(glow ? "logoGlow" : "logo", img, null, null, null);
    }

    private GeneratedRegion renderVerticalLabel(String name, String text, int w, int h, String offsets) {
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            g.rotate(-Math.PI / 2.0);
            g.setColor(p.iconMuted);
            g.setFont(new Font("SansSerif", Font.BOLD, 7));
            FontMetrics fm = g.getFontMetrics();
            int tx = -h + Math.max(0, (h - fm.stringWidth(text)) / 2);
            int ty = (w + fm.getAscent() - fm.getDescent()) / 2;
            g.drawString(text, tx, ty);
        });
        return new GeneratedRegion(name, img, null, null, offsets);
    }

    private void renderModernExtensionRegions(List<GeneratedRegion> out) {
        // Modern semantic containers & cards
        out.add(rect9("bg-card", 24, 24, SkinPalette.hex("#161920"), p.borderDefault, 9, "10, 10, 10, 10", "1, 1, 1, 1"));
        out.add(rect9("bg-card-hover", 24, 24, SkinPalette.hex("#1C212C"), p.borderHover, 9, "10, 10, 10, 10", "1, 1, 1, 1"));
        out.add(rect9("bg-card-down", 24, 24, SkinPalette.hex("#12151C"), p.accentSetup, 9, "10, 10, 10, 10", "1, 1, 1, 1"));
        out.add(rect9("bg-welcome-icon", 24, 24, SkinPalette.hex("#1A2232"), SkinPalette.hex("#2A3750"), 7, "8, 8, 8, 8", "0, 0, 0, 0"));
        out.add(renderHeaderSurface("bg-header", 12, 12, true));
        out.add(renderHeaderSurface("bg-statusbar", 12, 12, false));
        out.add(renderRightBorderSurface("bg-toolrail", 12, 12));
        out.add(renderLeftBorderSurface("bg-toolrail-right", 12, 12));
        out.add(renderHudSurface());
        out.add(rect9("bg-pill-track", 18, 18, p.bgBase, p.borderDefault, 7, "8, 8, 8, 8", "2, 2, 2, 2"));
        out.add(rect9("bg-pill-setup", 16, 16, p.btnChecked, p.accentSetup, 5, "6, 6, 6, 6", "0, 0, 0, 0"));
        out.add(rect9("bg-pill-animate", 16, 16, SkinPalette.hex("#4C220D"), p.accentAnimate, 5, "6, 6, 6, 6", "0, 0, 0, 0"));
        out.add(renderNavActive());
        out.add(rect9("bg-badge", 16, 16, SkinPalette.hex("#1E2430"), p.borderControl, 7, "7, 7, 7, 7", "1, 1, 1, 1"));
        out.add(solid("bg-divider", 3, 1, p.borderSubtle, "0, 0, 0, 0", null, null));
        out.add(renderInspectorSurface());

        // Primary / Ghost / Danger / Rail button variants
        out.add(rect9("button-primary-up", 17, 17, p.btnPrimaryUp, p.btnPrimaryOver, 5, "6, 6, 6, 6", "6, 6, 1, 2"));
        out.add(rect9("button-primary-over", 17, 17, p.btnPrimaryOver, SkinPalette.hex("#60A5FA"), 5, "6, 6, 6, 6", "6, 6, 1, 2"));
        out.add(rect9("button-primary-down", 17, 17, p.btnPrimaryDown, p.accentSetup, 5, "6, 6, 6, 6", "6, 6, 1, 2"));
        out.add(rect9("button-primary-disabled", 17, 17, SkinPalette.hex("#1B2840"), p.borderSubtle, 5, "6, 6, 6, 6", "6, 6, 1, 2"));

        out.add(transparent("button-ghost-up", 17, 17, "5, 5, 5, 5", "5, 5, 0, 2"));
        out.add(rect9("button-ghost-over", 17, 17, new Color(255, 255, 255, 18), p.borderSubtle, 5, "5, 5, 5, 5", "5, 5, 0, 2"));
        out.add(rect9("button-ghost-down", 17, 17, new Color(255, 255, 255, 32), p.borderControl, 5, "5, 5, 5, 5", "5, 5, 0, 2"));
        out.add(rect9("button-ghost-checked", 17, 17, p.btnChecked, p.accentSetup, 5, "5, 5, 5, 5", "5, 5, 0, 2"));
        out.add(rect9Stroke("button-rail-checked", 17, 17, SkinPalette.hex("#1D3A68"), p.accentSetup, 1.25f, 5.0, "5, 5, 5, 5", "0, 0, 0, 0"));
        out.add(rect9("button-autokey-checked", 17, 17, SkinPalette.hex("#4A1820"), p.accentRed, 4.5, "5, 5, 5, 5", "5, 5, 0, 2"));

        out.add(rect9("button-danger-up", 17, 17, p.btnDangerUp, p.btnDangerOver, 5, "6, 6, 6, 6", "6, 6, 1, 2"));
        out.add(rect9("button-danger-over", 17, 17, p.btnDangerOver, SkinPalette.hex("#FCA5A5"), 5, "6, 6, 6, 6", "6, 6, 1, 2"));
        out.add(rect9("button-danger-down", 17, 17, p.btnDangerDown, p.accentRed, 5, "6, 6, 6, 6", "6, 6, 1, 2"));

        // Horizontal zoom track for bottom status bar
        out.add(renderZoomStatusBg());

        // Modern iOS/Linear pill toggle switches (32x18)
        out.add(renderSwitch("switch-on", true, false));
        out.add(renderSwitch("switch-off", false, false));
        out.add(renderSwitch("switch-on-disabled", true, true));
        out.add(renderSwitch("switch-off-disabled", false, true));

        // Flat borderless bottom-indicator tabs
        out.add(renderFlatTab("tab-flat-up", null, p.borderDefault, null));
        out.add(renderFlatTab("tab-flat-over", new Color(255, 255, 255, 16), p.borderHover, null));
        out.add(renderFlatTab("tab-flat-checked-setup", p.bgSurface, null, p.accentSetup));
        out.add(renderFlatTab("tab-flat-checked-animate", p.bgSurface, null, p.accentAnimate));
    }

    private GeneratedRegion renderPanelRight() {
        int w = 14, h = 14;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillStrokeRounded(g, 0, 0, w, h, 0, 5.0, 5.0, 0, p.bgInput, p.borderSubtle, 1.0f);
        });
        return new GeneratedRegion("bg-panel-right", img, "4, 5, 5, 5", "0, 0, 0, 0", null);
    }

    private GeneratedRegion renderInspectorSurface() {
        int w = 12, h = 12;
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgSurface);
            g.fillRect(0, 0, w, h);
            g.setColor(p.borderDefault);
            g.fillRect(0, 0, w, 1);
        });
        return new GeneratedRegion("bg-inspector", img, "2, 2, 3, 2", "0, 0, 1, 0", null);
    }

    private GeneratedRegion renderHudSurface() {
        int w = 26, h = 26;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.softShadow(g, 2, 2, w - 4, h - 4, 9, 2, 85);
            VectorCanvas.fillStrokeRounded(g, 2, 2, w - 4, h - 4, 9,
                    SkinPalette.withAlpha(SkinPalette.hex("#161A22"), 242), p.borderControl, 1.0f);
        });
        return new GeneratedRegion("bg-hud", img, "10, 10, 10, 10", "4, 4, 4, 4", null);
    }

    private GeneratedRegion renderZoomStatusBg() {
        int w = 20, h = 13;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            VectorCanvas.fillStrokeRounded(g, 1, 4.5, 18, 4.0, 2.0, p.bgInput, p.borderControl, 1.0f);
        });
        return new GeneratedRegion("zoom-status-bg", img, "6, 6, 0, 13", "2, 2, 0, 0", null);
    }

    private GeneratedRegion renderHeaderSurface(String name, int w, int h, boolean borderBottom) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgHeader);
            g.fillRect(0, 0, w, h);
            g.setColor(p.borderDefault);
            g.fillRect(0, borderBottom ? h - 1 : 0, w, 1);
        });
        return new GeneratedRegion(name, img, borderBottom ? "2, 2, 2, 3" : "2, 2, 3, 2", "0, 0, 0, 0", null);
    }

    private GeneratedRegion renderRightBorderSurface(String name, int w, int h) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgSurface);
            g.fillRect(0, 0, w, h);
            g.setColor(p.borderDefault);
            g.fillRect(w - 1, 0, 1, h);
        });
        return new GeneratedRegion(name, img, "2, 3, 2, 2", "0, 0, 0, 0", null);
    }

    private GeneratedRegion renderLeftBorderSurface(String name, int w, int h) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(p.bgSurface);
            g.fillRect(0, 0, w, h);
            g.setColor(p.borderDefault);
            g.fillRect(0, 0, 1, h);
        });
        return new GeneratedRegion(name, img, "3, 2, 2, 2", "0, 0, 0, 0", null);
    }

    private GeneratedRegion renderNavActive() {
        BufferedImage img = VectorCanvas.render(18, 18, g -> {
            VectorCanvas.fillRounded(g, 0, 0, 18, 18, 6, 6, 6, 6, SkinPalette.hex("#1D2330"));
            VectorCanvas.fillRounded(g, 0, 3, 3, 12, 1.5, 1.5, 1.5, 1.5, p.accentSetup);
        });
        return new GeneratedRegion("bg-nav-active", img, "7, 5, 5, 5", "8, 6, 2, 2", null);
    }

    private GeneratedRegion renderSwitch(String name, boolean on, boolean disabled) {
        int w = 32, h = 18;
        BufferedImage img = VectorCanvas.render(w, h, g -> {
            Color track = on
                    ? (disabled ? SkinPalette.withAlpha(p.accentSetup, 100) : p.accentSetup)
                    : (disabled ? p.btnDisabled : p.bgElevated);
            Color border = on
                    ? (disabled ? SkinPalette.withAlpha(p.accentSetup, 100) : p.accentSetup)
                    : (disabled ? p.borderSubtle : p.borderControl);
            VectorCanvas.fillStrokeRounded(g, 0.5, 0.5, w - 1, h - 1, 8.5, track, border, 1.0f);
            double knobX = on ? w - 9.0 : 9.0;
            Color knob = disabled ? SkinPalette.withAlpha(Color.WHITE, 120) : Color.WHITE;
            VectorCanvas.drawCircle(g, knobX, h * 0.5, 6.2, knob, null, 0);
        });
        return new GeneratedRegion(name, img, null, null, null);
    }

    private GeneratedRegion renderFlatTab(String name, Color fill, Color bottomBorder, Color bottomAccent) {
        int h = 26;
        BufferedImage img = VectorCanvas.renderScaled(16, h, 1, g -> {
            if (fill != null) {
                g.setColor(fill);
                g.fillRect(0, 0, 16, h);
            }
            if (bottomAccent != null) {
                g.setColor(bottomAccent);
                g.fillRect(0, h - 2, 16, 2);
            } else if (bottomBorder != null) {
                g.setColor(bottomBorder);
                g.fillRect(0, h - 1, 16, 1);
            }
        });
        return new GeneratedRegion(name, img, "4, 4, 4, 4", "10, 10, 5, 5", null);
    }

    private GeneratedRegion solid(String name, int w, int h, Color c, String split, String pad, String offsets) {
        BufferedImage img = VectorCanvas.renderScaled(w, h, 1, g -> {
            g.setColor(c);
            g.fillRect(0, 0, w, h);
        });
        return new GeneratedRegion(name, img, split, pad, offsets);
    }

    private GeneratedRegion transparent(String name, int w, int h, String split, String pad) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion blankRegion(String name, int w, int h, String offsets) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        return new GeneratedRegion(name, img, null, null, offsets);
    }

    private GeneratedRegion rect9(String name, int w, int h, Color fill, Color border, double r, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> VectorCanvas.fillStrokeRounded(g, 0, 0, w, h, r, fill, border, 1.0f));
        return new GeneratedRegion(name, img, split, pad, null);
    }

    private GeneratedRegion rect9Stroke(String name, int w, int h, Color fill, Color border, float strokeW, double r, String split, String pad) {
        BufferedImage img = VectorCanvas.render(w, h, g -> VectorCanvas.fillStrokeRounded(g, 0, 0, w, h, r, fill, border, strokeW));
        return new GeneratedRegion(name, img, split, pad, null);
    }
}
