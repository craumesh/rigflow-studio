package org.rigflow.editor.properties;

import com.badlogic.gdx.graphics.Color;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.audio.ui.AudioEventCreationPanel;
import org.rigflow.editor.audio.ui.AudioFilesPanel;
import org.rigflow.editor.images.ImagesPropertyContainer;
import org.rigflow.editor.images.MultiImageFilePropertyPanel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoundingBoxAttachmentModel;
import org.rigflow.editor.model.ClippingAttachmentModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.model.PointAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.model.SkinPlaceholderModel;
import org.rigflow.editor.project.ProjectActions;
import org.rigflow.editor.properties.animation.AnimationPropertyPanel;
import org.rigflow.editor.properties.animation.FolderPropertyPanel;
import org.rigflow.editor.properties.animation.MultiAnimationPropertyPanel;
import org.rigflow.editor.properties.animation.SkeletonPropertyPanel;
import org.rigflow.editor.properties.attachment.BoundingBoxEditPanel;
import org.rigflow.editor.properties.attachment.ClippingAttachmentPropertyPanel;
import org.rigflow.editor.properties.attachment.ClippingEditPanel;
import org.rigflow.editor.properties.attachment.ClippingMeshPropertyPanel;
import org.rigflow.editor.properties.attachment.LinkedMeshPropertyPanel;
import org.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import org.rigflow.editor.properties.attachment.RegionAttachmentPropertyPanel;
import org.rigflow.editor.properties.attachment.RegionPropertyPanel;
import org.rigflow.editor.properties.attachment.SkinPlaceholderNewAttachmentPanel;
import org.rigflow.editor.properties.attachment.SkinPlaceholderPropertyPanel;
import org.rigflow.editor.properties.bone.BoneEditPanel;
import org.rigflow.editor.properties.bone.MultiBoneEditPanel;
import org.rigflow.editor.properties.constraint.ConstraintBonesPropertyPanel;
import org.rigflow.editor.properties.constraint.ConstraintsPropertyContainer;
import org.rigflow.editor.properties.constraint.IkConstraintEditPanel;
import org.rigflow.editor.properties.constraint.MultiIkConstraintEditPanel;
import org.rigflow.editor.properties.constraint.PathConstraintEditPanel;
import org.rigflow.editor.properties.constraint.TransformConstraintEditPanel;
import org.rigflow.editor.properties.event.EventCreationPanel;
import org.rigflow.editor.properties.event.EventEditPanel;
import org.rigflow.editor.properties.event.EventsPanel;
import org.rigflow.editor.properties.event.MultiEventEditPanel;
import org.rigflow.editor.properties.skin.MultiSkinPropertyPanel;
import org.rigflow.editor.properties.skin.SkinAttachmentsPropertyPanel;
import org.rigflow.editor.properties.skin.SkinPropertyPanel;
import org.rigflow.editor.properties.slot.MultiSlotEditPanel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.tree.AnimationsPanel;
import org.rigflow.editor.tree.DrawOrderPanel;
import org.rigflow.editor.tree.MultiMeshAttachmentPropertyPanel;
import org.rigflow.editor.tree.PointAttachmentPropertyPanel;
import org.rigflow.editor.tree.SkeletonSkinsPropertyPanel;
import org.rigflow.editor.tree.TreePanel;
import org.rigflow.editor.ui.theme.UiTheme;

public final class TreePropertyPanels {
    static final Color dimmedRowColor = new Color(UiTheme.OBSIDIAN.textDisabled);
    public SkinAttachmentsPropertyPanel multiItemPropertyPanel;
    public BoneEditPanel boneEditPanel;
    public MultiBoneEditPanel multiBoneEditPanel;
    public SkeletonPropertyPanel skeletonPropertyPanel;
    public RegionPropertyPanel regionAttachmentPanel;
    public ClippingMeshPropertyPanel multiRegionAttachmentPanel;
    public PointAttachmentPropertyPanel pointAttachmentPanel;
    public SkinPlaceholderNewAttachmentPanel skinPlaceholderPanel;
    public ClippingAttachmentPropertyPanel multiAttachmentPanel;
    public SlotEditPanel slotEditPanel;
    public BoundingBoxEditPanel boundingBoxEditPanel;
    public ClippingEditPanel clippingEditPanel;
    public PathAttachmentPropertyPanel pathAttachmentPropertyPanel;
    public RegionAttachmentPropertyPanel meshAttachmentPanel;
    public MultiMeshAttachmentPropertyPanel multiMeshAttachmentPanel;
    public LinkedMeshPropertyPanel linkedMeshPropertyPanel;
    public SkinPlaceholderPropertyPanel skeletonAttachmentPanel;
    public MultiSlotEditPanel multiSlotEditPanel;
    public ImagesPropertyContainer imagesPropertyContainer;
    public ImageFilePropertyPanel imageFilePanel;
    public MultiImageFilePropertyPanel multiImageFilePanel;
    public AudioFilesPanel audioFilesPanel;
    public EventCreationPanel eventCreationPanel;
    public AudioEventCreationPanel audioEventCreationPanel;
    public AnimationsPanel animationsPanel;
    public AnimationPropertyPanel animationPropertyPanel;
    public MultiAnimationPropertyPanel multiAnimationPropertyPanel;
    public SkeletonSkinsPropertyPanel skinsPanel;
    public SkinPropertyPanel skinPropertyPanel;
    public MultiSkinPropertyPanel multiSkinPropertyPanel;
    public EventsPanel eventsPanel;
    public ConstraintsPropertyContainer constraintsPropertyContainer;
    public IkConstraintEditPanel singleBoneIkConstraintPanel;
    public IkConstraintEditPanel twoBoneIkConstraintPanel;
    public MultiIkConstraintEditPanel multiIkConstraintEditPanel;
    public EventEditPanel eventEditPanel;
    public MultiEventEditPanel multiEventEditPanel;
    public DrawOrderPanel drawOrderPanel;
    public TransformConstraintEditPanel transformConstraintEditPanel;
    public PathConstraintEditPanel pathConstraintEditPanel;
    public FolderPropertyPanel folderPropertyPanel;
    public ConstraintBonesPropertyPanel multiFolderPropertyPanel;

