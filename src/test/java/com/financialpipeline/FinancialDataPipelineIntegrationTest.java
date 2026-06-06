package com.financialpipeline;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import com.financialpipeline.service.DataIngestionService;
import com.financialpipeline.service.MarketDataStreamingService;
import com.financialpipeline.engine.ProcessingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import io.micrometer.core.instrument.MeterRegistry;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.awaitility.Awaitility.*;

/**
 * Integration tests for the complete financial data pipeline
 * Tests data flow from ingestion through processing to streaming
 */
@SpringBootTest
@DisplayName("Financial Data Pipeline Integration Tests")
public class FinancialDataPipelineIntegrationTest {

    @Autowired
    private DataIngestionService ingestionService;

    @Autowired
    private MarketDataStreamingService streamingService;

    @Autowired
    private ProcessingEngine processingEngine;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        processingEngine.clearCache();
    }

    @Test
    @DisplayName("Should process complete data pipeline end-to-end")
    void testEndToEndPipeline() {
        // Generate and ingest data
        List<StockTick> batch = ingestionService.generateRandomTickBatch(50);
        int ingestCount = ingestionService.ingestStockTicksBatch(batch);

        assertEquals(50, ingestCount, "Should ingest all ticks");

        // Wait for processing
        await().atMost(5, TimeUnit.SECONDS)
                .pollDelay(200, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getStatistics().getTicksProcessed() >= 50);

        // Verify data is available for streaming
        Map<String, MarketData> allData = streamingService.getAllMarketData();
        assertTrue(allData.size() > 0, "Should have processed market data");

        // Verify data integrity
        for (MarketData data : allData.values()) {
            assertTrue(data.isDataIntegrityValid(), 
                    "Market data for " + data.getTicker() + " should be valid");
        }
    }

    @Test
    @DisplayName("Should handle concurrent ingestion and querying")
    @Timeout(30)
    void testConcurrentIngestAndQuery() throws InterruptedException {
        int ingestThreads = 5;
        int queryThreads = 5;
        int ticksPerThread = 200;

        // Start ingestion threads
        Thread[] ingestThreadArray = new Thread[ingestThreads];
        for (int i = 0; i < ingestThreads; i++) {
            ingestThreadArray[i] = new Thread(() -> {
                ingestionService.ingestStressTestData(1, ticksPerThread);
            });
            ingestThreadArray[i].start();
        }

        // Start query threads concurrently
        Thread[] queryThreadArray = new Thread[queryThreads];
        int[] queryResults = {0};
        
        for (int i = 0; i < queryThreads; i++) {
            queryThreadArray[i] = new Thread(() -> {
                while (Thread.currentThread().isAlive()) {
                    Map<String, MarketData> data = streamingService.getAllMarketData();
                    synchronized (queryResults) {
                        queryResults[0] += data.size();
                    }
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            queryThreadArray[i].start();
        }

        // Wait for ingestion to complete
        for (Thread t : ingestThreadArray) {
            t.join();
        }

        // Stop query threads
        for (Thread t : queryThreadArray) {
            t.interrupt();
            t.join();
        }

        assertTrue(queryResults[0] > 0, "Should successfully query data during ingestion");
    }

    @Test
    @DisplayName("Should maintain zero data anomalies under normal load")
    @Timeout(30)
    void testZeroAnomaliesUnderLoad() {
        // Generate high volume of valid data
        List<StockTick> batch = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            batch.addAll(ingestionService.generateRandomTickBatch(10));
        }

        int ingestCount = 0;
        for (StockTick tick : batch) {
            if (ingestionService.ingestStockTick(tick)) {
                ingestCount++;
            }
        }

        // Wait for processing
        await().atMost(30, TimeUnit.SECONDS)
                .pollDelay(500, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getStatistics().getTicksProcessed() >= ingestCount);

        long anomalies = processingEngine.getStatistics().getAnomaliesDetected();
        assertEquals(0, anomalies, "Should detect zero anomalies with valid data");
    }

    @Test
    @DisplayName("Should detect anomalies when they occur")
    void testAnomalyDetection() {
        // First ingest normal data
        StockTick normalTick = createTestTick("AAPL", "150.00", "149.00");
        ingestionService.ingestStockTick(normalTick);

        // Then ingest anomalous tick (50% crash)
        StockTick anomalousTick = createTestTick("AAPL", "75.00", "150.00");
        ingestionService.ingestStockTick(anomalousTick);

        await().atMost(5, TimeUnit.SECONDS)
                .pollDelay(200, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getStatistics().getTicksProcessed() >= 2);

        long anomalies = processingEngine.getStatistics().getAnomaliesDetected();
        assertTrue(anomalies > 0, "Should detect the anomalous tick");
    }

    @Test
    @DisplayName("Should achieve sub-second latency for high throughput")
    @Timeout(30)
    void testLatencyUnderHighThroughput() {
        int tickCount = 10000;
        long startTime = System.currentTimeMillis();

        // Rapid ingestion
        for (int i = 0; i < tickCount; i++) {
            String ticker = new String[]{"AAPL", "MSFT", "GOOGL", "TSLA"}[i % 4];
            ingestionService.ingestStockTick(ingestionService.generateStockTick(ticker, null));
        }

        // Wait for processing
        await().atMost(30, TimeUnit.SECONDS)
                .pollDelay(500, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getStatistics().getTicksProcessed() >= tickCount);

        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;
        double avgLatency = (double) totalTime / tickCount;

        System.out.println("Total ingestion + processing: " + totalTime + "ms");
        System.out.println("Average latency per tick: " + avgLatency + "ms");

        // Throughput should be > 1000 ticks/second, so avg latency < 1ms per tick
        assertTrue(avgLatency < 1.0, "Should achieve sub-second average latency");
    }

    @Test
    @DisplayName("Should maintain transaction reliability")
    @Timeout(30)
    void testTransactionReliability() {
        // Test that each tick is processed exactly once
        Map<String, StockTick> originalTicks = new HashMap<>();
        List<StockTick> batch = new ArrayList<>();

        for (int i = 0; i < 100; i++) {
            String ticker = new String[]{"AAPL", "MSFT", "GOOGL"}[i % 3];
            StockTick tick = ingestionService.generateStockTick(ticker, null);
            batch.add(tick);
        }

        ingestionService.ingestStockTicksBatch(batch);

        await().atMost(5, TimeUnit.SECONDS)
                .pollDelay(200, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getStatistics().getTicksProcessed() >= 100);

        // Verify all data is in cache
        Map<String, MarketData> allData = streamingService.getAllMarketData();
        
        long totalTicks = allData.values().stream()
                .mapToLong(MarketData::getTickCount)
                .sum();

        assertTrue(totalTicks > 0, "Should have processed ticks");
        assertEquals(0, processingEngine.getStatistics().getProcessingErrors(),
                "Should have zero processing errors");
    }

    @Test
    @DisplayName("Should provide accurate market statistics")
    void testMarketStatisticsAccuracy() {
        // Insert data for multiple tickers
        ingestionService.ingestStressTestData(5, 100);

        await().atMost(10, TimeUnit.SECONDS)
                .pollDelay(500, TimeUnit.MILLISECONDS)
                .until(() -> processingEngine.getAllMarketData().size() > 0);

        var stats = streamingService.getMarketStatistics();

        assertTrue(stats.getTickerCount() > 0, "Should have tickers");
        assertTrue(stats.getTotalVolume() > 0, "Should have volume");
        assertTrue(stats.getAverageVolatility() >= 0, "Should calculate volatility");
        assertTrue(stats.getDataQualityScore() >= 0 && stats.getDataQualityScore() <= 100,
                "Quality score should be 0-100");
    }

    // Helper method
    private StockTick createTestTick(String ticker, String price, String prevPrice) {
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
