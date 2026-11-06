package com.expenseflow.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/** Approval rule that applies to expenses submitted by {@code subject}. */
@Entity
@Table(name = "approval_rules", uniqueConstraints = @UniqueConstraint(columnNames = "subject_id"))
public class ApprovalRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Company company;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "subject_id")
    private AppUser subject;
    private String description;
    @ManyToOne(fetch = FetchType.EAGER)
    private AppUser manager;
    private boolean managerIsApprover;
    private boolean sequential;
    private Integer minApprovalPercentage;

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<RuleApprover> approvers = new ArrayList<>();

    protected ApprovalRule() {}

    public ApprovalRule(Company company, AppUser subject) {
        this.company = company;
        this.subject = subject;
    }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public AppUser getSubject() { return subject; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public AppUser getManager() { return manager; }
    public void setManager(AppUser manager) { this.manager = manager; }
    public boolean isManagerIsApprover() { return managerIsApprover; }
    public void setManagerIsApprover(boolean v) { this.managerIsApprover = v; }
    public boolean isSequential() { return sequential; }
    public void setSequential(boolean sequential) { this.sequential = sequential; }
    public Integer getMinApprovalPercentage() { return minApprovalPercentage; }
    public void setMinApprovalPercentage(Integer v) { this.minApprovalPercentage = v; }
    public List<RuleApprover> getApprovers() { return approvers; }
}
