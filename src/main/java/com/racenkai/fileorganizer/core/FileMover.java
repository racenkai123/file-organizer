// FileMover makes sure nothing is ever overwritten, and when moving to
// another drive it checks the copy with SHA-256 before deleting the original.
package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

public final class FileMover {
    private FileMover() {
    }

    public static void move(Path src, Path dst) throws IOException {
        if (Files.exists(dst, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(dst.toString());
        }
        try {
            Files.move(src, dst, StandardCopyOption.ATOMIC_MOVE);
            return;
        } catch (AtomicMoveNotSupportedException e) {
        }
        try {
            copyVerified(src, dst);
        } catch (IOException e) {
            deleteRecursively(dst);
            throw e;
        }
        try {
            deleteRecursively(src);
        } catch (IOException e) {
            deleteRecursively(dst);
            throw new IOException("copied but couldn't remove the original: " + e.getMessage(), e);
        }
    }

    private static void copyVerified(Path src, Path dst) throws IOException {
        if (Files.isDirectory(src, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectory(dst);
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(src)) {
                for (Path child : stream) {
                    copyVerified(child, dst.resolve(child.getFileName().toString()));
                }
            }
        } else if (Files.isSymbolicLink(src)) {
            throw new IOException("won't copy a shortcut: " + src);
        } else {
            Files.copy(src, dst, StandardCopyOption.COPY_ATTRIBUTES);
            if (!Arrays.equals(sha256(src), sha256(dst))) {
                throw new IOException("copy of " + src.getFileName() + " didn't match the original");
            }
        }
    }

    public static byte[] sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    static void deleteRecursively(Path p) throws IOException {
        if (p == null || !Files.exists(p, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(p)) {
                for (Path child : stream) {
                    deleteRecursively(child);
                }
            }
        }
        Files.delete(p);
    }

    public static Path uniqueTarget(Path folder, String name, boolean isFolder) {
        Path first = folder.resolve(name);
        if (!Files.exists(first, LinkOption.NOFOLLOW_LINKS)) {
            return first;
        }
        int dot = isFolder ? -1 : name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; ; i++) {
            Path candidate = folder.resolve(stem + " (" + i + ")" + ext);
            if (!Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
                return candidate;
            }
        }
    }
}
