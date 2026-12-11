// This controller is the web side of the app: every page and button in the browser
// comes here, and it hands the real work to the same core classes as before.
package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.Executor;
import com.racenkai.fileorganizer.core.Journal;
import com.racenkai.fileorganizer.core.PlannedMove;
import com.racenkai.fileorganizer.core.Planner;
import com.racenkai.fileorganizer.core.Undo;
import com.racenkai.fileorganizer.data.FolderSetup;
import com.racenkai.fileorganizer.data.SortRecord;
import com.racenkai.fileorganizer.data.SortRecordRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

@Controller
public class OrganizerController {

    private final AppState state;
    private final SetupService setups;
    private final SortRecordRepository sortRecords;

    public OrganizerController(AppState state, SetupService setups, SortRecordRepository sortRecords) {
        this.state = state;
        this.setups = setups;
        this.sortRecords = sortRecords;
    }

    @GetMapping("/")
    public String home(Model model) {
        if (state.busy()) {
            return "redirect:/working";
        }
        List<String> notes = new ArrayList<>();
        if (!state.recovered.isEmpty()) {
            notes.add("Finished off a move that was interrupted last time:");
            notes.addAll(state.recovered);
            state.recovered.clear();
        }
        notes.addAll(state.takeFlash());
        model.addAttribute("notes", notes);
        model.addAttribute("messy", strings(state.messy));
        model.addAttribute("destinations", strings(state.destinations));
        model.addAttribute("depth", state.depth);
        model.addAttribute("setups", setups.all());
        return "home";
    }

    @PostMapping("/folders/add")
    public String addFolder(@RequestParam String list, @RequestParam String path) {
        Path folder;
        try {
            folder = SetupService.checkFolder(path);
        } catch (IllegalArgumentException e) {
            state.say(e.getMessage());
            return "redirect:/";
        }
        List<Path> target = "destinations".equals(list) ? state.destinations : state.messy;
        if (!target.contains(folder)) {
            target.add(folder);
        }
        return "redirect:/";
    }

    @PostMapping("/folders/remove")
    public String removeFolder(@RequestParam String list, @RequestParam int index) {
        List<Path> target = "destinations".equals(list) ? state.destinations : state.messy;
        if (index >= 0 && index < target.size()) {
            target.remove(index);
        }
        return "redirect:/";
    }

    @PostMapping("/sort")
    public String sort(@RequestParam(defaultValue = "0") int depth) {
        if (state.busy()) {
            return "redirect:/working";
        }
        state.depth = Math.max(0, Math.min(5, depth));
        if (state.messy.isEmpty() || state.destinations.isEmpty()) {
            state.say("Add at least one messy folder and one place to sort into.");
            return "redirect:/";
        }
        try {
            SetupService.checkNoOverlap(state.messy, state.destinations);
        } catch (IllegalArgumentException e) {
            state.say(e.getMessage());
            return "redirect:/";
        }
        List<Path> messy = new ArrayList<>(state.messy);
        List<Path> dest = new ArrayList<>(state.destinations);
        int levels = state.depth;
        state.start("Looking through your folders...", () -> {
            Planner planner = new Planner();
            List<PlannedMove> plan = planner.plan(messy, dest, levels);
            state.plan = plan;
            state.skipped = planner.getSkipped();
            state.indexedFolders = planner.getIndexedFolders();
            return "/preview";
        });
        return "redirect:/working";
    }

    @GetMapping("/working")
    public String working(Model model) {
        if (state.job == null) {
            return "redirect:/";
        }
        if (!state.job.isDone()) {
            model.addAttribute("message", state.jobMessage);
            return "busy";
        }
        try {
            String next = state.job.get();
            state.job = null;
            return "redirect:" + next;
        } catch (InterruptedException | ExecutionException e) {
            state.job = null;
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            state.say("Something went wrong: " + cause.getMessage()
                    + ". Anything already moved is in History and can be undone.");
            return "redirect:/";
        }
    }

    @GetMapping("/preview")
    public String preview(Model model) {
        if (state.plan == null) {
            return "redirect:/";
        }
        List<Views.Row> matched = new ArrayList<>();
        List<Views.Row> homeless = new ArrayList<>();
        int ready = 0;
        for (int i = 0; i < state.plan.size(); i++) {
            PlannedMove m = state.plan.get(i);
            Views.Row row = new Views.Row(i, m);
            if (m.needsAHome()) {
                homeless.add(row);
            } else {
                matched.add(row);
                if (m.isApply()) {
                    ready++;
                }
            }
        }
        model.addAttribute("matched", matched);
        model.addAttribute("homeless", homeless);
        model.addAttribute("summary", String.format(Locale.US,
                "%d items found, compared against %d folders: %d ready to move, %d for you to check, %d need a home.",
                state.plan.size(), state.indexedFolders, ready, matched.size() - ready, homeless.size()));
        model.addAttribute("skipped", state.skipped);
        model.addAttribute("notes", state.takeFlash());
        return "preview";
    }

