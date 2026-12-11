package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.Journal;
import com.racenkai.fileorganizer.core.PlannedMove;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Component
public class AppState {

    final Journal journal;
    final List<String> recovered;
    final List<Path> messy = new ArrayList<>();
    final List<Path> destinations = new ArrayList<>();
    final List<String> flash = new ArrayList<>();
    int depth = 0;

    volatile List<PlannedMove> plan;
    volatile List<String> skipped = List.of();
    volatile int indexedFolders;

    Future<String> job;
    String jobMessage = "";

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "file-organizer-worker");
        t.setDaemon(true);
        return t;
    });

    public AppState(@Value("${organizer.journal:}") String journalFile) throws IOException {
        journal = new Journal(journalFile.isBlank() ? Journal.defaultLocation() : Path.of(journalFile));
        recovered = new ArrayList<>(journal.recover());

        Path home = Path.of(System.getProperty("user.home"));
        addIfFolder(messy, desktopFolder(home));
        addIfFolder(messy, home.resolve("Downloads"));
        addIfFolder(destinations, home.resolve("Documents"));
    }

    static Path desktopFolder(Path home) {
        String oneDrive = System.getenv("OneDrive");
        if (oneDrive != null && Files.isDirectory(Path.of(oneDrive, "Desktop"))) {
            return Path.of(oneDrive, "Desktop");
        }
        if (Files.isDirectory(home.resolve("OneDrive").resolve("Desktop"))) {
            return home.resolve("OneDrive").resolve("Desktop");
        }
        return home.resolve("Desktop");
    }

    private static void addIfFolder(List<Path> list, Path p) {
        if (Files.isDirectory(p)) {
            list.add(p);
        }
    }

    synchronized void start(String message, Callable<String> task) {
        jobMessage = message;
        job = worker.submit(task);
    }

    synchronized boolean busy() {
        return job != null && !job.isDone();
    }

    synchronized List<String> takeFlash() {
        List<String> copy = new ArrayList<>(flash);
        flash.clear();
        return copy;
    }

    synchronized void say(String message) {
        flash.add(message);
    }
}
