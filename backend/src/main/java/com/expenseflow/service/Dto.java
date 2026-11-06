package com.expenseflow.service;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request/response shapes for the REST API. */
public final class Dto {
    private Dto() {}

    // ---- auth / users ----
    public record SignupRequest(@NotBlank String name, @NotBlank @Email String email,
                                @NotBlank @Size(min = 6, message = "must be at least 6 characters") String password,
                                @NotBlank String confirmPassword, @NotBlank String country, String companyName) {}
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    public record ForgotRequest(@NotBlank @Email String email) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 6, message = "must be at least 6 characters") String newPassword) {}
    public record CompanyDto(Long id, String name, String country, String currency) {}
    public record UserDto(Long id, String name, String email, String role, Long managerId, String managerName,
                          boolean active, CompanyDto company) {}
    public record AuthResponse(String token, UserDto user) {}
    public record CreateUserRequest(@NotBlank String name, @NotBlank @Email String email, @NotBlank String role, Long managerId) {}
    public record UpdateUserRequest(String name, String role, Long managerId, Boolean active, Boolean clearManager) {}

    // ---- rules ----
    public record RuleApproverInput(@NotNull Long userId, boolean required) {}
    public record RuleRequest(@Size(max = 255) String description, Long managerId, boolean managerIsApprover,
                              boolean sequential, @Min(0) @Max(100) Integer minApprovalPercentage,
                              List<RuleApproverInput> approvers) {}
    public record RuleApproverDto(Long userId, String name, boolean required) {}
    public record RuleDto(Long id, Long userId, String userName, String description, Long managerId, String managerName,
                          boolean managerIsApprover, boolean sequential, Integer minApprovalPercentage,
                          List<RuleApproverDto> approvers) {}

    // ---- expenses ----
    public record ExpenseRequest(@NotBlank String description, @NotBlank String category, @NotNull LocalDate expenseDate,
                                 String paidBy, String remarks, @NotNull @DecimalMin(value = "0.01", message = "must be positive") BigDecimal amount,
                                 @NotBlank @Size(min = 3, max = 3) String currency) {}
    public record ApprovalStepDto(Long id, Long approverId, String approverName, String capacity, boolean required,
                                  String status, int stage, String comment, Instant actedAt) {}
    public record ExpenseDto(Long id, Long ownerId, String ownerName, String description, String category, LocalDate expenseDate,
                             String paidBy, String remarks, BigDecimal amount, String currency, BigDecimal amountInBase,
                             String baseCurrency, String status, boolean hasReceipt, String receiptName, boolean editable,
                             Instant createdAt, Instant submittedAt, Integer minApprovalPercentage, List<ApprovalStepDto> approvals) {}
    public record DecisionRequest(@NotBlank String action, @Size(max = 1000) String comment) {}

    // ---- approvals inbox ----
    public record ApprovalRow(Long approvalId, Long expenseId, String subject, String ownerName, String category,
                              String requestStatus, String myStatus, boolean canAct, BigDecimal amount, String currency,
                              BigDecimal amountInBase, String baseCurrency, LocalDate expenseDate, Instant actedAt,
                              String comment, boolean required) {}

    // ---- dashboard ----
    public record Summary(BigDecimal toSubmit, BigDecimal waitingApproval, BigDecimal approved, BigDecimal rejected,
                          long draftCount, long waitingCount, long approvedCount, long rejectedCount, String baseCurrency) {}
    public record Slice(String label, BigDecimal value) {}
    public record DashboardDto(Summary summary, List<Slice> byCategory, List<Slice> monthly, long pendingApprovals,
                               String scope, List<ExpenseDto> recent) {}

    public record NotificationDto(Long id, String message, Long expenseId, boolean read, Instant createdAt) {}
}
