package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshWeights;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PendingLinkedMesh;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.SkinEntry;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.AttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.NoAtlasAttachmentLoader;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;

public final class SkeletonDataImporter {
    private static AttachmentLoader attachmentLoader = new NoAtlasAttachmentLoader();
    private Array<PendingLinkedMesh> pendingLinkedMeshes = new Array<>();
    private ObjectMap<Attachment, MeshAttachmentModel> meshModelsByAttachment = new ObjectMap<>(256);

    public SkeletonModel importSkeleton(Project project, FileHandle fileHandle, String skeletonName, float scale, StringBuilder warnings) {
        ObjectMap<CurveTimeline, IntMap<float[]>> curvesByTimeline;
        SkeletonData skeletonData;
        if (fileHandle.extension().equalsIgnoreCase("json")) {
            ImportSkeletonJsonReader reader = new ImportSkeletonJsonReader(attachmentLoader);
            curvesByTimeline = reader.curvesByTimeline;
            if (scale == 0.0f) {
                throw new IllegalArgumentException("scale cannot be 0.");
            }
            reader.scale = scale;
            skeletonData = reader.readSkeletonData(fileHandle);
        } else {
            ImportSkeletonBinaryReader importSkeletonBinaryReader = new ImportSkeletonBinaryReader(attachmentLoader);
            if (scale == 0.0f) {
                throw new IllegalArgumentException("scale cannot be 0.");
            }
            importSkeletonBinaryReader.scale = scale;
            curvesByTimeline = importSkeletonBinaryReader.curvesByTimeline;
            skeletonData = importSkeletonBinaryReader.readSkeletonData(fileHandle);
        }
        if (project.skeletons.isEmpty()) {
            project.fps = skeletonData.fps;
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.ui.playbackPanel.playbackfpsSlider.setValue(project.fps);
            }
        }
        String parentPath = EditorGlobals.canonicalPath(fileHandle.parent().file());
        SkeletonModel skeletonModel = project.addSkeleton("skeleton");
        skeletonModel.imagesPath = skeletonData.imagesPath;
        if (skeletonModel.imagesPath == null) {
            skeletonModel.imagesPath = parentPath;
        }
        if (!new FileHandle(skeletonModel.imagesPath).exists()) {
            FileHandle imagesDir = fileHandle.parent().child(skeletonModel.imagesPath);
            if (imagesDir.exists()) {
                skeletonModel.imagesPath = EditorGlobals.canonicalPath(imagesDir.file());
            }
        }
        skeletonModel.makeImagesPathRelative();
        skeletonModel.audioPath = skeletonData.audioPath;
        if (skeletonModel.audioPath == null) {
            skeletonModel.audioPath = parentPath;
        }
        skeletonModel.makeAudioPathRelative();
        try {
            skeletonModel.name = skeletonName;
            BoneModel boneModel = skeletonModel.bones.first();
            skeletonModel.bones.clear();
            for (BoneData boneData : skeletonData.bones) {
                if (boneData.parent == null && skeletonModel.bones.notEmpty()) {
                    throw new RuntimeException("Skeleton cannot have multiple root bones: " + boneData);
                }
                BoneModel bone = new BoneModel();
                bone.skeleton = skeletonModel;
                bone.length = boneData.length;
                bone.setupX = boneData.x;
                bone.setupY = boneData.y;
                bone.setupRotation = boneData.rotation;
                bone.setupScaleX = boneData.scaleX;
                bone.setupScaleY = boneData.scaleY;
                bone.setupShearX = boneData.shearX;
                bone.setupShearY = boneData.shearY;
                bone.name = boneData.name;
                bone.color.set(boneData.color);
                bone.transformMode = boneData.transformMode;
                if (boneData.parent != null) {
                    bone.parent = skeletonModel.bones.get(skeletonData.bones.indexOf(boneData.parent, true));
                }
                skeletonModel.bones.add(bone);
            }
            if (skeletonModel.bones.isEmpty()) {
                skeletonModel.bones.add(boneModel);
            }
            for (SlotData slotData : skeletonData.slots) {
                SlotModel slotModel = new SlotModel();
                slotModel.skeleton = skeletonModel;
                slotModel.bone = skeletonModel.bones.get(skeletonData.bones.indexOf(slotData.boneData, true));
                slotModel.name = slotData.name.trim();
                if (skeletonModel.findSlot(slotModel.name) != null) {
                    throw new RuntimeException("Multiple slots have the same name: " + slotModel.name);
                }
                slotModel.blendMode = slotData.blendMode;
                slotModel.setupColor.set(slotData.color);
                if (slotData.darkColor != null) {
                    slotModel.setupDarkColor.set(slotData.darkColor);
                    slotModel.hasDarkColor = true;
                }
                skeletonModel.slots.add(slotModel);
                skeletonModel.drawOrder.add(slotModel);
            }
            boolean isDefaultConstraintOrder = true;
            for (IkConstraintData ikConstraintData : skeletonData.ikConstraints) {
                IkConstraintModel ikConstraintModel = new IkConstraintModel();
                ikConstraintModel.skeleton = skeletonModel;
                ikConstraintModel.name = ikConstraintData.name;
                ikConstraintModel.setupMix = ikConstraintData.mix;
                ikConstraintModel.setupSoftness = ikConstraintData.softness;
                ikConstraintModel.setupBendDirection = ikConstraintData.bendDirection;
                ikConstraintModel.setupStretch = ikConstraintData.shouldStretch;
                ikConstraintModel.setupCompress = ikConstraintData.shouldCompress;
                ikConstraintModel.uniform = ikConstraintData.isUniform;
                ikConstraintModel.targetBone = skeletonModel.bones.get(skeletonData.bones.indexOf(ikConstraintData.target, true));
                ikConstraintModel.targetBone.color.set(IkConstraintModel.defaultColor);
                for (BoneData boneData : ikConstraintData.bones) {
                    ikConstraintModel.bones.add(skeletonModel.bones.get(skeletonData.bones.indexOf(boneData, true)));
                }
                skeletonModel.ikConstraints.add(ikConstraintModel);
                if (ikConstraintData.order == 0) continue;
                isDefaultConstraintOrder = false;
            }
            for (TransformConstraintData transformData : skeletonData.transformConstraints) {
                TransformConstraintModel transformConstraintModel = new TransformConstraintModel();
                transformConstraintModel.skeleton = skeletonModel;
                transformConstraintModel.name = transformData.name;
                transformConstraintModel.setupRotateMix = transformData.rotationMix;
                transformConstraintModel.setupTranslateMix = transformData.translationMix;
                transformConstraintModel.setupScaleMix = transformData.scaleMix;
                transformConstraintModel.setupShearMix = transformData.shearMix;
                transformConstraintModel.offsetRotation = transformData.rotationOffset;
                transformConstraintModel.offsetX = transformData.translationXOffset;
                transformConstraintModel.offsetY = transformData.translationYOffset;
                transformConstraintModel.offsetScaleX = transformData.scaleXOffset;
                transformConstraintModel.offsetScaleY = transformData.scaleYOffset;
                transformConstraintModel.offsetShearY = transformData.shearYOffset;
                transformConstraintModel.local = transformData.local;
                transformConstraintModel.relative = transformData.relative;
                for (BoneData boneData : transformData.bones) {
                    transformConstraintModel.bones.add(skeletonModel.bones.get(skeletonData.bones.indexOf(boneData, true)));
                }
                transformConstraintModel.targetBone = skeletonModel.bones.get(skeletonData.bones.indexOf(transformData.target, true));
                skeletonModel.transformConstraints.add(transformConstraintModel);
                if (transformData.order == 0) continue;
                isDefaultConstraintOrder = false;
            }
            for (PathConstraintData pathData : skeletonData.pathConstraints) {
                PathConstraintModel pathConstraintModel = new PathConstraintModel();
                pathConstraintModel.skeleton = skeletonModel;
                pathConstraintModel.name = pathData.name;
                pathConstraintModel.setupPosition = pathData.position;
                pathConstraintModel.setupRotateMix = pathData.rotateMix;
                pathConstraintModel.setupTranslateMix = pathData.translateMix;
                pathConstraintModel.setupSpacing = pathData.spacing;
                pathConstraintModel.offsetRotation = pathData.offsetRotation;
                for (BoneData boneData : pathData.bones) {
                    pathConstraintModel.bones.add(skeletonModel.bones.get(skeletonData.bones.indexOf(boneData, true)));
                }
                pathConstraintModel.targetSlot = skeletonModel.slots.get(skeletonData.slots.indexOf(pathData.target, true));
                pathConstraintModel.positionMode = pathData.positionMode;
                pathConstraintModel.spacingMode = pathData.spacingMode;
                pathConstraintModel.rotateMode = pathData.rotateMode;
                skeletonModel.pathConstraints.add(pathConstraintModel);
                if (pathData.order == 0) continue;
                isDefaultConstraintOrder = false;
            }
            if (isDefaultConstraintOrder) {
                skeletonModel.computeConstraintOrder(skeletonModel.constraints);
            } else {
                int constraintCount = skeletonData.ikConstraints.size + skeletonData.transformConstraints.size + skeletonData.pathConstraints.size;
                constraintOrder: for (int j = 0; j < constraintCount; ++j) {
                    for (IkConstraintData ikConstraintData : skeletonData.ikConstraints) {
                        if (ikConstraintData.order != j) continue;
                        skeletonModel.constraints.add(skeletonModel.findIkConstraint(ikConstraintData.name));
                        continue constraintOrder;
                    }
                    for (TransformConstraintData transformConstraintData : skeletonData.transformConstraints) {
                        if (transformConstraintData.order != j) continue;
                        skeletonModel.constraints.add(skeletonModel.findTransformConstraint(transformConstraintData.name));
                        continue constraintOrder;
                    }
                    for (PathConstraintData pathConstraintData : skeletonData.pathConstraints) {
                        if (pathConstraintData.order != j) continue;
                        skeletonModel.constraints.add(skeletonModel.findPathConstraint(pathConstraintData.name));
                        continue constraintOrder;
                    }
                    throw new RuntimeException("Missing constraint order: " + j);
                }
            }
            Array<Skin> skins = new Array<>(skeletonData.skins);
            for (Skin skin : skins) {
                if (skin.name.equals("default")) continue;
                SkinModel skinModel = new SkinModel();
                skinModel.skeleton = skeletonModel;
                skeletonModel.skinsRoot.addItemAtPath(skin.name, skinModel, false);
                skeletonModel.skins.add(skinModel);
                EditorGlobals.refreshItemName(skinModel);
                for (BoneData skinBoneData : skin.bones) {
                    BoneModel bone = skeletonModel.bones.get(skeletonData.bones.indexOf(skinBoneData, true));
                    if (bone == null) {
                        throw new RuntimeException("Skin bone not found: " + skinBoneData.name);
                    }
                    skinModel.addBone(bone);
                }
                for (ConstraintData constraintData : skin.constraints) {
                    ConstraintModel constraint = null;
                    if (constraintData instanceof IkConstraintData) {
                        constraint = (ConstraintModel)skeletonModel.ikConstraints.get(skeletonData.ikConstraints.indexOf((IkConstraintData)constraintData, true));
                    } else if (constraintData instanceof TransformConstraintData) {
                        constraint = (ConstraintModel)skeletonModel.transformConstraints.get(skeletonData.transformConstraints.indexOf((TransformConstraintData)constraintData, true));
                    } else if (constraintData instanceof PathConstraintData) {
                        constraint = (ConstraintModel)skeletonModel.pathConstraints.get(skeletonData.pathConstraints.indexOf((PathConstraintData)constraintData, true));
                    }
                    if (constraint == null) {
                        throw new RuntimeException("Skin constraint not found: " + constraintData.name);
                    }
                    skinModel.addConstraint(constraint);
                }
            }
            int slotIndex = 0;
            for (SlotData slotData : skeletonData.slots) {
                for (Skin skin : skins) {
                    SkinModel skinModel = null;
                    if (skin != skeletonData.defaultSkin) {
                        skinModel = (SkinModel)skeletonModel.skinsRoot.findItemByPath(skin.name);
                        if (skinModel == null) {
                            throw new RuntimeException("Skin not found: " + skin.name);
                        }
                    }
                    Array<SkinEntry> skinEntries = new Array<>();
                    skin.getAttachments(slotIndex, skinEntries);
                    for (SkinEntry skinEntry : skinEntries) {
                        Attachment attachment = skinEntry.attachment;
                        AttachmentModel model;
                        if (attachment instanceof RegionAttachment) {
                            RegionAttachment sourceAttachment = (RegionAttachment)attachment;
                            RegionAttachmentModel regionAttachmentModel = new RegionAttachmentModel();
                            regionAttachmentModel.name = attachment.getName();
                            regionAttachmentModel.x = sourceAttachment.x;
                            regionAttachmentModel.y = sourceAttachment.y;
                            regionAttachmentModel.scaleX = sourceAttachment.scaleX;
                            regionAttachmentModel.scaleY = sourceAttachment.scaleY;
                            regionAttachmentModel.rotation = sourceAttachment.rotation;
                            regionAttachmentModel.width = sourceAttachment.getWidth();
                            regionAttachmentModel.height = sourceAttachment.getHeight();
                            regionAttachmentModel.color.set(sourceAttachment.color);
                            String regionPath;
                            if (sourceAttachment.path == null) {
                                regionPath = "";
                            } else {
                                regionPath = sourceAttachment.path;
                            }
                            regionAttachmentModel.setImagePath(regionPath);
                            model = regionAttachmentModel;
                        } else if (attachment instanceof MeshAttachment) {
                            MeshAttachment meshAttachment = (MeshAttachment)attachment;
                            boolean isWeighted = meshAttachment.bones != null;
                            MeshAttachmentModel meshAttachmentModel;
                            if (meshAttachment.parentMesh != null) {
                                meshAttachmentModel = this.createLinkedMeshModel(attachment.getName(), isWeighted, meshAttachment.color, meshAttachment.path, meshAttachment.width, meshAttachment.height);
                                meshAttachmentModel.inheritDeform = meshAttachment.deformAttachment == meshAttachment.parentMesh;
                                this.pendingLinkedMeshes.add(new PendingLinkedMesh(meshAttachmentModel, meshAttachment.parentMesh));
                            } else {
                                meshAttachmentModel = this.createMeshModel(warnings, attachment.getName(), isWeighted, meshAttachment.color, meshAttachment.path, meshAttachment.uvs, meshAttachment.triangles, meshAttachment.edges, meshAttachment.hullLength, meshAttachment.width, meshAttachment.height);
                                this.meshModelsByAttachment.put(meshAttachment, meshAttachmentModel);
                                meshAttachmentModel.meshWeights = new MeshWeights();
                                this.readVertices(slotIndex, skeletonModel, meshAttachment, 3, meshAttachmentModel, meshAttachmentModel.meshWeights);
                                meshAttachmentModel.updateTriangleOrder();
                            }
                            model = meshAttachmentModel;
                        } else if (attachment instanceof BoundingBoxAttachment) {
                            BoundingBoxAttachment boundingBoxAttachment = (BoundingBoxAttachment)attachment;
                            BoundingBoxAttachmentModel boundingBox = new BoundingBoxAttachmentModel();
                            boundingBox.name = attachment.getName();
                            this.readVertices(slotIndex, skeletonModel, boundingBoxAttachment, 3, boundingBox, new WeightVertex());
                            boundingBox.hullLength = boundingBox.vertices.size;
                            boundingBox.edges.size = 0;
                            int boxEdgeLimit = boundingBox.vertices.size - 2;
                            for (int j = 0; j < boxEdgeLimit; j += 2) {
                                boundingBox.edges.add(j, j + 2);
                            }
                            boundingBox.edges.add(0, boundingBox.vertices.size - 2);
                            boundingBox.color.set(boundingBoxAttachment.color);
                            model = boundingBox;
                        } else if (attachment instanceof ClippingAttachment) {
                            ClippingAttachment clippingAttachment = (ClippingAttachment)attachment;
                            ClippingAttachmentModel clipping = new ClippingAttachmentModel();
                            clipping.name = attachment.getName();
                            SlotData endSlot = clippingAttachment.endSlot;
                            clipping.endSlot = skeletonModel.slots.get(endSlot.index);
                            this.readVertices(slotIndex, skeletonModel, clippingAttachment, 3, clipping, new WeightVertex());
                            clipping.hullLength = clipping.vertices.size;
                            clipping.edges.size = 0;
                            int clipEdgeLimit = clipping.vertices.size - 2;
                            for (int j = 0; j < clipEdgeLimit; j += 2) {
                                clipping.edges.add(j, j + 2);
                            }
                            clipping.edges.add(0, clipping.vertices.size - 2);
                            clipping.color.set(clippingAttachment.color);
                            model = clipping;
                        } else if (attachment instanceof PathAttachment) {
                            PathAttachment pathAttachment = (PathAttachment)attachment;
                            PathAttachmentModel path = new PathAttachmentModel();
                            path.name = attachment.getName();
                            path.closed = pathAttachment.closed;
                            path.constantSpeed = pathAttachment.constantSpeed;
                            this.readVertices(slotIndex, skeletonModel, pathAttachment, 6, path, new WeightVertex());
                            path.hullLength = path.vertices.size;
                            path.lengths = pathAttachment.lengths;
                            path.edges.size = 0;
                            int pathEdgeLimit = path.vertices.size - 6;
                            for (int j = 2; j < pathEdgeLimit; j += 6) {
                                path.edges.add(j, j + 6);
                            }
                            if (path.closed) {
                                path.edges.add(path.vertices.size - 4, 2);
                            }
                            path.color.set(pathAttachment.color);
                            model = path;
                        } else if (attachment instanceof PointAttachment) {
                            PointAttachment pointAttachment = (PointAttachment)attachment;
                            PointAttachmentModel pointAttachmentModel = new PointAttachmentModel();
                            pointAttachmentModel.name = attachment.getName();
                            pointAttachmentModel.x = pointAttachment.x;
                            pointAttachmentModel.y = pointAttachment.y;
                            pointAttachmentModel.rotation = pointAttachment.rotation;
                            pointAttachmentModel.color.set(pointAttachment.color);
                            model = pointAttachmentModel;
                        } else {
                            throw new RuntimeException("Unknown attachment type: " + attachment.getClass().getName());
                        }
                        model.slot = skeletonModel.slots.get(slotIndex);
                        if (skinModel == null && slotData.attachmentName != null && slotData.attachmentName.equals(model.name)) {
                            model.slot.activeAttachment = model;
                        }
                        skeletonModel.attachments.add(model);
                        EditorGlobals.refreshItemName(model);
                        if (skinModel == null) continue;
                        skinModel.attachments.add(model);
                        model.skin = skinModel;
                        SkinPlaceholderModel skinPlaceholderModel = null;
                        String placeholderName = skinEntry.name;
                        for (AttachmentModel existing : skeletonModel.attachments) {
                            if (existing.isSkinPlaceholder() && existing.slot == model.slot && existing.name.equals(placeholderName)) {
                                skinPlaceholderModel = (SkinPlaceholderModel)existing;
                                break;
                            }
                        }
                        if (skinPlaceholderModel == null) {
                            skinPlaceholderModel = new SkinPlaceholderModel();
                            skinPlaceholderModel.slot = skeletonModel.slots.get(slotIndex);
                            skinPlaceholderModel.name = placeholderName;
                            if (placeholderName.equals(slotData.attachmentName)) {
                                skinPlaceholderModel.slot.activeAttachment = skinPlaceholderModel;
                            }
                            skeletonModel.attachments.add(skinPlaceholderModel);
                        }
                        model.skinPlaceholder = skinPlaceholderModel;
                    }
                }
                ++slotIndex;
            }
            int linkedMeshCount = this.pendingLinkedMeshes.size;
            for (int j = 0; j < linkedMeshCount; ++j) {
                PendingLinkedMesh pendingLinkedMesh = this.pendingLinkedMeshes.get(j);
                pendingLinkedMesh.meshAttachmentModel.setParentMesh(this.meshModelsByAttachment.get(pendingLinkedMesh.attachment));
            }
            if (!EditorGlobals.editor.headlessFlag) {
                skeletonModel.imagesNode.updateWidgets();
                skeletonModel.audioNode.updateWidgets();
            }
            for (EventData eventData : skeletonData.events) {
                EventModel eventModel = new EventModel();
                eventModel.skeleton = skeletonModel;
                skeletonModel.eventsRoot.addItemAtPath(eventData.name, eventModel, false);
                eventModel.intValue = eventData.intValue;
                eventModel.floatValue = eventData.floatValue;
                eventModel.stringValue = eventData.stringValue;
                if (eventModel.stringValue == null) {
                    eventModel.stringValue = "";
                }
                eventModel.audioPath = eventData.audioPath;
                if (eventModel.audioPath == null) {
                    eventModel.audioPath = "";
                }
                eventModel.volume = eventData.volume;
                eventModel.balance = eventData.balance;
                skeletonModel.events.add(eventModel);
                EditorGlobals.refreshItemName(eventModel);
            }
            if (skeletonModel.skins.notEmpty()) {
                if (skeletonData.defaultSkin != null) {
                    boolean defaultSkinHasAttachment = false;
                    for (SlotData setupSlotData : skeletonData.slots) {
                        if (setupSlotData.attachmentName == null) continue;
                        Attachment attachment = skeletonData.defaultSkin.getAttachment(setupSlotData.index, setupSlotData.attachmentName);
                        if (attachment != null) {
                            defaultSkinHasAttachment = true;
                            break;
                        }
                    }
                    if (!defaultSkinHasAttachment) {
                        skeletonModel.setSkinActive(skeletonModel.skins.first(), true, false);
                    }
                }
            }
            if (!EditorGlobals.editor.headlessFlag) {
                skeletonModel.updateRuntimeSkeleton(true, false);
            }
            for (Animation animation : skeletonData.animations) {
                this.importAnimation(skeletonModel, skeletonData, animation, curvesByTimeline);
            }
            if (!EditorGlobals.editor.headlessFlag && EditorGlobals.editor.animateMode) {
                EditorGlobals.editor.applyAnimations(true);
            }
            return skeletonModel;
        }
        catch (RuntimeException e) {
            project.skeletons.removeValue(skeletonModel, true);
            throw e;
        }
    }

    private void readVertices(int slotIndex, SkeletonModel skeletonModel, VertexAttachment vertexAttachment, int minVertexCount, VertexAttachmentModel attachmentModel, WeightVertex weightVertex) {
        attachmentModel.weights = weightVertex;
        attachmentModel.weights.vertexAttachmentModel = attachmentModel;
        attachmentModel.weighted = vertexAttachment.bones != null;
        if (!attachmentModel.weighted) {
            float[] vertexData = vertexAttachment.vertices;
            if (vertexData.length < 6 || vertexData.length % 2 != 0) {
                throw new RuntimeException("Invalid number of vertices: " + vertexData.length);
            }
            attachmentModel.weights.bones.add(skeletonModel.slots.get(slotIndex).bone);
            int valueCount = vertexData.length;
            for (int i = 0; i < valueCount; i += 2) {
                attachmentModel.vertices.add(vertexData[i]);
                attachmentModel.vertices.add(vertexData[i + 1]);
                WeightedVertexData vertexWeights = new WeightedVertexData();
                attachmentModel.weights.weights.add(vertexWeights);
                vertexWeights.boneLocalPositions.add(vertexData[i]);
                vertexWeights.boneLocalPositions.add(vertexData[i + 1]);
                vertexWeights.floatItems.add(1.0f);
            }
        } else {
            int[] bones = vertexAttachment.bones;
            if (bones.length == 0) {
                throw new RuntimeException("Invalid number of bones: " + bones.length);
            }
            float[] weightData = vertexAttachment.vertices;
            if (weightData.length < 3 || weightData.length % 3 != 0) {
                throw new RuntimeException("Invalid number of weights: " + weightData.length);
            }
            int boneDataLength = bones.length;
            int boneDataIndex = 0;
            while (boneDataIndex < boneDataLength) {
                int boneEnd = bones[boneDataIndex++] + boneDataIndex;
                while (boneDataIndex < boneEnd) {
                    BoneModel bone = skeletonModel.bones.get(bones[boneDataIndex]);
                    if (!attachmentModel.weights.bones.contains(bone, true)) {
                        attachmentModel.weights.bones.add(bone);
                    }
                    ++boneDataIndex;
                }
            }
            int worldVerticesLength = vertexAttachment.worldVerticesLength;
            for (int i = 0; i < worldVerticesLength; i += 2) {
                attachmentModel.vertices.add(0.0f);
                attachmentModel.vertices.add(0.0f);
                WeightedVertexData newWeights = new WeightedVertexData();
                attachmentModel.weights.weights.add(newWeights);
                int weightBoneCount = attachmentModel.weights.bones.size;
                for (int j = 0; j < weightBoneCount; ++j) {
                    newWeights.boneLocalPositions.add(0.0f);
                    newWeights.boneLocalPositions.add(0.0f);
                    newWeights.floatItems.add(0.0f);
                }
            }
            int vertexIndex = 0;
            int weightIndex = 0;
            boneDataIndex = 0;
            while (boneDataIndex < boneDataLength) {
                WeightedVertexData weights = attachmentModel.weights.weights.get(vertexIndex);
                int boneEnd = bones[boneDataIndex++] + boneDataIndex;
                while (boneDataIndex < boneEnd) {
                    BoneModel weightBone = skeletonModel.bones.get(bones[boneDataIndex]);
                    int boneSlot = attachmentModel.weights.bones.indexOf(weightBone, true);
                    float weightX = weightData[weightIndex];
                    float weightY = weightData[weightIndex + 1];
                    float weightValue = weightData[weightIndex + 2];
                    weights.boneLocalPositions.set(boneSlot << 1, weightX);
                    weights.boneLocalPositions.set((boneSlot << 1) + 1, weightY);
                    weights.floatItems.set(boneSlot, weightValue);
                    ++boneDataIndex;
                    weightIndex += 3;
                }
                ++vertexIndex;
            }
        }
        if (attachmentModel.vertices.size / 2 < minVertexCount) {
            throw new RuntimeException("Invalid number of vertices: " + attachmentModel.vertices.size / 2 + " < " + minVertexCount);
        }
    }

    private MeshAttachmentModel createLinkedMeshModel(String name, boolean isWeighted, Color color, String path, float width, float height) {
        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = name;
        mesh.color.set(color);
        mesh.setImagePath((path == null ? "" : path));
        mesh.x = width;
        mesh.y = height;
        mesh.weights = mesh.meshWeights = new MeshWeights();
        mesh.weighted = isWeighted;
        mesh.weights.vertexAttachmentModel = mesh;
        return mesh;
    }

    private MeshAttachmentModel createMeshModel(StringBuilder warnings, String name, boolean isWeighted, Color color, String path, float[] uvs, short[] triangles, short[] edges, int hullLength, float width, float height) {
        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = name;
        mesh.color.set(color);
        mesh.setImagePath(path == null ? "" : path);
        int uvCount = uvs.length;
        for (int i = 0; i < uvCount; i += 2) {
            mesh.regionUvs.add(MathUtils.clamp(uvs[i], 0.0f, 1.0f));
            mesh.regionUvs.add(MathUtils.clamp(uvs[i + 1], 0.0f, 1.0f));
        }
        if (triangles.length < 3 || triangles.length % 3 != 0) {
            throw new RuntimeException("Invalid number of triangles (" + triangles.length + ") for mesh: " + path);
        }
        mesh.triangles.addAll(triangles);
        if (hullLength == 0) {
            warnings.append("Nonessential not checked when exporting, computed new hull length for mesh: " + path + "\n");
            mesh.hullLength = 6;
            growHull: while (mesh.hullLength < mesh.regionUvs.size) {
                for (int i = mesh.hullLength; i < mesh.regionUvs.size; i += 2) {
                    float u = mesh.regionUvs.get(i);
                    float v = mesh.regionUvs.get(i + 1);
                    if (PolygonGeometry.isPointInPolygon(mesh.regionUvs.items, mesh.hullLength, u, v, false)) continue;
                    mesh.hullLength += 2;
                    continue growHull;
                }
                break;
            }
        } else {
            if (hullLength < 6) {
                throw new RuntimeException("Invalid hull length for mesh: " + path + "\n");
            }
            mesh.hullLength = hullLength;
        }
        if (edges != null) {
            int edgeCount = edges.length;
            for (int j = 0; j < edgeCount; ++j) {
                mesh.edges.add(edges[j]);
            }
        }
        if (mesh.edges.size < 6) {
            mesh.edges.size = 0;
            mesh.edges.add(0, mesh.hullLength - 2);
            float hullEdgeLimit = mesh.hullLength - 2;
            for (int j = 0; j < hullEdgeLimit; j += 2) {
                mesh.edges.add(j, j + 2);
            }
            warnings.append("Nonessential unchecked when exporting, mesh internal edges lost: " + path + "\n");
        }
        mesh.x = width;
        mesh.y = height;
        mesh.weights = mesh.meshWeights = new MeshWeights();
        mesh.weights.vertexAttachmentModel = mesh;
        mesh.weighted = isWeighted;
        return mesh;
    }

    private void importAnimation(SkeletonModel skeletonModel, SkeletonData skeletonData, Animation animation, ObjectMap<CurveTimeline, IntMap<float[]>> curvesByTimeline) {
        AnimationModel animationModel = new AnimationModel();
        animationModel.skeleton = skeletonModel;
        skeletonModel.animationsRoot.addItemAtPath(animation.name, animationModel, false);
        if (!EditorGlobals.editor.headlessFlag) {
            animationModel.setSelected(true);
        }
        for (Timeline rawTimeline : animation.timelines) {
            if (rawTimeline instanceof RotateTimeline) {
                RotateTimeline rotateTimeline = (RotateTimeline)rawTimeline;
                TimelineModel timelineModel = animationModel.getRotateTimeline(skeletonModel.bones.get(rotateTimeline.boneIndex));
                float[] frames = rotateTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; ++i) {
                    int frame = i / 2;
                    float curve = rotateTimeline.getCurveType(frame);
                    float time = frames[i++];
                    float angle = frames[i];
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.setAngle(EditorGlobals.normalizeAngle(angle));
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(rotateTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof TranslateTimeline) {
                TranslateTimeline translateTimeline = (TranslateTimeline)rawTimeline;
                BoneModel bone = skeletonModel.bones.get(translateTimeline.boneIndex);
                TimelineModel timelineModel;
                if (rawTimeline instanceof ScaleTimeline) {
                    timelineModel = animationModel.getScaleTimeline(bone);
                } else if (rawTimeline instanceof ShearTimeline) {
                    timelineModel = animationModel.getShearTimeline(bone);
                } else if (rawTimeline.getClass() == TranslateTimeline.class) {
                    timelineModel = animationModel.getTranslateTimeline(bone);
                } else {
                    throw new RuntimeException("Unknown timeline type: " + rawTimeline.getClass());
                }
                float[] frames = translateTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; ++i) {
                    int frame = i / 3;
                    float curve = translateTimeline.getCurveType(frame);
                    float time = frames[i++];
                    float x = frames[i++];
                    float y = frames[i];
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.setValueX(x);
                    key.setValueY(y);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(translateTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof ColorTimeline) {
                ColorTimeline colorTimeline = (ColorTimeline)rawTimeline;
                SlotModel slotModel = skeletonModel.slots.get(colorTimeline.slotIndex);
                TimelineModel timelineModel = animationModel.getTwoColorTimeline(slotModel.bone, slotModel);
                float[] frames = colorTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; ++i) {
                    int frame = i / 5;
                    float curve = colorTimeline.getCurveType(frame);
                    float time = frames[i++];
                    float red = frames[i++];
                    float green = frames[i++];
                    float blue = frames[i++];
                    float alpha = frames[i];
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.color.set(red, green, blue, alpha);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(colorTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof TwoColorTimeline) {
                TwoColorTimeline twoColorTimeline = (TwoColorTimeline)rawTimeline;
                SlotModel slotModel = skeletonModel.slots.get(twoColorTimeline.slotIndex);
                TimelineModel timelineModel = animationModel.getTwoColorTimeline(slotModel.bone, slotModel);
                float[] frames = twoColorTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; ++i) {
                    int frame = i / 8;
                    float curve = twoColorTimeline.getCurveType(frame);
                    float time = frames[i++];
                    float lightRed = frames[i++];
                    float lightGreen = frames[i++];
                    float lightBlue = frames[i++];
                    float lightAlpha = frames[i++];
                    float darkRed = frames[i++];
                    float darkGreen = frames[i++];
                    float darkBlue = frames[i];
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.color.set(lightRed, lightGreen, lightBlue, lightAlpha);
                    key.darkColor.set(darkRed, darkGreen, darkBlue, 1.0f);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(twoColorTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof AttachmentTimeline) {
                AttachmentTimeline attachmentTimeline = (AttachmentTimeline)rawTimeline;
                SlotModel slotModel = skeletonModel.slots.get(attachmentTimeline.slotIndex);
                TimelineModel timelineModel = animationModel.getAttachmentTimeline(slotModel.bone, slotModel);
                float[] frames = attachmentTimeline.frames;
                int frameCount = frames.length;
                for (int frame = 0; frame < frameCount; ++frame) {
                    float time = frames[frame];
                    String attachmentName = attachmentTimeline.stringArray[frame];
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.attachmentModel = attachmentName == null ? null : skeletonModel.findAttachmentModel(slotModel, attachmentName);
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof IkConstraintTimeline) {
                IkConstraintTimeline ikConstraintTimeline = (IkConstraintTimeline)rawTimeline;
                IkConstraintModel ikConstraintModel = skeletonModel.ikConstraints.get(ikConstraintTimeline.ikConstraintIndex);
                TimelineModel timelineModel = animationModel.getIkConstraintTimeline(ikConstraintModel.targetBone, ikConstraintModel);
                float[] frames = ikConstraintTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; i += 6) {
                    int frame = i / 6;
                    float curve = ikConstraintTimeline.getCurveType(frame);
                    float time = frames[i];
                    float mix = frames[i + 1];
                    float softness = frames[i + 2];
                    int bendDirection = (int)frames[i + 3];
                    boolean compress = frames[i + 4] != 0.0f;
                    boolean stretch = frames[i + 5] != 0.0f;
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.setMix(mix);
                    key.setSoftness(softness);
                    key.setBendDirection(bendDirection);
                    key.setCompress(compress);
                    key.setStretch(stretch);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(ikConstraintTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof TransformConstraintTimeline) {
                TransformConstraintTimeline transformConstraintTimeline = (TransformConstraintTimeline)rawTimeline;
                TransformConstraintModel transformConstraintModel = skeletonModel.transformConstraints.get(transformConstraintTimeline.transformConstraintIndex);
                TimelineModel timelineModel = animationModel.getTransformConstraintTimeline(transformConstraintModel.targetBone, transformConstraintModel);
                float[] frames = transformConstraintTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; i += 5) {
                    int frame = i / 5;
                    float curve = transformConstraintTimeline.getCurveType(frame);
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = frames[i] * skeletonModel.project.fps;
                    key.setRotateMix(frames[i + 1]);
                    key.setTranslateMix(frames[i + 2]);
                    key.setScaleMix(frames[i + 3]);
                    key.setShearMix(frames[i + 4]);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(transformConstraintTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof PathConstraintPositionTimeline) {
                PathConstraintPositionTimeline positionTimeline = (PathConstraintPositionTimeline)rawTimeline;
                PathConstraintModel pathConstraintModel = skeletonModel.pathConstraints.get(positionTimeline.pathConstraintIndex);
                TimelineModel timelineModel = rawTimeline instanceof PathConstraintSpacingTimeline ? animationModel.getPathSpacingTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel) : animationModel.getPathPositionTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel);
                float[] frames = positionTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; i += 2) {
                    int frame = i / 2;
                    float curve = positionTimeline.getCurveType(frame);
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = frames[i] * skeletonModel.project.fps;
                    key.setPathValue(frames[i + 1]);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(positionTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof PathConstraintMixTimeline) {
                PathConstraintMixTimeline mixTimeline = (PathConstraintMixTimeline)rawTimeline;
                PathConstraintModel pathConstraintModel = skeletonModel.pathConstraints.get(mixTimeline.pathConstraintIndex);
                TimelineModel timelineModel = animationModel.getPathMixTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel);
                float[] frames = mixTimeline.frames;
                int valueCount = frames.length;
                for (int i = 0; i < valueCount; i += 3) {
                    int frame = i / 3;
                    float curve = mixTimeline.getCurveType(frame);
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = frames[i] * skeletonModel.project.fps;
                    key.setRotateMix(frames[i + 1]);
                    key.setTranslateMix(frames[i + 2]);
                    key.curveType = CurveType.fromCurveValue(curve);
                    if (key.curveType == CurveType.curve) {
                        key.setCurve(curvesByTimeline.get(mixTimeline).get(frame));
                    }
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof EventTimeline) {
                EventTimeline eventTimeline = (EventTimeline)rawTimeline;
                float[] frames = eventTimeline.frames;
                int frameCount = frames.length;
                for (int frame = 0; frame < frameCount; ++frame) {
                    float time = frames[frame];
                    SkeletonEvent event = eventTimeline.skeletonEventArray[frame];
                    EventModel eventModel = (EventModel)skeletonModel.eventsRoot.findItemByPath(event.eventData.name);
                    EventKey eventKey = new EventKey();
                    eventKey.eventModel = eventModel;
                    eventKey.intValue = event.intValue;
                    eventKey.floatValue = event.floatValue;
                    eventKey.stringValue = event.text;
                    if (eventKey.stringValue == null) {
                        eventKey.stringValue = "";
                    }
                    eventKey.volume = event.volume;
                    eventKey.balance = event.balance;
                    TimelineModel timelineModel = animationModel.getEventTimeline(eventModel);
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.eventKey = eventKey;
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (rawTimeline instanceof DrawOrderTimeline) {
                DrawOrderTimeline drawOrderTimeline = (DrawOrderTimeline)rawTimeline;
                float[] frames = drawOrderTimeline.frames;
                int frameCount = frames.length;
                for (int frame = 0; frame < frameCount; ++frame) {
                    float time = frames[frame];
                    Array<SlotModel> drawOrder = new Array<>(skeletonModel.slots.size);
                    int[] drawOrderToSetupIndex = drawOrderTimeline.intValues[frame];
                    if (drawOrderToSetupIndex == null) {
                        drawOrder.clear();
                        drawOrder.addAll(skeletonModel.slots);
                    } else {
                        drawOrder.size = skeletonModel.slots.size;
                        int slotCount = drawOrderToSetupIndex.length;
                        for (int i = 0; i < slotCount; ++i) {
                            drawOrder.set(i, skeletonModel.slots.get(drawOrderToSetupIndex[i]));
                        }
                    }
                    TimelineModel timelineModel = animationModel.getDrawOrderTimeline();
                    AnimationKey key = new AnimationKey(timelineModel);
                    key.time = time * skeletonModel.project.fps;
                    key.drawOrderOffsets = SkeletonSlotLookup.computeOffsets(skeletonModel.slots, drawOrder, new Array<>());
                    key.snapTime();
                    timelineModel.keys.add(key);
                }
                continue;
            }
            if (!(rawTimeline instanceof DeformTimeline)) continue;
            DeformTimeline deformTimeline = (DeformTimeline)rawTimeline;
            SlotModel slotModel = skeletonModel.slots.get(deformTimeline.slotIndex);
            Skin deformSkin = null;
            String deformAttachmentName = null;
            findDeformSkin: for (Skin skin : skeletonData.skins) {
                Array<SkinEntry> skinEntries = new Array<>();
                skin.getAttachments(deformTimeline.slotIndex, skinEntries);
                for (SkinEntry skinEntry : skinEntries) {
                    if (skinEntry.attachment != deformTimeline.vertexAttachment) continue;
                    deformSkin = skin;
                    deformAttachmentName = skinEntry.name;
                    break findDeformSkin;
                }
            }
            if (deformSkin == null) {
                throw new RuntimeException("Deform attachment not found in a skin: " + deformTimeline.vertexAttachment.getName());
            }
            VertexAttachmentModel vertexAttachmentModel;
            if (deformSkin.name.equals("default")) {
                vertexAttachmentModel = (VertexAttachmentModel)skeletonModel.findAttachmentModel(slotModel, deformTimeline.vertexAttachment.getName());
                if (vertexAttachmentModel == null) {
                    throw new RuntimeException("Deform attachment not found in default skin: " + deformTimeline.vertexAttachment.getName());
                }
            } else {
                SkinModel skinModel = (SkinModel)skeletonModel.skinsRoot.findItemByPath(deformSkin.name);
                if (skinModel == null) {
                    throw new RuntimeException("Deform attachment skin not found: " + deformSkin.name);
                }
                vertexAttachmentModel = (VertexAttachmentModel)skinModel.findPlaceholderAttachment(slotModel, deformAttachmentName);
                if (vertexAttachmentModel == null) {
                    throw new RuntimeException("Deform attachment not found: " + deformTimeline.vertexAttachment.getName() + "\nIn skin: " + deformSkin.name);
                }
            }
            TimelineModel timelineModel = animationModel.getDeformTimeline(slotModel.bone, slotModel, vertexAttachmentModel);
            float[] frames = deformTimeline.frames;
            int frameCount = frames.length;
            for (int frame = 0; frame < frameCount; ++frame) {
                float curve = deformTimeline.getCurveType(frame);
                float time = frames[frame];
                float[] deformVertices = deformTimeline.frameVertices[frame];
                if (deformTimeline.vertexAttachment != null && deformTimeline.vertexAttachment.bones != null) {
                    float[] weightedVertices = new float[vertexAttachmentModel.getDeformArraySize()];
                    int[] bones = deformTimeline.vertexAttachment.bones;
                    int vertexIndex = 0;
                    int boneDataIndex = 0;
                    int deformIndex = 0;
                    int boneDataLength = bones.length;
                    while (boneDataIndex < boneDataLength) {
                        int boneEnd = bones[boneDataIndex++] + boneDataIndex;
                        while (boneDataIndex < boneEnd) {
                            int boneSlot = vertexAttachmentModel.weights.bones.indexOf(skeletonModel.bones.get(bones[boneDataIndex]), true);
                            weightedVertices[vertexIndex * vertexAttachmentModel.weights.bones.size + (boneSlot << 1)] = deformVertices[deformIndex];
                            weightedVertices[vertexIndex * vertexAttachmentModel.weights.bones.size + (boneSlot << 1) + 1] = deformVertices[deformIndex + 1];
                            ++boneDataIndex;
                            deformIndex += 2;
                        }
                        vertexIndex += 2;
                    }
                    deformVertices = weightedVertices;
                    int vertexValueCount = vertexAttachmentModel.vertices.size;
                    for (vertexIndex = 0; vertexIndex < vertexValueCount; vertexIndex += 2) {
                        BoneModel firstBone = null;
                        float offsetX = 0.0f;
                        float offsetY = 0.0f;
                        int boneCount = vertexAttachmentModel.weights.bones.size;
                        int boneOffset = vertexIndex * boneCount;
                        for (int boneSlot = 0; boneSlot < boneCount; ++boneSlot, boneOffset += 2) {
                            offsetX = deformVertices[boneOffset];
                            offsetY = deformVertices[boneOffset + 1];
                            if (offsetX != 0.0f || offsetY != 0.0f) {
                                firstBone = vertexAttachmentModel.weights.bones.get(boneSlot);
                                break;
                            }
                        }
                        if (firstBone == null) continue;
                        boneOffset = vertexIndex * boneCount;
                        for (int boneSlot = 0; boneSlot < boneCount; ++boneSlot, boneOffset += 2) {
                            if (deformVertices[boneOffset] == 0.0f && deformVertices[boneOffset + 1] == 0.0f) {
                                BoneModel bone = vertexAttachmentModel.weights.bones.get(boneSlot);
                                Vector2 offset = firstBone.localToBoneLocal(bone, EditorGlobals.tempVec2A.set(offsetX, offsetY));
                                deformVertices[boneOffset] = offset.x;
                                deformVertices[boneOffset + 1] = offset.y;
                            }
                        }
                    }
                }
                AnimationKey key = new AnimationKey(timelineModel);
                key.deformOffsets = new SparseFloatArray();
                key.deformOffsets.setValues(deformVertices, deformVertices.length);
                if (!timelineModel.targetAttachment.weighted) {
                    int offsetCount = key.deformOffsets.size;
                    for (int i = 0; i < offsetCount; i += 2) {
                        key.deformOffsets.incr(i, -vertexAttachmentModel.vertices.get(i));
                        key.deformOffsets.incr(i + 1, -vertexAttachmentModel.vertices.get(i + 1));
                    }
                }
                key.time = time * skeletonModel.project.fps;
                key.curveType = CurveType.fromCurveValue(curve);
                if (key.curveType == CurveType.curve) {
                    key.setCurve(curvesByTimeline.get(deformTimeline).get(frame));
                }
                key.snapTime();
                timelineModel.keys.add(key);
            }
        }
        animationModel.validateLoaded();
        skeletonModel.animations.add(animationModel);
        EditorGlobals.refreshItemName(animationModel);
    }
}

