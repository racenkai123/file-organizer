package com.racenkai.fileorganizer.core;

import java.nio.file.Path;
import java.util.List;

public record ScannedItem(Path path, boolean isFolder, List<String> words, List<String> innerWords,
                          String extension) {
    public String name() {
        return path.getFileName().toString();
    }
}
