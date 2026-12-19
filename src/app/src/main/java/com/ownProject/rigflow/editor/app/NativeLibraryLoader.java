package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.utils.SharedLibraryLoader;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.files.FileWatchCallback;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;
import java.util.zip.CRC32;

public class NativeLibraryLoader {
    public static boolean isMac = NativeLibraryLoader.getRequiredProperty("os.name").contains("OS X");
    public static boolean isWindows = NativeLibraryLoader.getRequiredProperty("os.name").contains("Windows");
    public static boolean isLinux = NativeLibraryLoader.getRequiredProperty("os.name").contains("Linux");
    public static boolean is64Bit = NativeLibraryLoader.getRequiredProperty("os.arch").equals("amd64") || NativeLibraryLoader.getRequiredProperty("os.arch").equals("x86_64");
    public static File lastExtractDirectory;

    private String checksum(InputStream inputStream) {
        if (inputStream == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        CRC32 crc = new CRC32();
        byte[] buffer = new byte[4096];
        try {
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                crc.update(buffer, 0, bytesRead);
            }
        }
        catch (Throwable ignored) {
            // a read error leaves a partial checksum, which forces a fresh extraction
        }
        finally {
            StreamUtils.closeQuietly(inputStream);
        }
        return Long.toString(crc.getValue(), 16);
    }

    public final synchronized void load(String libraryName) {
        synchronized (SharedLibraryLoader.class) {
            if (SharedLibraryLoader.isLoaded(libraryName)) {
                return;
            }
            String platformFileName = isWindows ? libraryName + (is64Bit ? "64.dll" : ".dll") : (isLinux ? "lib" + libraryName + (is64Bit ? "64.so" : ".so") : (isMac ? "lib" + libraryName + (is64Bit ? "64.dylib" : ".dylib") : libraryName));
            try {
                this.loadFromTempDirectory(platformFileName);
                SharedLibraryLoader.setLoaded(libraryName);
            }
            catch (Throwable e) {
                throw new RuntimeException("Error loading library for " + NativeLibraryLoader.getRequiredProperty("os.name") + (is64Bit ? ", 64-bit" : ", 32-bit") + ": " + libraryName, e);
            }
        }
    }

    private InputStream openLibraryResource(String resourcePath) {
        InputStream inputStream = NativeLibraryLoader.class.getResourceAsStream("/" + resourcePath);
        if (inputStream == null) {
            throw new NativeLibraryLoaderRuntimeException("Unable to read file for extraction: " + resourcePath);
        }
        return inputStream;
    }

    final File extract(String resourcePath, String expectedChecksum, File file, boolean waitAfterWrite) throws IOException {
        String existingChecksum = null;
        if (file.exists()) {
            try {
                existingChecksum = this.checksum(new FileInputStream(file));
            }
            catch (FileNotFoundException ignored) {
                // unreadable existing file: extract it again
            }
        }
        if (existingChecksum == null || !existingChecksum.equals(expectedChecksum)) {
            EditorGlobals.logDebug("Extracting native lib: " + resourcePath + " to " + file.getAbsolutePath());
            InputStream inputStream = null;
            FileOutputStream fileOutputStream = null;
            try {
                file.getParentFile().mkdirs();
                for (int j = 0; j < 3; ++j) {
                    try {
                        fileOutputStream = new FileOutputStream(file);
                        break;
                    }
                    catch (Throwable e) {
                        if (j == 2) {
                            throw e;
                        }
                        EditorGlobals.sleep(10 + j * 10);
                    }
                }
                inputStream = this.openLibraryResource(resourcePath);
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    fileOutputStream.write(buffer, 0, bytesRead);
                }
                StreamUtils.closeQuietly(inputStream);
                StreamUtils.closeQuietly(fileOutputStream);
                if (waitAfterWrite) {
                    try {
                        Thread.sleep(150L);
                    }
                    catch (InterruptedException ignored) {
                        // a shortened pause is harmless
                    }
                }
                if (!file.exists()) {
                    throw new NativeLibraryLoaderRuntimeException("Extracted file has been deleted by another process.");
                }
                String extractedChecksum = this.checksum(new FileInputStream(file));
                if (!extractedChecksum.equals(expectedChecksum)) {
                    throw new NativeLibraryLoaderRuntimeException("Extracted file has been modified by another process.");
                }
                if (!file.exists()) {
                    throw new NativeLibraryLoaderRuntimeException("Extracted file has been deleted by another process.");
                }
            }
            catch (IOException e) {
                throw new RuntimeException("Error extracting file: " + resourcePath + "\nTo: " + file.getAbsolutePath(), e);
            }
            finally {
                StreamUtils.closeQuietly(inputStream);
                StreamUtils.closeQuietly(fileOutputStream);
            }
        }
        return file;
    }

    private void loadFromTempDirectory(String resourcePath) {
        String expectedChecksum = this.checksum(this.openLibraryResource(resourcePath));
        String fileName = new File(resourcePath).getName();
        Throwable firstError = null;
        for (int attempt = 0; attempt < 2; ++attempt) {
            try {
                SafeTempFiles.createTempFile(null, fileName, attempt % 2 == 0, new FileWatchCallback() {
                    private int attemptCount;

                    @Override
                    public void handleFile(File file) throws Throwable {
                        loadExtractedLibrary(resourcePath, expectedChecksum, file, this.attemptCount++ == 0);
                        NativeLibraryLoader.lastExtractDirectory = file.getParentFile();
                    }
                });
                return;
            }
            catch (Throwable error) {
                if (firstError != null) continue;
                firstError = error;
            }
        }
        for (int attempt = 0; attempt < 4; ++attempt) {
            try {
                SafeTempFiles.createTempFile("v" + new Random().nextInt(10) + "." + attempt, fileName, attempt % 2 == 0, new FileWatchCallback() {
                    private int attemptCount;

                    @Override
                    public void handleFile(File file) throws Throwable {
                        loadExtractedLibrary(resourcePath, expectedChecksum, file, this.attemptCount++ == 0);
                        NativeLibraryLoader.lastExtractDirectory = file.getParentFile();
                    }
                });
                return;
            }
            catch (Throwable retryError) {
                continue;
            }
        }
        for (int attempt = 0; attempt < 2; ++attempt) {
            try {
                SafeTempFiles.createTempFile(fileName, attempt % 2 == 0, new FileWatchCallback() {
                    private int attemptCount;

                    @Override
                    public void handleFile(File file) throws Throwable {
                        loadExtractedLibrary(resourcePath, expectedChecksum, file, this.attemptCount++ == 0);
                        NativeLibraryLoader.lastExtractDirectory = file.getParentFile();
                    }
                });
                return;
            }
            catch (Throwable tempError) {
                continue;
            }
        }
        throw new RuntimeException(firstError);
    }

    final void loadExtractedLibrary(String resourcePath, String expectedChecksum, File file, boolean waitAfterWrite) throws Throwable {
        Class.forName("java.lang.System").getDeclaredMethod("load", String.class).invoke(null, this.extract(resourcePath, expectedChecksum, file, waitAfterWrite).getAbsolutePath());
        if (!file.exists()) {
            throw new NativeLibraryLoaderRuntimeException("Extracted file has been deleted by another process.");
        }
        if (!this.checksum(new FileInputStream(file)).equals(expectedChecksum)) {
            throw new NativeLibraryLoaderRuntimeException("Extracted file has been modified.");
        }
    }

    private static String getRequiredProperty(String key) {
        String value = System.getProperty(key);
        if (value == null) {
            throw new RuntimeException("Invalid property: " + key);
        }
        return value;
    }
}

