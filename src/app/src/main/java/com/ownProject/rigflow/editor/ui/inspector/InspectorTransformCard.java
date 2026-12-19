package com.ownProject.rigflow.editor.ui.inspector;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;

/**
 * Compact Obsidian studio card at the top of {@link InspectorPanel} surfacing live Transform values
 * synced with {@link MainToolbar} and jumping directly to the corresponding transform tool on click.
 */
final class InspectorTransformCard extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);

    private final Label axesBadgeLabel;
    private final Label posValueLabel;
    private final Label rotValueLabel;
    private final Label scaleValueLabel;
    private final Label shearValueLabel;

    private String lastAxes = "";
    private String lastPos = "";
    private String lastRot = "";
    private String lastScale = "";
    private String lastShear = "";

    InspectorTransformCard() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
        this.pad(7.0f, 9.0f, 8.0f, 9.0f);

        Label titleLabel = new Label(EditorGlobals.localize("Transform").toUpperCase(), EditorGlobals.skin);
        titleLabel.setColor(MUTED_TEXT);

        this.axesBadgeLabel = new Label(EditorGlobals.localize("World"), EditorGlobals.skin);
        this.axesBadgeLabel.setColor(theme.accentCyan);
        Container<Label> axesBadge = new Container<>(this.axesBadgeLabel);
        axesBadge.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        axesBadge.pad(1.0f, 6.0f, 1.0f, 6.0f);

        Table headerRow = new Table();
        headerRow.add(titleLabel).left().expandX();
        headerRow.add(axesBadge).right();

        this.posValueLabel = new Label("—", EditorGlobals.skin);
        this.rotValueLabel = new Label("—", EditorGlobals.skin);
        this.scaleValueLabel = new Label("—", EditorGlobals.skin);
        this.shearValueLabel = new Label("—", EditorGlobals.skin);

        Table rotShearRow = new Table();
        rotShearRow.defaults().growX().uniformX().minWidth(0.0f);
        rotShearRow.add(this.createCell("Rot", this.rotValueLabel, "rotate")).padRight(4.0f);
        rotShearRow.add(this.createCell(EditorGlobals.localize("Shear"), this.shearValueLabel, "shear"));

        Table grid = new Table();
        grid.defaults().growX().minWidth(0.0f);
        grid.add(this.createCell("Pos", this.posValueLabel, "translate")).padBottom(4.0f).row();
        grid.add(rotShearRow).padBottom(4.0f).row();
        grid.add(this.createCell(EditorGlobals.localize("Scale"), this.scaleValueLabel, "scale"));

        this.add(headerRow).growX().padBottom(6.0f).row();
        this.add(grid).growX();
    }

    private Table createCell(String caption, Label valueLabel, final String focusKey) {
        UiTheme theme = UiTheme.current();
        Table cell = new Table(EditorGlobals.skin);
        cell.setBackground(EditorGlobals.skin.getDrawable("bg-panel"));
        cell.setTouchable(Touchable.enabled);
        cell.pad(3.0f, 6.0f, 3.0f, 6.0f);

        Label keyLabel = new Label(caption, EditorGlobals.skin);
        keyLabel.setColor(MUTED_TEXT);
        keyLabel.setTouchable(Touchable.disabled);

        valueLabel.setColor(theme.textPrimary);
        valueLabel.setEllipsis(true);
        valueLabel.setTouchable(Touchable.disabled);

        cell.add(keyLabel).left().padRight(5.0f);
        cell.add(valueLabel).right().expandX().fillX().minWidth(0.0f);
        cell.addListener(new HoverCursorInputListener(EditorCursor.hand));
        cell.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (EditorGlobals.ui != null && EditorGlobals.ui.mainToolbar != null) {
                    EditorGlobals.ui.mainToolbar.focusTransformControl(focusKey);
                }
            }
        });
        return cell;
    }

    void refreshValues() {
        if (EditorGlobals.ui == null || EditorGlobals.ui.mainToolbar == null) {
            return;
        }
        MainToolbar tb = EditorGlobals.ui.mainToolbar;
        String axes = tb.getActiveAxesLabel();
        if (!axes.equals(this.lastAxes)) {
            this.lastAxes = axes;
            this.axesBadgeLabel.setText(axes);
        }

        String pos = formatPair(tb.getTranslateXText(), tb.getTranslateYText());
        if (!pos.equals(this.lastPos)) {
            this.lastPos = pos;
            this.posValueLabel.setText(pos);
        }

        String rotRaw = tb.getRotateText();
        String rot = rotRaw == null || rotRaw.isBlank() ? "—" : rotRaw + "°";
        if (!rot.equals(this.lastRot)) {
            this.lastRot = rot;
            this.rotValueLabel.setText(rot);
        }

        String scale = formatPair(tb.getScaleXText(), tb.getScaleYText());
        if (!scale.equals(this.lastScale)) {
            this.lastScale = scale;
            this.scaleValueLabel.setText(scale);
        }

        String shear = formatPair(tb.getShearXText(), tb.getShearYText());
        if (!shear.equals(this.lastShear)) {
            this.lastShear = shear;
            this.shearValueLabel.setText(shear);
        }
    }

    private static String formatPair(String a, String b) {
        String fa = (a == null || a.isBlank()) ? "—" : a;
        String fb = (b == null || b.isBlank()) ? "—" : b;
        if (fa.equals("—") && fb.equals("—")) {
            return "—";
        }
        return fa + ", " + fb;
    }
}
