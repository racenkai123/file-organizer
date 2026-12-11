package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FolderIndex {
    private static final int MAX_DEPTH = 8;
    private static final int MAX_FILES_PER_FOLDER = 500;

    public static class Entry {
        final Path path;
        final Set<String> nameWords = new HashSet<>();
        final Set<String> parentWords = new HashSet<>();
        final Map<String, Integer> fileWords = new HashMap<>();
        final Map<String, Integer> extensions = new HashMap<>();
        int fileCount;

        Entry(Path path) {
            this.path = path;
        }

        public Path path() {
            return path;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public static FolderIndex build(List<Path> destinationRoots) {
        FolderIndex index = new FolderIndex();
        for (Path root : destinationRoots) {
            index.walk(root, new HashSet<>(), 0);
        }
        return index;
    }

    private void walk(Path dir, Set<String> parentWords, int depth) {
        Entry e = new Entry(dir);
        e.nameWords.addAll(Tokenizer.tokenize(dir.getFileName().toString()));
        e.parentWords.addAll(parentWords);
        List<Path> subfolders = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                if (Files.isSymbolicLink(p) || Scanner.isHidden(p)) {
                    continue;
                }
                if (Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {
                    if (!Scanner.isSystemFolder(p) && !Scanner.isProjectFolder(p)) {
                        subfolders.add(p);
                    }
                } else if (e.fileCount < MAX_FILES_PER_FOLDER) {
                    e.fileCount++;
                    e.extensions.merge(Scanner.extensionOf(p), 1, Integer::sum);
                    for (String w : Tokenizer.tokenize(Scanner.stemOf(p))) {
                        e.fileWords.merge(w, 1, Integer::sum);
                    }
                }
            }
        } catch (IOException ex) {
            return;
        }
        entries.add(e);

        if (depth < MAX_DEPTH) {
            Set<String> childParents = new HashSet<>(parentWords);
            childParents.addAll(e.nameWords);
            subfolders.sort(null);
            for (Path sub : subfolders) {
                walk(sub, childParents, depth + 1);
            }
        }
    }

    public List<Entry> entries() {
        return entries;
    }

    public int size() {
        return entries.size();
    }
}
