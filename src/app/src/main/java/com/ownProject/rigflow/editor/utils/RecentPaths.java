package com.ownProject.rigflow.editor.utils;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Values;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.io.File;
import java.io.IOException;

public class RecentPaths {
    @ModelField(id=5001, group="settings")
    public int max = 50;
    @ModelField(id=5002, group="settings")
    public Array<RecentPath> paths = new Array<>();

    public RecentPaths() {
    }

    private RecentPaths(int maxSize) {
        this.max = maxSize;
    }

    private RecentPath prependPath(String path, int existingIndex) {
        path = path.trim();
        RecentPath recentPath = new RecentPath();
        recentPath.path = path;
        recentPath.time = System.currentTimeMillis();
        recentPath.favorite = existingIndex != -1 && this.paths.removeIndex(existingIndex).favorite;
        // As truncate(max), but a favorite is never dropped.
        for (int i = this.paths.size - 1; i >= 0 && this.paths.size > this.max; --i) {
            if (!this.paths.get(i).favorite) {
                this.paths.removeIndex(i);
            }
        }
        this.paths.insert(0, recentPath);
        return recentPath;
    }

    private int indexOfPath(String path, String resolvedPath, boolean isDirectory) {
        EditorGlobals.assertMainThread();
        int count = this.paths.size;
        for (int index = 0; index < count; ++index) {
            if (this.paths.get(index).path.equals(path)) {
                return index;
            }
        }
        count = this.paths.size;
        for (int index = 0; index < count; ++index) {
            RecentPath recentPath = this.paths.get(index);
            String resolved = recentPath.resolved;
            if (resolved == null) {
                resolved = RecentPaths.resolvePath(recentPath.path, isDirectory, false);
                recentPath.resolved = resolved;
            }
            if (resolved != null && resolved.equals(resolvedPath)) {
                return index;
            }
        }
        return -1;
    }

    private void collectMatchingPaths(RecentPaths target, boolean favorites, boolean isDirectory, boolean mustExist) {
        int count = this.paths.size;
        for (int j = 0; j < count; ++j) {
            RecentPath recentPath = this.paths.get(j);
            if (recentPath.favorite != favorites) continue;
            String resolved = RecentPaths.resolvePath(recentPath.path, isDirectory, mustExist);
            if (resolved == null) continue;
            recentPath.resolved = resolved;
            recentPath.file = new FileHandle(resolved);
            recentPath.text = RecentPaths.stripProjectExtension(recentPath.file.name());
            recentPath.parents = 0;
            int existingIndex = target.indexOfPath(recentPath.path, recentPath.resolved, isDirectory);
            if (existingIndex != -1) {
                RecentPath existing = target.paths.get(existingIndex);
                if (existing.time >= recentPath.time) continue;
                target.paths.removeIndex(existingIndex);
            }
            int insertIndex = -1;
            int targetCount = target.paths.size;
            for (int k = 0; k < targetCount; ++k) {
                if (target.paths.get(k).time < recentPath.time) {
                    insertIndex = k;
                    break;
                }
            }
            if (insertIndex != -1) {
                target.paths.insert(insertIndex, recentPath);
            } else {
                target.paths.add(recentPath);
            }
        }
    }

    private boolean removeMatchingPath(String path, String resolvedPath, boolean isDirectory) {
        int index = this.indexOfPath(path, resolvedPath, isDirectory);
        if (index == -1) {
            return false;
        }
        this.paths.removeIndex(index);
        return true;
    }

    private void removeDuplicatesFrom(RecentPaths other, boolean isDirectory) {
        for (int j = this.paths.size - 1; j >= 0; --j) {
            RecentPath recentPath = this.paths.get(j);
            if (other.indexOfPath(recentPath.path, recentPath.resolved, isDirectory) == -1) continue;
            this.paths.removeIndex(j);
        }
    }

    public static RecentPath addRecentPath(RecentPathType type, boolean isDirectory, String path, boolean markProjectDirty) {
        return RecentPaths.recordRecentPath(type, isDirectory, path, EditorGlobals.editor.project, markProjectDirty, false);
    }

