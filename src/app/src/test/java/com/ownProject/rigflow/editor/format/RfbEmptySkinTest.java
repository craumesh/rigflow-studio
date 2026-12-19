package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentType;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that .rfb export leaves out the skins that have no attachments, but the skin
 * number of a deform timeline is counted in the list that still has them, so the timeline's skin number is that of another skin (or past
 * the end of the list). The JSON export writes the skins that have no attachments.
 * <p>
 * The skeleton has three skins besides the default one, all with "export" on: "a-empty" (no attachments), "b-alt" (the mesh "m",
 * with a deform key in the animation "wave") and "c-empty" (no attachments). The importer lists skins by name, so that is their order.
 * <ul>
 * <li>{@code rfbListsTheSkinsOfTheJsonExportAndNumbersTheDeformSkin}: the skin chunk of the .rfb export holds the skins the JSON
 * export of the same skeleton lists, in that order, and the skin number of the deform timeline (the default skin is number 0) points at
 * "b-alt". The chunks are decoded here (RfbBuffer.Reader), not by RfbReader, so the result does not depend on the reader.</li>
 * <li>{@code rfbReadBackKeepsTheSkinsAndTheDeformSkin}: the .rfb is read again through the importer (the way Import Data and
 * the command line read it): no exception, the skins read back are those of the JSON export, and the deform timeline belongs to the
 * mesh "m" of the skin "b-alt".</li>
 * </ul>
 */
