package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.PostLoadNormalizable;
import java.lang.reflect.Field;
import java.util.Arrays;

public class RigflowPackerSettings implements PostLoadNormalizable {
    @ModelField(id=5001, group="settings")
    public boolean stripWhitespaceX = true;
    @ModelField(id=5002, group="settings")
    public boolean stripWhitespaceY = true;
    @ModelField(id=5003, group="settings")
    public boolean rotation = true;
    @ModelField(id=5004, group="settings")
    public boolean alias = true;
    @ModelField(id=5005, group="settings")
    public boolean ignoreBlankImages;
    @ModelField(id=5006, group="settings")
    public int alphaThreshold = 3;
    @ModelField(id=5007, group="settings")
    public int minWidth = 16;
    @ModelField(id=5008, group="settings")
    public int minHeight = 16;
    @ModelField(id=5009, group="settings")
    public int maxWidth = 2048;
    @ModelField(id=5010, group="settings")
    public int maxHeight = 2048;
    @ModelField(id=5011, group="settings")
    public boolean pot;
    @ModelField(id=5012, group="settings")
    public boolean multipleOfFour;
    @ModelField(id=5013, group="settings")
    public boolean square;
    @ModelField(id=5014, group="settings")
    public String outputFormat = "png";
    @ModelField(id=5015, group="settings")
    public float jpegQuality = 0.9f;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public boolean grid;
    @ModelField(id=5016, group="settings")
    public boolean premultiplyAlpha = true;
    @ModelField(id=5017, group="settings")
    public boolean bleed;
    @ModelField(id=5018, group="settings")
    public float[] scale = new float[]{1.0f};
    @ModelField(id=5019, group="settings")
    public String[] scaleSuffix = new String[]{""};
    @ModelField(id=5020, group="settings")
    public ResamplingFilter[] scaleResampling = new ResamplingFilter[]{ResamplingFilter.bicubic};
    @ModelField(id=5021, group="settings")
    public int paddingX = 2;
    @ModelField(id=5022, group="settings")
    public int paddingY = 2;
    @ModelField(id=5023, group="settings")
    public boolean edgePadding = true;
    @ModelField(id=5024, group="settings")
    public boolean duplicatePadding;
    @ModelField(id=5025, group="settings")
    public TextureFilter filterMin = TextureFilter.Linear;
    @ModelField(id=5026, group="settings")
    public TextureFilter filterMag = TextureFilter.Linear;
    @ModelField(id=5027, group="settings")
    public TextureWrap wrapX = TextureWrap.ClampToEdge;
    @ModelField(id=5028, group="settings")
    public TextureWrap wrapY = TextureWrap.ClampToEdge;
    @ModelField(id=5029, group="settings")
    public Format format = Format.RGBA8888;
    @ModelField(id=5030, group="settings")
    public String atlasExtension = ".atlas";
    @ModelField(id=5031, group="settings")
    public boolean combineSubdirectories;
    @ModelField(id=5032, group="settings")
    public boolean flattenPaths;
    @ModelField(id=5033, group="settings")
    public boolean useIndexes;
    @ModelField(id=5034, group="settings")
    public boolean debug;
    @ModelField(id=5035, group="settings")
    public boolean fast;
    @ModelField(id=5036, group="settings")
    public boolean limitMemory = true;
    // Legacy flag that is read but never used. The name is kept on purpose: it is the key in saved packer and
    // export settings files and in pack.json files, whose loaders (createPrefsJson, ImageFileProcessor's Json)
    // reject unknown keys, so renaming the field would make those files fail to load. Deprecated fields are not
    // written (setIgnoreDeprecated).
    @Deprecated
    @ModelField(id=9002, group="legacy")
    public boolean ignored1;
    @ModelField(id=5037, group="settings")
    public boolean currentProject = true;
    @ModelField(id=5038, group="settings")
    public PackingMode packing = PackingMode.rectangles;
    public boolean silent;
    public boolean ignore;
    public int bleedIterations = 2;
    @Deprecated
    public String name;

    public RigflowPackerSettings() {
    }

