package com.expenseflow.service;

import com.expenseflow.domain.*;
import com.expenseflow.repo.Repos.RuleRepo;
import com.expenseflow.repo.Repos.UserRepo;
import com.expenseflow.service.Dto.*;
import com.expenseflow.web.ApiException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RuleService {
    private final RuleRepo rules;
    private final UserRepo users;
    private final UserService userService;

    public RuleService(RuleRepo rules, UserRepo users, UserService userService) {
        this.rules = rules;
        this.users = users;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<RuleDto> list(AppUser admin) {
        return rules.findByCompanyId(admin.getCompany().getId()).stream().map(RuleService::toDto).toList();
    }

    /** The saved rule for a user, or null when none exists yet. */
    @Transactional(readOnly = true)
    public RuleDto get(AppUser admin, Long userId) {
        userService.companyUser(admin, userId);
        return rules.findBySubjectId(userId).map(RuleService::toDto).orElse(null);
    }

    @Transactional
    public RuleDto save(AppUser admin, Long userId, RuleRequest r) {
        AppUser subject = userService.companyUser(admin, userId);
        List<RuleApproverInput> inputs = r.approvers() == null ? List.of() : r.approvers();
        Set<Long> seen = new HashSet<>();
        for (RuleApproverInput in : inputs) {
            if (in.userId().equals(subject.getId())) throw ApiException.bad("A user cannot approve their own expenses");
            if (!seen.add(in.userId())) throw ApiException.bad("An approver is listed more than once");
        }
        AppUser manager = r.managerId() == null ? null : userService.companyUser(admin, r.managerId());
        if (r.managerIsApprover() && manager == null) throw ApiException.bad("Choose a manager to make them an approver");
        if (inputs.isEmpty() && !r.managerIsApprover()) throw ApiException.bad("Add at least one approver (or enable the manager as approver)");

        ApprovalRule rule = rules.findBySubjectId(userId).orElseGet(() -> new ApprovalRule(admin.getCompany(), subject));
        rule.setDescription(r.description());
        rule.setManager(manager);
        rule.setManagerIsApprover(r.managerIsApprover());
        rule.setSequential(r.sequential());
        rule.setMinApprovalPercentage(r.minApprovalPercentage() == null || r.minApprovalPercentage() == 0 ? null : r.minApprovalPercentage());
        rule.getApprovers().clear();
        rules.saveAndFlush(rule);
        int pos = 0;
        for (RuleApproverInput in : inputs) {
            AppUser u = userService.companyUser(admin, in.userId());
            rule.getApprovers().add(new RuleApprover(rule, u, pos++, in.required()));
        }
        // Keep the user's own manager in sync with the rule's manager (the wireframe edits it here).
        if (manager != null && !manager.equals(subject.getManager())) {
            subject.setManager(manager);
            if (manager.getRole() == AppUser.Role.EMPLOYEE) manager.setRole(AppUser.Role.MANAGER);
        }
        return toDto(rules.save(rule));
    }

    @Transactional
    public void delete(AppUser admin, Long userId) {
        userService.companyUser(admin, userId);
        rules.findBySubjectId(userId).ifPresent(rules::delete);
    }

    static RuleDto toDto(ApprovalRule r) {
        AppUser m = r.getManager();
        return new RuleDto(r.getId(), r.getSubject().getId(), r.getSubject().getName(), r.getDescription(),
                m == null ? null : m.getId(), m == null ? null : m.getName(), r.isManagerIsApprover(), r.isSequential(),
                r.getMinApprovalPercentage(),
                r.getApprovers().stream().map(a -> new RuleApproverDto(a.getUser().getId(), a.getUser().getName(), a.isRequired())).toList());
    }
}
