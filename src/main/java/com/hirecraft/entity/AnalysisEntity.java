package com.hirecraft.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ats_analyses")
public class AnalysisEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false, length = 100)
    private String jobTitle;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String resultJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AnalysisEntity() {}

    public AnalysisEntity(UserEntity user, String fileName, String jobTitle, int score, String resultJson) {
        this.id = UUID.randomUUID().toString();
        this.user = user;
        this.fileName = fileName;
        this.jobTitle = jobTitle;
        this.score = score;
        this.resultJson = resultJson;
    }

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public String getId() { return id; }
    public UserEntity getUser() { return user; }
    public String getFileName() { return fileName; }
    public String getJobTitle() { return jobTitle; }
    public int getScore() { return score; }
    public String getResultJson() { return resultJson; }
    public Instant getCreatedAt() { return createdAt; }
}
