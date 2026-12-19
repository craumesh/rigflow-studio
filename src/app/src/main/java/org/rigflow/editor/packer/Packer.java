package org.rigflow.editor.packer;
import com.badlogic.gdx.utils.Array;

public interface Packer {
    Array<Page> pack(ProgressTracker progressTracker, Array<Rect> inputRects);
}

