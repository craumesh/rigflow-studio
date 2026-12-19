package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiFactory;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;

public final class CreditsDialog extends EditorDialog {

    public CreditsDialog() {
        super(EditorGlobals.localize("Credits"));
        this.setResizable(true);
        Table headerTable = new Table(EditorGlobals.skin);
        headerTable.defaults().expandX();
        headerTable.add("ownProject\n").left();
        headerTable.add("Yeo Hyun\n").right().top();
        Table table = new Table(EditorGlobals.skin);
        table.defaults().space(10.0f);
        table.add(headerTable).expandX().fillX().row();
        table.add(UiFactory.hairlineHorizontal()).height(1.0f).fillX().row();
        table.add("Special thanks to Me.").padTop(2.0f).row();
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok", UiStyleNames.BTN_PRIMARY), Boolean.FALSE).key(Keys.ENTER, Boolean.FALSE).key(Keys.SPACE, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().pad(12.0f, 14.0f, 10.0f, 14.0f);
        this.getContentTable().add(table).expand().fill();
    }

    @Override
    public float getPrefWidth() {
        return EditorGlobals.scaleCeil(400.0f);
    }
}
