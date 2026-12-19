package com.ownProject.rigflow.editor.lib.poly2tri;

public final class DelaunaySweepDebugContext extends TriangulationDebugContext {
    public void setPrimaryTriangle() {
        this.triangulator.update();
    }

    public void setSecondaryTriangle() {
        this.triangulator.update();
    }

    public void setActiveConstraint() {
        this.triangulator.update();
    }

    public void setActiveNode() {
        this.triangulator.update();
    }

    public void clear() {
    }
}

