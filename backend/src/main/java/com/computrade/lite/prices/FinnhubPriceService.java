package com.computrade.lite.prices;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class FinnhubPriceService implements PriceService {

    private static final Logger log = LoggerFactory.getLogger(FinnhubPriceService.class);
    private static final String TOKEN_HEADER = "X-Finnhub-Token";

    private record CacheEntry(Quote quote, Instant expiresAt) {
    }

    private final RestClient finnhubRestClient;
    private final FinnhubProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    @Autowired
    public FinnhubPriceService(RestClient finnhubRestClient, FinnhubProperties properties) {
        this(finnhubRestClient, properties, Clock.systemUTC());
    }

    FinnhubPriceService(RestClient finnhubRestClient, FinnhubProperties properties, Clock clock) {
        this.finnhubRestClient = finnhubRestClient;
        this.properties = properties;
        this.clock = clock;
        if (properties.apiKey().isBlank()) {
            log.warn("FINNHUB_API_KEY is not set: prices will show as unavailable");
        }
    }

    @Override
    public Optional<Quote> latest(String symbol) {
        Instant now = clock.instant();
        CacheEntry cached = cache.get(symbol);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return Optional.of(cached.quote());
        }
        Optional<Quote> fetched = fetch(symbol);
        fetched.ifPresent(q -> cache.put(symbol, new CacheEntry(q, now.plus(properties.cacheTtl()))));
        return fetched;
    }

    private Optional<Quote> fetch(String symbol) {
        if (properties.apiKey().isBlank()) {
            return Optional.empty();
        }
        try {
            Map<?, ?> body = finnhubRestClient.get()
                    .uri("/quote?symbol={symbol}", symbol)
                    .header(TOKEN_HEADER, properties.apiKey())
                    .retrieve()
                    .body(Map.class);
            if (body == null || body.get("c") == null || body.get("t") == null) {
                return unavailable(symbol, "incomplete response");
            }
            BigDecimal price = new BigDecimal(String.valueOf(body.get("c")));
            long time = new BigDecimal(String.valueOf(body.get("t"))).longValue();
            if (price.signum() <= 0 || time <= 0) {
                return unavailable(symbol, "unknown symbol");
            }
            BigDecimal previousClose = previousClose(body, symbol);
            return Optional.of(new Quote(price, Instant.ofEpochSecond(time), previousClose));
        } catch (RuntimeException e) {
            // Only the exception type is logged: messages may contain the request URL.
            return unavailable(symbol, e.getClass().getSimpleName());
        }
    }

    private BigDecimal previousClose(Map<?, ?> body, String symbol) {
        Object value = body.get("pc");
        if (value != null) {
            try {
                BigDecimal previousClose = new BigDecimal(String.valueOf(value));
                if (previousClose.signum() > 0) {
                    return previousClose;
                }
            } catch (NumberFormatException ignored) {
                // A missing or invalid previous close does not make the current quote unavailable.
            }
        }
        log.debug("Previous close for {} is unavailable", symbol);
        return null;
    }

    private Optional<Quote> unavailable(String symbol, String reason) {
        log.warn("Price for {} is unavailable: {}", symbol, reason);
        return Optional.empty();
    }
}
