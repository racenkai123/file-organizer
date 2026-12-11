// This is the REST API: the same data the pages show, sent as JSON, so another program or
// a phone app could use the organizer too.
package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.Journal;
import com.racenkai.fileorganizer.core.PlannedMove;
import com.racenkai.fileorganizer.data.FolderSetup;
import com.racenkai.fileorganizer.data.SortRecord;
import com.racenkai.fileorganizer.data.SortRecordRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    public record Status(boolean busy, List<String> messy, List<String> destinations, int depth, boolean previewReady) {
    }

    public record PreviewItem(int index, String name, boolean folder, String from, String to,
                              String confidence, String reason, boolean ticked) {
    }

    public record MoveItem(String session, String id, String name, String from, String to, String state, long time) {
    }

    public record SetupRequest(String name, List<String> messy, List<String> destinations, Integer depth) {
    }

    private final AppState state;
    private final SetupService setups;
    private final SortRecordRepository sortRecords;

    public ApiController(AppState state, SetupService setups, SortRecordRepository sortRecords) {
        this.state = state;
        this.setups = setups;
        this.sortRecords = sortRecords;
    }

    @GetMapping("/status")
    public Status status() {
        return new Status(state.busy(), SetupService.strings(state.messy), SetupService.strings(state.destinations),
                state.depth, state.plan != null);
    }

    @GetMapping("/preview")
    public ResponseEntity<?> preview() {
        List<PlannedMove> plan = state.plan;
        if (plan == null) {
            return ResponseEntity.status(404).body(error("There's no preview right now. Click Sort first."));
        }
        List<PreviewItem> items = new ArrayList<>();
        for (int i = 0; i < plan.size(); i++) {
            PlannedMove m = plan.get(i);
            items.add(new PreviewItem(i, m.getItem().name(), m.isFolder(), m.getSource().toString(),
                    m.getDestination() == null ? null : m.getDestination().toString(),
                    m.getConfidence().name().toLowerCase(Locale.ROOT), m.getReason(), m.isApply()));
        }
        return ResponseEntity.ok(items);
    }

    @GetMapping("/sorts")
    public List<SortRecord> sorts() {
        return sortRecords.findAllByOrderBySortedAtDesc();
    }

    @GetMapping("/sorts/{sessionId}")
    public ResponseEntity<?> sort(@PathVariable String sessionId) {
        return sortRecords.findBySessionId(sessionId)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404).body(error("No sort with that id.")));
    }

    @GetMapping("/moves")
    public List<MoveItem> moves(@RequestParam(defaultValue = "") String q) throws IOException {
        String query = q.trim().toLowerCase(Locale.ROOT);
        List<MoveItem> out = new ArrayList<>();
        for (Journal.Entry e : state.journal.read()) {
            boolean shown = e.state == Journal.State.DONE || e.state == Journal.State.UNDONE;
            String name = e.from.getFileName().toString();
            if (shown && (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query))) {
                out.add(0, new MoveItem(e.session, e.id, name, e.from.toString(), e.to.toString(),
                        e.state.name().toLowerCase(Locale.ROOT), e.time));
            }
        }
        return out;
    }

    @GetMapping("/setups")
    public List<FolderSetup> listSetups() {
        return setups.all();
    }

    @GetMapping("/setups/{id}")
    public ResponseEntity<?> getSetup(@PathVariable Long id) {
        return setups.find(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404).body(error("No setup with id " + id + ".")));
    }

    @PostMapping("/setups")
    public ResponseEntity<?> createSetup(@RequestBody SetupRequest body) {
        try {
            FolderSetup saved = setups.create(body.name(), body.messy(), body.destinations(), body.depth());
            return ResponseEntity.status(201).body(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(error(e.getMessage()));
        }
    }

    @PutMapping("/setups/{id}")
    public ResponseEntity<?> updateSetup(@PathVariable Long id, @RequestBody SetupRequest body) {
        try {
            return ResponseEntity.ok(setups.update(id, body.name(), body.messy(), body.destinations(), body.depth()));
        } catch (SetupService.NotFound e) {
            return ResponseEntity.status(404).body(error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(error(e.getMessage()));
        }
    }

    @DeleteMapping("/setups/{id}")
    public ResponseEntity<?> deleteSetup(@PathVariable Long id) {
        if (!setups.delete(id)) {
            return ResponseEntity.status(404).body(error("No setup with id " + id + "."));
        }
        return ResponseEntity.noContent().build();
    }

    private static Map<String, String> error(String message) {
        return Map.of("error", message);
    }
}
