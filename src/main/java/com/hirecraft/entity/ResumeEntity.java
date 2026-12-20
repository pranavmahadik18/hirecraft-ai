package com.hirecraft.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resumes")
public class ResumeEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 20)
    private String template;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String contentJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ResumeEntity() {}

    public ResumeEntity(UserEntity user, String title, String template, String contentJson) {
        this.id = UUID.randomUUID().toString();
        this.user = user;
        this.title = title;
        this.template = template;
        this.contentJson = contentJson;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public UserEntity getUser() { return user; }
    public String getTitle() { return title; }
    public String getTemplate() { return template; }
    public String getContentJson() { return contentJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void update(String title, String template, String contentJson) {
        this.title = title;
        this.template = template;
        this.contentJson = contentJson;
    }
}
