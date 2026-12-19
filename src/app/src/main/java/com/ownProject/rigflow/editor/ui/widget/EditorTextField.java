package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldFilter;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class EditorTextField extends TextField {
    private HoverCursorInputListener cursorInputListener = new HoverCursorInputListener(EditorCursor.text) {
        @Override
        public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (!isDisabled()) {
                super.enter(event, x, y, pointer, fromActor);
            }
        }
    };

    public EditorTextField(String initialText) {
        super("", EditorGlobals.skin);
        this.setOnlyFontChars(false);
        this.addListener(this.cursorInputListener);
        NoTabTextFieldFilter textFilter = new NoTabTextFieldFilter();
        this.setTextFieldFilter(textFilter);
        this.setText(initialText);
    }

    public EditorTextField(String initialText, String styleName) {
        super("", EditorGlobals.skin, styleName);
        this.setOnlyFontChars(false);
        this.addListener(this.cursorInputListener);
        NoTabTextFieldFilter textFilter = new NoTabTextFieldFilter();
        this.setTextFieldFilter(textFilter);
        this.setText(initialText);
    }

    @Override
    public final void drawSelection(Drawable drawable, Batch batch, BitmapFont bitmapFont, float x, float y) {
        float offsetY = Math.round(bitmapFont.getData().descent / 2.0f);
        this.textHeight += offsetY;
        super.drawSelection(drawable, batch, bitmapFont, x, y + offsetY);
        this.textHeight -= offsetY;
    }

    @Override
    public final void drawCursor(Drawable drawable, Batch batch, BitmapFont bitmapFont, float x, float y) {
        float offsetY = Math.round(bitmapFont.getData().descent / 2.0f);
        this.textHeight += offsetY;
        super.drawCursor(drawable, batch, bitmapFont, x, y + offsetY);
        this.textHeight -= offsetY;
    }

    @Override
    public float getPrefWidth() {
        return EditorGlobals.scaleCeil(225.0f);
    }

    static final class NoTabTextFieldFilter implements TextFieldFilter {

        @Override
        public boolean acceptChar(TextField textField, char ch) {
            return ch != '\t';
        }
    }
}
