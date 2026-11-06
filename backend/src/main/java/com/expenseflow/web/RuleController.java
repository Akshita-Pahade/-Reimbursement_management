package com.expenseflow.web;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.Dto.*;
import com.expenseflow.service.RuleService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rules")
@PreAuthorize("hasRole('ADMIN')")
public class RuleController {
    private final RuleService rules;

    public RuleController(RuleService rules) { this.rules = rules; }

    @GetMapping
    List<RuleDto> list(@AuthenticationPrincipal AppUser admin) { return rules.list(admin); }

    @GetMapping("/user/{userId}")
    RuleDto get(@AuthenticationPrincipal AppUser admin, @PathVariable Long userId) { return rules.get(admin, userId); }

    @PutMapping("/user/{userId}")
    RuleDto save(@AuthenticationPrincipal AppUser admin, @PathVariable Long userId, @Valid @RequestBody RuleRequest r) {
        return rules.save(admin, userId, r);
    }

    @DeleteMapping("/user/{userId}")
    void delete(@AuthenticationPrincipal AppUser admin, @PathVariable Long userId) { rules.delete(admin, userId); }
}
