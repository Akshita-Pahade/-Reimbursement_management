package com.expenseflow.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** One approver's slot on one expense; doubles as the approval log history. */
@Entity
@Table(name = "expense_approvals")
public class ExpenseApproval {
    public enum Status { WAITING, PENDING, APPROVED, REJECTED, SKIPPED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Expense expense;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private AppUser approver;
    private int stage;
    private int position;
    private boolean required;
    /** MANAGER, APPROVER or ADMIN (override). */
    private String capacity;
    @Enumerated(EnumType.STRING)
    private Status status = Status.WAITING;
    @Column(length = 1000)
    private String comment;
    private Instant actedAt;

    protected ExpenseApproval() {}

    public ExpenseApproval(Expense expense, AppUser approver, int stage, int position, boolean required, String capacity) {
        this.expense = expense;
        this.approver = approver;
        this.stage = stage;
        this.position = position;
        this.required = required;
        this.capacity = capacity;
    }

    public Long getId() { return id; }
    public Expense getExpense() { return expense; }
    public AppUser getApprover() { return approver; }
    public int getStage() { return stage; }
    public int getPosition() { return position; }
    public boolean isRequired() { return required; }
    public String getCapacity() { return capacity; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Instant getActedAt() { return actedAt; }
    public void setActedAt(Instant actedAt) { this.actedAt = actedAt; }
}
