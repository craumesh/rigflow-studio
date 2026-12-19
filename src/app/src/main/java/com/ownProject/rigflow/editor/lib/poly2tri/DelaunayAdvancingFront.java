package com.ownProject.rigflow.editor.lib.poly2tri;

public final class DelaunayAdvancingFront {
    public DelaunayAdvancingFrontNode head;
    public DelaunayAdvancingFrontNode tail;
    private DelaunayAdvancingFrontNode searchNode;

    public DelaunayAdvancingFront(DelaunayAdvancingFrontNode head, DelaunayAdvancingFrontNode tail) {
        this.head = head;
        this.tail = tail;
        this.searchNode = head;
    }

    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();
        DelaunayAdvancingFrontNode node = this.head;
        while (node != this.tail) {
            stringBuilder.append(node.point.getX()).append("->");
            node = node.next;
        }
        stringBuilder.append(this.tail.point.getX());
        return stringBuilder.toString();
    }

    public DelaunayAdvancingFrontNode locateNode(DelaunayPoint point) {
        double x = point.getX();
        DelaunayAdvancingFrontNode node = this.searchNode;
        if (x < node.x) {
            while ((node = node.prev) != null) {
                if (!(x >= node.x)) continue;
                this.searchNode = node;
                return node;
            }
            return null;
        }
        while ((node = node.next) != null) {
            if (!(x < node.x)) continue;
            this.searchNode = node.prev;
            return node.prev;
        }
        return null;
    }

    public DelaunayAdvancingFrontNode locatePoint(DelaunayPoint point) {
        double px = point.getX();
        DelaunayAdvancingFrontNode node = this.searchNode;
        double nodeX = node.point.getX();
        if (px == nodeX) {
            if (point != node.point) {
                if (point == node.prev.point) {
                    node = node.prev;
                } else if (point == node.next.point) {
                    node = node.next;
                } else {
                    throw new RuntimeException("Failed to find Node for given afront point");
                }
            }
        } else if (px < nodeX) {
            while ((node = node.prev) != null) {
                if (point == node.point) {
                    break;
                }
            }
        } else {
            while ((node = node.next) != null) {
                if (point == node.point) {
                    break;
                }
            }
        }
        this.searchNode = node;
        return node;
    }
}

