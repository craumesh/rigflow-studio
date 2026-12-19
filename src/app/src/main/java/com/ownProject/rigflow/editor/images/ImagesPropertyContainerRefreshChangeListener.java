package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.tree.RefreshImagesNodeTask;

public final class ImagesPropertyContainerRefreshChangeListener extends ChangeListener {
    public final ImagesPropertyContainer imagesPropertyContainer;

    ImagesPropertyContainerRefreshChangeListener(ImagesPropertyContainer container) {
        this.imagesPropertyContainer = container;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        Gdx.app.postRunnable(new RefreshImagesNodeTask(this));
    }
}