    public static RecentPath recordRecentPath(RecentPathType type, boolean isDirectory, String path, Project project, boolean markProjectDirty, boolean projectOnly) {
        if (EditorGlobals.editor.headlessFlag) {
            return null;
        }
        if (path == null) {
            return null;
        }
        path = path.trim();
        if (path.length() == 0) {
            return null;
        }
        RecentPath result = null;
        if (type != RecentPathType.projectFile && project != null) {
            ObjectMap<String, RecentPaths> projectMap = isDirectory ? project.recentDirsByType : project.recentFilesByType;
            RecentPaths recentPaths = projectMap.get(type.name());
            if (recentPaths == null) {
                recentPaths = new RecentPaths(1);
                projectMap.put(type.name(), recentPaths);
            }
            String projectPath = project.filePath == null ? path : PathUtils.toRelativePath(new File(project.filePath).getParent(), path, isDirectory);
            String resolved = RecentPaths.resolvePath(projectPath, isDirectory, false);
            int existingIndex = resolved == null ? -1 : recentPaths.indexOfPath(projectPath, resolved, isDirectory);
            result = recentPaths.prependPath(projectPath, existingIndex);
            if (markProjectDirty && existingIndex != 0) {
                UndoManager.markDirty();
            }
        }
        if (!projectOnly) {
            UnstableOrderedMap<String, RecentPaths> prefsMap = isDirectory ? EditorGlobals.editor.prefsRecent.recentDirs : EditorGlobals.editor.prefsRecent.recentFiles;
            RecentPaths recentPaths = prefsMap.get(type.name());
            if (recentPaths == null) {
                recentPaths = new RecentPaths();
                prefsMap.put(type.name(), recentPaths);
            }
            String resolved = RecentPaths.resolvePath(path, isDirectory, false);
            if (resolved != null) {
                result = recentPaths.prependPath(resolved, recentPaths.indexOfPath(path, resolved, isDirectory));
            }
            if (!isDirectory) {
                RecentPaths.addRecentPath(RecentPathType.dirs, true, new File(path).getParent(), markProjectDirty);
            }
            EditorGlobals.editor.prefsRecent.save();
        }
        return result;
    }

    public static boolean removeRecentPath(RecentPathType type, boolean isDirectory, String path) {
        if (EditorGlobals.editor.headlessFlag) {
            return false;
        }
        boolean removed = false;
        while (RecentPaths.removeRecentPathInternal(type, isDirectory, path, EditorGlobals.editor.project, false, true)) {
            removed = true;
        }
        return removed;
    }

    public static boolean removeRecentPathInternal(RecentPathType type, boolean isDirectory, String path, Project project, boolean projectOnly, boolean includeParentDir) {
        if (EditorGlobals.editor.headlessFlag) {
            return false;
        }
        path = path.trim();
        if (path.length() == 0) {
            return false;
        }
        boolean removed = false;
        if (type != RecentPathType.projectFile && project != null) {
            ObjectMap<String, RecentPaths> recentMap = isDirectory ? project.recentDirsByType : project.recentFilesByType;
            RecentPaths recentPaths = recentMap.get(type.name());
            if (recentPaths != null) {
                String projectPath = project.filePath == null ? path : PathUtils.toRelativePath(new File(project.filePath).getParent(), path, isDirectory);
                if (recentPaths.removeMatchingPath(projectPath, RecentPaths.resolvePath(projectPath, isDirectory, false), isDirectory)) {
                    removed = true;
                    UndoManager.markDirty();
                }
            }
        }
        if (!projectOnly) {
            UnstableOrderedMap<String, RecentPaths> recentMap = isDirectory ? EditorGlobals.editor.prefsRecent.recentDirs : EditorGlobals.editor.prefsRecent.recentFiles;
            RecentPaths recentPaths = recentMap.get(type.name());
            if (recentPaths != null && recentPaths.removeMatchingPath(path, RecentPaths.resolvePath(path, isDirectory, false), isDirectory)) {
                removed = true;
            }
            if (includeParentDir && !isDirectory && RecentPaths.removeRecentPath(RecentPathType.dirs, true, new File(path).getParent())) {
                removed = true;
            }
            EditorGlobals.editor.prefsRecent.save();
        }
        return removed;
    }

