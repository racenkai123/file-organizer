package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.PlannedMove;
import com.racenkai.fileorganizer.data.SortRecord;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebPagesTest extends WebTestBase {

    @Test
    void homePageShows() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Messy folders")))
                .andExpect(content().string(containsString("Saved setups")));
    }

    @Test
    void missingFolderIsRefused() throws Exception {
        Path nowhere = tmp.resolve("not-here");
        mvc.perform(post("/folders/add").param("list", "messy").param("path", nowhere.toString()))
                .andExpect(redirectedUrl("/"));

        assertTrue(state.messy.isEmpty());
        mvc.perform(get("/")).andExpect(content().string(containsString("find a folder at")));
    }

    @Test
    void overlappingFoldersAreRefused() throws Exception {
        Files.createDirectories(tmp.resolve("Desktop/Docs"));
        addFolder("messy", tmp.resolve("Desktop"));
        addFolder("destinations", tmp.resolve("Desktop/Docs"));

        mvc.perform(post("/sort").param("depth", "0")).andExpect(redirectedUrl("/"));

        assertEquals(null, state.job);
    }

    @Test
    void sortPreviewApplyAndUndo() throws Exception {
        Path docs = tmp.resolve("Documents");
        file(docs.resolve("Clients/Smith/Smith_contract.pdf"));
        file(docs.resolve("Clients/Smith/Smith_invoice_Feb.pdf"));
        file(docs.resolve("Clients/Jones/Jones_quote.pdf"));
        Path invoice = file(tmp.resolve("Desktop/Smith_invoice_March.pdf"));
        Path smith = docs.resolve("Clients/Smith");
        addFolder("messy", tmp.resolve("Desktop"));
        addFolder("destinations", docs);

        mvc.perform(post("/sort").param("depth", "0")).andExpect(redirectedUrl("/working"));
        waitForJob();
        mvc.perform(get("/working")).andExpect(redirectedUrl("/preview"));
        mvc.perform(get("/preview"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Smith_invoice_March.pdf")));

        int index = indexOf(state.plan, "Smith_invoice_March.pdf");
        mvc.perform(post("/apply")
                        .param("apply_" + index, "on")
                        .param("dest_" + index, smith.toString()))
                .andExpect(redirectedUrl("/working"));
        waitForJob();
        mvc.perform(get("/working")).andExpect(redirectedUrl("/"));

        assertFalse(Files.exists(invoice));
        assertTrue(Files.exists(smith.resolve("Smith_invoice_March.pdf")));
        List<SortRecord> records = sortRecords.findAllByOrderBySortedAtDesc();
        assertEquals(1, records.size());
        assertEquals(1, records.get(0).getMoved());

        mvc.perform(get("/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Desktop")));

        mvc.perform(post("/undo-last")).andExpect(redirectedUrl("/"));
        assertTrue(Files.exists(invoice));
        assertFalse(Files.exists(smith.resolve("Smith_invoice_March.pdf")));
    }

    @Test
    void saveAndLoadASetup() throws Exception {
        Files.createDirectories(tmp.resolve("Desktop"));
        Files.createDirectories(tmp.resolve("Documents"));
        addFolder("messy", tmp.resolve("Desktop"));
        addFolder("destinations", tmp.resolve("Documents"));

        mvc.perform(post("/setups/save").param("name", "Test setup")).andExpect(redirectedUrl("/"));
        assertEquals(1, setupRepository.count());

        state.messy.clear();
        state.destinations.clear();
        Long id = setupRepository.findAll().get(0).getId();
        mvc.perform(post("/setups/" + id + "/load")).andExpect(redirectedUrl("/"));

        assertEquals(List.of(tmp.resolve("Desktop")), state.messy);
        assertEquals(List.of(tmp.resolve("Documents")), state.destinations);

        mvc.perform(post("/setups/" + id + "/delete")).andExpect(redirectedUrl("/"));
        assertEquals(0, setupRepository.count());
    }

    private void addFolder(String list, Path folder) throws Exception {
        mvc.perform(post("/folders/add").param("list", list).param("path", folder.toString()))
                .andExpect(redirectedUrl("/"));
    }

    private static int indexOf(List<PlannedMove> plan, String name) {
        for (int i = 0; i < plan.size(); i++) {
            if (plan.get(i).getItem().name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError(name + " isn't in the preview");
    }
}
