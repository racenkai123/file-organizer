// This is the database side: every finished sort is saved as a row with
// how many files moved, were skipped or failed, and which folders it used.

package com.racenkai.fileorganizer.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.util.List;

@Entity
public class SortRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sessionId;

    private long sortedAt;
    private int moved;
    private int skipped;
    private int failed;

    @Column(length = 8000)
    private String messyFolders;

    @Column(length = 8000)
    private String destinationFolders;

    protected SortRecord() {
    }

    public SortRecord(String sessionId, long sortedAt, int moved, int skipped, int failed,
                      List<String> messyFolders, List<String> destinationFolders) {
        this.sessionId = sessionId;
        this.sortedAt = sortedAt;
        this.moved = moved;
        this.skipped = skipped;
        this.failed = failed;
        this.messyFolders = Paths.join(messyFolders);
        this.destinationFolders = Paths.join(destinationFolders);
    }

    public Long getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public long getSortedAt() {
        return sortedAt;
    }

    public int getMoved() {
        return moved;
    }

    public int getSkipped() {
        return skipped;
    }

    public int getFailed() {
        return failed;
    }

    public List<String> getMessyFolders() {
        return Paths.split(messyFolders);
    }

    public List<String> getDestinationFolders() {
        return Paths.split(destinationFolders);
    }
}
