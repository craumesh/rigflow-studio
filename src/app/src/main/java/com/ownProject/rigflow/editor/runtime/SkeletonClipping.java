package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;

public final class SkeletonClipping {
    private final Triangulator triangulator = new Triangulator();
    private final FloatArray clippingPolygon = new FloatArray();
    private final FloatArray clipOutput = new FloatArray(128);
    public final FloatArray clippedVertices = new FloatArray(128);
    public final ShortArray clippedTriangles = new ShortArray(128);
    private final FloatArray scratch = new FloatArray();
    private ClippingAttachment clipAttachment;
    private Array<FloatArray> clippingPolygons;

    public int clipStart(Slot slot, ClippingAttachment clip) {
        if (this.clipAttachment != null) {
            return 0;
        }
        int worldVerticesLength = clip.worldVerticesLength;
        if (worldVerticesLength < 6) {
            return 0;
        }
        this.clipAttachment = clip;
        float[] vertices = this.clippingPolygon.setSize(worldVerticesLength);
        clip.computeWorldVertices(slot, 0, worldVerticesLength, vertices, 0, 2);
        SkeletonClipping.makeClockwise(this.clippingPolygon);
        ShortArray triangles = this.triangulator.triangulate(this.clippingPolygon);
        this.clippingPolygons = this.triangulator.decompose(this.clippingPolygon, triangles);
        for (FloatArray polygon : this.clippingPolygons) {
            SkeletonClipping.makeClockwise(polygon);
            polygon.add(polygon.items[0]);
            polygon.add(polygon.items[1]);
        }
        return this.clippingPolygons.size;
    }

    public void clipEndAtSlot(Slot slot) {
        if (this.clipAttachment != null) {
            if (this.clipAttachment.endSlot == slot.slotData) {
                this.clipEnd();
            }
        }
    }

    public void clipEnd() {
        if (this.clipAttachment == null) {
            return;
        }
        this.clipAttachment = null;
        this.clippingPolygons = null;
        this.clippedVertices.size = 0;
        this.clippedTriangles.size = 0;
        this.clippingPolygon.size = 0;
    }

    public boolean isClipping() {
        return this.clipAttachment != null;
    }

