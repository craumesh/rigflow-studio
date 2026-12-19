package com.ownProject.rigflow.editor.lib.poly2tri;

import com.ownProject.rigflow.editor.lib.slf4j.Slf4jLoggerFactory;
import java.util.ArrayList;

public class DelaunaySweepConstraint extends TriangulationConstraint {
    private static final Logger logger = Slf4jLoggerFactory.getLogger(DelaunaySweepConstraint.class);
    public DelaunayPoint startPoint;
    public DelaunayPoint endPoint;

    public DelaunaySweepConstraint(DelaunayPoint pointA, DelaunayPoint pointB) {
        this.startPoint = pointA;
        this.endPoint = pointB;
        if (pointA.getY() > pointB.getY()) {
            this.endPoint = pointA;
            this.startPoint = pointB;
        } else if (pointA.getY() == pointB.getY()) {
            if (pointA.getX() > pointB.getX()) {
                this.endPoint = pointA;
                this.startPoint = pointB;
            } else if (pointA.getX() == pointB.getX()) {
                throw new RuntimeException("Duplicate point: " + pointA + "=" + pointB);
            }
        }
        pointA = this.endPoint;
        if (pointA.edges == null) {
            pointA.edges = new ArrayList<>();
        }
        pointA.edges.add(this);
    }
}

