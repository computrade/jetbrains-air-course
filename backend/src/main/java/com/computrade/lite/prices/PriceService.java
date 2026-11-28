package com.computrade.lite.prices;

import java.util.Optional;

public interface PriceService {

    Optional<Quote> latest(String symbol);
}
