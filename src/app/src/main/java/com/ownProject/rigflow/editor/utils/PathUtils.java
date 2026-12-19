package com.ownProject.rigflow.editor.utils;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class PathUtils {
    public static String toRelativePath(String relativePath, String path, boolean isDirectory) {
        relativePath = relativePath == null ? path : PathUtils.computeRelativePath(relativePath, path);
        if (relativePath.length() == 0 || EditorGlobals.countOccurrences(relativePath, "..") > 3) {
            relativePath = path;
        }
        relativePath = relativePath.replace('\\', '/');
        if (isDirectory && !relativePath.endsWith("/")) {
            relativePath += "/";
        }
        if (relativePath.equals("./")) {
            return "";
        }
        return relativePath;
    }

    private static String computeRelativePath(String basePath, String path) {
        path = path.replace('\\', '/').replace("/./", "/");
        String baseParts = basePath.replace('\\', '/').replace("/./", "/");
        String[] stringArray = baseParts.split("\\/");
        String[] pathParts = path.split("\\/");
        int commonCount = 0;
        int commonLength = 0;
        int maxCommon = Math.min(pathParts.length, stringArray.length);
        String part;
        while (commonCount < maxCommon && (part = pathParts[commonCount]).equals(stringArray[commonCount])) {
            ++commonCount;
            commonLength += part.length() + 1;
        }
        if (commonCount <= 1) {
            return path;
        }
        int pathLength = path.length();
        int upCount = stringArray.length - commonCount;
        StringBuffer stringBuffer = new StringBuffer(upCount * 3 + pathLength - commonLength + 1);
        for (commonCount = 0; commonCount < upCount; ++commonCount) {
            stringBuffer.append("../");
        }
        if (commonLength < pathLength) {
            stringBuffer.append(path.substring(commonLength));
        }
        if (upCount <= 0 && stringBuffer.indexOf("./") != 0) {
            stringBuffer.insert(0, "./");
        }
        return stringBuffer.toString();
    }
}

