package org.rigflow.editor.ui.menu;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Interpolation.SwingOut;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.widget.ImageWidget;

public class PopupMenuTable extends Table {
    public static final Interpolation showInterpolation = Interpolation.pow2Out;
    public static Interpolation submenuInterpolation = Interpolation.pow2Out;
    public static final Interpolation hideInterpolation = Interpolation.pow3In;
    public static final Color shortcutColor = new Color(UiTheme.OBSIDIAN.textMuted);
    static final Vector2 stagePosition = new Vector2();
    public boolean isHidden = true;
    final Array<MainMenuSection> submenus = new Array<>();
    protected final Color separatorColor = new Color(UiTheme.OBSIDIAN.borderDefault);
    private InputListener dismissListener = new InputListener() {
        @Override
        public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
            Actor target = event.getTarget();
            if (isAscendantOf(target) || isAnchorTarget(target)) {
                return false;
            }
            for (Table submenu : submenus) {
                if (!submenu.isAscendantOf(target)) continue;
                return false;
            }
            hideMenu();
            return false;
        }

        @Override
        public boolean keyDown(InputEvent event, int keycode) {
            if (keycode != Keys.ESCAPE && keycode != Keys.SPACE && keycode != Keys.ENTER) {
                return handleKeyDown(keycode);
            }
            hideMenu();
            return false;
        }
    };

    public PopupMenuTable() {
        super(EditorGlobals.skin);
        this.setTouchable(Touchable.enabled);
        this.setClip(true);
    }

    public final void addSeparator() {
        this.row();
        this.add(new ImageWidget(EditorGlobals.skin.newDrawable("white", this.separatorColor))).fillX().pad(4.0f, 6.0f, 4.0f, 6.0f).height(1.0f);
    }

    private TextButton addIcon(String iconName, TextButton button) {
        SnapshotArray<Actor> children = button.getChildren();
        Actor labelActor = children.first();
        Actor shortcutActor = children.size > 1 ? children.get(1) : null;
        button.clearChildren();
        button.add(new ImageWidget(EditorGlobals.skin.getDrawable("icon-" + iconName))).padBottom(-2.0f).padRight(8.0f);
        button.add(labelActor).expandX().left();
        if (shortcutActor != null) {
            Cell<Actor> cell = button.add(shortcutActor).space(15.0f);
            if (shortcutActor instanceof ImageWidget) {
                cell.padBottom(-1.0f);
            }
        }
        return button;
    }

    public final TextButton addIconItem(String icon, String text, String shortcut, String styleName, ChangeListener changeListener) {
        return this.addIcon(icon, this.addItem(text, shortcut, styleName, changeListener));
    }

    public final TextButton addItem(String text, String shortcut, String styleName, ChangeListener changeListener) {
        TextButton button = new TextButton(text, EditorGlobals.skin, styleName);
        button.pad(3.0f, 8.0f, 4.0f, 8.0f);
        button.clearChildren();
        TextButton table = button;
        table.add(table.getLabel()).expandX().left();
        if (shortcut != null) {
            button.add(shortcut, "default", shortcutColor).space(15.0f);
        }
        button.addListener(changeListener);
        this.row();
        this.add(button).expandX().fillX();
        return button;
    }

    public final TextButton addSubmenu(String icon, String text, String styleName, MainMenuSection submenu) {
        TextButton button = new TextButton(text, EditorGlobals.skin, styleName);
        TextButton.TextButtonStyle textButtonStyle = new TextButtonStyle(button.getStyle());
        textButtonStyle.down = null;
        button.setStyle(textButtonStyle);
        button.clearChildren();
        button.pad(3.0f, 8.0f, 4.0f, 8.0f);
        TextButton textButton = button;
        textButton.add(textButton.getLabel()).expandX().left();
        button.add(new ImageWidget(EditorGlobals.skin.newDrawable("icon-arrowRight", 1.0f, 1.0f, 1.0f, 0.6f), Scaling.none)).padBottom(-1.0f);
        button.addListener(new MenuButtonHoverListener(this, button, submenu));
        this.row();
        this.add(button).expandX().fillX();
        this.submenus.add(submenu);
        return this.addIcon(icon, button);
    }

    public boolean showMenu() {
        if (!this.hasParent()) {
            this.isHidden = true;
        }
        if (!this.isHidden) {
            return false;
        }
        this.isHidden = false;
        this.setTouchable(Touchable.enabled);
        if (this == EditorGlobals.ui.mainMenu ? !EditorGlobals.ui.hasNoOpenDialog() : EditorGlobals.ui.isDialogOpen()) {
            return false;
        }
        EditorGlobals.finishActions(this);
        EditorGlobals.stage.setKeyboardFocus(this);
        EditorGlobals.stage.addCaptureListener(this.dismissListener);
        EditorGlobals.stage.addActor(this);
        return true;
    }

    public boolean hideMenu() {
        if (this.isHidden) {
            return false;
        }
        this.isHidden = true;
        this.setTouchable(Touchable.disabled);
        if (!this.hasParent()) {
            return false;
        }
        EditorGlobals.finishActions(this);
        for (MainMenuSection submenu : this.submenus) {
            submenu.hideAfter(0.0f);
        }
        EditorGlobals.stage.removeCaptureListener(this.dismissListener);
        return true;
    }

    protected boolean isAnchorTarget(Actor target) {
        return false;
    }

    public boolean handleKeyDown(int keycode) {
        return false;
    }

    public static final class MenuButtonHoverListener extends InputListener {
        private TextButton button;
        private MainMenuSection submenu;
        private PopupMenuTable menu;

        public MenuButtonHoverListener(PopupMenuTable parentMenu, TextButton menuButton, MainMenuSection menuSection) {
            this.menu = parentMenu;
            this.button = menuButton;
            this.submenu = menuSection;
        }

        @Override
        public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (this.menu.isHidden) {
                return;
            }
            if (this.button.isDisabled()) {
                return;
            }
            if (fromActor != null && fromActor.isDescendantOf(this.button)) {
                return;
            }
            this.submenu.showForButton(this.button);
        }

        @Override
        public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
            if (this.menu.isHidden) {
                return;
            }
            if (this.button.isDisabled()) {
                return;
            }
            if (toActor != null && toActor.isDescendantOf(this.button)) {
                return;
            }
            if (this.submenu.isOpening) {
                this.submenu.clearActions();
                this.submenu.isOpening = false;
                this.submenu.hideAfter(0.0f);
            } else {
                this.submenu.hideAfter(0.4f);
            }
        }
    }
}
