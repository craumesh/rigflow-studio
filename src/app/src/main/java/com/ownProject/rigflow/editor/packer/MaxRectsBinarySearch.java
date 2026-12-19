package com.ownProject.rigflow.editor.packer;
import com.badlogic.gdx.math.MathUtils;

final class MaxRectsBinarySearch {
    private boolean pot;
    private boolean multipleOfFour;
    private int min;
    private int max;
    private int fuzziness;
    private int low;
    private int high;
    private int current;

    public MaxRectsBinarySearch(int minSize, int maxSize, int searchFuzziness, boolean powerOfTwo, boolean roundToMultipleOfFour) {
        if (powerOfTwo) {
            this.min = (int)(Math.log(MathUtils.nextPowerOfTwo(minSize)) / Math.log(2.0));
            this.max = (int)(Math.log(MathUtils.nextPowerOfTwo(maxSize)) / Math.log(2.0));
        } else if (roundToMultipleOfFour) {
            this.min = minSize % 4 == 0 ? minSize : minSize + 4 - minSize % 4;
            this.max = maxSize % 4 == 0 ? maxSize : maxSize + 4 - maxSize % 4;
        } else {
            this.min = minSize;
            this.max = maxSize;
        }
        this.fuzziness = powerOfTwo ? 0 : Math.max(searchFuzziness, 1);
        this.pot = powerOfTwo;
        this.multipleOfFour = roundToMultipleOfFour;
    }

    public int reset() {
        this.low = this.min;
        this.high = this.max;
        this.current = this.low + this.high >>> 1;
        if (this.pot) {
            return (int)Math.pow(2.0, this.current);
        }
        if (this.multipleOfFour) {
            return this.current % 4 == 0 ? this.current : this.current + 4 - this.current % 4;
        }
        return this.current;
    }

    public int next(boolean fits) {
        if (this.low >= this.high) {
            return -1;
        }
        if (fits) {
            this.low = this.current + 1;
        } else {
            this.high = this.current - 1;
        }
        this.current = this.low + this.high >>> 1;
        if (Math.abs(this.low - this.high) < this.fuzziness) {
            return -1;
        }
        if (this.pot) {
            return (int)Math.pow(2.0, this.current);
        }
        if (this.multipleOfFour) {
            return this.current % 4 == 0 ? this.current : this.current + 4 - this.current % 4;
        }
        return this.current;
    }
}

