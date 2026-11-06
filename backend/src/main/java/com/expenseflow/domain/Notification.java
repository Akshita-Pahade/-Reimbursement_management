package com.expenseflow.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser user;
    private String message;
    private Long expenseId;
    @Column(name = "is_read")
    private boolean read;
    private Instant createdAt = Instant.now();

    protected Notification() {}

    public Notification(AppUser user, String message, Long expenseId) {
        this.user = user;
        this.message = message;
        this.expenseId = expenseId;
    }

    public Long getId() { return id; }
    public String getMessage() { return message; }
    public Long getExpenseId() { return expenseId; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public Instant getCreatedAt() { return createdAt; }
}
