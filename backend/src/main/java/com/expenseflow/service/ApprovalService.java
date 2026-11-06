package com.expenseflow.service;

import com.expenseflow.domain.*;
import com.expenseflow.domain.ExpenseApproval.Status;
import com.expenseflow.repo.Repos.*;
import com.expenseflow.service.Dto.ApprovalRow;
import com.expenseflow.web.ApiException;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The approval engine.
 * <ul>
 *   <li>Manager-first: when the rule says the manager is an approver, they review before anyone else.</li>
 *   <li>Sequential: approvers act one at a time in the listed order; otherwise all are asked at once.</li>
 *   <li>Required approvers: a rejection from one auto-rejects the expense; all of them must approve.</li>
 *   <li>Minimum percentage: share of approvers that must approve (blank = everyone). The expense is
 *       approved as soon as the share is met and all required approvers agreed, and rejected as soon as
 *       the share can no longer be reached.</li>
 * </ul>
 */
@Service
public class ApprovalService {
    private final RuleRepo rules;
    private final UserRepo users;
    private final ExpenseRepo expenses;
    private final ApprovalRepo approvals;
    private final NotificationService notifications;
    private final CurrencyService currency;

    public ApprovalService(RuleRepo rules, UserRepo users, ExpenseRepo expenses, ApprovalRepo approvals,
                           NotificationService notifications, CurrencyService currency) {
        this.rules = rules;
        this.users = users;
        this.expenses = expenses;
        this.approvals = approvals;
        this.notifications = notifications;
        this.currency = currency;
    }

    /** Builds the approval slots for a freshly submitted expense and kicks the workflow off. */
    @Transactional
    public void start(Expense e) {
        AppUser owner = e.getOwner();
        e.getApprovals().clear();
        Optional<ApprovalRule> rule = rules.findBySubjectId(owner.getId());
        Set<Long> used = new HashSet<>(List.of(owner.getId()));
        int stage = 0, pos = 0;

        if (rule.isPresent()) {
            ApprovalRule r = rule.get();
            e.setMinApprovalPercentage(r.getMinApprovalPercentage());
            if (r.isManagerIsApprover() && r.getManager() != null && used.add(r.getManager().getId()))
                e.getApprovals().add(new ExpenseApproval(e, r.getManager(), stage++, pos++, true, "MANAGER"));
            for (RuleApprover a : r.getApprovers()) {
                if (!a.getUser().isActive() || !used.add(a.getUser().getId())) continue;
                e.getApprovals().add(new ExpenseApproval(e, a.getUser(), stage, pos++, a.isRequired(), "APPROVER"));
                if (r.isSequential()) stage++;
            }
        } else {
            e.setMinApprovalPercentage(null);
            AppUser fallback = owner.getManager();
            if (fallback == null) {
                fallback = users.findByCompanyIdOrderByNameAsc(owner.getCompany().getId()).stream()
                        .filter(u -> u.getRole() == AppUser.Role.ADMIN && u.isActive() && !u.getId().equals(owner.getId()))
                        .findFirst().orElse(null);
            }
            if (fallback != null) e.getApprovals().add(new ExpenseApproval(e, fallback, 0, 0, true, "MANAGER"));
        }

        e.setStatus(Expense.Status.WAITING_APPROVAL);
        e.setSubmittedAt(Instant.now());
        e.setDecidedAt(null);
        if (e.getApprovals().isEmpty()) {
            finish(e, Expense.Status.APPROVED);
            return;
        }
        activateNextStage(e);
    }

    @Transactional
    public void decide(AppUser actor, Long expenseId, String action, String comment) {
        Expense e = load(actor, expenseId);
        if (e.getStatus() != Expense.Status.WAITING_APPROVAL) throw ApiException.bad("This request is no longer awaiting approval");
        ExpenseApproval slot = e.getApprovals().stream()
                .filter(a -> a.getApprover().getId().equals(actor.getId()) && a.getStatus() == Status.PENDING)
                .findFirst().orElseThrow(() -> ApiException.forbidden("It is not your turn to review this request"));
        boolean approve = isApprove(action);
        slot.setStatus(approve ? Status.APPROVED : Status.REJECTED);
        slot.setComment(blankToNull(comment));
        slot.setActedAt(Instant.now());
        notifications.notify(e.getOwner(), actor.getName() + (approve ? " approved" : " rejected") + " your expense \"" + e.getDescription() + "\"", e.getId());
        evaluate(e);
    }

