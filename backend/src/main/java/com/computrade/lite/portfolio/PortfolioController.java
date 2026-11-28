package com.computrade.lite.portfolio;

import com.computrade.lite.api.generated.PortfolioApi;
import com.computrade.lite.api.generated.model.Portfolio;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortfolioController implements PortfolioApi {

    private final PortfolioService service;

    public PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @Override
    public ResponseEntity<Portfolio> getPortfolio() {
        return ResponseEntity.ok(service.demoPortfolio());
    }
}
