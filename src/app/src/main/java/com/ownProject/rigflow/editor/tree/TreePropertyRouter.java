package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;

/**
 * Routes the current tree selection to the matching property editor panel and manages event-key panel state.
 */
final class TreePropertyRouter {
    private final TreePanel panel;

    TreePropertyRouter(TreePanel panel) {
        this.panel = panel;
    }

    static Class<?> resolveCommonSelectedType(Array<?> selectedValues) {
        if (selectedValues == null || selectedValues.size == 0) {
            return null;
        }
        if (selectedValues.size == 1) {
            Object first = selectedValues.first();
            if (first == null) {
                return null;
            }
            Class<?> type = first.getClass();
            return type == DrawOrderEntryModel.class ? SlotModel.class : type;
        }
        Class<?> commonType = null;
        for (int i = 0; i < selectedValues.size; ++i) {
            Object value = selectedValues.get(i);
            if (value == null) {
                return null;
            }
            Class<?> classValue = value.getClass();
            if (classValue == DrawOrderEntryModel.class) {
                classValue = SlotModel.class;
            }
            if (commonType == null) {
                commonType = classValue;
                continue;
            }
            if (commonType != classValue) {
                if (AttachmentModel.class.isAssignableFrom(commonType) && AttachmentModel.class.isAssignableFrom(classValue)) {
                    commonType = AttachmentModel.class;
                    continue;
                }
                commonType = null;
                break;
            }
        }
        return commonType;
    }

    private Class<?> getCommonSelectedType() {
        OrderedSet<ItemTreeNode> selectedSet = this.panel.uiSelection.items();
        Array<Object> values = new Array<>(selectedSet.size);
        for (ItemTreeNode node : selectedSet) {
            values.add(node.getValue());
        }
        return resolveCommonSelectedType(values);
    }

    void syncSelectionState() {
        EditorGlobals.ui.dopesheet.dopesheet.updateHighlights();
        EventKey previousEventKey = this.panel.eventKey;
        this.panel.eventKey = null;
        TreePropertyContainer propertyPanel = null;
        OrderedSet<ItemTreeNode> selectedNodes = this.panel.uiSelection.items();
        if (selectedNodes.size == 1) {
            ItemTreeNode selectedNode = selectedNodes.first();
            SkeletonModel skeleton = EditorGlobals.findParentSkeleton(selectedNode);
            Object value = selectedNode.getValue();
            if (value instanceof BoneModel) {
                propertyPanel = this.panel.propertyPanels.boneEditPanel;
            } else if (value instanceof SkeletonModel) {
                propertyPanel = this.panel.propertyPanels.skeletonPropertyPanel;
            } else if (value instanceof RegionAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.regionAttachmentPanel;
            } else if (value instanceof PointAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.pointAttachmentPanel;
            } else if (value instanceof SkeletonAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.skeletonAttachmentPanel;
            } else if (value instanceof SkinPlaceholderModel) {
                propertyPanel = this.panel.propertyPanels.skinPlaceholderPanel;
            } else if (value instanceof PathAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.pathAttachmentPropertyPanel;
            } else if (value instanceof BoundingBoxAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.boundingBoxEditPanel;
            } else if (value instanceof ClippingAttachmentModel) {
                propertyPanel = this.panel.propertyPanels.clippingEditPanel;
            } else if (value instanceof MeshAttachmentModel) {
                propertyPanel = ((MeshAttachmentModel)value).isUnlinkedMesh() ? this.panel.propertyPanels.meshAttachmentPanel : this.panel.propertyPanels.linkedMeshPropertyPanel;
            } else if (value instanceof SlotModel || value instanceof DrawOrderEntryModel) {
                propertyPanel = this.panel.propertyPanels.slotEditPanel;
            } else if (value == skeleton.drawOrderNode || value == skeleton.slotsNode) {
                propertyPanel = this.panel.propertyPanels.drawOrderPanel;
            } else if (value == skeleton.animationsNode) {
                propertyPanel = this.panel.propertyPanels.animationsPanel;
            } else if (value == skeleton.eventsNode) {
                propertyPanel = this.panel.propertyPanels.eventsPanel;
            } else if (value == skeleton.constraintsNode) {
                propertyPanel = this.panel.propertyPanels.constraintsPropertyContainer;
            } else if (value == skeleton.skinsNode) {
                propertyPanel = this.panel.propertyPanels.skinsPanel;
            } else if (value instanceof TreeFolderModel) {
                propertyPanel = this.panel.propertyPanels.folderPropertyPanel;
            } else if (value instanceof SkinModel) {
                propertyPanel = this.panel.propertyPanels.skinPropertyPanel;
            } else if (value instanceof AnimationModel) {
                propertyPanel = this.panel.propertyPanels.animationPropertyPanel;
            } else if (value instanceof IkConstraintModel) {
                propertyPanel = ((IkConstraintModel)value).bones.size == 1 ? this.panel.propertyPanels.singleBoneIkConstraintPanel : this.panel.propertyPanels.twoBoneIkConstraintPanel;
            } else if (value instanceof TransformConstraintModel) {
                propertyPanel = this.panel.propertyPanels.transformConstraintEditPanel;
            } else if (value instanceof PathConstraintModel) {
                propertyPanel = this.panel.propertyPanels.pathConstraintEditPanel;
            } else if (value instanceof EventModel) {
                if (!EditorGlobals.editor.animateMode) {
                    propertyPanel = this.panel.propertyPanels.eventEditPanel;
                } else {
                    this.showEventKeyPanel((EventModel)value, previousEventKey);
                    return;
                }
            } else if (value instanceof ImageFileItem) {
                propertyPanel = this.panel.propertyPanels.imageFilePanel;
            } else if (selectedNode instanceof SkeletonImagesTreeNode) {
                propertyPanel = this.panel.propertyPanels.imagesPropertyContainer;
            } else if (value instanceof AudioFileItem) {
                propertyPanel = this.panel.propertyPanels.eventCreationPanel;
            } else if (selectedNode instanceof SkeletonAudioTreeNode) {
                propertyPanel = this.panel.propertyPanels.audioFilesPanel;
            }
        } else if (selectedNodes.size > 1) {
            Class<?> commonType = this.getCommonSelectedType();
            propertyPanel = commonType == BoneModel.class ? this.panel.propertyPanels.multiBoneEditPanel : (commonType == RegionAttachmentModel.class ? this.panel.propertyPanels.multiRegionAttachmentPanel : (commonType == MeshAttachmentModel.class ? this.panel.propertyPanels.multiMeshAttachmentPanel : (commonType != null && AttachmentModel.class.isAssignableFrom(commonType) ? this.panel.propertyPanels.multiAttachmentPanel : (commonType == SlotModel.class ? this.panel.propertyPanels.multiSlotEditPanel : (commonType == EventModel.class ? this.panel.propertyPanels.multiEventEditPanel : (commonType == ImageFileItem.class ? this.panel.propertyPanels.multiImageFilePanel : (commonType == AudioFileItem.class ? this.panel.propertyPanels.audioEventCreationPanel : (commonType == IkConstraintModel.class ? this.panel.propertyPanels.multiIkConstraintEditPanel : (commonType == TreeFolderModel.class ? this.panel.propertyPanels.multiFolderPropertyPanel : (commonType == AnimationModel.class ? this.panel.propertyPanels.multiAnimationPropertyPanel : (commonType == SkinModel.class ? this.panel.propertyPanels.multiSkinPropertyPanel : this.panel.propertyPanels.multiItemPropertyPanel)))))))))));
        }
        if (propertyPanel != null) {
            propertyPanel.setSelection(selectedNodes.iterator().toArray());
        }
        this.panel.setPropertyPanel(propertyPanel);
    }

