package com.expenseflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "rule_approvers")
public class RuleApprover {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private ApprovalRule rule;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private AppUser user;
    private int position;
    private boolean required;

    protected RuleApprover() {}

    public RuleApprover(ApprovalRule rule, AppUser user, int position, boolean required) {
        this.rule = rule;
        this.user = user;
        this.position = position;
        this.required = required;
    }

    public AppUser getUser() { return user; }
    public int getPosition() { return position; }
    public boolean isRequired() { return required; }
}
