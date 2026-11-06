package com.expenseflow.service;

import com.expenseflow.domain.*;
import com.expenseflow.domain.AppUser.Role;
import com.expenseflow.repo.Repos.*;
import com.expenseflow.service.Dto.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates a demo company with one login per role the first time the app starts on an empty database. */
@Component
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private final boolean enabled;
    private final UserRepo users;
    private final CompanyRepo companies;
    private final PasswordEncoder encoder;
    private final RuleService rules;
    private final ExpenseService expenses;
    private final ApprovalService approvals;
    private final TransactionTemplate tx;

    public DemoDataSeeder(@Value("${app.seed-demo}") boolean enabled, UserRepo users, CompanyRepo companies,
                          PasswordEncoder encoder, RuleService rules, ExpenseService expenses,
                          ApprovalService approvals, TransactionTemplate tx) {
        this.enabled = enabled;
        this.users = users;
        this.companies = companies;
        this.encoder = encoder;
        this.rules = rules;
        this.expenses = expenses;
        this.approvals = approvals;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || users.count() > 0) return;
        tx.executeWithoutResult(s -> seed());
        log.info("Demo data created. Logins: admin@acme.com/admin123, manager@acme.com/manager123, alice@acme.com/employee123");
    }

    private AppUser user(String name, String email, String pwd, Role role, Company c, AppUser manager) {
        return users.save(new AppUser(name, email, encoder.encode(pwd), role, c, manager));
    }

    private void seed() {
        Company c = companies.save(new Company("Acme Corp", "India", "INR"));
        AppUser admin = user("Alex Admin", "admin@acme.com", "admin123", Role.ADMIN, c, null);
        AppUser sarah = user("Sarah Manager", "manager@acme.com", "manager123", Role.MANAGER, c, null);
        AppUser john = user("John Finance", "john@acme.com", "manager123", Role.MANAGER, c, null);
        AppUser mitchell = user("Mitchell Ops", "mitchell@acme.com", "manager123", Role.MANAGER, c, null);
        AppUser andreas = user("Andreas Director", "andreas@acme.com", "manager123", Role.MANAGER, c, null);
        AppUser alice = user("Alice Johnson", "alice@acme.com", "employee123", Role.EMPLOYEE, c, sarah);
        AppUser bob = user("Bob Smith", "bob@acme.com", "employee123", Role.EMPLOYEE, c, sarah);

        // Alice: manager first, then John (required) + Mitchell + Andreas in parallel, 60% must approve.
        rules.save(admin, alice.getId(), new RuleRequest("Approval rule for miscellaneous expenses", sarah.getId(), true, false, 60,
                List.of(new RuleApproverInput(john.getId(), true), new RuleApproverInput(mitchell.getId(), false),
                        new RuleApproverInput(andreas.getId(), false))));
        // Bob: strict sequence John -> Mitchell.
        rules.save(admin, bob.getId(), new RuleRequest("Sequential review for travel", sarah.getId(), false, true, null,
                List.of(new RuleApproverInput(john.getId(), true), new RuleApproverInput(mitchell.getId(), false))));

        sample(alice, "Restaurant bill - client lunch", "Food & Dining", "4800", "INR", 3, false);
        sample(alice, "Team offsite cab", "Transport", "1250", "INR", 6, false);
        sample(alice, "Conference ticket", "Training", "120", "USD", 2, true);
        sample(bob, "Hotel - Bengaluru", "Accommodation", "9200", "INR", 5, true);
    }

    private void sample(AppUser owner, String desc, String cat, String amount, String cur, int daysAgo, boolean submit) {
        ExpenseDto d = expenses.create(owner, new ExpenseRequest(desc, cat, LocalDate.now().minusDays(daysAgo), owner.getName(),
                null, new BigDecimal(amount), cur));
        if (submit) expenses.submit(owner, d.id());
    }
}
