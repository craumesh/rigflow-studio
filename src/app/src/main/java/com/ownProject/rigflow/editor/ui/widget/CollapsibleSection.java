package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class CollapsibleSection extends Table {
    public boolean collapseInAnimateMode;
    public boolean lastAnimateMode;
    public boolean isCollapsed;
    public boolean fadeHeader;
    public final ImageTextButton collapseButton;
    public final Table headerTable = new Table(EditorGlobals.skin);
    public final Table contentTable = new Table(EditorGlobals.skin);
    Cell<Table> contentCell;
    boolean userCollapsed;

    public CollapsibleSection(String title) {
        super(EditorGlobals.skin);
        this.contentTable.padTop(6.0f);
        this.contentTable.setClip(true);
        this.collapseButton = new ImageTextButton("", EditorGlobals.skin, "collapse");
        this.collapseButton.getLabelCell().expandX().left();
        this.collapseButton.getImageCell().padTop(1.0f).padLeft(2.0f).padRight(3.0f);
        boolean programmaticChangeEvents = false;
        Actor actor = this.collapseButton;
        this.collapseButton.setProgrammaticChangeEvents(programmaticChangeEvents);
        this.collapseButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        Label label = (Label)EditorGlobals.createHeaderLabel(title);
        actor = this.collapseButton;
        actor = ((ImageTextButton)actor).getLabel();
        label.setStyle(((Label)actor).getStyle());
        this.collapseButton.setLabel(label);
        this.padTop(0.0f);
        this.add(this.collapseButton).padLeft(2.0f).padTop(2.0f).padBottom(-1.0f).minWidth(100.0f).fillX().spaceRight(5.0f);
        this.add(this.headerTable).padRight(2.0f).expandX().right().row();
        this.contentCell = this.add(this.contentTable).colspan(2).grow().padLeft(-2.0f);
        this.collapseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                setCollapsed(collapseButton.isChecked(), true);
                if (!lastAnimateMode) {
                    userCollapsed = isCollapsed;
                }
            }
        });
    }

    public void setCollapsed(boolean collapsed, boolean animate) {
        this.isCollapsed = collapsed;
        this.collapseButton.setChecked(collapsed);
        this.headerTable.clearActions();
        this.contentTable.clearActions();
        float startHeight = this.contentTable.getHeight();
        float targetHeight = this.collapseButton.isChecked() ? 0.0f : this.contentTable.getPrefHeight();
        if (animate) {
            this.contentTable.addAction(new AnimAction(this, EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f, startHeight, targetHeight));
            if (this.fadeHeader) {
                float duration = EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f;
                startHeight = this.collapseButton.isChecked() ? 0.0f : 1.0f;
                this.headerTable.addAction(Actions.alpha(startHeight, duration, null));
            }
        } else {
            this.contentCell.height(targetHeight);
            if (this.fadeHeader) {
                this.headerTable.getColor().a = this.collapseButton.isChecked() ? 0.0f : 1.0f;
            }
        }
    }

    @Override
    public void act(float delta) {
        if (this.collapseInAnimateMode && this.lastAnimateMode != EditorGlobals.editor.animateMode) {
            this.lastAnimateMode = EditorGlobals.editor.animateMode;
            if (this.lastAnimateMode) {
                if (!this.isCollapsed) {
                    this.setCollapsed(true, true);
                }
            } else if (this.isCollapsed != this.userCollapsed) {
                this.setCollapsed(this.userCollapsed, true);
            }
        }
        super.act(delta);
    }

    static final class AnimAction extends TemporalAction {
        private float startHeight;
        private float endHeight;
        private CollapsibleSection collapsibleSection;

        AnimAction(CollapsibleSection section, float duration, float fromHeight, float toHeight) {
            super(duration);
            this.collapsibleSection = section;
            this.startHeight = fromHeight;
            this.endHeight = toHeight;
        }

        @Override
        public void update(float percent) {
            this.collapsibleSection.contentCell.height(Math.round(Interpolation.fade.apply(this.startHeight, this.endHeight, percent)));
            this.collapsibleSection.contentTable.invalidateHierarchy();
        }
    }
}
