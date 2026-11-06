package com.expenseflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/** Countries and their currencies, bundled as a static resource (no flaky third-party API). */
@Service
public class CountryService {
    public record Country(String code, String name, String currency) {}

    private final List<Country> countries;

    public CountryService(ObjectMapper mapper) throws IOException {
        try (InputStream in = new ClassPathResource("countries.json").getInputStream()) {
            countries = List.of(mapper.readValue(in, Country[].class));
        }
    }

    public List<Country> all() { return countries; }

    public Optional<Country> byCode(String code) {
        return countries.stream().filter(c -> c.code().equalsIgnoreCase(code)).findFirst();
    }

    public List<String> currencies() {
        return List.copyOf(new TreeSet<>(countries.stream().map(Country::currency).toList()));
    }
}