    public void clipTriangles(float[] vertices, short[] triangles, int trianglesLength, float[] uvs, float light, float dark, boolean twoColor) {
        FloatArray output = this.clipOutput;
        FloatArray outVertices = this.clippedVertices;
        ShortArray outTriangles = this.clippedTriangles;
        Object[] polygons = this.clippingPolygons.items;
        int polygonsCount = this.clippingPolygons.size;
        int vertexSize = twoColor ? 6 : 5;
        short baseIndex = 0;
        outVertices.size = 0;
        outTriangles.size = 0;
        clipTriangles: for (int j = 0; j < trianglesLength; j += 3) {
            int vertexOffset = triangles[j] << 1;
            float x1 = vertices[vertexOffset];
            float y1 = vertices[vertexOffset + 1];
            float u1 = uvs[vertexOffset];
            float v1 = uvs[vertexOffset + 1];
            vertexOffset = triangles[j + 1] << 1;
            float x2 = vertices[vertexOffset];
            float y2 = vertices[vertexOffset + 1];
            float u2 = uvs[vertexOffset];
            float v2 = uvs[vertexOffset + 1];
            vertexOffset = triangles[j + 2] << 1;
            float x3 = vertices[vertexOffset];
            float y3 = vertices[vertexOffset + 1];
            float u3 = uvs[vertexOffset];
            float v3 = uvs[vertexOffset + 1];
            for (int k = 0; k < polygonsCount; ++k) {
                int writeIndex = outVertices.size;
                if (this.clip(x1, y1, x2, y2, x3, y3, (FloatArray)polygons[k], output)) {
                    int clipOutputLength = output.size;
                    if (clipOutputLength == 0) continue;
                    float d0 = y2 - y3;
                    float d1 = x3 - x2;
                    float d2 = x1 - x3;
                    float d4 = y3 - y1;
                    float d = 1.0f / (d0 * d2 + d1 * (y1 - y3));
                    int clipOutputCount = clipOutputLength >> 1;
                    float[] clipOutputItems = output.items;
                    float[] clippedVerticesItems = outVertices.setSize(writeIndex + clipOutputCount * vertexSize);
                    for (int ii = 0; ii < clipOutputLength; ii += 2) {
                        float clipX = clipOutputItems[ii];
                        float clipY = clipOutputItems[ii + 1];
                        clippedVerticesItems[writeIndex] = clipX;
                        clippedVerticesItems[writeIndex + 1] = clipY;
                        clippedVerticesItems[writeIndex + 2] = light;
                        if (twoColor) {
                            clippedVerticesItems[writeIndex + 3] = dark;
                            writeIndex += 4;
                        } else {
                            writeIndex += 3;
                        }
                        float weightA = (d0 * (clipX -= x3) + d1 * (clipY -= y3)) * d;
                        clipX = (d4 * clipX + d2 * clipY) * d;
                        clipY = 1.0f - weightA - clipX;
                        clippedVerticesItems[writeIndex] = u1 * weightA + u2 * clipX + u3 * clipY;
                        clippedVerticesItems[writeIndex + 1] = v1 * weightA + v2 * clipX + v3 * clipY;
                        writeIndex += 2;
                    }
                    writeIndex = outTriangles.size;
                    short[] clippedTrianglesItems = outTriangles.setSize(writeIndex + 3 * (clipOutputCount - 2));
                    --clipOutputCount;
                    for (int triIndex = 1; triIndex < clipOutputCount; ++triIndex) {
                        clippedTrianglesItems[writeIndex] = baseIndex;
                        clippedTrianglesItems[writeIndex + 1] = (short)(baseIndex + triIndex);
                        clippedTrianglesItems[writeIndex + 2] = (short)(baseIndex + triIndex + 1);
                        writeIndex += 3;
                    }
                    baseIndex = (short)(baseIndex + (clipOutputCount + 1));
                    continue;
                }
                float[] triangleVertices = outVertices.setSize(writeIndex + 3 * vertexSize);
                triangleVertices[writeIndex] = x1;
                triangleVertices[writeIndex + 1] = y1;
                triangleVertices[writeIndex + 2] = light;
                if (!twoColor) {
                    triangleVertices[writeIndex + 3] = u1;
                    triangleVertices[writeIndex + 4] = v1;
                    triangleVertices[writeIndex + 5] = x2;
                    triangleVertices[writeIndex + 6] = y2;
                    triangleVertices[writeIndex + 7] = light;
                    triangleVertices[writeIndex + 8] = u2;
                    triangleVertices[writeIndex + 9] = v2;
                    triangleVertices[writeIndex + 10] = x3;
                    triangleVertices[writeIndex + 11] = y3;
                    triangleVertices[writeIndex + 12] = light;
                    triangleVertices[writeIndex + 13] = u3;
                    triangleVertices[writeIndex + 14] = v3;
                } else {
                    triangleVertices[writeIndex + 3] = dark;
                    triangleVertices[writeIndex + 4] = u1;
                    triangleVertices[writeIndex + 5] = v1;
                    triangleVertices[writeIndex + 6] = x2;
                    triangleVertices[writeIndex + 7] = y2;
                    triangleVertices[writeIndex + 8] = light;
                    triangleVertices[writeIndex + 9] = dark;
                    triangleVertices[writeIndex + 10] = u2;
                    triangleVertices[writeIndex + 11] = v2;
                    triangleVertices[writeIndex + 12] = x3;
                    triangleVertices[writeIndex + 13] = y3;
                    triangleVertices[writeIndex + 14] = light;
                    triangleVertices[writeIndex + 15] = dark;
                    triangleVertices[writeIndex + 16] = u3;
                    triangleVertices[writeIndex + 17] = v3;
                }
                writeIndex = outTriangles.size;
                short[] triangleIndices = outTriangles.setSize(writeIndex + 3);
                triangleIndices[writeIndex] = baseIndex;
                triangleIndices[writeIndex + 1] = (short)(baseIndex + 1);
                triangleIndices[writeIndex + 2] = (short)(baseIndex + 2);
                baseIndex = (short)(baseIndex + 3);
                continue clipTriangles;
            }
        }
    }

