package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter;
import com.ownProject.rigflow.editor.export.inochi2d.Inochi2DExporter;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.importer.layered.KritaKraReader;
import com.ownProject.rigflow.editor.importer.layered.LayeredDocument;
import com.ownProject.rigflow.editor.importer.layered.LayeredSkeletonBuilder;
import com.ownProject.rigflow.editor.importer.layered.PsdBinaryReader;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.pipeline.SvgVectorImporter;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.SplitProjectBundleIO;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Native file-dialog backed import/export actions for PSD/KRA, SVG vector meshes,
 * glTF 2.0/GLB, Inochi2D (.inp/.inx), and Git-friendly split JSON bundles (.rigflow-proj).
 */
public final class StudioFileActions {
    private StudioFileActions() {}

    private abstract static class SimpleBrowseDialog extends FileBrowseDialog {
        SimpleBrowseDialog(String title, String browserTitle, String filterDesc, String[] exts,
                RecentPathType primary, RecentPathType secondary, boolean selectFolders, boolean mustExist) {
            super(title, browserTitle, filterDesc, exts, primary, secondary, selectFolders, mustExist, null, false);
        }

        @Override
        protected FileHandle acceptFile(FileHandle file) {
            return file;
        }
    }

    public static void importLayeredPsdOrKra() {
        new SimpleBrowseDialog(
                "Import PSD / Krita Layers",
                "Choose .psd or .kra File",
                "Layered Image (PSD / KRA)",
                new String[] { "psd", "kra" },
                RecentPathType.importDataFile,
                RecentPathType.imagesDir,
                false,
                true) {
            @Override
            public void onFileChosen(FileHandle fileHandle) {
                if (fileHandle == null) return;
                try {
                    Path src = fileHandle.file().toPath();
                    SkeletonModel skel = ensureActiveSkeleton();
                    if (skel == null) return;
                    Path imgDir = src.getParent() != null ? src.getParent().resolve(stripExt(src.getFileName().toString()) + "_layers") : Path.of("layers");
                    LayeredDocument doc = readLayeredDocument(src);
                    LayeredSkeletonBuilder.ImportReport rep = LayeredSkeletonBuilder.importToProject(doc, imgDir, skel, true);
                    toast("Imported " + rep.layersImported() + " layer(s), " + rep.pngsWritten() + " PNG(s), " + rep.maskLinksCreated() + " mask link(s).");
                } catch (Exception ex) {
                    toast("PSD/KRA import failed: " + ex.getMessage());
                }
            }
        };
    }

    public static void importSvgVector() {
        new SimpleBrowseDialog(
                "Import SVG Vector Mesh",
                "Choose .svg File",
                "SVG Vector",
                new String[] { "svg" },
                RecentPathType.importDataFile,
                RecentPathType.imagesDir,
                false,
                true) {
            @Override
            public void onFileChosen(FileHandle fileHandle) {
                if (fileHandle == null) return;
                try {
                    SkeletonModel skel = ensureActiveSkeleton();
                    if (skel == null) return;
                    int count = importSvgIntoSkeleton(fileHandle.file().toPath(), skel, 6);
                    toast("Imported " + count + " SVG mesh shape(s).");
                } catch (Exception ex) {
                    toast("SVG import failed: " + ex.getMessage());
                }
            }
        };
    }

    public static void exportGltfOrGlb() {
        new SimpleBrowseDialog(
                "Export glTF 2.0 / GLB",
                "Save .glb or .gltf File",
                "glTF 2.0",
                new String[] { "glb", "gltf" },
                RecentPathType.exportFile,
                RecentPathType.exportDir,
                false,
                false) {
            @Override
            public void onFileChosen(FileHandle fileHandle) {
                if (fileHandle == null) return;
                SkeletonModel skel = activeSkeletonOrNull();
                if (skel == null) {
                    toast("No active skeleton to export.");
                    return;
                }
                try {
                    Path out = fileHandle.file().toPath();
                    String name = out.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (name.endsWith(".gltf")) {
                        Files.writeString(out, Gltf2DExporter.exportGltfJson(skel, Gltf2DExporter.ExportOptions.defaults()), StandardCharsets.UTF_8);
                    } else {
                        if (!name.endsWith(".glb")) out = out.resolveSibling(out.getFileName() + ".glb");
                        Files.write(out, Gltf2DExporter.exportGlb(skel, Gltf2DExporter.ExportOptions.defaults()));
                    }
                    toast("Exported glTF asset: " + out.getFileName());
                } catch (Exception ex) {
                    toast("glTF export failed: " + ex.getMessage());
                }
            }
        };
    }

    public static void exportInochi2D() {
        new SimpleBrowseDialog(
                "Export Inochi2D Puppet",
                "Save .inp or .inx File",
                "Inochi2D Puppet",
                new String[] { "inp", "inx" },
                RecentPathType.exportFile,
                RecentPathType.exportDir,
                false,
                false) {
            @Override
            public void onFileChosen(FileHandle fileHandle) {
                if (fileHandle == null) return;
                SkeletonModel skel = activeSkeletonOrNull();
                if (skel == null) {
                    toast("No active skeleton to export.");
                    return;
                }
                try {
                    Path out = fileHandle.file().toPath();
                    String name = out.getFileName().toString().toLowerCase(Locale.ROOT);
                    if (name.endsWith(".inx")) {
                        Files.writeString(out, Inochi2DExporter.exportInxJson(skel, "RigFlow"), StandardCharsets.UTF_8);
                    } else {
                        if (!name.endsWith(".inp")) out = out.resolveSibling(out.getFileName() + ".inp");
                        Files.write(out, Inochi2DExporter.exportInp(skel, "RigFlow", List.of()));
                    }
                    toast("Exported Inochi2D puppet: " + out.getFileName());
                } catch (Exception ex) {
                    toast("Inochi2D export failed: " + ex.getMessage());
                }
            }
        };
    }

