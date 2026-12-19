package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ImmediateModeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BooleanArray;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.CubicBezierStepper;
import com.ownProject.rigflow.editor.geometry.EdgeLineThickness;
import com.ownProject.rigflow.editor.mesh.MeshCreateSelectionBox;
import com.ownProject.rigflow.editor.mesh.MeshDeleteSelectionBox;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.MeshEditSelectionBox;
import com.ownProject.rigflow.editor.mesh.MeshVertexSelectionBox;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.mesh.weights.PathDeleteVertexSelectionBox;
import com.ownProject.rigflow.editor.mesh.weights.WeightsPanel;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.path.PathCreateSelectionBox;
import com.ownProject.rigflow.editor.path.PolygonCreateSelectionBox;
import com.ownProject.rigflow.editor.path.PolygonDeleteVertexSelectionBox;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.tool.TranslateSelectionBox;
import com.ownProject.rigflow.editor.tool.mode.BindMeshBonesMode;

public abstract class ViewportToolRenderer {
    private static Color hullEdgeBaseColor = new Color(0x00FFFFDD);
    private static Color hullEdgeDimBaseColor = new Color(0x00FFFFAA);
    private static Color innerEdgeBrightColor = new Color(0xFFA800FF);
    private static Color innerEdgeNormalColor = new Color(0xFFA800D2);
    private static Color innerEdgeDimColor = new Color(0xFFA80099);
    private static Color unselectedVertexBaseColor = new Color(0xDBDBDBBB);
    private static Color triangleEdgeBaseColor = new Color(0xC7C7C7CC);
    private static Color deleteHighlightBaseColor = new Color(0xD01515FF);
    private static Color createHighlightBaseColor = new Color(0x15D015FF);
    private static Color unselectedVertexColor = unselectedVertexBaseColor;
    private static Color weightsUnselectedVertexColor = new Color(0xDBDBDB66);
    private static Color defaultVertexColor = Color.CYAN;
    private static Color weightsDefaultVertexColor = new Color(0.0f, 1.0f, 1.0f, 0.4f);
    private static Color selectedVertexColor = Color.CYAN;
    private static Color hoveredVertexColor = Color.WHITE;
    private static Color deformedVertexColor = new Color(0xFF7BFFFF);
    private static Color deleteVertexColor = deleteHighlightBaseColor;
    private static Color createVertexColor = createHighlightBaseColor;
    private static Color dimHullEdgeColor = hullEdgeDimBaseColor;
    private static Color normalHullEdgeColor = hullEdgeBaseColor;
    private static Color selectedHullEdgeColor = Color.CYAN;
    private static Color activeHullEdgeColor = Color.CYAN;
    private static Color dimInnerEdgeColor = innerEdgeDimColor;
    private static Color editModeInnerEdgeColor = innerEdgeBrightColor;
    private static Color normalInnerEdgeColor = innerEdgeNormalColor;
    private static Color selectedInnerEdgeColor = innerEdgeBrightColor;
    private static Color activeInnerEdgeColor = innerEdgeBrightColor;
    private static Color hoveredEdgeColor = Color.WHITE;
    static final Color deleteEdgeColor = deleteHighlightBaseColor;
    private static Color createHoveredEdgeColor = Color.WHITE;
    private static Color triangleEdgeColor = triangleEdgeBaseColor;
    private static Color dimPolygonTint = new Color(1.0f, 1.0f, 1.0f, 0.7f);
    private static Color hoveredPolygonTint = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    private static Color polygonFillTint = new Color(1.0f, 1.0f, 1.0f, 0.1f);
    private static Color selectedPolygonFillTint = new Color(1.0f, 1.0f, 1.0f, 0.2f);
    static final Color dimHandleLineColor = new Color(0.78f, 0.78f, 0.78f, 0.65f);
    static final Color normalHandleLineColor = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    static final Color selectedHandleLineColor = Color.CYAN;
    public OrthographicCamera orthographicCamera;
    private ShapeRenderer shapeRenderer;
    public LineRenderer lineRenderer;
    private final FloatArray vertexColorBits = new FloatArray();
    private Vector2 tempVertexA = new Vector2();
    private Vector2 tempVertexB = new Vector2();
    private Vector2 tempVertexC = new Vector2();
    private TextureRegion editorVertexRoundRegion;
    private TextureRegion editorVertexRoundSelectedRegion;
    private TextureRegion editorVertexLinkedRegion;
    private TextureRegion editorVertexLinkedSelectedRegion;
    private TextureRegion editorVertexSquareRegion;
    private TextureRegion editorVertexSquareSelectedRegion;
    private TextureRegion editorVertexTriangleRegion;
    private TextureRegion editorVertexTriangleSelectedRegion;
    public VertexAttachmentModel vertexAttachmentModel;
    public boolean forceSelected;
    private final BooleanArray pieDrawnFlags = new BooleanArray();

    public ViewportToolRenderer() {
        this.lineRenderer = EditorGlobals.viewport.lineRenderer;
        this.shapeRenderer = EditorGlobals.viewport.shapeRenderer;
        this.orthographicCamera = EditorGlobals.viewport.camera;
        this.editorVertexRoundRegion = EditorGlobals.skin.getRegion("editor/vertex-round");
        this.editorVertexRoundSelectedRegion = EditorGlobals.skin.getRegion("editor/vertex-round-selected");
        this.editorVertexSquareRegion = EditorGlobals.skin.getRegion("editor/vertex-square");
        this.editorVertexSquareSelectedRegion = EditorGlobals.skin.getRegion("editor/vertex-square-selected");
        this.editorVertexTriangleRegion = EditorGlobals.skin.getRegion("editor/vertex-triangle");
        this.editorVertexTriangleSelectedRegion = EditorGlobals.skin.getRegion("editor/vertex-triangle-selected");
        this.editorVertexLinkedRegion = EditorGlobals.skin.getRegion("editor/vertex-linked");
        this.editorVertexLinkedSelectedRegion = EditorGlobals.skin.getRegion("editor/vertex-linked-selected");
    }

