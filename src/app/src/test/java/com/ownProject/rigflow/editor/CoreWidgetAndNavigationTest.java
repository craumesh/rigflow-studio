package com.ownProject.rigflow.editor;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.edit.CopyAction;
import com.ownProject.rigflow.editor.action.selection.BoneNavigationSupport;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.ui.pane.PaneDockDropListener;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Regression tests for core widget and navigation behaviors: NumericSlider sanitization, BoneNavigationSupport,
 * CopyAction attachment resolution, and PaneDockDropListener tab insert indexing.
 */
public class CoreWidgetAndNavigationTest {
    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= eps);
    }

    @Test
    public void numericSliderSanitizesNaNInfinityAndClampsBounds() {
        assertNear("NaN falls back to current value", 5.5f,
            NumericSlider.sanitizeValue(Float.NaN, 5.5f, 0.0f, 10.0f, false), 1.0E-4f);
        assertNear("+Infinity falls back to current value", 5.5f,
            NumericSlider.sanitizeValue(Float.POSITIVE_INFINITY, 5.5f, 0.0f, 10.0f, false), 1.0E-4f);
        assertNear("-Infinity falls back to current value", 5.5f,
            NumericSlider.sanitizeValue(Float.NEGATIVE_INFINITY, 5.5f, 0.0f, 10.0f, false), 1.0E-4f);
        assertNear("non-finite value and fallback clamp to range", 1.0f,
            NumericSlider.sanitizeValue(Float.NaN, Float.NaN, 1.0f, 10.0f, false), 1.0E-4f);
        assertNear("finite value clamps to min", 1.0f,
            NumericSlider.sanitizeValue(-5.0f, 5.0f, 1.0f, 10.0f, false), 1.0E-4f);
        assertNear("finite value clamps to max", 10.0f,
            NumericSlider.sanitizeValue(25.0f, 5.0f, 1.0f, 10.0f, false), 1.0E-4f);
        assertNear("integer mode snaps sanitized fallback", 5.0f,
            NumericSlider.sanitizeValue(Float.NaN, 5.7f, 0.0f, 10.0f, true), 1.0E-4f);
    }

    @Test
    public void boneNavigationResolvesViewportBoneFallback() {
        BoneModel treeBone = new BoneModel();
        BoneModel viewportBone = new BoneModel();

        assertSame("prefers tree selection when tree has a BoneModel", treeBone,
            BoneNavigationSupport.resolveSelectedBone(treeBone, viewportBone));
        assertSame("falls back to viewport BoneModel when tree selection is non-bone", viewportBone,
            BoneNavigationSupport.resolveSelectedBone("slot-or-non-bone", viewportBone));
        assertSame("falls back to viewport BoneModel when tree selection is null", viewportBone,
            BoneNavigationSupport.resolveSelectedBone(null, viewportBone));
        assertNull("returns null when neither selection is a BoneModel",
            BoneNavigationSupport.resolveSelectedBone("slot", new RegionAttachmentModel()));
    }

    @Test
    public void copyActionResolvesViewportAttachmentsInsteadOfOrderedSet() {
        RegionAttachmentModel region = new RegionAttachmentModel();
        PointAttachmentModel point = new PointAttachmentModel();
        MeshAttachmentModel mesh = new MeshAttachmentModel();
        RegionAttachmentModel treeRegion = new RegionAttachmentModel();
        BoneModel nonAttachment = new BoneModel();

        assertSame("region attachment from viewport selection", region,
            CopyAction.resolveCopyAttachmentTarget(region, treeRegion));
        assertSame("point attachment from viewport selection", point,
            CopyAction.resolveCopyAttachmentTarget(point, treeRegion));
        assertSame("vertex/mesh attachment from viewport selection", mesh,
            CopyAction.resolveCopyAttachmentTarget(mesh, treeRegion));
        assertSame("falls back to tree selection when viewport item is non-attachment", treeRegion,
            CopyAction.resolveCopyAttachmentTarget(nonAttachment, treeRegion));
        assertSame("falls back to tree selection when viewport selection is null", treeRegion,
            CopyAction.resolveCopyAttachmentTarget(null, treeRegion));
    }

    @Test
    public void paneDockInsertIndexDefaultsPastLastTabMidpoint() {
        Array<Actor> empty = new Array<>();
        assertEquals("empty tab bar inserts at 0", 0, PaneDockDropListener.computeTabInsertIndex(empty, 50.0f));

        Array<Actor> tabs = new Array<>();
        for (int i = 0; i < 3; i++) {
            Actor tab = new Actor();
            tab.setBounds(i * 100.0f, 0.0f, 100.0f, 24.0f);
            tabs.add(tab);
        }

        assertEquals("before first tab midpoint inserts at 0", 0, PaneDockDropListener.computeTabInsertIndex(tabs, 25.0f));
        assertEquals("after first midpoint before second midpoint inserts at 1", 1, PaneDockDropListener.computeTabInsertIndex(tabs, 120.0f));
        assertEquals("after second midpoint before third midpoint inserts at 2", 2, PaneDockDropListener.computeTabInsertIndex(tabs, 249.0f));
        assertEquals("past last tab midpoint appends at tabCount (3), not 0", 3, PaneDockDropListener.computeTabInsertIndex(tabs, 260.0f));
    }
}
