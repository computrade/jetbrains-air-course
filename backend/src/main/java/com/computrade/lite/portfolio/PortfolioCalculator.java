package com.computrade.lite.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * All portfolio money math. Plain Java: no Spring, no I/O.
 * A price is rounded to cents once (that is the displayed price); everything derived from it is then exact,
 * so every displayed row and total adds up to the cent. Return % is rounded once, HALF_UP.
 */
public class PortfolioCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public record Holding(String symbol, int shares, BigDecimal buyPrice, BigDecimal currentPrice,
                          BigDecimal previousClose) {
    }

    /** Priced fields are null when the price is unavailable. */
    public record PricedPosition(String symbol, int shares, BigDecimal buyPrice, BigDecimal currentPrice,
                                 BigDecimal positionValue, BigDecimal pnl, BigDecimal returnPct,
                                 BigDecimal dailyChange, BigDecimal dailyChangePct, BigDecimal portfolioPct) {

        public boolean priced() {
            return currentPrice != null;
        }
    }

    public record Result(List<PricedPosition> positions, BigDecimal cash, BigDecimal totalValue,
                         BigDecimal totalPnl, BigDecimal totalDailyChange, int excludedPositions,
                         BigDecimal cashPct, BigDecimal totalPct) {
    }

    public record Performer(String symbol, BigDecimal returnPct) {
    }

    /** Return, best and worst are null when no position is priced. */
    public record Summary(BigDecimal totalValue, BigDecimal invested, BigDecimal pnl, BigDecimal returnPct,
                          Performer best, Performer worst, int excludedPositions) {
    }

    /** Summary figures on top of a table result; unpriced positions are left out of every figure. */
    public Summary summarize(Result result) {
        BigDecimal invested = money(BigDecimal.ZERO);
        Performer best = null;
        Performer worst = null;
        for (PricedPosition p : result.positions()) {
            if (!p.priced()) {
                continue;
            }
            invested = invested.add(p.buyPrice().multiply(BigDecimal.valueOf(p.shares())));
            Performer current = new Performer(p.symbol(), p.returnPct());
            if (best == null || isBetter(current, best)) {
                best = current;
            }
            if (worst == null || isWorse(current, worst)) {
                worst = current;
            }
        }
        BigDecimal returnPct = best == null ? null
                : result.totalPnl().multiply(HUNDRED).divide(invested, 2, RoundingMode.HALF_UP);
        return new Summary(result.totalValue(), invested, result.totalPnl(), returnPct, best, worst,
                result.excludedPositions());
    }

    private static boolean isBetter(Performer a, Performer b) {
        int cmp = a.returnPct().compareTo(b.returnPct());
        return cmp > 0 || (cmp == 0 && a.symbol().compareTo(b.symbol()) < 0);
    }

    private static boolean isWorse(Performer a, Performer b) {
        int cmp = a.returnPct().compareTo(b.returnPct());
        return cmp < 0 || (cmp == 0 && a.symbol().compareTo(b.symbol()) < 0);
    }

    public Result calculate(List<Holding> holdings, BigDecimal cash) {
        BigDecimal cashValue = money(cash);
        BigDecimal totalValue = cashValue;
        BigDecimal totalPnl = money(BigDecimal.ZERO);
        BigDecimal totalDailyChange = money(BigDecimal.ZERO);
        int excluded = 0;
        List<PricedPosition> positions = new ArrayList<>();

        for (Holding h : holdings) {
            BigDecimal buyPrice = money(h.buyPrice());
            if (h.currentPrice() == null) {
                excluded++;
                positions.add(new PricedPosition(h.symbol(), h.shares(), buyPrice, null, null, null, null, null,
                        null, null));
                continue;
            }
            BigDecimal shares = BigDecimal.valueOf(h.shares());
            BigDecimal currentPrice = money(h.currentPrice());
            BigDecimal value = currentPrice.multiply(shares);
            BigDecimal cost = buyPrice.multiply(shares);
            BigDecimal pnl = value.subtract(cost);
            BigDecimal returnPct = pnl.multiply(HUNDRED).divide(cost, 2, RoundingMode.HALF_UP);
            BigDecimal dailyChange = null;
            BigDecimal dailyChangePct = null;
            if (h.previousClose() != null && h.previousClose().signum() > 0) {
                BigDecimal previousClose = money(h.previousClose());
                if (previousClose.signum() > 0) {
                    BigDecimal priceChange = currentPrice.subtract(previousClose);
                    dailyChange = money(priceChange.multiply(shares));
                    dailyChangePct = priceChange.multiply(HUNDRED).divide(previousClose, 2, RoundingMode.HALF_UP);
                    totalDailyChange = totalDailyChange.add(dailyChange);
                }
            }
            totalValue = totalValue.add(value);
            totalPnl = totalPnl.add(pnl);
            positions.add(new PricedPosition(h.symbol(), h.shares(), buyPrice, currentPrice, value, pnl, returnPct,
                    dailyChange, dailyChangePct, null));
        }
        return allocate(positions, cashValue, totalValue, totalPnl, money(totalDailyChange), excluded);
    }

    /**
     * % of portfolio by the largest-remainder method: shares are cut to two decimals, then the missing hundredths
     * go one each to the rows with the largest cut-off remainder (ties: earlier row, Cash last), so the rows add up
     * to exactly 100.00. Everything is null when the total value is zero.
     */
    private static Result allocate(List<PricedPosition> positions, BigDecimal cash, BigDecimal totalValue,
                                   BigDecimal totalPnl, BigDecimal totalDailyChange, int excluded) {
        if (totalValue.signum() <= 0) {
            return new Result(positions, cash, totalValue, totalPnl, totalDailyChange, excluded, null, null);
        }
        // Rows: priced positions in order, then Cash.
        List<Integer> rowOf = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        for (int i = 0; i < positions.size(); i++) {
            if (positions.get(i).priced()) {
                rowOf.add(i);
                values.add(positions.get(i).positionValue());
            }
        }
        values.add(cash);
        int n = values.size();

        BigDecimal[] cut = new BigDecimal[n];
        BigDecimal[] remainder = new BigDecimal[n];
        long cutHundredths = 0;
        for (int i = 0; i < n; i++) {
            BigDecimal exact = values.get(i).multiply(HUNDRED).divide(totalValue, 10, RoundingMode.DOWN);
            cut[i] = exact.setScale(2, RoundingMode.DOWN);
            remainder[i] = exact.subtract(cut[i]);
            cutHundredths += cut[i].movePointRight(2).longValueExact();
        }
        long missing = Math.min(10000 - cutHundredths, n);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        order.sort((a, b) -> remainder[b].compareTo(remainder[a])); // stable: ties keep row order
        BigDecimal cent = new BigDecimal("0.01");
        for (int k = 0; k < missing; k++) {
            int row = order.get(k);
            cut[row] = cut[row].add(cent);
        }

        List<PricedPosition> result = new ArrayList<>(positions);
        for (int k = 0; k < rowOf.size(); k++) {
            PricedPosition p = positions.get(rowOf.get(k));
            result.set(rowOf.get(k), new PricedPosition(p.symbol(), p.shares(), p.buyPrice(), p.currentPrice(),
                    p.positionValue(), p.pnl(), p.returnPct(), p.dailyChange(), p.dailyChangePct(), cut[k]));
        }
        return new Result(result, cash, totalValue, totalPnl, totalDailyChange, excluded, cut[n - 1],
                new BigDecimal("100.00"));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