    protected final void drawEdgeLine(float x1, float y1, float x2, float y2, Color color, int thickness, boolean dashed) {
        float thinWidth = 2.0f;
        float defaultWidth = 2.3f;
        float mediumWidth = 3.75f;
        float clippingWidth = 3.5f;
        float pathWidth = 3.5f;
        float cameraZoom = EditorGlobals.viewport.camera.zoom;
        float lineWidth;
        switch (thickness) {
            case EdgeLineThickness.THIN:
                lineWidth = EditorGlobals.lerpViewportFade(1.8f, thinWidth);
                break;
            case EdgeLineThickness.THICK:
                lineWidth = EditorGlobals.lerpViewportFade(2.0f, mediumWidth);
                break;
            case EdgeLineThickness.MEDIUM_THICK:
                lineWidth = EditorGlobals.lerpViewportFade(2.0f, clippingWidth);
                break;
            case EdgeLineThickness.SOLID_THICK:
                lineWidth = pathWidth;
                break;
            default:
                lineWidth = EditorGlobals.lerpViewportFade(1.8f, defaultWidth);
        }
        this.lineRenderer.setColor(color);
        this.lineRenderer.drawLine(x1, y1, x2, y2, lineWidth, dashed);
    }

    protected void drawHandles() {
    }

    public void draw(boolean isHullOverlay) {
        SelectionBox activeTool = EditorGlobals.editor.selectionMgr.selectionBox;
        MeshCreateSelectionBox meshCreateTool = activeTool instanceof MeshCreateSelectionBox ? (MeshCreateSelectionBox)activeTool : null;
        WeightsSelectionTool weightsTool = activeTool instanceof WeightsSelectionTool ? (WeightsSelectionTool)activeTool : null;
        if (weightsTool == null && EditorGlobals.editor.selectionMgr instanceof EditorActionManager) {
            SelectionBox currentTool = ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool;
            weightsTool = currentTool instanceof WeightsSelectionTool ? (WeightsSelectionTool)currentTool : null;
        }
        int activeCreateEdgeIndex = this.vertexAttachmentModel == activeTool.activeTarget && meshCreateTool != null ? meshCreateTool.edgeIndex : -1;
        boolean isEdgeInsertTool = meshCreateTool != null && meshCreateTool.getClass() == MeshCreateSelectionBox.class || activeTool.getClass() == PolygonCreateSelectionBox.class || activeTool.getClass() == PathCreateSelectionBox.class;
        boolean isClippingAttachment = this.vertexAttachmentModel instanceof ClippingAttachmentModel;
        boolean isPolygonAttachment = this.vertexAttachmentModel instanceof BoundingBoxAttachmentModel || isClippingAttachment;
        PathAttachmentModel path = this.vertexAttachmentModel instanceof PathAttachmentModel ? (PathAttachmentModel)this.vertexAttachmentModel : null;
        boolean isAttachmentSelected = this.forceSelected || EditorGlobals.editor.isSelected(this.vertexAttachmentModel);
        boolean noVerticesSelected = EditorGlobals.editor.selectionMgr.selectedVertices.isEmpty();
        boolean isHandleBroken = path != null && (EditorGlobals.isShiftDown() || EditorGlobals.isAltDown() || activeTool instanceof TransformSelectionBox && ((TransformSelectionBox)activeTool).hasCustomOrigin);
        Object hoveredTreeItem = EditorGlobals.tree.getOverItem();
        boolean isAttachmentHovered = activeTool.hoveredTarget == this.vertexAttachmentModel || hoveredTreeItem == this.vertexAttachmentModel || hoveredTreeItem == this.vertexAttachmentModel.slot;
        boolean notEditingDeformed = MeshEditMode.meshEditDialog.isNotEditingDeformed();
        boolean isMeshEditMode = !EditorGlobals.viewport.isSecondaryViewport && EditorGlobals.editor.selectionMgr instanceof MeshEditMode;
        if (isMeshEditMode && !isAttachmentSelected && notEditingDeformed) {
            return;
        }
        boolean isWeightOverlayActive = weightsTool != null && this.vertexAttachmentModel.weighted && EditorGlobals.ui.weightsPanel.isOverlayEnabled();
        MeshAttachmentModel meshAttachment = this.vertexAttachmentModel instanceof MeshAttachmentModel ? (MeshAttachmentModel)this.vertexAttachmentModel : null;
        boolean isLinkedMesh = false;
        if (meshAttachment != null) {
            if (meshAttachment.isLinkedMesh()) {
                if (!EditorGlobals.editor.animateMode || meshAttachment.inheritDeform) {
                    isLinkedMesh = true;
                }
            } else if (meshAttachment.linkedMeshes.notEmpty()) {
                isLinkedMesh = true;
            }
        }
        boolean isHoveringDeletable = false;
        int deletableVertexIndex = -1;
        int deletableEdgeIndex = -1;
        MeshVertexSelectionBox deleteTool = null;
        if (this.vertexAttachmentModel == activeTool.activeTarget) {
            if (activeTool instanceof MeshDeleteSelectionBox) {
                MeshDeleteSelectionBox meshDeleteTool = (MeshDeleteSelectionBox)activeTool;
                deletableVertexIndex = meshDeleteTool.deletableVertex;
                deletableEdgeIndex = meshDeleteTool.deletableEdge;
                isHoveringDeletable = meshDeleteTool.isHoveringSelection();
                deleteTool = meshDeleteTool;
            } else if (activeTool instanceof PolygonDeleteVertexSelectionBox) {
                PolygonDeleteVertexSelectionBox pathDeleteTool = (PolygonDeleteVertexSelectionBox)activeTool;
                deletableVertexIndex = pathDeleteTool.deleteVertexIndex;
                isHoveringDeletable = pathDeleteTool.canDeleteSelection();
                deleteTool = pathDeleteTool;
            } else if (activeTool instanceof PathDeleteVertexSelectionBox) {
                PathDeleteVertexSelectionBox weightsDeleteTool = (PathDeleteVertexSelectionBox)activeTool;
                deletableVertexIndex = weightsDeleteTool.deleteVertexIndex;
                isHoveringDeletable = weightsDeleteTool.canDeleteSelection();
                deleteTool = weightsDeleteTool;
            }
        }
        MeshEditSelectionBox editSelectionBox = activeTool instanceof MeshEditSelectionBox ? (MeshEditSelectionBox)activeTool : null;
        if (editSelectionBox == null && isMeshEditMode) {
            SelectionBox savedSelectionBox = ((MeshEditMode)EditorGlobals.editor.selectionMgr).savedSelectionBox;
            if (savedSelectionBox instanceof MeshEditSelectionBox) {
                editSelectionBox = (MeshEditSelectionBox)savedSelectionBox;
                editSelectionBox.canAddVertex = false;
                editSelectionBox.canCloseHull = false;
            }
        }
        LineRenderer lineBatch = EditorGlobals.viewport.lineRenderer;
        float cameraZoom = EditorGlobals.viewport.camera.zoom;
        FloatArray vertices = this.vertexAttachmentModel.vertices;
        if (isPolygonAttachment && this.vertexAttachmentModel.worldVertices.size >= 6) {
            VertexAttachmentModel polygonAttachment = this.vertexAttachmentModel;
            boolean isClipping = polygonAttachment instanceof ClippingAttachmentModel;
            if (!isClipping || EditorGlobals.prefs.showOthers) {
                Color polygonTint = EditorGlobals.tempColor(polygonAttachment.color);
                if (isClipping) {
                    polygonTint.mul(polygonFillTint);
                } else if (EditorGlobals.editor.isSelected(polygonAttachment)) {
                    polygonTint.mul(selectedPolygonFillTint);
                } else {
                    polygonTint.mul(polygonAttachment == EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget ? selectedPolygonFillTint : polygonFillTint);
                }
                Skeleton runtimeSkeleton = polygonAttachment.getActiveSkeleton().runtimeSkeleton;
                polygonTint.mul(runtimeSkeleton.color);
                ViewportToolRenderer.drawFilledPolygon(this.shapeRenderer, polygonAttachment.worldVertices, polygonTint, isClipping ? 517 : 514);
                Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
            }
        }
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        lineBatch.begin();
        if (isMeshEditMode && MeshEditMode.meshEditDialog.meshEditToolbar.trianglesCheckBox.isChecked() && meshAttachment != null && editSelectionBox == null) {
            lineBatch.setColor(EditorGlobals.tempColorWithAlpha(triangleEdgeColor, EditorGlobals.lerpViewportFade(0.77f, 1.0f)).premultiplyAlpha());
            IntArray triangleEdges = meshAttachment.getTriangleEdges();
            int triangleEdgeCount = triangleEdges.size;
            for (int triIdx = 0; triIdx < triangleEdgeCount; triIdx += 2) {
                Vector2 triStartPos = this.getVertexPositionA(triangleEdges.get(triIdx));
                Vector2 triEndPos = this.getVertexPositionB(triangleEdges.get(triIdx + 1));
                lineBatch.drawLine(triStartPos, triEndPos, 1.75f, true);
            }
        }
        boolean showTranslateLines = !EditorGlobals.viewport.isSecondaryViewport && activeTool instanceof TranslateSelectionBox && !notEditingDeformed && activeTool.isDragging;
        if (showTranslateLines) {
            Color translateLineColor = EditorGlobals.tempColor(triangleEdgeBaseColor).premultiplyAlpha();
            Array<Vector2> translateSegments = ((TranslateSelectionBox)activeTool).snapBoundaryLines;
            int segmentCount = translateSegments.size;
            for (int j = 0; j < segmentCount; j += 2) {
                Vector2 segStart = translateSegments.get(j);
                Vector2 segEnd = translateSegments.get(j + 1);
                this.drawEdgeLine(segStart.x, segStart.y, segEnd.x, segEnd.y, translateLineColor, EdgeLineThickness.SOLID_THICK, false);
            }
        }
        boolean drawEdges = true;
        if (isHullOverlay && !meshAttachment.showHull) {
            drawEdges = false;
        }
        if (drawEdges) {
            int edgeCount = this.vertexAttachmentModel.edges.size;
            for (int edgeIdx = 0; edgeIdx < edgeCount; edgeIdx += 2) {
                int startVertexIndex = this.vertexAttachmentModel.edges.get(edgeIdx);
                int endVertexIndex = this.vertexAttachmentModel.edges.get(edgeIdx + 1);
                int startAnchorIndex = 0;
                int endAnchorIndex = 0;
                VertexSelection startVertexState = null;
                VertexSelection endVertexState = null;
                boolean endSelected;
                boolean startSelected;
                if (path == null) {
                    startVertexState = this.findSelectedVertex(startVertexIndex);
                    endVertexState = this.findSelectedVertex(endVertexIndex);
                    startSelected = startVertexState != null;
                    endSelected = endVertexState != null;
                } else {
                    startAnchorIndex = startVertexIndex - startVertexIndex % 6 + 2;
                    startSelected = this.isVertexSelected(startAnchorIndex) || this.isVertexSelected(startAnchorIndex + 2) || !isHandleBroken && this.isVertexSelected(startAnchorIndex - 2);
                    endAnchorIndex = endVertexIndex - endVertexIndex % 6 + 2;
                    endSelected = this.isVertexSelected(endAnchorIndex) || this.isVertexSelected(endAnchorIndex - 2) || !isHandleBroken && this.isVertexSelected(endAnchorIndex + 2);
                }
                boolean isHullEdge = this.vertexAttachmentModel.isHullEdge(edgeIdx);
                int edgeThickness = path != null ? EdgeLineThickness.SOLID_THICK : EdgeLineThickness.THICK;
                float edgeFadeMin = isMeshEditMode ? 0.77f : 0.45f;
                Color edgeColor;
                if (edgeIdx == activeCreateEdgeIndex) {
                    edgeColor = isHullEdge ? activeHullEdgeColor : activeInnerEdgeColor;
                } else if (edgeIdx == deletableEdgeIndex) {
                    edgeColor = deleteEdgeColor;
                } else if (startVertexIndex == deletableVertexIndex || endVertexIndex == deletableVertexIndex) {
                    edgeColor = deleteEdgeColor;
                } else if (path != null && deletableVertexIndex >= startAnchorIndex - 2 && deletableVertexIndex <= startAnchorIndex + 2) {
                    edgeColor = deleteEdgeColor;
                } else if (path != null && deletableVertexIndex >= endAnchorIndex - 2 && deletableVertexIndex <= endAnchorIndex + 2) {
                    edgeColor = deleteEdgeColor;
                } else if (isHoveringDeletable && (startSelected || endSelected)) {
                    edgeColor = deleteEdgeColor;
                } else if (weightsTool == null && startSelected && endSelected) {
                    if (EditorGlobals.viewport.hideSelection) continue;
                    edgeFadeMin = 0.8f;
                    if (isPolygonAttachment) {
                        edgeColor = this.vertexAttachmentModel.color;
                    } else if (path != null) {
                        edgeColor = path.color;
                    } else {
                        edgeColor = isHullEdge ? selectedHullEdgeColor : selectedInnerEdgeColor;
                        if (startVertexState.weight < 1.0f || endVertexState.weight < 1.0f) {
                            edgeThickness = EdgeLineThickness.NORMAL;
                            edgeFadeMin = 0.45f;
                        }
                    }
                } else if (deletableEdgeIndex == -1 && !activeTool.isDragging && activeTool.hoveredEdgeAttachment == this.vertexAttachmentModel && activeTool.hoveredEdgeIndex == edgeIdx && deleteTool == null) {
                    edgeColor = isEdgeInsertTool ? ViewportToolRenderer.createHoveredEdgeColor : hoveredEdgeColor;
                } else if (path != null && (startSelected || endSelected)) {
                    edgeColor = path.color;
                    edgeThickness = EdgeLineThickness.SOLID_THICK;
                } else {
                    if (EditorGlobals.viewport.hideSelection) continue;
                    if (noVerticesSelected) {
                        if (isPolygonAttachment) {
                            edgeThickness = EdgeLineThickness.NORMAL;
                            edgeColor = isAttachmentSelected ? this.vertexAttachmentModel.color : (isAttachmentHovered ? EditorGlobals.tempColor(this.vertexAttachmentModel.color).mul(hoveredPolygonTint) : EditorGlobals.tempColor(this.vertexAttachmentModel.color).mul(dimPolygonTint));
                        } else if (path != null) {
                            edgeColor = isAttachmentSelected ? path.color : (isAttachmentHovered ? hoveredVertexColor : EditorGlobals.tempColorWithAlpha(path.color, 0.9f));
                        } else {
                            edgeThickness = EdgeLineThickness.NORMAL;
                            edgeColor = isHullEdge ? normalHullEdgeColor : (isMeshEditMode ? editModeInnerEdgeColor : normalInnerEdgeColor);
                        }
                    } else {
                        edgeColor = isPolygonAttachment ? EditorGlobals.tempColor(this.vertexAttachmentModel.color).mul(dimPolygonTint) : (path != null ? EditorGlobals.tempColorWithAlpha(path.color, 0.7f) : (isHullEdge ? dimHullEdgeColor : (isMeshEditMode ? editModeInnerEdgeColor : dimInnerEdgeColor)));
                        edgeThickness = EdgeLineThickness.NORMAL;
                    }
                }
                edgeColor = EditorGlobals.tempColor(edgeColor);
                float projectScale = EditorGlobals.editor.project.fadeInAlpha;
                if (projectScale < 1.0f) {
                    float scaleFade = Interpolation.fade.apply(1.0f, 0.0f, projectScale);
                    projectScale = Math.max(0.0f, projectScale - 0.15f) / 0.85f;
                    edgeColor.lerp(1.0f, 1.0f, 1.0f, projectScale, scaleFade);
                }
                if (path != null) {
                    edgeColor.premultiplyAlpha();
                    this.drawCurveEdge(startVertexIndex, endVertexIndex, edgeColor, edgeThickness);
                    continue;
                }
                edgeColor = EditorGlobals.tempColor(edgeColor);
                if (isHullOverlay) {
                    edgeColor.a = 0.7f;
                    edgeThickness = EdgeLineThickness.THIN;
                } else if (isClippingAttachment) {
                    edgeThickness = EdgeLineThickness.MEDIUM_THICK;
                }
                if (isWeightOverlayActive) {
                    edgeFadeMin = 0.0f;
                }
                edgeColor.a *= EditorGlobals.lerpViewportFade(edgeFadeMin, 1.0f);
                edgeColor.premultiplyAlpha();
                Vector2 edgeStartPos = this.getVertexPositionA(startVertexIndex);
                Vector2 edgeEndPos = this.getVertexPositionB(endVertexIndex);
                this.drawEdgeLine(edgeStartPos.x, edgeStartPos.y, edgeEndPos.x, edgeEndPos.y, edgeColor, edgeThickness, false);
            }
        }
        if (editSelectionBox != null && vertices.notEmpty() && editSelectionBox.activeTarget == this.vertexAttachmentModel) {
            Color color = dimHullEdgeColor;
            if (path != null) {
                Vector2 firstAnchorPos = this.getVertexPositionB(2);
                boolean isHoveringCloseVertex = editSelectionBox.hasHoveredVertex() && editSelectionBox.isHoveredVertex(this.vertexAttachmentModel, 2);
                if (!(editSelectionBox.hasHoveredEdge() || !isHoveringCloseVertex && editSelectionBox.hasHoveredVertex())) {
                    if (path != null) {
                        color = EditorGlobals.tempColorWithAlpha(path.color, 0.9f);
                    }
                    if (editSelectionBox.canAddVertex && !isHoveringCloseVertex) {
                        Vector2 lastPathVertexPos = this.getVertexPositionA(vertices.size - 4);
                        this.drawEdgeLine(lastPathVertexPos.x, lastPathVertexPos.y, editSelectionBox.cursorPosition.x, editSelectionBox.cursorPosition.y, color, EdgeLineThickness.NORMAL, true);
                    } else if (editSelectionBox.canCloseHull) {
                        Vector2 closeHullEndPos = path != null ? this.getVertexPositionA(vertices.size - 4) : this.getVertexPositionA(vertices.size - 2);
                        this.drawEdgeLine(firstAnchorPos.x, firstAnchorPos.y, closeHullEndPos.x, closeHullEndPos.y, color, EdgeLineThickness.NORMAL, true);
                    }
                }
            } else {
                Vector2 firstVertexPos = this.getVertexPositionB(0);
                if (isPolygonAttachment) {
                    color = EditorGlobals.tempColor(this.vertexAttachmentModel.color).mul(dimPolygonTint);
                }
                if (editSelectionBox.canAddVertex && !editSelectionBox.hasHoveredEdge()) {
                    Vector2 lastMeshVertexPos = this.getVertexPositionA(vertices.size - 2);
                    this.drawEdgeLine(lastMeshVertexPos.x, lastMeshVertexPos.y, editSelectionBox.cursorPosition.x, editSelectionBox.cursorPosition.y, color, EdgeLineThickness.NORMAL, true);
                    this.drawEdgeLine(firstVertexPos.x, firstVertexPos.y, editSelectionBox.cursorPosition.x, editSelectionBox.cursorPosition.y, EditorGlobals.tempColorWithAlpha(color, 0.5f), EdgeLineThickness.NORMAL, true);
                } else {
                    Vector2 closingVertexPos = this.getVertexPositionA(vertices.size - 2);
                    this.drawEdgeLine(firstVertexPos.x, firstVertexPos.y, closingVertexPos.x, closingVertexPos.y, EditorGlobals.tempColorWithAlpha(color, 0.5f), EdgeLineThickness.NORMAL, true);
                }
            }
        }
        this.drawHandles();
        TextureRegion selectedVertexRegion = isLinkedMesh ? this.editorVertexLinkedSelectedRegion : this.editorVertexRoundSelectedRegion;
        boolean drawVertices = isAttachmentSelected || isHullOverlay;
        if (drawVertices && EditorGlobals.editor.selectionMgr instanceof BindMeshBonesMode) {
            drawVertices = false;
        }
        if (drawVertices) {
            boolean drawWeightPies = weightsTool != null && this.vertexAttachmentModel.weighted && EditorGlobals.ui.weightsPanel.piesCheckBox.isChecked();
            if (drawWeightPies) {
                boolean hasSelectedVertices = EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty();
                boolean filterSelectedBones = EditorGlobals.ui.weightsPanel.isSelectedOnly();
                ArraySelection<BoneModel> selectedBones = EditorGlobals.ui.weightsPanel.bonesList.getSelection();
                this.pieDrawnFlags.setSize(vertices.size >> 1);
                lineBatch.end();
                PieRenderer pieRenderer = EditorGlobals.viewport.pieRenderer;
                SpriteBatch spriteBatch = lineBatch;
                Matrix4 projectionMatrix = lineBatch.getProjectionMatrix();
                Matrix4 transformMatrix = spriteBatch.getTransformMatrix();
                TextureRegion pieTextureRegion = pieRenderer.editorPieSmallRegion;
                pieRenderer.begin(transformMatrix, projectionMatrix, pieTextureRegion.getTexture());
                int coordCount = vertices.size;
                for (int pieCoordIndex = 0, pieVertex = 0; pieCoordIndex < coordCount; pieCoordIndex += 2, ++pieVertex) {
                    this.pieDrawnFlags.set(pieVertex, false);
                    if (path != null && !path.closed && (pieCoordIndex == 0 || pieCoordIndex == coordCount - 2)) continue;
                    Vector2 pieVertexPos = this.getVertexPositionA(pieCoordIndex);
                    boolean vertexSelected = hasSelectedVertices && this.isVertexSelected(pieCoordIndex);
                    boolean isVertexHovered = activeTool.hoveredVertexAttachment == this.vertexAttachmentModel && activeTool.hoveredVertexIndex == pieCoordIndex && activeTool.hasHoveredVertex();
                    int boneIdx;
                    if (filterSelectedBones) {
                        if (selectedBones.items().size > 0 && !vertexSelected && !isVertexHovered) {
                            boolean skipVertexPie = true;
                            WeightedVertexData checkWeights = this.vertexAttachmentModel.weights.weights.get(pieVertex);
                            int weightCount = checkWeights.floatItems.size;
                            for (boneIdx = 0; boneIdx < weightCount; ++boneIdx) {
                                if (checkWeights.floatItems.get(boneIdx) != 0.0f && ((Selection)selectedBones).contains(this.vertexAttachmentModel.weights.bones.get(boneIdx))) {
                                    skipVertexPie = false;
                                    break;
                                }
                            }
                            if (skipVertexPie) continue;
                        }
                    }
                    this.pieDrawnFlags.set(pieVertex, true);
                    WeightedVertexData vertexWeights = this.vertexAttachmentModel.weights.weights.get(pieVertex);
                    float startAngle = 0.0f;
                    int boneWeightCount = vertexWeights.floatItems.size;
                    for (boneIdx = 0; boneIdx < boneWeightCount; ++boneIdx) {
                        BoneModel bone = this.vertexAttachmentModel.weights.bones.get(boneIdx);
                        float boneWeight = vertexWeights.floatItems.get(boneIdx);
                        if (boneWeight == 0.0f) continue;
                        Color color = WeightsPanel.boneColors[boneIdx % WeightsPanel.boneColors.length];
                        if (hasSelectedVertices && !isVertexHovered && !vertexSelected) {
                            color = EditorGlobals.tempColorWithAlpha(color, 0.5f).premultiplyAlpha();
                        }
                        int pieFlags = isLinkedMesh ? 4 : 0;
                        if (isVertexHovered || vertexSelected || EditorGlobals.ui.weightsPanel.bonesList.getSelection().contains(bone)) {
                            pieFlags |= 2;
                        }
                        if (isVertexHovered) {
                            pieFlags |= 8;
                        }
                        float sweepAngle = 360.0f * boneWeight;
                        Color sliceColor = color;
                        float endAngle = startAngle + sweepAngle;
                        float pieCenterY = pieVertexPos.y;
                        float pieCenterX = pieVertexPos.x;
                        int drawPieFlags = pieFlags;
                        TextureRegion pieRegion = (drawPieFlags & 4) == 4 ? pieRenderer.selectRegionBySize(drawPieFlags, pieRenderer.editorPieLinkedLargeRegion, pieRenderer.editorPieLinkedSmallRegion) : pieRenderer.selectRegionBySize(drawPieFlags, pieRenderer.editorPieLargeRegion, pieRenderer.editorPieSmallRegion);
                        float pieSize = pieRegion.getRegionWidth();
                        if (cameraZoom < 1.0f) {
                            pieSize *= cameraZoom;
                        }
                        float pieX = pieCenterX - pieSize / 2.0f;
                        float pieY = pieCenterY - pieSize / 2.0f;
                        float pieDiameter = pieSize;
                        pieRenderer.drawSlice(pieRegion, pieCenterX - pieSize / 2.0f, pieCenterY - pieSize / 2.0f, pieDiameter, pieDiameter, pieDiameter, endAngle, sliceColor);
                        if ((drawPieFlags & 0x10) == 16) {
                            pieRegion = pieRenderer.selectRegionBySize(drawPieFlags, pieRenderer.editorPieLargeSelectedRegion, pieRenderer.editorPieSmallSelectedRegion);
                            pieRenderer.drawSlice(pieRegion, pieX - 3.0f * cameraZoom, pieY - 3.0f * cameraZoom, pieSize + 6.0f * cameraZoom, pieSize + 6.0f * cameraZoom, pieDiameter, endAngle, Color.CYAN);
                        } else if ((drawPieFlags & 8) == 8) {
                            pieRegion = pieRenderer.selectRegionBySize(drawPieFlags, pieRenderer.editorPieLargeSelectedRegion, pieRenderer.editorPieSmallSelectedRegion);
                            pieRenderer.drawSlice(pieRegion, pieX - 3.0f * cameraZoom, pieY - 3.0f * cameraZoom, pieSize + 6.0f * cameraZoom, pieSize + 6.0f * cameraZoom, pieDiameter, endAngle, Color.WHITE);
                        }
                        startAngle += sweepAngle;
                    }
                }
                pieRenderer.end();
                lineBatch.begin();
            }
            lineBatch.setColor(Color.WHITE);
            int vertexCoordCount = vertices.size;
            for (int vertexIndex = 0; vertexIndex < vertexCoordCount; vertexIndex += 2) {
                if (drawWeightPies && this.pieDrawnFlags.get(vertexIndex >> 1)) continue;
                float vertexFadeMin = 0.4f;
                if (EditorGlobals.viewport.isEditingPathConstraint) {
                    vertexFadeMin = 0.0f;
                }
                VertexSelection selectedState = EditorGlobals.editor.selectionMgr.findSelectedVertex(this.vertexAttachmentModel, vertexIndex, false);
                boolean isCurVertexSelected = selectedState != null;
                int anchorIndex = 0;
                Color color = unselectedVertexColor;
                if (path != null) {
                    if (!path.closed && (vertexIndex == 0 || vertexIndex == vertexCoordCount - 2)) continue;
                    anchorIndex = vertexIndex - vertexIndex % 6 + 2;
                    color = EditorGlobals.adjustLightness(EditorGlobals.tempColor(path.color), 0.0f, 0.9f);
                    color.a = anchorIndex == vertexIndex ? 1.0f : 0.5f;
                } else if (isPolygonAttachment) {
                    color = EditorGlobals.adjustLightness(EditorGlobals.tempColor(this.vertexAttachmentModel.color), 0.0f, 0.9f);
                }
                TextureRegion vertexRegion = selectedVertexRegion;
                if (path != null && vertexIndex == anchorIndex) {
                    vertexRegion = this.editorVertexSquareSelectedRegion;
                }
                if (meshCreateTool != null && meshCreateTool.endVertex == vertexIndex && meshCreateTool.hasCreatedEndVertex) {
                    color = createVertexColor;
                } else if (deletableVertexIndex == vertexIndex) {
                    color = deleteVertexColor;
                } else if (path != null && deletableVertexIndex >= anchorIndex - 2 && deletableVertexIndex <= anchorIndex + 2) {
                    color = deleteEdgeColor;
                } else if (isHoveringDeletable && isCurVertexSelected) {
                    color = deleteVertexColor;
                } else if ((deleteTool == null || deleteTool.isDragging) && activeTool.isHoveredVertex(this.vertexAttachmentModel, vertexIndex)) {
                    color = hoveredVertexColor;
                } else if (isCurVertexSelected) {
                    color = isPolygonAttachment ? selectedVertexColor : (path != null ? selectedVertexColor : selectedVertexColor);
                    if (EditorGlobals.editor.animateMode && this.vertexAttachmentModel.weights.isVertexDeformed(vertexIndex)) {
                        color = deformedVertexColor;
                    }
                    if (selectedState.weight != 1.0f) {
                        color = EditorGlobals.tempColorMain.set(selectedVertexColor);
                        color.g *= Math.min(0.92f, selectedState.weight + 0.33f);
                        vertexRegion = this.editorVertexRoundRegion;
                    }
                    vertexFadeMin = 0.55f;
                } else if (vertexIndex == 0 && editSelectionBox != null && editSelectionBox.canCloseHull) {
                    color = createVertexColor;
                } else {
                    if (noVerticesSelected) {
                        color = isPolygonAttachment ? defaultVertexColor : (path != null ? defaultVertexColor : (isWeightOverlayActive ? weightsDefaultVertexColor : defaultVertexColor));
                    } else if (isWeightOverlayActive) {
                        color = weightsUnselectedVertexColor;
                    }
                    if (EditorGlobals.editor.animateMode && this.vertexAttachmentModel.weights.isVertexDeformed(vertexIndex)) {
                        color = deformedVertexColor;
                    }
                    if (path != null) {
                        if (!isCurVertexSelected) {
                            if (anchorIndex == vertexIndex) {
                                isCurVertexSelected = this.isVertexSelected(vertexIndex - 2) || this.isVertexSelected(vertexIndex + 2);
                            } else {
                                isCurVertexSelected = this.isVertexSelected(anchorIndex) || !isHandleBroken && this.isVertexSelected(vertexIndex + (anchorIndex > vertexIndex ? 4 : -4));
                            }
                        }
                        if (isCurVertexSelected) {
                            color = EditorGlobals.tempColor(color);
                            color.a = 1.0f;
                            vertexRegion = vertexIndex == anchorIndex ? this.editorVertexSquareSelectedRegion : this.editorVertexRoundSelectedRegion;
                        } else {
                            vertexRegion = vertexIndex == anchorIndex ? this.editorVertexSquareRegion : this.editorVertexRoundRegion;
                        }
                    } else {
                        vertexRegion = isLinkedMesh && color != unselectedVertexColor ? this.editorVertexLinkedRegion : this.editorVertexRoundRegion;
                    }
                }
                if (isWeightOverlayActive || EditorGlobals.viewport.hideSelection) {
                    vertexFadeMin = 0.0f;
                }
                color = EditorGlobals.tempColor(color);
                if (isHullOverlay) {
                    color.set(0.75f, 0.75f, 0.75f, 0.7f);
                }
                color.a *= EditorGlobals.lerpViewportFade(vertexFadeMin, 1.0f);
                color.premultiplyAlpha();
                lineBatch.setColor(color);
                Vector2 vertexPos = this.getVertexPositionA(vertexIndex);
                if (path != null && vertexIndex == 2 && path.vertices.size > 6) {
                    TextureRegion arrowRegion = vertexRegion == this.editorVertexSquareSelectedRegion ? this.editorVertexTriangleSelectedRegion : this.editorVertexTriangleRegion;
                    EditorGlobals.bezierStepper.initFromVertices(this.vertexAttachmentModel.worldVertices.items, 2, 8, 32);
                    float scaledArrowSize = arrowRegion.getRegionWidth() * cameraZoom;
                    float arrowX = vertexPos.x - scaledArrowSize / 2.0f;
                    float arrowY = vertexPos.y - scaledArrowSize / 2.0f;
                    float arrowOriginX = scaledArrowSize / 2.0f;
                    float arrowOriginY = scaledArrowSize / 2.0f;
                    float arrowSize = scaledArrowSize;
                    int sampleSteps = 4;
                    CubicBezierStepper bezierStepper = EditorGlobals.bezierStepper;
                    bezierStepper.reset();
                    float prevX = bezierStepper.curX;
                    float prevY = bezierStepper.curY;
                    float sumCos = 0.0f;
                    float sumSin = 0.0f;
                    int stepCount = 0;
                    float arrowAngle = 0.0f;
                    while (bezierStepper.hasNext()) {
                        bezierStepper.next();
                        float segmentAngle = (float)Math.atan2(bezierStepper.curY - prevY, bezierStepper.curX - prevX);
                        sumCos += (float)Math.cos(segmentAngle);
                        sumSin += (float)Math.sin(segmentAngle);
                        if (++stepCount == sampleSteps) {
                            arrowAngle = (float)Math.atan2(sumSin, sumCos) * MathUtils.radiansToDegrees;
                            break;
                        }
                        prevX = bezierStepper.curX;
                        prevY = bezierStepper.curY;
                    }
                    lineBatch.draw(arrowRegion, arrowX, arrowY, arrowOriginX, arrowOriginY, arrowSize, arrowSize, 1.0f, 1.0f, arrowAngle);
                }
                float vertexSize = vertexRegion.getRegionWidth() * cameraZoom;
                float drawVertexSize = vertexSize = EditorGlobals.lerpViewportFade(vertexSize * 0.66f, vertexSize);
                lineBatch.draw(vertexRegion, vertexPos.x - vertexSize / 2.0f, vertexPos.y - vertexSize / 2.0f, drawVertexSize, drawVertexSize);
            }
        }
        if (!activeTool.isDragging) {
            float previewVertexSize = selectedVertexRegion.getRegionWidth();
            if (cameraZoom < 1.0f) {
                previewVertexSize *= cameraZoom;
            }
            lineBatch.setColor(createVertexColor);
            if (editSelectionBox != null && activeTool.activeTarget == this.vertexAttachmentModel && editSelectionBox.canAddVertex) {
                float cursorX = editSelectionBox.cursorPosition.x;
                float cursorY = editSelectionBox.cursorPosition.y;
                float cursorDrawSize = previewVertexSize;
                lineBatch.draw(selectedVertexRegion, cursorX - previewVertexSize / 2.0f, cursorY - previewVertexSize / 2.0f, cursorDrawSize, cursorDrawSize);
            }
            if (isEdgeInsertTool && activeTool.hasHoveredEdge() && deletableEdgeIndex == -1) {
                float edgeVertexDrawSize = previewVertexSize;
                lineBatch.draw(selectedVertexRegion, activeTool.hoveredEdgeX - previewVertexSize / 2.0f, activeTool.hoveredEdgeY - previewVertexSize / 2.0f, edgeVertexDrawSize, edgeVertexDrawSize);
            }
            if (meshCreateTool != null && activeTool.activeTarget == this.vertexAttachmentModel && meshCreateTool.isInsideHull && !activeTool.hasHoveredVertex() && !activeTool.hasHoveredEdge()) {
                float newVertexDrawSize = previewVertexSize;
                lineBatch.draw(selectedVertexRegion, meshCreateTool.newVertexPosition.x - previewVertexSize / 2.0f, meshCreateTool.newVertexPosition.y - previewVertexSize / 2.0f, newVertexDrawSize, newVertexDrawSize);
            }
        }
        lineBatch.end();
        lineBatch.setColor(Color.WHITE);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    protected final boolean isVertexSelected(int index) {
        return EditorGlobals.editor.selectionMgr.isVertexSelected(this.vertexAttachmentModel, index, false);
    }

    private VertexSelection findSelectedVertex(int index) {
        return EditorGlobals.editor.selectionMgr.findSelectedVertex(this.vertexAttachmentModel, index, false);
    }

    protected void drawCurveEdge(int startVertex, int endVertex, Color color, int thickness) {
    }

    public final void drawWeightsOverlay(MeshAttachmentModel mesh) {
        boolean filterSelectedBones = EditorGlobals.ui.weightsPanel.isSelectedOnly();
        int vertexCount = mesh.worldVertices.size >> 1;
        float[] colorBits = this.vertexColorBits.setSize(vertexCount);
        for (int j = 0; j < vertexCount; ++j) {
            colorBits[j] = this.computeVertexWeightColor(mesh, j, filterSelectedBones).toFloatBits();
        }
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        ImmediateModeRenderer immediateModeRenderer = EditorGlobals.viewport.shapeRenderer.getRenderer();
        immediateModeRenderer.begin(EditorGlobals.viewport.camera.combined, GL20.GL_TRIANGLES);
        short[] triangles = mesh.triangles.items;
        int maxVertices = immediateModeRenderer.getMaxVertices() - 12;
        FloatArray worldVertices = mesh.worldVertices;
        int triangleIndexCount = mesh.triangles.size;
        for (int j = 0; j < triangleIndexCount; j += 3) {
            if (immediateModeRenderer.getNumVertices() >= maxVertices) {
                immediateModeRenderer.flush();
            }
            short vertexIndexA = triangles[j];
            short vertexIndexB = triangles[j + 1];
            short vertexIndexC = triangles[j + 2];
            immediateModeRenderer.color(this.computeVertexWeightColor(mesh, (int)vertexIndexA, filterSelectedBones));
            immediateModeRenderer.vertex(worldVertices.get(vertexIndexA << 1), worldVertices.get((vertexIndexA << 1) + 1), 0.0f);
            immediateModeRenderer.color(this.computeVertexWeightColor(mesh, (int)vertexIndexB, filterSelectedBones));
            immediateModeRenderer.vertex(worldVertices.get(vertexIndexB << 1), worldVertices.get((vertexIndexB << 1) + 1), 0.0f);
            immediateModeRenderer.color(this.computeVertexWeightColor(mesh, (int)vertexIndexC, filterSelectedBones));
            immediateModeRenderer.vertex(worldVertices.get(vertexIndexC << 1), worldVertices.get((vertexIndexC << 1) + 1), 0.0f);
        }
        immediateModeRenderer.end();
    }

    private Color computeVertexWeightColor(MeshAttachmentModel mesh, int vertexIndex, boolean filterSelectedBones) {
        Color color = EditorGlobals.tempColorMain.set(0.0f, 0.0f, 0.0f, 0.0f);
        FloatArray vertexWeights = mesh.weights.weights.get(vertexIndex).floatItems;
        ArraySelection<BoneModel> boneSelection = EditorGlobals.ui.weightsPanel.bonesList.getSelection();
        int boneCount = vertexWeights.size;
        for (int j = 0; j < boneCount; ++j) {
            if (filterSelectedBones) {
                if (boneSelection.items().size > 0 && !boneSelection.contains(mesh.weights.bones.get(j))) continue;
            }
            float weight = vertexWeights.get(j);
            Color boneColor = WeightsPanel.boneColors[j % WeightsPanel.boneColors.length];
            color.r += boneColor.r * weight;
            color.g += boneColor.g * weight;
            color.b += boneColor.b * weight;
            color.a += weight;
        }
        color.a = 1.0f;
        return color;
    }

    public static void drawFilledPolygon(ShapeRenderer renderer, FloatArray vertices, Color color, int stencilFunc) {
        Gdx.gl.glClearStencil(0);
        Gdx.gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_STENCIL_TEST);
        Gdx.gl.glStencilFunc(GL20.GL_NEVER, 0, 1);
        Gdx.gl.glStencilOp(GL20.GL_INVERT, GL20.GL_INVERT, GL20.GL_INVERT);
        Gdx.gl.glColorMask(false, false, false, false);
        ImmediateModeRenderer immediateModeRenderer = renderer.getRenderer();
        Matrix4 combinedMatrix = EditorGlobals.tempMatrix4.set(renderer.getProjectionMatrix());
        Matrix4.mul(combinedMatrix.val, renderer.getTransformMatrix().val);
        immediateModeRenderer.begin(combinedMatrix, GL20.GL_TRIANGLE_FAN);
        immediateModeRenderer.vertex(vertices.get(0), vertices.get(1), 0.0f);
        int vertexCount = vertices.size;
        for (int j = 2; j < vertexCount; j += 2) {
            float vx = vertices.get(j);
            float vy = vertices.get(j + 1);
            immediateModeRenderer.vertex(vx, vy, 0.0f);
        }
        immediateModeRenderer.end();
        Gdx.gl.glColorMask(true, true, true, true);
        Gdx.gl.glStencilOp(GL20.GL_ZERO, GL20.GL_ZERO, GL20.GL_ZERO);
        Gdx.gl.glStencilFunc(stencilFunc, 1, 1);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        renderer.setColor(color);
        renderer.begin(ShapeType.Filled);
        renderer.rect(-9999999.0f, -9999999.0f, 1.9999998E7f, 1.9999998E7f);
        renderer.end();
        Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
    }

