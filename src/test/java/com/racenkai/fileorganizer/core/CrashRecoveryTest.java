// This test kills the app at every point in a
// move and checks that no file is ever lost.
package com.racenkai.fileorganizer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrashRecoveryTest {
    @TempDir
    Path tmp;

    @Test
    void everyInterruptedMoveIsResolved() throws Exception {
        Journal j = new Journal(tmp.resolve("home/journal.txt"));
        Path dest = Files.createDirectories(tmp.resolve("dest"));

        Path a = TestFolders.file(tmp.resolve("a.txt"), "a");
        j.begin("s1", "m1", a, dest.resolve("a.txt"));
        Files.move(a, dest.resolve("a.txt"));

        Path b = TestFolders.file(tmp.resolve("b.txt"), "b");
        j.begin("s1", "m2", b, dest.resolve("b.txt"));

        Path c = TestFolders.file(tmp.resolve("c.txt"), "the whole thing");
        TestFolders.file(dest.resolve("c.txt"), "the who");
        j.begin("s1", "m3", c, dest.resolve("c.txt"));

        assertEquals(3, j.recover().size());

        var entries = j.read();
        assertEquals(Journal.State.DONE, entries.get(0).state);
        assertEquals(Journal.State.FAILED, entries.get(1).state);
        assertEquals(Journal.State.FAILED, entries.get(2).state);
        assertTrue(Files.exists(b));
        assertEquals("the whole thing", Files.readString(c));
        assertFalse(Files.exists(dest.resolve("c.txt")));

        assertEquals(0, j.recover().size());
        new Undo(j).undoSession("s1");
        assertEquals("a", Files.readString(a));
    }

    @Test
    void interruptedUndoIsResolved() throws Exception {
        Journal j = new Journal(tmp.resolve("home/journal.txt"));
        Path dest = Files.createDirectories(tmp.resolve("dest"));
        Path a = TestFolders.file(tmp.resolve("a.txt"), "a");
        j.begin("s1", "m1", a, dest.resolve("a.txt"));
        Files.move(a, dest.resolve("a.txt"));
        j.done("s1", "m1", a, dest.resolve("a.txt"));

        j.undoBegin("s1", "m1", dest.resolve("a.txt"), a);
        Files.move(dest.resolve("a.txt"), a);

        assertEquals(1, j.recover().size());
        assertEquals(Journal.State.UNDONE, j.read().get(0).state);
    }
}
