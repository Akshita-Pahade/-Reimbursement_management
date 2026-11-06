package com.expenseflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class AppUser {
    public enum Role { ADMIN, MANAGER, EMPLOYEE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Column(unique = true, nullable = false)
    private String email;
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    private Role role;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Company company;
    @ManyToOne(fetch = FetchType.EAGER)
    private AppUser manager;
    private boolean active = true;

    protected AppUser() {}

    public AppUser(String name, String email, String passwordHash, Role role, Company company, AppUser manager) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.company = company;
        this.manager = manager;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public Company getCompany() { return company; }
    public AppUser getManager() { return manager; }
    public void setManager(AppUser manager) { this.manager = manager; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