    private void showEventKeyPanel(EventModel selectedEvent, EventKey previousEventKey) {
        if (this.panel.selectedEventModel != selectedEvent) {
            previousEventKey = null;
            this.panel.eventKey = null;
            this.panel.eventModel = null;
            this.panel.selectedEventModel = null;
        }
        EventKey currentEventKey = null;
        float currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        TimelineModel eventTimeline = this.findEventTimeline(selectedEvent);
        if (eventTimeline != null) {
            AnimationKey lastKey = null;
            for (AnimationKey key : eventTimeline.keys) {
                if (key.time > currentFrame) break;
                lastKey = key;
            }
            if (lastKey != null && lastKey.time == currentFrame) {
                currentEventKey = lastKey.eventKey;
            }
        }
        if (currentEventKey != null) {
            this.panel.eventKey = currentEventKey;
            this.panel.selectedEventModel = currentEventKey.eventModel;
            if (currentEventKey != previousEventKey) {
                this.panel.eventModel = new EventModel();
                this.panel.eventModel.copyFromKey(currentEventKey);
            }
        } else {
            this.panel.eventKey = null;
            this.panel.selectedEventModel = selectedEvent;
            if (this.panel.eventModel == null) {
                this.panel.eventModel = new EventModel();
                this.panel.eventModel.copyFrom(selectedEvent);
            }
        }
        this.panel.propertyPanels.eventEditPanel.setEvent(this.panel.eventModel);
        this.panel.setPropertyPanel(this.panel.propertyPanels.eventEditPanel);
    }

    private TimelineModel findEventTimeline(EventModel eventModel) {
        for (AnimationModel animation : EditorGlobals.editor.getSelectedAnimationsOfAnimatedSkeletons()) {
            for (TimelineGroupModel timelineGroup : animation.timelineGroups) {
                for (TimelineModel timelineModel : timelineGroup.timelines) {
                    if (timelineModel.event != eventModel) continue;
                    return timelineModel;
                }
            }
        }
        return null;
    }

    void resetEventEditState() {
        this.panel.eventKey = null;
        this.panel.eventModel = null;
        this.panel.selectedEventModel = null;
        this.syncSelectionState();
    }
}
