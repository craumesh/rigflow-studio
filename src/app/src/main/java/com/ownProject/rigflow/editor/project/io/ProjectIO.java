package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ShortArray;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.GraphPreset;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ExportAvi;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportMov;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportPsd;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.format.RigflowProjectFormat;
import com.ownProject.rigflow.editor.lib.kryo.CopyOnlyFieldSerializer;
import com.ownProject.rigflow.editor.lib.kryo.FloatArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.Kryo;
import com.ownProject.rigflow.editor.lib.kryo.KryoClassResolver;
import com.ownProject.rigflow.editor.lib.kryo.KryoColorSerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoException;
import com.ownProject.rigflow.editor.lib.kryo.KryoFloatArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoGdxArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoSparseFloatArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoInput;
import com.ownProject.rigflow.editor.lib.kryo.KryoIntArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoObjectMapSerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoReservedRegistrationSerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoOutput;
import com.ownProject.rigflow.editor.lib.kryo.KryoRegistration;
import com.ownProject.rigflow.editor.lib.kryo.KryoSerializer;
import com.ownProject.rigflow.editor.lib.kryo.KryoShortArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.LegacyFloatArraySerializer;
import com.ownProject.rigflow.editor.lib.kryo.MapReferenceResolver;
import com.ownProject.rigflow.editor.lib.kryo.TaggedFieldSerializer;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshWeights;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PlaceholderTimeline;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.PostLoadNormalizable;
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
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.packer.PackingMode;
import com.ownProject.rigflow.editor.packer.ResamplingFilter;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.editor.project.old.OldExportVideos;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SequencePlayMode;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tool.StoredSelectionItem;
import com.ownProject.rigflow.editor.tool.StoredVertexSelection;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class ProjectIO {
    /**
     * The ProjectIO whose readProject is running, or null. Set and put back on the main thread only (loading asserts it);
     * the static methods the models call while loading (loadVersion, addWarning, removeWithWarning, removePendingIndexUpdate,
     * countReadSkeleton) reach the loading ProjectIO through it, and do nothing for loading on other threads or outside a load.
     */
    private static ProjectIO loading;
    /** The load warnings of the last readProject of this ProjectIO, shown or logged (and cleared) by showWarnings/logWarnings. */
    private final Array<String> warnings = new Array<>();
    /** The project schema version of the file being read (or of the last one read). */
    private int version;
    /** The version string of the file being read (or of the last one read), null until its header was read. */
    public String versionString;
    /** The skeleton count in the header of the file being read, or the skeletons of the project being saved. */
    private int skeletonCount;
    private int readSkeletonCount;
    private int orphanedSkeletonCount;
    /** Items taken out of pendingIndexUpdates while validating: they are not validated (see readProject). */
    private final Set<Object> removedWhileValidating = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean validating;
    public final Kryo kryo;
    private final KryoOutput kryoOutput = new KryoOutput(2048, -1);
    private final KryoInput kryoInput = new KryoInput(2048) {
        @Override
        public float readFloat() throws KryoException {
            float value = super.readFloat();
            if (Float.isInfinite(value) || Float.isNaN(value)) {
                value = 0.0f;
            }
            return value;
        }
    };
    public Project project;
    Object copyTarget;
    Object pendingInstance;
    Array<PostLoadNormalizable> pendingNormalize = new Array<>(1024);
    Array<TooltipProvider> pendingIndexUpdates = new Array<>(1024);
    final Array<SlotModel> savedDrawOrder = new Array<>();

    public ProjectIO() {
        this.kryo = new Kryo(new KryoClassResolver(), new MapReferenceResolver()) {
            @Override
            public KryoSerializer createSerializer(Class type) {
                return new ProjectModelFieldSerializer(ProjectIO.this, type);
            }

            @Override
            public void reference(Object instance) {
                if (instance instanceof LegacyRegionRecord || instance instanceof LegacySkinPlaceholderRecord || instance instanceof LegacyBoundingBoxRecord || instance instanceof LegacyAnimationKeyRecord) {
                    if (pendingInstance == null) {
                        throw new IllegalStateException();
                    }
                    instance = pendingInstance;
                    pendingInstance = null;
                }
                super.reference(instance);
            }

            @Override
            public boolean isFinal(Class type) {
                if (type == TimelineGroupModel.class) {
                    return true;
                }
                return super.isFinal(type);
            }
        };

        // Group 1: Core Project, Collections & Primitives
        this.kryo.register(Project.class, new TaggedFieldSerializer(this.kryo, Project.class) {
            @Override
            public Object create(Kryo kryo, KryoInput kryoInput, Class cls) {
                ProjectIO.this.project = (Project)super.create(kryo, kryoInput, cls);
                return ProjectIO.this.project;
            }

            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                Project project = (Project)super.readObject(kryo, kryoInput, cls);
                if (ProjectIO.this.version >= 4) {
                    project.storedSelections = (Array[])kryo.readObject(kryoInput, Array[].class);
                }
                project.migrateLegacySettings();
                return project;
            }

            @Override
            public void write(Kryo kryo, KryoOutput kryoOutput, Object project) {
                ProjectIO.this.project = (Project)project;
                ProjectIO.this.project.lastExportPath = "1.0.0";
                super.write(kryo, kryoOutput, project);
                kryo.writeObject(kryoOutput, ProjectIO.this.project.storedSelections);
            }
        });
        this.kryo.register(Array.class, new KryoGdxArraySerializer());
        this.kryo.register(IntArray.class, new KryoIntArraySerializer());
        KryoFloatArraySerializer floatArraySerializer = new KryoFloatArraySerializer();
        this.kryo.register(FloatArray.class, floatArraySerializer);
        this.kryo.register(ShortArray.class, new KryoShortArraySerializer());
        this.kryo.register(SparseFloatArray.class, new KryoSparseFloatArraySerializer());
        this.kryo.register(ObjectMap.class, new KryoObjectMapSerializer());
        this.kryo.register(Color.class, new KryoColorSerializer() {
            @Override
            public Object copy(Kryo kryo, Object original) {
                Color color = (Color)original;
                Color copy = copyTarget != null ? (Color)copyTarget : new Color();
                copy.set(color);
                return copy;
            }
        });
        this.kryo.register(Vector3.class, new KryoSerializer() {
            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                Vector3 vector = new Vector3();
                vector.x = kryoInput.readFloat();
                vector.y = kryoInput.readFloat();
                vector.z = kryoInput.readFloat();
                return vector;
            }

            public void write(Kryo kryo, KryoOutput kryoOutput, Object object) {
                Vector3 vector = (Vector3)object;
                kryoOutput.writeFloat(vector.x);
                kryoOutput.writeFloat(vector.y);
                kryoOutput.writeFloat(vector.z);
            }
        });
        this.kryo.register(Matrix3.class, new KryoSerializer() {
            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                if (ProjectIO.this.version <= 6) {
                    kryoInput.readVarInt(true);
                }
                Matrix3 matrix = new Matrix3();
                matrix.val[0] = kryoInput.readFloat();
                matrix.val[1] = kryoInput.readFloat();
                matrix.val[2] = kryoInput.readFloat();
                matrix.val[3] = kryoInput.readFloat();
                matrix.val[4] = kryoInput.readFloat();
                matrix.val[5] = kryoInput.readFloat();
                matrix.val[6] = kryoInput.readFloat();
                matrix.val[7] = kryoInput.readFloat();
                matrix.val[8] = kryoInput.readFloat();
                return matrix;
            }

            public void write(Kryo kryo, KryoOutput kryoOutput, Object object) {
                Matrix3 matrix = (Matrix3)object;
                kryoOutput.writeFloat(matrix.val[0]);
                kryoOutput.writeFloat(matrix.val[1]);
                kryoOutput.writeFloat(matrix.val[2]);
                kryoOutput.writeFloat(matrix.val[3]);
                kryoOutput.writeFloat(matrix.val[4]);
                kryoOutput.writeFloat(matrix.val[5]);
                kryoOutput.writeFloat(matrix.val[6]);
                kryoOutput.writeFloat(matrix.val[7]);
                kryoOutput.writeFloat(matrix.val[8]);
            }
        });
        this.kryo.register(float[].class, new FloatArraySerializer());
        this.kryo.registerClass(String[].class);
        this.kryo.registerClass(Array[].class);
        this.kryo.registerClass(Class.class);

        // Group 2: Skeleton & Hierarchy Models
        this.kryo.register(SkeletonModel.class, new ProjectModelFieldSerializer(this, SkeletonModel.class) {
            @Override
            public void write(Kryo kryo, KryoOutput output, Object target) {
                SkeletonModel skeletonModel = (SkeletonModel)target;
                if (!project.skeletons.contains(skeletonModel, true)) {
                    ++ProjectIO.this.orphanedSkeletonCount;
                }
                savedDrawOrder.clear();
                savedDrawOrder.addAll(skeletonModel.drawOrder);
                skeletonModel.drawOrder.clear();
                try {
                    super.write(kryo, output, skeletonModel);
                } finally {
                    skeletonModel.drawOrder.addAll(savedDrawOrder);
                }
            }
        });
        this.kryo.registerClass(BoneModel.class);
        this.kryo.registerClass(SlotModel.class);
        this.kryo.registerClass(SkinModel.class);
        this.kryo.registerClass(TreeFolderModel.class);
        this.kryo.registerClass(TreeFolderNodeModel.class);
        this.kryo.registerClass(SkeletonSlotLookup.class);

        // Group 3: Attachment & Vertex Geometry Models
        this.kryo.registerClass(AttachmentModel.class);
        this.kryo.registerClass(RegionAttachmentModel.class);
        this.kryo.registerClass(SkinPlaceholderModel.class);
        this.kryo.registerClass(MeshAttachmentModel.class);
        this.kryo.registerClass(BoundingBoxAttachmentModel.class);
        this.kryo.registerClass(PathAttachmentModel.class);
        this.kryo.registerClass(PointAttachmentModel.class);
        this.kryo.registerClass(ClippingAttachmentModel.class);
        this.kryo.registerClass(SkeletonAttachmentModel.class);
        KryoRegistration weightReg = this.kryo.registerClass(WeightVertex.class);
        ((TaggedFieldSerializer)weightReg.serializer).getField("floatItems").setSerializer(new LegacyFloatArraySerializer(this, floatArraySerializer));
        this.kryo.registerClass(MeshWeights.class);
        this.kryo.registerClass(WeightedVertexData.class);
        this.kryo.registerClass(VertexSelection.class);

        // Group 4: Constraints & Enums
        this.kryo.registerClass(IkConstraintModel.class);
        this.kryo.registerClass(TransformConstraintModel.class);
        this.kryo.registerClass(PathConstraintModel.class);
        this.kryo.registerClass(TransformMode.class);
        this.kryo.registerClass(BlendMode.class);
        this.kryo.registerClass(PositionMode.class);
        this.kryo.registerClass(SpacingMode.class);
        this.kryo.registerClass(RotateMode.class);

        // Group 5: Animations, Events & Timelines
        this.kryo.registerClass(AnimationModel.class);
        this.kryo.registerClass(TimelineGroupModel.class);
        this.kryo.registerClass(TimelineModel.class);
        this.kryo.register(AnimationKey.class, new ProjectModelFieldSerializer(this, AnimationKey.class) {
            @Override
            public void write(Kryo kryo, KryoOutput kryoOutput, Object model) {
                AnimationKey animationKey = (AnimationKey)model;
                if (animationKey.timeline.timelineClass == TwoColorTimeline.class) {
                    animationKey.value1 = animationKey.color.toFloatBits();
                    animationKey.value2 = animationKey.darkColor.toFloatBits();
                    animationKey.value3 = animationKey.color.a;
                }
                super.write(kryo, kryoOutput, animationKey);
            }

            @Override
            public Object create(Kryo kryo, KryoInput kryoInput, Class type) {
                return new AnimationKey();
            }
        });
        this.kryo.registerClass(EventModel.class);
        this.kryo.registerClass(EventKey.class);
        this.kryo.registerClass(CurveType.class);
        this.kryo.registerClass(SequencePlayMode.class);
        this.kryo.register(ScaleTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(TranslateTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(RotateTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(ShearTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(AttachmentTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(ColorTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(TwoColorTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(DeformTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(DrawOrderTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(EventTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(IkConstraintTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(TransformConstraintTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(PathConstraintSpacingTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(PathConstraintPositionTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(PathConstraintMixTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(PlaceholderTimeline.class, new KryoReservedRegistrationSerializer());
        this.kryo.register(LegacyFlipYTimeline.class, new KryoReservedRegistrationSerializer());

        // Group 6: Export, Packer, Editor Settings & Migration Helpers
        this.kryo.registerClass(ExportJson.class);
        this.kryo.registerClass(ExportBinary.class);
        this.kryo.registerClass(ExportApng.class);
        this.kryo.registerClass(ExportGif.class);
        this.kryo.registerClass(ExportJpeg.class);
        this.kryo.registerClass(ExportPng.class);
        this.kryo.registerClass(ExportAvi.class);
        this.kryo.registerClass(ExportMov.class);
        this.kryo.registerClass(ExportPsd.class);
        this.kryo.registerClass(ExportOutputType.class);
        this.kryo.registerClass(ExportScopeType.class);
        this.kryo.registerClass(RigflowPackerSettings.class);
        this.kryo.registerClass(PackingMode.class);
        this.kryo.registerClass(TextureFilter.class);
        this.kryo.registerClass(TextureWrap.class);
        this.kryo.registerClass(Format.class);
        this.kryo.registerClass(ResamplingFilter.class);
        this.kryo.registerClass(ResamplingFilter[].class);
        this.kryo.register(GraphPreset.class, new CopyOnlyFieldSerializer(this.kryo, GraphPreset.class));
        this.kryo.registerClass(RecentPaths.class);
        this.kryo.registerClass(RecentPath.class);
        this.kryo.registerClass(RecentPathType.class);
        this.kryo.registerClass(StoredSelectionItem.class);
        this.kryo.registerClass(StoredVertexSelection.class);
        this.kryo.registerClass(OldExportJson.class);
        this.kryo.registerClass(OldExportBinary.class);
        this.kryo.registerClass(OldExportImages.class);
        this.kryo.registerClass(OldExportVideos.class);
        KryoRegistration slotDataReg = this.kryo.register(LegacyRegionRecord.class, new ProjectModelFieldSerializer(this, LegacyRegionRecord.class) {
            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                RegionAttachmentModel regionAttachment = new RegionAttachmentModel();
                pendingInstance = regionAttachment;
                LegacyRegionRecord record = (LegacyRegionRecord)super.readObject(kryo, kryoInput, LegacyRegionRecord.class);
                record.toRegionAttachment(regionAttachment);
                return regionAttachment;
            }
        });
        ((TaggedFieldSerializer)slotDataReg.serializer).getField("placeholder").setSerializer(new LegacySkinPlaceholderSerializer(this));
        this.kryo.register(LegacyAnimationKeyRecord.class, new ProjectModelFieldSerializer(this, LegacyAnimationKeyRecord.class) {
            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                AnimationKey animationKey = new AnimationKey();
                pendingInstance = animationKey;
                LegacyAnimationKeyRecord record = (LegacyAnimationKeyRecord)super.readObject(kryo, kryoInput, LegacyAnimationKeyRecord.class);
                record.setAnimationKey(animationKey);
                return animationKey;
            }
        });
        this.kryo.register(LegacySkinPlaceholderRecord.class, new LegacySkinPlaceholderSerializer(this));
        this.kryo.register(LegacyBoundingBoxRecord.class, new ProjectModelFieldSerializer(this, LegacyBoundingBoxRecord.class) {
            @Override
            public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
                BoundingBoxAttachmentModel boundingBox = new BoundingBoxAttachmentModel();
                pendingInstance = boundingBox;
                LegacyBoundingBoxRecord record = (LegacyBoundingBoxRecord)super.readObject(kryo, kryoInput, LegacyBoundingBoxRecord.class);
                record.applyToBoundingBox(boundingBox);
                boundingBox.resetWeights();
                boundingBox.weights.addBone(boundingBox.slot.bone, 1.0f, false);
                return boundingBox;
            }
        });
    }

    public String[] listBackupFiles() {
        File backupDir = EditorGlobals.getUserDataFile("backup");
        if (!backupDir.isDirectory()) {
            backupDir.delete();
            backupDir.mkdirs();
        }
        String[] stringArray = backupDir.list();
        if (stringArray == null) {
            return new String[0];
        }
        return stringArray;
    }

    public String findBackupPrefix(String[] backupFiles, String baseName, boolean reuseLast) {
        String numberedName = baseName + '-';
        int number = 0;
        String prefix;
        boolean taken;
        do {
            prefix = numberedName + ++number;
            taken = false;
            for (String fileName : backupFiles) {
                if (fileName.startsWith(prefix)) {
                    taken = true;
                    break;
                }
            }
        } while (taken);
        if (reuseLast && number > 1) {
            return numberedName + (number - 1) + '-';
        }
        return prefix + '-';
    }

    public boolean backupProject(Project project, String[] backupFiles) {
        long stateHash = UndoManager.getStateHash();
        if (stateHash == project.backedUpStateHash) {
            return false;
        }
        if (project.filePath == null) {
            return false;
        }
        if (project.filePath.length() == 0) {
            return false;
        }
        FileHandle projectFile = new FileHandle(project.filePath);
        if (!projectFile.exists()) {
            return false;
        }
        String prefix = this.findBackupPrefix(backupFiles, projectFile.nameWithoutExtension(), false);
        FileHandle backupFile = new FileHandle(EditorGlobals.getUserDataFile("backup/" + prefix + "1.0.0." + projectFile.extension()).getAbsolutePath());
        project.backedUpStateHash = stateHash;
        project.lastCheckedStateHash = stateHash;
        try {
            new FileHandle(project.filePath).copyTo(backupFile);
            return true;
        }
        catch (Throwable e) {
            EditorGlobals.logError("Unable to save backup project file: " + backupFile, e);
            return false;
        }
    }

    public boolean saveProject(Project project, FileHandle file, boolean createBackup) throws IOException {
        if (createBackup) {
            this.backupProject(project, this.listBackupFiles());
        }
        EditorGlobals.assertMainThread();
        this.orphanedSkeletonCount = 0;
        this.skeletonCount = project.skeletons.size;
        project.storeViewState();
        byte[] framedBytes;
        try {
            ByteArrayOutputStream rawBuffer = new ByteArrayOutputStream(4096);
            KryoOutput kryoOutput = this.kryoOutput;
            this.kryoOutput.outputStream = rawBuffer;
            kryoOutput.position = 0;
            kryoOutput.flushedTotal = 0;
            this.kryoOutput.writeVarInt(RigflowProjectFormat.SCHEMA_VERSION_CODE, true);
            this.kryoOutput.writeString(RigflowProjectFormat.SCHEMA_VERSION_STRING);
            this.kryoOutput.writeVarInt(project.skeletons.size, true);
            this.kryo.reset();
            this.kryo.writeObject(this.kryoOutput, project);
            this.kryo.reset();
            this.kryoOutput.flush();
            framedBytes = RigflowProjectFormat.wrapPayload(rawBuffer.toByteArray(), project.skeletons.size);
            this.project = null;
            if (this.orphanedSkeletonCount > 0) {
                EditorGlobals.logWarning("Project has orphaned skeletons: " + this.orphanedSkeletonCount);
                if (!EditorGlobals.editor.headlessFlag) {
                    EditorGlobals.ui.showToast("WARNING: Project has orphaned skeletons.");
                }
            }
        }
        finally {
            StreamUtils.closeQuietly(this.kryoOutput);
            project.restoreCameraPosition();
        }
        try {
            // replaced in one step: when this fails the previous project file is left as it was
            AtomicFiles.write(file.file(), framedBytes);
        }
        catch (Throwable e) {
            EditorGlobals.logWarning("Unable to write to destination: " + file, e);
            return false;
        }
        try {
            ProjectSidecarStore.saveSidecarFor(project, file);
        } catch (Throwable e) {
            EditorGlobals.logWarning("Unable to write sidecar file for: " + file, e);
        }
        return true;
    }

    public Object copyObject(Object original) {
        EditorGlobals.assertMainThread();
        try {
            return this.copyObjectCore(original);
        }
        catch (OutOfMemoryError outOfMemoryError) {
            UndoManager.trimHistory(100);
            EditorGlobals.forceGarbageCollection();
            try {
                return this.copyObjectCore(original);
            }
            catch (OutOfMemoryError retryError) {
                UndoManager.trimHistory(0);
                EditorGlobals.forceGarbageCollection();
                return this.copyObjectCore(original);
            }
        }
    }

    private Object copyObjectCore(Object original) {
        if (original instanceof FloatArray) {
            return new FloatArray((FloatArray)original);
        }
        if (original instanceof AnimationKey) {
            AnimationKey animationKey = (AnimationKey)original;
            AttachmentModel attachment = animationKey.attachmentModel;
            animationKey.attachmentModel = null;
            AnimationKey copiedKey = new AnimationKey(animationKey, animationKey.timelineGroupModel, animationKey.timeline);
            copiedKey.attachmentModel = attachment;
            animationKey.attachmentModel = attachment;
            return copiedKey;
        }
        if (original instanceof Array) {
            return new Array((Array)original);
        }
        if (original instanceof IntArray) {
            return new IntArray((IntArray)original);
        }
        if (original instanceof SparseFloatArray) {
            return new SparseFloatArray((SparseFloatArray)original);
        }
        if (original.getClass() == float[].class) {
            int length = ((float[])original).length;
            float[] floatsCopy = new float[length];
            EditorGlobals.arrayCopy(original, 0, floatsCopy, 0, length);
            return floatsCopy;
        }
        if (original instanceof ShortArray) {
            return new ShortArray((ShortArray)original);
        }
        this.kryo.reset();
        Object copy = this.kryo.copyShallow(original);
        this.kryo.reset();
        return copy;
    }

    public void copyInto(Object source, Object target) {
        EditorGlobals.assertMainThread();
        if (source instanceof FloatArray) {
            FloatArray floatArray = (FloatArray)target;
            floatArray.size = 0;
            floatArray.addAll((FloatArray)source);
            return;
        }
        if (source instanceof AnimationKey) {
            AnimationKey animationKey = (AnimationKey)target;
            animationKey.copyFrom((AnimationKey)source);
            return;
        }
        if (source instanceof Array) {
            Array array = (Array)target;
            array.clear();
            array.addAll((Array)source);
            return;
        }
        if (source instanceof IntArray) {
            IntArray intArray = (IntArray)target;
            intArray.size = 0;
            intArray.addAll((IntArray)source);
            return;
        }
        if (source instanceof SparseFloatArray) {
            ((SparseFloatArray)target).copyFrom((SparseFloatArray)source);
            return;
        }
        if (source.getClass() == float[].class) {
            EditorGlobals.arrayCopy(source, 0, target, 0, ((float[])source).length);
            return;
        }
        if (source instanceof ShortArray) {
            ShortArray shortArray = (ShortArray)target;
            shortArray.size = 0;
            shortArray.addAll((ShortArray)source);
            return;
        }
        this.copyTarget = target;
        this.kryo.reset();
        this.kryo.copyShallow(source);
        this.kryo.reset();
        this.copyTarget = null;
    }

    public Project loadProject(FileHandle fileHandle) throws Exception {
        try {
            this.warnings.clear();
            InputStream inputStream = null;
            Project project;
            try {
                inputStream = fileHandle.read();
                ByteArrayOutputStream fileBuf = new ByteArrayOutputStream(4096);
                byte[] copyBuf = new byte[4096];
                int readCount;
                while ((readCount = inputStream.read(copyBuf)) != -1) {
                    fileBuf.write(copyBuf, 0, readCount);
                }
                RigflowProjectFormat.UnwrappedProject unwrapped = RigflowProjectFormat.unwrapPayload(fileBuf.toByteArray());
                this.kryoInput.inputStream = new ByteArrayInputStream(unwrapped.rawPayload);
                this.kryoInput.limit = 0;
                this.kryoInput.position = 0;
                this.kryoInput.total = 0;
                try {
                    project = this.readProject();
                }
                catch (Throwable e) {
                    String errorDetails = this.versionString == null ? "" : "\nProject version: " + this.versionString + "\nRigflow version: " + RigflowProjectFormat.SCHEMA_VERSION_STRING;
                    throw new RuntimeException("Not a valid RigFlow project file: " + fileHandle + errorDetails, e);
                }
            }
            finally {
                StreamUtils.closeQuietly(inputStream);
            }
            if (project == null) {
                String versionDetails = this.versionString == null ? "" : "\nProject version: " + this.versionString + "\nRigflow version: 1.0.0";
                throw new RuntimeException("Not a valid project file: " + fileHandle + versionDetails);
            }
            project.setFilePath(fileHandle.path());
            try {
                ProjectSidecarStore.loadSidecarFor(project, fileHandle);
            } catch (Throwable e) {
                EditorGlobals.logWarning("Unable to load sidecar file for: " + fileHandle, e);
            }
            if (!EditorGlobals.commandLine.headless) {
                for (SkeletonModel skeletonModel : project.skeletons) {
                    skeletonModel.updateWorldTransform();
                }
            }
            return project;
        }
        catch (Throwable e) {
            RecentPaths.removeRecentPathInternal(RecentPathType.projectFile, false, fileHandle.file().getAbsolutePath(), null, false, false);
            throw e;
        }
    }

    private Project readProject() {
        EditorGlobals.assertMainThread();
        boolean wasUndoDisabled = UndoManager.isDisabled();
        UndoManager.setDisabled(true);
        ProjectIO previousLoading = loading;
        loading = this;
        this.versionString = null;
        this.skeletonCount = 0;
        this.readSkeletonCount = 0;
        try {
            this.version = this.kryoInput.readVarInt(true);
            if (this.version > RigflowProjectFormat.SCHEMA_VERSION_CODE) {
                throw new RuntimeException("Unknown RigFlow project schema version: " + this.version);
            }
            this.versionString = this.kryoInput.readString();
            this.skeletonCount = this.kryoInput.readVarInt(true);
            this.pendingNormalize.clear();
            this.pendingIndexUpdates.clear();
            this.kryo.reset();
            Project project = (Project)this.kryo.readObject(this.kryoInput, Project.class);
            this.kryo.reset();
            this.kryoInput.close();
            this.project = null;
            if (project == null) {
                return null;
            }
            for (PostLoadNormalizable elem : this.pendingNormalize) {
                elem.normalizeLoaded();
            }
            this.pendingNormalize.clear();
            // Validating an item may take other items out of pendingIndexUpdates (removePendingIndexUpdate). The loop goes over
            // a copy, so taking out an item that was validated already does not make it skip the next one, and leaves out the
            // items taken out while validating.
            Array<TooltipProvider> toValidate = new Array<>(this.pendingIndexUpdates);
            this.removedWhileValidating.clear();
            this.validating = true;
            try {
                for (int i = 0, n = toValidate.size; i < n; ++i) {
                    TooltipProvider elem = toValidate.get(i);
                    if (this.removedWhileValidating.contains(elem)) continue;
                    elem.validateLoaded();
                }
            }
            finally {
                this.validating = false;
                this.removedWhileValidating.clear();
            }
            this.pendingIndexUpdates.clear();
            if (this.version < 6) {
                int numSkeletons = project.skeletons.size;
                for (int j = 0; j < numSkeletons; ++j) {
                    SkeletonModel skeletonModel = project.skeletons.get(j);
                    int numSkins = skeletonModel.skins.size;
                    for (int k = 0; k < numSkins; ++k) {
                        SkinModel skinModel = skeletonModel.skins.get(k);
                        for (int attachmentIndex = skinModel.attachments.size - 1; attachmentIndex >= 0; --attachmentIndex) {
                            AttachmentModel attachment = skinModel.attachments.get(attachmentIndex);
                            if (attachment.skinPlaceholder != null) continue;
                            ProjectIO.removeWithWarning(attachment, "Removed orphaned attachment: " + EditorGlobals.describeAttachment(attachment));
                            skinModel.attachments.removeIndex(attachmentIndex);
                        }
                    }
                }
            }
            if (this.readSkeletonCount > project.skeletons.size) {
                ProjectIO.addWarning("Project has orphaned skeletons: " + (this.readSkeletonCount - project.skeletons.size));
            }
            return project;
        }
        finally {
            this.savedDrawOrder.clear();
            loading = previousLoading;
            UndoManager.setDisabled(wasUndoDisabled);
        }
    }

    /** The ProjectIO loading on this thread: the one whose readProject runs, when this is the main thread. */
    private static ProjectIO loadingHere() {
        ProjectIO io = loading;
        if (io == null) {
            return null;
        }
        Editor editor = EditorGlobals.editor;
        if (editor == null || editor.headlessFlag || editor.mainThread == Thread.currentThread()) {
            return io;
        }
        return null;
    }

    /** The schema version of the file being loaded; outside a load, the current schema version. */
    public static int loadVersion() {
        ProjectIO io = ProjectIO.loadingHere();
        return io == null ? RigflowProjectFormat.SCHEMA_VERSION_CODE : io.version;
    }

    /** Runs the body as if a file of this schema version were being loaded by a new ProjectIO (for tests of the load steps). */
    static void runAsLoading(int version, Runnable body) {
        ProjectIO io = new ProjectIO();
        io.version = version;
        ProjectIO previousLoading = loading;
        loading = io;
        try {
            body.run();
        }
        finally {
            loading = previousLoading;
        }
    }

    /** Counts a skeleton created while loading (SkeletonModel's constructor), to report skeletons the project does not hold. */
    public static void countReadSkeleton() {
        ProjectIO io = ProjectIO.loadingHere();
        if (io != null) {
            ++io.readSkeletonCount;
        }
    }

    /**
     * Whether the skeleton name belongs in item descriptions of this project because of the file it is read from: the project
     * is the one being read by the loading ProjectIO (or, outside a load, by the editor's) and the file header counts more than
     * one skeleton. While a project is read, its skeletons are not in project.skeletons yet.
     */
    public static boolean readsProjectOfSkeletons(Project project) {
        ProjectIO io = ProjectIO.loadingHere();
        if (io == null) {
            io = EditorGlobals.editor == null ? null : EditorGlobals.editor.projectIO;
        }
        return io != null && project == io.project && io.skeletonCount > 1;
    }

    /** Logs the message; while loading, also adds it to the load warnings of the loading ProjectIO. */
    public static synchronized void addWarning(String message) {
        EditorGlobals.logWarning(message);
        ProjectIO io = ProjectIO.loadingHere();
        if (io != null) {
            io.warnings.add(message);
        }
    }

    public static synchronized void removeWithWarning(Object item, String message) {
        ProjectIO.removePendingIndexUpdate(item);
        ProjectIO.addWarning(message);
    }

    /** While loading, takes the item out of the items the loading ProjectIO validates at the end of the load. */
    public static synchronized void removePendingIndexUpdate(Object item) {
        ProjectIO io = ProjectIO.loadingHere();
        if (io != null && item instanceof TooltipProvider) {
            io.pendingIndexUpdates.removeValue((TooltipProvider)item, true);
            if (io.validating) {
                io.removedWhileValidating.add(item);
            }
        }
    }

    /** Shows the warnings of the last load in a dialog, if there are any, and clears them. */
    public synchronized void showWarnings() {
        if (this.warnings.isEmpty()) {
            return;
        }
        EditorGlobals.logWarning("The project loaded with warnings.");
        String warningText = this.warnings.toString("\n").trim();
        new MessageDetailsDialog(EditorGlobals.localize("Project warnings"), EditorGlobals.localize("The project was loaded with the following warnings:"), warningText, true, true).show(EditorGlobals.stage);
        this.warnings.clear();
    }

    /** Logs the warnings of the last load, if there are any, and clears them. */
    public synchronized void logWarnings() {
        if (this.warnings.isEmpty()) {
            return;
        }
        EditorGlobals.logWarning("The project loaded with warnings:");
        EditorGlobals.logInfo(this.warnings.toString("\n").trim());
        this.warnings.clear();
    }

    public static class LegacyBoundingBoxRecord {
        @ModelField(id=9001, group="legacy")
        @Deprecated
        public int legacyIntValue;
        @ModelField(id=1001, group="identity")
        public SlotModel slotModel;
        @ModelField(id=1002, group="identity")
        public String name;
        @ModelField(id=1003, group="identity")
        public boolean visible = true;
        @ModelField(id=1004, group="identity")
        public boolean selectable = true;
        @ModelField(id=1005, group="identity")
        public SkinPlaceholderModel skinPlaceholderModel;
        @ModelField(id=1006, group="identity")
        public boolean exportEnabled = true;
        @ModelField(id=1007, group="identity")
        public float[] vertices = new float[0];
        @ModelField(id=1008, group="identity")
        public float rotation;
        @ModelField(id=1009, group="identity")
        public float scaleX = 1.0f;
        @ModelField(id=1010, group="identity")
        public float scaleY = 1.0f;

        public BoundingBoxAttachmentModel applyToBoundingBox(BoundingBoxAttachmentModel boundingBox) {
            boundingBox.slot = this.slotModel;
            boundingBox.name = this.name;
            if (this.visible) {
                this.slotModel.animateAttachment = boundingBox;
            }
            if (this.selectable) {
                this.slotModel.activeAttachment = boundingBox;
            }
            boundingBox.skinPlaceholder = this.skinPlaceholderModel;
            boundingBox.exportEnabled = this.exportEnabled;
            boundingBox.vertices.addAll(this.vertices);
            boundingBox.hullLength = this.vertices.length;
            boundingBox.rotation = boundingBox.animateRotation = this.rotation;
            boundingBox.scaleX = boundingBox.animateScaleX = this.scaleX;
            boundingBox.setupScaleY = boundingBox.animateScaleY = this.scaleY;
            int edgeLimit = boundingBox.hullLength - 2;
            for (int j = 0; j < edgeLimit; j += 2) {
                int vertexIndex = j;
                boundingBox.edges.add(vertexIndex, vertexIndex + 2);
            }
            boundingBox.edges.add(0, boundingBox.hullLength - 2);
            return boundingBox;
        }
    }
}
