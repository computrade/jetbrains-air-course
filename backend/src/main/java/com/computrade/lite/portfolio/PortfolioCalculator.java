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

    public record Holding(String symbol, int shares, BigDecimal buyPrice, BigDecimal currentPrice) {
    }

    /** Priced fields are null when the price is unavailable. */
    public record PricedPosition(String symbol, int shares, BigDecimal buyPrice, BigDecimal currentPrice,
                                 BigDecimal positionValue, BigDecimal pnl, BigDecimal returnPct) {

        public boolean priced() {
            return currentPrice != null;
        }
    }

    public record Result(List<PricedPosition> positions, BigDecimal cash, BigDecimal totalValue,
                         BigDecimal totalPnl, int excludedPositions) {
    }

    public Result calculate(List<Holding> holdings, BigDecimal cash) {
        BigDecimal cashValue = money(cash);
        BigDecimal totalValue = cashValue;
        BigDecimal totalPnl = money(BigDecimal.ZERO);
        int excluded = 0;
        List<PricedPosition> positions = new ArrayList<>();

        for (Holding h : holdings) {
            BigDecimal buyPrice = money(h.buyPrice());
            if (h.currentPrice() == null) {
                excluded++;
                positions.add(new PricedPosition(h.symbol(), h.shares(), buyPrice, null, null, null, null));
                continue;
            }
            BigDecimal shares = BigDecimal.valueOf(h.shares());
            BigDecimal currentPrice = money(h.currentPrice());
            BigDecimal value = currentPrice.multiply(shares);
            BigDecimal cost = buyPrice.multiply(shares);
            BigDecimal pnl = value.subtract(cost);
            BigDecimal returnPct = pnl.multiply(HUNDRED).divide(cost, 2, RoundingMode.HALF_UP);
            totalValue = totalValue.add(value);
            totalPnl = totalPnl.add(pnl);
            positions.add(new PricedPosition(h.symbol(), h.shares(), buyPrice, currentPrice, value, pnl, returnPct));
        }
        return new Result(positions, cashValue, totalValue, totalPnl, excluded);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