    private boolean clip(float x1, float y1, float x2, float y2, float x3, float y3, FloatArray clippingArea, FloatArray output) {
        FloatArray originalOutput = output;
        boolean clipped = false;
        FloatArray input = null;
        if (clippingArea.size % 4 >= 2) {
            input = output;
            output = this.scratch;
        } else {
            input = this.scratch;
        }
        input.size = 0;
        input.add(x1);
        input.add(y1);
        input.add(x2);
        input.add(y2);
        input.add(x3);
        input.add(y3);
        input.add(x1);
        input.add(y1);
        output.size = 0;
        float[] clippingVertices = clippingArea.items;
        int clippingVerticesLast = clippingArea.size - 4;
        int edgeIndex = 0;
        while (true) {
            y2 = clippingVertices[edgeIndex];
            x3 = clippingVertices[edgeIndex + 1];
            y3 = clippingVertices[edgeIndex + 2];
            float edgeY2 = clippingVertices[edgeIndex + 3];
            float deltaX = y2 - y3;
            float deltaY = x3 - edgeY2;
            float[] inputVertices = input.items;
            int inputVerticesLength = input.size - 2;
            int outputStart = output.size;
            for (int j = 0; j < inputVerticesLength; j += 2) {
                float inputX = inputVertices[j];
                float inputY = inputVertices[j + 1];
                float inputY2 = inputVertices[j + 3];
                float inputX2 = inputVertices[j + 2];
                boolean side2 = deltaX * (inputY2 - edgeY2) - deltaY * (inputX2 - y3) > 0.0f;
                float denominator;
                if (deltaX * (inputY - edgeY2) - deltaY * (inputX - y3) > 0.0f) {
                    if (side2) {
                        output.add(inputX2);
                        output.add(inputY2);
                        continue;
                    }
                    float inputDy = inputY2 - inputY;
                    float inputDx = inputX2 - inputX;
                    denominator = inputDy * (y3 - y2) - inputDx * (edgeY2 - x3);
                    if (Math.abs(denominator) > 1.0E-6f) {
                        inputDy = (inputDx * (x3 - inputY) - inputDy * (y2 - inputX)) / denominator;
                        output.add(y2 + (y3 - y2) * inputDy);
                        output.add(x3 + (edgeY2 - x3) * inputDy);
                    } else {
                        output.add(y2);
                        output.add(x3);
                    }
                } else if (side2) {
                    float segmentDy = inputY2 - inputY;
                    float segmentDx = inputX2 - inputX;
                    denominator = segmentDy * (y3 - y2) - segmentDx * (edgeY2 - x3);
                    if (Math.abs(denominator) > 1.0E-6f) {
                        segmentDy = (segmentDx * (x3 - inputY) - segmentDy * (y2 - inputX)) / denominator;
                        output.add(y2 + (y3 - y2) * segmentDy);
                        output.add(x3 + (edgeY2 - x3) * segmentDy);
                    } else {
                        output.add(y2);
                        output.add(x3);
                    }
                    output.add(inputX2);
                    output.add(inputY2);
                }
                clipped = true;
            }
            if (outputStart == output.size) {
                originalOutput.size = 0;
                return true;
            }
            FloatArray closeX = output;
            closeX.add(closeX.items[0]);
            FloatArray closeY = output;
            closeY.add(closeY.items[1]);
            if (edgeIndex == clippingVerticesLast) break;
            FloatArray nextInput = output;
            output = input;
            output.size = 0;
            input = nextInput;
            edgeIndex += 2;
        }
        if (originalOutput != output) {
            originalOutput.size = 0;
            originalOutput.addAll(output.items, 0, output.size - 2);
        } else {
            originalOutput.setSize(originalOutput.size - 2);
        }
        return clipped;
    }

    private static void makeClockwise(FloatArray polygon) {
        float[] vertices = polygon.items;
        int verticesLength = polygon.size;
        float area = vertices[verticesLength - 2] * vertices[1] - vertices[0] * vertices[verticesLength - 1];
        int lastX = verticesLength - 3;
        int i;
        float p1x;
        for (i = 0; i < lastX; i += 2) {
            p1x = vertices[i];
            float p1y = vertices[i + 1];
            float p2x = vertices[i + 2];
            float p2y = vertices[i + 3];
            area += p1x * p2y - p2x * p1y;
        }
        if (area < 0.0f) {
            return;
        }
        lastX = verticesLength - 2;
        verticesLength >>= 1;
        for (i = 0; i < verticesLength; i += 2) {
            area = vertices[i];
            p1x = vertices[i + 1];
            int other = lastX - i;
            vertices[i] = vertices[other];
            vertices[i + 1] = vertices[other + 1];
            vertices[other] = area;
            vertices[other + 1] = p1x;
        }
    }
}

