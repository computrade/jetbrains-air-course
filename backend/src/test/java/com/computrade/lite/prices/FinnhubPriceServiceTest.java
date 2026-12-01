package com.computrade.lite.prices;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class FinnhubPriceServiceTest {

    private static final String KEY = "test-key-not-real";
    private static final String BASE = "http://finnhub.test/api/v1";

    private MockRestServiceServer server;
    private FinnhubPriceService service;
    private Instant now = Instant.parse("2026-01-01T10:00:00Z");

    private final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        service = new FinnhubPriceService(builder.build(),
                new FinnhubProperties(BASE, KEY, Duration.ofSeconds(60)), clock);
    }

    @Test
    void sendsKeyInHeaderNotInUrlAndParsesQuote() {
        server.expect(requestTo(BASE + "/quote?symbol=AAPL"))
                .andExpect(queryParam("symbol", "AAPL"))
                .andExpect(header("X-Finnhub-Token", KEY))
                .andRespond(withSuccess("{\"c\":189.5,\"t\":1767261600,\"pc\":188.25}",
                        MediaType.APPLICATION_JSON));

        Optional<Quote> quote = service.latest("AAPL");

        assertTrue(quote.isPresent());
        assertEquals(0, new BigDecimal("189.5").compareTo(quote.get().price()));
        assertEquals(0, new BigDecimal("188.25").compareTo(quote.get().previousClose()));
        assertEquals(Instant.ofEpochSecond(1767261600L), quote.get().time());
        server.verify();
    }

    @Test
    void missingOrZeroPreviousCloseKeepsTheQuoteWithoutPreviousClose() {
        server.expect(requestTo(BASE + "/quote?symbol=MISSING"))
                .andRespond(withSuccess("{\"c\":189.5,\"t\":1767261600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/quote?symbol=ZERO"))
                .andRespond(withSuccess("{\"c\":189.5,\"t\":1767261600,\"pc\":0}",
                        MediaType.APPLICATION_JSON));

        Quote missing = service.latest("MISSING").orElseThrow();
        Quote zero = service.latest("ZERO").orElseThrow();

        assertNull(missing.previousClose());
        assertNull(zero.previousClose());
        assertEquals(0, new BigDecimal("189.5").compareTo(missing.price()));
        assertEquals(0, new BigDecimal("189.5").compareTo(zero.price()));
        server.verify();
    }

    @Test
    void zeroQuoteIsUnavailable() {
        server.expect(requestTo(BASE + "/quote?symbol=ZZZZ"))
                .andRespond(withSuccess("{\"c\":0,\"t\":0}", MediaType.APPLICATION_JSON));

        assertTrue(service.latest("ZZZZ").isEmpty());
    }

    @Test
    void secondCallWithinTtlUsesCacheAndExpiresAfterwards() {
        server.expect(requestTo(BASE + "/quote?symbol=AAPL"))
                .andRespond(withSuccess("{\"c\":100,\"t\":1767261600,\"pc\":99.5}",
                        MediaType.APPLICATION_JSON));

        assertEquals(0, new BigDecimal("99.5").compareTo(service.latest("AAPL").orElseThrow().previousClose()));
        now = now.plusSeconds(30);
        assertEquals(0, new BigDecimal("99.5").compareTo(service.latest("AAPL").orElseThrow().previousClose()));
        server.verify();

        now = now.plusSeconds(31);
        server.reset();
        server.expect(requestTo(BASE + "/quote?symbol=AAPL"))
                .andRespond(withSuccess("{\"c\":101,\"t\":1767261700,\"pc\":100.5}",
                        MediaType.APPLICATION_JSON));
        Quote refreshed = service.latest("AAPL").orElseThrow();
        assertEquals(0, new BigDecimal("101").compareTo(refreshed.price()));
        assertEquals(0, new BigDecimal("100.5").compareTo(refreshed.previousClose()));
        server.verify();
    }

    @Test
    void errorsReturnEmptyAndAreNotCached() {
        server.expect(requestTo(BASE + "/quote?symbol=AAPL")).andRespond(withServerError());
        server.expect(requestTo(BASE + "/quote?symbol=AAPL")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(BASE + "/quote?symbol=AAPL"))
                .andRespond(withSuccess("{\"c\":100,\"t\":1767261600}", MediaType.APPLICATION_JSON));

        assertTrue(service.latest("AAPL").isEmpty());
        assertTrue(service.latest("AAPL").isEmpty());
        assertTrue(service.latest("AAPL").isPresent());
        server.verify();
    }

    @Test
    void missingKeyMakesEveryPriceUnavailableWithoutCallingFinnhub() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        MockRestServiceServer noCalls = MockRestServiceServer.bindTo(builder).build();
        FinnhubPriceService noKey = new FinnhubPriceService(builder.build(),
                new FinnhubProperties(BASE, "", Duration.ofSeconds(60)), clock);

        assertTrue(noKey.latest("AAPL").isEmpty());
        noCalls.verify();
    }
}
