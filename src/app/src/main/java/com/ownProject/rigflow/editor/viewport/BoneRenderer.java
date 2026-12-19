package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.WeightsPanel;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.mode.BindMeshBonesMode;
import com.ownProject.rigflow.editor.ui.color.ColorChooserDialog;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.viewport.shader.BoneSdfShader;

public final class BoneRenderer {
    public static final Color SELECTED_COLOR = Color.CYAN;
    public static final Color HOVERED_COLOR = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    private static final Color DIMMED_SELECTED_COLOR = new Color(0.0f, 1.0f, 1.0f, 0.33f);
    private static final Color DIMMED_COLOR = new Color(0.61f, 0.61f, 0.61f, 0.43f);
    private static final Color SELECTED_RIM_COLOR = new Color(0.7f, 1.0f, 1.0f, 1.0f);
    private static final Color HOVERED_RIM_COLOR = Color.WHITE;
    private static final Color DIMMED_SELECTED_RIM_COLOR = new Color(0.7f, 1.0f, 1.0f, 0.6f);
    private static final Color DIMMED_RIM_COLOR = new Color(0.8f, 0.8f, 0.8f, 0.6f);
    private static final float[] BONE_LENGTH_STEPS = new float[]{0.0f, 8.0f, 32.0f, 64.0f, 128.0f, 256.0f, 512.0f, 1024.0f, 2.1474836E9f};
    private static final float[] BONE_WIDTH_STEPS = new float[]{0.1f, 3.0f, 5.0f, 7.0f, 10.0f, 15.0f, 20.0f, 30.0f, 30.0f};
    private static final Vector3 tempVec3 = new Vector3();
    public OrthographicCamera camera;
    private LineRenderer lineRenderer;
    private BoneSdfShader sdfShader;
    private Drawable editorRim50Drawable;
    private Drawable editorRim25Drawable;
    private Drawable editorRim15Drawable;
    private TextureRegion editorBone600Region;
    private TextureRegion editorBone300Region;
    private TextureRegion editorBone150Region;
    private TextureRegion editorBoneOutline600Region;
    private TextureRegion editorBoneOutline300Region;
    private TextureRegion editorBoneOutline150Region;
    private TextureRegion editorNull160Region;
    private TextureRegion editorNull100Region;
    private TextureRegion editorNull30Region;
    private TextureRegion editorNull10Region;
    private TextureRegion editorNullShort160Region;
    private TextureRegion editorNullShort100Region;
    private TextureRegion editorNullShort30Region;
    private TextureRegion editorNullShort10Region;
    private ObjectMap<String, BoneIconRegions> iconMap = new ObjectMap<>();
    private Color boneColor = new Color();
    private Color rimColor = new Color();
    private Color iconColor = new Color();
    public static final String[] ICON_NAMES = new String[]{"bone", "null", "circle", "square", "triangle", "diamond", "romanI", "romanVI", "ik", "straightLine", "T", "chevron", "romanII", "romanVII", "gear", "arrowLeftRight", "arrowLeft", "arrowRight", "romanIII", "romanVIII", "arrows", "arrowUpDown", "arrowUp", "arrowDown", "romanIV", "romanIX", "sword", "shield", "gun", "muzzleFlash", "romanV", "romanX", "handLeft", "handRight", "eye", "fire", "particles", "speechBubble", "footLeft", "footRight", "mouth", "warning", "arrowsB", "rotate", "diamondB", "spiral", "star", "asterisk"};
    private static float[] ICON_SIZES = new float[]{0.0f, 0.0f, 6.0f, 6.0f * ((float)Math.sqrt(3.1415927410125732) / 2.0f), 6.0f, 7.5f, 8.0f, 7.94f, 7.5f, 10.5f, 9.5f, 7.0f, 8.1f, 10.0f, 8.0f, 8.25f, 8.0f, 8.0f, 8.0f, 12.25f, 10.5f, 8.25f, 8.0f, 8.0f, 8.0f, 8.0f, 12.0f, 8.0f, 9.0f, 11.0f, 8.0f, 8.0f, 9.5f, 9.5f, 7.5f, 8.0f, 8.0f, 8.0f, 8.0f, 8.0f, 8.0f, 8.0f, 10.5f, 8.0f, 8.0f, 8.0f, 8.0f, 8.0f};

