package com.ownProject.rigflow.editor.ui.inspector;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TransformableModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.List;

/**
 * Independent right-hand Studio Inspector dock view hosting live Transform telemetry,
 * primary model properties ({@link TreePropertyContainer}), and extensible {@link InspectorSection}s.
 */
public final class InspectorPanel extends Table {
    public record SelectionDescriptor(String badge, String title) {}

    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);

    private final Label contextBadgeLabel;
    private final Label contextTitleLabel;
    private final InspectorTransformCard transformCard;
    private final Container<Actor> transformCardSlot;
    private final Cell<Container<Actor>> transformCardCell;
    private final Container<Actor> primaryPropertySlot;
    private final Cell<Container<Actor>> primaryPropertyCell;
    private final Table extensionSectionsTable;
    private final Cell<Table> extensionSectionsCell;
    private final Container<Table> emptyStateSlot;
    private final Cell<Container<Table>> emptyStateCell;
    private final Table emptyStateCard;
    private final EditorScrollPane scrollPane;
    private final Table bodyTable;
    private Object lastPrimaryItem;

    public InspectorPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left();

        this.contextBadgeLabel = new Label("WORKSPACE", EditorGlobals.skin);
        this.contextBadgeLabel.setColor(theme.accentCyan);
        Container<Label> badgePill = new Container<>(this.contextBadgeLabel);
        badgePill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        badgePill.pad(2.0f, 7.0f, 2.0f, 7.0f);

        this.contextTitleLabel = new Label(EditorGlobals.localize("No Selection"), EditorGlobals.skin);
        this.contextTitleLabel.setColor(theme.textPrimary);
        this.contextTitleLabel.setEllipsis(true);

        Table contextBar = new Table(EditorGlobals.skin);
        contextBar.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_HEADER));
        contextBar.pad(6.0f, 8.0f, 6.0f, 8.0f);
        contextBar.add(badgePill).left().padRight(7.0f);
        contextBar.add(this.contextTitleLabel).left().expandX().fillX().minWidth(0.0f);

        this.transformCard = new InspectorTransformCard();
        this.transformCardSlot = new Container<>();
        this.transformCardSlot.fillX();

        this.primaryPropertySlot = new Container<>();
        this.primaryPropertySlot.fillX();

        this.extensionSectionsTable = new Table();
        this.extensionSectionsTable.top().left();

        this.emptyStateCard = buildEmptyStateCard(theme);
        this.emptyStateSlot = new Container<>(this.emptyStateCard);
        this.emptyStateSlot.fillX();

        this.bodyTable = new Table();
        this.bodyTable.top().left().pad(6.0f, 6.0f, 8.0f, 6.0f);
        this.transformCardCell = this.bodyTable.add(this.transformCardSlot).growX().minWidth(0.0f);
        this.bodyTable.row();
        this.primaryPropertyCell = this.bodyTable.add(this.primaryPropertySlot).growX().minWidth(0.0f);
        this.bodyTable.row();
        this.extensionSectionsCell = this.bodyTable.add(this.extensionSectionsTable).growX().minWidth(0.0f);
        this.bodyTable.row();
        this.emptyStateCell = this.bodyTable.add(this.emptyStateSlot).growX().minWidth(0.0f).padTop(4.0f);

        this.scrollPane = new EditorScrollPane(this.bodyTable);
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.setFlickScroll(false);
        this.scrollPane.setFadeScrollBars(true);

        this.add(contextBar).growX().minWidth(0.0f).row();
        this.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable(UiStyleNames.BG_DIVIDER))).growX().height(1.0f).row();
        this.add(this.scrollPane).grow().minSize(0.0f, 0.0f);

        this.setActivePropertyPanel(null, null, 0);
    }

    private static Table buildEmptyStateCard(UiTheme theme) {
        Table card = new Table(EditorGlobals.skin);
        card.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
        card.pad(16.0f, 14.0f, 16.0f, 14.0f);

        Image icon = new Image(EditorGlobals.skin.getDrawable("icon-modern-sliders"));
        icon.setScaling(Scaling.none);
        Container<Image> iconWell = new Container<>(icon);
        iconWell.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_WELCOME_ICON));
        iconWell.size(30.0f);

        Label title = new Label(EditorGlobals.localize("No Selection"), EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        Label hint = new Label("Select a bone, slot, constraint, or attachment to inspect and edit its properties.",
                EditorGlobals.skin);
        hint.setColor(MUTED_TEXT);
        hint.setWrap(true);

        card.add(iconWell).left().padBottom(8.0f).row();
        card.add(title).left().padBottom(4.0f).row();
        card.add(hint).left().growX().minWidth(0.0f);
        return card;
    }

    public void setActivePropertyPanel(TreePropertyContainer panel, Object primaryItem, int selectionCount) {
        this.lastPrimaryItem = primaryItem;
        SelectionDescriptor desc = describeSelection(primaryItem, selectionCount);
        this.contextBadgeLabel.setText(desc.badge());
        this.contextTitleLabel.setText(desc.title());

        boolean showTransform = primaryItem instanceof TransformableModel
                || (primaryItem == null && selectionCount > 1);
        this.transformCardSlot.setActor(showTransform ? this.transformCard : null);
        this.transformCardCell.padBottom(showTransform ? 6.0f : 0.0f);
        if (showTransform) {
            this.transformCard.refreshValues();
        }

        this.primaryPropertySlot.setActor(panel);
        this.primaryPropertyCell.padBottom(panel != null ? 6.0f : 0.0f);

        boolean hasExtensions = this.rebuildExtensionSections(primaryItem);
        this.extensionSectionsCell.padBottom(hasExtensions ? 6.0f : 0.0f);

        boolean isEmpty = panel == null && !showTransform && !hasExtensions;
        this.emptyStateSlot.setActor(isEmpty ? this.emptyStateCard : null);
        this.emptyStateCell.padTop(isEmpty ? 4.0f : 0.0f);

        this.bodyTable.invalidateHierarchy();
    }

    public void clearPrimaryPropertyPanel() {
        this.primaryPropertySlot.setActor(null);
        this.primaryPropertyCell.padBottom(0.0f);
        this.transformCardSlot.setActor(null);
        this.transformCardCell.padBottom(0.0f);
        this.extensionSectionsTable.clearChildren();
        this.extensionSectionsCell.padBottom(0.0f);
        this.emptyStateSlot.setActor(this.emptyStateCard);
        this.emptyStateCell.padTop(4.0f);
    }

    public void refreshTransformCard() {
        if (this.transformCardSlot.getActor() != null) {
            this.transformCard.refreshValues();
        }
    }

    public TreePropertyContainer getHostedPropertyPanel() {
        Actor hosted = this.primaryPropertySlot.getActor();
        return hosted instanceof TreePropertyContainer ? (TreePropertyContainer)hosted : null;
    }

    public boolean isTransformCardVisible() {
        return this.transformCardSlot.getActor() != null;
    }

    private boolean rebuildExtensionSections(Object selection) {
        this.extensionSectionsTable.clearChildren();
        List<InspectorSection> sections = InspectorSectionRegistry.matchingSections(selection);
        if (sections.isEmpty()) {
            return false;
        }
        for (int i = 0; i < sections.size(); i++) {
            InspectorSection section = sections.get(i);
            Actor content = section.actorFactory().apply(selection);
            if (content == null) {
                continue;
            }
            Table card = new Table(EditorGlobals.skin);
            card.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
            card.pad(7.0f, 9.0f, 8.0f, 9.0f);
            Label heading = new Label(section.title().toUpperCase(), EditorGlobals.skin);
            heading.setColor(MUTED_TEXT);
            card.add(heading).left().growX().padBottom(5.0f).row();
            card.add(content).growX().minWidth(0.0f);
            this.extensionSectionsTable.add(card).growX().minWidth(0.0f)
                    .padBottom(i + 1 < sections.size() ? 6.0f : 0.0f).row();
        }
        return this.extensionSectionsTable.hasChildren();
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.transformCardSlot.getActor() != null) {
            this.transformCard.refreshValues();
        }
    }

    public static SelectionDescriptor describeSelection(Object primaryItem, int selectionCount) {
        if (selectionCount > 1) {
            return new SelectionDescriptor("MULTI", selectionCount + " Selected");
        }
        if (primaryItem == null) {
            return new SelectionDescriptor("WORKSPACE", "No Selection");
        }
        return switch (primaryItem) {
            case BoneModel b -> new SelectionDescriptor("BONE", safeName(b.name, "Bone"));
            case DrawOrderEntryModel d -> new SelectionDescriptor("SLOT", safeName(d.slotModel != null ? d.slotModel.name : null, "Slot"));
            case SlotModel s -> new SelectionDescriptor("SLOT", safeName(s.name, "Slot"));
            case RegionAttachmentModel r -> new SelectionDescriptor("REGION", safeName(r.name, "Region"));
            case MeshAttachmentModel m -> new SelectionDescriptor("MESH", safeName(m.name, "Mesh"));
            case PathAttachmentModel p -> new SelectionDescriptor("PATH", safeName(p.name, "Path"));
            case BoundingBoxAttachmentModel bb -> new SelectionDescriptor("BOUNDS", safeName(bb.name, "Bounding Box"));
            case ClippingAttachmentModel c -> new SelectionDescriptor("CLIP", safeName(c.name, "Clipping"));
            case PointAttachmentModel pt -> new SelectionDescriptor("POINT", safeName(pt.name, "Point"));
            case SkinPlaceholderModel sp -> new SelectionDescriptor("PLACEHOLDER", safeName(sp.name, "Placeholder"));
            case AttachmentModel a -> new SelectionDescriptor("ATTACHMENT", safeName(a.name, "Attachment"));
            case SkeletonModel sk -> new SelectionDescriptor("SKELETON", safeName(sk.name, "Skeleton"));
            case SkinModel skin -> new SelectionDescriptor("SKIN", safeName(skin.name, "Skin"));
            case AnimationModel anim -> new SelectionDescriptor("ANIM", safeName(anim.name, "Animation"));
            case EventModel ev -> new SelectionDescriptor("EVENT", safeName(ev.name, "Event"));
            case IkConstraintModel ik -> new SelectionDescriptor("IK", safeName(ik.name, "IK Constraint"));
            case TransformConstraintModel tc -> new SelectionDescriptor("TRANSFORM", safeName(tc.name, "Transform Constraint"));
            case PathConstraintModel pc -> new SelectionDescriptor("PATH", safeName(pc.name, "Path Constraint"));
            case ConstraintModel cm -> new SelectionDescriptor("CONSTRAINT", safeName(cm.name, "Constraint"));
            case TreeFolderModel f -> new SelectionDescriptor("FOLDER", safeName(f.name, "Folder"));
            default -> new SelectionDescriptor("ITEM", primaryItem.toString());
        };
    }

    private static String safeName(String name, String fallback) {
        return (name == null || name.isBlank()) ? fallback : name;
    }

    public Object getLastPrimaryItem() {
        return this.lastPrimaryItem;
    }
}
