package com.computrade.lite.prices;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("finnhub")
public record FinnhubProperties(
        @DefaultValue("https://finnhub.io/api/v1") String baseUrl,
        @DefaultValue("") String apiKey,
        @DefaultValue("60s") Duration cacheTtl) {
}
