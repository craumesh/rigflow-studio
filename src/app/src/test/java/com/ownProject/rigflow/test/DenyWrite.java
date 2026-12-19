package com.ownProject.rigflow.test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * A folder that the current user cannot add files or folders to: one DENY entry (write data = add file, append data = add
 * subfolder) for the current user, put in with {@code icacls <dir> /deny "<user>:(WD,AD)"} and taken out with
 * {@code icacls <dir> /remove:d "<user>"}. Only that one entry is touched. (Reading the ACL with AclFileAttributeView and writing
 * the whole list back drops the permissions of inherit-only entries, which leaves the folder unreadable for files created in it later.)
 * <p>
 * {@link #deny(File)} proves the entry works before it returns: creating a file in the folder, opening a new file
 * for writing in it, and moving a file into it must all fail. A test that depends on the denial therefore fails
 * (not passes) when the file system ignores the entry. {@link #close()} proves the folder is as it was: the icacls listing equals
 * the one from before the denial, and a file created in the folder afterwards can be written and read back.
 */
public final class DenyWrite implements AutoCloseable {
    private final File dir;
    private final String user;
    private final String listingBefore;

    private DenyWrite(File dir, String user, String listingBefore) {
        this.dir = dir;
        this.user = user;
        this.listingBefore = listingBefore;
    }

    public static DenyWrite deny(File dir) throws IOException {
        assertTrue("folder to deny writes in: " + dir, dir.isDirectory());
        String user = run("whoami").trim();
        if (user.isEmpty()) user = System.getProperty("user.name");
        String listingBefore = run("icacls", dir.getAbsolutePath());
        DenyWrite denial = new DenyWrite(dir, user, listingBefore);
        run("icacls", dir.getAbsolutePath(), "/deny", user + ":(WD,AD)");
        try {
            denial.assertBlocks();
        } catch (Throwable t) {
            try {
                denial.close();
            } catch (Throwable closeFailure) {
                t.addSuppressed(closeFailure);
            }
            throw t;
        }
        return denial;
    }

    private void assertBlocks() throws IOException {
        File outside = File.createTempFile("rigflow-deny-probe", ".tmp");
        try {
            try {
                Files.createFile(new File(dir, "probe-create.tmp").toPath());
                fail("the DENY entry did not block Files.createFile in " + dir);
            } catch (IOException expected) {
                // blocked
            }
            try {
                new java.io.FileOutputStream(new File(dir, "probe-stream.tmp")).close();
                fail("the DENY entry did not block FileOutputStream in " + dir);
            } catch (IOException expected) {
                // blocked
            }
            try {
                Files.move(outside.toPath(), new File(dir, "probe-move.tmp").toPath(), StandardCopyOption.ATOMIC_MOVE);
                fail("the DENY entry did not block Files.move into " + dir);
            } catch (IOException expected) {
                // blocked
            }
        } finally {
            outside.delete();
        }
    }

    @Override
    public void close() throws IOException {
        run("icacls", dir.getAbsolutePath(), "/remove:d", user);
        String listingAfter = run("icacls", dir.getAbsolutePath());
        assertEquals("the permissions of " + dir + " after the denial was taken out (icacls)", listingBefore, listingAfter);
        File probe = new File(dir, "probe-after.tmp");
        byte[] bytes = "after the denial".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try {
            Files.write(probe.toPath(), bytes);
            try (InputStream in = new FileInputStream(probe)) {
                assertTrue("a file created in " + dir + " after the denial can be read back", Arrays.equals(bytes, in.readAllBytes()));
            }
        } finally {
            probe.delete();
        }
    }

    /** Runs a command, returns its output (stdout and stderr), and fails when it does not exit with 0. */
    private static String run(String... command) throws IOException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        process.getOutputStream().close();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        java.util.concurrent.atomic.AtomicReference<IOException> readError = new java.util.concurrent.atomic.AtomicReference<>();
        Thread reader = new Thread(() -> {
            try (InputStream in = process.getInputStream()) {
                in.transferTo(out);
            } catch (IOException e) {
                readError.set(e);
            }
        }, "denywrite-reader");
        reader.setDaemon(true);
        reader.start();
        int exit;
        try {
            if (!process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                reader.join(2000);
                throw new IOException(Arrays.toString(command) + " timed out after 30 s");
            }
            reader.join(5000);
            exit = process.exitValue();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while running " + Arrays.toString(command), e);
        }
        if (readError.get() != null) throw readError.get();
        String text = new String(out.toByteArray(), Charset.forName(System.getProperty("native.encoding", "UTF-8")));
        if (exit != 0) throw new IOException(Arrays.toString(command) + " exited with " + exit + ": " + text);
        return text;
    }
}
