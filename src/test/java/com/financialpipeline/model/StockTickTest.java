package com.financialpipeline.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for StockTick model
 */
@DisplayName("StockTick Model Tests")
public class StockTickTest {

    private StockTick stockTick;

    @BeforeEach
    void setUp() {
        stockTick = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("150.25"))
                .previousPrice(new BigDecimal("149.50"))
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal("150.20"))
                .ask(new BigDecimal("150.30"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();
    }

    @Test
    @DisplayName("Should validate correct stock tick")
    void testValidStockTick() {
        assertTrue(stockTick.isValid(), "Valid stock tick should pass validation");
    }

    @Test
    @DisplayName("Should detect invalid ticker")
    void testInvalidTicker() {
        stockTick.setTicker(null);
        assertFalse(stockTick.isValid(), "Null ticker should fail validation");

        stockTick.setTicker("");
        assertFalse(stockTick.isValid(), "Empty ticker should fail validation");
    }

    @Test
    @DisplayName("Should detect invalid price")
    void testInvalidPrice() {
        stockTick.setPrice(BigDecimal.ZERO);
        assertFalse(stockTick.isValid(), "Zero price should fail validation");

        stockTick.setPrice(new BigDecimal("-10.00"));
        assertFalse(stockTick.isValid(), "Negative price should fail validation");

        stockTick.setPrice(null);
        assertFalse(stockTick.isValid(), "Null price should fail validation");
    }

    @Test
    @DisplayName("Should calculate price change percentage correctly")
    void testCalculatePriceChangePercent() {
        BigDecimal changePercent = stockTick.calculatePriceChangePercent();
        
        // (150.25 - 149.50) / 149.50 * 100 = 0.50%
        assertTrue(changePercent.compareTo(BigDecimal.ZERO) > 0, "Price increased");
        assertTrue(changePercent.compareTo(BigDecimal.ONE) < 0, "Change is less than 1%");
    }

    @Test
    @DisplayName("Should calculate mid price correctly")
    void testCalculateMidPrice() {
        BigDecimal midPrice = stockTick.calculateMidPrice();
        
        // (150.20 + 150.30) / 2 = 150.25
        assertEquals(new BigDecimal("150.25"), midPrice, "Mid price should be average of bid and ask");
    }

    @Test
    @DisplayName("Should calculate spread correctly")
    void testCalculateSpread() {
        BigDecimal spread = stockTick.calculateSpread();
        
        // 150.30 - 150.20 = 0.10
        assertEquals(new BigDecimal("0.10"), spread, "Spread should be ask - bid");
    }

    @Test
    @DisplayName("Should detect inverted bid-ask spread")
    void testInvertedBidAskSpread() {
        stockTick.setBid(new BigDecimal("150.30"));
        stockTick.setAsk(new BigDecimal("150.20"));
        
        assertTrue(stockTick.hasAnomaly(), "Inverted bid-ask should be detected as anomaly");
    }

    @Test
    @DisplayName("Should detect unrealistic price movements")
    void testUnrealisticPriceMovement() {
        stockTick.setPreviousPrice(new BigDecimal("100.00"));
        stockTick.setPrice(new BigDecimal("175.00")); // 75% increase - unrealistic
        
        assertTrue(stockTick.hasAnomaly(), "Unrealistic price spike should be detected");
    }

    @Test
    @DisplayName("Should detect negative volume")
    void testNegativeVolume() {
        stockTick.setVolume(-1000L);
        
        assertTrue(stockTick.hasAnomaly(), "Negative volume should be detected");
    }

    @ParameterizedTest
    @ValueSource(strings = {"AAPL", "MSFT", "GOOGL", "TSLA", "NVDA"})
    @DisplayName("Should handle multiple ticker symbols")
    void testMultipleTickerSymbols(String ticker) {
        stockTick.setTicker(ticker);
        assertTrue(stockTick.isValid(), ticker + " should be valid");
    }

    @Test
    @DisplayName("Should handle null previous price")
    void testNullPreviousPrice() {
        stockTick.setPreviousPrice(null);
        assertTrue(stockTick.isValid(), "Stock tick with null previous price should still be valid");
        assertEquals(BigDecimal.ZERO, stockTick.calculatePriceChangePercent(), 
                "Price change should be zero when previous price is null");
    }
}
