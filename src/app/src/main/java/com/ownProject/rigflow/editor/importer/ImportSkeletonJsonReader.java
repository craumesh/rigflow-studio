package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonValue.ValueType;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.format.SkeletonJsonReader;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;
import com.ownProject.rigflow.editor.utils.json.StrictNumberJsonValue;

public final class ImportSkeletonJsonReader extends SkeletonJsonReader {
    public ObjectMap<CurveTimeline, IntMap<float[]>> curvesByTimeline = new ObjectMap<>();
    private boolean convertLegacySkins;

    public ImportSkeletonJsonReader(AttachmentLoader attachmentLoader) {
        super(attachmentLoader);
    }

    @Override
    protected JsonValue parseJson(FileHandle fileHandle) {
        JsonValue root = new JsonReader() {
            private final Array<StrictNumberJsonValue> elements = new Array<>(8);
            private final Array<StrictNumberJsonValue> lastChild = new Array<>(8);
            private StrictNumberJsonValue root;
            private StrictNumberJsonValue current;

            private void addChild(String name, StrictNumberJsonValue child) {
                child.name = name;
                if (this.current == null) {
                    this.current = child;
                    this.root = child;
                } else if (this.current.isArray() || this.current.isObject()) {
                    child.parent = this.current;
                    StrictNumberJsonValue last = this.current;
                    if (last.size == 0) {
                        this.current.child = child;
                    } else {
                        last = this.lastChild.pop();
                        last.next = child;
                        child.prev = last;
                    }
                    this.lastChild.add(child);
                    this.current.last = child;
                    ++this.current.size;
                } else {
                    this.root = this.current;
                }
            }

            @Override
            public void startObject(String name) {
                StrictNumberJsonValue value = new StrictNumberJsonValue(ValueType.object);
                if (this.current != null) {
                    this.addChild(name, value);
                }
                this.elements.add(value);
                this.current = value;
            }

            @Override
            public void startArray(String name) {
                StrictNumberJsonValue value = new StrictNumberJsonValue(ValueType.array);
                if (this.current != null) {
                    this.addChild(name, value);
                }
                this.elements.add(value);
                this.current = value;
            }

            @Override
            public void pop() {
                this.root = this.elements.pop();
                if (this.current.size > 0) {
                    this.lastChild.pop();
                }
                this.current = this.elements.notEmpty() ? this.elements.peek() : null;
            }

            @Override
            public void string(String name, String value) {
                this.addChild(name, new StrictNumberJsonValue(value));
            }

            @Override
            public void number(String name, double value, String stringValue) {
                this.addChild(name, new StrictNumberJsonValue(value, stringValue));
            }

            @Override
            public void number(String name, long value, String stringValue) {
                this.addChild(name, new StrictNumberJsonValue(value, stringValue));
            }

            @Override
            public void bool(String name, boolean value) {
                this.addChild(name, new StrictNumberJsonValue(value));
            }

            @Override
            public JsonValue parse(char[] data, int offset, int length) {
                super.parse(data, offset, length);
                return this.root;
            }
        }.parse(fileHandle);
        JsonValue skinsMap = root.get("skins");
        if (skinsMap != null && skinsMap.isObject()) {
            this.convertLegacySkins = true;
            JsonValue skinsArray = new JsonValue(ValueType.array);
            JsonValue skinNode = skinsMap.child;
            while (skinNode != null) {
                // addChild clears the child's next link, so read the next skin first.
                JsonValue nextSkin = skinNode.next;
                JsonValue skinEntry = new JsonValue(ValueType.object);
                skinEntry.addChild("name", new JsonValue(skinNode.name));
                skinEntry.addChild("attachments", skinNode);
                skinsArray.addChild(skinEntry);
                skinNode = nextSkin;
            }
            root.remove("skins");
            root.addChild("skins", skinsArray);
        }
        return root;
    }

    @Override
    public void readCurve(JsonValue map, CurveTimeline curveTimeline, int frameIndex) {
        if (this.convertLegacySkins) {
            JsonValue curve = map.get("curve");
            if (curve == null) {
                return;
            }
            if (curve.isString() && curve.asString().equals("stepped")) {
                curveTimeline.setStepped(frameIndex);
            } else if (curve.isArray()) {
                curveTimeline.setCurve(frameIndex, curve.getFloat(0), curve.getFloat(1), curve.getFloat(2), curve.getFloat(3));
                IntMap<float[]> frameCurves = this.curvesByTimeline.get(curveTimeline);
                if (frameCurves == null) {
                    frameCurves = new IntMap<>();
                    this.curvesByTimeline.put(curveTimeline, frameCurves);
                }
                frameCurves.put(frameIndex, new float[]{curve.getFloat(0), curve.getFloat(1), curve.getFloat(2), curve.getFloat(3)});
            }
            return;
        }
        super.readCurve(map, curveTimeline, frameIndex);
        JsonValue curveValue = map.get("curve");
        if (curveValue != null && !curveValue.isString()) {
            IntMap<float[]> curveFrames = this.curvesByTimeline.get(curveTimeline);
            if (curveFrames == null) {
                curveFrames = new IntMap<>();
                this.curvesByTimeline.put(curveTimeline, curveFrames);
            }
            curveFrames.put(frameIndex, new float[]{curveValue.asFloat(), map.getFloat("c2", 0.0f), map.getFloat("c3", 1.0f), map.getFloat("c4", 1.0f)});
        }
    }
}

