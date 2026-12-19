package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntMap;

public final class MeshEdgePathFinder {
    private final Array<PathSearchNode> openNodes = new Array<>();
    private final IntMap<PathSearchNode> nodesByEdge = new IntMap<>();
    private final IntArray path = new IntArray();

    public IntArray findPath(int startVertex, int endVertex, IntArray edgeOffsets, IntArray edgeVertices) {
        this.openNodes.clear();
        this.nodesByEdge.clear();
        this.path.size = 0;
        PathSearchNode startNode = new PathSearchNode();
        startNode.vertex = startVertex;
        startNode.previous = null;
        this.openNodes.add(startNode);
        while (this.openNodes.notEmpty()) {
            PathSearchNode node = this.openNodes.pop();
            if (node.vertex == endVertex) {
                node = node.previous;
                if (node == null) break;
                while (node != startNode) {
                    this.path.add(node.vertex);
                    node = node.previous;
                }
                break;
            }
            node.visited = true;
            int edgeCount = edgeOffsets.size;
            for (int j = 0; j < edgeCount; ++j) {
                int edge = edgeOffsets.get(j);
                if (edgeVertices.get(edge) == node.vertex) {
                    this.visitEdge(node, edge, edgeVertices.get(edge + 1));
                    continue;
                }
                if (edgeVertices.get(edge + 1) != node.vertex) continue;
                this.visitEdge(node, edge, edgeVertices.get(edge));
            }
        }
        if (this.path.isEmpty()) {
            return null;
        }
        return this.path;
    }

    private void visitEdge(PathSearchNode from, int edge, int vertex) {
        PathSearchNode node = this.nodesByEdge.get(edge);
        if (node != null) {
            if (!node.visited && from.distance + 1 < node.distance) {
                node.distance = from.distance + 1;
                node.previous = from;
            }
        } else {
            node = new PathSearchNode();
            node.distance = from.distance + 1;
            node.edgeIndex = edge;
            node.vertex = vertex;
            node.previous = from;
            this.openNodes.add(node);
            this.nodesByEdge.put(edge, node);
        }
    }
}

