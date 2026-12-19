package com.ownProject.rigflow.editor.files;

import com.badlogic.gdx.utils.Array;
import java.io.File;
import java.io.FilenameFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class FileProcessor {
    private FilenameFilter inputFilter;
    public Comparator comparator = new Comparator() {
        public int compare(Object first, Object second) {
            File secondFile = (File)second;
            File file = (File)first;
            return file.getName().compareTo(secondFile.getName());
        }
    };
    private Array<Pattern> inputRegex = new Array<>();
    private String outputSuffix;
    public ArrayList<FileProcessorEntry> outputFiles = new ArrayList<>();
    public boolean recursive = true;
    public boolean flattenOutput;
    private Comparator entryComparator = new Comparator() {
        @Override
        public int compare(Object first, Object second) {
            return comparator.compare(((FileProcessorEntry)first).inputFile, ((FileProcessorEntry)second).inputFile);
        }
    };

    public FileProcessor() {
    }

    public FileProcessor(FileProcessor fileProcessor) {
        this.inputFilter = fileProcessor.inputFilter;
        this.comparator = fileProcessor.comparator;
        this.inputRegex.addAll(fileProcessor.inputRegex);
        this.outputSuffix = fileProcessor.outputSuffix;
        this.recursive = fileProcessor.recursive;
        this.flattenOutput = fileProcessor.flattenOutput;
    }

    public final FileProcessor addInputSuffix(String ... suffixes) {
        for (String suffix : suffixes) {
            this.addInputRegex("(?i).*" + Pattern.quote(suffix));
        }
        return this;
    }

    public final FileProcessor addInputRegex(String ... regexes) {
        for (String regex : regexes) {
            this.inputRegex.add(Pattern.compile(regex));
        }
        return this;
    }

    public ArrayList<FileProcessorEntry> process(File inputFile, File outputRoot) throws Exception {
        if (!inputFile.exists()) {
            throw new IllegalArgumentException("Input file does not exist: " + inputFile.getAbsolutePath());
        }
        if (inputFile.isFile()) {
            return this.process(new File[]{inputFile}, outputRoot);
        }
        return this.process(inputFile.listFiles(), outputRoot);
    }

    public ArrayList<FileProcessorEntry> process(File[] files, File outputRoot) throws Exception {
        if (outputRoot == null) {
            outputRoot = new File("");
        }
        this.outputFiles.clear();
        LinkedHashMap<File, ArrayList<FileProcessorEntry>> dirToEntries = new LinkedHashMap<>();
        this.process(files, outputRoot, outputRoot, dirToEntries, 0);
        ArrayList<FileProcessorEntry> allEntries = new ArrayList<>();
        for (Map.Entry<File, ArrayList<FileProcessorEntry>> mapEntry : dirToEntries.entrySet()) {
            ArrayList<FileProcessorEntry> dirEntries = mapEntry.getValue();
            if (this.comparator != null) {
                Collections.sort(dirEntries, this.entryComparator);
            }
            File outputName = mapEntry.getKey();
            File outputDir = null;
            if (this.flattenOutput) {
                outputDir = outputRoot;
            } else if (!dirEntries.isEmpty()) {
                outputDir = dirEntries.get(0).outputDir;
            }
            String text = outputName.getName();
            if (this.outputSuffix != null) {
                text = text.replaceAll("(.*)\\..*", "$1") + this.outputSuffix;
            }
            FileProcessorEntry dirEntry = new FileProcessorEntry();
            dirEntry.inputFile = mapEntry.getKey();
            dirEntry.outputDir = outputDir;
            if (outputDir != null) {
                dirEntry.outputFile = outputDir.length() == 0L ? new File(text) : new File(outputDir, text);
            }
            try {
                this.processDir(dirEntry, dirEntries);
            }
            catch (Exception e) {
                throw new Exception("Error processing directory: " + dirEntry.inputFile.getAbsolutePath(), e);
            }
            allEntries.addAll(dirEntries);
        }
        if (this.comparator != null) {
            Collections.sort(allEntries, this.entryComparator);
        }
        for (FileProcessorEntry fileEntry : allEntries) {
            try {
                this.processFile(fileEntry);
            }
            catch (Exception e) {
                throw new Exception("Error processing file: " + fileEntry.inputFile.getAbsolutePath(), e);
            }
        }
        return this.outputFiles;
    }

    private void process(File[] files, File outputRoot, File outputDir, LinkedHashMap<File, ArrayList<FileProcessorEntry>> dirToEntries, int depth) {
        for (File inputFile : files) {
            File parentDir = inputFile.getParentFile();
            ArrayList<FileProcessorEntry> dirEntries = dirToEntries.get(parentDir);
            if (dirEntries != null) continue;
            dirToEntries.put(parentDir, new ArrayList<>());
        }
        for (File inputFile : files) {
            if (inputFile.isFile()) {
                if (this.inputRegex.notEmpty()) {
                    boolean matched = false;
                    for (Pattern regex : this.inputRegex) {
                        if (regex.matcher(inputFile.getName()).matches()) {
                            matched = true;
                            break;
                        }
                    }
                    if (!matched) continue;
                }
                File fileDir = inputFile.getParentFile();
                if (this.inputFilter != null && !this.inputFilter.accept(fileDir, inputFile.getName())) continue;
                String text = inputFile.getName();
                if (this.outputSuffix != null) {
                    text = text.replaceAll("(.*)\\..*", "$1") + this.outputSuffix;
                }
                FileProcessorEntry fileProcessorEntry = new FileProcessorEntry();
                fileProcessorEntry.depth = depth;
                fileProcessorEntry.inputFile = inputFile;
                fileProcessorEntry.outputDir = outputDir;
                fileProcessorEntry.outputFile = this.flattenOutput ? new File(outputRoot, text) : new File(outputDir, text);
                dirToEntries.get(fileDir).add(fileProcessorEntry);
            }
            if (!this.recursive || !inputFile.isDirectory()) continue;
            File subOutputDir = outputDir.getPath().length() == 0 ? new File(inputFile.getName()) : new File(outputDir, inputFile.getName());
            this.process(inputFile.listFiles(this.inputFilter), outputRoot, subOutputDir, dirToEntries, depth + 1);
        }
    }

    protected void processFile(FileProcessorEntry entry) throws Exception {
    }

    protected void processDir(FileProcessorEntry dirEntry, ArrayList<FileProcessorEntry> files) throws Exception {
    }
}

