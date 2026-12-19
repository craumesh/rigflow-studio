package com.ownProject.rigflow.editor;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.viewport.GhostingFillMode;
import com.ownProject.rigflow.editor.viewport.GhostingOutlineMode;

public class GhostingPrefs {
    public boolean showFramesBefore;
    public boolean showFramesAfter;
    public boolean showFramesCurrent;
    public float framesBefore = 6.0f;
    public float framesAfter = 6.0f;
    public float framesStep = 3.0f;
    public Color framesBeforeTint = new Color(1.0f, 0.15f, 0.075f, 0.65f);
    public Color framesAfterTint = new Color(0.075f, 0.15f, 1.0f, 0.65f);
    public GhostingOutlineMode framesOutline = GhostingOutlineMode.None;
    public GhostingFillMode framesFill = GhostingFillMode.Images;
    public boolean showKeyframesBefore;
    public boolean showKeyframesAfter;
    public float keyframesBefore = 6.0f;
    public float keyframesAfter = 6.0f;
    public float keyframesStep = 1.0f;
    public Color keyframesBeforeTint = new Color(1.0f, 1.0f, 1.0f, 0.85f);
    public Color keyframesAfterTint = new Color(1.0f, 1.0f, 1.0f, 0.85f);
    public GhostingOutlineMode keyframesOutline = GhostingOutlineMode.None;
    public GhostingFillMode keyframesFill = GhostingFillMode.Images;
    public boolean showMotionVectorsBefore;
    public boolean showMotionVectorsAfter;
    public float motionVectorsBeforeStep = 3.0f;
    public float motionVectorsAfterStep = 3.0f;
    public float motionVectorsThreshold;
    public Color motionVectorsBeforeTint = new Color(1.0f, 0.15f, 0.075f, 0.8f);
    public Color motionVectorsAfterTint = new Color(0.075f, 0.15f, 1.0f, 1.0f);
    public boolean onTop;
    public boolean anchor = true;
    public boolean loop = true;
    public float offsetX;
    public float offsetY;
    public final transient UnstableOrderedSet selection = new UnstableOrderedSet();
}