    public static void saveSplitProjectBundle() {
        new SimpleBrowseDialog(
                "Save Split JSON Bundle (.rigflow-proj)",
                "Choose Target Folder",
                null,
                null,
                RecentPathType.exportDir,
                RecentPathType.projectFile,
                true,
                false) {
            @Override
            public void onFileChosen(FileHandle folder) {
                if (folder == null || EditorGlobals.editor == null || EditorGlobals.editor.project == null) return;
                try {
                    Path dir = folder.file().toPath();
                    if (!dir.getFileName().toString().endsWith(SplitProjectBundleIO.BUNDLE_EXTENSION)) {
                        dir = dir.resolve("project" + SplitProjectBundleIO.BUNDLE_EXTENSION);
                    }
                    SplitProjectBundleIO.BundleSummary sum = SplitProjectBundleIO.saveBundle(EditorGlobals.editor.project, dir, true);
                    toast("Saved split bundle (" + sum.fileCount() + " files) to " + dir.getFileName());
                } catch (Exception ex) {
                    toast("Split bundle save failed: " + ex.getMessage());
                }
            }
        };
    }

    public static void openSplitProjectBundle() {
        new SimpleBrowseDialog(
                "Open Split JSON Bundle (.rigflow-proj)",
                "Choose Bundle Folder",
                null,
                null,
                RecentPathType.importDataFolder,
                RecentPathType.projectFile,
                true,
                true) {
            @Override
            public void onFileChosen(FileHandle folder) {
                if (folder == null || EditorGlobals.editor == null) return;
                try {
                    SplitProjectBundleIO.LoadedBundle loaded = SplitProjectBundleIO.loadBundle(folder.file().toPath(), true);
                    EditorGlobals.editor.project = loaded.project();
                    toast("Loaded split bundle (" + loaded.project().skeletons.size + " skeleton(s)).");
                } catch (Exception ex) {
                    toast("Split bundle open failed: " + ex.getMessage());
                }
            }
        };
    }

    public static LayeredDocument readLayeredDocument(Path src) throws IOException {
        String lower = src.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".kra")) {
            return KritaKraReader.read(src);
        }
        return PsdBinaryReader.read(src);
    }

    public static int importSvgIntoSkeleton(Path svgPath, SkeletonModel skel, int curveSegments) throws IOException {
        String xml = Files.readString(svgPath, StandardCharsets.UTF_8);
        List<SvgVectorImporter.SvgShape> shapes = SvgVectorImporter.parseSvg(xml, curveSegments);
        BoneModel root = skel.bones.notEmpty() ? skel.bones.first() : null;
        if (root == null) {
            root = new BoneModel();
            root.skeleton = skel;
            root.name = "root";
            skel.bones.add(root);
        }
        for (SvgVectorImporter.SvgShape shape : shapes) {
            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.name = shape.id();
            mesh.vertices.addAll(shape.verticesXY());
            mesh.triangles = new ShortArray(shape.triangles());
            mesh.hullLength = shape.contourVertexCount() * 2;
            float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
            for (int i = 0; i + 1 < shape.verticesXY().length; i += 2) {
                float vx = shape.verticesXY()[i];
                float vy = shape.verticesXY()[i + 1];
                if (vx < minX) minX = vx;
                if (vx > maxX) maxX = vx;
                if (vy < minY) minY = vy;
                if (vy > maxY) maxY = vy;
            }
            float spanX = Math.max(1.0f, maxX - minX);
            float spanY = Math.max(1.0f, maxY - minY);
            for (int i = 0; i + 1 < shape.verticesXY().length; i += 2) {
                mesh.regionUvs.add((shape.verticesXY()[i] - minX) / spanX);
                mesh.regionUvs.add((shape.verticesXY()[i + 1] - minY) / spanY);
            }
            mesh.width = spanX;
            mesh.height = spanY;

            SlotModel slot = new SlotModel();
            slot.skeleton = skel;
            slot.name = "svg_" + shape.id();
            slot.bone = root;
            slot.activeAttachment = mesh;
            skel.slots.add(slot);
            skel.drawOrder.add(slot);
        }
        return shapes.size();
    }

    private static SkeletonModel activeSkeletonOrNull() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                || EditorGlobals.editor.project.skeletons.isEmpty()) {
            return null;
        }
        return EditorGlobals.editor.project.skeletons.first();
    }

    private static SkeletonModel ensureActiveSkeleton() {
        SkeletonModel skel = activeSkeletonOrNull();
        if (skel != null) return skel;
        if (EditorGlobals.editor == null) return null;
        if (EditorGlobals.editor.project == null) {
            EditorGlobals.editor.project = new Project();
        }
        skel = new SkeletonModel();
        skel.project = EditorGlobals.editor.project;
        skel.name = "skeleton";
        BoneModel root = new BoneModel();
        root.skeleton = skel;
        root.name = "root";
        skel.bones.add(root);
        EditorGlobals.editor.project.skeletons.add(skel);
        return skel;
    }

    private static String stripExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static void toast(String msg) {
        if (EditorGlobals.ui != null) {
            EditorGlobals.ui.showToast(msg);
        }
    }
}
