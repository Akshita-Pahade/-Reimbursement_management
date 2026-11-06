package com.expenseflow;

import static org.junit.jupiter.api.Assertions.*;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.*;
import com.expenseflow.service.Dto.*;
import com.expenseflow.web.ApiException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flow;DB_CLOSE_DELAY=-1",
        "app.seed-demo=false", "app.upload-dir=target/test-uploads"})
class ApprovalFlowTest {
    @Autowired AuthService auth;
    @Autowired UserService userService;
    @Autowired RuleService rules;
    @Autowired ExpenseService expenses;
    @Autowired ApprovalService approvals;
    @Autowired com.expenseflow.repo.Repos.UserRepo users;

    AppUser admin, sarah, john, mitchell, andreas, alice;

    AppUser create(String name, String role, AppUser manager) {
        UserDto d = userService.create(admin, new CreateUserRequest(name, name.toLowerCase() + "-" + UUID.randomUUID() + "@t.io", role,
                manager == null ? null : manager.getId()));
        return users.findById(d.id()).orElseThrow();
    }

    @BeforeEach
    void setUp() {
        AuthResponse r = auth.signup(new SignupRequest("Admin", "admin-" + UUID.randomUUID() + "@t.io", "secret1", "secret1", "IN", "T"));
        admin = users.findById(r.user().id()).orElseThrow();
        sarah = create("Sarah", "MANAGER", null);
        john = create("John", "MANAGER", null);
        mitchell = create("Mitchell", "MANAGER", null);
        andreas = create("Andreas", "MANAGER", null);
        alice = create("Alice", "EMPLOYEE", sarah);
    }

    Long submit() {
        ExpenseDto d = expenses.create(alice, new ExpenseRequest("Lunch", "Food & Dining", LocalDate.now(), null, null, new BigDecimal("100"), "USD"));
        return expenses.submit(alice, d.id()).id();
    }

    void rule(boolean managerApprover, boolean sequential, Integer pct, boolean johnRequired) {
        rules.save(admin, alice.getId(), new RuleRequest("r", sarah.getId(), managerApprover, sequential, pct,
                List.of(new RuleApproverInput(john.getId(), johnRequired), new RuleApproverInput(mitchell.getId(), false),
                        new RuleApproverInput(andreas.getId(), false))));
    }

    long pending(Long id) {
        return expenses.get(admin, id).approvals().stream().filter(a -> a.status().equals("PENDING")).count();
    }

    String status(Long id) { return expenses.get(admin, id).status(); }

    @Test
    void managerFirstThenParallelWithPercentageAndRequired() {
        rule(true, false, 60, true);
        Long id = submit();
        assertEquals(1, pending(id), "only the manager is asked first");
        assertThrows(ApiException.class, () -> approvals.decide(john, id, "APPROVE", null));
        approvals.decide(sarah, id, "APPROVE", null);
        assertEquals(3, pending(id), "all other approvers are asked at once");
        approvals.decide(mitchell, id, "APPROVE", "ok");
        assertEquals("WAITING_APPROVAL", status(id), "2 of 4 is below 60%");
        approvals.decide(john, id, "APPROVE", null);
        assertEquals("APPROVED", status(id), "3 of 4 meets 60% and the required approver agreed");
    }

    @Test
    void percentageMetButRequiredStillPendingKeepsWaiting() {
        rule(true, false, 50, true);
        Long id = submit();
        approvals.decide(sarah, id, "APPROVE", null);
        approvals.decide(mitchell, id, "APPROVE", null);
        assertEquals("WAITING_APPROVAL", status(id), "50% met but John (required) has not approved");
        approvals.decide(john, id, "APPROVE", null);
        assertEquals("APPROVED", status(id));
    }

    @Test
    void requiredRejectionAutoRejects() {
        rule(false, false, 30, true);
        Long id = submit();
        approvals.decide(mitchell, id, "APPROVE", null);
        approvals.decide(john, id, "REJECT", "no receipt");
        assertEquals("REJECTED", status(id));
        assertEquals(0, pending(id));
    }

    @Test
    void sequentialAsksOneAtATime() {
        rule(false, true, null, true);
        Long id = submit();
        assertEquals(1, pending(id));
        approvals.decide(john, id, "APPROVE", null);
        assertEquals("WAITING_APPROVAL", status(id));
        approvals.decide(mitchell, id, "APPROVE", null);
        approvals.decide(andreas, id, "APPROVE", null);
        assertEquals("APPROVED", status(id), "blank percentage means everyone must approve");
    }

    @Test
    void rejectsEarlyWhenPercentageBecomesUnreachable() {
        rule(false, false, 100, false);
        Long id = submit();
        approvals.decide(mitchell, id, "REJECT", null);
        assertEquals("REJECTED", status(id));
    }

    @Test
    void noRuleFallsBackToManagerAndSubmittedExpenseIsReadOnly() {
        Long id = submit();
        assertEquals(1, pending(id));
        assertThrows(ApiException.class, () -> expenses.delete(alice, id));
        approvals.decide(sarah, id, "APPROVE", null);
        assertEquals("APPROVED", status(id));
    }

    @Test
    void adminOverrideDecidesAnyPendingRequest() {
        rule(true, true, null, true);
        Long id = submit();
        approvals.override(admin, id, "APPROVE", "urgent");
        assertEquals("APPROVED", status(id));
    }
}
