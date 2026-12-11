package com.racenkai.fileorganizer.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.util.List;

@Entity
public class FolderSetup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(length = 8000)
    private String messyFolders;

    @Column(length = 8000)
    private String destinationFolders;

    private int depth;
    private long updatedAt;

    protected FolderSetup() {
    }

    public FolderSetup(String name) {
        this.name = name;
    }

    public void update(String name, List<String> messy, List<String> destinations, int depth) {
        this.name = name;
        this.messyFolders = Paths.join(messy);
        this.destinationFolders = Paths.join(destinations);
        this.depth = depth;
        this.updatedAt = System.currentTimeMillis();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<String> getMessyFolders() {
        return Paths.split(messyFolders);
    }

    public List<String> getDestinationFolders() {
        return Paths.split(destinationFolders);
    }

    public int getDepth() {
        return depth;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }
}
