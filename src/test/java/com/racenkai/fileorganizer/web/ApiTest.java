package com.racenkai.fileorganizer.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiTest extends WebTestBase {

    private String setupJson(String name, Path messy, Path destination, int depth) {
        return "{\"name\":" + json(name)
                + ",\"messy\":[" + json(messy.toString()) + "]"
                + ",\"destinations\":[" + json(destination.toString()) + "]"
                + ",\"depth\":" + depth + "}";
    }

    @Test
    void setupsCreateReadUpdateDelete() throws Exception {
        Path desktop = Files.createDirectories(tmp.resolve("Desktop"));
        Path docs = Files.createDirectories(tmp.resolve("Documents"));

        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson("Laptop", desktop, docs, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Laptop"))
                .andExpect(jsonPath("$.depth").value(1));

        Long id = setupRepository.findAll().get(0).getId();

        mvc.perform(get("/api/setups/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messyFolders[0]").value(desktop.toString()));

        mvc.perform(put("/api/setups/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson("Laptop 2", desktop, docs, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Laptop 2"));

        mvc.perform(get("/api/setups"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop 2"));

        mvc.perform(delete("/api/setups/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/setups/" + id)).andExpect(status().isNotFound());
        assertEquals(0, setupRepository.count());
    }

    @Test
    void badSetupsAreRefused() throws Exception {
        Path desktop = Files.createDirectories(tmp.resolve("Desktop"));
        Path inside = Files.createDirectories(tmp.resolve("Desktop/Docs"));

        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson("Missing", desktop, tmp.resolve("nope"), 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("Couldn't find a folder")));

        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson("Overlap", desktop, inside, 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("overlap")));

        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson(" ", desktop, tmp, 0)))
                .andExpect(status().isBadRequest());

        assertEquals(0, setupRepository.count());
    }

    @Test
    void sameNameTwiceIsRefused() throws Exception {
        Path desktop = Files.createDirectories(tmp.resolve("Desktop"));
        Path docs = Files.createDirectories(tmp.resolve("Documents"));
        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                .content(setupJson("Home", desktop, docs, 0))).andExpect(status().isCreated());

        mvc.perform(post("/api/setups").contentType(MediaType.APPLICATION_JSON)
                        .content(setupJson("home", desktop, docs, 0)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void previewIsNotFoundBeforeSorting() throws Exception {
        mvc.perform(get("/api/preview")).andExpect(status().isNotFound());
    }

    @Test
    void statusAndEmptyLists() throws Exception {
        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.busy").value(false))
                .andExpect(jsonPath("$.previewReady").value(false));
        mvc.perform(get("/api/sorts")).andExpect(status().isOk());
        mvc.perform(get("/api/moves").param("q", "anything")).andExpect(status().isOk());
        mvc.perform(get("/api/sorts/no-such-sort")).andExpect(status().isNotFound());
    }
}
