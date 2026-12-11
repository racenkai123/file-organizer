package com.racenkai.fileorganizer.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Planner {
    private final Scanner scanner = new Scanner();
    private int indexedFolders;

    public List<PlannedMove> plan(List<Path> messyFolders, List<Path> destinationFolders) {
        return plan(messyFolders, destinationFolders, 0);
    }

    public List<PlannedMove> plan(List<Path> messyFolders, List<Path> destinationFolders, int depth) {
        FolderIndex index = FolderIndex.build(destinationFolders);
        indexedFolders = index.size();
        Matcher matcher = new Matcher(index);

        List<PlannedMove> moves = new ArrayList<>();
        for (ScannedItem item : scanner.scan(messyFolders, depth)) {
            moves.add(new PlannedMove(item, matcher.match(item)));
        }

        moves.sort((a, b) -> Integer.compare(rank(a), rank(b)));
        return moves;
    }

    private static int rank(PlannedMove m) {
        if (m.needsAHome()) {
            return 2;
        }
        return m.isApply() ? 0 : 1;
    }

    public List<String> getSkipped() {
        return scanner.getSkipped();
    }

    public int getIndexedFolders() {
        return indexedFolders;
    }
}
