package com.expenseflow.service;

import com.expenseflow.domain.AppUser;
import com.expenseflow.domain.AppUser.Role;
import com.expenseflow.domain.Company;
import com.expenseflow.repo.Repos.CompanyRepo;
import com.expenseflow.repo.Repos.UserRepo;
import com.expenseflow.security.JwtService;
import com.expenseflow.service.Dto.*;
import com.expenseflow.web.ApiException;
import java.security.SecureRandom;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final String PWD_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private final SecureRandom random = new SecureRandom();
    private final UserRepo users;
    private final CompanyRepo companies;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final CountryService countries;
    private final MailService mail;

    public AuthService(UserRepo users, CompanyRepo companies, PasswordEncoder encoder, JwtService jwt,
                       CountryService countries, MailService mail) {
        this.users = users;
        this.companies = companies;
        this.encoder = encoder;
        this.jwt = jwt;
        this.countries = countries;
        this.mail = mail;
    }

    @Transactional
    public AuthResponse signup(SignupRequest r) {
        if (!r.password().equals(r.confirmPassword())) throw ApiException.bad("Passwords do not match");
        if (users.existsByEmailIgnoreCase(r.email())) throw ApiException.bad("An account with this email already exists");
        var country = countries.byCode(r.country())
                .orElseThrow(() -> ApiException.bad("Please select a valid country"));
        String companyName = r.companyName() == null || r.companyName().isBlank()
                ? r.name().trim() + "'s Company" : r.companyName().trim();
        Company company = companies.save(new Company(companyName, country.name(), country.currency()));
        AppUser admin = users.save(new AppUser(r.name().trim(), r.email().trim().toLowerCase(),
                encoder.encode(r.password()), Role.ADMIN, company, null));
        return new AuthResponse(jwt.issue(admin.getId()), Mapper.user(admin));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest r) {
        AppUser u = users.findByEmailIgnoreCase(r.email().trim())
                .filter(x -> x.isActive() && encoder.matches(r.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return new AuthResponse(jwt.issue(u.getId()), Mapper.user(u));
    }

    /** Always succeeds from the caller's point of view so emails cannot be enumerated. */
    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailIgnoreCase(email.trim()).filter(AppUser::isActive).ifPresent(this::resetAndMail);
    }

    @Transactional
    public void resetAndMail(AppUser u) {
        String pwd = generatePassword();
        u.setPasswordHash(encoder.encode(pwd));
        users.save(u);
        mail.send(u.getEmail(), "Your ExpenseFlow password",
                "Hi " + u.getName() + ",\n\nYour new temporary password is: " + pwd
                        + "\n\nPlease sign in and change it from your profile (top-right menu).\n");
    }

    @Transactional
    public void changePassword(AppUser current, ChangePasswordRequest r) {
        AppUser u = users.findById(current.getId()).orElseThrow();
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash())) throw ApiException.bad("Current password is incorrect");
        u.setPasswordHash(encoder.encode(r.newPassword()));
    }

    public String generatePassword() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) sb.append(PWD_CHARS.charAt(random.nextInt(PWD_CHARS.length())));
        return sb.toString();
    }
}
