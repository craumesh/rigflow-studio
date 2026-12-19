package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.color.ColorChooser;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SlotColorView extends Container {
    private final Table table;
    final ColorChooser tintColorChooser;
    final ColorChooser darkColorChooser;
    final Array<Color> tintColors = new Array<>();
    final Array<Color> darkColors = new Array<>();
    boolean isAlphaOnlyEdit;
    boolean isUpdatingColors;

    public SlotColorView() {
        this.tintColorChooser = new ColorChooser(new Color(1.0f, 1.0f, 1.0f, 1.0f), true) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public void colorChanged(Color newColor) {
                if (!constructed || tintColors.isEmpty() || isUpdatingColors) {
                    return;
                }
                if (isAlphaOnlyEdit) {
                    Color current = tintColors.first();
                    if (newColor.r != current.r || newColor.g != current.g || newColor.b != current.b) {
                        isAlphaOnlyEdit = false;
                    }
                }
                for (Color color : tintColors) {
                    if (isAlphaOnlyEdit) {
                        color.a = newColor.a;
                        continue;
                    }
                    color.set(newColor);
                }
                TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
                if (treePropertyContainer instanceof SlotEditPanel) {
                    ((SlotEditPanel)treePropertyContainer).slotColorButton.setColor(tintColors.first());
                } else if (treePropertyContainer instanceof MultiSlotEditPanel) {
                    ((MultiSlotEditPanel)treePropertyContainer).slotColorButton.setColor(tintColors.first());
                }
                AnimationKeyStateManager.refreshSlotPanel();
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        };
        this.tintColorChooser.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                isAlphaOnlyEdit = true;
                UndoManager.beginGroup();
                for (Color color : tintColors) {
                    UndoManager.record(color);
                }
                return true;
            }
        });
        this.darkColorChooser = new ColorChooser(new Color(1.0f, 1.0f, 1.0f, 1.0f), false) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public void colorChanged(Color newColor) {
                if (!constructed || darkColors.isEmpty() || isUpdatingColors) {
                    return;
                }
                if (isAlphaOnlyEdit) {
                    Color current = darkColors.first();
                    if (newColor.r != current.r || newColor.g != current.g || newColor.b != current.b) {
                        isAlphaOnlyEdit = false;
                    }
                }
                for (Color color : darkColors) {
                    if (isAlphaOnlyEdit) {
                        color.a = newColor.a;
                        continue;
                    }
                    color.set(newColor);
                }
                TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
                if (treePropertyContainer instanceof SlotEditPanel) {
                    ((SlotEditPanel)treePropertyContainer).slotDarkColorButton.setColor(darkColors.first());
                } else if (treePropertyContainer instanceof MultiSlotEditPanel) {
                    ((MultiSlotEditPanel)treePropertyContainer).slotDarkColorButton.setColor(darkColors.first());
                }
                AnimationKeyStateManager.refreshSlotPanel();
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        };
        this.darkColorChooser.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                isAlphaOnlyEdit = true;
                UndoManager.beginGroup();
                for (Color color : darkColors) {
                    UndoManager.record(color);
                }
                return true;
            }
        });
        this.table = new Table() {
            @Override
            public void layout() {
                int chooserCount = 0;
                if (tintColors.notEmpty()) {
                    ++chooserCount;
                }
                if (darkColors.notEmpty()) {
                    ++chooserCount;
                }
                int rowCount = this.getHeight() > this.getWidth() ? 2 : 1;
                if (this.getChildren().size != chooserCount || chooserCount == 2 && this.getRows() != rowCount) {
                    this.clearChildren();
                    if (chooserCount == 1) {
                        this.add(tintColorChooser);
                        tintColorChooser.center().invalidate();
                    } else if (chooserCount == 2) {
                        this.clearChildren();
                        if (rowCount == 2) {
                            this.add(tintColorChooser).row();
                            this.add(darkColorChooser).space(7.0f).padLeft(27.0f);
                            tintColorChooser.center().invalidate();
                            darkColorChooser.center().invalidate();
                        } else {
                            this.add(tintColorChooser);
                            this.add(darkColorChooser).space(9.0f);
                            tintColorChooser.right().invalidate();
                            darkColorChooser.left().invalidate();
                        }
                    }
                }
                super.layout();
            }
        };
        this.table.background((Drawable)null).pad(4.0f);
        this.setActor(this.table);
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent")).fill().pad(8.0f);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        for (Group parent = this.getParent(); parent != null; parent = parent.getParent()) {
            if (!parent.isVisible()) {
                return;
            }
        }
        this.tintColors.clear();
        this.darkColors.clear();
        TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
        SlotEditPanel slotEditPanel = treePropertyContainer instanceof SlotEditPanel ? (SlotEditPanel)treePropertyContainer : null;
        if (slotEditPanel != null && slotEditPanel.slotModel != null) {
            this.tintColors.add(slotEditPanel.slotModel.getCurrentColor());
            if (slotEditPanel.slotModel.hasDarkColor) {
                this.darkColors.add(slotEditPanel.slotModel.getCurrentDarkColor());
            }
        } else if (treePropertyContainer instanceof MultiSlotEditPanel) {
            MultiSlotEditPanel multiSlotEditPanel = (MultiSlotEditPanel)treePropertyContainer;
            int slotCount = multiSlotEditPanel.slots.size;
            for (int j = 0; j < slotCount; ++j) {
                SlotModel slotModel = multiSlotEditPanel.slots.get(j);
                this.tintColors.add(slotModel.getCurrentColor());
                if (slotModel.hasDarkColor) {
                    this.darkColors.add(slotModel.getCurrentDarkColor());
                }
            }
        } else {
            for (ItemTreeNode itemTreeNode : EditorGlobals.tree.uiSelection) {
                Object nodeObject = itemTreeNode.getValue();
                if (nodeObject instanceof AttachmentModel) {
                    SlotModel slot = ((AttachmentModel)nodeObject).slot;
                    this.tintColors.add(slot.getCurrentColor());
                    if (slot.hasDarkColor) {
                        this.darkColors.add(slot.getCurrentDarkColor());
                    }
                }
            }
        }
        int chooserCount = 0;
        if (this.tintColors.notEmpty()) {
            ++chooserCount;
        }
        if (this.darkColors.notEmpty()) {
            ++chooserCount;
        }
        if (this.table.getChildren().size != chooserCount) {
            this.table.invalidate();
        }
        this.isUpdatingColors = true;
        if (this.tintColors.notEmpty()) {
            this.tintColorChooser.setColor(this.tintColors.first());
        }
        if (this.darkColors.notEmpty()) {
            this.darkColorChooser.setColor(this.darkColors.first());
        }
        this.isUpdatingColors = false;
    }
}

