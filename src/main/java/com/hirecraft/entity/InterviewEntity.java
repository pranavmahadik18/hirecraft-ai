package com.hirecraft.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "interviews")
public class InterviewEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, length = 100)
    private String role;

    @Column(nullable = false, length = 30)
    private String level;

    @Column(nullable = false, length = 30)
    private String category;

    @Column(nullable = false, length = 20)
    private String difficulty;

    @Column(nullable = false, length = 20)
    private String status = "in_progress";

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderColumn(name = "question_order")
    private List<InterviewQuestionEntity> questions = new ArrayList<>();

    @Column(columnDefinition = "LONGTEXT")
    private String reportJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected InterviewEntity() {}

    public InterviewEntity(UserEntity user, String role, String level, String category, String difficulty) {
        this.id = UUID.randomUUID().toString();
        this.user = user;
        this.role = role;
        this.level = level;
        this.category = category;
        this.difficulty = difficulty;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    public void addQuestion(String question) {
        questions.add(new InterviewQuestionEntity(this, question));
    }

    public String getId() { return id; }
    public UserEntity getUser() { return user; }
    public String getRole() { return role; }
    public String getLevel() { return level; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<InterviewQuestionEntity> getQuestions() { return questions; }
    public String getReportJson() { return reportJson; }
    public void setReportJson(String reportJson) { this.reportJson = reportJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
