package com.computrade.lite.portfolio;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.computrade.lite.api.generated.model.Performer;
import com.computrade.lite.api.generated.model.Portfolio;
import com.computrade.lite.api.generated.model.PortfolioSummary;
import com.computrade.lite.auth.SecurityConfig;
import com.computrade.lite.api.generated.model.PortfolioTotals;
import com.computrade.lite.api.generated.model.Position;
import com.computrade.lite.api.generated.model.PriceStatus;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PortfolioController.class)
@Import(SecurityConfig.class)
class PortfolioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PortfolioService service;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void loggedOutGets401() throws Exception {
        mockMvc.perform(get("/api/portfolio"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsPortfolioWithMoneyAsTwoDecimalStrings() throws Exception {
        Position ok = new Position("AAPL", 10, "100.00", PriceStatus.OK);
        ok.setCurrentPrice("110.00");
        ok.setPositionValue("1100.00");
        ok.setPnl("100.00");
        ok.setReturnPct("10.00");
        ok.setDailyChange("50.00");
        ok.setDailyChangePct("4.76");
        ok.setPortfolioPct("95.65");
        Position missing = new Position("MSFT", 5, "200.00", PriceStatus.UNAVAILABLE);
        PortfolioTotals totals = new PortfolioTotals("1150.00", "100.00", "50.00", 1);
        totals.setTotalPct("100.00");
        Portfolio portfolio = new Portfolio("demo", List.of(ok, missing), "50.00", totals);
        portfolio.setCashPct("4.35");
        portfolio.setPricesAsOf(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        portfolio.setPriceWarning("1 price is unavailable and is left out of the totals.");
        when(service.portfolioFor("demo")).thenReturn(portfolio);

        mockMvc.perform(get("/api/portfolio").with(user("demo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("demo"))
                .andExpect(jsonPath("$.cash").value("50.00"))
                .andExpect(jsonPath("$.positions[0].symbol").value("AAPL"))
                .andExpect(jsonPath("$.positions[0].buyPrice").value("100.00"))
                .andExpect(jsonPath("$.positions[0].currentPrice").value("110.00"))
                .andExpect(jsonPath("$.positions[0].returnPct").value("10.00"))
                .andExpect(jsonPath("$.positions[0].dailyChange").value("50.00"))
                .andExpect(jsonPath("$.positions[0].dailyChangePct").value("4.76"))
                .andExpect(jsonPath("$.positions[0].portfolioPct").value("95.65"))
                .andExpect(jsonPath("$.cashPct").value("4.35"))
                .andExpect(jsonPath("$.totals.totalPct").value("100.00"))
                .andExpect(jsonPath("$.positions[0].priceStatus").value("OK"))
                .andExpect(jsonPath("$.positions[1].priceStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.totals.totalValue").value("1150.00"))
                .andExpect(jsonPath("$.totals.totalPnl").value("100.00"))
                .andExpect(jsonPath("$.totals.totalDailyChange").value("50.00"))
                .andExpect(jsonPath("$.totals.excludedPositions").value(1))
                .andExpect(jsonPath("$.priceWarning").value("1 price is unavailable and is left out of the totals."));
        verify(service).portfolioFor("demo");
    }

    @Test
    void summaryLoggedOutGets401() throws Exception {
        mockMvc.perform(get("/api/portfolio/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsSummaryForTheLoggedInUser() throws Exception {
        PortfolioSummary summary = new PortfolioSummary("1150.00", "1000.00", "100.00", 1);
        summary.setReturnPct("10.00");
        summary.setBestPerformer(new Performer("AAPL", "10.00"));
        summary.setWorstPerformer(new Performer("AAPL", "10.00"));
        summary.setPricesAsOf(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        when(service.summaryFor("demo")).thenReturn(summary);

        mockMvc.perform(get("/api/portfolio/summary").with(user("demo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalValue").value("1150.00"))
                .andExpect(jsonPath("$.invested").value("1000.00"))
                .andExpect(jsonPath("$.pnl").value("100.00"))
                .andExpect(jsonPath("$.returnPct").value("10.00"))
                .andExpect(jsonPath("$.bestPerformer.symbol").value("AAPL"))
                .andExpect(jsonPath("$.worstPerformer.returnPct").value("10.00"))
                .andExpect(jsonPath("$.excludedPositions").value(1));
        verify(service).summaryFor("demo");
    }
}
