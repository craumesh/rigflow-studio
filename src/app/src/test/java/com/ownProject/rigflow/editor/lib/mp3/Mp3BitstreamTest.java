package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.test.Test;

import java.io.BufferedInputStream;
import java.io.InputStream;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Mp3Bitstream (JLayer port, used for mp3 playback). The recovered isSyncMark() never set the result for frames after
 * the first, so only the first frame could be read.
 */
public class Mp3BitstreamTest {
    private static int countFrames(String name) throws Exception {
        try (InputStream in = new BufferedInputStream(Mp3BitstreamTest.class.getResourceAsStream("/audio/" + name))) {
            Mp3Bitstream bitstream = new Mp3Bitstream(in);
            int frames = 0;
            while (bitstream.readFrame() != null) {
                frames++;
                bitstream.closeFrame();
                if (frames > 1000) fail("runaway frame loop");
            }
            bitstream.close();
            return frames;
        }
    }

    @Test
    public void readsEveryFrame() throws Exception {
        // 0.5 s at 44.1 kHz is about 19 MPEG-1 layer III frames (1152 samples each) plus encoder padding.
        int frames = countFrames("tone-mono.mp3");
        assertTrue("frames read: " + frames, frames >= 18 && frames <= 24);
        assertEquals("stereo file has the same frame count", frames, countFrames("tone-stereo.mp3"));
    }
}
