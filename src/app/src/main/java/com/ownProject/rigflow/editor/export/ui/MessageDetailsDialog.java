package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;

public class MessageDetailsDialog extends EditorDialog {
    Cell detailsCell;

    public MessageDetailsDialog(String title, String message, String details, boolean isWide, boolean showOpenLogButton) {
        super(title);
        Label contentActor = new Label(details, EditorGlobals.skin);
        contentActor.setWidth(Math.min(contentActor.getPrefWidth() + 16.0f, EditorGlobals.scaleCeil((isWide ? 700 : 350) * EditorGlobals.editor.uiScale)));
        contentActor.setAlignment(Align.topLeft, Align.left);
        contentActor.setWrap(true);
        if (message == null || message.length() == 0) {
            GlyphLayout glyphLayout = EditorGlobals.glyphLayout;
            glyphLayout.setText(contentActor.getStyle().font, contentActor.getText(), Color.WHITE, contentActor.getWidth(), Align.left, true);
            Actor actor = (Actor)contentActor;
            actor.setWidth(Math.min(actor.getWidth(), glyphLayout.width));
        }
        contentActor.validate();
        float textWidth = EditorGlobals.ceilSnap(contentActor.getGlyphLayout().width);
        Table table = new Table(EditorGlobals.skin);
        table.defaults().space(6.0f).left();
        if (message != null && message.length() > 0) {
            table.add(message).row();
        }
        this.detailsCell = table.add().prefHeight(Math.min(EditorGlobals.ceilScaled(390.0f * EditorGlobals.editor.uiScale), contentActor.getPrefHeight() + 1.0f)).prefWidth(textWidth).grow();
        MessageDetailsScrollPane exportCompletionTaskOpenLogDialogScrollPane = new MessageDetailsScrollPane(this, contentActor, "wide", table);
        exportCompletionTaskOpenLogDialogScrollPane.showFadeEdges = false;
        this.detailsCell.setActor(exportCompletionTaskOpenLogDialogScrollPane);
        if (showOpenLogButton) {
            ImageTextButton imageTextButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Open Log"), "log");
            this.getButtonTable().add(imageTextButton).uniform(false).fill(false).expandX().left();
            imageTextButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent changeEvent, Actor actor) {
                    EditorGlobals.openInDesktop(EditorGlobals.getUserDataFile("rigflow.log"));
                }
            });
        }
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.FALSE).key(Keys.ENTER, Boolean.FALSE).key(Keys.SPACE, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padTop(2.0f).padBottom(7.0f);
        this.getContentTable().add(table).grow();
        this.setResizable(true);
    }
}

