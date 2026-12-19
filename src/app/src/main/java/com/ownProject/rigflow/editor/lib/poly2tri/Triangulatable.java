package com.ownProject.rigflow.editor.lib.poly2tri;

import java.util.List;

public interface Triangulatable {
    void prepareTriangulation(DelaunayTriangulatorBase context);

    void addTriangle(DelaunayTriangle triangle);

    void addTriangles(List<DelaunayTriangle> triangles);

    TriangulationMode getTriangulationMode();
}

