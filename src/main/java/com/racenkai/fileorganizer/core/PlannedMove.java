package com.racenkai.fileorganizer.core;

import java.nio.file.Path;
import java.util.List;

public class PlannedMove {
    private final ScannedItem item;
    private final Matcher.Confidence confidence;
    private final List<Matcher.Candidate> suggestions;
    private Path destination;
    private boolean apply;
    private String reason;

    public PlannedMove(ScannedItem item, Matcher.Match match) {
        this.item = item;
        this.confidence = match.confidence();
        this.suggestions = match.top();
        if (match.confidence() != Matcher.Confidence.LOW && match.best() != null) {
            this.destination = match.best().folder();
            this.reason = match.best().reason();
        } else {
            this.reason = "no folder matched well enough";
        }

        this.apply = match.confidence() == Matcher.Confidence.HIGH;
    }

    public ScannedItem getItem() {
        return item;
    }

    public Path getSource() {
        return item.path();
    }

    public Matcher.Confidence getConfidence() {
        return confidence;
    }

    public List<Matcher.Candidate> getSuggestions() {
        return suggestions;
    }

    public Path getDestination() {
        return destination;
    }

    public void setDestination(Path destination) {
        this.destination = destination;
        this.reason = "picked by you";
    }

    public boolean isApply() {
        return apply;
    }

    public void setApply(boolean apply) {
        this.apply = apply;
    }

    public String getReason() {
        return reason;
    }

    public boolean isFolder() {
        return item.isFolder();
    }

    public boolean needsAHome() {
        return destination == null;
    }
}
