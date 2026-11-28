package com.computrade.lite.portfolio;

import com.computrade.lite.api.generated.model.Portfolio;
import com.computrade.lite.api.generated.model.PortfolioTotals;
import com.computrade.lite.api.generated.model.Position;
import com.computrade.lite.api.generated.model.PriceStatus;
import com.computrade.lite.portfolio.PortfolioCalculator.Holding;
import com.computrade.lite.portfolio.PortfolioCalculator.PricedPosition;
import com.computrade.lite.portfolio.PortfolioCalculator.Result;
import com.computrade.lite.prices.PriceService;
import com.computrade.lite.prices.Quote;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PortfolioService {

    private final UserRepository users;
    private final PositionRepository positions;
    private final CashAccountRepository cashAccounts;
    private final PriceService prices;
    private final PortfolioCalculator calculator = new PortfolioCalculator();
    private final String demoUsername;

    public PortfolioService(UserRepository users, PositionRepository positions, CashAccountRepository cashAccounts,
                            PriceService prices, @Value("${portfolio.demo-username}") String demoUsername) {
        this.users = users;
        this.positions = positions;
        this.cashAccounts = cashAccounts;
        this.prices = prices;
        this.demoUsername = demoUsername;
    }

    @Transactional(readOnly = true)
    public Portfolio demoPortfolio() {
        UserEntity user = users.findByUsername(demoUsername)
                .orElseThrow(() -> new IllegalStateException("Demo user not found: " + demoUsername));
        BigDecimal cash = cashAccounts.findById(user.getId())
                .map(CashAccountEntity::getBalance)
                .orElse(BigDecimal.ZERO);

        List<Holding> holdings = new ArrayList<>();
        Instant oldest = null;
        for (PositionEntity p : positions.findByUserIdOrderBySymbolAsc(user.getId())) {
            Optional<Quote> quote = prices.latest(p.getSymbol());
            if (quote.isPresent() && (oldest == null || quote.get().time().isBefore(oldest))) {
                oldest = quote.get().time();
            }
            holdings.add(new Holding(p.getSymbol(), p.getShares(), p.getBuyPrice(),
                    quote.map(Quote::price).orElse(null)));
        }

        Result result = calculator.calculate(holdings, cash);
        return toPortfolio(user.getUsername(), result, oldest);
    }

    private static Portfolio toPortfolio(String owner, Result result, Instant oldest) {
        List<Position> rows = result.positions().stream().map(PortfolioService::toPosition).toList();
        PortfolioTotals totals = new PortfolioTotals(
                result.totalValue().toPlainString(), result.totalPnl().toPlainString(), result.excludedPositions());
        Portfolio portfolio = new Portfolio(owner, rows, result.cash().toPlainString(), totals);
        portfolio.setPricesAsOf(oldest == null ? null : OffsetDateTime.ofInstant(oldest, ZoneOffset.UTC));
        int excluded = result.excludedPositions();
        if (excluded > 0) {
            portfolio.setPriceWarning(excluded == 1
                    ? "1 price is unavailable and is left out of the totals."
                    : excluded + " prices are unavailable and are left out of the totals.");
        }
        return portfolio;
    }

    private static Position toPosition(PricedPosition p) {
        Position position = new Position(p.symbol(), p.shares(), p.buyPrice().toPlainString(),
                p.priced() ? PriceStatus.OK : PriceStatus.UNAVAILABLE);
        if (p.priced()) {
            position.setCurrentPrice(p.currentPrice().toPlainString());
            position.setPositionValue(p.positionValue().toPlainString());
            position.setPnl(p.pnl().toPlainString());
            position.setReturnPct(p.returnPct().toPlainString());
        }
        return position;
    }
}