    public RigflowPackerSettings(RigflowPackerSettings source) {
        this.stripWhitespaceX = source.stripWhitespaceX;
        this.stripWhitespaceY = source.stripWhitespaceY;
        this.rotation = source.rotation;
        this.alias = source.alias;
        this.ignoreBlankImages = source.ignoreBlankImages;
        this.alphaThreshold = source.alphaThreshold;
        this.minWidth = source.minWidth;
        this.minHeight = source.minHeight;
        this.maxWidth = source.maxWidth;
        this.maxHeight = source.maxHeight;
        this.pot = source.pot;
        this.multipleOfFour = source.multipleOfFour;
        this.square = source.square;
        this.outputFormat = source.outputFormat;
        this.jpegQuality = source.jpegQuality;
        this.grid = source.grid;
        this.premultiplyAlpha = source.premultiplyAlpha;
        this.bleed = source.bleed;
        this.scale = Arrays.copyOf(source.scale, source.scale.length);
        this.scaleSuffix = Arrays.copyOf(source.scaleSuffix, source.scaleSuffix.length);
        this.scaleResampling = Arrays.copyOf(source.scaleResampling, source.scaleResampling.length);
        this.paddingX = source.paddingX;
        this.paddingY = source.paddingY;
        this.edgePadding = source.edgePadding;
        this.duplicatePadding = source.duplicatePadding;
        this.filterMin = source.filterMin;
        this.filterMag = source.filterMag;
        this.wrapX = source.wrapX;
        this.wrapY = source.wrapY;
        this.format = source.format;
        this.atlasExtension = source.atlasExtension;
        this.combineSubdirectories = source.combineSubdirectories;
        this.flattenPaths = source.flattenPaths;
        this.useIndexes = source.useIndexes;
        this.debug = source.debug;
        this.fast = source.fast;
        this.limitMemory = source.limitMemory;
        this.currentProject = source.currentProject;
        this.packing = source.packing;
        this.silent = source.silent;
        this.ignore = source.ignore;
        this.bleedIterations = source.bleedIterations;
    }

    @Override
    public void normalizeLoaded() {
        if (this.grid) {
            this.packing = PackingMode.grid;
        }
        this.ignore = false;
        // Settings saved by the packer settings dialog before it dropped its empty scale fields hold scales of 0.
        this.removeEmptyScales();
    }

    /**
     * Removes the scales of 0 (an empty scale field in the packer settings dialog) with their suffix and resampling. If
     * none is left, the single scale 1 is used. Arrays of different lengths, or a missing one, are left as they are: they
     * come from a settings file written by hand, and packing reports them.
     */
    public final void removeEmptyScales() {
        if (this.scale == null || this.scaleSuffix == null || this.scaleResampling == null) {
            return;
        }
        int count = this.scale.length;
        if (this.scaleSuffix.length != count || this.scaleResampling.length != count) {
            return;
        }
        int kept = 0;
        for (int i = 0; i < count; ++i) {
            if (this.scale[i] == 0.0f) continue;
            this.scale[kept] = this.scale[i];
            this.scaleSuffix[kept] = this.scaleSuffix[i];
            this.scaleResampling[kept] = this.scaleResampling[i];
            ++kept;
        }
        if (kept == count) {
            return;
        }
        if (kept == 0) {
            this.scale = new float[]{1.0f};
            this.scaleSuffix = new String[]{""};
            this.scaleResampling = new ResamplingFilter[]{ResamplingFilter.bicubic};
            return;
        }
        this.scale = Arrays.copyOf(this.scale, kept);
        this.scaleSuffix = Arrays.copyOf(this.scaleSuffix, kept);
        this.scaleResampling = Arrays.copyOf(this.scaleResampling, kept);
    }

    public final String getScaledAtlasName(String atlasName, int index) {
        if (this.scaleSuffix[index].length() > 0) {
            atlasName += this.scaleSuffix[index];
        } else {
            float scaleFactor = this.scale[index];
            if (this.scale.length != 1) {
                atlasName = (scaleFactor == ((int)scaleFactor) ? Integer.toString((int)scaleFactor) : Float.toString(scaleFactor)) + "/" + atlasName;
            }
        }
        return atlasName;
    }

    public final void validate() {
        if (this.pot) {
            if (this.maxWidth != MathUtils.nextPowerOfTwo(this.maxWidth)) {
                throw new RuntimeException("If pot is true, maxWidth must be a power of two: " + this.maxWidth);
            }
            if (this.maxHeight != MathUtils.nextPowerOfTwo(this.maxHeight)) {
                throw new RuntimeException("If pot is true, maxHeight must be a power of two: " + this.maxHeight);
            }
        }
        if (this.multipleOfFour) {
            if (this.maxWidth % 4 != 0) {
                throw new RuntimeException("If multipleOfFour is true, maxWidth must be evenly divisible by 4: " + this.maxWidth);
            }
            if (this.maxHeight % 4 != 0) {
                throw new RuntimeException("If multipleOfFour is true, maxHeight must be evenly divisible by 4: " + this.maxHeight);
            }
        }
        if (this.debug) {
            this.silent = false;
        } else if (!this.silent && EditorGlobals.editor.headlessFlag) {
            this.silent = true;
        }
    }

    public static boolean isPackerSettingsJson(JsonValue json) {
        int matchCount = 0;
        for (Field field : RigflowPackerSettings.class.getFields()) {
            if (!json.has(field.getName())) continue;
            ++matchCount;
        }
        return matchCount >= 5 || matchCount == json.size;
    }
}

