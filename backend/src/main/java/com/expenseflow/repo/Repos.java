package com.expenseflow.repo;

import com.expenseflow.domain.*;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public final class Repos {
    private Repos() {}

    public interface CompanyRepo extends JpaRepository<Company, Long> {}

    public interface UserRepo extends JpaRepository<AppUser, Long> {
        Optional<AppUser> findByEmailIgnoreCase(String email);
        boolean existsByEmailIgnoreCase(String email);
        List<AppUser> findByCompanyIdOrderByNameAsc(Long companyId);
        List<AppUser> findByManagerId(Long managerId);
    }

    public interface ExpenseRepo extends JpaRepository<Expense, Long> {
        List<Expense> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);
        List<Expense> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
    }

    public interface ApprovalRepo extends JpaRepository<ExpenseApproval, Long> {
        @Query("select a from ExpenseApproval a where a.approver.id = :userId order by a.id desc")
        List<ExpenseApproval> findForApprover(Long userId);
        long countByApproverIdAndStatus(Long approverId, ExpenseApproval.Status status);
    }

    public interface RuleRepo extends JpaRepository<ApprovalRule, Long> {
        Optional<ApprovalRule> findBySubjectId(Long subjectId);
        List<ApprovalRule> findByCompanyId(Long companyId);
    }

    public interface NotificationRepo extends JpaRepository<Notification, Long> {
        List<Notification> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);
        long countByUserIdAndReadFalse(Long userId);
        List<Notification> findByUserIdAndReadFalse(Long userId);
    }
}
