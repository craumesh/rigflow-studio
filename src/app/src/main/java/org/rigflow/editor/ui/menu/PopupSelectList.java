package org.rigflow.editor.ui.menu;

import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import org.rigflow.editor.ui.widget.MultiSelectList;

final class PopupSelectList extends MultiSelectList {

    PopupSelectList(PopupScrollPane scrollPane, ListStyle style) {
        super(scrollPane.ownerList, style);
    }

    @Override
    protected String itemToString(Object item) {
        return item.toString();
    }
}

