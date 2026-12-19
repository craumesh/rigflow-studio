package com.ownProject.rigflow.editor.format;

import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.ExportScenes.Format;
import com.ownProject.rigflow.test.ExportScenes.Output;
import com.ownProject.rigflow.test.ExportScenes.Scene;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.GoldenCompare;
import com.ownProject.rigflow.test.TestFixtures;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * What the JSON and binary (.rfb) exporters give for each scene of ExportScenes, with nonessential data on and off and with
 * key clean-up on and off, against goldens recorded from the exporters as they were before they shared one export plan:
 * <ul>
 * <li>{@code export-<scene>-ne<0|1>-cu<0|1>.json}: the compact JSON, byte for byte (key order included: a tree comparison
 * would not see a change of order).</li>
 * <li>{@code export-<scene>-ne<0|1>-cu<0|1>.rfb}: the binary file, compared by header and inflated chunks
 * (GoldenCompare.diffRfb).</li>
 * <li>{@code export-<scene>-ne<0|1>-cu<0|1>.txt}: for each format the error (and whether a file at the target path was
 * kept), the warnings, and the model state after the export (ExportScenes.modelState).</li>
 * </ul>
 * A format whose export fails has no .json or .rfb golden; its .txt has the error. For the scene disabledSkinDeform, which both
 * exports fail on, the .txt has only the error and whether the target file was kept.
 * To record the goldens: RIGFLOW_CAPTURE_GOLDENS=&lt;folder&gt; with this test, then copy the files to
 * src/app/src/test/resources/fixtures/golden/. A recording run compares nothing and counts as SKIP.
 */
public class ExportGoldenTest {
    private static void check(String sceneName, Scene scene) throws Exception {
        check(sceneName, scene, false);
    }

    /**
     * With errorOnly the .txt has only the error and whether the target file was kept (Output.errorText), and a format that
     * does not fail is a failure: for a scene whose export stops half way, what the warnings and the model hold at that point is
     * not something to keep.
     */
    private static void check(String sceneName, Scene scene, boolean errorOnly) throws Exception {
        TestFixtures.headless(() -> {
            List<String> captured = new ArrayList<>();
            List<String> failures = new ArrayList<>();
            for (boolean nonessential : new boolean[] {false, true}) {
                for (boolean cleanUp : new boolean[] {false, true}) {
                    String base = "export-" + sceneName + "-ne" + (nonessential ? 1 : 0) + "-cu" + (cleanUp ? 1 : 0);
                    Output json = ExportScenes.export(scene, Format.json, nonessential, cleanUp);
                    Output rfb = ExportScenes.export(scene, Format.rfb, nonessential, cleanUp);
                    byte[] text = (errorOnly ? json.errorText(Format.json) + rfb.errorText(Format.rfb) : json.text(Format.json) + rfb.text(Format.rfb)).getBytes(StandardCharsets.UTF_8);
                    if (TestFixtures.captureDir() != null) {
                        if (json.bytes != null) TestFixtures.captureGolden(base + ".json", json.bytes);
                        if (rfb.bytes != null) TestFixtures.captureGolden(base + ".rfb", rfb.bytes);
                        TestFixtures.captureGolden(base + ".txt", text);
                        captured.add(base);
                        continue;
                    }
                    if (errorOnly && (json.error == null || rfb.error == null)) failures.add(base + ": both exports must fail (json: " + json.error + ", rfb: " + rfb.error + ")");
                    String expectedText = new String(TestFixtures.golden(base + ".txt"), StandardCharsets.UTF_8);
                    if (!expectedText.equals(new String(text, StandardCharsets.UTF_8))) {
                        failures.add(base + ".txt differs:\n--- expected ---\n" + expectedText + "--- actual ---\n" + new String(text, StandardCharsets.UTF_8));
                    }
                    if (json.bytes != null) {
                        byte[] expected = TestFixtures.golden(base + ".json");
                        if (!Arrays.equals(expected, json.bytes)) {
                            String tree = GoldenCompare.diffJson(expected, json.bytes);
                            failures.add(base + ".json differs byte for byte" + (tree == null ? " (same tree: only the order or the number text differs)" : ": " + tree));
                        }
                    }
                    if (rfb.bytes != null) {
                        String diff = GoldenCompare.diffRfb(TestFixtures.golden(base + ".rfb"), rfb.bytes);
                        if (diff != null) failures.add(base + ".rfb: " + diff);
                    }
                }
            }
            if (!captured.isEmpty()) throw new TestRunner.SkipException("captured " + captured + ", not compared");
            assertTrue(sceneName + ":\n" + String.join("\n", failures), failures.isEmpty());
            return null;
        });
    }

    @Test(timeout = 300000)
    public void fixture() throws Exception {
        check("fixture", ExportScenes::fixture);
    }

    @Test(timeout = 300000)
    public void wide() throws Exception {
        check("wide", ExportScenes::wide);
    }

    @Test(timeout = 300000)
    public void spacedNames() throws Exception {
        check("spacedNames", ExportScenes::spacedNames);
    }

    /** Both exports fail on a deform key of a skin whose "export" is unchecked: only the error and "target kept" are kept. */
    @Test(timeout = 300000)
    public void disabledSkinDeform() throws Exception {
        check("disabledSkinDeform", ExportScenes::disabledSkinDeform, true);
    }
}
