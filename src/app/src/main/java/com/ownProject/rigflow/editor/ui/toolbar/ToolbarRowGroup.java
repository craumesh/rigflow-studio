package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.scenes.scene2d.utils.Layout;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.SnapshotArray;

public class ToolbarRowGroup extends WidgetGroup {
    private float prefWidth;
    private float prefHeight;
    private float lastPrefHeight;
    private boolean sizeInvalid = true;
    private FloatArray rowSizes;
    public int align = Align.left;
    public int rowAlign;

    private boolean round = true;
    public boolean wrap;
    public boolean expand;
    public float space;
    public float wrapSpace;
    public float fill;

    public float padLeft;
    public float padBottom;
    public float padRight;

    public ToolbarRowGroup() {
        this.setTouchable(Touchable.childrenOnly);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.sizeInvalid = true;
    }

    private void computeSize() {
        this.sizeInvalid = false;
        SnapshotArray<Actor> children = this.getChildren();
        int count = children.size;
        this.prefHeight = 0.0f;
        if (this.wrap) {
            this.prefWidth = 0.0f;
            if (this.rowSizes == null) {
                this.rowSizes = new FloatArray();
            } else {
                this.rowSizes.size = 0;
            }
            FloatArray rows = this.rowSizes;
            float spacing = this.space;
            float wrapSpacing = this.wrapSpace;
            float padHorizontal = this.padLeft + this.padRight;
            float maxWidth = this.getWidth() - padHorizontal;
            float rowWidth = 0.0f;
            float totalHeight = 0.0f;
            float rowHeight = 0.0f;
            for (int index = 0; index < count; ++index) {
                Actor actor = children.get(index);
                float width;
                float height;
                if (actor instanceof Layout) {
                    Layout layout = (Layout)actor;
                    width = layout.getPrefWidth();
                    if (width > maxWidth) {
                        width = Math.max(maxWidth, layout.getMinWidth());
                    }
                    height = layout.getPrefHeight();
                } else {
                    width = actor.getWidth();
                    height = actor.getHeight();
                }
                float spaceWidth = width + (rowWidth > 0.0f ? spacing : 0.0f);
                if (rowWidth + spaceWidth > maxWidth && rowWidth > 0.0f) {
                    rows.add(rowWidth);
                    rows.add(rowHeight);
                    this.prefWidth = Math.max(this.prefWidth, rowWidth + padHorizontal);
                    if (totalHeight > 0.0f) {
                        totalHeight += wrapSpacing;
                    }
                    totalHeight += rowHeight;
                    rowHeight = 0.0f;
                    rowWidth = 0.0f;
                    spaceWidth = width;
                }
                rowWidth += spaceWidth;
                rowHeight = Math.max(rowHeight, height);
            }
            rows.add(rowWidth);
            rows.add(rowHeight);
            this.prefWidth = Math.max(this.prefWidth, rowWidth + padHorizontal);
            if (totalHeight > 0.0f) {
                totalHeight += wrapSpacing;
            }
            this.prefHeight = Math.max(this.prefHeight, totalHeight + rowHeight);
        } else {
            this.prefWidth = this.padLeft + this.padRight + this.space * (count - 1);
            for (int j = 0; j < count; ++j) {
                Actor child = children.get(j);
                if (child instanceof Layout) {
                    Layout childLayout = (Layout)child;
                    this.prefWidth += childLayout.getPrefWidth();
                    this.prefHeight = Math.max(this.prefHeight, childLayout.getPrefHeight());
                    continue;
                }
                this.prefWidth += child.getWidth();
                this.prefHeight = Math.max(this.prefHeight, child.getHeight());
            }
        }
        this.prefHeight += this.padBottom;
        if (this.round) {
            this.prefWidth = Math.round(this.prefWidth);
            this.prefHeight = Math.round(this.prefHeight);
        }
    }

