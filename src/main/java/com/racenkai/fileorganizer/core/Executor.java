// The Executor is the only part that moves files, and it writes
// every move to the journal before the file actually moves.
package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Executor {
    public static class Result {
        public final String session;
        public final List<String> moved = new ArrayList<>();
        public final List<String> skipped = new ArrayList<>();
        public final List<String> failed = new ArrayList<>();

        Result(String session) {
            this.session = session;
        }
    }

    private final Journal journal;

    public Executor(Journal journal) {
        this.journal = journal;
    }

    public Result apply(List<PlannedMove> plan) throws IOException {
        String session = "s" + System.currentTimeMillis();
        Result result = new Result(session);
        int n = 0;

        for (PlannedMove m : plan) {
            if (!m.isApply()) {
                continue;
            }
            Path src = m.getSource();
            Path destFolder = m.getDestination();
            String name = src.getFileName().toString();
            if (destFolder == null) {
                result.skipped.add(name + " (no folder picked)");
                continue;
            }
            if (!Files.exists(src)) {
                result.skipped.add(name + " (not there anymore)");
                continue;
            }
            if (src.getParent().equals(destFolder)) {
                result.skipped.add(name + " (already in that folder)");
                continue;
            }
            if (destFolder.startsWith(src)) {
                result.skipped.add(name + " (can't move a folder into itself)");
                continue;
            }

            createFolders(session, destFolder);
            Path target = FileMover.uniqueTarget(destFolder, name, m.getItem().isFolder());
            String id = "m" + (++n);

            journal.begin(session, id, src, target);
            try {
                FileMover.move(src, target);
                journal.done(session, id, src, target);
                result.moved.add(name + "  ->  " + target);
            } catch (IOException e) {
                journal.failed(session, id, src, target, e.toString());
                result.failed.add(name + " (" + e.getMessage() + ")");
            }
        }
        return result;
    }

    private void createFolders(String session, Path dir) throws IOException {
        List<Path> missing = new ArrayList<>();
        for (Path p = dir; p != null && !Files.exists(p); p = p.getParent()) {
            missing.add(0, p);
        }
        for (Path p : missing) {
            journal.createdFolder(session, p);
            Files.createDirectory(p);
        }
    }
}
