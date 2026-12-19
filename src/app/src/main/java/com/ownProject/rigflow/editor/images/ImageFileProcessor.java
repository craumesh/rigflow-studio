package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.FilePathLengthComparator;
import com.ownProject.rigflow.editor.files.FileProcessor;
import com.ownProject.rigflow.editor.files.FileProcessorEntry;
import com.ownProject.rigflow.editor.files.NaturalFileComparator;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TexturePacker;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Pattern;

public class ImageFileProcessor extends FileProcessor {
    private final RigflowPackerSettings defaultSettings;
    private final ProgressTracker progressTracker;
    private ObjectMap<File, RigflowPackerSettings> dirToSettings = new ObjectMap<>();
    private Json json = new Json();
    private String packFileName;
    private File rootDir;
    ArrayList<File> ignoreDirs = new ArrayList<>();
    boolean countOnly;
    private int packCount;

    public ImageFileProcessor(RigflowPackerSettings settings, String fileName, ProgressTracker tracker) {
        this.defaultSettings = settings;
        this.progressTracker = tracker;
        settings.validate();
        if (fileName.toLowerCase(Locale.ROOT).endsWith(settings.atlasExtension.toLowerCase(Locale.ROOT))) {
            fileName = fileName.substring(0, fileName.length() - settings.atlasExtension.length());
        }
        this.packFileName = fileName;
        this.flattenOutput = true;
        this.addInputSuffix(".png", ".jpg", ".jpeg");
        this.comparator = new ImageFileNameComparator();
    }

    @Override
    public final ArrayList<FileProcessorEntry> process(File inputDir, File outputDir) throws Exception {
        this.rootDir = inputDir;
        ArrayList<File> settingsFiles = new ArrayList<>();
        ImageFileCollector settingsCollector = new ImageFileCollector(settingsFiles);
        settingsCollector.addInputRegex("pack\\.json");
        settingsCollector.process(inputDir, null);
        Collections.sort(settingsFiles, new FilePathLengthComparator());
        for (File file : settingsFiles) {
            RigflowPackerSettings settings = null;
            File parentDir = file.getParentFile();
            while (!parentDir.equals(this.rootDir)) {
                parentDir = parentDir.getParentFile();
                settings = this.dirToSettings.get(parentDir);
                if (settings != null) {
                    settings = this.newSettings(settings);
                    break;
                }
            }
            if (settings == null) {
                settings = this.newSettings(this.defaultSettings);
            }
            this.mergeSettings(settings, file);
            this.dirToSettings.put(file.getParentFile(), settings);
        }
        this.countOnly = true;
        super.process(inputDir, outputDir);
        this.countOnly = false;
        if (this.progressTracker != null) {
            this.progressTracker.start(1.0f);
        }
        ArrayList<FileProcessorEntry> entries = super.process(inputDir, outputDir);
        if (this.progressTracker != null) {
            this.progressTracker.end();
        }
        return entries;
    }

    private void mergeSettings(RigflowPackerSettings settings, File settingsFile) {
        try {
            JsonValue jsonValue = new JsonReader().parse(new FileReader(settingsFile, StandardCharsets.UTF_8));
            if (jsonValue == null) {
                return;
            }
            this.json.readFields(settings, jsonValue);
        }
        catch (Exception e) {
            throw new GdxRuntimeException("Error reading settings file: " + settingsFile, e);
        }
    }

    @Override
    public final ArrayList<FileProcessorEntry> process(File[] files, File outputDir) throws Exception {
        if (this.countOnly && outputDir.exists()) {
            this.deleteOutput(outputDir);
        }
        return super.process(files, outputDir);
    }

    protected void deleteOutput(File outputDir) throws Exception {
        File settingsFile = new File(this.rootDir, "pack.json");
        RigflowPackerSettings settings = this.defaultSettings;
        if (settingsFile.exists()) {
            settings = this.newSettings(settings);
            this.mergeSettings(settings, settingsFile);
        }
        String atlasExtension = settings.atlasExtension == null ? "" : settings.atlasExtension;
        String quotedExtension = Pattern.quote(atlasExtension);
        int scaleCount = settings.scale.length;
        for (int j = 0; j < scaleCount; ++j) {
            ImageDeleteFileProcessor deleteProcessor = new ImageDeleteFileProcessor();
            deleteProcessor.recursive = false;
            File packFile = new File(settings.getScaledAtlasName(this.packFileName, j));
            // the pages are written as <name><number>.<format> (TexturePacker), the name taken as it is
            String prefix = Pattern.quote(packFile.getName());
            deleteProcessor.addInputRegex("(?i)" + prefix + "\\d*\\.(png|jpg|jpeg)");
            deleteProcessor.addInputRegex("(?i)" + prefix + quotedExtension);
            String parent = packFile.getParent();
            if (parent == null) {
                deleteProcessor.process(outputDir, null);
            } else if (new File(outputDir + "/" + parent).exists()) {
                String outputPath = outputDir + "/" + parent;
                deleteProcessor.process(new File(outputPath), null);
            }
        }
    }

