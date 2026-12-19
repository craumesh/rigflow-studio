package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class PropertyGroupBox extends Table {
    private final Drawable dividerDrawable;

    public PropertyGroupBox() {
        super(EditorGlobals.skin);
        this.dividerDrawable = EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER);
        Drawable panelBackground = EditorGlobals.skin.getDrawable("bg-panel");
        Drawable panelRightBackground = EditorGlobals.skin.getDrawable("bg-panel-right");
        this.setBackground(new BaseDrawable(panelBackground) {
            @Override
            public void draw(Batch batch, float x, float y, float width, float height) {
                if (!hasChildren()) {
                    return;
                }
                validate();
                float columnWidth = getColumnWidth(0);
                panelBackground.draw(batch, x, y, width, height);
                panelRightBackground.draw(batch, x + columnWidth, y, width - columnWidth, height);
            }
        });
    }

    public Cell<Actor> addLabelRow(String label, Actor ... actors) {
        Label lbl = new Label(label, EditorGlobals.skin);
        lbl.setColor(UiTheme.current().textSecondary);
        return this.addRow(false, lbl, actors);
    }

    public Cell<Actor> addLastRow(Actor header, Actor ... actors) {
        return this.addRow(true, header, actors);
    }

    public Cell<Actor> addInnerRow(Actor header, Actor ... actors) {
        return this.addRow(false, header, actors);
    }

    public Cell<Actor> addRow(boolean isLast, Actor header, Actor ... actors) {
        boolean isFirstRow = this.getChildren().isEmpty();
        Table rowTable = new Table();
        rowTable.defaults().pad(2.0f, 5.0f, 3.0f, 1.0f).left();
        Cell<Actor> cell = null;
        int actorCount = actors.length;
        for (int j = 0; j < actorCount; ++j) {
            Actor child = actors[j];
            Cell<Actor> actorCell;
            cell = actorCell = rowTable.add(child);
            actorCell.expand();
            actorCell.minWidth(0.0f);
            if (child instanceof OverlayStack) {
                child = ((OverlayStack)child).getChild(0);
            }
            if (child instanceof NumericSlider) {
                actorCell.fillX().padRight(3.0f);
                if (isFirstRow) {
                    actorCell.padTop(3.0f);
                }
                if (isLast) {
                    actorCell.padTop(1.0f);
                }
            } else if (child.getClass() == Table.class) {
                actorCell.fill();
            } else if (child instanceof CheckBox) {
                actorCell.padLeft(3.0f);
                actorCell.padBottom(3.0f);
                actorCell.padTop(isFirstRow ? 1.0f : 0.0f);
            } else if (child instanceof Label) {
                actorCell.padBottom(2.0f);
                actorCell.padTop(0.0f);
            } else if (child instanceof SelectBox) {
                actorCell.padLeft(2.0f);
                actorCell.padTop(3.0f);
            } else if (child instanceof Button) {
                actorCell.height(EditorGlobals.buttonHeight).padBottom(0.0f).padTop(-1.0f);
            } else if (child instanceof TextField) {
                actorCell.fillX();
                if (!isFirstRow) {
                    actorCell.padTop(0.0f);
                }
            } else {
                actorCell.padLeft(0.0f).height(EditorGlobals.buttonHeight + 2.0f);
                if (isFirstRow) {
                    actorCell.padBottom(2.0f);
                }
            }
            Cell<Actor> paddedCell = actorCell;
            paddedCell.padLeft(paddedCell.getPadLeft() + 1.0f);
            if (j >= actorCount - 1) continue;
            rowTable.add(new ImageWidget(this.dividerDrawable)).width(1.0f).fillY().pad(0.0f);
        }
        this.row();
        if (!isFirstRow) {
            if (header == null) {
                this.add().pad(0.0f);
                this.add(new ImageWidget(this.dividerDrawable)).height(1.0f).fillX().colspan(2).pad(0.0f);
            } else {
                this.add(new ImageWidget(this.dividerDrawable)).height(1.0f).fillX().colspan(3).pad(0.0f);
            }
            this.row();
        }
        this.add(header).prefWidth(EditorGlobals.scaleCeil(58.0f)).padLeft(5.0f).spaceRight(5.0f).padTop(1.0f).padBottom(isLast ? 4.0f : 3.0f).left();
        this.add(new ImageWidget(this.dividerDrawable)).width(1.0f).fillY();
        float rowHeight = EditorGlobals.buttonHeight + 5.0f;
        this.add(rowTable).height(isFirstRow && isLast ? rowHeight : (isFirstRow || isLast ? rowHeight - 1.0f : rowHeight - 2.0f)).expandX().fill();
        return actors.length == 1 ? cell : null;
    }

    public void highlightLabel(String labelText, boolean highlighted) {
        Color normalColor = UiTheme.current().textSecondary;
        for (Cell<?> child : this.getCells()) {
            Actor actor = child.getActor();
            if (actor instanceof Label) {
                Label lbl = (Label)actor;
                if (lbl.textEquals(labelText)) {
                    lbl.setColor(highlighted ? TreePropertyPanels.dimmedRowColor : normalColor);
                    return;
                }
            } else if (actor instanceof PropertyGroupHeader) {
                PropertyGroupHeader groupHeader = (PropertyGroupHeader)actor;
                if (groupHeader.label != null && groupHeader.label.textEquals(labelText)) {
                    groupHeader.label.setColor(highlighted ? TreePropertyPanels.dimmedRowColor : normalColor);
                    return;
                }
            }
        }
    }
}

