package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class DialogOutsideClickListener extends InputListener {
    final EditorDialog dialog;

    DialogOutsideClickListener(EditorDialog dialog) {
        this.dialog = dialog;
    }

    @Override
    public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
        if (x <= 0.0f || x >= this.dialog.getWidth() || y <= 0.0f || y >= this.dialog.getHeight()) {
            this.dialog.focusDefaultWidget();
            if (!this.dialog.animateTitle) {
                return false;
            }
            EditorGlobals.finishActions(this.dialog.getTitleLabel());
            this.dialog.getTitleLabel().addAction(Actions.sequence(Actions.color(new Color(0xFE4001CC), 0.2f), Actions.color(Color.WHITE, 0.2f)));
            EditorGlobals.finishActions(this.dialog.titleCell.getActor());
            float titleWidth = this.dialog.titleCell.getPrefWidth();
            float expandedWidth = Math.min(this.dialog.getWidth() - 26.0f, titleWidth + 45.0f);
            this.dialog.titleCell.getActor().addAction(Actions.sequence(new DialogInputFadeAction(this, 0.2f, titleWidth, expandedWidth), new DialogFadeAnimAction(this, 0.8f, expandedWidth, titleWidth)));
        }
        return false;
    }

    static final class DialogFadeAnimAction extends TemporalAction {
        private float startWidth;
        private float endWidth;
        private DialogOutsideClickListener outerListener;

        DialogFadeAnimAction(DialogOutsideClickListener listener, float duration, float fromWidth, float toWidth) {
            super(duration);
            this.outerListener = listener;
            this.startWidth = fromWidth;
            this.endWidth = toWidth;
        }

        @Override
        public void update(float percent) {
            this.outerListener.dialog.titleCell.width(Interpolation.bounceOut.apply(this.startWidth, this.endWidth, percent));
            this.outerListener.dialog.titleCell.getTable().invalidate();
        }
    }

    static final class DialogInputFadeAction extends TemporalAction {
        private float startWidth;
        private float endWidth;
        private DialogOutsideClickListener outerListener;

        DialogInputFadeAction(DialogOutsideClickListener listener, float duration, float fromWidth, float toWidth) {
            super(duration);
            this.outerListener = listener;
            this.startWidth = fromWidth;
            this.endWidth = toWidth;
        }

        @Override
        public void update(float percent) {
            this.outerListener.dialog.titleCell.width(Interpolation.pow2Out.apply(this.startWidth, this.endWidth, percent));
            this.outerListener.dialog.titleCell.getTable().invalidate();
        }
    }
}