    @Override
    public final void processDir(FileProcessorEntry inputDir, ArrayList<FileProcessorEntry> files) throws Exception {
        ArrayList<FileProcessorEntry> entries = files;
        if (this.ignoreDirs.contains(inputDir.inputFile)) {
            return;
        }
        File dir = inputDir.inputFile;
        RigflowPackerSettings settings;
        while (true) {
            settings = this.dirToSettings.get(dir);
            if (settings != null || dir == null || dir.equals(this.rootDir)) {
                break;
            }
            dir = dir.getParentFile();
        }
        if (settings == null) {
            settings = this.defaultSettings;
        }
        if (settings.ignore) {
            return;
        }
        if (settings.combineSubdirectories) {
            entries = new FileProcessor(this) {
                @Override
                public void processDir(FileProcessorEntry entry, ArrayList<FileProcessorEntry> results) {
                    for (File file = entry.inputFile; file != null && !file.equals(inputDir.inputFile); file = file.getParentFile()) {
                        if (!new File(file, "pack.json").exists()) continue;
                        results.clear();
                        return;
                    }
                    if (!countOnly) {
                        ignoreDirs.add(entry.inputFile);
                    }
                }

                @Override
                public void processFile(FileProcessorEntry entry) {
                    this.outputFiles.add(entry);
                }
            }.process(inputDir.inputFile, null);
        }
        if (entries.isEmpty()) {
            return;
        }
        if (this.countOnly) {
            ++this.packCount;
            return;
        }
        Collections.sort(entries, new NaturalFileComparator());
        if (!settings.silent) {
            EditorGlobals.logInfo("Reading: " + EditorGlobals.canonicalPath(inputDir.inputFile));
        }
        if (this.progressTracker != null) {
            this.progressTracker.start(1.0f / this.packCount);
            String dirPath = null;
            try {
                String rootPath = this.rootDir.getCanonicalPath();
                dirPath = inputDir.inputFile.getCanonicalPath();
                if (dirPath.startsWith(rootPath)) {
                    rootPath = rootPath.replace('\\', '/');
                    dirPath = dirPath.substring(rootPath.length()).replace('\\', '/');
                    if (dirPath.startsWith("/")) {
                        dirPath = dirPath.substring(1);
                    }
                }
            }
            catch (IOException ignored) {
                // no canonical path: fall back to the directory name below
            }
            if (dirPath == null || dirPath.length() == 0) {
                dirPath = inputDir.inputFile.getName();
            }
            this.progressTracker.setMessage(dirPath);
        }
        TexturePacker packer = this.newTexturePacker(this.rootDir, settings);
        for (FileProcessorEntry entry : entries) {
            packer.addImage(entry.inputFile);
        }
        this.pack(packer, inputDir);
        if (this.progressTracker != null) {
            this.progressTracker.end();
        }
    }

    protected void pack(TexturePacker packer, FileProcessorEntry inputDir) {
        packer.pack(inputDir.outputDir, this.packFileName);
    }

    protected TexturePacker newTexturePacker(File dir, RigflowPackerSettings settings) {
        TexturePacker packer = new TexturePacker(dir, settings);
        ProgressTracker tracker = this.progressTracker;
        packer.progressTracker = tracker;
        return packer;
    }

    protected RigflowPackerSettings newSettings(RigflowPackerSettings settings) {
        return new RigflowPackerSettings(settings);
    }

    public final ProgressTracker getProgressTracker() {
        return this.progressTracker;
    }

    static final class ImageFileNameComparator implements Comparator {

        public int compare(Object first, Object second) {
            File secondFile = (File)second;
            File file = (File)first;
            return file.getName().compareTo(secondFile.getName());
        }
    }
}
