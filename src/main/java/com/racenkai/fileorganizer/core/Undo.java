// Undo reads the journal backwards and puts files back, either
// a whole sort or a single file, without overwriting anything.
package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Undo {
    public static class Result {
        public final List<String> restored = new ArrayList<>();
        public final List<String> problems = new ArrayList<>();
    }

    private final Journal journal;

    public Undo(Journal journal) {
        this.journal = journal;
    }

    public Result undoLastSession() throws IOException {
        String last = null;
        for (Journal.Entry e : journal.read()) {
            if (e.state == Journal.State.DONE) {
                last = e.session;
            }
        }
        return last == null ? new Result() : undoSession(last);
    }

    public Result undoSession(String session) throws IOException {
        List<Journal.Entry> toUndo = new ArrayList<>();
        for (Journal.Entry e : journal.read()) {
            if (e.session.equals(session) && e.state == Journal.State.DONE) {
                toUndo.add(e);
            }
        }
        Collections.reverse(toUndo);
        return run(session, toUndo);
    }

    public Result undoMove(String session, String id) throws IOException {
        for (Journal.Entry e : journal.read()) {
            if (e.session.equals(session) && e.id.equals(id) && e.state == Journal.State.DONE) {
                return run(session, List.of(e));
            }
        }
        Result r = new Result();
        r.problems.add("That move was already undone or never happened.");
        return r;
    }

    private Result run(String session, List<Journal.Entry> entries) throws IOException {
        Result result = new Result();
        for (Journal.Entry e : entries) {
            String name = e.to.getFileName().toString();
            if (!Files.exists(e.to)) {
                result.problems.add(name + " isn't where it was sorted to anymore (moved or deleted since), so it was left alone");
                continue;
            }
            Files.createDirectories(e.from.getParent());

            Path back = FileMover.uniqueTarget(e.from.getParent(), e.from.getFileName().toString(),
                    Files.isDirectory(e.to));
            journal.undoBegin(e.session, e.id, e.to, back);
            try {
                FileMover.move(e.to, back);
                journal.undone(e.session, e.id, e.to, back);
                result.restored.add(back.getFileName() + "  ->  " + back.getParent());
                if (!back.equals(e.from)) {
                    result.problems.add(e.from.getFileName() + " was taken, so it came back as " + back.getFileName());
                }
            } catch (IOException ex) {
                journal.undoFailed(e.session, e.id, e.to, back, ex.toString());
                result.problems.add(name + ": " + ex.getMessage());
            }
        }
        removeEmptyCreatedFolders(session);
        return result;
    }

    private void removeEmptyCreatedFolders(String session) throws IOException {
        List<Path> dirs = journal.createdFolders(session);
        Collections.reverse(dirs);
        for (Path d : dirs) {
            try {
                Files.delete(d);
            } catch (DirectoryNotEmptyException | NoSuchFileException ignored) {
            }
        }
    }
}
