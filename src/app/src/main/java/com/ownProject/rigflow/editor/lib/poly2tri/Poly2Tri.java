package com.ownProject.rigflow.editor.lib.poly2tri;

import com.ownProject.rigflow.editor.lib.slf4j.Slf4jLoggerFactory;

public class Poly2Tri {
    private static final Logger logger = Slf4jLoggerFactory.getLogger(Poly2Tri.class);
    private static final TriangulationAlgorithm defaultAlgorithm = TriangulationAlgorithm.DTSweep;

    public static DelaunayTriangulatorBase createTriangulator(TriangulationAlgorithm algorithm) {
        return new DelaunaySweepTriangulator();
    }

    public static void triangulate(DelaunayTriangulatorBase triangulator) {
        DelaunaySweepContext.triangulate((DelaunaySweepTriangulator)triangulator);
    }
}

