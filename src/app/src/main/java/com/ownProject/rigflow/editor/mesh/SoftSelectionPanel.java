package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

public final class SoftSelectionPanel extends Table {
    public CheckBox softSelectionCheckBox;
    public CheckBox hullVerticesCheckBox;
    public NumericSlider meshsizeSlider;
    public NumericSlider meshfeatherSlider;

    public SoftSelectionPanel() {
        this.softSelectionCheckBox = new CheckBox(EditorGlobals.localize("Soft selection"), EditorGlobals.skin, UiStyleNames.CHECK_SWITCH);
        this.softSelectionCheckBox.getLabelCell().padLeft(8.0f);
        this.hullVerticesCheckBox = new CheckBox(EditorGlobals.localize("Hull vertices"), EditorGlobals.skin);
        this.hullVerticesCheckBox.setChecked(true);
        this.meshsizeSlider = new NumericSlider("meshsize", 0.0f, 400.0f, 1.0f);
        this.meshsizeSlider.setValue(80.0f);
        this.meshsizeSlider.maxValue = 10000.0f;
        this.meshsizeSlider.clampToSliderMax = false;
        this.meshfeatherSlider = new NumericSlider("meshfeather", 0.0f, 100.0f, 1.0f);
        this.meshfeatherSlider.setValue(100.0f);
        new EditorTooltip(this.softSelectionCheckBox, EditorGlobals.localizeTooltip("When checked, selecting a vertex also selects nearby vertices"));
        new EditorTooltip(this.meshsizeSlider, EditorGlobals.localizeTooltip("Vertices within this distance from selected vertices are affected by soft selection"));
        new EditorTooltip(this.meshfeatherSlider, EditorGlobals.localizeTooltip("Controls the influence on vertices affected by soft selection"));
        new EditorTooltip(this.hullVerticesCheckBox, EditorGlobals.localizeTooltip("When unchecked, hull vertices are not affected by soft selection"));
        Table table = EditorGlobals.rowTable(6).pad(0.0f);
        table.columnDefaults(0).right();
        table.columnDefaults(1).left();
        table.add();
        table.add(this.softSelectionCheckBox).row();
        table.add(EditorGlobals.localize("Size:"), "default", UiTheme.current().textSecondary);
        table.add(this.meshsizeSlider).row();
        table.add(EditorGlobals.localize("Feather:"), "default", UiTheme.current().textSecondary);
        table.add(this.meshfeatherSlider);
        table.row().padTop(-2.0f);
        table.add();
        table.add(this.hullVerticesCheckBox).row();
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(10.0f);
        this.add().expandX().row();
        this.add(table).row();
        this.add().expandX().row();
        this.meshsizeSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
        });
        this.meshfeatherSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
        });
        this.softSelectionCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
        });
        this.hullVerticesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.meshsizeSlider.setDisabled(!this.softSelectionCheckBox.isChecked());
        this.meshfeatherSlider.setDisabled(!this.softSelectionCheckBox.isChecked());
        boolean disabled = !this.softSelectionCheckBox.isChecked();
        this.hullVerticesCheckBox.setDisabled(disabled);
    }

    public void drawSoftSelectionRadius() {
        boolean isAdjusting = this.meshsizeSlider.slider.isDragging() || this.meshfeatherSlider.slider.isDragging();
        if (isAdjusting) {
            VertexSelection singleState = null;
            int count = EditorGlobals.actions.selectedVertices.size;
            for (int j = 0; j < count; ++j) {
                VertexSelection current = EditorGlobals.actions.selectedVertices.get(j);
                if (current.weight != 1.0f) continue;
                if (singleState != null) {
                    singleState = null;
                    break;
                }
                singleState = current;
            }
            Vector3 center;
            if (singleState != null) {
                center = EditorGlobals.tempVec3A;
                EditorGlobals.tempVec3A.x = singleState.vertexAttachmentModel.worldVertices.get(singleState.vertexIndex);
                center.y = singleState.vertexAttachmentModel.worldVertices.get(singleState.vertexIndex + 1);
                center.z = 0.0f;
            } else {
                Vector2 viewportCenter = EditorGlobals.ui.topBar.viewportStack.localToStageCoordinates(EditorGlobals.tempVec2(EditorGlobals.ui.topBar.viewportStack.getWidth() / 2.0f, EditorGlobals.ui.topBar.viewportStack.getHeight() / 2.0f));
                EditorGlobals.stage.stageToScreenCoordinates(viewportCenter);
                center = EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(viewportCenter.x, viewportCenter.y, 0.0f)));
            }
            float alpha = 0.9f;
            LineRenderer lineRenderer = EditorGlobals.viewport.lineRenderer;
            lineRenderer.begin();
            float radius = this.meshsizeSlider.value / 2.0f;
            int segments = Math.max(1, (int)(10.0f * (float)Math.cbrt(radius / EditorGlobals.viewport.camera.zoom)));
            lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(Color.WHITE, alpha));
            lineRenderer.drawCircle(center.x, center.y, radius, segments, 4.0f);
            float innerScale = 1.0f - this.meshfeatherSlider.value / 100.0f;
            if (innerScale < 1.0f) {
                radius = Math.max(EditorGlobals.viewport.camera.zoom, radius * innerScale);
                lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(Color.WHITE, alpha));
                lineRenderer.drawCircle(center.x, center.y, radius, segments, 3.0f);
            }
            lineRenderer.end();
        }
    }
}

