package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3AlbumArtMimeType;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Locale;

public final class LameId3Tag {
    private static final int ID_PLAYLENGTH;
    private static final int ID_COMMENT;
    private static final int ID_TXXX;
    private static final int ID_WXXX;
    private static final int ID_SYLT;
    private static final int ID_APIC;
    private static final int ID_GEOB;
    private static final int ID_PCNT;
    private static final int ID_AENC;
    private static final int ID_LINK;
    private static final int ID_ENCR;
    private static final int ID_GRID;
    private static final int ID_PRIV;
    LameBitStream bitStream;
    private LameVersion version = new LameVersion();

    private static int frameId(char first, char second, char third, char fourth) {
        return (first & 0xFF) << 24 | (second & 0xFF) << 16 | (third & 0xFF) << 8 | fourth & 0xFF;
    }

    private int set4ByteValue(byte[] buffer, int offset, int number) {
        for (int j = 3; j >= 0; --j) {
            buffer[offset + j] = (byte)number;
            number >>= 8;
        }
        return offset + 4;
    }

    private LameId3FrameNode findNode(LameId3TagSpec tagSpec, int id, LameId3FrameNode last) {
        LameId3FrameNode node = last != null ? last.next : tagSpec.v2Head;
        while (node != null) {
            if (node.frameId == id) {
                return node;
            }
            node = node.next;
        }
        return null;
    }

    private String normalizeLanguage(String lang) {
        if (lang == null || lang.length() == 0) {
            return "XXX";
        }
        StringBuilder stringBuilder = new StringBuilder();
        if (lang != null) {
            stringBuilder.append(lang.substring(0, 3));
        }
        for (int j = stringBuilder.length(); j < 3; ++j) {
            stringBuilder.append(' ');
        }
        return stringBuilder.toString();
    }

    private int sizeOfNode(LameId3FrameNode node) {
        int size = 0;
        if (node != null) {
            size = 10;
            ++size;
            if (node.content.encoding == 1) {
                size += node.content.length << 1;
            } else {
                size += node.content.length;
            }
        }
        return size;
    }

    private int sizeOfCommentNode(LameId3FrameNode node) {
        int size = 0;
        if (node != null) {
            size = 10;
            ++size;
            size += 3;
            if (node.description.encoding == 1) {
                size += 2 + (node.description.length << 1);
            } else {
                size += 1 + node.description.length;
            }
            if (node.content.encoding == 1) {
                size += node.content.length << 1;
            } else {
                size += node.content.length;
            }
        }
        return size;
    }

    private int writeChars(byte[] buffer, int offset, String text, int start, int count) {
        while (count-- != 0) {
            buffer[offset++] = (byte)text.charAt(start++);
        }
        return offset;
    }

    private int writeUcs2Chars(byte[] buffer, int offset, String text, int start, int count) {
        while (count-- != 0) {
            buffer[offset++] = (byte)(0xFF & text.charAt(start) >> 8);
            buffer[offset++] = (byte)(0xFF & text.charAt(start++));
        }
        return offset;
    }

    private int setFrameApic(byte[] buffer, int offset, char[] mimeType, byte[] data, int size) {
        if (mimeType != null && data != null && size != 0) {
            offset = this.set4ByteValue(buffer, offset, LameId3Tag.frameId('A', 'P', 'I', 'C'));
            offset = this.set4ByteValue(buffer, offset, 4 + mimeType.length + size);
            buffer[offset++] = 0;
            buffer[offset++] = 0;
            buffer[offset++] = 0;
            int mimeIndex = 0;
            while (mimeIndex < mimeType.length) {
                buffer[offset++] = (byte)mimeType[mimeIndex++];
            }
            buffer[offset++] = 0;
            buffer[offset++] = 0;
            buffer[offset++] = 0;
            int dataIndex = 0;
            while (size-- != 0) {
                buffer[offset++] = data[dataIndex++];
            }
        }
        return offset;
    }

