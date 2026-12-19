package com.ownProject.rigflow.editor.ui.inspector;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graph.EasingPreset;
import com.ownProject.rigflow.editor.graph.GraphControlsPanel;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.EnumMap;
import java.util.Map;

/**
 * Live Animate-mode Motion & Easing card hosted in {@link InspectorPanel} via {@link InspectorSectionRegistry}.
 */
public final class InspectorEasingCard extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);

    private final Label statusBadgeLabel;
    private final EasingCurvePreviewWidget curvePreview;
    private final Map<EasingPreset, TextButton> presetButtons = new EnumMap<>(EasingPreset.class);

    private int lastKeyCount = -1;
    private CurveType lastCurveType = null;
    private float lastCx1 = Float.NaN;
    private float lastCy1 = Float.NaN;
    private float lastCx2 = Float.NaN;
    private float lastCy2 = Float.NaN;

    public InspectorEasingCard() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();

        Label subtitle = new Label(EditorGlobals.localize("Interpolation"), EditorGlobals.skin);
        subtitle.setColor(MUTED_TEXT);

        this.statusBadgeLabel = new Label("NO KEY", EditorGlobals.skin);
        this.statusBadgeLabel.setColor(MUTED_TEXT);
        Container<Label> statusPill = new Container<>(this.statusBadgeLabel);
        statusPill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        statusPill.pad(1.0f, 6.0f, 1.0f, 6.0f);

        Table header = new Table();
        header.add(subtitle).left().expandX();
        header.add(statusPill).right();

        this.curvePreview = new EasingCurvePreviewWidget();

        TextButtonStyle chipStyle = createChipStyle(theme);
        Table row1 = new Table();
        row1.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
        row1.add(this.createPresetChip(EasingPreset.LINEAR, chipStyle)).padRight(3.0f);
        row1.add(this.createPresetChip(EasingPreset.STEPPED, chipStyle)).padRight(3.0f);
        row1.add(this.createPresetChip(EasingPreset.EASE_OUT, chipStyle));

        Table row2 = new Table();
        row2.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
        row2.add(this.createPresetChip(EasingPreset.EASE_IN_OUT, chipStyle)).padRight(3.0f);
        row2.add(this.createPresetChip(EasingPreset.SNAPPY, chipStyle));

        TextButtonStyle openStyle = new TextButtonStyle(EditorGlobals.skin.get(UiStyleNames.BTN_GHOST, TextButtonStyle.class));
        openStyle.fontColor = new Color(theme.accentCyan);
        openStyle.overFontColor = new Color(theme.textPrimary);
        openStyle.checked = null;
        openStyle.pressedOffsetY = 0.0f;
        TextButton openGraphBtn = new TextButton(EditorGlobals.localize("Open Curve Editor"), openStyle);
        openGraphBtn.pad(2.0f, 6.0f, 2.0f, 6.0f);
        openGraphBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        openGraphBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                EditorViewManager.showView(EditorView.graph);
            }
        });

        this.add(header).growX().padBottom(5.0f).row();
        this.add(this.curvePreview).growX().height(68.0f).padBottom(6.0f).row();
        this.add(row1).growX().padBottom(3.0f).row();
        this.add(row2).growX().padBottom(5.0f).row();
        this.add(openGraphBtn).growX().height(22.0f);

        this.refreshFromGraph();
    }

    private TextButton createPresetChip(final EasingPreset preset, TextButtonStyle style) {
        TextButton button = new TextButton(preset.displayName, style);
        button.setTouchable(Touchable.enabled);
        button.pad(1.0f, 4.0f, 1.0f, 4.0f);
        button.getLabel().setEllipsis(true);
        button.setProgrammaticChangeEvents(false);
        button.addListener(new HoverCursorInputListener(EditorCursor.hand));
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (EditorGlobals.ui != null && EditorGlobals.ui.graphControlsPanel != null) {
                    EditorGlobals.ui.graphControlsPanel.applyEasingPreset(preset);
                    refreshFromGraph();
                }
            }
        });
        this.presetButtons.put(preset, button);
        return button;
    }

    private static TextButtonStyle createChipStyle(UiTheme theme) {
        TextButtonStyle style = new TextButtonStyle(EditorGlobals.skin.get(UiStyleNames.BTN_GHOST, TextButtonStyle.class));
        style.up = EditorGlobals.skin.getDrawable("bg-panel");
        style.over = EditorGlobals.skin.getDrawable("button-ghost-over");
        style.down = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_ANIMATE);
        style.checked = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_ANIMATE);
        style.disabled = EditorGlobals.skin.getDrawable("bg-panel");
        style.fontColor = new Color(MUTED_TEXT);
        style.overFontColor = new Color(theme.textPrimary);
        style.checkedFontColor = new Color(theme.textPrimary);
        style.pressedOffsetY = 0.0f;
        return style;
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.refreshFromGraph();
    }

    public void refreshFromGraph() {
        GraphControlsPanel graph = EditorGlobals.ui != null ? EditorGlobals.ui.graphControlsPanel : null;
        int count = graph != null ? graph.getSelectedKeyCount() : 0;
        AnimationKey key = graph != null ? graph.getPrimarySelectedKey() : null;
        boolean hasKey = count > 0 && key != null;
        CurveType type = hasKey ? key.curveType : CurveType.linear;
        float cx1 = hasKey ? key.cx1 : 0.25f;
        float cy1 = hasKey ? key.cy1 : 0.0f;
        float cx2 = hasKey ? key.cx2 : 0.75f;
        float cy2 = hasKey ? key.cy2 : 1.0f;

        if (count == this.lastKeyCount
                && type == this.lastCurveType
                && Float.compare(cx1, this.lastCx1) == 0
                && Float.compare(cy1, this.lastCy1) == 0
                && Float.compare(cx2, this.lastCx2) == 0
                && Float.compare(cy2, this.lastCy2) == 0) {
            return;
        }
        this.lastKeyCount = count;
        this.lastCurveType = type;
        this.lastCx1 = cx1;
        this.lastCy1 = cy1;
        this.lastCx2 = cx2;
        this.lastCy2 = cy2;

        this.curvePreview.setCurve(hasKey, type, cx1, cy1, cx2, cy2);

        UiTheme theme = UiTheme.current();
        EasingPreset matched = hasKey ? EasingPreset.matchKey(type, cx1, cy1, cx2, cy2) : null;
        if (!hasKey) {
            this.statusBadgeLabel.setText("NO KEY");
            this.statusBadgeLabel.setColor(MUTED_TEXT);
        } else if (matched != null) {
            this.statusBadgeLabel.setText(matched.displayName.toUpperCase());
            this.statusBadgeLabel.setColor(theme.accentAnimate);
        } else {
            this.statusBadgeLabel.setText("BEZIER");
            this.statusBadgeLabel.setColor(theme.accentAnimate);
        }

        for (Map.Entry<EasingPreset, TextButton> entry : this.presetButtons.entrySet()) {
            TextButton btn = entry.getValue();
            btn.setDisabled(!hasKey);
            btn.setChecked(hasKey && entry.getKey() == matched);
        }
    }
}
