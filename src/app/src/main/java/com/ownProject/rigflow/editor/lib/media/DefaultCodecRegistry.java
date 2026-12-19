package com.ownProject.rigflow.editor.lib.media;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Map;

public final class DefaultCodecRegistry extends CodecRegistry {
    private HashMap<String, LinkedList<CodecRegistryEntry>> codecMap;
    private HashMap<String, LinkedList<CodecRegistryEntry>> writerMap;
    private HashMap<String, MediaFormat> fileFormatMap;

    @Override
    protected void init() {
        this.codecMap = new HashMap<>();
        this.writerMap = new HashMap<>();
        this.fileFormatMap = new HashMap<>();
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB "), DibCodec.class.getName());
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "MJPG"), QuickTimeJpegCodec.class.getName());
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "png "), QuickTimePngCodec.class.getName());
        this.putBidiCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "tscc"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), TechSmithCodec.class.getName());
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw "), QuickTimeAnimationCodec.class.getName());
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle "), QuickTimeRawCodec.class.getName());
        this.putBidiCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "jpeg"), QuickTimeJpegCodec.class.getName());
        this.putBidiCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "MJPG"), QuickTimeJpegCodec.class.getName());
        this.putCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "png "), QuickTimePngCodec.class.getName());
        this.putBidiCodec(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "tscc"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), TechSmithCodec.class.getName());
        this.putWriter(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/avi"), AviWriter.class.getName());
        this.putWriter(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime"), QuickTimeWriter.class.getName());
        this.putFileFormat("avi", new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/avi"));
        this.putFileFormat("mov", new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime"));
    }

    private void putBidiCodec(MediaFormat inputFormat, MediaFormat outputFormat, String codecClass) {
        this.putCodec(inputFormat, outputFormat, codecClass);
        this.putCodec(outputFormat, inputFormat, codecClass);
    }

    private void putCodec(MediaFormat inputFormat, MediaFormat outputFormat, String codecClass) {
        CodecRegistryEntry entry = new CodecRegistryEntry(inputFormat, outputFormat, codecClass);
        this.putCodecEntry((String)inputFormat.get(VideoFormatKeys.ENCODING_KEY), entry);
        this.putCodecEntry((String)outputFormat.get(VideoFormatKeys.ENCODING_KEY), entry);
    }

    private void putCodecEntry(String encoding, CodecRegistryEntry entry) {
        LinkedList<CodecRegistryEntry> linkedList = this.codecMap.get(encoding);
        if (linkedList == null) {
            linkedList = new LinkedList<CodecRegistryEntry>();
            this.codecMap.put(encoding, linkedList);
        }
        linkedList.add(entry);
    }

    private void putWriter(MediaFormat fileFormat, String writerClass) {
        CodecRegistryEntry entry = new CodecRegistryEntry(fileFormat, null, writerClass);
        String mimeType = (String)fileFormat.get(VideoFormatKeys.MIME_TYPE_KEY);
        LinkedList<CodecRegistryEntry> linkedList = this.writerMap.get(mimeType);
        if (linkedList == null) {
            linkedList = new LinkedList<CodecRegistryEntry>();
            this.writerMap.put(mimeType, linkedList);
        }
        linkedList.add(entry);
    }

    @Override
    public String[] getCodecClasses(MediaFormat inputFormat, MediaFormat outputFormat) {
        HashSet<String> classNames = new HashSet<String>();
        HashSet<CodecRegistryEntry> candidates = new HashSet<>();
        LinkedList<CodecRegistryEntry> matchingEntries;
        if (inputFormat != null) {
            if (inputFormat.get(VideoFormatKeys.ENCODING_KEY) == null) {
                matchingEntries = new LinkedList<>();
                for (Map.Entry<String, LinkedList<CodecRegistryEntry>> inputMapEntry : this.codecMap.entrySet()) {
                    for (CodecRegistryEntry inputEntry : inputMapEntry.getValue()) {
                        if (!inputFormat.matches(inputEntry.inputFormat)) continue;
                        matchingEntries.add(inputEntry);
                    }
                }
            } else {
                matchingEntries = this.codecMap.get(inputFormat.get(VideoFormatKeys.ENCODING_KEY));
            }
            if (matchingEntries != null) {
                candidates.addAll(matchingEntries);
            }
        }
        if (outputFormat != null) {
            if (outputFormat.get(VideoFormatKeys.ENCODING_KEY) == null) {
                matchingEntries = new LinkedList<>();
                for (Map.Entry<String, LinkedList<CodecRegistryEntry>> outputMapEntry : this.codecMap.entrySet()) {
                    for (CodecRegistryEntry outputEntry : outputMapEntry.getValue()) {
                        if (!outputFormat.matches(outputEntry.outputFormat)) continue;
                        matchingEntries.add(outputEntry);
                    }
                }
            } else {
                matchingEntries = this.codecMap.get(outputFormat.get(VideoFormatKeys.ENCODING_KEY));
            }
            if (matchingEntries != null) {
                candidates.addAll(matchingEntries);
            }
        }
        for (CodecRegistryEntry candidate : candidates) {
            if (inputFormat != null && candidate.inputFormat != null && !inputFormat.matches(candidate.inputFormat) || outputFormat != null && candidate.outputFormat != null && !outputFormat.matches(candidate.outputFormat)) continue;
            classNames.add(candidate.className);
        }
        return classNames.toArray(new String[classNames.size()]);
    }

    private void putFileFormat(String extension, MediaFormat fileFormat) {
        this.fileFormatMap.put(extension.toLowerCase(Locale.ROOT), fileFormat);
    }

    @Override
    public void unregisterCodec(String codecClass) {
        for (Map.Entry<String, LinkedList<CodecRegistryEntry>> mapEntry : this.codecMap.entrySet()) {
            LinkedList<CodecRegistryEntry> entries = mapEntry.getValue();
            Iterator<CodecRegistryEntry> iterator = entries.iterator();
            while (iterator.hasNext()) {
                CodecRegistryEntry registryEntry = iterator.next();
                if (!registryEntry.className.equals(codecClass)) continue;
                iterator.remove();
            }
        }
    }

    static final class CodecRegistryEntry {
        MediaFormat inputFormat;
        MediaFormat outputFormat;
        String className;

        public CodecRegistryEntry(MediaFormat inputFormat, MediaFormat outputFormat, String className) {
            this.inputFormat = inputFormat;
            this.outputFormat = outputFormat;
            this.className = className;
        }
    }
}
