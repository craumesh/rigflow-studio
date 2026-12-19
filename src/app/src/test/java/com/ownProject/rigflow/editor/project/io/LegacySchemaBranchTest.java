package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.format.RigflowProjectFormat;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.util.function.Supplier;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The branches of the normalizing and validating steps of a load that depend on the schema version of the file being loaded
 * (ProjectIO.loadVersion(), the version of the project being read), before that version is carried another way:
 * <ul>
 * <li>BoneModel.normalizeLoaded: version &lt;= 11 sets exportEnabled;</li>
 * <li>SlotModel.validateLoaded: version &lt;= 8 takes the active attachment from the attachments flagged legacyActive, and
 * version &lt;= 10 drops an active or animated attachment that is not in the skeleton's attachments;</li>
 * <li>SkinPlaceholderModel.normalizeLoaded: version &lt; 16 sets expanded from legacyExportFlag;</li>
 * <li>AnimationKey.normalizeLoaded: for a two-color key, version &lt; 14 turns an alpha of 254/255 into 1, and later versions take
 * the alpha from value3.</li>
 * </ul>
 * Each case builds the objects from the fixture skeleton, runs the step once with a version below the boundary and once above it,
 * and checks the field the branch sets at both, and that the two results differ (when they do not, the branch was not taken at
 * one of them). The version is set only by {@link #runWithLoadVersion}, which puts the old value back.
 */
public class LegacySchemaBranchTest {
    /** Runs the body while the version of the project being loaded is {@code version}; the previous value is put back afterwards. */
    static void runWithLoadVersion(int version, Runnable body) {
        ProjectIO.runAsLoading(version, body);
    }

    private static SkeletonModel fixtureSkeleton() throws Exception {
        return TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
    }

    /** An attachment in a slot, that is not a skin placeholder. */
    private static AttachmentModel plainAttachment(SkeletonModel skeleton) {
        for (AttachmentModel attachment : skeleton.attachments) {
            if (attachment.slot != null && attachment.skinPlaceholder == null && !(attachment instanceof SkinPlaceholderModel)) return attachment;
        }
        fail("an attachment of a slot that is not a skin placeholder");
        return null;
    }

    // ------------------------------------------------------------------ BoneModel.java:160

    private static boolean boneExportEnabledAfterNormalize(int version) throws Exception {
        SkeletonModel skeleton = fixtureSkeleton();
        BoneModel bone = skeleton.bones.get(1);
        bone.exportEnabled = false;
        boolean[] result = new boolean[1];
        runWithLoadVersion(version, () -> {
            bone.normalizeLoaded();
            result[0] = bone.exportEnabled;
        });
        return result[0];
    }

    @Test(timeout = 120000)
    public void bone_exportEnabledIsSetUpToVersion11() throws Exception {
        TestFixtures.headless(() -> {
            boolean at11 = boneExportEnabledAfterNormalize(11), at12 = boneExportEnabledAfterNormalize(12);
            assertTrue("version 11: exportEnabled is set", at11);
            assertFalse("version 12: exportEnabled is left as it was (false)", at12);
            assertTrue("the version changes the result", at11 != at12);
            return null;
        });
    }

    // ------------------------------------------------------------------ SlotModel.java:83

    /** The slot's active attachment after validateLoaded, of a slot with no active attachment whose one attachment is flagged legacyActive. */
    private static AttachmentModel[] activeAfterValidate(int version) throws Exception {
        SkeletonModel skeleton = fixtureSkeleton();
        AttachmentModel attachment = plainAttachment(skeleton);
        SlotModel slot = attachment.slot;
        for (AttachmentModel other : skeleton.attachments) other.legacyActive = false;
        attachment.legacyActive = true;
        slot.activeAttachment = null;
        AttachmentModel[] result = new AttachmentModel[2];
        result[0] = attachment;
        runWithLoadVersion(version, () -> {
            slot.validateLoaded();
            result[1] = slot.activeAttachment;
        });
        return result;
    }

    @Test(timeout = 120000)
    public void slot_activeAttachmentComesFromLegacyActiveUpToVersion8() throws Exception {
        TestFixtures.headless(() -> {
            AttachmentModel[] at8 = activeAfterValidate(8), at9 = activeAfterValidate(9);
            assertSame("version 8: the attachment flagged legacyActive is the active one", at8[0], at8[1]);
            assertNull("version 9: legacyActive is not looked at, there is no active attachment", at9[1]);
            assertTrue("the version changes the result", (at8[1] != null) != (at9[1] != null));
            return null;
        });
    }

    // ------------------------------------------------------------------ SlotModel.java:95

    /** {active, animated} attachment of a slot after validateLoaded, when both are an attachment that the skeleton no longer has. */
    private static AttachmentModel[] attachmentsAfterValidate(int version) throws Exception {
        SkeletonModel skeleton = fixtureSkeleton();
        AttachmentModel attachment = plainAttachment(skeleton);
        SlotModel slot = attachment.slot;
        for (AttachmentModel other : skeleton.attachments) other.legacyActive = false;
        slot.activeAttachment = attachment;
        slot.animateAttachment = attachment;
        assertTrue("the attachment is taken out of the skeleton's attachments", skeleton.attachments.removeValue(attachment, true));
        AttachmentModel[] result = new AttachmentModel[3];
        result[0] = attachment;
        runWithLoadVersion(version, () -> {
            slot.validateLoaded();
            result[1] = slot.activeAttachment;
            result[2] = slot.animateAttachment;
        });
        return result;
    }

    @Test(timeout = 120000)
    public void slot_attachmentThatTheSkeletonLacksIsDroppedUpToVersion10() throws Exception {
        TestFixtures.headless(() -> {
            AttachmentModel[] at10 = attachmentsAfterValidate(10), at11 = attachmentsAfterValidate(11);
            assertNull("version 10: the active attachment that the skeleton lacks is dropped", at10[1]);
            assertNull("version 10: the animated attachment that the skeleton lacks is dropped", at10[2]);
            assertSame("version 11: the active attachment is kept", at11[0], at11[1]);
            assertSame("version 11: the animated attachment is kept", at11[0], at11[2]);
            assertTrue("the version changes the result", at10[1] != at11[1] && at10[2] != at11[2]);
            return null;
        });
    }

    // ------------------------------------------------------------------ SkinPlaceholderModel.java:24

    private static boolean placeholderExpandedAfterNormalize(int version) throws Exception {
        SkeletonModel skeleton = fixtureSkeleton();
        SkinPlaceholderModel placeholder = null;
        for (AttachmentModel attachment : skeleton.attachments) if (attachment instanceof SkinPlaceholderModel) placeholder = (SkinPlaceholderModel)attachment;
        assertNotNull("a skin placeholder in the fixture", placeholder);
        placeholder.expanded = false;
        placeholder.legacyExportFlag = true;
        SkinPlaceholderModel target = placeholder;
        boolean[] result = new boolean[1];
        runWithLoadVersion(version, () -> {
            target.normalizeLoaded();
            result[0] = target.expanded;
        });
        return result[0];
    }

    @Test(timeout = 120000)
    public void placeholder_expandedComesFromLegacyExportFlagBeforeVersion16() throws Exception {
        TestFixtures.headless(() -> {
            boolean at15 = placeholderExpandedAfterNormalize(15), at16 = placeholderExpandedAfterNormalize(16);
            assertTrue("version 15: expanded is taken from legacyExportFlag (true)", at15);
            assertFalse("version 16: expanded is left as it was (false)", at16);
            assertTrue("the version changes the result", at15 != at16);
            return null;
        });
    }

    // ------------------------------------------------------------------ AnimationKey.java:168

    /** The alpha of the color of a two-color key whose light color has the alpha 254 and whose value3 is 0.25, after normalizeLoaded. */
    private static float twoColorAlphaAfterNormalize(int version) throws Exception {
        SkeletonModel skeleton = fixtureSkeleton();
        AnimationKey key = null;
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    if (key == null && timeline.timelineClass == TwoColorTimeline.class && timeline.keys.size > 0) key = timeline.keys.first();
                }
            }
        }
        assertNotNull("a key of a two-color timeline in the fixture", key);
        key.value1 = Color.toFloatBits(255, 255, 255, 254);
        key.value2 = Color.toFloatBits(0, 0, 0, 255);
        key.value3 = 0.25f;
        AnimationKey target = key;
        float[] result = new float[1];
        runWithLoadVersion(version, () -> {
            target.normalizeLoaded();
            result[0] = target.color.a;
        });
        return result[0];
    }

    @Test(timeout = 120000)
    public void twoColorKey_alphaOf254BecomesOneBeforeVersion14() throws Exception {
        TestFixtures.headless(() -> {
            float at13 = twoColorAlphaAfterNormalize(13), at14 = twoColorAlphaAfterNormalize(14);
            assertEquals("version 13: an alpha of 254/255 becomes 1", 1.0f, at13);
            assertEquals("version 14: the alpha is value3", 0.25f, at14);
            assertTrue("the version changes the result", at13 != at14);
            return null;
        });
    }

    // ------------------------------------------------------------------ the helper

    @Test(timeout = 120000)
    public void runWithLoadVersionPutsTheOldVersionBack() throws Exception {
        int outside = RigflowProjectFormat.SCHEMA_VERSION_CODE;
        assertEquals("version outside a load", outside, ProjectIO.loadVersion());
        int[] inside = new int[1];
        runWithLoadVersion(outside - 7, () -> inside[0] = ProjectIO.loadVersion());
        assertEquals("version inside the body", outside - 7, inside[0]);
        assertEquals("version after the body", outside, ProjectIO.loadVersion());
        try {
            runWithLoadVersion(outside - 3, () -> {
                throw new IllegalStateException("body failed");
            });
            fail("the exception of the body passes through");
        } catch (IllegalStateException expected) {
            assertEquals("version after a body that threw", outside, ProjectIO.loadVersion());
        }
    }
}
