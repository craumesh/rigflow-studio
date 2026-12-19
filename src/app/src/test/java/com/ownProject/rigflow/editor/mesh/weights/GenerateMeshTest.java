package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.lib.poly2tri.ConstrainedTriangulator;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that Generate in the mesh editor on a mesh that is not a rectangle never
 * finishes (AutoWeightsCalculator.refineTriangles: in its second loop the remaining-vertex count is not decreased when
 * the triangulation interval is reached, so the loop only ends when no vertex can be added any more).
 * <p>
 * The mesh is a pentagon (its UVs are not the 0/1 corners, so Generate takes the non-rectangle path, not the grid).
 * AutoWeightsCalculator.generateMeshVertices is the call the Generate button makes. Expected: it returns within the
 * test's time limit, the vertex count stays within VertexAttachmentModel.maxVertexCount, and the mesh got more vertices
 * than the 5 it had.
 */
public class GenerateMeshTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"generate_mesh\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\", \"attachment\": \"pentagon\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": { \"s\": { \"pentagon\": { \"type\": \"mesh\",\n"
            + "  \"uvs\": [ 0.5, 0.05, 0.95, 0.4, 0.8, 0.95, 0.2, 0.95, 0.05, 0.4 ],\n"
            + "  \"triangles\": [ 0, 1, 2, 0, 2, 3, 0, 3, 4 ],\n"
            + "  \"vertices\": [ 0, -45, 45, -10, 30, 45, -30, 45, -45, -10 ],\n"
            + "  \"hull\": 5, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 8, 8, 0 ], \"width\": 100, \"height\": 100 } } } } ]\n"
            + "}\n";

    @Test(timeout = 30000)
    public void generateOnAMeshThatIsNotARectangleFinishes() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-generate-mesh");
        try {
            TestFixtures.headless(() -> {
                File json = new File(dir, "pentagon.json");
                Files.write(json.toPath(), JSON.getBytes(StandardCharsets.UTF_8));
                Project project = new Project();
                new SkeletonDataImporter().importSkeleton(project, new FileHandle(json), "generate_mesh", 1.0f, new StringBuilder());
                SkeletonModel skeleton = TestFixtures.skeleton(project);
                MeshAttachmentModel mesh = null;
                for (AttachmentModel a : skeleton.attachments) if (a instanceof MeshAttachmentModel) mesh = (MeshAttachmentModel)a;
                assertNotNull("the pentagon mesh", mesh);
                assertEquals("vertices before", 5, mesh.regionUvs.size / 2);

                ConstrainedTriangulator previous = EditorGlobals.editor.triangulator;
                if (previous == null) EditorGlobals.editor.triangulator = new ConstrainedTriangulator(); // the headless editor has none
                // The calculation runs on its own thread: a hang there must not keep TestFixtures.headless (a static
                // lock the other headless tests need) held by the stuck test thread.
                MeshAttachmentModel generated = mesh;
                ShortArray[] result = new ShortArray[1];
                Throwable[] failure = new Throwable[1];
                Thread worker = new Thread(() -> {
                    try {
                        result[0] = new AutoWeightsCalculator().generateMeshVertices(generated);
                    } catch (Throwable t) {
                        failure[0] = t;
                    }
                }, "mesh-generate");
                worker.setDaemon(true);
                worker.start();
                worker.join(20000);
                try {
                    if (worker.isAlive()) {
                        StringBuilder stack = new StringBuilder();
                        StackTraceElement[] frames = worker.getStackTrace();
                        for (int i = 0; i < Math.min(8, frames.length); i++) stack.append("\n    at ").append(frames[i]);
                        EditorGlobals.editor.triangulator = null; // the stuck calculation's next triangulation fails, which ends it
                        worker.join(5000);
                        fail("Generate did not finish within 20 s; the calculation was at:" + stack);
                    }
                } finally {
                    EditorGlobals.editor.triangulator = previous;
                }
                if (failure[0] != null) throw new AssertionError("Generate threw " + failure[0], failure[0]);
                assertNotNull("generated triangles", result[0]);
                int vertices = mesh.regionUvs.size / 2;
                assertTrue("vertices after Generate: " + vertices + " (limit " + VertexAttachmentModel.maxVertexCount + ")",
                        vertices <= VertexAttachmentModel.maxVertexCount);
                assertTrue("Generate added vertices: " + vertices, vertices > 5);
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
