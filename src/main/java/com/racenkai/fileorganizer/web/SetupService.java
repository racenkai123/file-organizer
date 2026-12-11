package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.data.FolderSetup;
import com.racenkai.fileorganizer.data.FolderSetupRepository;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class SetupService {

    private final FolderSetupRepository setups;

    public SetupService(FolderSetupRepository setups) {
        this.setups = setups;
    }

    public static Path checkFolder(String raw) {
        String cleaned = PlanUpdater.clean(raw);
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Paste a folder path into the box first.");
        }
        Path folder;
        try {
            folder = Path.of(cleaned);
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("\"" + cleaned + "\" isn't a valid folder path.");
        }
        if (!folder.isAbsolute()) {
            throw new IllegalArgumentException("\"" + cleaned + "\" needs to be a full folder path, like C:\\Users\\you\\Documents.");
        }
        folder = folder.normalize();
        if (!Files.isDirectory(folder)) {
            throw new IllegalArgumentException("Couldn't find a folder at " + folder + ".");
        }
        return folder;
    }

    public static void checkNoOverlap(List<Path> messy, List<Path> destinations) {
        for (Path m : messy) {
            for (Path d : destinations) {
                if (d.startsWith(m) || m.startsWith(d)) {
                    throw new IllegalArgumentException(d + " and " + m + " overlap. Pick folders that aren't inside each other.");
                }
            }
        }
    }

    public List<FolderSetup> all() {
        return setups.findAllByOrderByNameAsc();
    }

    public Optional<FolderSetup> find(Long id) {
        return setups.findById(id);
    }

    public FolderSetup create(String name, List<String> messy, List<String> destinations, Integer depth) {
        return save(null, name, messy, destinations, depth);
    }

    public FolderSetup update(Long id, String name, List<String> messy, List<String> destinations, Integer depth) {
        return save(id, name, messy, destinations, depth);
    }

    public FolderSetup saveCurrent(String name, List<Path> messy, List<Path> destinations, int depth) {
        String cleanName = checkName(name);
        Long existing = setups.findByNameIgnoreCase(cleanName).map(FolderSetup::getId).orElse(null);
        return save(existing, cleanName, strings(messy), strings(destinations), depth);
    }

    public boolean delete(Long id) {
        if (!setups.existsById(id)) {
            return false;
        }
        setups.deleteById(id);
        return true;
    }

    private FolderSetup save(Long id, String name, List<String> messy, List<String> destinations, Integer depth) {
        String cleanName = checkName(name);
        if (messy == null || messy.isEmpty() || destinations == null || destinations.isEmpty()) {
            throw new IllegalArgumentException("A setup needs at least one messy folder and one place to sort into.");
        }
        int levels = depth == null ? 0 : depth;
        if (levels < 0 || levels > 5) {
            throw new IllegalArgumentException("Depth has to be between 0 and 5.");
        }
        List<Path> messyPaths = new ArrayList<>();
        for (String m : messy) {
            messyPaths.add(checkFolder(m));
        }
        List<Path> destPaths = new ArrayList<>();
        for (String d : destinations) {
            destPaths.add(checkFolder(d));
        }
        checkNoOverlap(messyPaths, destPaths);

        Optional<FolderSetup> sameName = setups.findByNameIgnoreCase(cleanName);
        if (sameName.isPresent() && !sameName.get().getId().equals(id)) {
            throw new IllegalArgumentException("There's already a setup called \"" + cleanName + "\".");
        }
        FolderSetup setup;
        if (id == null) {
            setup = new FolderSetup(cleanName);
        } else {
            setup = setups.findById(id).orElseThrow(() -> new NotFound("No setup with id " + id + "."));
        }
        setup.update(cleanName, strings(messyPaths), strings(destPaths), levels);
        return setups.save(setup);
    }

    private static String checkName(String name) {
        String cleaned = name == null ? "" : name.trim();
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Give the setup a name.");
        }
        if (cleaned.length() > 60) {
            throw new IllegalArgumentException("Keep the name under 60 characters.");
        }
        return cleaned;
    }

    static List<String> strings(List<Path> paths) {
        List<String> out = new ArrayList<>();
        for (Path p : paths) {
            out.add(p.toString());
        }
        return out;
    }

    public static class NotFound extends RuntimeException {
        public NotFound(String message) {
            super(message);
        }
    }
}
