package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3FrameDecodeDispatcher {
    public Mp3PcmSampleBuffer outputBuffer;
    private SerializedFieldDictionary leftFilter;
    private SerializedFieldDictionary rightFilter;
    private Mp3Layer3FrameDecoder layer3Decoder;
    private Mp3Layer2FrameDecoder layer2Decoder;
    private Mp3Layer1FrameDecoder layer1Decoder;
    private boolean isInitialized;

    public Mp3PcmSampleBuffer decodeFrame(Mp3FrameHeader mp3FrameHeader, Mp3Bitstream mp3Bitstream) throws Mp3DecoderException {
        Mp3FrameHeader currentHeader;
        int layer;
        if (!this.isInitialized) {
            currentHeader = mp3FrameHeader;
            float scaleFactor = 32700.0f;
            Mp3FrameHeader modeHeader = currentHeader;
            layer = modeHeader.mode;
            int channels = layer == 3 ? 1 : 2;
            if (this.outputBuffer == null) {
                throw new RuntimeException("Output buffer was not set.");
            }
            this.leftFilter = new SerializedFieldDictionary(0, scaleFactor, null);
            if (channels == 2) {
                this.rightFilter = new SerializedFieldDictionary(1, scaleFactor, null);
            }
            currentHeader.getFrequency();
            this.isInitialized = true;
        }
        int headerLayer;
        layer = headerLayer = mp3FrameHeader.layer;
        currentHeader = mp3FrameHeader;
        Mp3LayerFrameDecoder layerDecoder = null;
        switch (layer) {
            case 3:
                if (this.layer3Decoder == null) {
                    this.layer3Decoder = new Mp3Layer3FrameDecoder(mp3Bitstream, currentHeader, this.leftFilter, this.rightFilter, this.outputBuffer, 0);
                }
                layerDecoder = this.layer3Decoder;
                break;
            case 2:
                if (this.layer2Decoder == null) {
                    this.layer2Decoder = new Mp3Layer2FrameDecoder();
                    this.layer2Decoder.create(mp3Bitstream, currentHeader, this.leftFilter, this.rightFilter, this.outputBuffer, 0);
                }
                layerDecoder = this.layer2Decoder;
                break;
            case 1:
                if (this.layer1Decoder == null) {
                    this.layer1Decoder = new Mp3Layer1FrameDecoder();
                    this.layer1Decoder.create(mp3Bitstream, currentHeader, this.leftFilter, this.rightFilter, this.outputBuffer, 0);
                }
                layerDecoder = this.layer1Decoder;
        }
        if (layerDecoder == null) {
            throw new Mp3DecoderException(513, (Throwable)null);
        }
        Mp3LayerFrameDecoder frameDecoder = layerDecoder;
        frameDecoder.decodeFrame();
        return this.outputBuffer;
    }
}

