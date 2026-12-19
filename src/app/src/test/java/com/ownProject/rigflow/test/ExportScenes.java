package com.ownProject.rigflow.test;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonWriter;
import com.ownProject.rigflow.editor.format.SkeletonBinaryExporter;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Skeletons to export, made from the fixture skeleton (fixtures/skeleton/full-skeleton.json), and what exporting one gives: the bytes or
 * the error, the warnings, and the state the export leaves in the model. Everything here needs {@link TestFixtures#headless}.
 * <p>
 * Exporting changes the model (setup pose, bones sorted parent first with BoneModel.index renumbered, the constraint arrays
 * sorted by name, draw order keys' offsets applied), so every export starts from a project made anew.
 * <p>
 * The scenes (each one asserts that it really has the items it is made for):
 * <ul>
 * <li>{@link #fixture()}: the fixture as imported.</li>
 * <li>{@link #wide()} (scene A): the fixture with what it does not have, made by adding to the fixture text before it is
 * imported (new slots, constraints, skins, animations: the importer builds the model) and by changing the model after the import
 * (the state the editor can reach but a file cannot hold: arrays out of order, "export" unchecked, a stepped key with the
 * handles of a straight line).</li>
 * <li>{@link #spacedNames()} (scene B): the same skeleton with leading and trailing spaces in the names of bones, slots,
 * constraints and attachments, verifying consistent trimming across formats.</li>
 * <li>{@link #disabledSkinDeform()} (scene C): a deform key of a skin whose "export" is unchecked, which both exports fail on.</li>
 * </ul>
 */
public final class ExportScenes {
    private ExportScenes() {
    }

    public interface Scene {
        Project make() throws Exception;
    }

    /** The fixture skeleton as imported. */
    public static Project fixture() throws Exception {
        return TestFixtures.importFixture(new StringBuilder());
    }

    /**
     * Scene A: the fixture with what the fixture does not have (see the steps below): model arrays out of the order the
     * export sorts them in, and edge cases across constraints, deforms, attachments, and curves.
     */
    public static Project wide() throws Exception {
        Project project = importText(wideText());
        SkeletonModel skeleton = TestFixtures.skeleton(project);
        // "export" unchecked: an attachment that an exported animation keys (both formats still write it, with a warning) and
        // an animation (neither format writes it). The model is changed here because a skeleton file cannot say it.
        skeleton.findAttachmentModel(skeleton.findSlot("multi_slot"), "off-region").exportEnabled = false;
        animation(skeleton, "off").exportEnabled = false;
        // Bones not parent first: the root stays at 0 (sortBonesParentFirst keeps bone 0, and both readers take bone 0 as
        // the root), the others are reversed.
        reverseFrom(skeleton.bones, 1);
        // The attachments of multi_slot from the last name to the first: the import leaves them sorted by name, so they are
        // reversed here; both exporters sort them into canonical name order via SkeletonExportPlanner.
        reverseAttachmentsOfSlot(skeleton, slot(skeleton, "multi_slot"));
        // The slot timelines of multi_slot in extra: the import leaves a slot's timelines with colour before attachment, so they
        // are swapped here; both exporters sort them canonically via SkeletonExportPlanner.
        reverseTimelinesOfSlot(animation(skeleton, "extra"), slot(skeleton, "multi_slot"));
        // The constraint arrays are not sorted by name either: the added constraints come last with names that sort first
        // (see wideText). Reversing them as well would sort them again.
        // A stepped key whose handles are (0,0,1,1): curveOf keeps the stepped curve type before inspecting handles.
        AnimationKey key = firstKeyWithNext(skeleton, RotateTimeline.class);
        key.curveType = CurveType.stepped;
        key.cx1 = 0;
        key.cy1 = 0;
        key.cx2 = 1;
        key.cy2 = 1;
        assertWideComplete(skeleton);
        return project;
    }

    /**
     * Scene B: the skeleton of scene A before its model arrays were changed, with spaces before and after the names of
     * bones (an IK bone, a transform constraint bone, the parent of a bone), slots (a path target, the end slot of the clipping
     * attachment, slots of keys), constraints (all of them) and attachments (the clipping attachment, a mesh with a deform
     * key, a region the animation keys).
     */
    public static Project spacedNames() throws Exception {
        Project project = importText(wideText());
        SkeletonModel s = TestFixtures.skeleton(project);
        BoneModel armLower = s.findBone("arm_lower"), wrist = s.findBone("손목"), follower = s.findBone("follower");
        SlotModel bodySlot = s.findSlot("body_slot"), pathSlot = s.findSlot("path_slot"), clipEndSlot = s.findSlot("clip_end_slot"), armSlot = s.findSlot("arm_slot");
        IkConstraintModel armIk = s.findIkConstraint("arm-ik"), oneBoneIk = s.findIkConstraint("a-one-bone-ik");
        ConstraintModel follow = s.findTransformConstraint("follow"), tailPath = s.findPathConstraint("tail-path");
        AttachmentModel body = s.findAttachmentModel(bodySlot, "body"), badge = s.findAttachmentModel(armSlot, "badge");
        AttachmentModel cloth = s.findAttachmentModel(s.findSlot("mesh_slot"), "cloth"), clip = s.findAttachmentModel(s.findSlot("clip_slot"), "clip-area");
        for (BoneModel bone : new BoneModel[] {armLower, wrist, follower}) bone.name = " " + bone.name + " ";
        for (SlotModel slot : new SlotModel[] {bodySlot, pathSlot, clipEndSlot, armSlot}) slot.name = " " + slot.name + " ";
        for (ConstraintModel constraint : new ConstraintModel[] {armIk, oneBoneIk, follow, tailPath}) constraint.name = " " + constraint.name + " ";
        for (AttachmentModel attachment : new AttachmentModel[] {body, badge, cloth, clip}) attachment.name = " " + attachment.name + " ";

        assertSpaced("IK bone of arm-ik", armIk.bones.get(1).name);
        assertSpaced("IK bone of the one-bone IK", oneBoneIk.bones.first().name);
        assertSpaced("bone of the transform constraint", s.findTransformConstraint(" follow ").bones.first().name);
        assertSpaced("parent of a bone", wrist.parent.name);
        assertSpaced("slot of colour and draw order keys", bodySlot.name);
        assertSpaced("slot of attachment and deform keys", armSlot.name);
        assertSpaced("path target slot", s.findPathConstraint(" tail-path ").targetSlot.name);
        assertSpaced("clipping end slot", ((ClippingAttachmentModel)clip).endSlot.name);
        assertSpaced("IK constraint", armIk.name);
        assertSpaced("one-bone IK constraint", oneBoneIk.name);
        assertSpaced("transform constraint", follow.name);
        assertSpaced("path constraint", tailPath.name);
        assertSpaced("region attachment of a key", body.name);
        assertSpaced("mesh with a deform key", badge.name);
        assertSpaced("weighted mesh with deform keys", cloth.name);
        assertSpaced("clipping attachment", clip.name);
        assertSame("the hand-padded bone is the IK bone", armLower, armIk.bones.get(1));
        assertSame("the hand-padded slot is the clipping end slot", clipEndSlot, ((ClippingAttachmentModel)clip).endSlot);
        return project;
    }

    private static void assertSpaced(String what, String name) {
        assertTrue(what + ": '" + name + "' starts and ends with a space", name.length() > 2 && name.startsWith(" ") && name.endsWith(" "));
    }

    /**
     * Scene C: the fixture with a mesh in the named skin "alt" and a deform key for it, and the skin's "export" unchecked.
     * Both exports fail on it ("Skin not found in skeleton").
     */
    public static Project disabledSkinDeform() throws Exception {
        String text = fixtureText();
        text = edit(text, "(\"name\": \"alt\",\\s*\"bones\": \\[ \"skin_bone\" \\],\\s*\"attachments\": \\{)",
                "$1\n\t\t\t\"arm_slot\": { \"alt-mesh\": { \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ],"
                        + " \"vertices\": [ -5, -5, 5, -5, 5, 5, -5, 5 ], \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 10, \"height\": 10 } },", true);
        text = edit(text, "(\"deform\": \\{)", "$1\n\t\t\t\"alt\": { \"arm_slot\": { \"alt-mesh\": [ { \"time\": 0 },"
                + " { \"time\": 0.5, \"vertices\": [ 1, 1, 0, 0, 0, 0, 2, 2 ] }, { \"time\": 1 } ] } },", false);
        Project project = importText(text);
        SkeletonModel s = TestFixtures.skeleton(project);
        SkinModel alt = skin(s, "alt");
        alt.exportEnabled = false;
        boolean deformed = false;
        for (AnimationModel animation : s.animations)
            for (TimelineGroupModel group : animation.timelineGroups)
                for (TimelineModel timeline : group.timelines)
                    if (timeline.timelineClass == DeformTimeline.class && timeline.targetAttachment.skin == alt) {
                        deformed = true;
                        assertEquals("keys of the deform timeline of the skin alt", 3, timeline.keys.size);
                    }
        assertTrue("a deform timeline whose attachment is in the skin alt", deformed);
        assertFalse("export of the skin alt is unchecked", alt.exportEnabled);
        return project;
    }

    // ------------------------------------------------------------------ the text of scene A

    /**
     * The fixture text with the additions of scene A. Slots, constraints and attachments are put after the fixture's own, and
     * the animations "extra" (everything new that is keyed) and "off" (to be switched off) after "walk" and "idle", so
     * that what the fixture counts and what finds "the first rotate timeline with two keys" stays as it was.
     * <ul>
     * <li>slots point_slot (a point attachment with a colour that is not the default), clip_slot and clip_end_slot (a clipping
     * attachment ending at clip_end_slot, with a colour that is neither the clipping nor the bounding box default),
     * link_slot (a mesh and a linked mesh of it, and in the skin "alt" a linked mesh of it that does not inherit the deform),
     * multi_slot (four regions, and in the animation extra keys of two kinds; wide() then puts the attachments and the two
     * timelines in the opposite of the order the JSON export sorts them in);</li>
     * <li>constraints "a-one-bone-ik" (one bone, bend direction -1, compress), "a-follow-2" and "a-tail-path-2", put last in
     * their arrays with names that sort before the constraints of the fixture;</li>
     * <li>the skin "empty-skin" without attachments;</li>
     * <li>the animation "extra": keys of multi_slot (one of them the attachment with "export" to be unchecked), IK keys with a
     * softness and compress on the one-bone IK, a deform key whose first and last values are 0.001;</li>
     * <li>the animation "off" (made with a scale timeline, so that the first rotate timeline stays the fixture's).</li>
     * </ul>
     */
    private static String wideText() throws IOException {
        String text = fixtureText();
        text = edit(text, Pattern.quote("{ \"name\": \"path_slot\", \"bone\": \"root\", \"attachment\": \"tail-curve\" }"),
                "$0,\n\t{ \"name\": \"point_slot\", \"bone\": \"hip\", \"attachment\": \"origin-point\" },\n"
                        + "\t{ \"name\": \"clip_slot\", \"bone\": \"spine\", \"attachment\": \"clip-area\" },\n"
                        + "\t{ \"name\": \"clip_end_slot\", \"bone\": \"spine\" },\n"
                        + "\t{ \"name\": \"link_slot\", \"bone\": \"root\", \"attachment\": \"link-base\" },\n"
                        + "\t{ \"name\": \"multi_slot\", \"bone\": \"hip\", \"attachment\": \"m-b\" }", true);
        text = edit(text, Pattern.quote("\"bendPositive\": false, \"stretch\": true }"),
                "$0,\n\t{ \"name\": \"a-one-bone-ik\", \"order\": 3, \"bones\": [ \"손목\" ], \"target\": \"ik_target\", \"mix\": 0.6, \"bendPositive\": false, \"compress\": true }", true);
        text = edit(text, Pattern.quote("\"shearMix\": 0.8, \"local\": true }"),
                "$0,\n\t{ \"name\": \"a-follow-2\", \"order\": 4, \"bones\": [ \"tail2\" ], \"target\": \"arm_lower\", \"x\": 3, \"rotateMix\": 0.4 }", true);
        text = edit(text, Pattern.quote("\"rotateMix\": 0.9, \"translateMix\": 0.8 }"),
                "$0,\n\t{ \"name\": \"a-tail-path-2\", \"order\": 5, \"bones\": [ \"tail1\" ], \"target\": \"path_slot\", \"position\": 0.5, \"rotateMix\": 0.3 }", true);
        text = edit(text, Pattern.quote("\"path_slot\": {"),
                """
                "point_slot": {
                        "origin-point": { "type": "point", "x": 12.5, "y": -4, "rotation": 30, "color": "ff66aaff" }
                      },
                      "clip_slot": {
                        "clip-area": { "type": "clipping", "end": "clip_end_slot", "vertexCount": 4, "vertices": [ -30, -30, 30, -30, 30, 30, -30, 30 ], "color": "3366ccff" }
                      },
                      "link_slot": {
                        "link-base": { "type": "mesh", "uvs": [ 0, 0, 1, 0, 1, 1, 0, 1 ], "triangles": [ 0, 1, 2, 0, 2, 3 ],
                          "vertices": [ -6, -6, 6, -6, 6, 6, -6, 6 ], "hull": 4, "edges": [ 0, 2, 2, 4, 4, 6, 6, 0 ], "width": 12, "height": 12 },
                        "link-default": { "type": "linkedmesh", "parent": "link-base", "width": 12, "height": 12, "color": "ccffccff" }
                      },
                      "multi_slot": {
                        "off-region": { "width": 10, "height": 10 },
                        "m-c": { "width": 11, "height": 11 },
                        "m-b": { "width": 12, "height": 12, "color": "ffeeddcc" },
                        "m-a": { "width": 13, "height": 13 }
                      },
                      "path_slot": {""", true);
        text = edit(text, "(\"name\": \"alt\",\\s*\"bones\": \\[ \"skin_bone\" \\],\\s*\"attachments\": \\{)",
                "$1\n\t\t\t\"link_slot\": { \"link-alt\": { \"type\": \"linkedmesh\", \"parent\": \"link-base\", \"deform\": false, \"width\": 12, \"height\": 12 } },", true);
        text = edit(text, "\\s*\\],\\s*\"events\": \\{", ",\n\t{ \"name\": \"empty-skin\" }\n],\n\"events\": {", true);
        text = edit(text, "\\}(\\s*\\}\\s*\\}\\s*)\\z",
                """
                },
                "extra": {
                  "slots": {
                    "multi_slot": {
                      "attachment": [
                        { "time": 0, "name": "m-c" },
                        { "time": 0.5, "name": "off-region" },
                        { "time": 1, "name": "m-a" }
                      ],
                      "color": [
                        { "time": 0, "color": "ffffffff" },
                        { "time": 1, "color": "80ffffcc" }
                      ]
                    }
                  },
                  "ik": {
                    "a-one-bone-ik": [
                      { "time": 0, "mix": 1, "softness": 3, "bendPositive": false, "compress": true },
                      { "time": 0.5, "mix": 0.5, "softness": 1.5, "bendPositive": false, "compress": true, "curve": 0.3, "c2": 0, "c3": 0.7, "c4": 1 },
                      { "time": 1, "mix": 1, "softness": 0, "bendPositive": false, "compress": true }
                    ]
                  },
                  "deform": {
                    "default": {
                      "arm_slot": {
                        "badge": [
                          { "time": 0 },
                          { "time": 0.5, "vertices": [ 0.001, 1, 2, 3, 4, 5, 6, 0.001 ] },
                          { "time": 1 }
                        ]
                      }
                    }
                  }
                },
                "off": {
                  "bones": {
                    "hip": {
                      "scale": [
                        { "time": 0 },
                        { "time": 1, "x": 1.5 }
                      ]
                    }
                  }
                }$1""", true);
        return text;
    }

    private static String fixtureText() throws IOException {
        return new String(TestFixtures.resourceBytes(TestFixtures.FIXTURE), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** Replaces the first match of the regex (the replacement may use $0 and groups); with unique, a second match fails. */
    private static String edit(String text, String regex, String replacement, boolean unique) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        assertTrue("the fixture text has " + regex, matcher.find());
        if (unique) assertFalse("the fixture text has " + regex + " once", Pattern.compile(regex).matcher(text).results().count() > 1);
        return matcher.replaceFirst(replacement);
    }

    /** Imports a skeleton text as the importer imports a file; the project has this skeleton only. */
    private static Project importText(String json) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-export-scene-source");
        try {
            File file = new File(dir, "scene.json");
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
            Project project = new Project();
            StringBuilder warnings = new StringBuilder();
            new SkeletonDataImporter().importSkeleton(project, new FileHandle(file), "skeleton", 1.0f, warnings);
            assertEquals("import warnings of the scene", "", warnings.toString());
            return project;
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ what scene A holds

    private static void assertWideComplete(SkeletonModel s) {
        // point attachment, colour not the default
        SlotModel pointSlot = slot(s, "point_slot");
        AttachmentModel point = s.findAttachmentModel(pointSlot, "origin-point");
        assertTrue("point attachment origin-point", point instanceof PointAttachmentModel);
        assertEquals("point colour", "ff66aaff", ((PointAttachmentModel)point).color.toString());
        assertFalse("point colour is not the default", ((PointAttachmentModel)point).color.equals(PointAttachmentModel.defaultColor));
        // clipping attachment with an end slot, colour neither the clipping nor the bounding box default
        AttachmentModel clip = s.findAttachmentModel(slot(s, "clip_slot"), "clip-area");
        assertTrue("clipping attachment clip-area", clip instanceof ClippingAttachmentModel);
        assertEquals("clipping end slot", "clip_end_slot", ((ClippingAttachmentModel)clip).endSlot.name);
        assertSame("clipping end slot is a slot of the skeleton", slot(s, "clip_end_slot"), ((ClippingAttachmentModel)clip).endSlot);
        Color clipColor = ((ClippingAttachmentModel)clip).color;
        assertEquals("clipping colour", "3366ccff", clipColor.toString());
        assertFalse("clipping colour is not the clipping default", clipColor.equals(ClippingAttachmentModel.defaultColor));
        assertFalse("clipping colour is not the bounding box default", clipColor.equals(BoundingBoxAttachmentModel.defaultColor));
        // linked meshes: one in the default skin, one in a named skin
        SlotModel linkSlot = slot(s, "link_slot");
        MeshAttachmentModel base = (MeshAttachmentModel)s.findAttachmentModel(linkSlot, "link-base");
        assertTrue("link-base is a mesh that is not linked", base.isUnlinkedMesh());
        MeshAttachmentModel linkDefault = (MeshAttachmentModel)s.findAttachmentModel(linkSlot, "link-default");
        assertTrue("link-default is a linked mesh", linkDefault.isLinkedMesh());
        assertEquals("parent of link-default", "link-base", linkDefault.parentMesh.name);
        assertFalse("link-default is in the default skin", linkDefault.hasSkinPlaceholder());
        SkinModel alt = skin(s, "alt");
        MeshAttachmentModel linkAlt = null;
        for (AttachmentModel attachment : alt.attachments) if (attachment.name.equals("link-alt")) linkAlt = (MeshAttachmentModel)attachment;
        assertNotNull("link-alt in the skin alt", linkAlt);
        assertTrue("link-alt is a linked mesh", linkAlt.isLinkedMesh());
        assertTrue("link-alt is in a named skin", linkAlt.hasSkinPlaceholder() && linkAlt.skin == alt);
        assertEquals("parent of link-alt", "link-base", linkAlt.parentMesh.name);
        assertFalse("link-alt does not inherit the deform", linkAlt.inheritDeform);
        // IK: the fixture's arm-ik has a key with a softness, the one-bone IK has bend direction -1 and compress
        assertEquals("IK constraints, in the order of the array", "[arm-ik, a-one-bone-ik]", names(s.ikConstraints).toString());
        IkConstraintModel oneBone = s.findIkConstraint("a-one-bone-ik");
        assertEquals("bones of the one-bone IK", 1, oneBone.bones.size);
        assertEquals("bones of arm-ik", 2, s.findIkConstraint("arm-ik").bones.size);
        assertEquals("bend direction of the one-bone IK", -1, oneBone.setupBendDirection);
        assertTrue("compress of the one-bone IK", oneBone.setupCompress);
        AnimationModel extra = animation(s, "extra");
        TimelineModel oneBoneKeys = null;
        for (TimelineGroupModel group : extra.timelineGroups)
            for (TimelineModel timeline : group.timelines) if (timeline.timelineClass == IkConstraintTimeline.class) oneBoneKeys = timeline;
        assertNotNull("IK timeline in extra", oneBoneKeys);
        assertSame("IK timeline of the one-bone IK", oneBone, oneBoneKeys.ikConstraint);
        assertEquals("keys of the one-bone IK timeline", 3, oneBoneKeys.keys.size);
        boolean softKey = false;
        for (AnimationKey key : oneBoneKeys.keys) {
            assertTrue("compress in every key of the one-bone IK", key.isCompress());
            assertEquals("bend direction in every key of the one-bone IK", -1, key.getBendDirection());
            if (key.getSoftness() != 0.0f) softKey = true;
        }
        assertTrue("a key of the one-bone IK has a softness that is not 0", softKey);
        boolean armSoftKey = false;
        for (AnimationModel animation : s.animations)
            for (TimelineGroupModel group : animation.timelineGroups)
                for (TimelineModel timeline : group.timelines)
                    if (timeline.timelineClass == IkConstraintTimeline.class && timeline.ikConstraint.name.equals("arm-ik"))
                        for (AnimationKey key : timeline.keys) if (key.getSoftness() != 0.0f) armSoftKey = true;
        assertTrue("a key of arm-ik has a softness that is not 0", armSoftKey);
        // the three constraint arrays are not sorted by name
        assertEquals("transform constraints, in the order of the array", "[follow, a-follow-2]", names(s.transformConstraints).toString());
        assertEquals("path constraints, in the order of the array", "[tail-path, a-tail-path-2]", names(s.pathConstraints).toString());
        assertFalse("the IK array is not sorted by name", sortedByName(s.ikConstraints));
        assertFalse("the transform array is not sorted by name", sortedByName(s.transformConstraints));
        assertFalse("the path array is not sorted by name", sortedByName(s.pathConstraints));
        assertEquals("constraints in order", 6, s.constraints.size);
        // a deform key whose first and last values are 0.001
        TimelineModel deform = null;
        for (TimelineGroupModel group : extra.timelineGroups)
            for (TimelineModel timeline : group.timelines) if (timeline.timelineClass == DeformTimeline.class) deform = timeline;
        assertNotNull("deform timeline in extra", deform);
        assertEquals("keys of the deform timeline", 3, deform.keys.size);
        AnimationKey deformKey = deform.keys.get(1);
        int last = deformKey.deformOffsets.size - 1;
        assertEquals("values of the deform key", 8, deformKey.deformOffsets.size);
        assertTrue("first value of the deform key is 0.001 (" + deformKey.deformOffsets.get(0) + ")", Math.abs(deformKey.deformOffsets.get(0) - 0.001f) < 1e-5f);
        assertTrue("last value of the deform key is 0.001 (" + deformKey.deformOffsets.get(last) + ")", Math.abs(deformKey.deformOffsets.get(last) - 0.001f) < 1e-5f);
        assertTrue("a value between them is not small", Math.abs(deformKey.deformOffsets.get(3)) > 1);
        // "export" unchecked: an attachment with a key, an animation
        AttachmentModel off = s.findAttachmentModel(slot(s, "multi_slot"), "off-region");
        assertFalse("export of off-region is unchecked", off.exportEnabled);
        assertNotNull("off-region is keyed by an exported animation", off.findKeyingAnimation());
        assertEquals("the animation that keys off-region", "extra", off.findKeyingAnimation().name);
        AnimationModel offAnimation = animation(s, "off");
        assertFalse("export of the animation off is unchecked", offAnimation.exportEnabled);
        assertTrue("the animation off has keys", offAnimation.timelineGroups.notEmpty() && offAnimation.timelineGroups.first().timelines.first().keys.size > 0);
        assertTrue("the other animations are exported", animation(s, "walk").exportEnabled && animation(s, "idle").exportEnabled && extra.exportEnabled);
        // one slot with several attachments and several timelines, from the last name to the first
        List<String> multiNames = new ArrayList<>();
        for (AttachmentModel attachment : s.attachments)
            if (attachment.slot == slot(s, "multi_slot") && !attachment.isSkinPlaceholder() && !attachment.hasSkinPlaceholder()) multiNames.add(attachment.name);
        assertEquals("attachments of multi_slot, in the order of the model", "[off-region, m-c, m-b, m-a]", multiNames.toString());
        List<String> sortedNames = new ArrayList<>(multiNames);
        sortedNames.sort(ModelComparator.naturalComparator);
        assertEquals("the names of multi_slot are in reverse order", "[m-a, m-b, m-c, off-region]", sortedNames.toString());
        Array<TimelineModel> multiTimelines = new Array<>();
        for (TimelineGroupModel group : extra.timelineGroups)
            for (TimelineModel timeline : group.timelines)
                if (timeline.slot == slot(s, "multi_slot") && (timeline.timelineClass == TwoColorTimeline.class || timeline.timelineClass == AttachmentTimeline.class)) multiTimelines.add(timeline);
        assertEquals("timelines of multi_slot in extra", 2, multiTimelines.size);
        assertSame("the attachment timeline is first in the model", AttachmentTimeline.class, multiTimelines.get(0).timelineClass);
        assertSame("the colour timeline is second in the model", TwoColorTimeline.class, multiTimelines.get(1).timelineClass);
        Array<TimelineModel> sortedTimelines = new Array<>(multiTimelines);
        sortedTimelines.sort(ModelComparator.timelineComparator);
        assertSame("the JSON export would put the colour timeline first", TwoColorTimeline.class, sortedTimelines.first().timelineClass);
        // an empty skin
        SkinModel empty = skin(s, "empty-skin");
        assertEquals("attachments of empty-skin", 0, empty.attachments.size);
        // bones not parent first
        boolean childBeforeParent = false;
        for (BoneModel bone : s.bones) if (bone.parent != null && s.bones.indexOf(bone.parent, true) > s.bones.indexOf(bone, true)) childBeforeParent = true;
        assertTrue("a bone comes before its parent", childBeforeParent);
        assertSame("the root is bone 0", null, s.bones.first().parent);
        // the stepped key with the handles (0,0,1,1)
        AnimationKey stepped = firstKeyWithNext(s, RotateTimeline.class);
        assertTrue("stepped key with the handles of a straight line", stepped.curveType == CurveType.stepped && stepped.cx1 == 0 && stepped.cy1 == 0 && stepped.cx2 == 1 && stepped.cy2 == 1);
    }

    private static List<String> names(Array<? extends NamedItem> items) {
        List<String> names = new ArrayList<>();
        for (NamedItem item : items) names.add(item.getItemName());
        return names;
    }

    private static boolean sortedByName(Array<? extends NamedItem> items) {
        for (int i = 1; i < items.size; i++)
            if (ModelComparator.naturalNameComparator.compare(items.get(i - 1), items.get(i)) > 0) return false;
        return true;
    }

    private static SlotModel slot(SkeletonModel skeleton, String name) {
        SlotModel slot = skeleton.findSlot(name);
        assertNotNull("slot " + name, slot);
        return slot;
    }

    private static SkinModel skin(SkeletonModel skeleton, String name) {
        for (SkinModel skin : skeleton.skins) if (skin.getItemName().equals(name)) return skin;
        fail("skin " + name);
        return null;
    }

    private static AnimationModel animation(SkeletonModel skeleton, String name) {
        for (AnimationModel animation : skeleton.animations) if (animation.name.equals(name)) return animation;
        fail("animation " + name);
        return null;
    }

    private static <T> void reverseFrom(Array<T> array, int from) {
        for (int i = from, j = array.size - 1; i < j; i++, j--) array.swap(i, j);
    }

    /** Reverses the places of the (plain) attachments of the slot in the skeleton's attachment array; the others stay where they are. */
    private static void reverseAttachmentsOfSlot(SkeletonModel skeleton, SlotModel slot) {
        List<Integer> places = new ArrayList<>();
        for (int i = 0; i < skeleton.attachments.size; i++) {
            AttachmentModel attachment = skeleton.attachments.get(i);
            if (attachment.slot == slot && !attachment.isSkinPlaceholder() && !attachment.hasSkinPlaceholder()) places.add(i);
        }
        for (int i = 0, j = places.size() - 1; i < j; i++, j--) skeleton.attachments.swap(places.get(i), places.get(j));
    }

    /** Reverses the places of the slot's colour and attachment timelines in the timeline group they are in. */
    private static void reverseTimelinesOfSlot(AnimationModel animation, SlotModel slot) {
        for (TimelineGroupModel group : animation.timelineGroups) {
            List<Integer> places = new ArrayList<>();
            for (int i = 0; i < group.timelines.size; i++) {
                TimelineModel timeline = group.timelines.get(i);
                if (timeline.slot == slot && (timeline.timelineClass == TwoColorTimeline.class || timeline.timelineClass == AttachmentTimeline.class)) places.add(i);
            }
            for (int i = 0, j = places.size() - 1; i < j; i++, j--) group.timelines.swap(places.get(i), places.get(j));
        }
    }

    private static AnimationKey firstKeyWithNext(SkeletonModel skeleton, Class<?> timelineClass) {
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    if (timeline.timelineClass == timelineClass && timeline.keys.size > 1) return timeline.keys.first();
                }
            }
        }
        fail("a " + timelineClass.getSimpleName() + " with two keys in the fixture");
        return null;
    }

    // ------------------------------------------------------------------ exporting

    public enum Format {
        json, rfb
    }

    /** What one export gave. */
    public static final class Output {
        public byte[] bytes;
        public Throwable error;
        public String warnings = "";
        public String modelAfter = "";
        /** Whether a file that was at the target path before the export is still there when the export failed. */
        public boolean targetKept;

        /** The error and whether the file at the target path was kept: the part of {@link #text} that does not depend on how far the export got. */
        public String errorText(Format format) {
            StringBuilder text = new StringBuilder();
            text.append("== ").append(format).append(" error\n");
            text.append(error == null ? "none" : error.getClass().getName() + ": " + error.getMessage()).append('\n');
            if (error != null) text.append("target kept: ").append(targetKept).append('\n');
            return text.toString();
        }

        /** The warnings, the error and the model state as text, for the golden .txt file of this format. */
        public String text(Format format) {
            StringBuilder text = new StringBuilder(errorText(format));
            text.append("== ").append(format).append(" warnings\n").append(warnings.trim()).append('\n');
            text.append("== ").append(format).append(" model after the export\n").append(modelAfter);
            return text.toString();
        }
    }

    /** Makes the scene anew and exports its first skeleton once. */
    public static Output export(Scene scene, Format format, boolean nonessential, boolean cleanUp) throws Exception {
        SkeletonModel skeleton = scene.make().skeletons.first();
        File dir = TestFixtures.tempDir("rigflow-export-scene");
        try {
            File file = new File(dir, "out." + format);
            byte[] before = "not overwritten".getBytes(StandardCharsets.UTF_8);
            Files.write(file.toPath(), before);
            Output output = new Output();
            StringBuilder report = new StringBuilder();
            try {
                if (format == Format.json) {
                    new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(file), JsonWriter.OutputType.json, false, nonessential, cleanUp, report);
                } else {
                    SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(file), nonessential, cleanUp, report);
                }
                output.bytes = Files.readAllBytes(file.toPath());
            } catch (RuntimeException e) {
                output.error = e;
                output.targetKept = file.isFile() && java.util.Arrays.equals(before, Files.readAllBytes(file.toPath()));
            }
            output.warnings = report.toString();
            output.modelAfter = modelState(skeleton);
            return output;
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * The parts of the model an export changes: the bone order with BoneModel.index and parents, the order of the three
     * constraint arrays, and every draw order key's offsets.
     */
    public static String modelState(SkeletonModel skeleton) {
        StringBuilder text = new StringBuilder();
        text.append("bones:");
        for (BoneModel bone : skeleton.bones) {
            text.append(' ').append(bone.name).append('#').append(bone.index).append('<').append(bone.parent == null ? "-" : bone.parent.name);
        }
        text.append("\nik:");
        for (ConstraintModel c : skeleton.ikConstraints) text.append(' ').append(c.name);
        text.append("\ntransform:");
        for (ConstraintModel c : skeleton.transformConstraints) text.append(' ').append(c.name);
        text.append("\npath:");
        for (ConstraintModel c : skeleton.pathConstraints) text.append(' ').append(c.name);
        text.append('\n');
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    for (AnimationKey key : timeline.keys) {
                        if (key.drawOrderOffsets == null) continue;
                        text.append("draw order ").append(animation.name).append(" @").append(key.time).append(':');
                        for (SkeletonSlotLookup lookup : key.drawOrderOffsets) {
                            text.append(' ').append(lookup.slotModel.name).append(lookup.intValue >= 0 ? "+" : "").append(lookup.intValue);
                        }
                        text.append('\n');
                    }
                }
            }
        }
        return text.toString();
    }
}
