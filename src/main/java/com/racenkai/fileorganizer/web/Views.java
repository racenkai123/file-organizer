package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.Journal;
import com.racenkai.fileorganizer.core.Matcher;
import com.racenkai.fileorganizer.core.PlannedMove;
import com.racenkai.fileorganizer.data.SortRecord;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Views {

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("MMM d, yyyy  h:mm a", Locale.US).withZone(ZoneId.systemDefault());

    private Views() {
    }

    static String when(long millis) {
        return WHEN.format(Instant.ofEpochMilli(millis));
    }

    public static class Row {
        private final int index;
        private final PlannedMove move;

        Row(int index, PlannedMove move) {
            this.index = index;
            this.move = move;
        }

        public int getIndex() {
            return index;
        }

        public String getName() {
            String name = move.getItem().name();
            return move.isFolder() ? name + "  (folder)" : name;
        }

        public String getFrom() {
            return move.getSource().getParent().getFileName().toString();
        }

        public String getTo() {
            return move.getDestination() == null ? "" : move.getDestination().toString();
        }

        public String getConfidence() {
            return move.getConfidence().name().toLowerCase(Locale.ROOT);
        }

        public String getWhy() {
            return move.getReason();
        }

        public boolean isHomeless() {
            return move.needsAHome();
        }

        public boolean isTicked() {
            return move.isApply();
        }

        public List<String> getOptions() {
            List<String> options = new ArrayList<>();
            if (move.getDestination() != null) {
                options.add(move.getDestination().toString());
            }
            for (Matcher.Candidate c : move.getSuggestions()) {
                String s = c.folder().toString();
                if (!options.contains(s)) {
                    options.add(s);
                }
            }
            return options;
        }
    }

    public static class SessionRow {
        private final Journal.Session session;
        private final SortRecord record;

        SessionRow(Journal.Session session, SortRecord record) {
            this.session = session;
            this.record = record;
        }

        public String getFolders() {
            if (record == null) {
                return "";
            }
            List<String> names = new ArrayList<>();
            for (String f : record.getMessyFolders()) {
                Path name = Path.of(f).getFileName();
                names.add(name == null ? f : name.toString());
            }
            return String.join(", ", names);
        }

        public String getSkippedOrFailed() {
            if (record == null) {
                return "";
            }
            return record.getSkipped() + " / " + record.getFailed();
        }

        public String getId() {
            return session.id();
        }

        public String getWhen() {
            return when(session.time());
        }

        public int getMoved() {
            return session.moved();
        }

        public int getUndone() {
            return session.undone();
        }
    }

    public static class MoveRow {
        private final Journal.Entry entry;

        MoveRow(Journal.Entry entry) {
            this.entry = entry;
        }

        public String getSession() {
            return entry.session;
        }

        public String getId() {
            return entry.id;
        }

        public String getName() {
            return entry.from.getFileName().toString();
        }

        public String getWhen() {
            return when(entry.time);
        }

        public String getWhere() {
            if (entry.state == Journal.State.UNDONE) {
                Path back = entry.restoredTo != null ? entry.restoredTo : entry.from;
                return "Put back: " + back.getParent();
            }
            return entry.to.getParent().toString();
        }

        public boolean isUndoable() {
            return entry.state == Journal.State.DONE;
        }
    }
}