    public static void setFavorite(String path, boolean favorite) {
        if (EditorGlobals.editor.headlessFlag) {
            return;
        }
        String resolvedPath = RecentPaths.resolvePath(path, true, false);
        Values<RecentPaths> dirValues = EditorGlobals.editor.prefsRecent.recentDirs.values();
        while (dirValues.hasNext()) {
            RecentPaths recentPaths = dirValues.next();
            int index = recentPaths.indexOfPath(path, resolvedPath, true);
            if (index != -1) {
                recentPaths.paths.get(index).favorite = favorite;
            }
        }
        String resolvedFilePath = RecentPaths.resolvePath(path, false, false);
        Values<RecentPaths> fileValues = EditorGlobals.editor.prefsRecent.recentFiles.values();
        while (fileValues.hasNext()) {
            RecentPaths recentPaths = fileValues.next();
            int index = recentPaths.indexOfPath(path, resolvedFilePath, false);
            if (index != -1) {
                recentPaths.paths.get(index).favorite = favorite;
            }
        }
        EditorGlobals.editor.prefsRecent.save();
    }

    public static String getMostRecentPath(RecentPathType type, boolean isDirectory, boolean mustExist) {
        if (EditorGlobals.editor.headlessFlag) {
            return null;
        }
        Project project = EditorGlobals.editor.project;
        if (type != RecentPathType.projectFile && project != null) {
            ObjectMap<String, RecentPaths> projectMap = isDirectory ? project.recentDirsByType : project.recentFilesByType;
            RecentPaths projectPaths = projectMap.get(type.name());
            if (projectPaths != null && projectPaths.paths.notEmpty()) {
                String resolved = RecentPaths.resolvePath(projectPaths.paths.first().path, isDirectory, mustExist);
                if (resolved != null) {
                    return resolved;
                }
            }
        }
        UnstableOrderedMap<String, RecentPaths> prefsMap = isDirectory ? EditorGlobals.editor.prefsRecent.recentDirs : EditorGlobals.editor.prefsRecent.recentFiles;
        RecentPaths recentPaths = prefsMap.get(type.name());
        if (recentPaths != null) {
            int count = recentPaths.paths.size;
            for (int j = 0; j < count; ++j) {
                String resolvedPath = RecentPaths.resolvePath(recentPaths.paths.get(j).path, isDirectory, mustExist);
                if (resolvedPath == null) continue;
                return resolvedPath;
            }
        }
        if (isDirectory && project != null && project.filePath != null) {
            return RecentPaths.resolvePath(new File(project.filePath).getParent(), true, true);
        }
        return null;
    }

