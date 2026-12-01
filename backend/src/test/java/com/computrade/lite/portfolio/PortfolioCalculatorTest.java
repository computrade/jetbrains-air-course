package com.computrade.lite.portfolio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.computrade.lite.portfolio.PortfolioCalculator.Holding;
import com.computrade.lite.portfolio.PortfolioCalculator.Result;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PortfolioCalculatorTest {

    private final PortfolioCalculator calculator = new PortfolioCalculator();

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @Test
    void computesValuePnlReturnAndTotalsToTheCent() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 58, d("172.40"), d("180.10"), null),
                new Holding("KO", 163, d("61.35"), d("60.00"), null)), d("5250.00"));

        assertEquals("10445.80", r.positions().get(0).positionValue().toPlainString());
        assertEquals("446.60", r.positions().get(0).pnl().toPlainString());
        assertEquals("4.47", r.positions().get(0).returnPct().toPlainString());
        assertEquals("9780.00", r.positions().get(1).positionValue().toPlainString());
        assertEquals("-220.05", r.positions().get(1).pnl().toPlainString());
        assertEquals("-2.20", r.positions().get(1).returnPct().toPlainString());
        assertEquals("25475.80", r.totalValue().toPlainString());
        assertEquals("226.55", r.totalPnl().toPlainString());
        assertEquals("0.00", r.totalDailyChange().toPlainString());
        assertEquals(0, r.excludedPositions());
    }

    @Test
    void dailyChangeRoundsPreviousCloseAndPercentToCentsHalfUp() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 58, d("172.40"), d("231.15"), d("229.074")),
                new Holding("ROUND", 1, d("1.00"), d("9.00"), d("8.00")),
                new Holding("TIE", 1, d("1.00"), d("801.00"), d("800.00"))), BigDecimal.ZERO);

        assertEquals("120.64", r.positions().get(0).dailyChange().toPlainString());
        assertEquals("0.91", r.positions().get(0).dailyChangePct().toPlainString());
        assertEquals("1.00", r.positions().get(1).dailyChange().toPlainString());
        assertEquals("12.50", r.positions().get(1).dailyChangePct().toPlainString());
        assertEquals("1.00", r.positions().get(2).dailyChange().toPlainString());
        assertEquals("0.13", r.positions().get(2).dailyChangePct().toPlainString());
        assertEquals("122.64", r.totalDailyChange().toPlainString());
    }

    @Test
    void dailyChangeCanBeNegativeOrZero() {
        Result r = calculator.calculate(List.of(
                new Holding("DOWN", 4, d("20.00"), d("9.00"), d("10.00")),
                new Holding("FLAT", 2, d("10.00"), d("10.00"), d("10.00"))), BigDecimal.ZERO);

        assertEquals("-4.00", r.positions().get(0).dailyChange().toPlainString());
        assertEquals("-10.00", r.positions().get(0).dailyChangePct().toPlainString());
        assertEquals("0.00", r.positions().get(1).dailyChange().toPlainString());
        assertEquals("0.00", r.positions().get(1).dailyChangePct().toPlainString());
        assertEquals("-4.00", r.totalDailyChange().toPlainString());
    }

    @Test
    void roundsReturnHalfUp() {
        // pnl 1.00 on cost 8.00 -> 12.5 -> 12.50; pnl 1.00 on cost 24.00 -> 4.1666 -> 4.17
        Result r = calculator.calculate(List.of(
                new Holding("A", 1, d("8.00"), d("9.00"), null),
                new Holding("B", 1, d("24.00"), d("25.00"), null)), BigDecimal.ZERO);
        assertEquals("12.50", r.positions().get(0).returnPct().toPlainString());
        assertEquals("4.17", r.positions().get(1).returnPct().toPlainString());

        Result half = calculator.calculate(List.of(new Holding("C", 1, d("400.00"), d("401.00"), null)), BigDecimal.ZERO);
        assertEquals("0.25", half.positions().get(0).returnPct().toPlainString());
        Result tie = calculator.calculate(List.of(new Holding("D", 1, d("800.00"), d("801.00"), null)), BigDecimal.ZERO);
        assertEquals("0.13", tie.positions().get(0).returnPct().toPlainString());
    }

    @Test
    void leavesUnavailablePositionOutOfTotalsAndCountsIt() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), d("110.00"), d("105.00")),
                new Holding("MSFT", 5, d("200.00"), null, d("190.00"))), d("50.00"));

        assertNull(r.positions().get(1).currentPrice());
        assertNull(r.positions().get(1).positionValue());
        assertNull(r.positions().get(1).pnl());
        assertNull(r.positions().get(1).returnPct());
        assertNull(r.positions().get(1).dailyChange());
        assertNull(r.positions().get(1).dailyChangePct());
        assertEquals("50.00", r.totalDailyChange().toPlainString());
        assertEquals("1150.00", r.totalValue().toPlainString());
        assertEquals("100.00", r.totalPnl().toPlainString());
        assertEquals(1, r.excludedPositions());
    }

    @Test
    void summaryTotalsInvestedAndReturnLeaveOutUnpricedPositions() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 58, d("172.40"), d("180.10"), null),
                new Holding("KO", 163, d("61.35"), d("60.00"), null),
                new Holding("MSFT", 5, d("200.00"), null, null)), d("5250.00"));
        PortfolioCalculator.Summary s = calculator.summarize(r);

        assertEquals(r.totalValue(), s.totalValue());
        assertEquals(r.totalPnl(), s.pnl());
        assertEquals("25475.80", s.totalValue().toPlainString());
        assertEquals("226.55", s.pnl().toPlainString());
        assertEquals("19999.25", s.invested().toPlainString());
        assertEquals("1.13", s.returnPct().toPlainString());
        assertEquals(1, s.excludedPositions());
    }

    @Test
    void summaryPicksBestAndWorstPerformer() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 58, d("172.40"), d("180.10"), null),
                new Holding("KO", 163, d("61.35"), d("60.00"), null),
                new Holding("NVDA", 1, d("100.00"), d("138.12"), null)), BigDecimal.ZERO);
        PortfolioCalculator.Summary s = calculator.summarize(r);

        assertEquals("NVDA", s.best().symbol());
        assertEquals("38.12", s.best().returnPct().toPlainString());
        assertEquals("KO", s.worst().symbol());
        assertEquals("-2.20", s.worst().returnPct().toPlainString());
    }

    @Test
    void summaryTiesGoToFirstSymbolAlphabetically() {
        Result r = calculator.calculate(List.of(
                new Holding("ZZZ", 1, d("100.00"), d("110.00"), null),
                new Holding("AAA", 2, d("50.00"), d("55.00"), null),
                new Holding("MMM", 1, d("100.00"), d("90.00"), null),
                new Holding("BBB", 1, d("10.00"), d("9.00"), null)), BigDecimal.ZERO);
        PortfolioCalculator.Summary s = calculator.summarize(r);

        assertEquals("AAA", s.best().symbol());
        assertEquals("BBB", s.worst().symbol());
    }

    @Test
    void summaryWithOnePricedPositionIsBothBestAndWorst() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), d("110.00"), null),
                new Holding("MSFT", 5, d("200.00"), null, null)), BigDecimal.ZERO);
        PortfolioCalculator.Summary s = calculator.summarize(r);

        assertEquals("AAPL", s.best().symbol());
        assertEquals("AAPL", s.worst().symbol());
        assertEquals("10.00", s.returnPct().toPlainString());
    }

    @Test
    void summaryWithNothingPricedHasNullsAndZeroInvested() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), null, null)), d("2000.00"));
        PortfolioCalculator.Summary s = calculator.summarize(r);

        assertEquals("2000.00", s.totalValue().toPlainString());
        assertEquals("0.00", s.invested().toPlainString());
        assertEquals("0.00", s.pnl().toPlainString());
        assertNull(s.returnPct());
        assertNull(s.best());
        assertNull(s.worst());
        assertEquals(1, s.excludedPositions());
    }

    private static String pct(BigDecimal v) {
        return v == null ? null : v.toPlainString();
    }

    private static BigDecimal sumOfShares(Result r) {
        BigDecimal sum = r.cashPct();
        for (var p : r.positions()) {
            if (p.portfolioPct() != null) {
                sum = sum.add(p.portfolioPct());
            }
        }
        return sum;
    }

    @Test
    void sharesAreCutToTwoDecimals() {
        Result r = calculator.calculate(List.of(
                new Holding("A", 1, d("1.00"), d("25.00"), null),
                new Holding("B", 1, d("1.00"), d("75.00"), null)), BigDecimal.ZERO);
        assertEquals("25.00", pct(r.positions().get(0).portfolioPct()));
        assertEquals("75.00", pct(r.positions().get(1).portfolioPct()));
        assertEquals("0.00", pct(r.cashPct()));
        assertEquals("100.00", pct(r.totalPct()));
    }

    @Test
    void threeEqualRowsAddUpToExactly100WherePlainRoundingGives9999() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 1, d("1.00"), d("100.00"), null),
                new Holding("KO", 1, d("1.00"), d("100.00"), null)), d("100.00"));
        assertEquals("33.34", pct(r.positions().get(0).portfolioPct()));
        assertEquals("33.33", pct(r.positions().get(1).portfolioPct()));
        assertEquals("33.33", pct(r.cashPct()));
        assertEquals(0, new BigDecimal("100.00").compareTo(sumOfShares(r)));
    }

    @Test
    void rowsAddUpToExactly100WherePlainRoundingGives10001() {
        // exact 0.125, 0.125, 99.75: HALF_UP gives 0.13 + 0.13 + 99.75 = 100.01
        Result r = calculator.calculate(List.of(
                new Holding("A", 1, d("1.00"), d("1.00"), null),
                new Holding("B", 1, d("1.00"), d("1.00"), null),
                new Holding("C", 1, d("1.00"), d("798.00"), null)), BigDecimal.ZERO);
        assertEquals("0.13", pct(r.positions().get(0).portfolioPct()));
        assertEquals("0.12", pct(r.positions().get(1).portfolioPct()));
        assertEquals("99.75", pct(r.positions().get(2).portfolioPct()));
        assertEquals(0, new BigDecimal("100.00").compareTo(sumOfShares(r)));
    }

    @Test
    void tiesGoToTheEarlierRowAndCashIsLast() {
        // seven rows of 14.2857…: four hundredths are missing, so the first four rows get them, Cash gets none
        List<Holding> holdings = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            holdings.add(new Holding("S" + i, 1, d("1.00"), d("10.00"), null));
        }
        Result r = calculator.calculate(holdings, d("10.00"));
        for (int i = 0; i < 4; i++) {
            assertEquals("14.29", pct(r.positions().get(i).portfolioPct()));
        }
        assertEquals("14.28", pct(r.positions().get(4).portfolioPct()));
        assertEquals("14.28", pct(r.positions().get(5).portfolioPct()));
        assertEquals("14.28", pct(r.cashPct()));
        assertEquals(0, new BigDecimal("100.00").compareTo(sumOfShares(r)));
    }

    @Test
    void largestRemainderWinsOverRowOrder() {
        // total 3.01: exact 33.2225…, 33.2225…, 33.5548…; the missing 0.01 goes to Cash (largest remainder)
        Result r = calculator.calculate(List.of(
                new Holding("A", 1, d("1.00"), d("1.00"), null),
                new Holding("B", 1, d("1.00"), d("1.00"), null)), d("1.01"));
        assertEquals("33.22", pct(r.positions().get(0).portfolioPct()));
        assertEquals("33.22", pct(r.positions().get(1).portfolioPct()));
        assertEquals("33.56", pct(r.cashPct()));
        assertEquals(0, new BigDecimal("100.00").compareTo(sumOfShares(r)));
    }

    @Test
    void unpricedPositionIsNullAndLeftOutOfTheDenominator() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), d("110.00"), null),
                new Holding("MSFT", 5, d("200.00"), null, null)), d("100.00"));
        assertNull(r.positions().get(1).portfolioPct());
        assertEquals("91.67", pct(r.positions().get(0).portfolioPct()));
        assertEquals("8.33", pct(r.cashPct()));
        assertEquals("100.00", pct(r.totalPct()));
    }

    @Test
    void cashOnlyIs100() {
        Result r = calculator.calculate(List.of(new Holding("AAPL", 10, d("100.00"), null, null)), d("2000.00"));
        assertNull(r.positions().get(0).portfolioPct());
        assertEquals("100.00", pct(r.cashPct()));
        assertEquals("100.00", pct(r.totalPct()));
    }

    @Test
    void totalValueZeroGivesNullShares() {
        Result r = calculator.calculate(List.of(new Holding("AAPL", 10, d("100.00"), null, null)),
                BigDecimal.ZERO);
        assertNull(r.positions().get(0).portfolioPct());
        assertNull(r.cashPct());
        assertNull(r.totalPct());
    }

    @Test
    void totalsAreCashOnlyWhenEveryPriceIsMissing() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), null, d("99.00")),
                new Holding("MSFT", 5, d("200.00"), null, null)), d("2000.00"));

        assertEquals("2000.00", r.totalValue().toPlainString());
        assertEquals("0.00", r.totalPnl().toPlainString());
        assertEquals("0.00", r.totalDailyChange().toPlainString());
        assertEquals(2, r.excludedPositions());
    }

    @Test
    void pricedPositionWithoutPreviousCloseKeepsOtherTotalsButHasNoDailyChange() {
        Result r = calculator.calculate(List.of(
                new Holding("AAPL", 10, d("100.00"), d("110.00"), null),
                new Holding("MSFT", 5, d("200.00"), d("210.00"), d("205.00"))), d("50.00"));

        assertEquals("2200.00", r.totalValue().toPlainString());
        assertEquals("150.00", r.totalPnl().toPlainString());
        assertNull(r.positions().get(0).dailyChange());
        assertNull(r.positions().get(0).dailyChangePct());
        assertEquals("25.00", r.positions().get(1).dailyChange().toPlainString());
        assertEquals("25.00", r.totalDailyChange().toPlainString());
        assertEquals(0, r.excludedPositions());
    }
}
