package com.fitness.platform.program;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "exercises")
public class Exercise {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(nullable = false, columnDefinition = "text")
    private String technique;

    @Column(name = "media_url", length = 2048)
    private String mediaUrl;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected Exercise() {
    }

    public Exercise(String name, String technique, String mediaUrl) {
        this.name = name;
        this.technique = technique;
        this.mediaUrl = mediaUrl;
    }

    public void update(String name, String technique, String mediaUrl) {
        this.name = name;
        this.technique = technique;
        this.mediaUrl = mediaUrl;
    }

    public void archive() {
        this.active = false;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getTechnique() { return technique; }
    public String getMediaUrl() { return mediaUrl; }
    public boolean isActive() { return active; }
}