    public TreePropertyPanels(TreePanel treePanel) {
        EditorGlobals.projectActions = new ProjectActions(treePanel);
        this.multiItemPropertyPanel = new SkinAttachmentsPropertyPanel();
        this.boneEditPanel = new BoneEditPanel();
        this.multiBoneEditPanel = new MultiBoneEditPanel();
        this.skeletonPropertyPanel = new SkeletonPropertyPanel();
        this.regionAttachmentPanel = new RegionPropertyPanel();
        this.multiRegionAttachmentPanel = new ClippingMeshPropertyPanel();
        this.pointAttachmentPanel = new PointAttachmentPropertyPanel();
        this.skinPlaceholderPanel = new SkinPlaceholderNewAttachmentPanel();
        this.multiAttachmentPanel = new ClippingAttachmentPropertyPanel();
        this.slotEditPanel = new SlotEditPanel();
        this.boundingBoxEditPanel = new BoundingBoxEditPanel();
        this.clippingEditPanel = new ClippingEditPanel();
        this.pathAttachmentPropertyPanel = new PathAttachmentPropertyPanel();
        this.meshAttachmentPanel = new RegionAttachmentPropertyPanel();
        this.multiMeshAttachmentPanel = new MultiMeshAttachmentPropertyPanel();
        this.linkedMeshPropertyPanel = new LinkedMeshPropertyPanel();
        this.skeletonAttachmentPanel = new SkinPlaceholderPropertyPanel();
        this.multiSlotEditPanel = new MultiSlotEditPanel();
        this.imagesPropertyContainer = new ImagesPropertyContainer();
        this.imageFilePanel = new ImageFilePropertyPanel();
        this.multiImageFilePanel = new MultiImageFilePropertyPanel();
        this.audioFilesPanel = new AudioFilesPanel();
        this.eventCreationPanel = new EventCreationPanel();
        this.audioEventCreationPanel = new AudioEventCreationPanel();
        this.animationsPanel = new AnimationsPanel();
        this.animationPropertyPanel = new AnimationPropertyPanel();
        this.multiAnimationPropertyPanel = new MultiAnimationPropertyPanel();
        this.skinsPanel = new SkeletonSkinsPropertyPanel();
        this.skinPropertyPanel = new SkinPropertyPanel();
        this.multiSkinPropertyPanel = new MultiSkinPropertyPanel();
        this.eventsPanel = new EventsPanel();
        this.eventEditPanel = new EventEditPanel();
        this.multiEventEditPanel = new MultiEventEditPanel();
        this.constraintsPropertyContainer = new ConstraintsPropertyContainer();
        this.singleBoneIkConstraintPanel = new IkConstraintEditPanel(true);
        this.twoBoneIkConstraintPanel = new IkConstraintEditPanel(false);
        this.multiIkConstraintEditPanel = new MultiIkConstraintEditPanel();
        this.transformConstraintEditPanel = new TransformConstraintEditPanel();
        this.pathConstraintEditPanel = new PathConstraintEditPanel();
        this.drawOrderPanel = new DrawOrderPanel();
        this.folderPropertyPanel = new FolderPropertyPanel();
        this.multiFolderPropertyPanel = new ConstraintBonesPropertyPanel();
    }

    public String formatSelectionTitle(Iterable<?> items) {
        boolean allAttachments = true;
        Class<?> commonType = null;
        boolean isSameType = true;
        int count = 0;
        for (Object item : items) {
            ++count;
            Class<?> itemType = item.getClass();
            if (isSameType) {
                if (commonType == null) {
                    commonType = itemType;
                } else if (itemType != commonType) {
                    commonType = null;
                    isSameType = false;
                }
            }
            if (AttachmentModel.class.isInstance(item)) continue;
            allAttachments = false;
        }
        if (allAttachments) {
            if (commonType == RegionAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Regions");
            }
            if (commonType == SkinPlaceholderModel.class) {
                return count + " " + EditorGlobals.localize("Skin Placeholders");
            }
            if (commonType == BoundingBoxAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Bounding Boxes");
            }
            if (commonType == ClippingAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Clippings");
            }
            if (commonType == PathAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Paths");
            }
            if (commonType == PointAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Points");
            }
            if (commonType == MeshAttachmentModel.class) {
                return count + " " + EditorGlobals.localize("Meshes");
            }
            return count + " " + EditorGlobals.localize("Attachments");
        }
        if (commonType == SkeletonModel.class) {
            return count + " " + EditorGlobals.localize("Skeletons");
        }
        if (commonType == SkinModel.class) {
            return count + " " + EditorGlobals.localize("Skins");
        }
        return count + " " + EditorGlobals.localize("Items");
    }
}

