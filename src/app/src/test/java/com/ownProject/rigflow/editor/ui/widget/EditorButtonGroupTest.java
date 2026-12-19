package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The tool buttons re-check the active tool's button while it is being unchecked (the toolbar refresh runs inside
 * the change event). The editor's old ButtonGroup still accepted the newly clicked button; libGDX 1.14's refuses it,
 * which left the Create/Translate/... tools impossible to select.
 * <p>
 * Second defect: unchecking the previous button runs the toolbar refresh inside its change event, and that refresh may
 * check the new button before the outer check does (the tool was switched before its button). The inner check listed
 * the new button, the outer check listed it again, and the duplicate broke minCheckCount (a click on the checked
 * button unchecked it) and let getChecked()/getAllChecked() return an unchecked button. The scene is two buttons
 * A (checked) and B where A's listener checks B when A is unchecked, then B.setChecked(true) from outside.
 */
public class EditorButtonGroupTest {
    private static Button button() {
        Headless.files();
        return new Button(new Button.ButtonStyle());
    }

    /** Wires two buttons like the toolbar: unchecking the active tool's button re-checks it until the tool changes. */
    private static Button[] toolbar(ButtonGroup<Button> group) {
        Button active = button(), clicked = button();
        active.setChecked(true);
        group.add(active, clicked);
        final boolean[] activeToolIsFirst = {true};
        active.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (!active.isChecked() && activeToolIsFirst[0]) active.setChecked(true); // toolbar refresh
            }
        });
        clicked.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (clicked.isChecked()) activeToolIsFirst[0] = false; // switchTool
            }
        });
        return new Button[]{active, clicked};
    }

    @Test
    public void clickedToolIsSelectedEvenWhenTheRefreshRechecksTheOldOne() {
        Button[] b = toolbar(new EditorButtonGroup<>());
        b[1].setChecked(true);
        assertTrue("the clicked tool button is checked", b[1].isChecked());
        assertFalse("the previous tool button is not left checked", b[0].isChecked());
    }

    @Test
    public void libgdxGroupRefusesTheSameClick() {
        // Documents why EditorButtonGroup exists: with libGDX 1.14's ButtonGroup the click is rejected.
        Button[] b = toolbar(new ButtonGroup<>());
        b[1].setChecked(true);
        assertFalse("libGDX 1.14 ButtonGroup refuses the new button", b[1].isChecked());
    }

    @Test
    public void plainGroupStaysExclusive() {
        Button a = button(), b = button(), c = button();
        a.setChecked(true);
        EditorButtonGroup<Button> group = new EditorButtonGroup<>(a, b, c);
        c.setChecked(true);
        assertFalse("previous button unchecked", a.isChecked());
        assertTrue("new button checked", c.isChecked());
        assertSame("getChecked", c, group.getChecked());
        assertEquals("one checked button", 1, group.getAllChecked().size);
        assertEquals("checked index", 2, group.getCheckedIndex());
    }

    @Test
    public void minCheckCountKeepsTheLastButton() {
        Button a = button(), b = button();
        a.setChecked(true);
        new EditorButtonGroup<>(a, b);
        a.setChecked(false);
        assertTrue("the only checked button cannot be unchecked", a.isChecked());
    }

    @Test
    public void constructorDoesNotCheckAnything() {
        Button a = button(), b = button();
        EditorButtonGroup<Button> group = new EditorButtonGroup<>(a, b);
        assertFalse("first button left unchecked, as with the old group", a.isChecked());
        assertNull("no checked button", group.getChecked());
    }

    /**
     * A listener on the unchecked button checks the new button first (the toolbar refresh checks the button of the
     * tool that was already switched). The inner check lists the new button, and the outer check must not list it a
     * second time. A duplicate entry would break minCheckCount (the checked button could be unchecked by a click)
     * and getChecked()/getAllChecked() could return a button that is not checked.
     */
    @Test
    public void listenerCheckingTheNewButtonFirstListsItOnce() {
        Button a = button(), b = button();
        EditorButtonGroup<Button> group = new EditorButtonGroup<>(a, b);
        assertFalse("constructor leaves the first button unchecked", a.isChecked());
        assertEquals("nothing listed after construction", 0, group.getAllChecked().size);
        a.setChecked(true);
        assertTrue("a checked", a.isChecked());
        assertEquals("only a listed", 1, group.getAllChecked().size);

        ChangeListener recheck = new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (!a.isChecked()) b.setChecked(true);
            }
        };
        a.addListener(recheck);
        b.setChecked(true);

        assertTrue("b checked", b.isChecked());
        assertFalse("a not checked", a.isChecked());
        assertEquals("b listed once", 1, group.getAllChecked().size);
        assertSame("the listed button is b", b, group.getAllChecked().first());
        assertSame("getChecked", b, group.getChecked());
        assertEquals("checked index", 1, group.getCheckedIndex());

        b.setChecked(false);
        assertTrue("the last checked button cannot be unchecked", b.isChecked());
        assertEquals("still listed once", 1, group.getAllChecked().size);
        assertSame("still b", b, group.getChecked());

        a.removeListener(recheck);
        a.setChecked(true);
        assertTrue("a checked again", a.isChecked());
        assertFalse("b unchecked", b.isChecked());
        assertEquals("only a listed", 1, group.getAllChecked().size);
        assertSame("the listed button is a", a, group.getAllChecked().first());
        assertSame("getChecked", a, group.getChecked());
    }

    @Test
    public void plainSwitchWithoutListenersListsTheNewButtonOnce() {
        Button c = button(), d = button();
        EditorButtonGroup<Button> group = new EditorButtonGroup<>(c, d);
        c.setChecked(true);
        d.setChecked(true);
        assertTrue("d checked", d.isChecked());
        assertFalse("c not checked", c.isChecked());
        assertEquals("one listed", 1, group.getAllChecked().size);
        assertSame("the listed button is d", d, group.getAllChecked().first());

        c.setChecked(false); // c is already unchecked: nothing changes
        assertFalse("c still unchecked", c.isChecked());
        assertTrue("d still checked", d.isChecked());
        assertEquals("one listed", 1, group.getAllChecked().size);

        d.setChecked(false);
        assertTrue("d cannot be unchecked (minCheckCount 1)", d.isChecked());
        assertEquals("one listed", 1, group.getAllChecked().size);
    }

    @Test
    public void uncheckAllIgnoresMinCheckCount() {
        Button a = button(), b = button();
        a.setChecked(true);
        EditorButtonGroup<Button> group = new EditorButtonGroup<>(a, b);
        group.uncheckAll();
        assertFalse("unchecked", a.isChecked());
        assertNull("no checked button", group.getChecked());
    }
}
