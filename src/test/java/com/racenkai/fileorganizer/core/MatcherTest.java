package com.racenkai.fileorganizer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatcherTest {
    @TempDir
    Path tmp;

    @Test
    void invoiceGoesToClientFolder() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Clients/Smith/Smith_contract.pdf"), "x");
        TestFolders.file(docs.resolve("Clients/Smith/Smith_invoice_Feb.pdf"), "x");
        TestFolders.file(docs.resolve("Clients/Jones/Jones_quote.pdf"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("Smith_invoice_March.pdf"), "x");

        List<PlannedMove> plan = new Planner().plan(List.of(mess), List.of(docs));

        assertEquals(1, plan.size());
        assertEquals(Matcher.Confidence.HIGH, plan.get(0).getConfidence());
        assertEquals(docs.resolve("Clients/Smith"), plan.get(0).getDestination());
        assertTrue(plan.get(0).isApply());
    }

    @Test
    void randomPhotoNeedsAHome() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Taxes/w2.pdf"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("IMG_20251102_101500.jpg"), "x");

        PlannedMove m = new Planner().plan(List.of(mess), List.of(docs)).get(0);

        assertTrue(m.needsAHome());
        assertNull(m.getDestination());
    }

    @Test
    void fileTypeBreaksATie() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Budget Sheets/budget_2024.xlsx"), "x");
        TestFolders.file(docs.resolve("Budget Letters/budget_letter.docx"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("budget_march.xlsx"), "x");

        PlannedMove m = new Planner().plan(List.of(mess), List.of(docs)).get(0);

        assertEquals(docs.resolve("Budget Sheets"), m.getDestination());
    }

    @Test
    void typeAloneIsNotEnough() throws Exception {
        Path docs = tmp.resolve("Documents");
        TestFolders.file(docs.resolve("Reports/q1.pdf"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("IMG_0001.pdf"), "x");

        assertTrue(new Planner().plan(List.of(mess), List.of(docs)).get(0).needsAHome());
    }

    @Test
    void looseFolderMatchesByItsContents() throws Exception {
        Path pics = tmp.resolve("Pictures");
        TestFolders.file(pics.resolve("Vacations/hawaii_beach.jpg"), "x");
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("Maui vacation/beach1.jpg"), "x");

        PlannedMove m = new Planner().plan(List.of(mess), List.of(pics)).get(0);

        assertTrue(m.isFolder());
        assertEquals(pics.resolve("Vacations"), m.getDestination());
    }

    @Test
    void projectFoldersAreLeftAlone() throws Exception {
        Path mess = tmp.resolve("Desktop");
        TestFolders.file(mess.resolve("my-app/package.json"), "{}");
        Planner planner = new Planner();
        assertTrue(planner.plan(List.of(mess), List.of(Files.createDirectories(tmp.resolve("Documents")))).isEmpty());
        assertEquals(1, planner.getSkipped().size());
    }
}
