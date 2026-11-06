package com.expenseflow.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "expenses")
public class Expense {
    public enum Status { DRAFT, WAITING_APPROVAL, APPROVED, REJECTED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private AppUser owner;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Company company;
    private String description;
    private String category;
    private LocalDate expenseDate;
    private String paidBy;
    @Column(length = 1000)
    private String remarks;
    @Column(precision = 19, scale = 2)
    private BigDecimal amount;
    private String currency;
    @Enumerated(EnumType.STRING)
    private Status status = Status.DRAFT;
    private String receiptPath;
    private String receiptName;
    /** Snapshot of the rule's minimum approval percentage taken at submit time. */
    private Integer minApprovalPercentage;
    private Instant createdAt = Instant.now();
    private Instant submittedAt;
    private Instant decidedAt;

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stage ASC, position ASC")
    private List<ExpenseApproval> approvals = new ArrayList<>();

    protected Expense() {}

    public Expense(AppUser owner) {
        this.owner = owner;
        this.company = owner.getCompany();
    }

    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public Company getCompany() { return company; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public String getPaidBy() { return paidBy; }
    public void setPaidBy(String paidBy) { this.paidBy = paidBy; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getReceiptPath() { return receiptPath; }
    public void setReceiptPath(String receiptPath) { this.receiptPath = receiptPath; }
    public String getReceiptName() { return receiptName; }
    public void setReceiptName(String receiptName) { this.receiptName = receiptName; }
    public Integer getMinApprovalPercentage() { return minApprovalPercentage; }
    public void setMinApprovalPercentage(Integer v) { this.minApprovalPercentage = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public List<ExpenseApproval> getApprovals() { return approvals; }
}
