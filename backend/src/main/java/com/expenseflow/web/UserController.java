package com.expenseflow.web;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.Dto.*;
import com.expenseflow.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    private final UserService users;

    public UserController(UserService users) { this.users = users; }

    @GetMapping
    List<UserDto> list(@AuthenticationPrincipal AppUser admin) { return users.list(admin); }

    @PostMapping
    UserDto create(@AuthenticationPrincipal AppUser admin, @Valid @RequestBody CreateUserRequest r) { return users.create(admin, r); }

    @PutMapping("/{id}")
    UserDto update(@AuthenticationPrincipal AppUser admin, @PathVariable Long id, @RequestBody UpdateUserRequest r) {
        return users.update(admin, id, r);
    }

    @PostMapping("/{id}/send-password")
    Map<String, String> sendPassword(@AuthenticationPrincipal AppUser admin, @PathVariable Long id) {
        users.sendPassword(admin, id);
        return Map.of("message", "A new random password has been emailed to the user");
    }
}