    @PostMapping("/apply")
    public String apply(@RequestParam Map<String, String> form) {
        if (state.plan == null) {
            return "redirect:/";
        }
        List<String> problems = PlanUpdater.update(state.plan, form);
        if (!problems.isEmpty()) {
            problems.forEach(state::say);
            return "redirect:/preview";
        }
        List<PlannedMove> plan = state.plan;
        List<String> messy = strings(state.messy);
        List<String> destinations = strings(state.destinations);
        long count = plan.stream().filter(PlannedMove::isApply).count();
        if (count == 0) {
            state.say("Nothing is ticked.");
            return "redirect:/preview";
        }
        state.start("Moving " + count + " item(s)...", () -> {
            Executor.Result r = new Executor(state.journal).apply(plan);
            state.plan = null;
            if (!r.moved.isEmpty() || !r.skipped.isEmpty() || !r.failed.isEmpty()) {
                sortRecords.save(new SortRecord(r.session, System.currentTimeMillis(), r.moved.size(),
                        r.skipped.size(), r.failed.size(), messy, destinations));
            }
            state.say(r.moved.size() + " moved, " + r.skipped.size() + " skipped, " + r.failed.size()
                    + " failed. Use \"Undo last sort\" or History to put them back.");
            r.failed.forEach(s -> state.say("Failed: " + s));
            r.skipped.forEach(s -> state.say("Skipped: " + s));
            return "/";
        });
        return "redirect:/working";
    }

    @PostMapping("/cancel")
    public String cancel() {
        state.plan = null;
        return "redirect:/";
    }

    @PostMapping("/undo-last")
    public String undoLast() {
        return undo(() -> new Undo(state.journal).undoLastSession(), "/");
    }

    @GetMapping("/history")
    public String history(@RequestParam(defaultValue = "") String q, Model model) throws IOException {
        Map<String, SortRecord> records = new HashMap<>();
        for (SortRecord r : sortRecords.findAll()) {
            records.put(r.getSessionId(), r);
        }
        List<Views.SessionRow> sessions = new ArrayList<>();
        for (Journal.Session s : state.journal.sessions()) {
            sessions.add(new Views.SessionRow(s, records.get(s.id())));
        }
        Collections.reverse(sessions);
        List<Views.MoveRow> found = new ArrayList<>();
        String query = q.trim().toLowerCase(Locale.ROOT);
        if (!query.isEmpty()) {
            for (Journal.Entry e : state.journal.read()) {
                boolean shown = e.state == Journal.State.DONE || e.state == Journal.State.UNDONE;
                if (shown && e.from.getFileName().toString().toLowerCase(Locale.ROOT).contains(query)) {
                    found.add(0, new Views.MoveRow(e));
                }
            }
        }
        model.addAttribute("sessions", sessions);
        model.addAttribute("moves", found);
        model.addAttribute("q", q);
        model.addAttribute("notes", state.takeFlash());
        return "history";
    }

    @PostMapping("/history/undo-sort")
    public String undoSort(@RequestParam String session) {
        return undo(() -> new Undo(state.journal).undoSession(session), "/history");
    }

    @PostMapping("/history/undo-move")
    public String undoMove(@RequestParam String session, @RequestParam String id, @RequestParam(defaultValue = "") String q) {
        String back = q.isBlank() ? "/history" : "/history?q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8);
        return undo(() -> new Undo(state.journal).undoMove(session, id), back);
    }

    @PostMapping("/setups/save")
    public String saveSetup(@RequestParam String name) {
        try {
            FolderSetup saved = setups.saveCurrent(name, state.messy, state.destinations, state.depth);
            state.say("Saved the setup \"" + saved.getName() + "\".");
        } catch (IllegalArgumentException e) {
            state.say(e.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/setups/{id}/load")
    public String loadSetup(@PathVariable Long id) {
        FolderSetup setup = setups.find(id).orElse(null);
        if (setup == null) {
            state.say("That setup doesn't exist anymore.");
            return "redirect:/";
        }
        state.messy.clear();
        state.destinations.clear();
        List<String> missing = new ArrayList<>();
        loadInto(setup.getMessyFolders(), state.messy, missing);
        loadInto(setup.getDestinationFolders(), state.destinations, missing);
        state.depth = setup.getDepth();
        state.say("Loaded the setup \"" + setup.getName() + "\".");
        for (String m : missing) {
            state.say("Left out " + m + " because the folder isn't there anymore.");
        }
        return "redirect:/";
    }

    @PostMapping("/setups/{id}/delete")
    public String deleteSetup(@PathVariable Long id) {
        if (setups.delete(id)) {
            state.say("Deleted the setup.");
        }
        return "redirect:/";
    }

    private static void loadInto(List<String> saved, List<Path> target, List<String> missing) {
        for (String s : saved) {
            try {
                target.add(SetupService.checkFolder(s));
            } catch (IllegalArgumentException e) {
                missing.add(s);
            }
        }
    }

    private interface UndoStep {
        Undo.Result run() throws IOException;
    }

    private String undo(UndoStep step, String back) {
        if (state.busy()) {
            return "redirect:/working";
        }
        try {
            Undo.Result r = step.run();
            state.say(r.restored.size() + " item(s) put back.");
            r.problems.forEach(state::say);
        } catch (IOException e) {
            state.say("Undo failed: " + e.getMessage());
        }
        return "redirect:" + back;
    }

    private static List<String> strings(List<Path> paths) {
        List<String> out = new ArrayList<>();
        for (Path p : paths) {
            out.add(p.toString());
        }
        return out;
    }
}