    public int getId3v2Tag(LameGlobalFlags globalFlags, byte[] buffer, int size) {
        if (globalFlags == null) {
            return 0;
        }
        LameInternalFlags internalFlags = globalFlags.internalFlags;
        if (internalFlags == null) {
            return 0;
        }
        if ((internalFlags.tagSpec.flags & 4) != 0) {
            return 0;
        }
        int titleLength = internalFlags.tagSpec.title != null ? internalFlags.tagSpec.title.length() : 0;
        int artistLength = internalFlags.tagSpec.artist != null ? internalFlags.tagSpec.artist.length() : 0;
        int albumLength = internalFlags.tagSpec.album != null ? internalFlags.tagSpec.album.length() : 0;
        int commentLength = internalFlags.tagSpec.comment != null ? internalFlags.tagSpec.comment.length() : 0;
        if ((internalFlags.tagSpec.flags & 0xA) != 0 || titleLength > 30 || artistLength > 30 || albumLength > 30 || commentLength > 30 || internalFlags.tagSpec.trackId3v1 != 0 && commentLength > 28) {
            String albumArtMime = null;
            if (globalFlags.numSamples != -1) {
                double maxPlayLength = Integer.MAX_VALUE;
                double playLengthMs = globalFlags.numSamples;
                playLengthMs *= 1000.0;
                playLengthMs /= (double)globalFlags.inSampleRate;
                long playLength = playLengthMs > Integer.MAX_VALUE ? (long)maxPlayLength : (playLengthMs < 0.0 ? 0L : (long)playLengthMs);
                String lengthText = String.format(Locale.ROOT, "%d", playLength);
                int tlenId = ID_PLAYLENGTH;
                LameInternalFlags savedFlagsOwner = globalFlags.internalFlags;
                int savedFlags = savedFlagsOwner.tagSpec.flags;
                String description = null;
                String language = null;
                LameInternalFlags frameOwnerFlags = globalFlags.internalFlags;
                if (frameOwnerFlags != null) {
                    LameId3FrameNode node = this.findNode(frameOwnerFlags.tagSpec, tlenId, null);
                    if (tlenId == ID_TXXX || tlenId == ID_WXXX || tlenId == ID_COMMENT || tlenId == ID_SYLT || tlenId == ID_APIC || tlenId == ID_GEOB || tlenId == ID_PCNT || tlenId == ID_AENC || tlenId == ID_LINK || tlenId == ID_ENCR || tlenId == ID_GRID || tlenId == ID_PRIV) {
                        while (node != null) {
                            String nodeLanguage = node.language;
                            String normalizedLang = this.normalizeLanguage(language);
                            boolean langMatches = true;
                            for (int j = 0; j < 3; ++j) {
                                int nodeChar = Character.toLowerCase(nodeLanguage.charAt(j));
                                int langChar = Character.toLowerCase(normalizedLang.charAt(j));
                                if (nodeChar < 32) {
                                    nodeChar = 32;
                                }
                                if (langChar < 32) {
                                    langChar = 32;
                                }
                                if (nodeChar != langChar) {
                                    langMatches = false;
                                    break;
                                }
                            }
                            if (langMatches) {
                                boolean descMatches;
                                if (node.description.encoding == 1 && node.description.length > 0) {
                                    descMatches = false;
                                } else {
                                    descMatches = true;
                                    for (int j = 0; j < node.description.length; ++j) {
                                        if (null == description || node.description.text.charAt(j) != description.charAt(j)) {
                                            descMatches = false;
                                            break;
                                        }
                                    }
                                }
                                if (descMatches) break;
                            }
                            node = this.findNode(frameOwnerFlags.tagSpec, tlenId, node);
                        }
                    }
                    if (node == null) {
                        LameId3FrameNode newNode = node = new LameId3FrameNode();
                        LameId3TagSpec tagSpec = frameOwnerFlags.tagSpec;
                        if (tagSpec.v2Tail == null || tagSpec.v2Head == null) {
                            tagSpec.v2Head = newNode;
                        } else {
                            tagSpec.v2Tail.next = newNode;
                        }
                        tagSpec.v2Tail = newNode;
                    }
                    node.frameId = tlenId;
                    node.language = this.normalizeLanguage(language);
                    node.description.text = description;
                    node.description.length = description != null ? description.length() : 0;
                    node.description.encoding = 0;
                    node.content.text = lengthText;
                    node.content.length = lengthText != null ? lengthText.length() : 0;
                    node.content.encoding = 0;
                    frameOwnerFlags.tagSpec.flags |= 3;
                }
                savedFlagsOwner.tagSpec.flags = savedFlags;
            }
            int tagSize = 10;
            for (titleLength = 0; titleLength < internalFlags.tagSpec.numValues; ++titleLength) {
                tagSize += 6 + internalFlags.tagSpec.frameValues.get(titleLength).length();
            }
            if (internalFlags.tagSpec.albumArt != null && internalFlags.tagSpec.albumArtSize != 0) {
                switch (internalFlags.tagSpec.albumArtMimeType) {
                    case Mp3AlbumArtMimeType.JPEG:
                        albumArtMime = "image/jpeg";
                        break;
                    case Mp3AlbumArtMimeType.PNG:
                        albumArtMime = "image/png";
                        break;
                    case Mp3AlbumArtMimeType.GIF:
                        albumArtMime = "image/gif";
                        break;
                }
                if (albumArtMime != null) {
                    tagSize += 14 + albumArtMime.length() + internalFlags.tagSpec.albumArtSize;
                }
            }
            LameId3TagSpec sizeTagSpec = internalFlags.tagSpec;
            if (sizeTagSpec.v2Head != null) {
                LameId3FrameNode sizeNode = sizeTagSpec.v2Head;
                while (sizeNode != null) {
                    tagSize = sizeNode.frameId == ID_COMMENT ? (tagSize += this.sizeOfCommentNode(sizeNode)) : (tagSize += this.sizeOfNode(sizeNode));
                    sizeNode = sizeNode.next;
                }
            }
            if ((internalFlags.tagSpec.flags & 0x20) != 0) {
                tagSize += internalFlags.tagSpec.paddingSize;
            }
            if (size < tagSize) {
                return tagSize;
            }
            if (buffer == null) {
                return 0;
            }
            size = 0;
            buffer[size++] = 73;
            buffer[size++] = 68;
            buffer[size++] = 51;
            buffer[size++] = 3;
            buffer[size++] = 0;
            buffer[size++] = 0;
            int bodySize = tagSize - 10;
            buffer[size++] = (byte)(bodySize >> 21 & 0x7F);
            buffer[size++] = (byte)(bodySize >> 14 & 0x7F);
            buffer[size++] = (byte)(bodySize >> 7 & 0x7F);
            buffer[size++] = (byte)(bodySize & 0x7F);
            LameId3TagSpec writeTagSpec = internalFlags.tagSpec;
            int nodeSize;
            if (writeTagSpec.v2Head != null) {
                LameId3FrameNode writeNode = writeTagSpec.v2Head;
                while (writeNode != null) {
                    int pos = size;
                    if (writeNode.frameId == ID_COMMENT) {
                        nodeSize = this.sizeOfCommentNode(writeNode);
                        if (nodeSize > 10) {
                            pos = this.set4ByteValue(buffer, pos, ID_COMMENT);
                            pos = this.set4ByteValue(buffer, pos, nodeSize - 10);
                            buffer[pos++] = (byte)0;
                            buffer[pos++] = (byte)0;
                            buffer[pos++] = (byte)((writeNode.content.encoding == 1) ? 1 : 0);
                            buffer[pos++] = (byte)writeNode.language.charAt(0);
                            buffer[pos++] = (byte)writeNode.language.charAt(1);
                            buffer[pos++] = (byte)writeNode.language.charAt(2);
                            if (writeNode.description.encoding != 1) {
                                pos = this.writeChars(buffer, pos, writeNode.description.text, 0, writeNode.description.length);
                            } else {
                                pos = this.writeUcs2Chars(buffer, pos, writeNode.description.text, 0, writeNode.description.length);
                                buffer[pos++] = (byte)0;
                            }
                            buffer[pos++] = (byte)0;
                            pos = writeNode.content.encoding != 1 ? this.writeChars(buffer, pos, writeNode.content.text, 0, writeNode.content.length) : this.writeUcs2Chars(buffer, pos, writeNode.content.text, 0, writeNode.content.length);
                        }
                    } else {
                        nodeSize = this.sizeOfNode(writeNode);
                        if (nodeSize > 10) {
                            pos = this.set4ByteValue(buffer, pos, writeNode.frameId);
                            pos = this.set4ByteValue(buffer, pos, nodeSize - 10);
                            buffer[pos++] = (byte)0;
                            buffer[pos++] = (byte)0;
                            buffer[pos++] = (byte)((writeNode.content.encoding == 1) ? 1 : 0);
                            pos = writeNode.content.encoding != 1 ? this.writeChars(buffer, pos, writeNode.content.text, 0, writeNode.content.length) : this.writeUcs2Chars(buffer, pos, writeNode.content.text, 0, writeNode.content.length);
                        }
                    }
                    size = pos;
                    writeNode = writeNode.next;
                }
            }
            for (int j = 0; j < internalFlags.tagSpec.numValues; ++j) {
                char[] chars = internalFlags.tagSpec.frameValues.get(j).toCharArray();
                int writePos = size;
                if (chars != null && chars[0] != '\u0000') {
                    nodeSize = 5;
                    int textLength = new String(chars, nodeSize, chars.length - nodeSize).length();
                    buffer[writePos++] = (byte)chars[0];
                    buffer[writePos++] = (byte)chars[1];
                    buffer[writePos++] = (byte)chars[2];
                    buffer[writePos++] = (byte)chars[3];
                    writePos = this.set4ByteValue(buffer, nodeSize, new String(chars, nodeSize, chars.length - nodeSize).length() + 1);
                    buffer[writePos++] = (byte)0;
                    buffer[writePos++] = (byte)0;
                    buffer[writePos++] = (byte)0;
                    while (textLength-- != 0) {
                        buffer[writePos++] = (byte)chars[nodeSize++];
                    }
                }
                size = writePos;
            }
            if (albumArtMime != null) {
                size = this.setFrameApic(buffer, size, albumArtMime.toCharArray(), internalFlags.tagSpec.albumArt, internalFlags.tagSpec.albumArtSize);
            }
            Arrays.fill(buffer, size, tagSize, (byte)0);
            return tagSize;
        }
        return 0;
    }

