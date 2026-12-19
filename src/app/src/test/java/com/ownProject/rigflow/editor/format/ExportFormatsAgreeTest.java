package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.importer.ImportSkeletonBinaryReader;
import com.ownProject.rigflow.editor.importer.ImportSkeletonJsonReader;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.SkinEntry;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.NoAtlasAttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.ExportScenes.Format;
import com.ownProject.rigflow.test.ExportScenes.Output;
import com.ownProject.rigflow.test.ExportScenes.Scene;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Whether the JSON and the binary (.rfb) export say the same thing: the same skeleton is exported to both, each file is read back
 * with the reader the importer uses (ImportSkeletonJsonReader, ImportSkeletonBinaryReader) and the two runtime SkeletonData are
 * compared item by item. Both exporters share {@link SkeletonExportPlanner} / {@link SkeletonExportPlan}, so every tested scene
 * (fixture, wide, spacedNames, with and without nonessential data) is expected to produce zero differences ({@link #NONE}).
 * <p>
 * Comparison rules:
 * <ul>
 * <li>A number is compared with the tolerance 0.5 x 10^-d, where d is the number of decimals the JSON export rounds that field to
 * (the table DIGITS), plus four units of the last place of the float. A field the JSON export does not round is compared exactly.</li>
 * <li>A curve is compared by its kind (linear, stepped, bezier) and, for a bezier curve, by its handles, which the readers
 * record in curvesByTimeline (the runtime timelines keep only samples); the handles have 3, 2, 3 and 2 decimals.</li>
 * <li>Names are compared as strings, untouched.</li>
 * <li>Left out: the hash and the version, and, when the export has no nonessential data, the fields that only that data holds
 * (bone colour, fps, images and audio paths, mesh edges and size). Attachment default colours are always compared so that
 * omitting them when nonessential is false agrees across formats.</li>
 * <li>Timelines are matched by what they animate (kind, bone, slot, constraint, skin and attachment) and not by their place in
 * the animation; the order of the timelines of one slot and the order of the entries of a skin are compared on their own.</li>
 * </ul>
 * Two things are the same in both files but come out differently from the two readers, and are compared as the same: the alpha of a
 * dark colour (only red, green and blue are written; the JSON reader gives alpha 1, the binary reader 0), and a draw order key that
 * changes nothing (the JSON reader gives null, the binary reader the slots in setup order).
 */
public class ExportFormatsAgreeTest {
    // ------------------------------------------------------------------ decimals of the JSON export, per field

    private static final Map<String, Integer> DIGITS = new HashMap<>();

    private static void digits(String field, int decimals) {
        assertNull("one line per field: " + field, DIGITS.put(field, decimals));
    }

    /** Field, decimals, and the line of SkeletonJsonExporter.java where the field is written (writeNonZero, writeNonOne, roundNumber, EditorGlobals.roundDecimals). */
    static {
        digits("skeleton.x", 2); // :78
        digits("skeleton.y", 2); // :79
        digits("skeleton.width", 2); // :80
        digits("skeleton.height", 2); // :81
        digits("skeleton.fps", 2); // :84
        digits("bone.length", 2); // :119
        digits("bone.rotation", 2); // :120
        digits("bone.x", 2); // :121
        digits("bone.y", 2); // :122
        digits("bone.scaleX", 4); // :123
        digits("bone.scaleY", 4); // :124
        digits("bone.shearX", 2); // :125
        digits("bone.shearY", 2); // :126
        digits("ik.mix", 4); // :169
        digits("ik.softness", 2); // :170
        digits("transform.rotation", 2); // :195
        digits("transform.x", 2); // :198
        digits("transform.y", 2); // :199
        digits("transform.scaleX", 4); // :200
        digits("transform.scaleY", 4); // :201
        digits("transform.shearY", 2); // :202
        digits("transform.rotateMix", 4); // :203
        digits("transform.translateMix", 4); // :204
        digits("transform.scaleMix", 4); // :205
        digits("transform.shearMix", 4); // :206
        digits("path.rotation", 2); // :229
        digits("path.position", 4); // :230
        digits("path.spacing", 4); // :231
        digits("path.rotateMix", 4); // :232
        digits("path.translateMix", 4); // :233
        digits("event.volume", 4); // :294
        digits("event.balance", 4); // :295
        digits("region.x", 2); // :326
        digits("region.y", 2); // :327
        digits("region.scaleX", 4); // :328
        digits("region.scaleY", 4); // :329
        digits("region.rotation", 2); // :330
        digits("region.width", 2); // :331
        digits("region.height", 2); // :332
        digits("point.x", 2); // :340
        digits("point.y", 2); // :341
        digits("point.rotation", 2); // :342
        digits("mesh.uvs", 5); // :357
        digits("mesh.vertices", 5); // :371
        digits("boundingbox.vertices", 5); // :407
        digits("clipping.vertices", 5); // :424
        digits("pathattachment.lengths", 2); // :442
        digits("pathattachment.vertices", 5); // :448
        digits("time", 4); // :477, :520, :548, :579, :617, :654, :691, :711 (key time / fps)
        digits("rotate.angle", 2); // :522
        digits("translate.value", 2); // :524, :525 with the decimals chosen at :514
        digits("shear.value", 2); // :524, :525 with the decimals chosen at :514
        digits("scale.value", 3); // :524, :525 with the decimals chosen at :514
        digits("ikkey.mix", 4);
        digits("ikkey.softness", 2);
        digits("transformkey.rotateMix", 4); // :580
        digits("transformkey.translateMix", 4); // :581
        digits("transformkey.scaleMix", 4); // :582
        digits("transformkey.shearMix", 4); // :583
        digits("pathkey.value", 4); // :619
        digits("pathkey.rotateMix", 4); // :621
        digits("pathkey.translateMix", 4); // :622
        digits("deform.vertices", 5);
        digits("curve.cx1", 3);
        digits("curve.cy1", 2);
        digits("curve.cx2", 3);
        digits("curve.cy2", 2);
    }

    // ------------------------------------------------------------------ expected differences

    private static final String[] NONE = {};

    @Test(timeout = 300000)
    public void fixtureWithNonessential() throws Exception {
        check(ExportScenes::fixture, true, NONE);
    }

    @Test(timeout = 300000)
    public void fixtureWithoutNonessential() throws Exception {
        check(ExportScenes::fixture, false, NONE);
    }

    @Test(timeout = 300000)
    public void wideWithNonessential() throws Exception {
        check(ExportScenes::wide, true, NONE);
    }

    @Test(timeout = 300000)
    public void wideWithoutNonessential() throws Exception {
        check(ExportScenes::wide, false, NONE);
    }

    @Test(timeout = 300000)
    public void spacedNamesWithNonessential() throws Exception {
        check(ExportScenes::spacedNames, true, NONE);
    }

    @Test(timeout = 300000)
    public void spacedNamesWithoutNonessential() throws Exception {
        check(ExportScenes::spacedNames, false, NONE);
    }

    @Test(timeout = 300000)
    public void ikSoftnessOnlyChangeKeepsCurve() throws Exception {
        TestFixtures.headless(() -> {
            Scene scene = () -> {
                Project project = ExportScenes.fixture();
                SkeletonModel skeleton = TestFixtures.skeleton(project);
                TimelineModel ikTimeline = null;
                for (AnimationModel animation : skeleton.animations) {
                    if (!"walk".equals(animation.name)) continue;
                    for (TimelineGroupModel group : animation.timelineGroups) {
                        for (TimelineModel tl : group.timelines) {
                            if (tl.timelineClass == IkConstraintTimeline.class) {
                                ikTimeline = tl;
                                break;
                            }
                        }
                    }
                }
                assertNotNull("IK timeline in fixture walk animation", ikTimeline);
                ikTimeline.keys.clear();

                AnimationKey k0 = new AnimationKey(ikTimeline);
                k0.time = 0.0f;
                k0.setMix(1.0f);
                k0.setSoftness(0.0f);
                k0.setBendDirection(1);
                k0.curveType = CurveType.curve;
                k0.cx1 = 0.25f;
                k0.cy1 = 0.1f;
                k0.cx2 = 0.75f;
                k0.cy2 = 0.9f;

                AnimationKey k1 = new AnimationKey(ikTimeline);
                k1.time = 10.0f;
                k1.setMix(1.0f);
                k1.setSoftness(5.0f);
                k1.setBendDirection(1);
                k1.curveType = CurveType.linear;

                AnimationKey k2 = new AnimationKey(ikTimeline);
                k2.time = 20.0f;
                k2.setMix(1.0f);
                k2.setSoftness(2.0f);
                k2.setBendDirection(1);
                k2.curveType = CurveType.curve;
                k2.cx1 = 0.25f;
                k2.cy1 = 0.1f;
                k2.cx2 = 0.75f;
                k2.cy2 = 0.9f;

                AnimationKey k3 = new AnimationKey(ikTimeline);
                k3.time = 30.0f;
                k3.setMix(1.0f);
                k3.setSoftness(2.0f);
                k3.setBendDirection(1);
                k3.curveType = CurveType.linear;

                ikTimeline.keys.addAll(k0, k1, k2, k3);
                return project;
            };

            List<String> diffs = differences(scene, true);
            assertEquals("differences on softness-only IK timeline", "[]", diffs.toString());

            Output json = ExportScenes.export(scene, Format.json, true, false);
            Output rfb = ExportScenes.export(scene, Format.rfb, true, false);
            assertNull("JSON export error", json.error);
            assertNull("RFB export error", rfb.error);
            File dir = TestFixtures.tempDir("rigflow-ik-softness");
            try {
                File jsonFile = new File(dir, "scene.json"), rfbFile = new File(dir, "scene.rfb");
                Files.write(jsonFile.toPath(), json.bytes);
                Files.write(rfbFile.toPath(), rfb.bytes);
                ImportSkeletonJsonReader jr = new ImportSkeletonJsonReader(new NoAtlasAttachmentLoader());
                ImportSkeletonBinaryReader rr = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader());
                SkeletonData jd = jr.readSkeletonData(new FileHandle(jsonFile));
                SkeletonData rd = rr.readSkeletonData(new FileHandle(rfbFile));
                IkConstraintTimeline jIk = findIkTimeline(jd, "walk");
                IkConstraintTimeline rIk = findIkTimeline(rd, "walk");
                assertEquals("IK frame count (json)", 4, jIk.getFrameCount());
                assertEquals("IK frame count (rfb)", 4, rIk.getFrameCount());
                assertNear("frame 0 softness (json)", 0.0f, jIk.frames[2], 1e-4f);
                assertNear("frame 1 softness (json)", 5.0f, jIk.frames[6 + 2], 1e-4f);
                assertNear("frame 2 softness (json)", 2.0f, jIk.frames[12 + 2], 1e-4f);
                assertNear("frame 3 softness (json)", 2.0f, jIk.frames[18 + 2], 1e-4f);
                assertNear("frame 0 softness (rfb)", 0.0f, rIk.frames[2], 1e-4f);
                assertNear("frame 1 softness (rfb)", 5.0f, rIk.frames[6 + 2], 1e-4f);
                assertNear("frame 2 softness (rfb)", 2.0f, rIk.frames[12 + 2], 1e-4f);
                assertNear("frame 3 softness (rfb)", 2.0f, rIk.frames[18 + 2], 1e-4f);
                assertEquals("frame 0 curve is bezier (json)", 2, (int)jIk.getCurveType(0));
                assertEquals("frame 0 curve is bezier (rfb)", 2, (int)rIk.getCurveType(0));
                float[] jHandles = jr.curvesByTimeline.get(jIk).get(0);
                float[] rHandles = rr.curvesByTimeline.get(rIk).get(0);
                assertNear("cx1", rHandles[0], jHandles[0], 0.001f);
                assertNear("cy1", rHandles[1], jHandles[1], 0.01f);
                assertNear("cx2", rHandles[2], jHandles[2], 0.001f);
                assertNear("cy2", rHandles[3], jHandles[3], 0.01f);
                assertEquals("frame 1 curve is linear (json)", 0, (int)jIk.getCurveType(1));
                assertEquals("frame 1 curve is linear (rfb)", 0, (int)rIk.getCurveType(1));
                assertEquals("frame 2 curve is stepped when mix and softness stay equal (json)", 1, (int)jIk.getCurveType(2));
                assertEquals("frame 2 curve is stepped when mix and softness stay equal (rfb)", 1, (int)rIk.getCurveType(2));
            } finally {
                TestFixtures.deleteRecursively(dir);
            }
            return null;
        });
    }

    @Test(timeout = 300000)
    public void clippingAndBoundingBoxDefaultColorsAgree() throws Exception {
        TestFixtures.headless(() -> {
            // Case A: default colors on both clipping (ce3a3aff) and bounding box (60f000ff), with nonessential on & off
            for (boolean nonessential : new boolean[] {true, false}) {
                Scene defaultsScene = () -> {
                    Project project = ExportScenes.wide();
                    SkeletonModel s = TestFixtures.skeleton(project);
                    for (var att : s.attachments) {
                        if (att instanceof ClippingAttachmentModel) ((ClippingAttachmentModel)att).color.set(ClippingAttachmentModel.defaultColor);
                        if (att instanceof BoundingBoxAttachmentModel) ((BoundingBoxAttachmentModel)att).color.set(BoundingBoxAttachmentModel.defaultColor);
                    }
                    return project;
                };
                assertEquals("differences with default clipping/bbox colors (ne=" + nonessential + ")", "[]", differences(defaultsScene, nonessential).toString());
                verifyAttachmentColors(defaultsScene, nonessential, ClippingAttachmentModel.defaultColor.toString(), BoundingBoxAttachmentModel.defaultColor.toString());
            }

            // Case B: clipping attachment explicitly set to BoundingBoxAttachmentModel.defaultColor (60f000ff), directly guarding Divergence 8
            for (boolean nonessential : new boolean[] {true, false}) {
                Scene divergence8Scene = () -> {
                    Project project = ExportScenes.wide();
                    SkeletonModel s = TestFixtures.skeleton(project);
                    for (var att : s.attachments) {
                        if (att instanceof ClippingAttachmentModel) ((ClippingAttachmentModel)att).color.set(BoundingBoxAttachmentModel.defaultColor);
                    }
                    return project;
                };
                assertEquals("differences when clipping has bbox default color (ne=" + nonessential + ")", "[]", differences(divergence8Scene, nonessential).toString());
                String expectedClipColor = nonessential
                        ? BoundingBoxAttachmentModel.defaultColor.toString()
                        : ClippingAttachmentModel.defaultColor.toString();
                String expectedBboxColor = nonessential
                        ? "00ff00ff"
                        : BoundingBoxAttachmentModel.defaultColor.toString();
                verifyAttachmentColors(divergence8Scene, nonessential, expectedClipColor, expectedBboxColor);
            }
            return null;
        });
    }

    @Test(timeout = 300000)
    public void exportsWriteAtomicallyAndKeepExistingFileOnFailure() throws Exception {
        TestFixtures.headless(() -> {
            byte[] sentinel = "existing-content-sentinel".getBytes(StandardCharsets.UTF_8);

            // 1. Overwriting existing files (JSON compact, JSON pretty, RFB) succeeds cleanly with no .tmp leftovers
            for (boolean pretty : new boolean[] {false, true}) {
                File dir = TestFixtures.tempDir("rigflow-atomic-json-" + pretty);
                try {
                    File target = new File(dir, "skeleton.json");
                    Files.write(target.toPath(), sentinel);
                    SkeletonModel skeleton = ExportScenes.fixture().skeletons.first();
                    new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(target), JsonWriter.OutputType.json, pretty, true, false, new StringBuilder());
                    byte[] bytes = Files.readAllBytes(target.toPath());
                    assertTrue("JSON export non-empty (pretty=" + pretty + ")", bytes.length > sentinel.length);
                    SkeletonData parsed = new ImportSkeletonJsonReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(target));
                    assertNotNull("exported JSON readable (pretty=" + pretty + ")", parsed);
                    assertNoTempFiles(dir);
                } finally {
                    TestFixtures.deleteRecursively(dir);
                }
            }
            {
                File dir = TestFixtures.tempDir("rigflow-atomic-rfb");
                try {
                    File target = new File(dir, "skeleton.rfb");
                    Files.write(target.toPath(), sentinel);
                    SkeletonModel skeleton = ExportScenes.fixture().skeletons.first();
                    SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(target), true, false, new StringBuilder());
                    byte[] bytes = Files.readAllBytes(target.toPath());
                    assertTrue("RFB export non-empty", bytes.length > sentinel.length);
                    SkeletonData parsed = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(target));
                    assertNotNull("exported RFB readable", parsed);
                    assertNoTempFiles(dir);
                } finally {
                    TestFixtures.deleteRecursively(dir);
                }
            }

            // 2. Failing export (disabledSkinDeform) preserves existing file bytes and leaves zero .tmp files
            for (Format format : new Format[] {Format.json, Format.rfb}) {
                File dir = TestFixtures.tempDir("rigflow-atomic-fail-" + format);
                try {
                    File target = new File(dir, "out." + format);
                    Files.write(target.toPath(), sentinel);
                    SkeletonModel skeleton = ExportScenes.disabledSkinDeform().skeletons.first();
                    assertThrows("disabledSkinDeform should fail for " + format, RuntimeException.class, () -> {
                        if (format == Format.json) {
                            new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(target), JsonWriter.OutputType.json, false, true, false, new StringBuilder());
                        } else {
                            SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(target), true, false, new StringBuilder());
                        }
                    });
                    assertTrue("existing target preserved on planner failure for " + format, Arrays.equals(sentinel, Files.readAllBytes(target.toPath())));
                    assertNoTempFiles(dir);
                } finally {
                    TestFixtures.deleteRecursively(dir);
                }
            }

            // 3. Atomic move/replace failure (target is an existing non-empty directory) preserves directory & cleans .tmp
            for (Format format : new Format[] {Format.json, Format.rfb}) {
                File dir = TestFixtures.tempDir("rigflow-atomic-dirfail-" + format);
                try {
                    File targetDir = new File(dir, "occupied." + format);
                    assertTrue("mkdirs", targetDir.mkdirs());
                    File child = new File(targetDir, "keep.txt");
                    Files.write(child.toPath(), sentinel);
                    SkeletonModel skeleton = ExportScenes.fixture().skeletons.first();
                    assertThrows("export over non-empty dir should fail for " + format, RuntimeException.class, () -> {
                        if (format == Format.json) {
                            new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(targetDir), JsonWriter.OutputType.json, false, true, false, new StringBuilder());
                        } else {
                            SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(targetDir), true, false, new StringBuilder());
                        }
                    });
                    assertTrue("target directory preserved for " + format, targetDir.isDirectory());
                    assertTrue("child file preserved for " + format, Arrays.equals(sentinel, Files.readAllBytes(child.toPath())));
                    assertNoTempFiles(dir);
                } finally {
                    TestFixtures.deleteRecursively(dir);
                }
            }
            return null;
        });
    }

    private static IkConstraintTimeline findIkTimeline(SkeletonData data, String animationName) {
        Animation anim = data.findAnimation(animationName);
        assertNotNull("animation " + animationName, anim);
        for (Timeline tl : anim.timelines) {
            if (tl instanceof IkConstraintTimeline) return (IkConstraintTimeline)tl;
        }
        fail("IkConstraintTimeline not found in " + animationName);
        return null;
    }

    private static void verifyAttachmentColors(Scene scene, boolean nonessential, String expectedClipHex, String expectedBboxHex) throws Exception {
        SkeletonModel model = TestFixtures.skeleton(scene.make());
        String clipSlotName = null, clipAttName = null, bboxSlotName = null, bboxAttName = null;
        for (var att : model.attachments) {
            if (att instanceof ClippingAttachmentModel && !att.hasSkinPlaceholder()) {
                clipSlotName = att.slot.name.trim();
                clipAttName = att.name.trim();
            } else if (att instanceof BoundingBoxAttachmentModel && !att.hasSkinPlaceholder()) {
                bboxSlotName = att.slot.name.trim();
                bboxAttName = att.name.trim();
            }
        }
        assertNotNull("clipping attachment in scene", clipAttName);
        assertNotNull("bbox attachment in scene", bboxAttName);

        Output json = ExportScenes.export(scene, Format.json, nonessential, false);
        Output rfb = ExportScenes.export(scene, Format.rfb, nonessential, false);
        File dir = TestFixtures.tempDir("rigflow-color-verify");
        try {
            File jsonFile = new File(dir, "scene.json"), rfbFile = new File(dir, "scene.rfb");
            Files.write(jsonFile.toPath(), json.bytes);
            Files.write(rfbFile.toPath(), rfb.bytes);
            SkeletonData jd = new ImportSkeletonJsonReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(jsonFile));
            SkeletonData rd = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(rfbFile));

            ClippingAttachment jClip = (ClippingAttachment)jd.defaultSkin.getAttachment(jd.findSlot(clipSlotName).index, clipAttName);
            ClippingAttachment rClip = (ClippingAttachment)rd.defaultSkin.getAttachment(rd.findSlot(clipSlotName).index, clipAttName);
            BoundingBoxAttachment jBbox = (BoundingBoxAttachment)jd.defaultSkin.getAttachment(jd.findSlot(bboxSlotName).index, bboxAttName);
            BoundingBoxAttachment rBbox = (BoundingBoxAttachment)rd.defaultSkin.getAttachment(rd.findSlot(bboxSlotName).index, bboxAttName);

            assertEquals("json clipping color (ne=" + nonessential + ")", expectedClipHex, jClip.color.toString());
            assertEquals("rfb clipping color (ne=" + nonessential + ")", expectedClipHex, rClip.color.toString());
            assertEquals("json bbox color (ne=" + nonessential + ")", expectedBboxHex, jBbox.color.toString());
            assertEquals("rfb bbox color (ne=" + nonessential + ")", expectedBboxHex, rBbox.color.toString());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected <" + expected + "> +- " + tolerance + " but was <" + actual + ">", Math.abs(expected - actual) <= tolerance);
    }

    private static void assertNoTempFiles(File dir) {
        File[] files = dir.listFiles();
        assertNotNull("list directory " + dir, files);
        for (File f : files) {
            assertFalse("stray temp file in " + dir + ": " + f.getName(), f.getName().endsWith(".tmp"));
        }
    }

    private static void check(Scene scene, boolean nonessential, String[] expected) throws Exception {
        List<String> actual = TestFixtures.headless(() -> differences(scene, nonessential));
        String expectedText = String.join("\n", expected), actualText = String.join("\n", actual);
        assertTrue("the differences between the JSON and the binary export (nonessential " + nonessential + ") are not the expected ones:\n"
                + "--- actual (" + actual.size() + " lines) ---\n" + actualText + "\n--- expected (" + expected.length + " lines) ---\n" + expectedText, expectedText.equals(actualText));
    }

    /** Exports the scene twice (once to each format, each from a model made anew), reads both files back and lists what differs. */
    static List<String> differences(Scene scene, boolean nonessential) throws Exception {
        Output json = ExportScenes.export(scene, Format.json, nonessential, false);
        Output rfb = ExportScenes.export(scene, Format.rfb, nonessential, false);
        assertNull("JSON export error", json.error);
        assertNull("binary export error", rfb.error);
        File dir = TestFixtures.tempDir("rigflow-export-agree");
        try {
            File jsonFile = new File(dir, "scene.json"), rfbFile = new File(dir, "scene.rfb");
            Files.write(jsonFile.toPath(), json.bytes);
            Files.write(rfbFile.toPath(), rfb.bytes);
            ImportSkeletonJsonReader jsonReader = new ImportSkeletonJsonReader(new NoAtlasAttachmentLoader());
            ImportSkeletonBinaryReader rfbReader = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader());
            SkeletonData jsonData = jsonReader.readSkeletonData(new FileHandle(jsonFile));
            SkeletonData rfbData = rfbReader.readSkeletonData(new FileHandle(rfbFile));
            Comparison comparison = new Comparison(jsonData, jsonReader, rfbData, rfbReader, nonessential);
            comparison.compareAll();
            return comparison.diffs;
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ the comparison

    private static final class Comparison {
        final List<String> diffs = new ArrayList<>();
        final SkeletonData jd, rd;
        final ImportSkeletonJsonReader jr;
        final ImportSkeletonBinaryReader rr;
        final boolean nonessential;

        Comparison(SkeletonData jd, ImportSkeletonJsonReader jr, SkeletonData rd, ImportSkeletonBinaryReader rr, boolean nonessential) {
            this.jd = jd;
            this.jr = jr;
            this.rd = rd;
            this.rr = rr;
            this.nonessential = nonessential;
        }

        // -------------------------------------------------------------- recording differences

        /** Exact comparison; floats by their bits. */
        void same(String where, String what, Object json, Object rfb) {
            if (!equalValues(json, rfb)) diffs.add(where + " " + what + ": json " + show(json) + ", rfb " + show(rfb));
        }

        /** Comparison with the tolerance of the field (see DIGITS). */
        void number(String where, String field, float json, float rfb) {
            Integer decimals = DIGITS.get(field);
            assertNotNull("decimals of " + field + " in DIGITS", decimals);
            double tolerance = 0.5 * Math.pow(10.0, -decimals) + 4.0 * Math.ulp(Math.max(Math.abs(json), Math.abs(rfb)));
            if (!(Math.abs((double)json - (double)rfb) <= tolerance)) diffs.add(where + " " + field + ": json " + show(json) + ", rfb " + show(rfb));
        }

        void numbers(String where, String field, float[] json, float[] rfb) {
            if (json == null || rfb == null) {
                same(where, field, json, rfb);
                return;
            }
            if (json.length != rfb.length) {
                same(where, field + " count", json.length, rfb.length);
                return;
            }
            for (int i = 0; i < json.length; i++) number(where + "[" + i + "]", field, json[i], rfb[i]);
        }

        // -------------------------------------------------------------- the skeleton

        void compareAll() {
            String where = "skeleton";
            number(where, "skeleton.x", jd.x, rd.x);
            number(where, "skeleton.y", jd.y, rd.y);
            number(where, "skeleton.width", jd.width, rd.width);
            number(where, "skeleton.height", jd.height, rd.height);
            if (nonessential) {
                number(where, "skeleton.fps", jd.fps, rd.fps);
                same(where, "images", jd.imagesPath, rd.imagesPath);
                same(where, "audio", jd.audioPath, rd.audioPath);
            }
            bones();
            slots();
            ikConstraints();
            transformConstraints();
            pathConstraints();
            skins();
            events();
            animations();
        }

        void bones() {
            if (jd.bones.size != rd.bones.size) {
                same("bones", "count", jd.bones.size, rd.bones.size);
                return;
            }
            for (int i = 0; i < jd.bones.size; i++) {
                BoneData j = jd.bones.get(i), r = rd.bones.get(i);
                String where = "bone " + i + " " + j.name;
                same(where, "name", j.name, r.name);
                same(where, "parent", j.parent == null ? null : j.parent.name, r.parent == null ? null : r.parent.name);
                number(where, "bone.length", j.length, r.length);
                number(where, "bone.rotation", j.rotation, r.rotation);
                number(where, "bone.x", j.x, r.x);
                number(where, "bone.y", j.y, r.y);
                number(where, "bone.scaleX", j.scaleX, r.scaleX);
                number(where, "bone.scaleY", j.scaleY, r.scaleY);
                number(where, "bone.shearX", j.shearX, r.shearX);
                number(where, "bone.shearY", j.shearY, r.shearY);
                same(where, "transform", j.transformMode, r.transformMode);
                same(where, "skin required", j.skinRequired, r.skinRequired);
                if (nonessential) same(where, "color", j.color.toString(), r.color.toString());
            }
        }

        void slots() {
            if (jd.slots.size != rd.slots.size) {
                same("slots", "count", jd.slots.size, rd.slots.size);
                return;
            }
            for (int i = 0; i < jd.slots.size; i++) {
                SlotData j = jd.slots.get(i), r = rd.slots.get(i);
                String where = "slot " + i + " " + j.name;
                same(where, "name", j.name, r.name);
                same(where, "bone", j.boneData.name, r.boneData.name);
                same(where, "color", j.color.toString(), r.color.toString());
                same(where, "dark color", dark(j.darkColor), dark(r.darkColor));
                same(where, "attachment", j.attachmentName, r.attachmentName);
                same(where, "blend", j.blendMode, r.blendMode);
            }
        }

        /** The red, green and blue of a dark colour as text: both exports write only these three, and the readers differ in the alpha they give. */
        String dark(com.badlogic.gdx.graphics.Color color) {
            return color == null ? null : color.toString().substring(0, 6);
        }

        /** A draw order key without a change is null when the JSON reader read it (no offsets) and the slots in setup order when the binary reader did (0 offsets). */
        int[] drawOrder(int[] order, int slotCount) {
            if (order != null) return order;
            int[] setup = new int[slotCount];
            for (int i = 0; i < slotCount; i++) setup[i] = i;
            return setup;
        }

        void constraintBase(String where, ConstraintData j, ConstraintData r) {
            same(where, "name", j.name, r.name);
            same(where, "order", j.order, r.order);
            same(where, "skin required", j.skinRequired, r.skinRequired);
        }

        List<String> boneNames(Array<BoneData> bones) {
            List<String> names = new ArrayList<>();
            for (BoneData bone : bones) names.add(bone.name);
            return names;
        }

        void ikConstraints() {
            if (jd.ikConstraints.size != rd.ikConstraints.size) {
                same("ik constraints", "count", jd.ikConstraints.size, rd.ikConstraints.size);
                return;
            }
            for (int i = 0; i < jd.ikConstraints.size; i++) {
                IkConstraintData j = jd.ikConstraints.get(i), r = rd.ikConstraints.get(i);
                String where = "ik " + i + " " + j.name;
                constraintBase(where, j, r);
                same(where, "bones", boneNames(j.bones), boneNames(r.bones));
                same(where, "target", j.target.name, r.target.name);
                number(where, "ik.mix", j.mix, r.mix);
                number(where, "ik.softness", j.softness, r.softness);
                same(where, "bend direction", j.bendDirection, r.bendDirection);
                same(where, "compress", j.shouldCompress, r.shouldCompress);
                same(where, "stretch", j.shouldStretch, r.shouldStretch);
                same(where, "uniform", j.isUniform, r.isUniform);
            }
        }

        void transformConstraints() {
            if (jd.transformConstraints.size != rd.transformConstraints.size) {
                same("transform constraints", "count", jd.transformConstraints.size, rd.transformConstraints.size);
                return;
            }
            for (int i = 0; i < jd.transformConstraints.size; i++) {
                TransformConstraintData j = jd.transformConstraints.get(i), r = rd.transformConstraints.get(i);
                String where = "transform " + i + " " + j.name;
                constraintBase(where, j, r);
                same(where, "bones", boneNames(j.bones), boneNames(r.bones));
                same(where, "target", j.target.name, r.target.name);
                number(where, "transform.rotation", j.rotationOffset, r.rotationOffset);
                same(where, "local", j.local, r.local);
                same(where, "relative", j.relative, r.relative);
                number(where, "transform.x", j.translationXOffset, r.translationXOffset);
                number(where, "transform.y", j.translationYOffset, r.translationYOffset);
                number(where, "transform.scaleX", j.scaleXOffset, r.scaleXOffset);
                number(where, "transform.scaleY", j.scaleYOffset, r.scaleYOffset);
                number(where, "transform.shearY", j.shearYOffset, r.shearYOffset);
                number(where, "transform.rotateMix", j.rotationMix, r.rotationMix);
                number(where, "transform.translateMix", j.translationMix, r.translationMix);
                number(where, "transform.scaleMix", j.scaleMix, r.scaleMix);
                number(where, "transform.shearMix", j.shearMix, r.shearMix);
            }
        }

        void pathConstraints() {
            if (jd.pathConstraints.size != rd.pathConstraints.size) {
                same("path constraints", "count", jd.pathConstraints.size, rd.pathConstraints.size);
                return;
            }
            for (int i = 0; i < jd.pathConstraints.size; i++) {
                PathConstraintData j = jd.pathConstraints.get(i), r = rd.pathConstraints.get(i);
                String where = "path " + i + " " + j.name;
                constraintBase(where, j, r);
                same(where, "bones", boneNames(j.bones), boneNames(r.bones));
                same(where, "target", j.target.name, r.target.name);
                same(where, "position mode", j.positionMode, r.positionMode);
                same(where, "spacing mode", j.spacingMode, r.spacingMode);
                same(where, "rotate mode", j.rotateMode, r.rotateMode);
                number(where, "path.rotation", j.offsetRotation, r.offsetRotation);
                number(where, "path.position", j.position, r.position);
                number(where, "path.spacing", j.spacing, r.spacing);
                number(where, "path.rotateMix", j.rotateMix, r.rotateMix);
                number(where, "path.translateMix", j.translateMix, r.translateMix);
            }
        }

        // -------------------------------------------------------------- skins and attachments

        void skins() {
            List<String> jn = new ArrayList<>(), rn = new ArrayList<>();
            for (Skin skin : jd.skins) jn.add(skin.name);
            for (Skin skin : rd.skins) rn.add(skin.name);
            same("skins", "names", jn, rn);
            for (Skin j : jd.skins) {
                Skin r = null;
                for (Skin skin : rd.skins) if (skin.name.equals(j.name)) r = skin;
                if (r != null) skin(j, r);
            }
        }

        List<String> constraintNames(Skin skin) {
            List<String> names = new ArrayList<>();
            for (ConstraintData constraint : skin.constraints) names.add(constraint.getClass().getSimpleName() + " " + constraint.name);
            return names;
        }

        Map<String, Attachment> entries(SkeletonData data, Skin skin) {
            Map<String, Attachment> entries = new LinkedHashMap<>();
            Array<SkinEntry> ordered = skin.attachmentMap.orderedKeys(); // in the order the entries were put (the order of the file)
            for (int i = 0; i < ordered.size; i++) {
                SkinEntry entry = ordered.get(i);
                entries.put(data.slots.get(entry.slotIndex).name + "/" + entry.name, entry.attachment);
            }
            return entries;
        }

        void skin(Skin j, Skin r) {
            String where = "skin " + j.name;
            same(where, "bones", boneNames(j.bones), boneNames(r.bones));
            same(where, "constraints", constraintNames(j), constraintNames(r));
            Map<String, Attachment> je = entries(jd, j), re = entries(rd, r);
            List<String> jo = new ArrayList<>(), ro = new ArrayList<>();
            for (String key : je.keySet()) {
                if (!re.containsKey(key)) {
                    diffs.add(where + " entry " + key + ": json has it, rfb has not");
                    continue;
                }
                jo.add(key);
                attachment(where + " entry " + key, je.get(key), re.get(key));
            }
            for (String key : re.keySet()) {
                if (!je.containsKey(key)) diffs.add(where + " entry " + key + ": rfb has it, json has not");
                else ro.add(key);
            }
            // the order of the slots, then the order of the entries of each slot
            Map<String, List<String>> js = bySlot(jo), rs = bySlot(ro);
            if (!new ArrayList<>(js.keySet()).equals(new ArrayList<>(rs.keySet()))) diffs.add(where + " order of the slots: json " + js.keySet() + ", rfb " + rs.keySet());
            for (String slot : js.keySet()) {
                if (rs.containsKey(slot) && !js.get(slot).equals(rs.get(slot))) diffs.add(where + " slot " + slot + " order of the entries: json " + js.get(slot) + ", rfb " + rs.get(slot));
            }
        }

        /** Entries (slot name / entry name) by slot, the slots in the order of their first entry and the entries in the order given. */
        Map<String, List<String>> bySlot(List<String> entries) {
            Map<String, List<String>> bySlot = new LinkedHashMap<>();
            for (String entry : entries) bySlot.computeIfAbsent(entry.substring(0, entry.indexOf('/')), k -> new ArrayList<>()).add(entry.substring(entry.indexOf('/') + 1));
            return bySlot;
        }

        String skinOf(SkeletonData data, Attachment attachment) {
            for (int i = 0; i < data.skins.size; i++) { // an index loop: skinOf is called inside loops over the same arrays, whose iterators cannot be nested
                Skin skin = data.skins.get(i);
                ObjectMap.Keys<SkinEntry> keys = new ObjectMap.Keys<>(skin.attachmentMap); // not keys(): its iterators are shared and cannot be used nested
                while (keys.hasNext()) if (keys.next().attachment == attachment) return skin.name;
            }
            return null;
        }

        void vertices(String where, String field, VertexAttachment j, VertexAttachment r) {
            same(where, "world vertices length", j.worldVerticesLength, r.worldVerticesLength);
            same(where, "bones", j.bones, r.bones);
            numbers(where, field, j.vertices, r.vertices);
        }

        void attachment(String where, Attachment j, Attachment r) {
            if (j.getClass() != r.getClass()) {
                same(where, "type", j.getClass().getSimpleName(), r.getClass().getSimpleName());
                return;
            }
            same(where, "name", j.getName(), r.getName());
            if (j instanceof RegionAttachment) {
                RegionAttachment a = (RegionAttachment)j, b = (RegionAttachment)r;
                same(where, "path", a.path, b.path);
                number(where, "region.x", a.x, b.x);
                number(where, "region.y", a.y, b.y);
                number(where, "region.scaleX", a.scaleX, b.scaleX);
                number(where, "region.scaleY", a.scaleY, b.scaleY);
                number(where, "region.rotation", a.rotation, b.rotation);
                number(where, "region.width", a.width, b.width);
                number(where, "region.height", a.height, b.height);
                same(where, "color", a.color.toString(), b.color.toString());
            } else if (j instanceof MeshAttachment) {
                MeshAttachment a = (MeshAttachment)j, b = (MeshAttachment)r;
                same(where, "path", a.path, b.path);
                same(where, "color", a.color.toString(), b.color.toString());
                numbers(where, "mesh.uvs", a.regionUVs, b.regionUVs);
                same(where, "triangles", a.triangles, b.triangles);
                same(where, "hull length", a.hullLength, b.hullLength);
                if (nonessential) {
                    same(where, "edges", a.edges, b.edges);
                    same(where, "width", a.width, b.width);
                    same(where, "height", a.height, b.height);
                }
                same(where, "linked", a.parentMesh != null, b.parentMesh != null);
                if (a.parentMesh != null && b.parentMesh != null) {
                    same(where, "parent", a.parentMesh.getName(), b.parentMesh.getName());
                    same(where, "parent skin", skinOf(jd, a.parentMesh), skinOf(rd, b.parentMesh));
                    same(where, "inherits the deform", a.deformAttachment == a.parentMesh, b.deformAttachment == b.parentMesh);
                }
                vertices(where, "mesh.vertices", a, b);
            } else if (j instanceof BoundingBoxAttachment) {
                vertices(where, "boundingbox.vertices", (VertexAttachment)j, (VertexAttachment)r);
                same(where, "color", ((BoundingBoxAttachment)j).color.toString(), ((BoundingBoxAttachment)r).color.toString());
            } else if (j instanceof ClippingAttachment) {
                ClippingAttachment a = (ClippingAttachment)j, b = (ClippingAttachment)r;
                same(where, "end slot", a.endSlot == null ? null : a.endSlot.name, b.endSlot == null ? null : b.endSlot.name);
                vertices(where, "clipping.vertices", a, b);
                same(where, "color", a.color.toString(), b.color.toString());
            } else if (j instanceof PathAttachment) {
                PathAttachment a = (PathAttachment)j, b = (PathAttachment)r;
                same(where, "closed", a.closed, b.closed);
                same(where, "constant speed", a.constantSpeed, b.constantSpeed);
                numbers(where, "pathattachment.lengths", a.lengths, b.lengths);
                vertices(where, "pathattachment.vertices", a, b);
                same(where, "color", a.color.toString(), b.color.toString());
            } else if (j instanceof PointAttachment) {
                PointAttachment a = (PointAttachment)j, b = (PointAttachment)r;
                number(where, "point.x", a.x, b.x);
                number(where, "point.y", a.y, b.y);
                number(where, "point.rotation", a.rotation, b.rotation);
                same(where, "color", a.color.toString(), b.color.toString());
            } else {
                fail("an attachment type this test does not know: " + j.getClass());
            }
        }

        // -------------------------------------------------------------- events

        void events() {
            if (jd.events.size != rd.events.size) {
                same("events", "count", jd.events.size, rd.events.size);
                return;
            }
            for (int i = 0; i < jd.events.size; i++) {
                EventData j = jd.events.get(i), r = rd.events.get(i);
                String where = "event " + i + " " + j.name;
                same(where, "name", j.name, r.name);
                same(where, "int", j.intValue, r.intValue);
                same(where, "float", j.floatValue, r.floatValue);
                same(where, "string", j.stringValue, r.stringValue);
                same(where, "audio", j.audioPath, r.audioPath);
                number(where, "event.volume", j.volume, r.volume);
                number(where, "event.balance", j.balance, r.balance);
            }
        }

        // -------------------------------------------------------------- animations

        void animations() {
            List<String> jn = new ArrayList<>(), rn = new ArrayList<>();
            for (Animation animation : jd.animations) jn.add(animation.name);
            for (Animation animation : rd.animations) rn.add(animation.name);
            same("animations", "names", jn, rn);
            for (Animation j : jd.animations) {
                for (Animation r : rd.animations) if (r.name.equals(j.name)) animation(j, r);
            }
        }

        Map<String, Timeline> timelinesOf(SkeletonData data, Animation animation) {
            Map<String, Timeline> timelines = new LinkedHashMap<>();
            for (Timeline timeline : animation.timelines) {
                String key = key(data, timeline);
                assertNull("one timeline of " + key + " in animation " + animation.name, timelines.put(key, timeline));
            }
            return timelines;
        }

        String boneName(SkeletonData data, int index) {
            return data.bones.get(index).name;
        }

        String slotName(SkeletonData data, int index) {
            return data.slots.get(index).name;
        }

        /** What the timeline animates, as text: its kind and its bone, slot, constraint or (deform) skin, slot and attachment. */
        String key(SkeletonData data, Timeline timeline) {
            String kind = timeline.getClass().getSimpleName();
            if (timeline instanceof RotateTimeline) return kind + " bone " + boneName(data, ((RotateTimeline)timeline).boneIndex);
            if (timeline instanceof TranslateTimeline) return kind + " bone " + boneName(data, ((TranslateTimeline)timeline).boneIndex);
            if (timeline instanceof ColorTimeline) return kind + " slot " + slotName(data, ((ColorTimeline)timeline).slotIndex);
            if (timeline instanceof TwoColorTimeline) return kind + " slot " + slotName(data, ((TwoColorTimeline)timeline).slotIndex);
            if (timeline instanceof AttachmentTimeline) return kind + " slot " + slotName(data, ((AttachmentTimeline)timeline).slotIndex);
            if (timeline instanceof IkConstraintTimeline) return kind + " " + data.ikConstraints.get(((IkConstraintTimeline)timeline).ikConstraintIndex).name;
            if (timeline instanceof TransformConstraintTimeline) return kind + " " + data.transformConstraints.get(((TransformConstraintTimeline)timeline).transformConstraintIndex).name;
            if (timeline instanceof PathConstraintPositionTimeline) return kind + " " + data.pathConstraints.get(((PathConstraintPositionTimeline)timeline).pathConstraintIndex).name;
            if (timeline instanceof PathConstraintMixTimeline) return kind + " " + data.pathConstraints.get(((PathConstraintMixTimeline)timeline).pathConstraintIndex).name;
            if (timeline instanceof DeformTimeline) {
                DeformTimeline deform = (DeformTimeline)timeline;
                return kind + " skin " + skinOf(data, deform.vertexAttachment) + " slot " + slotName(data, deform.slotIndex) + " attachment " + deform.vertexAttachment.getName();
            }
            return kind;
        }

        /** The kinds of the colour and attachment timelines of each slot, in the order the animation lists them. */
        Map<String, List<String>> slotTimelineOrder(SkeletonData data, Animation animation) {
            Map<String, List<String>> order = new LinkedHashMap<>();
            for (Timeline timeline : animation.timelines) {
                int slot;
                if (timeline instanceof ColorTimeline) slot = ((ColorTimeline)timeline).slotIndex;
                else if (timeline instanceof TwoColorTimeline) slot = ((TwoColorTimeline)timeline).slotIndex;
                else if (timeline instanceof AttachmentTimeline) slot = ((AttachmentTimeline)timeline).slotIndex;
                else continue;
                order.computeIfAbsent(slotName(data, slot), k -> new ArrayList<>()).add(timeline.getClass().getSimpleName());
            }
            return order;
        }

        void animation(Animation j, Animation r) {
            String where = "animation " + j.name;
            number(where, "time", j.duration, r.duration);
            Map<String, Timeline> jt = timelinesOf(jd, j), rt = timelinesOf(rd, r);
            for (String key : jt.keySet()) {
                if (!rt.containsKey(key)) diffs.add(where + " " + key + ": json has it, rfb has not");
                else timeline(where + " " + key, jt.get(key), rt.get(key));
            }
            for (String key : rt.keySet()) if (!jt.containsKey(key)) diffs.add(where + " " + key + ": rfb has it, json has not");
            Map<String, List<String>> jo = slotTimelineOrder(jd, j), ro = slotTimelineOrder(rd, r);
            for (String slot : jo.keySet()) {
                if (ro.containsKey(slot) && !jo.get(slot).equals(ro.get(slot)))
                    diffs.add(where + " slot " + slot + " order of the timelines: json " + jo.get(slot) + ", rfb " + ro.get(slot));
            }
        }

        /**
         * Compares the frames of two timelines of the same kind, laid out as float[] frames with stride values per frame; fields.get(c) is
         * the DIGITS field of column c, or null for a column that is compared exactly.
         */
        void frames(String where, float[] j, float[] r, String[] labels, String[] fields) {
            int stride = labels.length;
            if (j.length != r.length) {
                same(where, "frames", j.length / stride, r.length / stride);
                return;
            }
            for (int frame = 0; frame < j.length / stride; frame++) {
                for (int column = 0; column < stride; column++) {
                    String at = where + " frame " + frame;
                    float a = j[frame * stride + column], b = r[frame * stride + column];
                    if (fields[column] == null) same(at, labels[column], a, b);
                    else number(at, fields[column], a, b);
                }
            }
        }

        /** The kind of each curve and, for a bezier curve, its handles. */
        void curves(String where, CurveTimeline j, CurveTimeline r) {
            if (j.getFrameCount() != r.getFrameCount()) return; // the frames comparison has reported it
            IntMap<float[]> jh = jr.curvesByTimeline.get(j), rh = rr.curvesByTimeline.get(r);
            String[] kinds = {"linear", "stepped", "bezier"};
            for (int frame = 0; frame < j.getFrameCount() - 1; frame++) {
                String at = where + " frame " + frame;
                int a = (int)j.getCurveType(frame), b = (int)r.getCurveType(frame);
                same(at, "curve", kinds[a], kinds[b]);
                if (a == 2 && b == 2) {
                    float[] ha = jh.get(frame), hb = rh.get(frame);
                    number(at, "curve.cx1", ha[0], hb[0]);
                    number(at, "curve.cy1", ha[1], hb[1]);
                    number(at, "curve.cx2", ha[2], hb[2]);
                    number(at, "curve.cy2", ha[3], hb[3]);
                }
            }
        }

        void timeline(String where, Timeline j, Timeline r) {
            if (j.getClass() != r.getClass()) {
                same(where, "kind", j.getClass().getSimpleName(), r.getClass().getSimpleName());
                return;
            }
            if (j instanceof RotateTimeline) {
                frames(where, ((RotateTimeline)j).frames, ((RotateTimeline)r).frames, new String[] {"time", "angle"}, new String[] {"time", "rotate.angle"});
            } else if (j instanceof TranslateTimeline) {
                String value = j instanceof ScaleTimeline ? "scale.value" : j instanceof ShearTimeline ? "shear.value" : "translate.value";
                frames(where, ((TranslateTimeline)j).frames, ((TranslateTimeline)r).frames, new String[] {"time", "x", "y"}, new String[] {"time", value, value});
            } else if (j instanceof ColorTimeline) {
                frames(where, ((ColorTimeline)j).frames, ((ColorTimeline)r).frames, new String[] {"time", "r", "g", "b", "a"}, new String[] {"time", null, null, null, null});
            } else if (j instanceof TwoColorTimeline) {
                frames(where, ((TwoColorTimeline)j).frames, ((TwoColorTimeline)r).frames,
                        new String[] {"time", "r", "g", "b", "a", "r2", "g2", "b2"}, new String[] {"time", null, null, null, null, null, null, null});
            } else if (j instanceof IkConstraintTimeline) {
                // bend direction, compress and stretch are integer/boolean flags compared exact; mix (4) and softness (2) use DIGITS tolerance
                frames(where, ((IkConstraintTimeline)j).frames, ((IkConstraintTimeline)r).frames,
                        new String[] {"time", "mix", "softness", "bend direction", "compress", "stretch"}, new String[] {"time", "ikkey.mix", "ikkey.softness", null, null, null});
            } else if (j instanceof TransformConstraintTimeline) {
                frames(where, ((TransformConstraintTimeline)j).frames, ((TransformConstraintTimeline)r).frames,
                        new String[] {"time", "rotate mix", "translate mix", "scale mix", "shear mix"},
                        new String[] {"time", "transformkey.rotateMix", "transformkey.translateMix", "transformkey.scaleMix", "transformkey.shearMix"});
            } else if (j instanceof PathConstraintMixTimeline) {
                frames(where, ((PathConstraintMixTimeline)j).frames, ((PathConstraintMixTimeline)r).frames,
                        new String[] {"time", "rotate mix", "translate mix"}, new String[] {"time", "pathkey.rotateMix", "pathkey.translateMix"});
            } else if (j instanceof PathConstraintPositionTimeline) {
                frames(where, ((PathConstraintPositionTimeline)j).frames, ((PathConstraintPositionTimeline)r).frames,
                        new String[] {"time", "value"}, new String[] {"time", "pathkey.value"});
            } else if (j instanceof DeformTimeline) {
                DeformTimeline a = (DeformTimeline)j, b = (DeformTimeline)r;
                frames(where, a.frames, b.frames, new String[] {"time"}, new String[] {"time"});
                if (a.frames.length == b.frames.length) for (int frame = 0; frame < a.frames.length; frame++) numbers(where + " frame " + frame, "deform.vertices", a.frameVertices[frame], b.frameVertices[frame]);
            } else if (j instanceof AttachmentTimeline) {
                AttachmentTimeline a = (AttachmentTimeline)j, b = (AttachmentTimeline)r;
                frames(where, a.frames, b.frames, new String[] {"time"}, new String[] {"time"});
                same(where, "names", Arrays.asList(a.stringArray), Arrays.asList(b.stringArray));
            } else if (j instanceof DrawOrderTimeline) {
                DrawOrderTimeline a = (DrawOrderTimeline)j, b = (DrawOrderTimeline)r;
                frames(where, a.frames, b.frames, new String[] {"time"}, new String[] {"time"});
                if (a.frames.length == b.frames.length) for (int frame = 0; frame < a.frames.length; frame++) same(where + " frame " + frame, "draw order", drawOrder(a.intValues[frame], jd.slots.size), drawOrder(b.intValues[frame], rd.slots.size));
            } else if (j instanceof EventTimeline) {
                EventTimeline a = (EventTimeline)j, b = (EventTimeline)r;
                frames(where, a.frames, b.frames, new String[] {"time"}, new String[] {"time"});
                if (a.frames.length == b.frames.length) {
                    for (int frame = 0; frame < a.frames.length; frame++) {
                        SkeletonEvent x = a.skeletonEventArray[frame], y = b.skeletonEventArray[frame];
                        String at = where + " frame " + frame;
                        same(at, "event", x.eventData.name, y.eventData.name);
                        same(at, "int", x.intValue, y.intValue);
                        same(at, "float", x.floatValue, y.floatValue);
                        same(at, "string", x.text, y.text);
                        same(at, "volume", x.volume, y.volume);
                        same(at, "balance", x.balance, y.balance);
                    }
                }
            } else {
                fail("a timeline kind this test does not know: " + j.getClass());
            }
            if (j instanceof CurveTimeline) curves(where, (CurveTimeline)j, (CurveTimeline)r);
        }
    }

    // ------------------------------------------------------------------ values as text

    private static boolean equalValues(Object a, Object b) {
        if (a instanceof float[] && b instanceof float[]) return Arrays.equals((float[])a, (float[])b);
        if (a instanceof int[] && b instanceof int[]) return Arrays.equals((int[])a, (int[])b);
        if (a instanceof short[] && b instanceof short[]) return Arrays.equals((short[])a, (short[])b);
        return Objects.equals(a, b);
    }

    private static String show(Object value) {
        if (value == null) return "null";
        if (value instanceof Float) return fmt((Float)value);
        if (value instanceof float[]) {
            StringBuilder text = new StringBuilder("[");
            for (float v : (float[])value) text.append(text.length() > 1 ? ", " : "").append(fmt(v));
            return text.append(']').toString();
        }
        if (value instanceof int[]) return Arrays.toString((int[])value);
        if (value instanceof short[]) return Arrays.toString((short[])value);
        return String.valueOf(value);
    }

    /** A float with at most five decimals, without the noise of the float's own digits. */
    private static String fmt(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return String.valueOf(value);
        return new BigDecimal(value).setScale(5, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
