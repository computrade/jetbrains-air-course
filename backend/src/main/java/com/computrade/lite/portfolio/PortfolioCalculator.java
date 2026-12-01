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
                                 BigDecimal dailyChange, BigDecimal dailyChangePct) {

        public boolean priced() {
            return currentPrice != null;
        }
    }

    public record Result(List<PricedPosition> positions, BigDecimal cash, BigDecimal totalValue,
                         BigDecimal totalPnl, BigDecimal totalDailyChange, int excludedPositions) {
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
                        null));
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
                    dailyChange, dailyChangePct));
        }
        return new Result(positions, cashValue, totalValue, totalPnl, money(totalDailyChange), excluded);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
