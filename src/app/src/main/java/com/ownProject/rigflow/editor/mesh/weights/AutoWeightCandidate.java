package com.ownProject.rigflow.editor.mesh.weights;

final class AutoWeightCandidate implements Comparable<AutoWeightCandidate> {
    AutoWeightCandidate next;
    float x;
    float y;
    float edgeLength;
    final AutoWeightsCalculator calculator;

    AutoWeightCandidate(AutoWeightsCalculator owner) {
        this.calculator = owner;
    }

    @Override
    public int compareTo(AutoWeightCandidate other) {
        return (int)Math.signum(other.edgeLength - this.edgeLength);
    }
}