    @Override
    public void layout() {
        if (this.sizeInvalid) {
            this.computeSize();
        }
        if (this.wrap) {
            float groupPrefHeight = this.getPrefHeight();
            if (groupPrefHeight != this.lastPrefHeight) {
                this.lastPrefHeight = groupPrefHeight;
                this.invalidateHierarchy();
            }
            int currentAlign = this.align;
            boolean shouldRound = this.round;
            float spacing = this.space;
            float fillAmount = this.fill;
            float wrapSpacing = this.wrapSpace;
            float maxRowWidth = this.prefWidth - this.padLeft - this.padRight;
            float y = groupPrefHeight;
            float groupWidth = this.getWidth();
            float startX = this.padLeft;
            float x = 0.0f;
            float rowHeight = 0.0f;
            if ((currentAlign & Align.top) != 0) {
                y += this.getHeight() - groupPrefHeight;
            } else if ((currentAlign & Align.bottom) == 0) {
                y += (this.getHeight() - groupPrefHeight) / 2.0f;
            }
            if ((currentAlign & Align.right) != 0) {
                startX += groupWidth - this.prefWidth;
            } else if ((currentAlign & Align.left) == 0) {
                startX += (groupWidth - this.prefWidth) / 2.0f;
            }
            groupWidth -= this.padRight;
            currentAlign = this.rowAlign;
            FloatArray rows = this.rowSizes;
            SnapshotArray<Actor> children = this.getChildren();
            int rowIndex = 0;
            for (int index = 0, n = children.size; index < n; ++index) {
                Actor actor = children.get(index);
                Layout layout = null;
                float childWidth;
                float childHeight;
                if (actor instanceof Layout) {
                    layout = (Layout)actor;
                    childWidth = layout.getPrefWidth();
                    if (childWidth > groupWidth) {
                        childWidth = Math.max(groupWidth, layout.getMinWidth());
                    }
                    childHeight = layout.getPrefHeight();
                } else {
                    childWidth = actor.getWidth();
                    childHeight = actor.getHeight();
                }
                if (x + childWidth > groupWidth || rowIndex == 0) {
                    x = startX;
                    if ((currentAlign & Align.right) != 0) {
                        x += maxRowWidth - rows.get(rowIndex);
                    } else if ((currentAlign & Align.left) == 0) {
                        x += (maxRowWidth - rows.get(rowIndex)) / 2.0f;
                    }
                    rowHeight = rows.get(rowIndex + 1);
                    if (rowIndex > 0) {
                        y -= wrapSpacing;
                    }
                    y -= rowHeight;
                    rowIndex += 2;
                }
                if (fillAmount > 0.0f) {
                    childHeight = rowHeight * fillAmount;
                }
                float childY;
                if (layout != null) {
                    childHeight = Math.max(childHeight, layout.getMinHeight());
                    childY = layout.getMaxHeight();
                    if (childY > 0.0f && childHeight > childY) {
                        childHeight = childY;
                    }
                }
                childY = y;
                if ((currentAlign & Align.top) != 0) {
                    childY += rowHeight - childHeight;
                } else if ((currentAlign & Align.bottom) == 0) {
                    childY += (rowHeight - childHeight) / 2.0f;
                }
                if (shouldRound) {
                    actor.setBounds(Math.round(x), Math.round(childY), Math.round(childWidth), Math.round(childHeight));
                } else {
                    actor.setBounds(x, childY, childWidth, childHeight);
                }
                x += childWidth + spacing;
                if (layout != null) {
                    layout.validate();
                }
            }
            return;
        }
        boolean singleRound = this.round;
        int singleAlign = this.align;
        float singleSpace = this.space;
        float startY = this.padBottom;
        float singleFill = this.fill;
        float singleRowHeight = (this.expand ? this.getHeight() : this.prefHeight) - startY;
        float singleX = this.padLeft;
        if ((singleAlign & Align.right) != 0) {
            singleX += this.getWidth() - this.prefWidth;
        } else if ((singleAlign & Align.left) == 0) {
            singleX += (this.getWidth() - this.prefWidth) / 2.0f;
        }
        if ((singleAlign & Align.bottom) == 0) {
            startY = (singleAlign & Align.top) != 0 ? this.getHeight() - singleRowHeight : (startY += (this.getHeight() - startY - singleRowHeight) / 2.0f);
        }
        singleAlign = this.rowAlign;
        SnapshotArray<Actor> singleChildren = this.getChildren();
        for (int singleIndex = 0, n = singleChildren.size; singleIndex < n; ++singleIndex) {
            Actor singleChild = singleChildren.get(singleIndex);
            Layout singleLayout = null;
            float singleChildWidth;
            float singleChildHeight;
            if (singleChild instanceof Layout) {
                singleLayout = (Layout)singleChild;
                singleChildWidth = singleLayout.getPrefWidth();
                singleChildHeight = singleLayout.getPrefHeight();
            } else {
                singleChildWidth = singleChild.getWidth();
                singleChildHeight = singleChild.getHeight();
            }
            if (singleFill > 0.0f) {
                singleChildHeight = singleRowHeight * singleFill;
            }
            float singleY;
            if (singleLayout != null) {
                singleChildHeight = Math.max(singleChildHeight, singleLayout.getMinHeight());
                singleY = singleLayout.getMaxHeight();
                if (singleY > 0.0f && singleChildHeight > singleY) {
                    singleChildHeight = singleY;
                }
            }
            singleY = startY;
            if ((singleAlign & Align.top) != 0) {
                singleY += singleRowHeight - singleChildHeight;
            } else if ((singleAlign & Align.bottom) == 0) {
                singleY += (singleRowHeight - singleChildHeight) / 2.0f;
            }
            if (singleRound) {
                singleChild.setBounds(Math.round(singleX), Math.round(singleY), Math.round(singleChildWidth), Math.round(singleChildHeight));
            } else {
                singleChild.setBounds(singleX, singleY, singleChildWidth, singleChildHeight);
            }
            singleX += singleChildWidth + singleSpace;
            if (singleLayout != null) {
                singleLayout.validate();
            }
        }
    }

    @Override
    public float getPrefWidth() {
        if (this.wrap) {
            return 0.0f;
        }
        if (this.sizeInvalid) {
            this.computeSize();
        }
        return this.prefWidth;
    }

    @Override
    public float getPrefHeight() {
        if (this.sizeInvalid) {
            this.computeSize();
        }
        return this.prefHeight;
    }

    @Override
    public void drawDebugBounds(ShapeRenderer shapeRenderer) {
        super.drawDebugBounds(shapeRenderer);
        if (!this.getDebug()) {
            return;
        }
        shapeRenderer.set(ShapeType.Line);
        if (this.getStage() != null) {
            Stage stage = this.getStage();
            shapeRenderer.setColor(stage.getDebugColor());
        }
        shapeRenderer.rect(this.getX() + this.padLeft, this.getY() + this.padBottom, this.getOriginX(), this.getOriginY(), this.getWidth() - this.padLeft - this.padRight, this.getHeight() - this.padBottom, this.getScaleX(), this.getScaleY(), this.getRotation());
    }
}

