// The Matcher scores every folder by how well its name matches the
// file's name, and only a clear winner gets ticked automatically.
package com.racenkai.fileorganizer.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Matcher {
    public enum Confidence { HIGH, MEDIUM, LOW }

    public record Candidate(Path folder, double score, String reason) {
    }

    public record Match(Confidence confidence, List<Candidate> top) {
        public Candidate best() {
            return top.isEmpty() ? null : top.get(0);
        }
    }

    static final double NAME_HIT = 3.0;
    static final double PARENT_HIT = 1.0;
    static final double FILE_NAME_HIT = 0.5;
    static final double INNER_NAME_HIT = 1.0;
    static final double INNER_FILE_HIT = 0.25;
    static final double TYPE_MIX = 1.5;
    static final double HIGH = 4.0;
    static final double HIGH_MARGIN = 1.0;
    static final double MEDIUM = 2.0;

    private final FolderIndex index;

    public Matcher(FolderIndex index) {
        this.index = index;
    }

    public Match match(ScannedItem item) {
        List<Candidate> candidates = new ArrayList<>();
        Path currentFolder = item.path().getParent();

        for (FolderIndex.Entry f : index.entries()) {
            if (f.path.equals(currentFolder) || f.path.startsWith(item.path())) {
                continue;
            }
            double score = 0;
            List<String> nameHits = new ArrayList<>();
            List<String> parentHits = new ArrayList<>();
            List<String> fileHits = new ArrayList<>();

            for (String w : item.words()) {
                if (f.nameWords.contains(w)) {
                    score += NAME_HIT;
                    nameHits.add(w);
                } else if (f.parentWords.contains(w)) {
                    score += PARENT_HIT;
                    parentHits.add(w);
                }
                Integer count = f.fileWords.get(w);
                if (count != null) {
                    score += FILE_NAME_HIT * Math.min(count, 4);
                    fileHits.add(w);
                }
            }

            List<String> innerHits = new ArrayList<>();
            for (String w : item.innerWords()) {
                boolean hit = false;
                if (f.nameWords.contains(w)) {
                    score += INNER_NAME_HIT;
                    hit = true;
                }
                Integer count = f.fileWords.get(w);
                if (count != null) {
                    score += INNER_FILE_HIT * Math.min(count, 4);
                    hit = true;
                }
                if (hit) {
                    innerHits.add(w);
                }
            }
            if (score == 0) {
                continue;
            }

            String typeNote = null;
            if (!item.isFolder() && f.fileCount > 0 && !item.extension().isEmpty()) {
                int same = f.extensions.getOrDefault(item.extension(), 0);
                if (same > 0) {
                    double share = (double) same / f.fileCount;
                    score += TYPE_MIX * share;
                    typeNote = Math.round(share * 100) + "% of its files are ." + item.extension();
                }
            }
            candidates.add(new Candidate(f.path, score, reason(nameHits, parentHits, fileHits, innerHits, typeNote)));
        }

        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed()
                .thenComparingInt((Candidate c) -> -c.folder().getNameCount()));
        List<Candidate> top = new ArrayList<>(candidates.subList(0, Math.min(3, candidates.size())));

        return new Match(confidenceOf(top), top);
    }

    static Confidence confidenceOf(List<Candidate> top) {
        if (top.isEmpty()) {
            return Confidence.LOW;
        }
        double best = top.get(0).score();
        double second = top.size() > 1 ? top.get(1).score() : 0;
        if (best >= HIGH && best - second >= HIGH_MARGIN) {
            return Confidence.HIGH;
        }
        return best >= MEDIUM ? Confidence.MEDIUM : Confidence.LOW;
    }

    private static String reason(List<String> name, List<String> parent, List<String> files,
                                 List<String> inner, String typeNote) {
        List<String> parts = new ArrayList<>();
        if (!name.isEmpty()) {
            parts.add("folder name matches " + String.join(", ", name));
        }
        if (!parent.isEmpty()) {
            parts.add("inside a folder named " + String.join(", ", parent));
        }
        if (!files.isEmpty()) {
            parts.add("has files named like " + String.join(", ", files));
        }
        if (!inner.isEmpty()) {
            parts.add("contents look alike (" + String.join(", ", inner) + ")");
        }
        if (typeNote != null) {
            parts.add(typeNote);
        }
        return String.join("; ", parts);
    }
}
