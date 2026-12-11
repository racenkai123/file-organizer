// The Scanner finds the loose files and folders to sort, and skips anything it
// should never touch, like hidden files, system folders and programming projects.
package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class Scanner {
    private static final long STILL_SAVING_MS = 5_000;

    private static final Set<String> UNFINISHED_DOWNLOADS = Set.of("crdownload", "part", "partial", "tmp");

    private static final List<String> PROJECT_MARKERS = List.of(
            ".git", ".hg", ".svn", "package.json", "pom.xml", "build.gradle", "settings.gradle",
            "Cargo.toml", "pyproject.toml");

    private final Set<String> skipped = new LinkedHashSet<>();

    public List<ScannedItem> scan(List<Path> messyFolders) {
        return scan(messyFolders, 0);
    }

    public List<ScannedItem> scan(List<Path> messyFolders, int depth) {
        List<ScannedItem> items = new ArrayList<>();
        skipped.clear();
        for (Path folder : messyFolders) {
            scanFolder(folder, folder, depth, items);
        }
        items.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return items;
    }

    private void scanFolder(Path root, Path folder, int depth, List<ScannedItem> items) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path p : stream) {
                check(root, p, depth, items);
            }
        } catch (IOException e) {
            skip(root, folder, "couldn't read folder");
        }
    }

    private void check(Path root, Path p, int depth, List<ScannedItem> items) throws IOException {
        if (Files.isSymbolicLink(p) || isHidden(p)) {
            return;
        }
        if (Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {
            if (isSystemFolder(p)) {
                skip(root, p, "system folder");
            } else if (isProjectFolder(p)) {
                skip(root, p, "programming project, left alone");
            } else if (depth > 0) {
                scanFolder(root, p, depth - 1, items);
            } else {
                items.add(new ScannedItem(p, true, Tokenizer.tokenize(p.getFileName().toString()),
                        innerWords(p), ""));
            }
            return;
        }
        String ext = extensionOf(p);
        if (UNFINISHED_DOWNLOADS.contains(ext)) {
            skip(root, p, "unfinished download");
            return;
        }
        FileTime modified = Files.getLastModifiedTime(p);
        if (Instant.now().toEpochMilli() - modified.toMillis() < STILL_SAVING_MS) {
            skip(root, p, "still being saved");
            return;
        }
        items.add(new ScannedItem(p, false, Tokenizer.tokenize(stemOf(p)), List.of(), ext));
    }

    private void skip(Path root, Path p, String why) {
        Path shown = root.getParent() != null ? root.getParent().relativize(p) : p;
        skipped.add(shown + " (" + why + ")");
    }

    private static List<String> innerWords(Path dir) {
        Map<String, Integer> counts = new HashMap<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            int n = 0;
            for (Path p : stream) {
                if (n++ >= 500) {
                    break;
                }
                String name = Files.isDirectory(p) ? p.getFileName().toString() : stemOf(p);
                for (String w : Tokenizer.tokenize(name)) {
                    counts.merge(w, 1, Integer::sum);
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        return counts.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .limit(20)
                .map(Map.Entry::getKey)
                .toList();
    }

    static boolean isHidden(Path p) {
        String name = p.getFileName().toString();
        if (name.startsWith(".") || name.equalsIgnoreCase("desktop.ini") || name.equalsIgnoreCase("Thumbs.db")) {
            return true;
        }
        try {
            return Files.isHidden(p);
        } catch (IOException e) {
            return false;
        }
    }

    static boolean isProjectFolder(Path dir) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                String n = p.getFileName().toString();
                if (PROJECT_MARKERS.contains(n) || n.endsWith(".sln") || n.endsWith(".uproject")) {
                    return true;
                }
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    static boolean isSystemFolder(Path dir) {
        String n = dir.getFileName() == null ? "" : dir.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.equals("windows") || n.equals("program files") || n.equals("program files (x86)")
                || n.equals("programdata") || n.equals("appdata") || n.equals("$recycle.bin")
                || n.equals("system volume information");
    }

    public static String extensionOf(Path p) {
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    public static String stemOf(Path p) {
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    public List<String> getSkipped() {
        return new ArrayList<>(skipped);
    }
}
