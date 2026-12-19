package com.ownProject.rigflow.editor.launcher.internal;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Passes the launcher's UTF-8 output on to an original console stream in that stream's own charset.
 * <p>
 * The launcher replaces System.out and System.err with UTF-8 streams that copy every byte to rigflow.log, so the log is
 * UTF-8. The console expects its own encoding (stdout.encoding, MS949 on a Korean Windows), so this stream decodes the
 * UTF-8 bytes and prints the text to the original stream, which encodes it and replaces characters it cannot map.
 * <p>
 * Every write reaches the console at once and is flushed, like the original autoflush stream did with raw bytes: fatal
 * paths print and then halt the JVM, and progress dots are printed without a line break. Only the bytes of a character
 * split between two writes (at most 3) wait for the next write.
 */
public final class ConsoleTranscoder extends OutputStream {
    private final PrintStream console;
    private final CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE);
    private final CharBuffer chars = CharBuffer.allocate(1024);
    private byte[] pending = new byte[0];

    public ConsoleTranscoder(PrintStream console) {
        if (console == null) {
            throw new IllegalArgumentException("console cannot be null.");
        }
        this.console = console;
    }

    @Override
    public synchronized void write(int value) {
        this.write(new byte[] {(byte)value}, 0, 1);
    }

    @Override
    public synchronized void write(byte[] buffer, int offset, int length) {
        ByteBuffer in;
        if (this.pending.length == 0) {
            in = ByteBuffer.wrap(buffer, offset, length);
        } else {
            byte[] joined = new byte[this.pending.length + length];
            System.arraycopy(this.pending, 0, joined, 0, this.pending.length);
            System.arraycopy(buffer, offset, joined, this.pending.length, length);
            in = ByteBuffer.wrap(joined);
        }
        while (true) {
            boolean overflow = this.decoder.decode(in, this.chars, false).isOverflow();
            this.chars.flip();
            if (this.chars.hasRemaining()) {
                this.console.print(this.chars.toString());
            }
            this.chars.clear();
            if (!overflow) {
                break;
            }
        }
        this.pending = new byte[in.remaining()];
        in.get(this.pending);
        this.console.flush();
    }

    @Override
    public synchronized void flush() {
        this.console.flush();
    }
}