    public BoneRenderer() {
        this.lineRenderer = EditorGlobals.viewport.lineRenderer;
        this.camera = EditorGlobals.viewport.camera;
        if (Gdx.gl20 != null) {
            this.sdfShader = new BoneSdfShader();
        }
        this.editorRim50Drawable = EditorGlobals.skin.getDrawable("editor/rim-50");
        this.editorRim25Drawable = EditorGlobals.skin.getDrawable("editor/rim-25");
        this.editorRim15Drawable = EditorGlobals.skin.getDrawable("editor/rim-15");
        this.editorBone600Region = EditorGlobals.skin.getRegion("editor/bone-600");
        this.editorBone300Region = EditorGlobals.skin.getRegion("editor/bone-300");
        this.editorBone150Region = EditorGlobals.skin.getRegion("editor/bone-150");
        this.editorBoneOutline600Region = EditorGlobals.skin.getRegion("editor/bone-outline-600");
        this.editorBoneOutline300Region = EditorGlobals.skin.getRegion("editor/bone-outline-300");
        this.editorBoneOutline150Region = EditorGlobals.skin.getRegion("editor/bone-outline-150");
        this.editorNull160Region = EditorGlobals.skin.getRegion("editor/null-160");
        this.editorNull100Region = EditorGlobals.skin.getRegion("editor/null-100");
        this.editorNull30Region = EditorGlobals.skin.getRegion("editor/null-30");
        this.editorNull10Region = EditorGlobals.skin.getRegion("editor/null-10");
        this.editorNullShort160Region = EditorGlobals.skin.getRegion("editor/null-short-160");
        this.editorNullShort100Region = EditorGlobals.skin.getRegion("editor/null-short-100");
        this.editorNullShort30Region = EditorGlobals.skin.getRegion("editor/null-short-30");
        this.editorNullShort10Region = EditorGlobals.skin.getRegion("editor/null-short-10");
        Array<String> iconNameList = new Array<>(ICON_NAMES);
        String[] names = ICON_NAMES;
        int count = ICON_NAMES.length;
        for (int j = 0; j < count; ++j) {
            String iconName = names[j];
            if (iconName.equals("bone") || iconName.equals("null")) continue;
            BoneIconRegions boneIcon = new BoneIconRegions();
            boneIcon.smallRegion = EditorGlobals.skin.getRegion("editor/bone-" + iconName + "-small");
            boneIcon.largeRegion = EditorGlobals.skin.getRegion("editor/bone-" + iconName + "-large");
            boneIcon.iconSize = ICON_SIZES[iconNameList.indexOf(iconName, false)];
            this.iconMap.put(iconName, boneIcon);
        }
    }

