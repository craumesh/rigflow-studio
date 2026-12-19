package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Import Data into an existing skeleton throws when the source has an attachment in its default skin and an attachment of the same name in
 * another skin: "Attachment found where skin placeholder was expected: [bounding box: box, skeleton: imported, slot: arm]". The slot then has a
 * plain attachment "box" and a skin placeholder "box" under the same name. The second loop of ImportDataDialog.mergeIntoSkeleton copies the skin
 * attachments with AttachmentModel.copyAttachment, whose copy constructor looks the placeholder up by slot and name only
 * (SkeletonModel.findAttachmentModel(slot, name)) and gets the plain attachment instead of the placeholder.
 * <p>
 * Every test builds the skeleton "imported" from a JSON file (Import Data into a new project) and then imports the same file into it through the
 * dialog (Import into an existing skeleton, "New project" off). The file has the slot "arm" with the bounding box "box" in the default skin and
 * a bounding box of the same name in the skin "alt". After the first import the slot "arm" is listed on the standard output: class, name,
 * skin placeholder, skin of every attachment in it.
 * <ul>
 * <li>(a) Replace: no error window; in the slot "arm" there is one plain "box" (no skin placeholder), one skin placeholder "box" and one "box" in the
 * skin "alt", whose skin placeholder is the placeholder of the target;</li>
 * <li>(b) Ignore: no error window; the same counts, and the attachments that were there are still the ones in the slot.</li>
 * </ul>
 * The existing attachment of a source attachment is looked up among the attachments of the same kind only (ImportDataDialog.mergeIntoSkeleton,
 * SkeletonModel.findPlainAttachment and findSkinPlaceholder). The tests with a different target and source:
 * <ul>
 * <li>(c, d) the target has only the skin placeholder "box" (and the "box" of the skin "alt"), the source only a plain "box" in the default skin: the
 * plain "box" is added, Replace and Ignore, and the placeholder and the box of the skin "alt" stay the objects they were;</li>
 * <li>(e, f) the target has only a plain "box", the source only a "box" in the skin "alt": the skin placeholder "box" and the box of the skin "alt"
 * are added, Replace and Ignore, and the plain "box" stays the object it was;</li>
 * <li>(a) also reads the vertices of the box in the skin "alt": Replace takes the vertices of the source.</li>
 * </ul>
 */
public class MergeSameNamePlaceholderGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"test\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"arm\", \"parent\": \"root\", \"length\": 50, \"rotation\": 30, \"x\": 10 },\n"
            + "  { \"name\": \"hand\", \"parent\": \"arm\", \"length\": 20, \"x\": 50 } ],\n"
            + "\"slots\": [ { \"name\": \"arm\", \"bone\": \"arm\", \"attachment\": \"box\" } ],\n"
            + "\"skins\": {\n"
            + "  \"default\": { \"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ 0, 0, 10, 0, 0, 10 ] } } },\n"
            + "  \"alt\": { \"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ 0, 0, 20, 0, 0, 20 ] } } }\n"
            + "}\n"
            + "}\n";

    private static final String DEFAULT_VERTICES = "0, 0, 10, 0, 0, 10";
    private static final String ALT_VERTICES = "0, 0, 20, 0, 0, 20";
    /** The vertices of the box in the skin "alt" of a target that differs from the source in this value only. */
    private static final String OTHER_ALT_VERTICES = "0, 0, 30, 0, 0, 30";

    /** The same file as JSON with other contents: the box in the default skin and the box in the skin "alt" (null leaves it out, and the skin "alt" with it). */
    private static String jsonWith(String defaultVertices, String altVertices) {
        return "{\n"
                + "\"skeleton\": { \"hash\": \"test\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
                + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"arm\", \"parent\": \"root\", \"length\": 50, \"rotation\": 30, \"x\": 10 },\n"
                + "  { \"name\": \"hand\", \"parent\": \"arm\", \"length\": 20, \"x\": 50 } ],\n"
                + "\"slots\": [ { \"name\": \"arm\", \"bone\": \"arm\"" + (defaultVertices == null ? "" : ", \"attachment\": \"box\"") + " } ],\n"
                + "\"skins\": {\n"
                + "  \"default\": { " + (defaultVertices == null ? "" : "\"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ " + defaultVertices + " ] } }") + " }"
                + (altVertices == null ? "" : ",\n  \"alt\": { \"arm\": { \"box\": { \"type\": \"boundingbox\", \"vertexCount\": 3, \"vertices\": [ " + altVertices + " ] } } }") + "\n"
                + "}\n"
                + "}\n";
    }

    private static SkeletonModel buildImported(File dir) throws Exception {
        return buildImported(dir, JSON);
    }

    /** A project with the skeleton "imported" built from the JSON text (Import Data, new project). Returns the skeleton. */
    private static SkeletonModel buildImported(File dir, String json) throws Exception {
        GuiApp.startEditing();
        ImportDialogDriver.closeDialogs();
        ImportDialogDriver.resetUndoState();
        GuiApp.newProject();
        File file = new File(dir, "imported.json");
        ImportDialogDriver.write(file, json);
        ImportDataDialog dialog = ImportDialogDriver.open();
        ImportDialogDriver.chooseFileIntoNewProject(dialog, file, "imported");
        ImportDialogDriver.pressImport(dialog);
        List<String> titles = ImportDialogDriver.openDialogTitles();
        assertFalse("building the skeleton: an error window is open, dialogs " + titles + ", skeletons " + ImportDialogDriver.skeletonNames(), titles.contains(ImportDialogDriver.ERROR_TITLE));
        ImportDialogDriver.closeDialogs();
        SkeletonModel skeleton = GuiApp.ui(() -> {
            for (SkeletonModel candidate : EditorGlobals.editor.project.skeletons) if (candidate.name.equals("imported")) return candidate;
            return null;
        });
        assertNotNull("the skeleton imported after Import Data (skeletons " + ImportDialogDriver.skeletonNames() + ", dialogs right after the import " + titles + ")", skeleton);
        return skeleton;
    }

    /** Imports the same JSON into the skeleton through the dialog (Ignore or Replace). */
    private static void importInto(File dir, SkeletonModel target, boolean replace) throws Exception {
        importInto(dir, target, replace, JSON);
    }

    /** Imports this JSON into the skeleton through the dialog (Ignore or Replace). */
    private static void importInto(File dir, SkeletonModel target, boolean replace, String json) throws Exception {
        File file = new File(dir, "second.json");
        ImportDialogDriver.write(file, json);
        ImportDataDialog dialog = ImportDialogDriver.open();
        ImportDialogDriver.chooseFileIntoExistingSkeleton(dialog, file, target, replace);
        ImportDialogDriver.pressImport(dialog);
    }

    private static SlotModel armSlot(SkeletonModel skeleton) {
        SlotModel slot = GuiApp.ui(() -> skeleton.findSlot("arm"));
        assertNotNull("the slot arm in the skeleton", slot);
        return slot;
    }

    /** Every attachment in the slot, each once: the skeleton's list first, then the skins' lists. */
    private static List<AttachmentModel> attachmentsInSlot(SkeletonModel skeleton, SlotModel slot) {
        return GuiApp.ui(() -> {
            Set<AttachmentModel> found = Collections.newSetFromMap(new IdentityHashMap<>());
            List<AttachmentModel> list = new ArrayList<>();
            for (AttachmentModel attachment : skeleton.attachments) if (attachment.slot == slot && found.add(attachment)) list.add(attachment);
            for (SkinModel skin : skeleton.skins) for (AttachmentModel attachment : skin.attachments) if (attachment.slot == slot && found.add(attachment)) list.add(attachment);
            return list;
        });
    }

    /** One line per attachment: class, name, skin placeholder name, skin name. */
    private static String describe(List<AttachmentModel> attachments) {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            for (AttachmentModel attachment : attachments) {
                text.append("  ").append(attachment.getClass().getSimpleName()).append(", name ").append(attachment.name)
                        .append(", skinPlaceholder ").append(attachment.skinPlaceholder == null ? "null" : attachment.skinPlaceholder.name)
                        .append(", skin ").append(attachment.skin == null ? "null" : attachment.skin.name).append('\n');
            }
            return text.toString();
        });
    }

    private static List<AttachmentModel> plainBoxes(List<AttachmentModel> attachments) {
        return GuiApp.ui(() -> {
            List<AttachmentModel> list = new ArrayList<>();
            for (AttachmentModel attachment : attachments) {
                if (attachment.name.equals("box") && attachment.skinPlaceholder == null && !(attachment instanceof SkinPlaceholderModel)) list.add(attachment);
            }
            return list;
        });
    }

    private static List<AttachmentModel> placeholderBoxes(List<AttachmentModel> attachments) {
        return GuiApp.ui(() -> {
            List<AttachmentModel> list = new ArrayList<>();
            for (AttachmentModel attachment : attachments) if (attachment.name.equals("box") && attachment instanceof SkinPlaceholderModel) list.add(attachment);
            return list;
        });
    }

    private static List<AttachmentModel> altBoxes(List<AttachmentModel> attachments) {
        return GuiApp.ui(() -> {
            List<AttachmentModel> list = new ArrayList<>();
            for (AttachmentModel attachment : attachments) {
                if (attachment.name.equals("box") && attachment.skin != null && attachment.skin.name.equals("alt")) list.add(attachment);
            }
            return list;
        });
    }

    /** The vertices of a bounding box, as the model holds them. */
    private static float[] verticesOf(AttachmentModel attachment) {
        return GuiApp.ui(() -> {
            FloatArray vertices = ((VertexAttachmentModel)attachment).vertices;
            return Arrays.copyOf(vertices.items, vertices.size);
        });
    }

    private static void assertVertices(String what, float[] expected, float[] actual) {
        boolean same = expected.length == actual.length;
        for (int i = 0; same && i < expected.length; ++i) same = Math.abs(expected[i] - actual[i]) < 0.001f;
        assertTrue(what + ": expected " + Arrays.toString(expected) + ", found " + Arrays.toString(actual), same);
    }

    /** The one attachment of the list, or a failure that lists all of them. */
    private static AttachmentModel only(String what, List<AttachmentModel> found, List<AttachmentModel> all) {
        assertEquals("count of " + what + " in the slot arm; the slot holds:\n" + describe(all), 1, found.size());
        return found.get(0);
    }

    private interface DirAction {
        void run(File dir) throws Exception;
    }

    private static void runWithCleanup(String prefix, DirAction body) throws Exception {
        File dir = TestFixtures.tempDir(prefix);
        Cleanup.run(
                () -> body.run(dir),
                ImportDialogDriver::resetUndoState,
                ImportDialogDriver::restoreDefaults,
                GuiApp::newProject,
                () -> TestFixtures.deleteRecursively(dir));
    }

    @Test(timeout = 300000)
    public void replaceKeepsOnePlainBoxOnePlaceholderAndTheAltBox() throws Exception {
        runWithCleanup("rigflow-sameplaceholder-a", dir -> {
            SkeletonModel target = buildImported(dir, jsonWith(DEFAULT_VERTICES, OTHER_ALT_VERTICES));
            SlotModel slot = armSlot(target);
            List<AttachmentModel> before = attachmentsInSlot(target, slot);
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm after the first import:\n" + describe(before));
            GuiApp.checkErrors();
            AttachmentModel altBefore = only("box in the skin alt before the merge", altBoxes(before), before);
            assertVertices("vertices of the box in the skin alt before the merge (they differ from the source)", new float[] { 0, 0, 30, 0, 0, 30 }, verticesOf(altBefore));

            importInto(dir, target, true);

            ImportDialogDriver.assertNoErrorWindow("Replace, the skeleton has the same file");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            List<AttachmentModel> after = attachmentsInSlot(target, armSlot(target));
            only("plain box (no skin placeholder, not a placeholder)", plainBoxes(after), after);
            AttachmentModel placeholder = only("skin placeholder box", placeholderBoxes(after), after);
            AttachmentModel alt = only("box in the skin alt", altBoxes(after), after);
            assertSame("skin placeholder of the box in the skin alt", placeholder, GuiApp.ui(() -> alt.skinPlaceholder));
            assertVertices("vertices of the box in the skin alt after Replace (those of the source)", new float[] { 0, 0, 20, 0, 0, 20 }, verticesOf(alt));
        });
    }

    @Test(timeout = 300000)
    public void ignoreKeepsTheBoxesThatWereThere() throws Exception {
        runWithCleanup("rigflow-sameplaceholder-b", dir -> {
            SkeletonModel target = buildImported(dir);
            SlotModel slot = armSlot(target);
            List<AttachmentModel> before = attachmentsInSlot(target, slot);
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm after the first import:\n" + describe(before));
            GuiApp.checkErrors();
            AttachmentModel plainBefore = only("plain box (no skin placeholder, not a placeholder) before the merge", plainBoxes(before), before);
            AttachmentModel placeholderBefore = only("skin placeholder box before the merge", placeholderBoxes(before), before);
            AttachmentModel altBefore = only("box in the skin alt before the merge", altBoxes(before), before);

            importInto(dir, target, false);

            ImportDialogDriver.assertNoErrorWindow("Ignore, the skeleton has the same file");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            List<AttachmentModel> after = attachmentsInSlot(target, armSlot(target));
            assertSame("the plain box is the one that was there", plainBefore, only("plain box (no skin placeholder, not a placeholder)", plainBoxes(after), after));
            assertSame("the skin placeholder box is the one that was there", placeholderBefore, only("skin placeholder box", placeholderBoxes(after), after));
            assertSame("the box in the skin alt is the one that was there", altBefore, only("box in the skin alt", altBoxes(after), after));
        });
    }

    /** Builds the source file alone as a skeleton and lists the slot arm: the shape the merge starts from (the project is replaced afterwards). */
    private static List<AttachmentModel> sourceShape(File dir, String what, String json) throws Exception {
        SkeletonModel skeleton = buildImported(dir, json);
        List<AttachmentModel> attachments = attachmentsInSlot(skeleton, armSlot(skeleton));
        System.out.println("MergeSameNamePlaceholderGuiTest: slot arm of the source (" + what + ") after importing it alone:\n" + describe(attachments));
        GuiApp.checkErrors();
        return attachments;
    }

    /** The target has the skin placeholder "box" and the box of the skin "alt" only; the source has a plain "box" in the default skin only. */
    private static void plainBoxIntoPlaceholderOnly(String name, boolean replace) throws Exception {
        runWithCleanup("rigflow-sameplaceholder-" + name, dir -> {
            String sourceJson = jsonWith(DEFAULT_VERTICES, null);
            List<AttachmentModel> source = sourceShape(dir, "plain box only", sourceJson);
            only("plain box of the source", plainBoxes(source), source);
            assertEquals("skin placeholder boxes of the source; the slot holds:\n" + describe(source), 0, placeholderBoxes(source).size());
            assertEquals("boxes in the skin alt of the source; the slot holds:\n" + describe(source), 0, altBoxes(source).size());

            SkeletonModel target = buildImported(dir, jsonWith(null, ALT_VERTICES));
            List<AttachmentModel> before = attachmentsInSlot(target, armSlot(target));
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm of the target after the first import:\n" + describe(before));
            GuiApp.checkErrors();
            assertEquals("plain boxes of the target before the merge; the slot holds:\n" + describe(before), 0, plainBoxes(before).size());
            AttachmentModel placeholderBefore = only("skin placeholder box before the merge", placeholderBoxes(before), before);
            AttachmentModel altBefore = only("box in the skin alt before the merge", altBoxes(before), before);
            assertSame("skin placeholder of the box in the skin alt before the merge", placeholderBefore, GuiApp.ui(() -> altBefore.skinPlaceholder));

            importInto(dir, target, replace, sourceJson);

            ImportDialogDriver.assertNoErrorWindow((replace ? "Replace" : "Ignore") + ", a plain box into a skeleton with the skin placeholder box only");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            List<AttachmentModel> after = attachmentsInSlot(target, armSlot(target));
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm of the target after the merge:\n" + describe(after));
            AttachmentModel plain = only("plain box (no skin placeholder, not a placeholder) after the merge", plainBoxes(after), after);
            assertFalse("the plain box is a new attachment", before.contains(plain));
            assertVertices("vertices of the plain box added", new float[] { 0, 0, 10, 0, 0, 10 }, verticesOf(plain));
            assertSame("the skin placeholder box is the one that was there", placeholderBefore, only("skin placeholder box", placeholderBoxes(after), after));
            AttachmentModel alt = only("box in the skin alt", altBoxes(after), after);
            assertSame("the box in the skin alt is the one that was there", altBefore, alt);
            assertSame("skin placeholder of the box in the skin alt", placeholderBefore, GuiApp.ui(() -> alt.skinPlaceholder));
            assertEquals("attachments in the slot arm after the merge; the slot holds:\n" + describe(after), 3, after.size());
        });
    }

    /** The target has a plain "box" only; the source has a "box" in the skin "alt" only (so a skin placeholder "box" and that box). */
    private static void altBoxIntoPlainOnly(String name, boolean replace) throws Exception {
        runWithCleanup("rigflow-sameplaceholder-" + name, dir -> {
            String sourceJson = jsonWith(null, ALT_VERTICES);
            List<AttachmentModel> source = sourceShape(dir, "box in the skin alt only", sourceJson);
            assertEquals("plain boxes of the source; the slot holds:\n" + describe(source), 0, plainBoxes(source).size());
            only("skin placeholder box of the source", placeholderBoxes(source), source);
            only("box in the skin alt of the source", altBoxes(source), source);

            SkeletonModel target = buildImported(dir, jsonWith(DEFAULT_VERTICES, null));
            List<AttachmentModel> before = attachmentsInSlot(target, armSlot(target));
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm of the target after the first import:\n" + describe(before));
            GuiApp.checkErrors();
            AttachmentModel plainBefore = only("plain box (no skin placeholder, not a placeholder) before the merge", plainBoxes(before), before);
            assertEquals("skin placeholder boxes of the target before the merge; the slot holds:\n" + describe(before), 0, placeholderBoxes(before).size());
            assertEquals("boxes in the skin alt of the target before the merge; the slot holds:\n" + describe(before), 0, altBoxes(before).size());

            importInto(dir, target, replace, sourceJson);

            ImportDialogDriver.assertNoErrorWindow((replace ? "Replace" : "Ignore") + ", a box of the skin alt into a skeleton with a plain box only");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            List<AttachmentModel> after = attachmentsInSlot(target, armSlot(target));
            System.out.println("MergeSameNamePlaceholderGuiTest: slot arm of the target after the merge:\n" + describe(after));
            assertSame("the plain box is the one that was there", plainBefore, only("plain box (no skin placeholder, not a placeholder)", plainBoxes(after), after));
            AttachmentModel placeholder = only("skin placeholder box", placeholderBoxes(after), after);
            AttachmentModel alt = only("box in the skin alt", altBoxes(after), after);
            assertSame("skin placeholder of the box in the skin alt", placeholder, GuiApp.ui(() -> alt.skinPlaceholder));
            assertVertices("vertices of the box in the skin alt added", new float[] { 0, 0, 20, 0, 0, 20 }, verticesOf(alt));
            assertEquals("attachments in the slot arm after the merge; the slot holds:\n" + describe(after), 3, after.size());
        });
    }

    @Test(timeout = 300000)
    public void replaceAddsAPlainBoxNextToTheSkinPlaceholderOfTheSameName() throws Exception {
        plainBoxIntoPlaceholderOnly("c", true);
    }

    @Test(timeout = 300000)
    public void ignoreAddsAPlainBoxNextToTheSkinPlaceholderOfTheSameName() throws Exception {
        plainBoxIntoPlaceholderOnly("d", false);
    }

    @Test(timeout = 300000)
    public void replaceAddsTheSkinPlaceholderAndTheAltBoxNextToAPlainBoxOfTheSameName() throws Exception {
        altBoxIntoPlainOnly("e", true);
    }

    @Test(timeout = 300000)
    public void ignoreAddsTheSkinPlaceholderAndTheAltBoxNextToAPlainBoxOfTheSameName() throws Exception {
        altBoxIntoPlainOnly("f", false);
    }
}
