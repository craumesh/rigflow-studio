package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.utils.Array;

/**
 * {@link ButtonGroup} with the check rules of the libGDX version the editor was written against.
 * <p>
 * When a new button is checked, libGDX 1.14 unchecks the previous one and refuses the new check if a listener
 * re-checks the previous button (it retries, then gives up). The editor's tool buttons do exactly that: unchecking
 * the current tool refreshes the toolbar, which re-checks the button of the tool that is still active. The old
 * group unchecked the previous button once and then always accepted the new one, whose own listener then switched
 * the tool. This class keeps that behaviour; libGDX's private bookkeeping is replaced by the fields below.
 */
public class EditorButtonGroup<T extends Button> extends ButtonGroup<T> {
    private final Array<T> checkedButtons = new Array<>(1);
    private int minCheckCount;
    private int maxCheckCount = 1;
    private boolean uncheckLast = true;
    private T lastChecked;

    public EditorButtonGroup() {
        this.setMinCheckCount(1);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public EditorButtonGroup(T... buttons) {
        this.setMinCheckCount(0);
        this.add(buttons);
        this.setMinCheckCount(1);
    }

    @Override
    protected boolean canCheck(T button, boolean newState) {
        if (button.isChecked() == newState) {
            return false;
        }
        if (!newState) {
            if (this.checkedButtons.size <= this.minCheckCount) {
                return false;
            }
            this.checkedButtons.removeValue(button, true);
        } else {
            if (this.maxCheckCount != -1 && this.checkedButtons.size >= this.maxCheckCount) {
                if (!this.uncheckLast) {
                    return false;
                }
                int old = this.minCheckCount;
                this.minCheckCount = 0;
                T previous = this.lastChecked;
                previous.setChecked(false);
                if (previous.isChecked()) {
                    // A listener re-checked it (the toolbar refresh re-checks the still-active tool's button). Uncheck
                    // it once more without events; otherwise the previous tool's button stays highlighted next to the
                    // new one once the new button's listener switches the tool.
                    boolean events = previous.getProgrammaticChangeEvents();
                    previous.setProgrammaticChangeEvents(false);
                    previous.setChecked(false);
                    previous.setProgrammaticChangeEvents(events);
                }
                this.minCheckCount = old;
            }
            // Unchecking the previous button refreshes the toolbar, which may check this button already (the tool was
            // switched before its button): it is in the list then, and a second entry would let a later click uncheck it.
            if (!this.checkedButtons.contains(button, true)) this.checkedButtons.add(button);
            this.lastChecked = button;
        }
        return true;
    }

    @Override
    public void remove(T button) {
        super.remove(button);
        this.checkedButtons.removeValue(button, true);
        if (this.lastChecked == button) {
            this.lastChecked = this.checkedButtons.size > 0 ? this.checkedButtons.peek() : null;
        }
    }

    @Override
    public void clear() {
        super.clear();
        this.checkedButtons.clear();
        this.lastChecked = null;
    }

    @Override
    public void uncheckAll() {
        int old = this.minCheckCount;
        this.minCheckCount = 0;
        Array<T> buttons = this.getButtons();
        for (int i = 0, n = buttons.size; i < n; i++) {
            buttons.get(i).setChecked(false);
        }
        this.minCheckCount = old;
    }

    @Override
    public T getChecked() {
        return this.checkedButtons.size > 0 ? this.checkedButtons.get(0) : null;
    }

    @Override
    public int getCheckedIndex() {
        return this.checkedButtons.size > 0 ? this.getButtons().indexOf(this.checkedButtons.get(0), true) : -1;
    }

    @Override
    public Array<T> getAllChecked() {
        return this.checkedButtons;
    }

    @Override
    public void setMinCheckCount(int minCheckCount) {
        this.minCheckCount = minCheckCount;
        super.setMinCheckCount(minCheckCount); // ButtonGroup.add() reads its own copy to pre-check buttons
    }

    @Override
    public void setMaxCheckCount(int maxCheckCount) {
        if (maxCheckCount == 0) {
            maxCheckCount = -1;
        }
        this.maxCheckCount = maxCheckCount;
        super.setMaxCheckCount(maxCheckCount);
    }

    @Override
    public void setUncheckLast(boolean uncheckLast) {
        this.uncheckLast = uncheckLast;
        super.setUncheckLast(uncheckLast);
    }
}
