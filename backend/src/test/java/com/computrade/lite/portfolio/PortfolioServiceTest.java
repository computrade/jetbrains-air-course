package com.computrade.lite.portfolio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.computrade.lite.api.generated.model.Portfolio;
import com.computrade.lite.api.generated.model.PortfolioSummary;
import com.computrade.lite.prices.PriceService;
import com.computrade.lite.prices.Quote;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PortfolioServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PositionRepository positions = mock(PositionRepository.class);
    private final CashAccountRepository cashAccounts = mock(CashAccountRepository.class);
    private final PriceService prices = mock(PriceService.class);
    private final PortfolioService service = new PortfolioService(users, positions, cashAccounts, prices);

    @BeforeEach
    void stubUserAndCash() {
        UserEntity user = mock(UserEntity.class);
        when(user.getId()).thenReturn(1L);
        when(user.getUsername()).thenReturn("demo");
        when(users.findByUsername("demo")).thenReturn(Optional.of(user));
        CashAccountEntity cash = mock(CashAccountEntity.class);
        when(cash.getBalance()).thenReturn(new BigDecimal("50"));
        when(cashAccounts.findById(1L)).thenReturn(Optional.of(cash));
    }

    private static PositionEntity position(String symbol, int shares, String buyPrice) {
        PositionEntity p = mock(PositionEntity.class);
        when(p.getSymbol()).thenReturn(symbol);
        when(p.getShares()).thenReturn(shares);
        when(p.getBuyPrice()).thenReturn(new BigDecimal(buyPrice));
        return p;
    }

    @Test
    void mapsSummaryToTwoDecimalStringsWithOldestQuoteTime() {
        List<PositionEntity> rows = List.of(
                position("AAPL", 10, "100"), position("KO", 10, "100"), position("MSFT", 5, "200"));
        when(positions.findByUserIdOrderBySymbolAsc(1L)).thenReturn(rows);
        when(prices.latest("AAPL")).thenReturn(
                Optional.of(new Quote(new BigDecimal("110"), Instant.parse("2026-01-01T10:00:05Z"), null)));
        when(prices.latest("KO")).thenReturn(
                Optional.of(new Quote(new BigDecimal("95"), Instant.parse("2026-01-01T10:00:00Z"), null)));
        when(prices.latest("MSFT")).thenReturn(Optional.empty());

        PortfolioSummary s = service.summaryFor("demo");

        assertEquals("2100.00", s.getTotalValue());
        assertEquals("2000.00", s.getInvested());
        assertEquals("50.00", s.getPnl());
        assertEquals("2.50", s.getReturnPct());
        assertEquals("AAPL", s.getBestPerformer().getSymbol());
        assertEquals("10.00", s.getBestPerformer().getReturnPct());
        assertEquals("KO", s.getWorstPerformer().getSymbol());
        assertEquals("-5.00", s.getWorstPerformer().getReturnPct());
        assertEquals(1, s.getExcludedPositions());
        assertEquals(OffsetDateTime.parse("2026-01-01T10:00:00Z"), s.getPricesAsOf());
    }

    @Test
    void mapsDailyChangesAndTotalToTwoDecimalStrings() {
        List<PositionEntity> rows = List.of(
                position("AAPL", 10, "100"), position("KO", 10, "100"), position("MSFT", 5, "200"));
        when(positions.findByUserIdOrderBySymbolAsc(1L)).thenReturn(rows);
        when(prices.latest("AAPL")).thenReturn(Optional.of(new Quote(new BigDecimal("110"),
                Instant.parse("2026-01-01T10:00:05Z"), new BigDecimal("105"))));
        when(prices.latest("KO")).thenReturn(Optional.of(new Quote(new BigDecimal("95"),
                Instant.parse("2026-01-01T10:00:00Z"), null)));
        when(prices.latest("MSFT")).thenReturn(Optional.empty());

        Portfolio portfolio = service.portfolioFor("demo");

        assertEquals("50.00", portfolio.getPositions().get(0).getDailyChange());
        assertEquals("4.76", portfolio.getPositions().get(0).getDailyChangePct());
        assertNull(portfolio.getPositions().get(1).getDailyChange());
        assertNull(portfolio.getPositions().get(1).getDailyChangePct());
        assertNull(portfolio.getPositions().get(2).getDailyChange());
        assertNull(portfolio.getPositions().get(2).getDailyChangePct());
        assertEquals("50.00", portfolio.getTotals().getTotalDailyChange());
        assertEquals("2100.00", portfolio.getTotals().getTotalValue());
        assertEquals("50.00", portfolio.getTotals().getTotalPnl());
    }

    @Test
    void mapsAllocationToTwoDecimalStringsAndLeavesUnpricedUnset() {
        List<PositionEntity> rows = List.of(
                position("AAPL", 10, "100"), position("KO", 10, "100"), position("MSFT", 5, "200"));
        when(positions.findByUserIdOrderBySymbolAsc(1L)).thenReturn(rows);
        Instant t = Instant.parse("2026-01-01T10:00:00Z");
        when(prices.latest("AAPL")).thenReturn(Optional.of(new Quote(new BigDecimal("110"), t, null)));
        when(prices.latest("KO")).thenReturn(Optional.of(new Quote(new BigDecimal("95"), t, null)));
        when(prices.latest("MSFT")).thenReturn(Optional.empty());

        Portfolio p = service.portfolioFor("demo");

        // total 2100.00: cut shares 52.38, 45.23, 2.38 = 99.99; the missing 0.01 goes to KO (largest remainder)
        assertEquals("52.38", p.getPositions().get(0).getPortfolioPct());
        assertEquals("45.24", p.getPositions().get(1).getPortfolioPct());
        assertNull(p.getPositions().get(2).getPortfolioPct());
        assertEquals("2.38", p.getCashPct());
        assertEquals("100.00", p.getTotals().getTotalPct());
    }

    @Test
    void allocationIsUnsetWhenTotalValueIsZero() {
        CashAccountEntity zero = mock(CashAccountEntity.class);
        when(zero.getBalance()).thenReturn(BigDecimal.ZERO);
        when(cashAccounts.findById(1L)).thenReturn(Optional.of(zero));
        List<PositionEntity> rows = List.of(position("AAPL", 10, "100"));
        when(positions.findByUserIdOrderBySymbolAsc(1L)).thenReturn(rows);
        when(prices.latest("AAPL")).thenReturn(Optional.empty());

        Portfolio p = service.portfolioFor("demo");

        assertNull(p.getPositions().get(0).getPortfolioPct());
        assertNull(p.getCashPct());
        assertNull(p.getTotals().getTotalPct());
    }

    @Test
    void stockWithNoPriceIsLeftOutAndNothingPricedGivesNulls() {
        List<PositionEntity> rows = List.of(position("AAPL", 10, "100"));
        when(positions.findByUserIdOrderBySymbolAsc(1L)).thenReturn(rows);
        when(prices.latest("AAPL")).thenReturn(Optional.empty());

        PortfolioSummary s = service.summaryFor("demo");

        assertEquals("50.00", s.getTotalValue());
        assertEquals("0.00", s.getInvested());
        assertEquals("0.00", s.getPnl());
        assertNull(s.getReturnPct());
        assertNull(s.getBestPerformer());
        assertNull(s.getWorstPerformer());
        assertEquals(1, s.getExcludedPositions());
        assertNull(s.getPricesAsOf());
    }
}
