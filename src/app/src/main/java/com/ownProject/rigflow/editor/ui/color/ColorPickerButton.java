package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFont.Glyph;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.GlyphLayout.GlyphRun;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.ui.VerticalGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.ui.tooltip.HoverTooltipListener;
import com.ownProject.rigflow.editor.ui.widget.EditorDragScrollListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.BoneIconDrawable;
import com.ownProject.rigflow.editor.viewport.BoneLabelWidget;

public final class ColorPickerButton extends Button implements Disableable {
    private Label label;
    BoneIconDrawable boneIcon;
    Array<BoneModel> items = new Array<>(0);
    HoverTooltipListener tooltipListener;
    final VerticalGroup boneList = new VerticalGroup();
    ClickListener selectBoneListener;

    public ColorPickerButton(boolean reorderable) {
        super(EditorGlobals.skin, "select");
        this.boneIcon = new BoneIconDrawable(null);
        this.label = new Label("", EditorGlobals.skin);
        this.label.setEllipsis(true);
        this.label.pack();
        this.padLeft(4.0f).left().defaults().space(4.0f);
        this.add(new ImageWidget(this.boneIcon, Scaling.none)).minWidth(Value.prefWidth);
        this.add(this.label).minWidth(0.0f);
        float spacing = -2.0f;
        VerticalGroup group = this.boneList.grow();
        group.padTop(spacing);
        group.padLeft(spacing);
        group.padBottom(spacing);
        group.padRight(spacing);
        this.boneList.addListener(new DragListener() {
            private Actor draggedActor;
            private boolean recorded;

            @Override
            public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                if (!reorderable) {
                    this.cancel();
                    return;
                }
                selectBoneListener.cancel();
                this.draggedActor = findActor(boneList.hit(this.getTouchDownX(), this.getTouchDownY(), true));
                this.recorded = false;
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.recorded) {
                    this.recorded = false;
                    UndoManager.commitGroup();
                }
                this.draggedActor = null;
            }

            @Override
            public void drag(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.draggedActor == null) {
                    return;
                }
                Actor target = findActor(boneList.hit(x, y, true));
                if (target == null || target == this.draggedActor) {
                    return;
                }
                SnapshotArray<Actor> snapshotArray = boneList.getChildren();
                int fromIndex = snapshotArray.indexOf(this.draggedActor, true);
                int toIndex = snapshotArray.indexOf(target, true);
                snapshotArray.removeIndex(fromIndex);
                snapshotArray.insert(toIndex, this.draggedActor);
                boneList.invalidate();
                // items is the constraint's own bone list.
                if (!this.recorded) {
                    this.recorded = true;
                    UndoManager.beginAndRecord(items);
                }
                items.insert(toIndex, items.removeIndex(fromIndex));
                boneIcon.boneModel = items.first();
                updateLabel();
            }
        });
        this.selectBoneListener = new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                Actor target = findActor(boneList.hit(x, y, true));
                if (target == null) {
                    return;
                }
                BoneModel bone = items.get(boneList.getChildren().indexOf(target, true));
                EditorGlobals.tree.selectItem(bone, true);
                EditorGlobals.editor.selectionMgr.selectOnly(bone);
            }
        };
        this.boneList.addListener(this.selectBoneListener);
        this.tooltipListener = new HoverTooltipListener(this, false) {
            @Override
            protected void updatePosition() {
                super.updatePosition();
                this.container.setWidth(getWidth());
            }

            @Override
            public void showPopup() {
                super.showPopup();
                setChecked(true);
            }

            @Override
            public void hidePopup() {
                super.hidePopup();
                setChecked(false);
            }
        };
        this.tooltipListener.offsetX = 1.0f;
        this.tooltipListener.scrollPane.setFlickScroll(false);
        this.tooltipListener.scrollPane.addListener(new EditorDragScrollListener(this.tooltipListener.scrollPane));
        this.tooltipListener.table.add(this.boneList).growX();
        this.addListener(this.tooltipListener);
        this.setTouchable(Touchable.enabled);
        this.addListener(new ClickListener(-1) {
            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                super.mouseMoved(inputEvent, x, y);
                BoneModel boneAt;
                EditorGlobals.actions.labelHoverTarget = boneAt = getBoneAt(x);
                if (boneAt != null) {
                    EditorGlobals.tree.clearHighlights(true);
                    EditorGlobals.tree.addHighlight(true, boneAt);
                }
                return false;
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                super.exit(inputEvent, x, y, pointer, actor);
                if (pointer != -1) {
                    return;
                }
                if (actor != null && isAscendantOf(actor)) {
                    return;
                }
                EditorGlobals.actions.labelHoverTarget = null;
                EditorGlobals.tree.clearHighlights(true);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (this.getPressedButton() == Input.Buttons.RIGHT) {
                    BoneModel bone = getBoneAt(x);
                    if (bone == null) {
                        return;
                    }
                    BoneModel selected = bone;
                    EditorGlobals.tree.selectItem(selected, true);
                    EditorGlobals.editor.selectionMgr.selectOnly(bone);
                    return;
                }
                if (isChecked()) {
                    tooltipListener.showPopup();
                } else {
                    tooltipListener.hidePopup();
                }
            }
        });
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.boneList.getChildren().size != this.items.size) {
            this.setBones(this.items);
        }
        super.draw(batch, parentAlpha);
    }

     Actor findActor(Actor actor) {
        if (actor == null) {
            return null;
        }
        while (actor.getParent() != this.boneList) {
            actor = actor.getParent();
        }
        return actor;
    }

     void updateLabel() {
        CharArray builder = new CharArray(32);
        builder.append(this.items.get(0).name);
        int count = this.items.size;
        for (int j = 1; j < count; ++j) {
            builder.append(", ");
            builder.append(this.items.get(j).name);
        }
        this.label.setText(builder.toString() + " ");
    }

    public void setBones(Array<BoneModel> bones) {
        this.items = bones;
        this.boneList.clearChildren();
        if (this.items.isEmpty()) {
            this.boneIcon.boneModel = null;
            this.label.setText("");
            return;
        }
        this.boneIcon.boneModel = this.items.first();
        this.updateLabel();
        for (BoneModel bone : this.items) {
            BoneLabelWidget boneLabelWidget = new BoneLabelWidget(true);
            boneLabelWidget.padTop(-1.0f).padBottom(1.0f);
            boneLabelWidget.setBone(bone);
            this.boneList.addActor(boneLabelWidget);
        }
        this.tooltipListener.container.pack();
    }

     BoneModel getBoneAt(float x) {
        if (this.items.isEmpty()) {
            return null;
        }
        GlyphLayout glyphLayout = this.label.getGlyphLayout();
        if (glyphLayout.runs.isEmpty()) {
            return null;
        }
        x -= this.label.getX();
        GlyphLayout.GlyphRun glyphRun = glyphLayout.runs.first();
        Array<BitmapFont.Glyph> glyphs = glyphRun.glyphs;
        FloatArray xAdvances = glyphRun.xAdvances;
        float advance = 0.0f;
        int boneIndex = 0;
        int count = xAdvances.size - 1;
        for (int j = 0; j < count; ++j) {
            advance += xAdvances.get(j);
            if (x < advance) {
                break;
            }
            if (j <= 0 || glyphs.get(j - 1).id != 44) continue;
            ++boneIndex;
        }
        if (boneIndex == -1) {
            return null;
        }
        if (boneIndex >= this.items.size) {
            return this.items.first();
        }
        return this.items.get(boneIndex);
    }

}