public class RfbEmptySkinTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"rfb_empty_skin\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s1\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [\n"
            + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"base\": { \"width\": 10, \"height\": 10 } } } },\n"
            + "  { \"name\": \"a-empty\", \"attachments\": {} },\n"
            + "  { \"name\": \"b-alt\", \"attachments\": { \"s1\": { \"m\": { \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ],\n"
            + "      \"triangles\": [ 0, 1, 2, 0, 2, 3 ], \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ], \"hull\": 4,\n"
            + "      \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 } } } },\n"
            + "  { \"name\": \"c-empty\", \"attachments\": {} }\n"
            + "],\n"
            + "\"animations\": { \"wave\": { \"deform\": { \"b-alt\": { \"s1\": { \"m\": [\n"
            + "    { \"time\": 0 },\n"
            + "    { \"time\": 1, \"offset\": 0, \"vertices\": [ 1, 2, 0, 0, 0, 0, 3, 4 ] }\n"
            + "  ] } } } } }\n"
            + "}\n";

    private static final List<String> SKINS = Arrays.asList("a-empty", "b-alt", "c-empty");

    /**
     * The importer's skeleton in a new project that is also the editor's project: the warning "Skin has no attachments" of both exports
     * names the skin through EditorGlobals.describeSkin, which asks the editor's project (the headless editor of the tests has none).
     */
    private static SkeletonModel importFile(File file, String name) {
        Project project = new Project();
        EditorGlobals.editor.project = project;
        return new SkeletonDataImporter().importSkeleton(project, new FileHandle(file), name, 1.0f, new StringBuilder());
    }

    private static List<String> skinNames(SkeletonModel skeleton) {
        List<String> names = new ArrayList<>();
        for (SkinModel skin : skeleton.skins) names.add(skin.name);
        return names;
    }

    private interface Body {
        void run(File dir, File json) throws Exception;
    }

    private static void inHeadlessEditor(Body body) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-rfb-empty-skin");
        try {
            TestFixtures.headless(() -> {
                Project previousProject = EditorGlobals.editor.project;
                try {
                    File json = new File(dir, "skins.json");
                    Files.write(json.toPath(), JSON.getBytes(StandardCharsets.UTF_8));
                    body.run(dir, json);
                } finally {
                    EditorGlobals.editor.project = previousProject;
                }
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** The names of the skins ("skins" of the JSON export of this skeleton) without the default skin. */
    private static List<String> jsonExportSkins(File json) throws Exception {
        SkeletonModel original = importFile(json, "skins");
        assertEquals("premise: the skins of the imported skeleton (empty ones included)", SKINS, skinNames(original));
        for (SkinModel skin : original.skins) assertTrue("premise: export is on for the skin " + skin.name, skin.exportEnabled);
        byte[] jsonBytes = TestFixtures.exportJson(original, false, false);
        JsonValue root = new JsonReader().parse(new String(jsonBytes, StandardCharsets.UTF_8));
        List<String> names = new ArrayList<>();
        for (JsonValue skin = root.get("skins").child; skin != null; skin = skin.next) {
            String name = skin.getString("name");
            if (!name.equals("default")) names.add(name);
        }
        assertEquals("skins of the JSON export (default skin left out)", SKINS, names);
        return names;
    }

    private static byte[] exportRfb(File json) throws Exception {
        return TestFixtures.exportRfb(importFile(json, "skins"), false, false); // a fresh import: an export sorts bones in the model it exports
    }

    // ------------------------------------------------------------------ the chunks of an .rfb, decoded without RfbReader

    /** The inflated chunks of an .rfb by tag (see RfbReader.read for the container: 20-byte header, 16-byte directory entries, payloads). */
    private static Map<Integer, byte[]> chunks(byte[] file) throws IOException {
        RfbBuffer.Reader header = new RfbBuffer.Reader(file, null);
        header.readInt(); // magic
        header.readUnsignedShort(); // major
        header.readUnsignedShort(); // minor
        header.readUnsignedShort(); // flags
        int count = header.readUnsignedShort();
        header.readInt(); // crc32
        header.readInt(); // total uncompressed
        int[] tags = new int[count], rawLengths = new int[count], storedLengths = new int[count], flags = new int[count];
        for (int i = 0; i < count; ++i) {
            tags[i] = header.readInt();
            rawLengths[i] = header.readInt();
            storedLengths[i] = header.readInt();
            flags[i] = header.readInt();
        }
        Map<Integer, byte[]> result = new HashMap<>();
        for (int i = 0; i < count; ++i) {
            byte[] stored = header.readBytes(storedLengths[i]);
            result.put(tags[i], (flags[i] & RfbFormat.CHUNK_FLAG_DEFLATE) != 0 ? RfbFormat.inflate(stored, rawLengths[i]) : stored);
        }
        return result;
    }

    /** Reads one attachment of the skin chunk (an export without nonessential data): a region, or an unweighted mesh. */
    private static void skipAttachment(RfbBuffer.Reader in) throws IOException {
        in.readStringRef(); // key
        in.readStringRef(); // name, or null when it is the key
        int type = in.readByte();
        if (type == AttachmentType.region.ordinal()) {
            in.readStringRef(); // path
            for (int i = 0; i < 7; ++i) in.readFloat(); // rotation, x, y, scale x and y, width, height
            in.readInt(); // color
        } else if (type == AttachmentType.mesh.ordinal()) {
            in.readStringRef(); // path
            in.readInt(); // color
            int vertexCount = in.readVarInt(true);
            for (int i = 0; i < vertexCount * 2; ++i) in.readFloat(); // uvs
            int triangleIndices = in.readVarInt(true);
            for (int i = 0; i < triangleIndices; ++i) in.readShort();
            assertFalse("premise: the mesh is not weighted", in.readBoolean());
            for (int i = 0; i < vertexCount * 2; ++i) in.readFloat(); // vertices
            in.readVarInt(true); // hull length / 2
        } else {
            fail("premise: attachment type " + type + " in the skin chunk is not decoded by this test");
        }
    }

    /** The names of the skins besides the default one, in the order of the skin chunk. */
    private static List<String> namedSkinsOfTheChunk(Map<Integer, byte[]> chunks, RfbStringPool pool) throws IOException {
        RfbBuffer.Reader in = new RfbBuffer.Reader(chunks.get(RfbFormat.TAG_SKIN), pool);
        int defaultSlots = in.readVarInt(true);
        assertEquals("premise: slots with attachments in the default skin", 1, defaultSlots);
        in.readVarInt(true); // slot number
        int attachments = in.readVarInt(true);
        for (int a = 0; a < attachments; ++a) skipAttachment(in);
        List<String> names = new ArrayList<>();
        int skins = in.readVarInt(true);
        for (int s = 0; s < skins; ++s) {
            names.add(in.readStringRef());
            for (int list = 0; list < 4; ++list) { // bones, then IK, transform and path constraints of the skin
                int count = in.readVarInt(true);
                for (int i = 0; i < count; ++i) in.readVarInt(true);
            }
            int slots = in.readVarInt(true);
            for (int i = 0; i < slots; ++i) {
                in.readVarInt(true); // slot number
                int count = in.readVarInt(true);
                for (int a = 0; a < count; ++a) skipAttachment(in);
            }
        }
        return names;
    }

    /** The skin number of the deform timeline of the only animation (the animation has no other timelines). */
    private static int deformSkinNumber(Map<Integer, byte[]> chunks, RfbStringPool pool) throws IOException {
        RfbBuffer.Reader in = new RfbBuffer.Reader(chunks.get(RfbFormat.TAG_ANIM), pool);
        assertEquals("premise: animations in the .rfb", 1, in.readVarInt(true));
        assertEquals("premise: animation name", "wave", in.readStringRef());
        for (int section = 0; section < 5; ++section) assertEquals("premise: timelines of the section " + section + " (slot, bone, IK, transform, path)", 0, in.readVarInt(true));
        assertEquals("premise: skins with deform timelines", 1, in.readVarInt(true));
        int number = in.readVarInt(true);
        assertEquals("premise: slots with deform timelines", 1, in.readVarInt(true));
        in.readVarInt(true); // slot number
        assertEquals("premise: deform timelines of the slot", 1, in.readVarInt(true));
        assertEquals("premise: the attachment of the deform timeline", "m", in.readStringRef());
        return number;
    }

    @Test(timeout = 120000)
    public void rfbListsTheSkinsOfTheJsonExportAndNumbersTheDeformSkin() throws Exception {
        inHeadlessEditor((dir, json) -> {
            List<String> jsonSkins = jsonExportSkins(json);
            byte[] rfb = exportRfb(json);
            Map<Integer, byte[]> chunks = chunks(rfb);
            RfbStringPool pool = RfbStringPool.readFrom(new RfbBuffer.Reader(chunks.get(RfbFormat.TAG_STRS), null));

            List<String> rfbSkins = namedSkinsOfTheChunk(chunks, pool);
            assertEquals("skins in the skin chunk of the .rfb vs the skins of the JSON export", jsonSkins, rfbSkins);

            int number = deformSkinNumber(chunks, pool); // 0 is the default skin, then the named skins in the order of the skin chunk
            assertTrue("the skin number of the deform timeline (" + number + ") is one of the skins " + rfbSkins + " (number 0 is the default skin)",
                    number >= 1 && number <= rfbSkins.size());
            assertEquals("the skin the deform timeline's skin number " + number + " points at", "b-alt", rfbSkins.get(number - 1));
        });
    }

    /**
     * The golden full-skeleton.rfb (it has the skin "alt") read through the importer, the way Import Data reads an .rfb: no exception, and the skin "alt"
     * has as many bones as the "bones" of that skin in full-skeleton.json. Guards the loop over a skin's bones in RfbReader.readSkin.
     */
    @Test(timeout = 120000)
    public void goldenRfbWithANamedSkinReadsWithItsBones() throws Exception {
        inHeadlessEditor((dir, json) -> {
            JsonValue root = new JsonReader().parse(new String(TestFixtures.resourceBytes(TestFixtures.FIXTURE), StandardCharsets.UTF_8));
            int expectedBones = -1;
            for (JsonValue skin = root.get("skins").child; skin != null; skin = skin.next) {
                if (skin.getString("name").equals("alt")) expectedBones = skin.get("bones").size;
            }
            assertTrue("premise: full-skeleton.json has the skin alt with bones", expectedBones > 0);
            File rfb = new File(dir, "golden.rfb");
            Files.write(rfb.toPath(), TestFixtures.golden("full-skeleton.rfb"));
            SkeletonModel read = importFile(rfb, "golden");
            SkinModel alt = null;
            for (SkinModel skin : read.skins) if (skin.name.equals("alt")) alt = skin;
            assertNotNull("the skin alt read from the golden .rfb (skins " + skinNames(read) + ")", alt);
            assertEquals("bones of the skin alt read from the golden .rfb", expectedBones, alt.bones.size);
        });
    }

    @Test(timeout = 120000)
    public void rfbReadBackKeepsTheSkinsAndTheDeformSkin() throws Exception {
        inHeadlessEditor((dir, json) -> {
            List<String> jsonSkins = jsonExportSkins(json);
            File rfb = new File(dir, "skins.rfb");
            Files.write(rfb.toPath(), exportRfb(json));
            SkeletonModel read = importFile(rfb, "skins-rfb");

            assertEquals("skins read from the .rfb vs the skins of the JSON export", jsonSkins, skinNames(read));

            AnimationModel wave = null;
            for (AnimationModel animation : read.animations) if (animation.name.equals("wave")) wave = animation;
            assertNotNull("the animation wave read from the .rfb", wave);
            int deformTimelines = 0;
            for (TimelineGroupModel group : wave.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    if (!timeline.timelineClass.getSimpleName().equals("DeformTimeline")) continue;
                    deformTimelines++;
                    assertTrue("the deform timeline targets a mesh: " + timeline.targetAttachment, timeline.targetAttachment instanceof MeshAttachmentModel);
                    MeshAttachmentModel mesh = (MeshAttachmentModel)timeline.targetAttachment;
                    assertEquals("name of the mesh the deform timeline belongs to", "m", mesh.name);
                    assertNotNull("the mesh of the deform timeline is in a skin", mesh.skin);
                    assertEquals("skin of the mesh the deform timeline belongs to", "b-alt", mesh.skin.name);
                    assertEquals("keys of the deform timeline", 2, timeline.keys.size);
                }
            }
            assertEquals("deform timelines of the animation read from the .rfb", 1, deformTimelines);
        });
    }
}