    private void resolveBoneColors(BoneModel bone, boolean allowHover, boolean showSelection) {
        Table topDialog = EditorGlobals.ui.getTopDialog();
        if (topDialog != null) {
            Label titleLabel = ((EditorDialog)topDialog).getTitleLabel();
            if (titleLabel.getText().toString().equals(EditorGlobals.localize("Set bone color"))) {
                showSelection = false;
            }
        }
        WeightsPanel weightsPanel = EditorGlobals.ui.weightsPanel;
        VertexAttachmentModel attachment = weightsPanel.getAttachment(true);
        SelectionBox activeTool = EditorGlobals.editor.selectionMgr.selectionBox;
        if (EditorGlobals.editor.selectionMgr.selectionBox == EditorGlobals.actions.poseSelectionBox) {
            activeTool = EditorGlobals.actions.currentTool;
        }
        if (attachment != null && attachment.weighted && activeTool instanceof WeightsSelectionTool) {
            if (bone == EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget && allowHover) {
                this.boneColor.set(HOVERED_COLOR);
                this.rimColor.set(HOVERED_RIM_COLOR);
                this.iconColor.set(HOVERED_COLOR);
            } else if (EditorGlobals.editor.selectionMgr instanceof BindMeshBonesMode) {
                if (EditorGlobals.viewport.isBoneDimmed(bone)) {
                    this.boneColor.set(DIMMED_COLOR);
                    this.rimColor.set(DIMMED_RIM_COLOR);
                    this.iconColor.set(DIMMED_COLOR);
                } else {
                    this.boneColor.set(bone.color);
                    this.rimColor.set(this.boneColor).mul(1.4f);
                    this.iconColor.set(bone.color);
                    if (bone.ikTargetMix == 0.0f) {
                        this.iconColor.a *= 0.6f;
                    }
                }
            } else {
                int boneIndex = weightsPanel.bonesList.getItems().indexOf(bone, true);
                if (boneIndex != -1) {
                    this.boneColor.set(WeightsPanel.boneColors[boneIndex % WeightsPanel.boneColors.length]);
                    this.rimColor.set(this.boneColor);
                    this.iconColor.set(bone.color);
                    if (bone.ikTargetMix == 0.0f) {
                        this.iconColor.a *= 0.6f;
                    }
                    if (weightsPanel.bonesList.getSelection().notEmpty()) {
                        if (!weightsPanel.bonesList.getSelection().contains(bone)) {
                            this.boneColor.a *= 0.5f;
                            this.iconColor.a *= 0.5f;
                        }
                    }
                } else {
                    this.boneColor.set(DIMMED_COLOR);
                    this.rimColor.set(DIMMED_RIM_COLOR);
                    this.iconColor.set(DIMMED_COLOR);
                }
            }
        } else if (EditorGlobals.viewport.isBoneDimmed(bone)) {
            if (showSelection && (EditorGlobals.editor.isSelected(bone) || EditorGlobals.actions.weightsTool.isBoundBone(bone))) {
                this.boneColor.set(DIMMED_SELECTED_COLOR);
                this.rimColor.set(DIMMED_SELECTED_RIM_COLOR);
                this.iconColor.set(DIMMED_SELECTED_COLOR);
            } else {
                this.boneColor.set(DIMMED_COLOR);
                this.rimColor.set(DIMMED_RIM_COLOR);
                this.iconColor.set(DIMMED_COLOR);
            }
        } else if (showSelection && (EditorGlobals.editor.isSelected(bone) || EditorGlobals.actions.weightsTool.isBoundBone(bone))) {
            this.boneColor.set(SELECTED_COLOR);
            this.rimColor.set(SELECTED_RIM_COLOR);
            this.iconColor.set(SELECTED_COLOR);
        } else if ((bone == EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget || EditorGlobals.tree.getOverItem() == bone) && allowHover) {
            this.boneColor.set(HOVERED_COLOR);
            this.rimColor.set(HOVERED_RIM_COLOR);
            this.iconColor.set(HOVERED_COLOR);
        } else {
            this.boneColor.set(bone.color);
            this.rimColor.set(this.boneColor).mul(1.4f);
            this.iconColor.set(bone.color);
            if (bone.ikTargetMix == 0.0f) {
                this.iconColor.a *= 0.6f;
            }
        }
        if (!bone.exportEnabled) {
            this.boneColor.a *= 0.5f;
            this.rimColor.a *= 0.5f;
        }
        float projectScale = EditorGlobals.editor.project.fadeInAlpha;
        if (projectScale < 1.0f) {
            float fadeAmount = Interpolation.fade.apply(1.0f, 0.0f, projectScale);
            projectScale = Math.max(0.0f, projectScale - 0.15f) / 0.85f;
            this.boneColor.lerp(1.0f, 1.0f, 1.0f, projectScale, fadeAmount);
            this.rimColor.lerp(1.0f, 1.0f, 1.0f, projectScale, fadeAmount);
            this.iconColor.lerp(1.0f, 1.0f, 1.0f, projectScale, fadeAmount);
        }
        this.boneColor.premultiplyAlpha();
        this.rimColor.premultiplyAlpha();
        this.iconColor.premultiplyAlpha();
    }

