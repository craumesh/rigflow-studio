package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.AsynchronousAssetLoader;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graphics.TrimOffsetTextureData;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.FileNotFoundException;
import java.io.InputStream;

public final class EditorImageAssetLoader extends AsynchronousAssetLoader<Texture, ImageFileLoadParameters> {
    private TrimOffsetTextureData fileTextureData;

    public EditorImageAssetLoader() {
        super(new InternalFileHandleResolver());
    }

    @Override
    public void loadAsync(AssetManager assetManager, String fileName, FileHandle fileHandle, ImageFileLoadParameters loadParameters) {
        FileHandle imageFile = Gdx.files.internal(fileName);
        InputStream inputStream = null;
        BufferedImage bufferedImage = null;
        try {
            inputStream = imageFile.read();
            bufferedImage = ImageIoUtils.readImage(inputStream);
            byte[] data = ((DataBufferByte)bufferedImage.getRaster().getDataBuffer()).getData();
            int width = bufferedImage.getWidth();
            int height = bufferedImage.getHeight();
            int top = 0;
            int bottom = 0;
            int left = 0;
            int right = 0;
            int rowStride = width << 2;
            int offset = 3;
            scanTopRows: for (int row = 0; row < height; ++row) {
                int rowEnd = offset + rowStride;
                while (offset < rowEnd) {
                    if ((data[offset] & 0xFF) > 10) break scanTopRows;
                    offset += 4;
                }
                ++top;
            }
            bottom = height;
            int row = height;
            offset = height * rowStride - 1;
            scanBottomRows: while (--row >= top) {
                int rowStart = offset - rowStride;
                while (offset > rowStart) {
                    if ((data[offset] & 0xFF) > 10) break scanBottomRows;
                    offset -= 4;
                }
                --bottom;
            }
            int topOffset = top * rowStride;
            int bottomOffset = bottom * rowStride;
            scanLeftColumns: for (int column = 3; column < rowStride; column += 4) {
                int columnEnd = bottomOffset + column;
                for (int i = topOffset + column; i < columnEnd; i += rowStride) {
                    if ((data[i] & 0xFF) > 10) break scanLeftColumns;
                }
                ++left;
            }
            right = width;
            int leftOffset = left << 2;
            scanRightColumns: for (int column = rowStride - 1; column >= leftOffset; column -= 4) {
                int columnEnd = bottomOffset + column;
                for (int i = topOffset + column; i < columnEnd; i += rowStride) {
                    if ((data[i] & 0xFF) > 10) break scanRightColumns;
                }
                --right;
            }
            Pixmap pixmap = new Pixmap(width, height, Format.RGBA8888);
            pixmap.getPixels().put(data);
            pixmap.getPixels().position(0);
            this.fileTextureData = new TrimOffsetTextureData(imageFile, pixmap);
            this.fileTextureData.offsetX = left + (right - left) / 2 - width / 2;
            this.fileTextureData.offsetY = height / 2 - bottom + (bottom - top) / 2;
        }
        catch (Throwable e) {
            String message = e.getMessage();
            if (!(EditorGlobals.hasCause(e, FileNotFoundException.class) || message != null && message.contains("File not found"))) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Some image files could not be loaded."));
                    }
                });
                EditorGlobals.logError("Unable to read image file: " + imageFile.path(), e);
            }
            loadParameters.imageFileItem.unload();
            Gdx.graphics.requestRendering();
        }
        finally {
            StreamUtils.closeQuietly(inputStream);
            if (bufferedImage != null) {
                bufferedImage.flush();
            }
        }
    }

    @Override
    public Texture loadSync(AssetManager assetManager, String fileName, FileHandle fileHandle, ImageFileLoadParameters parameters) {
        try {
            Texture texture = new Texture(this.fileTextureData);
            TextureFilter textureFilter = TextureFilter.Linear;
            texture.setFilter(textureFilter, textureFilter);
            return texture;
        }
        finally {
            this.fileTextureData = null;
        }
    }

    @Override
    public Array<AssetDescriptor> getDependencies(String fileName, FileHandle fileHandle, ImageFileLoadParameters parameters) {
        return null;
    }
}
