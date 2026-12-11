// This is the design doc's speed test: it creates
// 10,000 files, sorts them, then undoes all of them.
package com.racenkai.fileorganizer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedTest {
    @TempDir
    Path tmp;

    private static final String[] WORDS = {"invoice", "tax", "smith", "jones", "physics", "history",
            "recipe", "vacation", "report", "budget", "resume", "lease", "insurance", "car", "medical",
            "school", "photo", "contract", "receipt", "travel"};
    private static final String[] EXTS = {"pdf", "docx", "xlsx", "jpg", "png", "txt"};

    @Test
    void tenThousandFiles() throws Exception {
        Random rnd = new Random(1);
        Path docs = tmp.resolve("docs");
        for (int i = 0; i < 200; i++) {
            Path d = docs.resolve(pick(rnd, WORDS)).resolve(pick(rnd, WORDS) + i);
            Files.createDirectories(d);
            for (int k = 0; k < 20; k++) {
                TestFolders.file(d.resolve(pick(rnd, WORDS) + "_" + k + "." + pick(rnd, EXTS)), "");
            }
        }
        Path mess = Files.createDirectories(tmp.resolve("mess"));
        for (int i = 0; i < 10_000; i++) {
            TestFolders.file(mess.resolve(pick(rnd, WORDS) + "_" + pick(rnd, WORDS) + "_" + i + "." + pick(rnd, EXTS)), "");
        }

        long start = System.nanoTime();
        List<PlannedMove> plan = new Planner().plan(List.of(mess), List.of(docs));
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("planned %d files in %.1f s%n", plan.size(), seconds);
        assertEquals(10_000, plan.size());
        assertTrue(seconds < 30, "took " + seconds + " s");

        Journal journal = new Journal(tmp.resolve("home/journal.txt"));
        Executor.Result r = new Executor(journal).apply(plan);
        assertTrue(r.failed.isEmpty());
        new Undo(journal).undoLastSession();
        try (Stream<Path> files = Files.list(mess)) {
            assertEquals(10_000, (int) files.count());
        }
    }

    private static String pick(Random rnd, String[] a) {
        return a[rnd.nextInt(a.length)];
    }
}
