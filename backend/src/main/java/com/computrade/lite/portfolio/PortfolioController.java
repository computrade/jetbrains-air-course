package com.computrade.lite.portfolio;

import com.computrade.lite.api.generated.PortfolioApi;
import com.computrade.lite.api.generated.model.Portfolio;
import com.computrade.lite.api.generated.model.PortfolioSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortfolioController implements PortfolioApi {

    private final PortfolioService service;

    public PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @Override
    public ResponseEntity<Portfolio> getPortfolio() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(service.portfolioFor(username));
    }

    @Override
    public ResponseEntity<PortfolioSummary> getPortfolioSummary() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(service.summaryFor(username));
    }
}
