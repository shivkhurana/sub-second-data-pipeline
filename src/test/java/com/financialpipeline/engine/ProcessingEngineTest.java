package com.financialpipeline.engine;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.awaitility.Awaitility.*;

/**
 * Tests for ProcessingEngine - high-throughput performance and reliability
 */
@DisplayName("ProcessingEngine Tests")
public class ProcessingEngineTest {

    private ProcessingEngine engine;
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        engine = new ProcessingEngine(meterRegistry);
        engine.start();
    }

    void tearDown() {
        engine.stop();
    }

    @Test
    @DisplayName("Should start and stop cleanly")
    void testStartStop() {
        EngineStatistics stats = engine.getStatistics();
        assertTrue(stats.isRunning(), "Engine should be running");

        engine.stop();
        stats = engine.getStatistics();
        assertFalse(stats.isRunning(), "Engine should be stopped");
    }

    @Test
    @DisplayName("Should process single tick")
    void testProcessSingleTick() {
        StockTick tick = createValidTick("AAPL", "150.00", "149.00");
        
        boolean submitted = engine.submitTick(tick);
        assertTrue(submitted, "Tick should be submitted successfully");

        await().atMost(2, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getTicksProcessed() > 0);

        EngineStatistics stats = engine.getStatistics();
        assertEquals(1L, stats.getTicksProcessed(), "Should process 1 tick");
        assertEquals(0L, stats.getAnomaliesDetected(), "Should detect no anomalies");
    }

    @Test
    @DisplayName("Should handle high throughput (thousands of ticks)")
    @Timeout(30)
    void testHighThroughput() {
        int tickCount = 10000;
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < tickCount; i++) {
            StockTick tick = createValidTick("AAPL", "150.00", "149.00");
            engine.submitTick(tick);
        }

        await().atMost(15, TimeUnit.SECONDS)
                .pollDelay(500, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getTicksProcessed() >= tickCount);

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;

        EngineStatistics stats = engine.getStatistics();
        double throughput = (stats.getTicksProcessed() * 1000.0) / duration;

        System.out.println("Throughput: " + throughput + " ticks/second");
        assertTrue(throughput > 1000, "Should achieve > 1000 ticks/second");
        assertEquals(tickCount, stats.getTicksProcessed(), "Should process all ticks");
    }

    @Test
    @DisplayName("Should detect anomalies")
    void testAnomalyDetection() {
        // Send an anomalous tick (flash crash - 50% drop)
        StockTick anomalousTick = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("75.00"))
                .previousPrice(new BigDecimal("150.00")) // 50% drop
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal("74.95"))
                .ask(new BigDecimal("75.05"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();

        engine.submitTick(anomalousTick);

        await().atMost(3, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getAnomaliesDetected() > 0);

        EngineStatistics stats = engine.getStatistics();
        assertTrue(stats.getAnomaliesDetected() > 0, "Should detect anomaly");
    }

    @Test
    @DisplayName("Should handle invalid ticks")
    void testInvalidTickHandling() {
        // Submit null
        boolean result = engine.submitTick(null);
        assertFalse(result, "Should reject null tick");

        EngineStatistics stats = engine.getStatistics();
        assertEquals(1L, stats.getProcessingErrors(), "Should count as processing error");
    }

    @Test
    @DisplayName("Should detect out-of-order ticks")
    void testOutOfOrderDetection() {
        long baseTime = System.currentTimeMillis();

        // Submit tick 2
        StockTick tick2 = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("151.00"))
                .previousPrice(new BigDecimal("150.00"))
                .volume(1000000L)
                .timestamp(baseTime + 2000)
                .bid(new BigDecimal("150.95"))
                .ask(new BigDecimal("151.05"))
                .bidSize(5000L)
                .askSize(5000L)
                .build();

        // Submit tick 1 (out of order)
        StockTick tick1 = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("150.00"))
                .previousPrice(new BigDecimal("149.00"))
                .volume(1000000L)
                .timestamp(baseTime) // Earlier timestamp
                .bid(new BigDecimal("149.95"))
                .ask(new BigDecimal("150.05"))
                .bidSize(5000L)
                .askSize(5000L)
                .build();

        engine.submitTick(tick2);
        engine.submitTick(tick1);

        await().atMost(3, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getTicksProcessed() >= 2);

        // Should still process but log warning
        EngineStatistics stats = engine.getStatistics();
        assertEquals(2L, stats.getTicksProcessed(), "Should process out-of-order ticks");
    }

    @Test
    @DisplayName("Should update market data correctly")
    void testMarketDataUpdate() {
        StockTick tick = createValidTick("AAPL", "150.00", "149.00");
        engine.submitTick(tick);

        await().atMost(3, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getMarketData("AAPL") != null);

        MarketData marketData = engine.getMarketData("AAPL");
        assertNotNull(marketData, "Market data should be cached");
        assertEquals("AAPL", marketData.getTicker());
        assertEquals(new BigDecimal("150.00"), marketData.getLastPrice());
    }

    @Test
    @DisplayName("Should maintain cache consistency")
    void testCacheConsistency() {
        // Submit ticks for multiple tickers
        String[] tickers = {"AAPL", "MSFT", "GOOGL"};
        for (String ticker : tickers) {
            engine.submitTick(createValidTick(ticker, "100.00", "99.00"));
        }

        await().atMost(3, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getAllMarketData().size() >= 3);

        int cacheSize = engine.getAllMarketData().size();
        assertEquals(3, cacheSize, "Cache should contain all tickers");
    }

    @Test
    @DisplayName("Should measure sub-second processing latency")
    void testLatency() {
        for (int i = 0; i < 100; i++) {
            engine.submitTick(createValidTick("AAPL", "150.00", "149.00"));
        }

        await().atMost(5, TimeUnit.SECONDS)
                .pollDelay(100, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getTicksProcessed() >= 100);

        EngineStatistics stats = engine.getStatistics();
        long latency = stats.getLastProcessingTimeMs();
        
        System.out.println("Last batch processing time: " + latency + "ms");
        assertTrue(latency < 1000, "Should achieve sub-second latency for batch");
    }

    @Test
    @DisplayName("Should handle concurrent submissions")
    @Timeout(30)
    void testConcurrentSubmissions() throws InterruptedException {
        int threadCount = 20;
        int ticksPerThread = 500;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < ticksPerThread; j++) {
                    String ticker = new String[]{"AAPL", "MSFT", "GOOGL", "TSLA"}[j % 4];
                    engine.submitTick(createValidTick(ticker, "150.00", "149.00"));
                }
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        int expectedCount = threadCount * ticksPerThread;
        await().atMost(15, TimeUnit.SECONDS)
                .pollDelay(500, TimeUnit.MILLISECONDS)
                .until(() -> engine.getStatistics().getTicksProcessed() >= expectedCount);

        EngineStatistics stats = engine.getStatistics();
        assertEquals(expectedCount, stats.getTicksProcessed(), 
                "Should handle concurrent submissions");
    }

    @Test
    @DisplayName("Should handle queue overflow gracefully")
    @Timeout(10)
    void testQueueOverflow() {
        // Rapidly submit many ticks
        int tickCount = 200000; // Exceeds queue capacity
        int successCount = 0;

        for (int i = 0; i < tickCount; i++) {
            if (engine.submitTick(createValidTick("AAPL", "150.00", "149.00"))) {
                successCount++;
            }
        }

        assertTrue(successCount > 0, "Should accept some ticks before queue full");
        assertTrue(successCount < tickCount, "Queue should be bounded");
    }

    // Helper method to create valid test ticks
    private StockTick createValidTick(String ticker, String price, String prevPrice) {
        return StockTick.builder()
                .ticker(ticker)
                .price(new BigDecimal(price))
                .previousPrice(new BigDecimal(prevPrice))
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal(price).subtract(BigDecimal.valueOf(0.05)))
                .ask(new BigDecimal(price).add(BigDecimal.valueOf(0.05)))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();
    }
}
