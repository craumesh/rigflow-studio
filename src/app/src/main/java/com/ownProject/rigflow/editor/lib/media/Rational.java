package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.geometry.IntMath;
import java.math.BigInteger;

public class Rational extends Number {
    public final long numerator;
    public final long denominator;

    public Rational(long num, long den) {
        if (num == 0L) {
            den = 1L;
        }
        if (den == 0L) {
            num = num > 0L ? 1L : -1L;
        } else if (den < 0L) {
            den = -den;
            num = -num;
        }
        long gcd = IntMath.gcd(num, den);
        this.numerator = num / gcd;
        this.denominator = den / gcd;
    }

    public final Rational add(Rational that) {
        if (this.denominator == that.denominator) {
            return new Rational(this.numerator + that.numerator, this.denominator);
        }
        long lcm = IntMath.lcm(this.denominator, that.denominator);
        return new Rational(this.numerator * (lcm / this.denominator) + that.numerator * (lcm / that.denominator), lcm);
    }

    public final Rational subtract(Rational that) {
        return this.add(new Rational(-that.numerator, that.denominator));
    }

    public final Rational inverse() {
        return new Rational(this.denominator, this.numerator);
    }

    public final Rational roundToDenominator(long newDenominator) {
        if (newDenominator == this.denominator) {
            return new Rational(this.numerator, this.denominator);
        }
        long lcm = IntMath.lcm(this.denominator, newDenominator);
        if (lcm == newDenominator) {
            return new Rational(this.numerator * lcm / this.denominator, newDenominator);
        }
        if (lcm == this.denominator) {
            return new Rational(this.numerator * newDenominator / this.denominator, newDenominator);
        }
        return new Rational(this.numerator * newDenominator / this.denominator, newDenominator);
    }

    public String toString() {
        if (this.numerator == 0L) {
            return "0";
        }
        if (this.denominator == 1L) {
            return Long.toString(this.numerator);
        }
        return Float.toString((float)this.numerator / (float)this.denominator);
    }

    @Override
    public int intValue() {
        return (int)(this.numerator / this.denominator);
    }

    @Override
    public long longValue() {
        return this.numerator / this.denominator;
    }

    @Override
    public float floatValue() {
        return (float)this.numerator / (float)this.denominator;
    }

    @Override
    public double doubleValue() {
        return (double)this.numerator / (double)this.denominator;
    }

    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (this.getClass() != obj.getClass()) {
            return false;
        }
        return this.compareTo((Rational)obj) == 0;
    }

    public final int compareTo(Rational that) {
        BigInteger bigInteger;
        BigInteger thisValue;
        if (this.denominator == 0L && that.denominator == 0L) {
            thisValue = BigInteger.valueOf(this.numerator == 1L ? Long.MAX_VALUE : Long.MIN_VALUE);
            bigInteger = BigInteger.valueOf(that.numerator == 1L ? Long.MAX_VALUE : Long.MIN_VALUE);
        } else {
            thisValue = BigInteger.valueOf(this.numerator).multiply(BigInteger.valueOf(that.denominator));
            bigInteger = BigInteger.valueOf(this.denominator).multiply(BigInteger.valueOf(that.numerator));
        }
        int comparison = thisValue.compareTo(bigInteger);
        if (comparison < 0) {
            return -1;
        }
        if (comparison > 0) {
            return 1;
        }
        return 0;
    }

    public int hashCode() {
        return (int)(this.numerator ^ this.numerator >>> 32 ^ (this.denominator ^ this.denominator >>> 32));
    }

    public static Rational valueOf(double x) {
        if (x == 0.0) {
            return new Rational(0L, 1L);
        }
        if (Double.isInfinite(x)) {
            return new Rational((long)Math.signum(x), 0L);
        }
        if (Double.isNaN(x)) {
            return new Rational(0L, 1L);
        }
        return Rational.toContinuedFraction(x, Integer.MAX_VALUE, 100);
    }

    private static Rational toContinuedFraction(double x, double limit, int depth) {
        double integerPart = Math.floor(x);
        double fractionalPart = x - integerPart;
        double reciprocal = 1.0 / fractionalPart;
        long wholePart = (long)integerPart;
        if (reciprocal > limit || depth == 0) {
            return new Rational(wholePart, 1L);
        }
        return new Rational(wholePart, 1L).add(Rational.toContinuedFraction(reciprocal, limit * 0.1, depth - 1).inverse());
    }
}

