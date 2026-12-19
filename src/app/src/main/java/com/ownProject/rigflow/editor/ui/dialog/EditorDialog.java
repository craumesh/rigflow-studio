package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Layout;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import java.io.PrintWriter;
import java.io.StringWriter;

public class EditorDialog extends Dialog {
    public boolean dimsBackground = true;
    public boolean autoCenter = true;
    private boolean dismissed;
    public boolean hiding;
    Cell<Container> titleCell;
    private boolean closeOnEscape;
    public boolean animateTitle = true;
    public boolean savePosition = true;
    public boolean useSavedPosition = true;
    EditorCursor editorCursor = EditorCursor.none;
    Actor previousFocus;
    private Throwable openStackTrace;
    private final FocusListener stageFocusListener = new FocusListener() {
        @Override
        public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
            if (EditorGlobals.ui.getTopDialog() != EditorDialog.this) {
                return;
            }
            boolean isInsideDialog = containsActor(actor);
            if (!focused) {
                if (isInsideDialog) {
                    previousFocus = actor;
                }
            } else if (!isInsideDialog) {
                focusEvent.cancel();
            }
        }
    };
    static Value minButtonWidth = new Value() {
        @Override
        public float get(Actor actor) {
            if (actor instanceof Layout) {
                return ((Layout)actor).getPrefWidth();
            }
            return Math.max(47.0f, actor == null ? 0.0f : actor.getWidth());
        }
    };

    public EditorDialog(String title) {
        this(title, true);
    }

    public EditorDialog(String title, boolean hasButtons) {
        super(title, EditorGlobals.skin, hasButtons ? "default" : "noButtons");
        this.closeOnEscape = hasButtons;
        Table titleTable = this.getTitleTable().left().bottom().padBottom(1.0f);
        titleTable.clear();
        Container container = new Container(this.getTitleLabel());
        this.titleCell = titleTable.add(container.pad(0.0f, 10.0f, 2.0f, 10.0f).left()).left();
        this.getContentTable().pad(10.0f, 12.0f, 10.0f, 12.0f).defaults().space(4.0f);
        if (hasButtons) {
            this.getCell(this.getContentTable()).space(0.0f);
            this.getButtonTable().pad(0.0f, 12.0f, 0.0f, 12.0f).defaults().minWidth(minButtonWidth).uniform().fillX().space(8.0f);
            this.getCell(this.getButtonTable()).height(45.0f).space(0.0f);
        } else {
            titleTable.padLeft(-4.0f).padBottom(6.0f);
            this.getButtonTable().remove();
        }
        this.addListener(new DialogOutsideClickListener(this));
    }

    protected void focusDefaultWidget() {
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.hiding) {
            this.editorCursor = EditorCursor.none;
            EditorGlobals.editor.setCursor(this.editorCursor);
            return;
        }
        switch (this.edge) {
            case Align.left:
            case Align.right:
                this.editorCursor = EditorCursor.ew;
                break;
            case Align.top:
            case Align.bottom:
                this.editorCursor = EditorCursor.ns;
                break;
            case Align.top | Align.left:
                this.editorCursor = EditorCursor.nw;
                break;
            case Align.top | Align.right:
                this.editorCursor = EditorCursor.ne;
                break;
            case Align.bottom | Align.left:
                this.editorCursor = EditorCursor.sw;
                break;
            case Align.bottom | Align.right:
                this.editorCursor = EditorCursor.se;
                break;
            default:
                if (this.isDragging()) {
                    this.editorCursor = EditorCursor.move;
                } else if (this.editorCursor != EditorCursor.none) {
                    this.editorCursor = EditorCursor.none;
                } else {
                    return;
                }
        }
        EditorGlobals.editor.setCursor(this.editorCursor);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        float maxTop = EditorGlobals.stage.getHeight() - UiMetrics.TITLE_BAR_HEIGHT;
        if (this.getTop() > maxTop) {
            this.setY(maxTop - this.getHeight());
        }
        EditorDialog topDialog = EditorGlobals.ui.getTopDialog();
        if (topDialog != null && topDialog != this && !topDialog.dimsBackground) {
            parentAlpha = 1.0f - topDialog.getColor().a;
        }
        super.draw(batch, parentAlpha);
    }

    @Override
    public void drawBackground(Batch batch, float alpha, float drawX, float drawY) {
        super.drawBackground(batch, alpha, drawX, drawY);
    }

    @Override
    public void drawStageBackground(Batch batch, float alpha, float drawX, float drawY, float drawWidth, float drawHeight) {
        EditorDialog topDialog = this;
        SnapshotArray<Actor> children = EditorGlobals.stage.getRoot().getChildren();
        for (int i = children.size - 1; i >= 0; --i) {
            Actor dlg = children.get(i);
            if (dlg instanceof EditorDialog && !((EditorDialog)dlg).hiding) {
                topDialog = (EditorDialog)dlg;
                break;
            }
        }
        if (topDialog != this) {
            return;
        }
        boolean hasOtherDimmer = false;
        SnapshotArray<Actor> stageChildren = EditorGlobals.stage.getRoot().getChildren();
        for (int j = stageChildren.size - 1; j >= 0; --j) {
            Actor actor = stageChildren.get(j);
            if (actor instanceof EditorDialog && actor != this && ((EditorDialog)actor).dimsBackground) {
                hasOtherDimmer = true;
                break;
            }
        }
        Color color = EditorGlobals.tempColor(this.getColor());
        if (!this.dimsBackground) {
            color.a = 1.0f - color.a;
            if (!hasOtherDimmer || color.a == 0.0f) {
                return;
            }
        } else if (hasOtherDimmer) {
            color.a = 1.0f;
        }
        color.a *= alpha;
        batch.setColor(color);
        this.getStyle().stageBackground.draw(batch, drawX, drawY, drawWidth, drawHeight);
    }

    @Override
    public Actor hit(float x, float y, boolean touchable) {
        Actor hit = super.hit(x, y, touchable);
        if (hit != this) {
            return hit;
        }
        Vector2 stageCoords = this.localToStageCoordinates(EditorGlobals.tempVec2(x, y));
        return stageCoords.y > EditorGlobals.stage.getHeight() - EditorGlobals.ui.titleBarPanel.getHeight() ? null : this;
    }

    public void skipHideAction() {
        this.dismissed = true;
    }

    public Action getShowAction() {
        return Actions.sequence(Actions.alpha(0.0f, 0.0f, null), Actions.fadeIn(0.12f, Interpolation.fade));
    }

    @Override
    public Dialog show(Stage targetStage) {
        this.show(targetStage, this.getShowAction());
        this.restorePosition();
        targetStage.addCaptureListener(this.stageFocusListener);
        return this;
    }

    public void restorePosition() {
        if (!this.autoCenter) {
            return;
        }
        float dialogX = EditorGlobals.prefs.dialogX;
        float dialogY = EditorGlobals.prefs.dialogY;
        if (!this.useSavedPosition || EditorGlobals.ui.welcomeScreen.showing) {
            dialogX = (EditorGlobals.stage.getWidth() - this.getWidth()) / 2.0f;
            dialogY = (EditorGlobals.stage.getHeight() - this.getHeight()) / 2.0f;
        } else if (dialogX < 0.0f || dialogX >= EditorGlobals.stage.getWidth() || dialogY < 0.0f || dialogY >= EditorGlobals.stage.getHeight()) {
            Stack viewportStack = EditorGlobals.ui.topBar.stack;
            Vector2 stackSize = viewportStack.localToStageCoordinates(EditorGlobals.tempVec2(viewportStack.getWidth(), viewportStack.getHeight()));
            dialogX = (stackSize.x - this.getWidth()) / 2.0f;
            dialogY = (stackSize.y - this.getHeight()) / 2.0f;
        } else {
            dialogX -= this.getWidth() / 2.0f;
            dialogY -= this.getHeight() / 2.0f;
        }
        this.setPosition(Math.round(dialogX), Math.round(dialogY));
    }

    @Override
    public Dialog show(Stage targetStage, Action action) {
        this.openStackTrace = new Throwable();
        this.hiding = false;
        this.setTouchable(Touchable.enabled);
        EditorGlobals.ui.resetStageInput();
        return super.show(targetStage, EditorGlobals.advancedPrefs.animations ? action : null);
    }

    @Override
    public void pack() {
        if (this.autoCenter) {
            super.pack();
            Stage currentStage = this.getStage();
            if (currentStage == null) {
                return;
            }
            if (this.getWidth() > currentStage.getWidth()) {
                this.setWidth(currentStage.getWidth());
            }
            if (this.getHeight() > currentStage.getHeight()) {
                this.setHeight(currentStage.getHeight());
            }
        }
    }

    @Override
    public void hide() {
        if (this.dismissed) {
            this.dismissed = false;
        } else {
            this.hide(this.getHideAction());
        }
    }

    public Action getHideAction() {
        return Actions.fadeOut(0.12f, Interpolation.fade);
    }

    @Override
    public void hide(Action action) {
        EditorGlobals.stage.removeCaptureListener(this.stageFocusListener);
        if (!this.hiding) {
            this.hiding = true;
            this.setTouchable(Touchable.disabled);
            if (this.savePosition && !EditorGlobals.ui.welcomeScreen.showing) {
                int centerX = Math.round(this.getX() + this.getWidth() / 2.0f);
                int centerY = Math.round(this.getY() + this.getHeight() / 2.0f);
                int stageCenterX = Math.round((EditorGlobals.stage.getWidth() - this.getWidth()) / 2.0f);
                int stageCenterY = Math.round((EditorGlobals.stage.getHeight() - this.getHeight()) / 2.0f);
                if (Math.abs(stageCenterX - centerX) < 10 && Math.abs(stageCenterY - centerY) < 10) {
                    centerX = stageCenterX;
                    centerY = stageCenterY;
                }
                EditorGlobals.prefs.dialogX = centerX;
                EditorGlobals.prefs.dialogY = centerY;
            }
        }
        this.openStackTrace = null;
        super.hide(EditorGlobals.advancedPrefs.animations ? action : null);
    }

    public boolean validateNameNotEmpty(EditorDialog parentDialog, String name) {
        if (name.length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name required"), EditorGlobals.localize("Please enter a name."), parentDialog);
            return false;
        }
        return true;
    }

    public boolean containsSlash(EditorDialog parentDialog, String name) {
        if (name.indexOf('/') != -1) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), EditorGlobals.localize("The name must not contain forward slash (/).\nPlease enter a different name."), parentDialog);
            return true;
        }
        return false;
    }

    public boolean containsActor(Actor actor) {
        return actor.isDescendantOf(this);
    }

    @Override
    public final void result(Object result) {
        if (this.hiding) {
            return;
        }
        try {
            this.onResult(result);
        }
        catch (Throwable e) {
            if (this.openStackTrace == null) {
                throw e;
            }
            StringWriter stringWriter = new StringWriter(1024);
            this.openStackTrace.printStackTrace(new PrintWriter(stringWriter));
            throw new RuntimeException("Shown: " + stringWriter, e);
        }
        finally {
            this.openStackTrace = null;
        }
    }

    protected void onResult(Object result) {
    }

    @Override
    public Dialog text(Label label) {
        label.setWidth(Math.min(label.getPrefWidth() + 16.0f, EditorGlobals.scaleCeil(350.0f * EditorGlobals.editor.uiScale)));
        label.setWrap(true);
        label.validate();
        Cell<Label> cell = this.getContentTable().add(label);
        cell.prefWidth(EditorGlobals.ceilSnap(label.getGlyphLayout().width)).fill().expandX();
        return this;
    }

    public static boolean validateUniqueName(EditorDialog editorDialog, String name, SelectableModel item, String conflictMessage) {
        return EditorDialog.validateUniqueNameIn(editorDialog, name, item, item.getNameSiblings(), conflictMessage);
    }

    public static boolean validateUniqueNameIn(EditorDialog editorDialog, String name, Object excluded, Array<? extends NamedItem> items, String conflictMessage) {
        for (NamedItem existing : items) {
            if (existing == excluded || !existing.getItemName().equals(name)) continue;
            if (editorDialog != null) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name conflict"), conflictMessage, editorDialog);
            }
            return false;
        }
        return true;
    }
}

