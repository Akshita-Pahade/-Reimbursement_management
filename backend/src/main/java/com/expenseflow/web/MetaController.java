package com.expenseflow.web;

import com.expenseflow.service.CountryService;
import com.expenseflow.service.CountryService.Country;
import com.expenseflow.service.CurrencyService;
import com.expenseflow.service.ExpenseService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/meta")
public class MetaController {
    private final CountryService countries;
    private final CurrencyService currency;

    public MetaController(CountryService countries, CurrencyService currency) {
        this.countries = countries;
        this.currency = currency;
    }

    @GetMapping("/countries")
    List<Country> countries() { return countries.all(); }

    @GetMapping("/currencies")
    List<String> currencies() { return countries.currencies(); }

    @GetMapping("/categories")
    List<String> categories() { return ExpenseService.CATEGORIES; }

    @GetMapping("/rate")
    Map<String, Object> rate(@RequestParam String from, @RequestParam String to) {
        BigDecimal r = currency.rate(from, to);
        return Map.of("from", from.toUpperCase(), "to", to.toUpperCase(), "rate", r, "live", currency.isLive());
    }
}
