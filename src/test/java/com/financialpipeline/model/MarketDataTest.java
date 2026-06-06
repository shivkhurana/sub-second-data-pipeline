package com.financialpipeline.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.math.BigDecimal;
import java.util.LinkedList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for MarketData model
 */
@DisplayName("MarketData Model Tests")
public class MarketDataTest {

    private MarketData marketData;
    private StockTick tick1;
    private StockTick tick2;
    private StockTick tick3;

    @BeforeEach
    void setUp() {
        marketData = MarketData.builder()
                .ticker("AAPL")
                .windowSize(100)
                .build();

        tick1 = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("150.00"))
                .previousPrice(new BigDecimal("149.00"))
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal("149.95"))
                .ask(new BigDecimal("150.05"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();

        tick2 = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("151.00"))
                .previousPrice(new BigDecimal("150.00"))
                .volume(1100000L)
                .timestamp(System.currentTimeMillis() + 1000)
                .bid(new BigDecimal("150.95"))
                .ask(new BigDecimal("151.05"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();

        tick3 = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("149.50"))
                .previousPrice(new BigDecimal("151.00"))
                .volume(900000L)
                .timestamp(System.currentTimeMillis() + 2000)
                .bid(new BigDecimal("149.45"))
                .ask(new BigDecimal("149.55"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();
    }

    @Test
    @DisplayName("Should update with single tick")
    void testUpdateWithSingleTick() {
        marketData.updateWithTick(tick1);
        
        assertEquals("AAPL", marketData.getTicker());
        assertEquals(tick1.getPrice(), marketData.getLastPrice());
        assertEquals(tick1.getPrice(), marketData.getOpenPrice());
        assertEquals(tick1.getPrice(), marketData.getClosePrice());
        assertEquals(tick1.getVolume(), marketData.getTotalVolume());
        assertEquals(1L, marketData.getTickCount());
    }

    @Test
    @DisplayName("Should update OHLC with multiple ticks")
    void testUpdateOHLCWithMultipleTicks() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);
        marketData.updateWithTick(tick3);

        assertEquals(new BigDecimal("150.00"), marketData.getOpenPrice(), "Open should be first price");
        assertEquals(new BigDecimal("151.00"), marketData.getHighPrice(), "High should be max price");
        assertEquals(new BigDecimal("149.50"), marketData.getLowPrice(), "Low should be min price");
        assertEquals(new BigDecimal("149.50"), marketData.getClosePrice(), "Close should be last price");
        assertEquals(3L, marketData.getTickCount());
    }

    @Test
    @DisplayName("Should calculate average price correctly")
    void testAveragePrice() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);
        
        BigDecimal expectedAvg = new BigDecimal("150.50");
        assertEquals(expectedAvg, marketData.getAvgPrice(), "Average price should be correct");
    }

    @Test
    @DisplayName("Should calculate volume correctly")
    void testTotalVolume() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);
        marketData.updateWithTick(tick3);

        long expectedVolume = 1000000L + 1100000L + 900000L;
        assertEquals(expectedVolume, marketData.getTotalVolume(), "Total volume should be sum of all volumes");
    }

    @Test
    @DisplayName("Should maintain rolling window of ticks")
    void testRollingWindow() {
        int windowSize = 5;
        marketData.setWindowSize(windowSize);

        for (int i = 0; i < windowSize + 5; i++) {
            StockTick tick = StockTick.builder()
                    .ticker("AAPL")
                    .price(new BigDecimal("150.00"))
                    .previousPrice(new BigDecimal("149.00"))
                    .volume(1000000L)
                    .timestamp(System.currentTimeMillis() + i * 1000)
                    .bid(new BigDecimal("149.95"))
                    .ask(new BigDecimal("150.05"))
                    .bidSize(5000L)
                    .askSize(5000L)
                    .build();
            marketData.updateWithTick(tick);
        }

        assertEquals(windowSize, marketData.getRecentTicks().size(), 
                "Rolling window should not exceed window size");
    }

    @Test
    @DisplayName("Should calculate volatility correctly")
    void testPriceVolatility() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);
        marketData.updateWithTick(tick3);

        BigDecimal volatility = marketData.getPriceVolatility();
        assertTrue(volatility.compareTo(BigDecimal.ZERO) >= 0, "Volatility should be non-negative");
    }

    @Test
    @DisplayName("Should calculate VWAP correctly")
    void testVWAPCalculation() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);

        BigDecimal vwap = marketData.getVwap();
        assertNotNull(vwap, "VWAP should not be null");
        assertTrue(vwap.compareTo(BigDecimal.ZERO) > 0, "VWAP should be positive");
    }

    @Test
    @DisplayName("Should validate data integrity")
    void testDataIntegrityValidation() {
        marketData.updateWithTick(tick1);
        marketData.updateWithTick(tick2);

        assertTrue(marketData.isDataIntegrityValid(), "Valid market data should pass integrity check");
    }

    @Test
    @DisplayName("Should detect data integrity violations")
    void testDataIntegrityViolation() {
        marketData.setOpenPrice(new BigDecimal("150.00"));
        marketData.setHighPrice(new BigDecimal("149.00"));
        marketData.setLowPrice(new BigDecimal("151.00")); // High < Low

        assertFalse(marketData.isDataIntegrityValid(), "Invalid OHLC should fail integrity check");
    }

    @Test
    @DisplayName("Should handle ticker mismatch")
    void testTickerMismatch() {
        StockTick wrongTickerTick = StockTick.builder()
                .ticker("MSFT")
                .price(new BigDecimal("300.00"))
                .previousPrice(new BigDecimal("299.00"))
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal("299.95"))
                .ask(new BigDecimal("300.05"))
                .build();

        assertThrows(IllegalArgumentException.class, () -> marketData.updateWithTick(wrongTickerTick),
                "Should throw exception for ticker mismatch");
    }

    @Test
    @DisplayName("Should handle null ticker gracefully")
    void testNullTickerHandling() {
        assertThrows(Exception.class, () -> {
            StockTick nullTickerTick = StockTick.builder()
                    .ticker(null)
                    .price(new BigDecimal("150.00"))
                    .build();
            marketData.updateWithTick(nullTickerTick);
        }, "Should handle null ticker");
    }

    @Test
    @DisplayName("Should be thread-safe for concurrent updates")
    void testConcurrentUpdates() throws InterruptedException {
        int threadCount = 10;
        int updatesPerThread = 100;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < updatesPerThread; j++) {
                    StockTick tick = StockTick.builder()
                            .ticker("AAPL")
                            .price(new BigDecimal("150.00"))
                            .previousPrice(new BigDecimal("149.00"))
                            .volume(1000L)
                            .timestamp(System.currentTimeMillis())
                            .bid(new BigDecimal("149.95"))
                            .ask(new BigDecimal("150.05"))
                            .build();
                    marketData.updateWithTick(tick);
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertEquals(threadCount * updatesPerThread, marketData.getTickCount(),
                "Should process all updates correctly");
    }
}
