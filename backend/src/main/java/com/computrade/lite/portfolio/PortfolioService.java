package com.computrade.lite.portfolio;

import com.computrade.lite.api.generated.model.Performer;
import com.computrade.lite.api.generated.model.Portfolio;
import com.computrade.lite.api.generated.model.PortfolioSummary;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PortfolioService {

    private final UserRepository users;
    private final PositionRepository positions;
    private final CashAccountRepository cashAccounts;
    private final PriceService prices;
    private final PortfolioCalculator calculator = new PortfolioCalculator();

    public PortfolioService(UserRepository users, PositionRepository positions, CashAccountRepository cashAccounts,
                            PriceService prices) {
        this.users = users;
        this.positions = positions;
        this.cashAccounts = cashAccounts;
        this.prices = prices;
    }

    private record Loaded(String username, Result result, Instant oldest) {
    }

    @Transactional(readOnly = true)
    public Portfolio portfolioFor(String username) {
        Loaded loaded = load(username);
        return toPortfolio(loaded.username(), loaded.result(), loaded.oldest());
    }

    @Transactional(readOnly = true)
    public PortfolioSummary summaryFor(String username) {
        Loaded loaded = load(username);
        PortfolioCalculator.Summary s = calculator.summarize(loaded.result());
        PortfolioSummary summary = new PortfolioSummary(s.totalValue().toPlainString(),
                s.invested().toPlainString(), s.pnl().toPlainString(), s.excludedPositions());
        if (s.returnPct() != null) {
            summary.setReturnPct(s.returnPct().toPlainString());
        }
        if (s.best() != null) {
            summary.setBestPerformer(toPerformer(s.best()));
        }
        if (s.worst() != null) {
            summary.setWorstPerformer(toPerformer(s.worst()));
        }
        summary.setPricesAsOf(loaded.oldest() == null ? null : OffsetDateTime.ofInstant(loaded.oldest(), ZoneOffset.UTC));
        return summary;
    }

    private static Performer toPerformer(PortfolioCalculator.Performer p) {
        return new Performer(p.symbol(), p.returnPct().toPlainString());
    }

    private Loaded load(String username) {
        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found: " + username));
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
                    quote.map(Quote::price).orElse(null), quote.map(Quote::previousClose).orElse(null)));
        }

        return new Loaded(user.getUsername(), calculator.calculate(holdings, cash), oldest);
    }

    private static Portfolio toPortfolio(String owner, Result result, Instant oldest) {
        List<Position> rows = result.positions().stream().map(PortfolioService::toPosition).toList();
        PortfolioTotals totals = new PortfolioTotals(
                result.totalValue().toPlainString(), result.totalPnl().toPlainString(),
                result.totalDailyChange().toPlainString(), result.excludedPositions());
        if (result.totalPct() != null) {
            totals.setTotalPct(result.totalPct().toPlainString());
        }
        Portfolio portfolio = new Portfolio(owner, rows, result.cash().toPlainString(), totals);
        if (result.cashPct() != null) {
            portfolio.setCashPct(result.cashPct().toPlainString());
        }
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
            if (p.portfolioPct() != null) {
                position.setPortfolioPct(p.portfolioPct().toPlainString());
            }
        }
        if (p.dailyChange() != null) {
            position.setDailyChange(p.dailyChange().toPlainString());
            position.setDailyChangePct(p.dailyChangePct().toPlainString());
        }
        return position;
    }
}
