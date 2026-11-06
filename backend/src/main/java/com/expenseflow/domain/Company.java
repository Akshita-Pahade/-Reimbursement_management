package com.expenseflow.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "companies")
public class Company {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String country;
    private String currency;

    protected Company() {}

    public Company(String name, String country, String currency) {
        this.name = name;
        this.country = country;
        this.currency = currency;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCountry() { return country; }
    public String getCurrency() { return currency; }
}
