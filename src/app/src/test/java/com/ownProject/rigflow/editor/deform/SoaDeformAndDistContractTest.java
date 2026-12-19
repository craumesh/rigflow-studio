package com.ownProject.rigflow.editor.deform;

import com.ownProject.rigflow.editor.agent.AgentTool;
import com.ownProject.rigflow.editor.agent.AgentToolRegistry;
import com.ownProject.rigflow.test.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static com.ownProject.rigflow.test.Assert.*;

public class SoaDeformAndDistContractTest {

    @Test
    public void soaLbs4MatchesScalarReferenceWithinTolerance() {
        int n = 512;
        int boneCount = 6;
        Random rng = new Random(42L);

        float[] restX = new float[n];
        float[] restY = new float[n];
        int[] b0 = new int[n]; int[] b1 = new int[n]; int[] b2 = new int[n]; int[] b3 = new int[n];
        float[] w0 = new float[n]; float[] w1 = new float[n]; float[] w2 = new float[n]; float[] w3 = new float[n];

        float[] boneA = new float[boneCount];
        float[] boneB = new float[boneCount];
        float[] boneC = new float[boneCount];
        float[] boneD = new float[boneCount];
        float[] boneWX = new float[boneCount];
        float[] boneWY = new float[boneCount];

        for (int b = 0; b < boneCount; b++) {
            float angle = (b - 2) * 0.35f;
            float sx = 0.8f + b * 0.1f;
            float sy = 1.2f - b * 0.05f;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            boneA[b] = cos * sx;
            boneB[b] = -sin * sy;
            boneC[b] = sin * sx;
            boneD[b] = cos * sy;
            boneWX[b] = (b - 2.5f) * 20.0f;
            boneWY[b] = b * 7.5f - 15.0f;
        }

        for (int i = 0; i < n; i++) {
            restX[i] = (rng.nextFloat() - 0.5f) * 200.0f;
            restY[i] = (rng.nextFloat() - 0.5f) * 200.0f;
            int influences = 1 + (i % 4);
            int[] idx = { -1, -1, -1, -1 };
            float[] wt = { 0f, 0f, 0f, 0f };
            float sum = 0f;
            for (int k = 0; k < influences; k++) {
                idx[k] = rng.nextInt(boneCount);
                wt[k] = 0.2f + rng.nextFloat();
                sum += wt[k];
            }
            for (int k = 0; k < influences; k++) wt[k] /= sum;
            b0[i] = idx[0]; b1[i] = idx[1]; b2[i] = idx[2]; b3[i] = idx[3];
            w0[i] = wt[0]; w1[i] = wt[1]; w2[i] = wt[2]; w3[i] = wt[3];
        }

        float[] outX = new float[n];
        float[] outY = new float[n];
        SoaDeformBatch.evaluateLbs4(n, restX, restY, b0, b1, b2, b3, w0, w1, w2, w3,
                boneA, boneB, boneC, boneD, boneWX, boneWY, outX, outY);

        float maxErr = 0.0f;
        for (int i = 0; i < n; i++) {
            float refX = 0f, refY = 0f;
            int[] idxs = { b0[i], b1[i], b2[i], b3[i] };
            float[] wts = { w0[i], w1[i], w2[i], w3[i] };
            for (int k = 0; k < 4; k++) {
                int bi = idxs[k];
                float wt = wts[k];
                if (bi >= 0 && wt != 0f) {
                    refX += (boneA[bi] * restX[i] + boneB[bi] * restY[i] + boneWX[bi]) * wt;
                    refY += (boneC[bi] * restX[i] + boneD[bi] * restY[i] + boneWY[bi]) * wt;
                }
            }
            maxErr = Math.max(maxErr, Math.abs(outX[i] - refX));
            maxErr = Math.max(maxErr, Math.abs(outY[i] - refY));
        }
        assertTrue("SoA LBS4 max error < 1e-4f (got " + maxErr + ")", maxErr < 1.0E-4f);
    }

