package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.PlannedMove;
import com.racenkai.fileorganizer.core.Planner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanUpdaterTest {
    @TempDir
    Path tmp;

    private static void file(Path p, String content) throws Exception {
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        Files.setLastModifiedTime(p, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() - 60_000));
    }

    private List<PlannedMove> plan() throws Exception {
        Path docs = tmp.resolve("Documents");
        file(docs.resolve("Clients/Smith/Smith_contract.pdf"), "x");
        file(docs.resolve("Clients/Smith/Smith_invoice_Feb.pdf"), "x");
        file(docs.resolve("Clients/Jones/Jones_quote.pdf"), "x");
        Path mess = tmp.resolve("Desktop");
        file(mess.resolve("Smith_invoice_March.pdf"), "x");
        file(mess.resolve("IMG_20251102_101500.jpg"), "x");
        List<PlannedMove> plan = new Planner().plan(List.of(mess), List.of(docs));
        plan.sort((a, b) -> a.getItem().name().compareTo(b.getItem().name()));
        return plan;
    }

    @Test
    void untickedBoxIsNotMoved() throws Exception {
        List<PlannedMove> plan = plan();
        assertTrue(plan.get(1).isApply());

        List<String> problems = PlanUpdater.update(plan, new HashMap<>());

        assertTrue(problems.isEmpty());
        assertFalse(plan.get(1).isApply());
        assertFalse(plan.get(0).isApply());
    }

    @Test
    void pickedFolderReplacesTheGuess() throws Exception {
        List<PlannedMove> plan = plan();
        Path jones = tmp.resolve("Documents/Clients/Jones");
        Map<String, String> form = new HashMap<>();
        form.put("apply_1", "on");
        form.put("dest_1", jones.toString());

        PlanUpdater.update(plan, form);

        assertEquals(jones, plan.get(1).getDestination());
        assertTrue(plan.get(1).isApply());
    }

    @Test
    void typedFolderGivesAHomeAndTicksIt() throws Exception {
        List<PlannedMove> plan = plan();
        assertTrue(plan.get(0).needsAHome());
        Path photos = tmp.resolve("Documents/Photos");
        Map<String, String> form = new HashMap<>();
        form.put("other_0", "\"" + photos + "\"");

        List<String> problems = PlanUpdater.update(plan, form);

        assertTrue(problems.isEmpty());
        assertEquals(photos, plan.get(0).getDestination());
        assertTrue(plan.get(0).isApply());
    }

    @Test
    void relativePathIsAProblem() throws Exception {
        List<PlannedMove> plan = plan();
        Map<String, String> form = new HashMap<>();
        form.put("other_0", "Photos");

        List<String> problems = PlanUpdater.update(plan, form);

        assertEquals(1, problems.size());
        assertTrue(plan.get(0).needsAHome());
        assertFalse(plan.get(0).isApply());
    }
}
