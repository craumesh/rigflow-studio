package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.AttachmentModelSource;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.toolbar.ToolbarRowGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

public final class MetricsPanel extends Container {
    private ToolbarRowGroup tablesGroup;
    private Label bonesLabel;
    private Label boneTransformsLabel;
    private Label slotsLabel;
    private Label totalAttachmentsLabel;
    private Label visibleAttachmentsLabel;
    private Label verticesLabel;
    private Label vertexTransformsLabel;
    private Label trianglesLabel;
    private Label areaLabel;
    private Label constraintsLabel;
    private Label timelinesLabel;
    private Label keysLabel;
    private Label deformKeysLabel;
    private Label clippingLabel;
    private Label clippedLabel;
    private int vertexCount = 0;
    private int vertexTransformCount = 0;
    private int boneTransformCount = 0;
    private int triangleCount = 0;
    private float totalArea = 0.0f;
    private int totalAttachmentCount = 0;
    private int visibleAttachmentCount = 0;

    public MetricsPanel() {
        Drawable dividerDrawable = EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER);
        Drawable cardDrawable = EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD);
        com.badlogic.gdx.graphics.Color keyColor = UiTheme.current().textSecondary;
        this.bonesLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.boneTransformsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.slotsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.totalAttachmentsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.visibleAttachmentsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.verticesLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.vertexTransformsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.trianglesLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.areaLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.constraintsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.timelinesLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.keysLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.deformKeysLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.clippingLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        this.clippedLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MONO);
        Table skeletonsTable = new Table(EditorGlobals.skin);
        skeletonsTable.setBackground(cardDrawable);
        skeletonsTable.pad(10.0f, 12.0f, 10.0f, 12.0f);
        skeletonsTable.columnDefaults(0).right().spaceRight(6.0f).padLeft(2.0f);
        skeletonsTable.columnDefaults(1).left().padRight(2.0f).minWidth(EditorGlobals.scaleCeil(80.0f));
        skeletonsTable.add(EditorGlobals.localize("Skeletons"), "default", EditorUi.headerColor).left().colspan(2).padLeft(0.0f).padBottom(4.0f).row();
        skeletonsTable.add(new ImageWidget(dividerDrawable)).height(1.0f).fillX().expandX().colspan(2).padBottom(4.0f).row();
        skeletonsTable.add(EditorGlobals.localize("Bones:"), "default", keyColor);
        skeletonsTable.add(this.bonesLabel).row();
        skeletonsTable.add(EditorGlobals.localize("Bone transforms:"), "default", keyColor);
        skeletonsTable.add(this.boneTransformsLabel).row();
        skeletonsTable.add(EditorGlobals.localize("Constraints:"), "default", keyColor);
        skeletonsTable.add(this.constraintsLabel).row();
        skeletonsTable.add(EditorGlobals.localize("Slots:"), "default", keyColor);
        skeletonsTable.add(this.slotsLabel).row();
        Table attachmentsTable = new Table(EditorGlobals.skin);
        attachmentsTable.setBackground(cardDrawable);
        attachmentsTable.pad(10.0f, 12.0f, 10.0f, 12.0f);
        attachmentsTable.columnDefaults(0).right().spaceRight(6.0f).padLeft(2.0f);
        attachmentsTable.columnDefaults(1).left().padRight(2.0f).minWidth(EditorGlobals.scaleCeil(80.0f));
        attachmentsTable.add(EditorGlobals.localize("Attachments"), "default", EditorUi.headerColor).left().colspan(2).padLeft(0.0f).padBottom(4.0f).row();
        attachmentsTable.add(new ImageWidget(dividerDrawable)).height(1.0f).fillX().colspan(2).padBottom(4.0f).row();
        attachmentsTable.add(EditorGlobals.localize("Total:"), "default", keyColor);
        attachmentsTable.add(this.totalAttachmentsLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Visible:"), "default", keyColor);
        attachmentsTable.add(this.visibleAttachmentsLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Vertices:"), "default", keyColor);
        attachmentsTable.add(this.verticesLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Vertex transforms:"), "default", keyColor);
        attachmentsTable.add(this.vertexTransformsLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Triangles:"), "default", keyColor);
        attachmentsTable.add(this.trianglesLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Area (sq px):"), "default", keyColor);
        attachmentsTable.add(this.areaLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Clipping polygons:"), "default", keyColor);
        attachmentsTable.add(this.clippingLabel).row();
        attachmentsTable.add(EditorGlobals.localize("Clipped triangles:"), "default", keyColor);
        attachmentsTable.add(this.clippedLabel).row();
        Table animationTable = new Table(EditorGlobals.skin);
        animationTable.setBackground(cardDrawable);
        animationTable.pad(10.0f, 12.0f, 10.0f, 12.0f);
        animationTable.columnDefaults(0).right().spaceRight(6.0f).padLeft(2.0f);
        animationTable.columnDefaults(1).left().padRight(2.0f).minWidth(EditorGlobals.scaleCeil(80.0f));
        animationTable.add(EditorGlobals.localize("Animation"), "default", EditorUi.headerColor).left().colspan(2).padLeft(0.0f).padBottom(4.0f).row();
        animationTable.add(new ImageWidget(dividerDrawable)).height(1.0f).fillX().colspan(2).padBottom(4.0f).row();
        animationTable.add(EditorGlobals.localize("Timelines:"), "default", keyColor);
        animationTable.add(this.timelinesLabel).row();
        animationTable.add(EditorGlobals.localize("Keys:"), "default", keyColor);
        animationTable.add(this.keysLabel).row();
        animationTable.add(EditorGlobals.localize("Deform vertices:"), "default", keyColor);
        animationTable.add(this.deformKeysLabel).row();
        float spacing = 4.0f;
        ToolbarRowGroup flowGroup = new ToolbarRowGroup();
        flowGroup.padBottom = spacing;
        flowGroup.padRight = spacing = 5.0f;
        flowGroup.align |= Align.top;
        flowGroup.align &= ~Align.bottom;
        flowGroup.rowAlign |= Align.top;
        flowGroup.rowAlign &= ~Align.bottom;
        flowGroup.space = spacing = 10.0f;
        flowGroup.wrap = true;
        flowGroup.wrapSpace = spacing = 5.0f;
        int alignFlags;
        flowGroup.align = alignFlags = Align.top;
        this.tablesGroup = flowGroup;
        this.tablesGroup.addActor(skeletonsTable);
        this.tablesGroup.addActor(attachmentsTable);
        this.tablesGroup.addActor(animationTable);
        EditorScrollPane editorScrollPane = new EditorScrollPane(this.tablesGroup);
        editorScrollPane.showFadeEdges = false;
        Container container = new Container(editorScrollPane);
        container.setBackground((Drawable)null);
        container.pad(0.0f).fill();
        this.setActor(container);
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent")).fill().pad(8.0f);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        for (Group group = this.getParent(); group != null; group = group.getParent()) {
            if (group.isVisible()) continue;
            return;
        }
        int boneCount = 0;
        int activeBoneCount = 0;
        int slotCount = 0;
        int activeSlotCount = 0;
        int constraintCount = 0;
        int activeConstraintCount = 0;
        int timelineCount = 0;
        int keyCount = 0;
        int deformVertexCount = 0;
        this.totalAttachmentCount = 0;
        this.visibleAttachmentCount = 0;
        this.vertexCount = 0;
        this.vertexTransformCount = 0;
        this.triangleCount = 0;
        this.totalArea = 0.0f;
        Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
        int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            Object selectedItem = selectedItems[j];
            if (!(selectedItem instanceof AttachmentModel)) continue;
            this.addAttachmentMetrics((AttachmentModel)selectedItem);
        }
        int selectedVisible = this.visibleAttachmentCount;
        int selectedVertices = this.vertexCount;
        int selectedVertexTransforms = this.vertexTransformCount;
        int selectedTriangles = this.triangleCount;
        float selectedArea = this.totalArea;
        this.totalAttachmentCount = 0;
        this.visibleAttachmentCount = 0;
        this.vertexCount = 0;
        this.vertexTransformCount = 0;
        this.triangleCount = 0;
        this.totalArea = 0.0f;
        this.boneTransformCount = 0;
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getSelectedOrVisibleSkeletons();
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = skeletons.get(j);
            if (!skeletonModel.exportEnabled) continue;
            boneCount += skeletonModel.bones.size;
            for (BoneModel bone : skeletonModel.bones) {
                if (!bone.active) continue;
                ++activeBoneCount;
            }
            slotCount += skeletonModel.slots.size;
            for (SlotModel slot : skeletonModel.slots) {
                if (!slot.bone.active) continue;
                ++activeSlotCount;
            }
            constraintCount += skeletonModel.constraints.size;
            for (ConstraintModel constraint : skeletonModel.constraints) {
                if (!constraint.active) continue;
                ++activeConstraintCount;
            }
            this.totalAttachmentCount += skeletonModel.attachments.size;
            this.boneTransformCount += skeletonModel.boneUpdateCount;
            int skeletonSlotCount = skeletonModel.slots.size;
            for (int k = 0; k < skeletonSlotCount; ++k) {
                SlotModel slotModel = skeletonModel.slots.get(k);
                if (!slotModel.bone.active) continue;
                AttachmentModelSource current = (AttachmentModelSource)slotModel.runtimeSlot.attachment;
                if (current == null) continue;
                this.addAttachmentMetrics(current.getAttachmentModel());
            }
        }
        if (EditorGlobals.editor.animateMode) {
            Array<AnimationModel> animations = EditorGlobals.editor.getSelectedAnimationsOfAnimatedSkeletons();
            int animationCount = animations.size;
            for (int animationIndex = 0; animationIndex < animationCount; ++animationIndex) {
                AnimationModel animation = animations.get(animationIndex);
                if (!animation.exportEnabled) continue;
                int groupCount = animation.timelineGroups.size;
                for (int groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
                    TimelineGroupModel timelineGroupModel = animation.timelineGroups.get(groupIndex);
                    if (timelineGroupModel.bone != null && !timelineGroupModel.bone.active) continue;
                    int groupTimelineCount = timelineGroupModel.timelines.size;
                    for (int j = 0; j < groupTimelineCount; ++j) {
                        TimelineModel timelineModel = timelineGroupModel.timelines.get(j);
                        if (timelineModel.ikConstraint != null && !timelineModel.ikConstraint.active || timelineModel.transformConstraint != null && !timelineModel.transformConstraint.active || timelineModel.pathConstraint != null && !timelineModel.pathConstraint.active) continue;
                        ++timelineCount;
                        keyCount += timelineModel.keys.size;
                        if (timelineModel.targetAttachment == null) continue;
                        deformVertexCount += this.countVertexTransforms(timelineModel.targetAttachment) * timelineModel.keys.size;
                    }
                }
            }
        }
        this.setCountText(this.bonesLabel, activeBoneCount, boneCount);
        this.boneTransformsLabel.setText(EditorGlobals.formatThousands(this.boneTransformCount));
        this.setCountText(this.slotsLabel, activeSlotCount, slotCount);
        this.setCountText(this.constraintsLabel, activeConstraintCount, constraintCount);
        this.timelinesLabel.setText(EditorGlobals.formatThousands(timelineCount));
        this.keysLabel.setText(EditorGlobals.formatThousands(keyCount));
        this.deformKeysLabel.setText(EditorGlobals.formatThousands(deformVertexCount));
        this.setCountText(this.totalAttachmentsLabel, 0, this.totalAttachmentCount);
        this.setCountText(this.visibleAttachmentsLabel, selectedVisible, this.visibleAttachmentCount);
        this.setCountText(this.verticesLabel, selectedVertices, this.vertexCount);
        this.setCountText(this.vertexTransformsLabel, selectedVertexTransforms, this.vertexTransformCount);
        this.setCountText(this.trianglesLabel, selectedTriangles, this.triangleCount);
        this.setCountText(this.areaLabel, (int)Math.round(Math.sqrt(selectedArea)), (int)Math.round(Math.sqrt(this.totalArea)));
        this.setCountText(this.clippingLabel, 0, EditorGlobals.viewport.clippingStats.clippingCount);
        this.setCountText(this.clippedLabel, 0, EditorGlobals.viewport.clippingStats.clippedTrianglesCount);
    }

    private void setCountText(Label label, int selectedCount, int totalCount) {
        if (selectedCount == 0 || selectedCount == totalCount) {
            label.setText(EditorGlobals.formatThousands(totalCount));
        } else {
            label.setText(EditorGlobals.formatThousands(selectedCount) + " / " + EditorGlobals.formatThousands(totalCount));
        }
    }

    private void countPathVertexTransforms(PathAttachmentModel path, PathConstraintModel pathConstraint) {
        if (pathConstraint.getRotateMix() == 0.0f && pathConstraint.getTranslateMix() == 0.0f) {
            return;
        }
        if (!path.constantSpeed) {
            this.vertexTransformCount += 4 * pathConstraint.bones.size;
            return;
        }
        boolean isOpen = !path.closed;
        int lastIndex = path.weights.weights.size - 1;
        for (int j = 0; j <= lastIndex; ++j) {
            if (isOpen && (j == 0 || j == lastIndex)) continue;
            WeightedVertexData vertexSelectionHelper = path.weights.weights.get(j);
            int weightCount = vertexSelectionHelper.floatItems.size;
            for (int k = 0; k < weightCount; ++k) {
                if (vertexSelectionHelper.floatItems.get(k) == 0.0f) continue;
                ++this.vertexTransformCount;
            }
        }
    }

    private void addAttachmentMetrics(AttachmentModel attachment) {
        if (!attachment.exportEnabled) {
            return;
        }
        if (attachment.isSkinPlaceholder()) {
            attachment = ((SkinPlaceholderModel)attachment).getSkinAttachment();
        }
        if (attachment instanceof RegionAttachmentModel) {
            ++this.visibleAttachmentCount;
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)attachment;
            this.vertexCount += 4;
            this.vertexTransformCount += 4;
            this.triangleCount += 2;
            float[] offsets = regionAttachmentModel.worldVertices;
            this.totalArea += PolygonTriangulator.triangleArea(offsets[0], offsets[1], offsets[2], offsets[3], offsets[4], offsets[5]);
            this.totalArea += PolygonTriangulator.triangleArea(offsets[2], offsets[3], offsets[4], offsets[5], offsets[6], offsets[7]);
        } else if (attachment instanceof PointAttachmentModel) {
            ++this.visibleAttachmentCount;
            ++this.vertexCount;
            ++this.vertexTransformCount;
        } else if (attachment instanceof VertexAttachmentModel) {
            ++this.visibleAttachmentCount;
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
            FloatArray vertices = vertexAttachmentModel.vertices;
            this.vertexCount += vertices.size / 2;
            if (vertexAttachmentModel instanceof PathAttachmentModel) {
                PathAttachmentModel path = (PathAttachmentModel)vertexAttachmentModel;
                if (!path.closed) {
                    this.vertexCount -= 2;
                }
                Array<PathConstraintModel> pathConstraints = vertexAttachmentModel.getActiveSkeleton().pathConstraints;
                int constraintCount = pathConstraints.size;
                for (int j = 0; j < constraintCount; ++j) {
                    PathConstraintModel pathConstraint = pathConstraints.get(j);
                    if (!pathConstraint.active || pathConstraint.targetSlot != vertexAttachmentModel.slot) continue;
                    this.countPathVertexTransforms(path, pathConstraint);
                }
                return;
            }
            this.vertexTransformCount += this.countVertexTransforms(vertexAttachmentModel);
            if (vertexAttachmentModel instanceof MeshAttachmentModel) {
                MeshAttachmentModel mesh = (MeshAttachmentModel)vertexAttachmentModel;
                this.triangleCount += mesh.triangles.size / 3;
                int indexCount = mesh.triangles.size;
                for (int j = 0; j < indexCount; j += 3) {
                    int indexA = mesh.triangles.get(j) << 1;
                    int indexB = mesh.triangles.get(j + 1) << 1;
                    int indexC = mesh.triangles.get(j + 2) << 1;
                    this.totalArea += PolygonTriangulator.triangleArea(vertices.get(indexA), vertices.get(indexA + 1), vertices.get(indexB), vertices.get(indexB + 1), vertices.get(indexC), vertices.get(indexC + 1));
                }
            }
        }
    }

    private int countVertexTransforms(VertexAttachmentModel vertexAttachmentModel) {
        int count = 0;
        int lastIndex = vertexAttachmentModel.weights.weights.size - 1;
        for (int j = 0; j <= lastIndex; ++j) {
            WeightedVertexData vertexSelectionHelper = vertexAttachmentModel.weights.weights.get(j);
            int weightCount = vertexSelectionHelper.floatItems.size;
            for (int k = 0; k < weightCount; ++k) {
                if (vertexSelectionHelper.floatItems.get(k) == 0.0f) continue;
                ++count;
            }
        }
        return count;
    }
}

