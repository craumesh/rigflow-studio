package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class EditorList<T> extends List<T> {
    private final Selection syncHelper = new Selection(this);
    final IntArray highlightedIndices = new IntArray();

    public EditorList() {
        super(EditorGlobals.skin);
        this.setSelection(this.syncHelper);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        Drawable overDrawable = this.getStyle().over;
        if (this.syncHelper.contains(this.getOverItem())) {
            this.getStyle().over = null;
        }
        this.syncHelper.isDrawing = true;
        super.draw(batch, parentAlpha);
        this.syncHelper.isDrawing = false;
        this.getStyle().over = overDrawable;
    }

    @Override
    public final void drawBackground(Batch batch, float parentAlpha) {
        super.drawBackground(batch, parentAlpha);
        if (this.highlightedIndices.isEmpty()) {
            return;
        }
        Drawable selectionDrawable = this.getStyle().selection;
        float itemHeight = this.getItemHeight();
        float drawX = this.getX();
        float drawY = this.getY();
        float width = this.getWidth();
        float height = this.getHeight();
        int rangeStart = this.highlightedIndices.first();
        int rangeEnd = rangeStart;
        int count = this.highlightedIndices.size;
        for (int j = 1; j < count; ++j) {
            int index = this.highlightedIndices.get(j);
            if (index == rangeEnd + 1) {
                rangeEnd = index;
                continue;
            }
            selectionDrawable.draw(batch, drawX, drawY + height - itemHeight * (rangeEnd + 1), width, itemHeight * (rangeEnd - rangeStart + 1));
            rangeStart = rangeEnd = index;
        }
        selectionDrawable.draw(batch, drawX, drawY + height - itemHeight * (rangeEnd + 1), width, itemHeight * (rangeEnd - rangeStart + 1));
    }

    static final class Selection extends ArraySelection {
        public boolean isDrawing;
        private boolean isValidating;
        private EditorList editorList;

        public Selection(EditorList editorList) {
            super(editorList.getItems());
            this.editorList = editorList;
        }

        @Override
        public void clear() {
            this.editorList.highlightedIndices.size = 0;
            super.clear();
        }

        @Override
        public void validate() {
            this.isValidating = true;
            super.validate();
            this.isValidating = false;
            this.changed();
        }

        @Override
        public void changed() {
            super.changed();
            if (this.isValidating) {
                return;
            }
            Array items = this.editorList.getItems();
            OrderedSet selected = this.items();
            this.editorList.highlightedIndices.size = 0;
            this.editorList.highlightedIndices.ensureCapacity(selected.size);
            for (Object item : selected) {
                this.editorList.highlightedIndices.add(items.indexOf(item, true));
            }
            this.editorList.highlightedIndices.sort();
        }

        @Override
        public boolean contains(Object obj) {
            if (this.isDrawing) {
                return false;
            }
            return super.contains(obj);
        }
    }
}
