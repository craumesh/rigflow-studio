package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import java.awt.Toolkit;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class LauncherPlatform {
    public static boolean mac;
    public static boolean windows;
    public static boolean linux;
    public static boolean is64Bit;
    public static float uiScale;

    public static String readText(File file) throws IOException {
        StringBuilder stringBuilder = new StringBuilder(64);
        InputStreamReader inputStreamReader = null;
        try {
            int charsRead;
            inputStreamReader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
            char[] buffer = new char[256];
            while ((charsRead = inputStreamReader.read(buffer)) != -1) {
                stringBuilder.append(buffer, 0, charsRead);
            }
        }
        finally {
            try {
                if (inputStreamReader != null) {
                    inputStreamReader.close();
                }
            }
            catch (IOException iOException) {}
        }
        return stringBuilder.toString();
    }

    public static File getDataFile(String fileName, boolean createParent) {
        String dataDirName = LauncherPlatform.linux != false ? ".rigflow" : (LauncherPlatform.mac != false ? "Library/Application Support/Rigflow" : "Rigflow");
        String userHome = System.getProperty("user.home");
        File dataDir = dataDirName != null ? new File(userHome, dataDirName) : new File(userHome);
        if (!dataDir.isDirectory()) {
            dataDir.delete();
            dataDir.mkdirs();
        }
        return new File(dataDir, fileName);
    }

    public static String canonicalPath(String path) {
        return LauncherPlatform.canonicalPath(new File(path));
    }

    public static String canonicalPath(File file) {
        try {
            return file.getCanonicalPath();
        }
        catch (IOException iOException) {
            return file.getAbsolutePath();
        }
    }

    public static File canonicalFile(File file) {
        try {
            return file.getCanonicalFile();
        }
        catch (IOException iOException) {
            return file.getAbsoluteFile();
        }
    }

    public static float clamp(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    public static boolean hasCause(Throwable throwable, Class causeClass) {
        while (throwable != null) {
            if (causeClass.isInstance(throwable)) {
                return true;
            }
            Throwable current = throwable;
            if (current == current.getCause()) {
                return false;
            }
            throwable = throwable.getCause();
        }
        return false;
    }

    public static float approach(float current, float target, float minSpeed, float maxSpeed, float rampDistance, float deltaTime) {
        if (Float.isNaN(target)) {
            target = 0.0f;
        }
        if (current == target) {
            return current;
        }
        rampDistance = LauncherPlatform.clamp(Math.abs(target - current) / rampDistance, 0.0f, 1.0f);
        minSpeed = (minSpeed + (maxSpeed - minSpeed) * (float)Math.pow(rampDistance, 2.0)) * deltaTime;
        if (current < target) {
            return Math.min(target, current + minSpeed);
        }
        return Math.max(target, current - minSpeed);
    }

    public static float interpolateEaseInOut(float start, float end, float alpha) {
        alpha = alpha <= 0.5f ? (float)Math.pow(alpha * 2.0f, 4.0) / 2.0f : (float)Math.pow((alpha - 1.0f) * 2.0f, 4.0) / -2.0f + 1.0f;
        return start + (end - start) * alpha;
    }

    public static float interpolateEaseIn(float start, float end, float alpha) {
        return start + (end - start) * (float)(1.0 - Math.cos((double)alpha * Math.PI / 2.0));
    }

    public static float interpolateEaseOut(float start, float end, float alpha) {
        return start + (end - start) * (float)Math.sin((double)alpha * Math.PI / 2.0);
    }

    static {
        mac = System.getProperty("os.name").contains("OS X");
        windows = System.getProperty("os.name").contains("Windows");
        linux = System.getProperty("os.name").contains("Linux");
        is64Bit = System.getProperty("os.arch").equals("amd64") || System.getProperty("os.arch").equals("x86_64");
        uiScale = 1.0f;
        if (windows && !java.awt.GraphicsEnvironment.isHeadless()) {
            uiScale = (float)Toolkit.getDefaultToolkit().getScreenResolution() / 96.0f;
        }
        if (mac && !java.awt.GraphicsEnvironment.isHeadless()) {
            Object scaleFactor = Toolkit.getDefaultToolkit().getDesktopProperty("apple.awt.contentScaleFactor");
            if (scaleFactor instanceof Float && ((Float)scaleFactor).intValue() == 2) {
                uiScale = 2.0f;
            }
        }
    }
}

