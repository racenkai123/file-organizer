// The Journal is a log of every move; it's what makes undo possible, and
// recover() fixes any move a crash left half done.
package com.racenkai.fileorganizer.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Journal {
    public enum State { STARTED, DONE, FAILED, UNDOING, UNDONE }

    public static class Entry {
        public final String session;
        public final String id;
        public final long time;
        public final Path from;
        public final Path to;
        public Path restoredTo;
        public State state = State.STARTED;

        Entry(String session, String id, long time, Path from, Path to) {
            this.session = session;
            this.id = id;
            this.time = time;
            this.from = from;
            this.to = to;
        }
    }

    public record Session(String id, long time, int moved, int undone) {
    }

    private final Path file;

    public Journal(Path file) throws IOException {
        this.file = file;
        Files.createDirectories(file.getParent());
        if (!Files.exists(file)) {
            Files.createFile(file);
        }
    }

    public static Path defaultLocation() {
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            return Path.of(local, "FileOrganizer", "journal.txt");
        }
        return Path.of(System.getProperty("user.home"), ".file-organizer", "journal.txt");
    }

    void begin(String session, String id, Path from, Path to) throws IOException {
        write("BEGIN", session, id, from, to, "");
    }

    void done(String session, String id, Path from, Path to) throws IOException {
        write("DONE", session, id, from, to, "");
    }

    void failed(String session, String id, Path from, Path to, String error) throws IOException {
        write("FAILED", session, id, from, to, error);
    }

    void undoBegin(String session, String id, Path at, Path back) throws IOException {
        write("UNDO_BEGIN", session, id, at, back, "");
    }

    void undone(String session, String id, Path at, Path back) throws IOException {
        write("UNDONE", session, id, at, back, "");
    }

    void undoFailed(String session, String id, Path at, Path back, String error) throws IOException {
        write("UNDO_FAILED", session, id, at, back, error);
    }

    void createdFolder(String session, Path dir) throws IOException {
        write("MKDIR", session, "-", dir, dir, "");
    }

    private void write(String kind, String session, String id, Path from, Path to, String note) throws IOException {
        String line = String.join("\t", kind, session, id, String.valueOf(System.currentTimeMillis()),
                from.toString(), to.toString(), note.replace('\t', ' ').replace('\n', ' ')) + System.lineSeparator();

        Files.writeString(file, line, StandardCharsets.UTF_8,
                StandardOpenOption.APPEND, StandardOpenOption.SYNC);
    }

    public List<Entry> read() throws IOException {
        Map<String, Entry> byKey = new LinkedHashMap<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] c = line.split("\t", -1);
            if (c.length < 6 || c[0].equals("MKDIR")) {
                continue;
            }
            String key = c[1] + "/" + c[2];
            Entry e = byKey.get(key);
            switch (c[0]) {
                case "BEGIN" -> byKey.put(key, new Entry(c[1], c[2], Long.parseLong(c[3]), Path.of(c[4]), Path.of(c[5])));
                case "DONE", "UNDO_FAILED" -> set(e, State.DONE);
                case "FAILED" -> set(e, State.FAILED);
                case "UNDO_BEGIN" -> {
                    set(e, State.UNDOING);
                    if (e != null) {
                        e.restoredTo = Path.of(c[5]);
                    }
                }
                case "UNDONE" -> set(e, State.UNDONE);
                default -> {
                }
            }
        }
        return new ArrayList<>(byKey.values());
    }

    private static void set(Entry e, State s) {
        if (e != null) {
            e.state = s;
        }
    }

    List<Path> createdFolders(String session) throws IOException {
        List<Path> dirs = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] c = line.split("\t", -1);
            if (c.length >= 6 && c[0].equals("MKDIR") && c[1].equals(session)) {
                dirs.add(Path.of(c[4]));
            }
        }
        return dirs;
    }

    public List<Session> sessions() throws IOException {
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Long> times = new LinkedHashMap<>();
        for (Entry e : read()) {
            times.putIfAbsent(e.session, e.time);
            int[] c = counts.computeIfAbsent(e.session, k -> new int[2]);
            if (e.state == State.DONE) {
                c[0]++;
            } else if (e.state == State.UNDONE) {
                c[1]++;
            }
        }
        List<Session> out = new ArrayList<>();
        for (Map.Entry<String, int[]> m : counts.entrySet()) {
            int[] c = m.getValue();
            if (c[0] + c[1] > 0) {
                out.add(new Session(m.getKey(), times.get(m.getKey()), c[0], c[1]));
            }
        }
        return out;
    }

    public List<String> recover() throws IOException {
        List<String> notes = new ArrayList<>();
        for (Entry e : read()) {
            if (e.state == State.STARTED) {
                boolean atFrom = Files.exists(e.from);
                boolean atTo = Files.exists(e.to);
                if (!atFrom && atTo) {
                    done(e.session, e.id, e.from, e.to);
                    notes.add(e.to.getFileName() + ": the move had finished, now recorded");
                } else if (atFrom && atTo) {
                    FileMover.deleteRecursively(e.to);
                    failed(e.session, e.id, e.from, e.to, "interrupted copy removed");
                    notes.add(e.from.getFileName() + ": half-finished copy removed, original kept");
                } else if (atFrom) {
                    failed(e.session, e.id, e.from, e.to, "interrupted before moving");
                    notes.add(e.from.getFileName() + ": never moved, still in its original place");
                } else {
                    failed(e.session, e.id, e.from, e.to, "missing after crash");
                    notes.add(e.from.getFileName() + ": can't be found in either place");
                }
            } else if (e.state == State.UNDOING) {
                Path back = e.restoredTo;
                boolean atTo = Files.exists(e.to);
                boolean atBack = back != null && Files.exists(back);
                if (!atTo && atBack) {
                    undone(e.session, e.id, e.to, back);
                    notes.add(back.getFileName() + ": the undo had finished, now recorded");
                } else {
                    if (atTo && atBack) {
                        FileMover.deleteRecursively(back);
                    }
                    undoFailed(e.session, e.id, e.to, back == null ? e.from : back, "interrupted undo");
                    notes.add(e.to.getFileName() + ": undo was interrupted, file left where it was sorted to");
                }
            }
        }
        return notes;
    }

    public Path getFile() {
        return file;
    }
}
