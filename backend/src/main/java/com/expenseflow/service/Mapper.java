package com.expenseflow.service;

import com.expenseflow.domain.AppUser;
import com.expenseflow.domain.Company;
import com.expenseflow.service.Dto.CompanyDto;
import com.expenseflow.service.Dto.UserDto;

public final class Mapper {
    private Mapper() {}

    public static CompanyDto company(Company c) {
        return new CompanyDto(c.getId(), c.getName(), c.getCountry(), c.getCurrency());
    }

    public static UserDto user(AppUser u) {
        AppUser m = u.getManager();
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                m == null ? null : m.getId(), m == null ? null : m.getName(), u.isActive(), company(u.getCompany()));
    }
}
