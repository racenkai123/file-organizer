package com.racenkai.fileorganizer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutorTest {
    @TempDir
    Path tmp;

    @Test
    void neverOverwritesAndUndoPutsItBack() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Clients/Smith/Smith_invoice_March.pdf"), "old one");
        TestFolders.file(docs.resolve("Clients/Smith/Smith_contract.pdf"), "x");
        Path mess = tmp.resolve("Desktop");
        Path invoice = TestFolders.file(mess.resolve("Smith_invoice_March.pdf"), "new one");

        Journal journal = new Journal(tmp.resolve("home/journal.txt"));
        List<PlannedMove> plan = new Planner().plan(List.of(mess), List.of(docs));
        Executor.Result r = new Executor(journal).apply(plan);

        assertEquals(1, r.moved.size());
        assertFalse(Files.exists(invoice));
        assertEquals("old one", Files.readString(docs.resolve("Clients/Smith/Smith_invoice_March.pdf")));
        assertEquals("new one", Files.readString(docs.resolve("Clients/Smith/Smith_invoice_March (2).pdf")));

        Undo.Result u = new Undo(journal).undoLastSession();
        assertEquals(1, u.restored.size());
        assertEquals("new one", Files.readString(invoice));
        assertTrue(Files.exists(docs.resolve("Clients/Smith/Smith_invoice_March.pdf")));
    }

    @Test
    void wholeFolderMovesAndComesBack() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Vacations/hawaii_beach.jpg"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("Maui vacation/beach1.jpg"), "1");
        TestFolders.file(mess.resolve("Maui vacation/beach2.jpg"), "2");

        TestFolders.file(docs.resolve("Vacations/Maui vacation/old.jpg"), "old");

        Journal journal = new Journal(tmp.resolve("home/journal.txt"));
        PlannedMove m = new PlannedMove(scanOne(mess, "Maui vacation"),
                new Matcher.Match(Matcher.Confidence.HIGH, List.of()));
        m.setDestination(docs.resolve("Vacations"));
        m.setApply(true);
        Executor.Result r = new Executor(journal).apply(List.of(m));

        assertEquals(1, r.moved.size());
        assertTrue(Files.exists(docs.resolve("Vacations/Maui vacation (2)/beach1.jpg")));
        assertTrue(Files.exists(docs.resolve("Vacations/Maui vacation/old.jpg")));
        assertFalse(Files.exists(mess.resolve("Maui vacation")));

        new Undo(journal).undoLastSession();
        assertEquals("2", Files.readString(mess.resolve("Maui vacation/beach2.jpg")));
        assertFalse(Files.exists(docs.resolve("Vacations/Maui vacation (2)")));
        assertTrue(Files.exists(docs.resolve("Vacations/Maui vacation/old.jpg")));
    }

    @Test
    void undoRemovesFoldersTheSortCreated() throws Exception {
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("meme.png"), "x");
        Journal journal = new Journal(tmp.resolve("home/journal.txt"));
        PlannedMove m = new PlannedMove(scanOne(mess, "meme.png"),
                new Matcher.Match(Matcher.Confidence.LOW, List.of()));
        m.setDestination(tmp.resolve("Pictures/Memes/2026"));
        m.setApply(true);
        new Executor(journal).apply(List.of(m));
        assertTrue(Files.exists(tmp.resolve("Pictures/Memes/2026/meme.png")));

        new Undo(journal).undoLastSession();
        assertTrue(Files.exists(mess.resolve("meme.png")));
        assertFalse(Files.exists(tmp.resolve("Pictures")));
    }

    @Test
    void undoOneMoveLeavesTheRest() throws Exception {
        Path docs = tmp.resolve("Documents");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("a.txt"), "a");
        TestFolders.file(mess.resolve("b.txt"), "b");
        Files.createDirectories(docs);
        Journal journal = new Journal(tmp.resolve("home/journal.txt"));
        List<PlannedMove> plan = new java.util.ArrayList<>();
        for (String n : List.of("a.txt", "b.txt")) {
            PlannedMove m = new PlannedMove(scanOne(mess, n), new Matcher.Match(Matcher.Confidence.LOW, List.of()));
            m.setDestination(docs);
            m.setApply(true);
            plan.add(m);
        }
        Executor.Result r = new Executor(journal).apply(plan);
        new Undo(journal).undoMove(r.session, "m1");
        assertTrue(Files.exists(mess.resolve("a.txt")));
        assertTrue(Files.exists(docs.resolve("b.txt")));
        assertEquals(1, journal.sessions().get(0).moved());
        assertEquals(1, journal.sessions().get(0).undone());
    }

    @Test
    void uniqueNames() throws Exception {
        TestFolders.file(tmp.resolve("report.pdf"), "a");
        TestFolders.file(tmp.resolve("report (2).pdf"), "b");
        assertEquals(tmp.resolve("report (3).pdf"), FileMover.uniqueTarget(tmp, "report.pdf", false));
        assertEquals(tmp.resolve("notes.txt"), FileMover.uniqueTarget(tmp, "notes.txt", false));
        Files.createDirectories(tmp.resolve("v1.2 photos"));
        assertEquals(tmp.resolve("v1.2 photos (2)"), FileMover.uniqueTarget(tmp, "v1.2 photos", true));
    }

    static ScannedItem scanOne(Path folder, String name) {
        return new Scanner().scan(List.of(folder)).stream()
                .filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }
}
