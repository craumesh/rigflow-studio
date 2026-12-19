package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;
import com.ownProject.rigflow.test.Test;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Older external JSON stores "skins" as an object; the importer converts it to the array form. libGDX 1.14's
 * JsonValue.addChild clears the child's next link, so the converted list kept only the first skin.
 */
public class ImportSkeletonJsonReaderTest {
    private static JsonValue parse(String json) throws Exception {
        File f = File.createTempFile("rigflow-test", ".json");
        // Deleted here: deleteOnExit does not run, the test runner ends the JVM with Runtime.halt.
        try {
            Files.write(f.toPath(), json.getBytes(StandardCharsets.UTF_8));
            AttachmentLoader loader = (AttachmentLoader)Proxy.newProxyInstance(AttachmentLoader.class.getClassLoader(),
                    new Class<?>[]{AttachmentLoader.class}, (p, m, a) -> null);
            return new ImportSkeletonJsonReader(loader).parseJson(new FileHandle(f));
        } finally {
            Files.deleteIfExists(f.toPath());
        }
    }

    @Test
    public void skinsObjectFormKeepsEverySkin() throws Exception {
        JsonValue root = parse("{\"skeleton\":{},\"bones\":[{\"name\":\"root\"}],"
                + "\"slots\":[{\"name\":\"head\",\"bone\":\"root\",\"attachment\":\"head\"}],"
                + "\"skins\":{\"default\":{\"head\":{\"head\":{\"width\":120,\"height\":120}}},"
                + "\"alt\":{\"head\":{\"body\":{\"width\":80,\"height\":200}}},"
                + "\"third\":{\"head\":{\"head\":{\"x\":10,\"width\":120,\"height\":120}}}}}");
        JsonValue skins = root.get("skins");
        assertTrue("converted to an array", skins.isArray());
        assertEquals("skin count", 3, skins.size);
        String[] names = {"default", "alt", "third"};
        int i = 0;
        for (JsonValue skin = skins.child; skin != null; skin = skin.next, i++) {
            assertEquals("skin " + i + " name", names[i], skin.getString("name"));
            assertNotNull("skin " + i + " attachments", skin.get("attachments"));
            assertEquals("skin " + i + " slot", "head", skin.get("attachments").child.name);
        }
        assertEquals("iterated skins", 3, i);
        assertSame("last link", skins.child.next.next, skins.last);
        assertEquals("skins stays one entry of the root", 1, countNamed(root, "skins"));
    }

    @Test
    public void arraySkinsAreLeftAlone() throws Exception {
        JsonValue root = parse("{\"skeleton\":{},\"skins\":[{\"name\":\"default\",\"attachments\":{}},{\"name\":\"b\",\"attachments\":{}}]}");
        assertEquals("skin count", 2, root.get("skins").size);
    }

    private static int countNamed(JsonValue parent, String name) {
        int n = 0;
        for (JsonValue c = parent.child; c != null; c = c.next) if (name.equals(c.name)) n++;
        return n;
    }
}
