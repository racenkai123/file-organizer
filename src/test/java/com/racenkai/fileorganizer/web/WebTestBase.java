package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.data.FolderSetupRepository;
import com.racenkai.fileorganizer.data.SortRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@AutoConfigureMockMvc
abstract class WebTestBase {

    private static final Path JOURNAL_DIR = tempDir();

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("organizer.journal", () -> JOURNAL_DIR.resolve("journal.txt").toString());
        registry.add("organizer.open-browser", () -> "false");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:organizer-test;DB_CLOSE_DELAY=-1");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    AppState state;

    @Autowired
    SortRecordRepository sortRecords;

    @Autowired
    FolderSetupRepository setupRepository;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() throws Exception {
        waitForJob();
        state.job = null;
        state.messy.clear();
        state.destinations.clear();
        state.plan = null;
        state.depth = 0;
        state.takeFlash();
        sortRecords.deleteAll();
        setupRepository.deleteAll();
    }

    void waitForJob() throws Exception {
        if (state.job != null) {
            try {
                state.job.get(30, TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException ignored) {
            }
        }
    }

    static Path file(Path p) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, "x");
        Files.setLastModifiedTime(p, FileTime.from(Instant.now().minusSeconds(120)));
        return p;
    }

    static String json(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("organizer-journal");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
