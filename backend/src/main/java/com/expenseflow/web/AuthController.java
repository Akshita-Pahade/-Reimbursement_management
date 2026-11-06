package com.expenseflow.web;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.AuthService;
import com.expenseflow.service.Dto.*;
import com.expenseflow.service.Mapper;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/signup")
    AuthResponse signup(@Valid @RequestBody SignupRequest r) { return auth.signup(r); }

    @PostMapping("/login")
    AuthResponse login(@Valid @RequestBody LoginRequest r) { return auth.login(r); }

    @PostMapping("/forgot-password")
    Map<String, String> forgot(@Valid @RequestBody ForgotRequest r) {
        auth.forgotPassword(r.email());
        return Map.of("message", "If that email is registered, a new password has been sent to it.");
    }

    @GetMapping("/me")
    UserDto me(@AuthenticationPrincipal AppUser user) { return Mapper.user(user); }

    @PostMapping("/change-password")
    Map<String, String> change(@AuthenticationPrincipal AppUser user, @Valid @RequestBody ChangePasswordRequest r) {
        auth.changePassword(user, r);
        return Map.of("message", "Password updated");
    }
}