    /** Admin force-decision for stuck or urgent requests. */
    @Transactional
    public void override(AppUser admin, Long expenseId, String action, String comment) {
        Expense e = load(admin, expenseId);
        if (e.getStatus() != Expense.Status.WAITING_APPROVAL) throw ApiException.bad("This request is no longer awaiting approval");
        boolean approve = isApprove(action);
        ExpenseApproval log = new ExpenseApproval(e, admin, 99, 0, false, "ADMIN");
        log.setStatus(approve ? Status.APPROVED : Status.REJECTED);
        log.setComment(blankToNull(comment) == null ? "Admin override" : "Admin override: " + comment.trim());
        log.setActedAt(Instant.now());
        e.getApprovals().add(log);
        finish(e, approve ? Expense.Status.APPROVED : Expense.Status.REJECTED);
    }

    private void evaluate(Expense e) {
        List<ExpenseApproval> all = e.getApprovals().stream().filter(a -> !"ADMIN".equals(a.getCapacity())).toList();
        int total = all.size();
        long approved = all.stream().filter(a -> a.getStatus() == Status.APPROVED).count();
        long open = all.stream().filter(a -> a.getStatus() == Status.PENDING || a.getStatus() == Status.WAITING).count();

        if (all.stream().anyMatch(a -> a.isRequired() && a.getStatus() == Status.REJECTED)) {
            finish(e, Expense.Status.REJECTED);
            return;
        }
        int pct = e.getMinApprovalPercentage() == null ? 100 : e.getMinApprovalPercentage();
        long needed = (long) Math.ceil(total * pct / 100.0);
        boolean requiredOk = all.stream().filter(ExpenseApproval::isRequired).allMatch(a -> a.getStatus() == Status.APPROVED);

        if (requiredOk && approved >= needed) {
            finish(e, Expense.Status.APPROVED);
        } else if (approved + open < needed) {
            finish(e, Expense.Status.REJECTED);
        } else if (all.stream().noneMatch(a -> a.getStatus() == Status.PENDING)) {
            activateNextStage(e);
        }
    }

    private void activateNextStage(Expense e) {
        OptionalInt next = e.getApprovals().stream().filter(a -> a.getStatus() == Status.WAITING)
                .mapToInt(ExpenseApproval::getStage).min();
        if (next.isEmpty()) {
            // Everyone has acted but the thresholds were never met.
            finish(e, Expense.Status.REJECTED);
            return;
        }
        for (ExpenseApproval a : e.getApprovals()) {
            if (a.getStatus() == Status.WAITING && a.getStage() == next.getAsInt()) {
                a.setStatus(Status.PENDING);
                notifications.notify(a.getApprover(), e.getOwner().getName() + " submitted \"" + e.getDescription() + "\" for your approval", e.getId());
            }
        }
    }

    private void finish(Expense e, Expense.Status result) {
        for (ExpenseApproval a : e.getApprovals())
            if (a.getStatus() == Status.PENDING || a.getStatus() == Status.WAITING) a.setStatus(Status.SKIPPED);
        e.setStatus(result);
        e.setDecidedAt(Instant.now());
        notifications.notify(e.getOwner(), "Your expense \"" + e.getDescription() + "\" was "
                + (result == Expense.Status.APPROVED ? "approved" : "rejected"), e.getId());
    }

    /** Inbox for the approvals screen: pending first, then history. */
    @Transactional(readOnly = true)
    public List<ApprovalRow> inbox(AppUser user, String view) {
        String base = user.getCompany().getCurrency();
        return approvals.findForApprover(user.getId()).stream()
                .filter(a -> a.getStatus() != Status.WAITING)
                .filter(a -> "history".equals(view) ? a.getStatus() != Status.PENDING : a.getStatus() == Status.PENDING)
                .map(a -> {
                    Expense e = a.getExpense();
                    return new ApprovalRow(a.getId(), e.getId(), e.getDescription(), e.getOwner().getName(), e.getCategory(),
                            e.getStatus().name(), a.getStatus().name(), a.getStatus() == Status.PENDING && e.getStatus() == Expense.Status.WAITING_APPROVAL,
                            e.getAmount(), e.getCurrency(), currency.convert(e.getAmount(), e.getCurrency(), base), base,
                            e.getExpenseDate(), a.getActedAt(), a.getComment(), a.isRequired());
                }).toList();
    }

    private Expense load(AppUser actor, Long id) {
        return expenses.findById(id).filter(x -> x.getCompany().getId().equals(actor.getCompany().getId()))
                .orElseThrow(() -> ApiException.notFound("Expense not found"));
    }

    private static boolean isApprove(String action) {
        if ("APPROVE".equalsIgnoreCase(action)) return true;
        if ("REJECT".equalsIgnoreCase(action)) return false;
        throw ApiException.bad("Action must be APPROVE or REJECT");
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
