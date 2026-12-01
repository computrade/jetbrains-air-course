package com.computrade.lite.prices;

import java.math.BigDecimal;
import java.time.Instant;

public record Quote(BigDecimal price, Instant time, BigDecimal previousClose) {
}
