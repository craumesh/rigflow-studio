package com.ownProject.rigflow.editor.geometry;

public final class IntMath {
    public static long gcd(long a, long b) {
        a = Math.abs(a);
        b = Math.abs(b);
        while (a > 0L && b > 0L) {
            if ((a %= b) <= 0L) continue;
            b %= a;
        }
        return a + b;
    }

    public static long lcm(long a, long b) {
        if (a == 0L || b == 0L) {
            return 0L;
        }
        a = Math.abs(a);
        b = Math.abs(b);
        if (b == 1L) {
            return a;
        }
        long multipleA = a;
        long multipleB = b;
        while (a != b) {
            if (a < b) {
                b -= a;
                multipleB += multipleA;
                continue;
            }
            a -= b;
            multipleA += multipleB;
        }
        return (multipleA + multipleB) / 2L;
    }
}