    static {
        LameId3Tag.frameId('T', 'I', 'T', '2');
        LameId3Tag.frameId('T', 'P', 'E', '1');
        LameId3Tag.frameId('T', 'A', 'L', 'B');
        LameId3Tag.frameId('T', 'C', 'O', 'N');
        LameId3Tag.frameId('T', 'S', 'S', 'E');
        ID_PLAYLENGTH = LameId3Tag.frameId('T', 'L', 'E', 'N');
        ID_COMMENT = LameId3Tag.frameId('C', 'O', 'M', 'M');
        LameId3Tag.frameId('T', 'D', 'A', 'T');
        LameId3Tag.frameId('T', 'I', 'M', 'E');
        LameId3Tag.frameId('T', 'P', 'O', 'S');
        LameId3Tag.frameId('T', 'R', 'C', 'K');
        LameId3Tag.frameId('T', 'Y', 'E', 'R');
        ID_TXXX = LameId3Tag.frameId('T', 'X', 'X', 'X');
        ID_WXXX = LameId3Tag.frameId('W', 'X', 'X', 'X');
        ID_SYLT = LameId3Tag.frameId('S', 'Y', 'L', 'T');
        ID_APIC = LameId3Tag.frameId('A', 'P', 'I', 'C');
        ID_GEOB = LameId3Tag.frameId('G', 'E', 'O', 'B');
        ID_PCNT = LameId3Tag.frameId('P', 'C', 'N', 'T');
        ID_AENC = LameId3Tag.frameId('A', 'E', 'N', 'C');
        ID_LINK = LameId3Tag.frameId('L', 'I', 'N', 'K');
        ID_ENCR = LameId3Tag.frameId('E', 'N', 'C', 'R');
        ID_GRID = LameId3Tag.frameId('G', 'R', 'I', 'D');
        ID_PRIV = LameId3Tag.frameId('P', 'R', 'I', 'V');
        Charset.forName("US-ASCII");
    }
}