    @Test
    public void soaWarpBatchMatchesScalarDeformVerticesForBicubicAndBilinear() {
        for (WarpDeformer.InterpolationMode mode : WarpDeformer.InterpolationMode.values()) {
            WarpDeformer warp = WarpDeformer.createUniform("w_" + mode.name(), "W", "S", 4, 4, -50f, -50f, 100f, 100f, List.of());
            warp.mode = mode;

            int count = 25;
            float[] interleaved = new float[count * 2];
            int p = 0;
            for (int y = -1; y <= 3; y++) {
                for (int x = -1; x <= 3; x++) {
                    interleaved[p++] = -60f + x * 45f;
                    interleaved[p++] = -60f + y * 45f;
                }
            }

            // Identity check before deforming control points
            float[] inX = new float[count];
            float[] inY = new float[count];
            float[] outX = new float[count];
            float[] outY = new float[count];
            SoaDeformBatch.packInterleavedToSoa(interleaved, 0, 2, count, inX, inY);
            SoaDeformBatch.evaluateWarpBatch(warp, inX, inY, outX, outY, count);
            float[] identityScalar = interleaved.clone();
            warp.deformVertices(identityScalar, 0, count, 2);
            for (int i = 0; i < count; i++) {
                boolean inside = inX[i] >= -50f && inX[i] <= 50f && inY[i] >= -50f && inY[i] <= 50f;
                float tol = inside ? 1.0E-4f : 1.0E-2f;
                assertTrue(mode + " identity X[" + i + "]", Math.abs(outX[i] - inX[i]) < tol);
                assertTrue(mode + " identity Y[" + i + "]", Math.abs(outY[i] - inY[i]) < tol);
                assertTrue(mode + " identity vs scalar X[" + i + "]", Math.abs(outX[i] - identityScalar[i * 2]) < 1.0E-4f);
                assertTrue(mode + " identity vs scalar Y[" + i + "]", Math.abs(outY[i] - identityScalar[i * 2 + 1]) < 1.0E-4f);
            }

            // Deformed control points vs WarpDeformer.deformVertices
            warp.setControlPoint(1, 1, warp.getControlPointX(1, 1) + 12.5f, warp.getControlPointY(1, 1) - 8.25f);
            warp.setControlPoint(2, 2, warp.getControlPointX(2, 2) - 9.0f, warp.getControlPointY(2, 2) + 15.0f);
            warp.mix = 0.75f;

            float[] scalar = interleaved.clone();
            warp.deformVertices(scalar, 0, count, 2);
            SoaDeformBatch.evaluateWarpBatch(warp, inX, inY, outX, outY, count);
            float[] unpacked = new float[count * 2];
            SoaDeformBatch.unpackSoaToInterleaved(outX, outY, count, unpacked, 0, 2);

            float maxErr = 0.0f;
            for (int i = 0; i < unpacked.length; i++) {
                maxErr = Math.max(maxErr, Math.abs(unpacked[i] - scalar[i]));
            }
            assertTrue(mode + " SoA warp max error < 1e-4f (got " + maxErr + ")", maxErr < 1.0E-4f);
        }
    }

    @Test
    public void buildScriptSupportsDistUnixOptionalAotAndRuntimeSdk() throws Exception {
        String text = Files.readString(Path.of("build.sh"), StandardCharsets.UTF_8);
        assertTrue("dist_unix defined", text.contains("dist_unix()"));
        assertTrue("dist-unix target wired", text.contains("dist-unix)"));
        assertTrue("RigFlow.sh launcher generated", text.contains("RigFlow.sh"));
        assertTrue("RIGFLOW_BUILD_AOT supported", text.contains("RIGFLOW_BUILD_AOT"));
        assertTrue("runtime_sdk defined", text.contains("runtime_sdk()"));
        assertTrue("DIST_MODULES declared", text.contains("DIST_MODULES="));
        for (String forbidden : List.of("javax.xml", "java.net.http", "jdk.httpserver", "java.sql")) {
            assertFalse("DIST_MODULES must not include " + forbidden, text.contains(forbidden));
        }
    }

    @Test
    public void llmAutomationGuideDocumentsAllRegisteredAgentTools() throws Exception {
        Path guide = Path.of("docs/LLM-AUTOMATION-GUIDE.md");
        assertTrue("LLM-AUTOMATION-GUIDE.md exists", Files.isRegularFile(guide));
        String content = Files.readString(guide, StandardCharsets.UTF_8);
        List<AgentTool> tools = AgentToolRegistry.all();
        assertEquals("42 registered tools", 42, tools.size());
        for (AgentTool tool : tools) {
            assertTrue("guide missing tool: " + tool.name(), content.contains(tool.name()));
        }
        for (String flag : List.of("--mcp", "--mcp-http", "--run-workflow", "--export-tool-schemas")) {
            assertTrue("guide missing CLI flag: " + flag, content.contains(flag));
        }
    }

    @Test
    public void jarDependenciesStayWithinDistModules() throws Exception {
        List<String> forbidden = List.of("javax.xml.", "java.net.http.", "com.sun.net.httpserver.", "jdk.httpserver.", "java.sql.");
        List<Path> dirs = List.of(
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/agent"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/plugin"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/runtime"));
        for (Path dir : dirs) {
            try (Stream<Path> s = Files.walk(dir)) {
                for (Path p : s.filter(f -> f.toString().endsWith(".java")).toList()) {
                    String src = Files.readString(p, StandardCharsets.UTF_8);
                    for (String bad : forbidden) {
                        assertFalse(p + " references forbidden module API " + bad, src.contains(bad));
                    }
                }
            }
        }
        String soa = Files.readString(
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/deform/SoaDeformBatch.java"),
                StandardCharsets.UTF_8);
        for (String bad : forbidden) {
            assertFalse("SoaDeformBatch references forbidden module API " + bad, soa.contains(bad));
        }
    }
}