    public void drawBones(Array<SkeletonModel> skeletons, boolean showAllBones, boolean ignoreSkeletonVisibility) {
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.lineRenderer.begin();
        try {
            if (this.sdfShader != null && this.sdfShader.isAvailable()) {
                this.sdfShader.begin(this.lineRenderer);
            }
            boolean showSelection = !(EditorGlobals.ui.getTopDialog() instanceof ColorChooserDialog);
            Object hoveredHistoryItem = EditorGlobals.selectionHistory.getOverValue();
            int skeletonCount = skeletons.size;
            for (int skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
                SkeletonModel skeletonModel = skeletons.get(skelIndex);
                if (!ignoreSkeletonVisibility && !skeletonModel.visible) continue;
                int boneCount = skeletonModel.bones.size;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel bone = skeletonModel.bones.get(boneIndex);
                    if (!bone.active || bone.length <= 1.0f) continue;
                    boolean isSelected = EditorGlobals.editor.isSelected(bone);
                    if (!bone.visible && !isSelected || !showAllBones && !isSelected && bone != EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget && hoveredHistoryItem != bone) continue;
                    this.drawLengthBone(showAllBones, showSelection, bone);
                }
            }
            skeletonCount = skeletons.size;
            for (int skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
                SkeletonModel skeletonModel = skeletons.get(skelIndex);
                if (!ignoreSkeletonVisibility && !skeletonModel.visible) continue;
                int boneCount = skeletonModel.bones.size;
                for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                    BoneModel bone = skeletonModel.bones.get(boneIndex);
                    if (!bone.active || bone.length > 1.0f) continue;
                    boolean isSelected = EditorGlobals.editor.isSelected(bone);
                    if (!bone.visible && !isSelected || !showAllBones && !isSelected && bone != EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget && hoveredHistoryItem != bone) continue;
                    this.drawPointBone(showAllBones, showSelection, bone);
                }
            }
        } finally {
            if (this.sdfShader != null) {
                this.sdfShader.end(this.lineRenderer);
            }
            this.lineRenderer.end();
            this.lineRenderer.setColor(Color.WHITE);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    private void drawLengthBone(boolean showAllBones, boolean showSelection, BoneModel bone) {
        float pixelWorldSize = this.camera.zoom * EditorGlobals.editor.uiScale;
        float zoomScale = pixelWorldSize;
        this.resolveBoneColors(bone, showAllBones, showSelection);
        Color tintColor = EditorGlobals.tempColor(this.boneColor);
        float worldScaleY = EditorGlobals.tempVec2(0.0f, 1.0f).mul(bone.runtimeBone.getWorldTransform(bone.worldTransformScratch)).sub(bone.getWorldX(), bone.getWorldY()).len();
        float boneWidth = 0.0f;
        float rimSize;
        float rimScreenSize;
        for (int j = BONE_LENGTH_STEPS.length - 2; j >= 0; --j) {
            rimSize = BONE_LENGTH_STEPS[j];
            if (bone.length >= rimSize) {
                rimScreenSize = (bone.length - rimSize) / (BONE_LENGTH_STEPS[j + 1] - rimSize);
                boneWidth = BONE_WIDTH_STEPS[j] + (BONE_WIDTH_STEPS[j + 1] - BONE_WIDTH_STEPS[j]) * rimScreenSize;
                break;
            }
        }
        boneWidth *= EditorGlobals.advancedPrefs.getBoneScaleFactor();
        float screenWidth = boneWidth * Math.abs(worldScaleY) / zoomScale;
        if (screenWidth > 35.0f) {
            screenWidth = 35.0f;
        }
        if (boneWidth / zoomScale > 35.0f) {
            boneWidth = 35.0f * zoomScale;
        }
        rimSize = boneWidth * ((Math.abs(worldScaleY) - 1.0f) / 2.0f + 1.0f);
        rimScreenSize = rimSize / zoomScale;
        boneWidth *= Math.abs(worldScaleY);
        zoomScale = rimSize / 2.0f - rimSize / 2.0f * 0.4f;
        Vector2 startOffset = EditorGlobals.rotateVector(EditorGlobals.tempVec2(zoomScale, 0.0f), bone.getWorldRotationX());
        worldScaleY = Editor.localToWorld(bone, EditorGlobals.setTempVec2B(bone.length, 0.0f)).sub(bone.getWorldX(), bone.getWorldY()).len() - startOffset.len();
        worldScaleY = Math.max(worldScaleY, 1.0f);
        float viewportFade = EditorGlobals.getViewportFade();
        if (!showAllBones) {
            tintColor.mul(viewportFade, viewportFade, viewportFade, viewportFade);
        }

        boolean useSdf = this.sdfShader != null && this.sdfShader.isAvailable();
        float boneX = bone.getWorldX() + startOffset.x;
        float boneY = bone.getWorldY() + startOffset.y - boneWidth / 2.0f;
        this.lineRenderer.setColor(tintColor);
        if (useSdf) {
            this.sdfShader.drawBone(this.lineRenderer, boneX, boneY, worldScaleY, boneWidth, bone.getWorldRotationX(), bone.hasConstraintMix(), pixelWorldSize);
        } else {
            TextureRegion boneRegion = this.editorBone600Region;
            if (screenWidth < 10.5f) {
                boneRegion = this.editorBone150Region;
            } else if (screenWidth < 19.5f) {
                boneRegion = this.editorBone300Region;
            }
            if (bone.hasConstraintMix()) {
                if (boneRegion == this.editorBone600Region) {
                    boneRegion = this.editorBoneOutline600Region;
                } else if (boneRegion == this.editorBone300Region) {
                    boneRegion = this.editorBoneOutline300Region;
                } else if (boneRegion == this.editorBone150Region) {
                    boneRegion = this.editorBoneOutline150Region;
                }
            }
            this.lineRenderer.draw(boneRegion, boneX, boneY, 0.0f, boneWidth / 2.0f, worldScaleY, boneWidth, 1.0f, 1.0f, bone.getWorldRotationX());
        }

        if (!showAllBones) {
            this.lineRenderer.setColor(EditorGlobals.tempColorMain.set(this.rimColor).mul(viewportFade, viewportFade, viewportFade, viewportFade));
        } else {
            this.lineRenderer.setColor(this.rimColor);
        }
        float rimDrawSize = rimSize;
        if (useSdf) {
            this.sdfShader.drawRim(this.lineRenderer, bone.getWorldX() - rimSize / 2.0f, bone.getWorldY() - rimSize / 2.0f, rimDrawSize, pixelWorldSize);
        } else {
            Drawable rimDrawable = this.editorRim50Drawable;
            if (rimScreenSize < 7.5f) {
                rimDrawable = this.editorRim15Drawable;
            } else if (rimScreenSize < 12.5f) {
                rimDrawable = this.editorRim25Drawable;
            }
            rimDrawable.draw(this.lineRenderer, bone.getWorldX() - rimSize / 2.0f, bone.getWorldY() - rimSize / 2.0f, rimDrawSize, rimDrawSize);
        }
        this.lineRenderer.setColor(Color.WHITE);
    }

    private void drawPointBone(boolean showAllBones, boolean showSelection, BoneModel bone) {
        float pixelWorldSize = this.camera.zoom * EditorGlobals.editor.uiScale;
        float zoomScale = pixelWorldSize;
        if (bone.iconName.equals("bone")) {
            this.resolveBoneColors(bone, showAllBones, showSelection);
            float rimSize = 7.0f;
            float rimScreenSize = 7.0f / zoomScale;
            if (rimScreenSize > 18.0f) {
                rimScreenSize = 18.0f;
                rimSize = 18.0f * zoomScale;
            }
            float crossSize = 34.0f * (rimSize *= EditorGlobals.advancedPrefs.getBoneScaleFactor()) / 6.5f;
            float crossScreenSize = crossSize / zoomScale;
            float viewportFade = EditorGlobals.getViewportFade();
            Color tintColor = EditorGlobals.tempColorMain.set(this.boneColor);
            if (!showAllBones) {
                tintColor = tintColor.mul(viewportFade, viewportFade, viewportFade, viewportFade);
            }
            if (bone.targetingIkConstraints.notEmpty()) {
                tintColor.mul(Interpolation.linear.apply(0.5f, 1.0f, bone.ikTargetMix));
            }
            float crossX = bone.getWorldX() - crossSize / 20.0f;
            float crossY = bone.getWorldY() - crossSize + crossSize / 2.0f;
            Vector3 snappedPos = this.camera.project(tempVec3.set(crossX, crossY, 0.0f));
            snappedPos.x = Math.round(snappedPos.x);
            snappedPos.y = Math.round((Gdx.graphics.getHeight() - 1) - snappedPos.y);
            this.camera.unproject(EditorGlobals.legacyScreenCoords(snappedPos));
            crossX = snappedPos.x;
            float snappedY = snappedPos.y;
            this.lineRenderer.setColor(tintColor);

            boolean useSdf = this.sdfShader != null && this.sdfShader.isAvailable();
            if (useSdf) {
                this.sdfShader.drawNullBar(this.lineRenderer, crossX, bone.getWorldY() - crossSize + crossSize / 2.0f, crossSize / 20.0f, crossSize / 2.0f, crossSize / 10.0f, crossSize, bone.getWorldRotationX(), true, pixelWorldSize);
                this.sdfShader.drawNullBar(this.lineRenderer, bone.getWorldX() - crossSize / 20.0f, snappedY, crossSize / 20.0f, crossSize / 2.0f, crossSize / 10.0f, crossSize, -90.0f + bone.getWorldRotationX(), false, pixelWorldSize);
            } else {
                TextureRegion longCrossRegion = this.editorNull160Region;
                TextureRegion shortCrossRegion = this.editorNullShort160Region;
                if (crossScreenSize < 14.0f) {
                    longCrossRegion = this.editorNull10Region;
                    shortCrossRegion = this.editorNullShort10Region;
                } else if (crossScreenSize < 23.0f) {
                    longCrossRegion = this.editorNull30Region;
                    shortCrossRegion = this.editorNullShort30Region;
                } else if (crossScreenSize < 50.0f) {
                    longCrossRegion = this.editorNull100Region;
                    shortCrossRegion = this.editorNullShort100Region;
                }
                this.lineRenderer.draw(shortCrossRegion, crossX, bone.getWorldY() - crossSize + crossSize / 2.0f, crossSize / 20.0f, crossSize / 2.0f, crossSize / 10.0f, crossSize, 1.0f, 1.0f, bone.getWorldRotationX());
                this.lineRenderer.draw(longCrossRegion, bone.getWorldX() - crossSize / 20.0f, snappedY, crossSize / 20.0f, crossSize / 2.0f, crossSize / 10.0f, crossSize, 1.0f, 1.0f, -90.0f + bone.getWorldRotationX());
            }

            if (!showAllBones) {
                this.lineRenderer.setColor(EditorGlobals.tempColorMain.set(this.rimColor).mul(viewportFade, viewportFade, viewportFade, viewportFade));
            } else {
                this.lineRenderer.setColor(this.rimColor);
            }
            if (bone.targetingIkConstraints.notEmpty()) {
                tintColor.mul(Interpolation.linear.apply(0.5f, 1.0f, bone.ikTargetMix));
            }
            float rimDrawSize = rimSize;
            if (useSdf) {
                this.sdfShader.drawRim(this.lineRenderer, bone.getWorldX() - rimSize / 2.0f, bone.getWorldY() - rimSize / 2.0f, rimDrawSize, pixelWorldSize);
            } else {
                Drawable rimDrawable = this.editorRim50Drawable;
                if (rimScreenSize < 7.5f) {
                    rimDrawable = this.editorRim15Drawable;
                } else if (rimScreenSize < 12.5f) {
                    rimDrawable = this.editorRim25Drawable;
                }
                rimDrawable.draw(this.lineRenderer, bone.getWorldX() - rimSize / 2.0f, bone.getWorldY() - rimSize / 2.0f, rimDrawSize, rimDrawSize);
            }
        } else {
            if (this.sdfShader != null) {
                this.sdfShader.end(this.lineRenderer);
            }
            this.resolveBoneColors(bone, showAllBones, showSelection);
            float fadeFactor = !showAllBones ? EditorGlobals.getViewportFade() : 1.0f;
            fadeFactor *= Interpolation.linear.apply(0.5f, 1.0f, bone.ikTargetMix);
            if (bone.targetingIkConstraints.notEmpty()) {
                this.lineRenderer.setColor(EditorGlobals.tempColorMain.set(this.boneColor).mul(fadeFactor));
            } else {
                this.lineRenderer.setColor(this.boneColor);
            }
            BoneIconRegions boneIcon = this.iconMap.get(bone.iconName);
            if (boneIcon == null) {
                throw new RuntimeException("Missing bone icons: " + bone.iconName);
            }
            TextureRegion smallRegion = boneIcon.smallRegion;
            float smallMaxDim = Math.max(smallRegion.getRegionWidth(), smallRegion.getRegionHeight());
            TextureRegion largeRegion = boneIcon.largeRegion;
            float largeMaxDim = Math.max(largeRegion.getRegionWidth(), largeRegion.getRegionHeight());
            float drawWidth = boneIcon.iconSize * 2.75f * EditorGlobals.advancedPrefs.getBoneScaleFactor();
            float screenSize = drawWidth / zoomScale;
            TextureRegion iconRegion = screenSize <= smallMaxDim ? boneIcon.smallRegion : boneIcon.largeRegion;
            if (screenSize >= largeMaxDim) {
                drawWidth = largeMaxDim * zoomScale;
            }
            float drawHeight = drawWidth * iconRegion.getRegionHeight() / iconRegion.getRegionWidth();
            float drawX = bone.getWorldX() - drawWidth / 2.0f;
            float drawY = bone.getWorldY() - drawHeight + drawHeight / 2.0f;
            this.lineRenderer.draw(iconRegion, drawX, drawY, drawWidth / 2.0f, drawHeight / 2.0f, drawWidth, drawHeight, 1.0f, 1.0f, bone.getWorldRotationX());
        }
    }
}