    public void setAttachment(VertexAttachmentModel attachment) {
        this.vertexAttachmentModel = attachment;
        this.forceSelected = false;
    }

    public abstract Vector2 getVertexPosition(int vertexIndex, Vector2 out);

    public final Vector2 getVertexPositionA(int vertexIndex) {
        return this.getVertexPosition(vertexIndex, this.tempVertexA);
    }

    public final Vector2 getVertexPositionB(int vertexIndex) {
        return this.getVertexPosition(vertexIndex, this.tempVertexB);
    }

    public final Vector2 getVertexPositionC(int vertexIndex) {
        return this.getVertexPosition(vertexIndex, this.tempVertexC);
    }

    public float pickVertex(int vertexIndex, Vector2 point, float bestDistance, VertexSelection result) {
        Vector2 vertexPos = this.getVertexPositionA(vertexIndex);
        float distance = point.dst(vertexPos);
        if (distance < bestDistance) {
            bestDistance = distance;
            result.vertexAttachmentModel = this.vertexAttachmentModel;
            result.vertexIndex = vertexIndex;
            result.edgeIndex = -1;
        }
        return bestDistance;
    }

    public float pickEdge(int startVertex, int endVertex, Vector2 point, float maxDistance, Vector2 closestPoint) {
        Intersector.nearestSegmentPoint(this.getVertexPositionA(startVertex), this.getVertexPositionB(endVertex), point, closestPoint);
        float distance = point.dst(closestPoint);
        return distance > maxDistance ? Float.MAX_VALUE : distance;
    }
}

