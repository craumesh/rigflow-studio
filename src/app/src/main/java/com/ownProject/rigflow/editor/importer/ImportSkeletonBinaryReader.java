package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.format.SkeletonBinaryReader;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;

public final class ImportSkeletonBinaryReader extends SkeletonBinaryReader {
    public ObjectMap<CurveTimeline, IntMap<float[]>> curvesByTimeline = new ObjectMap<>();

    public ImportSkeletonBinaryReader(AttachmentLoader attachmentLoader) {
        super(attachmentLoader);
    }

    @Override
    public void setCurve(CurveTimeline curveTimeline, int frameIndex, float cx1, float cy1, float cx2, float cy2) {
        super.setCurve(curveTimeline, frameIndex, cx1, cy1, cx2, cy2);
        IntMap<float[]> frameCurves = this.curvesByTimeline.get(curveTimeline);
        if (frameCurves == null) {
            frameCurves = new IntMap<>();
            this.curvesByTimeline.put(curveTimeline, frameCurves);
        }
        frameCurves.put(frameIndex, new float[]{cx1, cy1, cx2, cy2});
    }
}