    public static Array<RecentPath> listRecentPaths(RecentPathType type, RecentPathType secondaryType, boolean isDirectory, boolean mustExist, boolean separateFavorites, String currentPath, int limit) {
        Project project = EditorGlobals.editor.project;
        RecentPaths favorites = new RecentPaths();
        RecentPaths projectPaths = new RecentPaths();
        RecentPaths prefsPaths = new RecentPaths();
        RecentPaths dirPaths = new RecentPaths();
        if (project != null) {
            ObjectMap<String, RecentPaths> projectMap = isDirectory ? project.recentDirsByType : project.recentFilesByType;
            if (type != RecentPathType.projectFile) {
                RecentPaths typePaths = projectMap.get(type.name());
                if (typePaths != null) {
                    typePaths.collectMatchingPaths(projectPaths, false, isDirectory, mustExist);
                }
            }
            if (secondaryType != null && secondaryType != RecentPathType.projectFile) {
                RecentPaths secondaryPaths = projectMap.get(secondaryType.name());
                if (secondaryPaths != null) {
                    secondaryPaths.collectMatchingPaths(projectPaths, false, isDirectory, mustExist);
                }
            }
        }
        UnstableOrderedMap<String, RecentPaths> prefsMap = isDirectory ? EditorGlobals.editor.prefsRecent.recentDirs : EditorGlobals.editor.prefsRecent.recentFiles;
        RecentPaths typePaths = prefsMap.get(type.name());
        if (typePaths != null) {
            if (separateFavorites) {
                typePaths.collectMatchingPaths(favorites, true, isDirectory, mustExist);
            } else {
                typePaths.collectMatchingPaths(prefsPaths, true, isDirectory, mustExist);
            }
            typePaths.collectMatchingPaths(prefsPaths, false, isDirectory, mustExist);
        }
        if (secondaryType != null) {
            RecentPaths secondaryPaths = prefsMap.get(secondaryType.name());
            if (secondaryPaths != null) {
                if (separateFavorites) {
                    secondaryPaths.collectMatchingPaths(favorites, true, isDirectory, mustExist);
                } else {
                    secondaryPaths.collectMatchingPaths(prefsPaths, true, isDirectory, mustExist);
                }
                secondaryPaths.collectMatchingPaths(prefsPaths, false, isDirectory, mustExist);
            }
        }
        if (isDirectory) {
            RecentPaths recentDirs = (RecentPaths)EditorGlobals.editor.prefsRecent.recentDirs.get(RecentPathType.dirs.name());
            if (recentDirs != null) {
                if (separateFavorites) {
                    recentDirs.collectMatchingPaths(favorites, true, isDirectory, mustExist);
                } else {
                    recentDirs.collectMatchingPaths(dirPaths, true, isDirectory, mustExist);
                }
                recentDirs.collectMatchingPaths(dirPaths, false, isDirectory, mustExist);
            }
        }
        if (currentPath != null) {
            String resolvedCurrent = RecentPaths.resolvePath(currentPath, isDirectory, false);
            if (resolvedCurrent != null && projectPaths.indexOfPath(currentPath, resolvedCurrent, isDirectory) == -1) {
                RecentPath recentPath = projectPaths.prependPath(resolvedCurrent, -1);
                recentPath.resolved = resolvedCurrent;
                recentPath.file = new FileHandle(resolvedCurrent);
                recentPath.text = RecentPaths.stripProjectExtension(recentPath.file.name());
                recentPath.parents = 0;
                recentPath.time = System.currentTimeMillis();
            }
        }
        projectPaths.removeDuplicatesFrom(favorites, isDirectory);
        prefsPaths.removeDuplicatesFrom(favorites, isDirectory);
        prefsPaths.removeDuplicatesFrom(projectPaths, isDirectory);
        dirPaths.removeDuplicatesFrom(favorites, isDirectory);
        dirPaths.removeDuplicatesFrom(projectPaths, isDirectory);
        dirPaths.removeDuplicatesFrom(prefsPaths, isDirectory);
        Array<RecentPath> allPaths = new Array<>();
        allPaths.addAll(favorites.paths);
        allPaths.addAll(projectPaths.paths);
        allPaths.addAll(prefsPaths.paths);
        allPaths.addAll(dirPaths.paths);
        if (limit > 0) {
            allPaths.truncate(limit);
        }
        int pathCount = allPaths.size;
        for (int j = 0; j < pathCount; ++j) {
            RecentPath recentPath = allPaths.get(j);
            String displayText = recentPath.text;
            boolean hasDuplicate = false;
            int count = allPaths.size;
            for (int k = 0; k < count; ++k) {
                if (j == k) continue;
                RecentPath otherPath = allPaths.get(k);
                if (!displayText.equalsIgnoreCase(otherPath.text) || !otherPath.includeParentInDisplayText()) continue;
                hasDuplicate = true;
            }
            if (!hasDuplicate) continue;
            recentPath.includeParentInDisplayText();
            j = 0;
        }
        return allPaths;
    }

    static String stripProjectExtension(String fileName) {
        if (fileName.endsWith(".rigflow")) {
            return fileName.substring(0, fileName.length() - ".rigflow".length());
        }
        return fileName;
    }

    private static String resolvePath(String path, boolean isDirectory, boolean mustExist) {
        String target = path;
        if (target == null) {
            return null;
        }
        if (target.contains("..") || target.startsWith("./") || isDirectory && target.equals("")) {
            Project project = EditorGlobals.editor.project;
            if (project == null || project.filePath == null) {
                return null;
            }
            target = new File(new File(project.filePath).getParent(), target).getAbsolutePath();
        }
        try {
            String resolved = new File(target).getCanonicalPath().replace('\\', '/');
            if (isDirectory && !resolved.endsWith("/")) {
                resolved += '/';
            }
            File file = new File(resolved);
            if (mustExist) {
                if (!file.exists()) {
                    return null;
                }
                if (!isDirectory && file.isDirectory()) {
                    return null;
                }
            } else if (!file.getPath().startsWith("\\\\")) {
                for (int depth = 0; depth < 512; ++depth) {
                    File parentFile = file.getParentFile();
                    if (parentFile == null) {
                        break;
                    }
                    file = parentFile;
                }
                if (!file.exists()) {
                    return null;
                }
            }
            return resolved;
        }
        catch (IOException e) {
            return null;
        }
    }
}

