package com.expenseflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Live FX conversion via open.er-api.com, cached for an hour with a stale/offline fallback. */
@Service
public class CurrencyService {
    private static final Logger log = LoggerFactory.getLogger(CurrencyService.class);
    private static final Duration TTL = Duration.ofHours(1);
    /** Rough USD-based rates used only when the live API has never been reachable. */
    private static final Map<String, Double> FALLBACK = Map.of(
            "USD", 1.0, "INR", 88.0, "EUR", 0.92, "GBP", 0.78, "JPY", 150.0,
            "AUD", 1.52, "CAD", 1.37, "SGD", 1.34, "AED", 3.67, "CNY", 7.2);

    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private volatile Map<String, Double> usdRates = new HashMap<>(FALLBACK);
    private volatile Instant fetchedAt = Instant.EPOCH;
    private volatile boolean live = false;

    public CurrencyService(ObjectMapper mapper) { this.mapper = mapper; }

    private void refreshIfStale() {
        if (Instant.now().isBefore(fetchedAt.plus(TTL))) return;
        synchronized (this) {
            if (Instant.now().isBefore(fetchedAt.plus(TTL))) return;
            try {
                HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("https://open.er-api.com/v6/latest/USD"))
                        .timeout(Duration.ofSeconds(6)).build(), HttpResponse.BodyHandlers.ofString());
                JsonNode rates = mapper.readTree(res.body()).path("rates");
                if (rates.isObject() && rates.size() > 10) {
                    Map<String, Double> next = new HashMap<>();
                    rates.fields().forEachRemaining(e -> next.put(e.getKey(), e.getValue().asDouble()));
                    usdRates = next;
                    live = true;
                }
            } catch (Exception e) {
                log.warn("Live FX rates unavailable ({}); using {} rates", e.getMessage(), live ? "cached" : "fallback");
            }
            // Back off for a minute on failure, a full TTL on success.
            fetchedAt = live ? Instant.now() : Instant.now().minus(TTL).plusSeconds(60);
        }
    }

    public BigDecimal rate(String from, String to) {
        if (from == null || to == null || from.equalsIgnoreCase(to)) return BigDecimal.ONE;
        refreshIfStale();
        Double f = usdRates.get(from.toUpperCase()), t = usdRates.get(to.toUpperCase());
        if (f == null || t == null || f == 0) return BigDecimal.ONE;
        return BigDecimal.valueOf(t / f).setScale(6, RoundingMode.HALF_UP);
    }

    public BigDecimal convert(BigDecimal amount, String from, String to) {
        if (amount == null) return BigDecimal.ZERO;
        return amount.multiply(rate(from, to)).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isLive() { return live; }
}
