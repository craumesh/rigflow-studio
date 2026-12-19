package com.ownProject.rigflow.editor.importer.layered;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Pure-Java Krita ({@code .kra}) layered ZIP document reader parsing {@code maindoc.xml}
 * with XXE protection and reading optional layer PNG or {@code mergedimage.png} payloads.
 */
public final class KritaKraReader {
    private KritaKraReader() {
    }

    public static LayeredDocument read(Path kraFile) throws IOException {
        String title = stripExtension(kraFile.getFileName().toString());
        try (ZipFile zip = new ZipFile(kraFile.toFile())) {
            ZipEntry docEntry = zip.getEntry("maindoc.xml");
            if (docEntry == null) {
                throw new IOException("KRA archive missing maindoc.xml");
            }
            Document xml = parseXmlSafely(zip.getInputStream(docEntry));
            Element imageEl = findFirstElement(xml, "IMAGE");
            if (imageEl == null) {
                throw new IOException("KRA maindoc.xml missing <IMAGE> root element");
            }
            int canvasWidth = parseIntAttr(imageEl, "width", 1);
            int canvasHeight = parseIntAttr(imageEl, "height", 1);
            String docName = imageEl.getAttribute("name");
            if (docName != null && !docName.isBlank()) {
                title = docName;
            }

            List<LayerNode> topDown = new ArrayList<>();
            Element layersEl = findDirectChildElement(imageEl, "layers");
            if (layersEl != null) {
                collectLayers(layersEl, "", zip, title, topDown);
            }
            // If no layer bitmap could be extracted, fallback to mergedimage.png when available.
            boolean anyPixels = topDown.stream().anyMatch(LayerNode::hasPixels);
            if (!anyPixels) {
                ZipEntry merged = zip.getEntry("mergedimage.png");
                if (merged != null) {
                    DecodedImage img = decodePngEntry(zip, merged);
                    if (img != null && topDown.isEmpty()) {
                        topDown.add(new LayerNode("merged", "", 0, 0, img.width, img.height,
                                1.0f, true, "norm", false, false, img.rgba));
                    }
                }
            }
            // Reverse top-down Krita order into bottom-to-top RigFlow draw order.
            List<LayerNode> bottomUp = new ArrayList<>(topDown.size());
            for (int i = topDown.size() - 1; i >= 0; i--) {
                bottomUp.add(topDown.get(i));
            }
            return new LayeredDocument(title, canvasWidth, canvasHeight, bottomUp, "KRA");
        }
    }

    private static void collectLayers(Element container, String groupPath, ZipFile zip, String docTitle, List<LayerNode> out) {
        NodeList children = container.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (!(n instanceof Element el) || !"layer".equals(el.getTagName())) {
                continue;
            }
            String name = el.getAttribute("name");
            if (name == null || name.isBlank()) {
                name = "layer";
            }
            int x = parseIntAttr(el, "x", 0);
            int y = parseIntAttr(el, "y", 0);
            int opacity255 = parseIntAttr(el, "opacity", 255);
            boolean visible = !"0".equals(el.getAttribute("visible"));
            String compositeOp = el.getAttribute("compositeop");
            String blendKey = mapKritaCompositeOp(compositeOp);
            String nodeType = el.getAttribute("nodetype");
            boolean inheritAlpha = "1".equals(el.getAttribute("inherit_alpha"));
            boolean isGroup = "grouplayer".equals(nodeType);

            if (isGroup) {
                out.add(new LayerNode(name, groupPath, 0, 0, 0, 0,
                        opacity255 / 255.0f, visible, blendKey, false, true, null));
                Element sub = findDirectChildElement(el, "layers");
                if (sub != null) {
                    String nextPath = groupPath.isEmpty() ? name : (groupPath + "/" + name);
                    collectLayers(sub, nextPath, zip, docTitle, out);
                }
            } else {
                String filename = el.getAttribute("filename");
                DecodedImage img = tryReadLayerPng(zip, docTitle, filename);
                out.add(new LayerNode(
                        name,
                        groupPath,
                        x,
                        y,
                        img != null ? img.width : 0,
                        img != null ? img.height : 0,
                        opacity255 / 255.0f,
                        visible,
                        blendKey,
                        inheritAlpha,
                        false,
                        img != null ? img.rgba : null));
            }
        }
    }

    private static DecodedImage tryReadLayerPng(ZipFile zip, String docTitle, String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }
        String[] candidates = new String[] {
                filename,
                filename + ".png",
                docTitle + "/layers/" + filename + ".png",
                "layers/" + filename + ".png"
        };
        for (String c : candidates) {
            ZipEntry entry = zip.getEntry(c);
            if (entry != null) {
                DecodedImage img = decodePngEntry(zip, entry);
                if (img != null) {
                    return img;
                }
            }
        }
        return null;
    }

    private static DecodedImage decodePngEntry(ZipFile zip, ZipEntry entry) {
        try (InputStream in = zip.getInputStream(entry)) {
            BufferedImage bi = ImageIO.read(in);
            if (bi == null) {
                return null;
            }
            int w = bi.getWidth();
            int h = bi.getHeight();
            int[] argb = bi.getRGB(0, 0, w, h, null, 0, w);
            byte[] rgba = new byte[w * h * 4];
            for (int i = 0; i < argb.length; i++) {
                int p = argb[i];
                int o = i * 4;
                rgba[o] = (byte) ((p >> 16) & 0xFF);
                rgba[o + 1] = (byte) ((p >> 8) & 0xFF);
                rgba[o + 2] = (byte) (p & 0xFF);
                rgba[o + 3] = (byte) ((p >> 24) & 0xFF);
            }
            return new DecodedImage(w, h, rgba);
        } catch (IOException ignored) {
            return null;
        }
    }

    private static String mapKritaCompositeOp(String op) {
        if (op == null || op.isBlank()) {
            return "norm";
        }
        return switch (op) {
            case "multiply" -> "mul ";
            case "screen" -> "scrn";
            case "overlay" -> "over";
            case "soft_light" -> "sLit";
            case "add", "linear_dodge", "dodge" -> "lddg";
            case "destination-in", "dest_in" -> "dstI";
            default -> "norm";
        };
    }

    private static Document parseXmlSafely(InputStream in) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(in);
        } catch (Exception ex) {
            throw new IOException("Failed to parse KRA maindoc.xml", ex);
        }
    }

    private static Element findFirstElement(Document doc, String tag) {
        NodeList list = doc.getElementsByTagName(tag);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    private static Element findDirectChildElement(Element parent, String tag) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n instanceof Element el && tag.equals(el.getTagName())) {
                return el;
            }
        }
        return null;
    }

    private static int parseIntAttr(Element el, String attr, int fallback) {
        String raw = el.getAttribute(attr);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private record DecodedImage(int width, int height, byte[] rgba) {}
}
