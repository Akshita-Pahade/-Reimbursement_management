package com.expenseflow.service;

import com.expenseflow.domain.AppUser;
import com.expenseflow.domain.AppUser.Role;
import com.expenseflow.repo.Repos.UserRepo;
import com.expenseflow.service.Dto.*;
import com.expenseflow.web.ApiException;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepo users;
    private final AuthService auth;
    private final PasswordEncoder encoder;

    public UserService(UserRepo users, AuthService auth, PasswordEncoder encoder) {
        this.users = users;
        this.auth = auth;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<UserDto> list(AppUser admin) {
        return users.findByCompanyIdOrderByNameAsc(admin.getCompany().getId()).stream().map(Mapper::user).toList();
    }

    @Transactional
    public UserDto create(AppUser admin, CreateUserRequest r) {
        Role role = parseRole(r.role());
        if (role == Role.ADMIN) throw ApiException.bad("There is only one admin per company");
        if (users.existsByEmailIgnoreCase(r.email())) throw ApiException.bad("A user with this email already exists");
        AppUser manager = r.managerId() == null ? null : companyUser(admin, r.managerId());
        AppUser u = users.save(new AppUser(r.name().trim(), r.email().trim().toLowerCase(),
                encoder.encode(auth.generatePassword()), role, admin.getCompany(), manager));
        promoteIfNeeded(manager);
        auth.resetAndMail(u); // sends the real initial password
        return Mapper.user(u);
    }

    @Transactional
    public UserDto update(AppUser admin, Long id, UpdateUserRequest r) {
        AppUser u = companyUser(admin, id);
        if (r.name() != null && !r.name().isBlank()) u.setName(r.name().trim());
        if (r.role() != null) {
            Role role = parseRole(r.role());
            if (u.getRole() == Role.ADMIN && role != Role.ADMIN) throw ApiException.bad("The company admin's role cannot be changed");
            if (role == Role.ADMIN && u.getRole() != Role.ADMIN) throw ApiException.bad("There is only one admin per company");
            if (role == Role.EMPLOYEE && !users.findByManagerId(u.getId()).isEmpty())
                throw ApiException.bad(u.getName() + " manages other users, so must stay a manager");
            u.setRole(role);
        }
        if (Boolean.TRUE.equals(r.clearManager())) {
            u.setManager(null);
        } else if (r.managerId() != null) {
            AppUser m = companyUser(admin, r.managerId());
            if (m.getId().equals(u.getId())) throw ApiException.bad("A user cannot be their own manager");
            for (AppUser p = m; p != null; p = p.getManager())
                if (p.getId().equals(u.getId())) throw ApiException.bad("That would create a management loop");
            u.setManager(m);
            promoteIfNeeded(m);
        }
        if (r.active() != null) {
            if (u.getRole() == Role.ADMIN && !r.active()) throw ApiException.bad("The company admin cannot be deactivated");
            u.setActive(r.active());
        }
        return Mapper.user(users.save(u));
    }

    @Transactional
    public void sendPassword(AppUser admin, Long id) {
        auth.resetAndMail(companyUser(admin, id));
    }

    private void promoteIfNeeded(AppUser manager) {
        if (manager != null && manager.getRole() == Role.EMPLOYEE) {
            manager.setRole(Role.MANAGER);
            users.save(manager);
        }
    }

    private Role parseRole(String s) {
        try {
            return Role.valueOf(s.toUpperCase());
        } catch (Exception e) {
            throw ApiException.bad("Unknown role: " + s);
        }
    }

    public AppUser companyUser(AppUser actor, Long id) {
        return users.findById(id).filter(x -> x.getCompany().getId().equals(actor.getCompany().getId()))
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
