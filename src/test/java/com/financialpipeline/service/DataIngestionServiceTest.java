package com.financialpipeline.service;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.engine.ProcessingEngine;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for DataIngestionService
 */
@DisplayName("DataIngestionService Tests")
public class DataIngestionServiceTest {

    private DataIngestionService ingestionService;
    private ProcessingEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ProcessingEngine(new SimpleMeterRegistry());
        engine.start();
        ingestionService = new DataIngestionService(engine);
    }

    @Test
    @DisplayName("Should generate valid stock ticks")
    void testGenerateStockTick() {
        StockTick tick = ingestionService.generateStockTick("AAPL", new BigDecimal("150.00"));
        
        assertNotNull(tick);
        assertEquals("AAPL", tick.getTicker());
        assertTrue(tick.isValid(), "Generated tick should be valid");
        assertNotNull(tick.getPrice());
        assertTrue(tick.getPrice().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Should generate ticks for all supported tickers")
    void testGenerateTicksForAllTickers() {
        String[] tickers = ingestionService.getAvailableTickers();
        
        assertTrue(tickers.length > 0, "Should have supported tickers");
        for (String ticker : tickers) {
            StockTick tick = ingestionService.generateStockTick(ticker, null);
            assertEquals(ticker, tick.getTicker());
        }
    }

    @Test
    @DisplayName("Should ingest single tick successfully")
    void testIngestSingleTick() {
        StockTick tick = ingestionService.generateStockTick("AAPL", new BigDecimal("150.00"));
        
        boolean result = ingestionService.ingestStockTick(tick);
        assertTrue(result, "Should ingest tick successfully");
    }

    @Test
    @DisplayName("Should reject null ticks")
    void testRejectNullTick() {
        boolean result = ingestionService.ingestStockTick(null);
        assertFalse(result, "Should reject null tick");
    }

    @Test
    @DisplayName("Should ingest batch of ticks")
    void testIngestBatch() {
        List<StockTick> batch = ingestionService.generateRandomTickBatch(100);
        
        int successCount = ingestionService.ingestStockTicksBatch(batch);
        assertEquals(100, successCount, "Should ingest all ticks in batch");
    }

    @Test
    @DisplayName("Should generate random batches with different tickers")
    void testGenerateRandomBatch() {
        List<StockTick> batch = ingestionService.generateRandomTickBatch(200);
        
        assertEquals(200, batch.size());
        
        // Should have multiple different tickers
        long uniqueTickers = batch.stream()
                .map(StockTick::getTicker)
                .distinct()
                .count();
        assertTrue(uniqueTickers > 1, "Should have multiple different tickers");
    }

    @Test
    @DisplayName("Should handle stress test data ingestion")
    void testStressTestData() {
        ingestionService.ingestStressTestData(10, 100);
        
        // Should complete without exception
        assertTrue(true);
    }

    @Test
    @DisplayName("Should maintain realistic price variations")
    void testPriceVariationRealism() {
        BigDecimal basePrice = new BigDecimal("150.00");
        
        for (int i = 0; i < 100; i++) {
            StockTick tick = ingestionService.generateStockTick("AAPL", basePrice);
            
            // Price should not deviate more than 5% (±2.5% for ±2% generation range)
            BigDecimal changePercent = tick.getPrice().subtract(basePrice)
                    .abs()
                    .divide(basePrice, 4, java.math.RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            
            assertTrue(changePercent.compareTo(BigDecimal.valueOf(5)) < 0, 
                    "Price variation should be realistic");
        }
    }

    @Test
    @DisplayName("Should generate valid bid-ask spreads")
    void testBidAskSpreadValidity() {
        for (int i = 0; i < 100; i++) {
            StockTick tick = ingestionService.generateStockTick("AAPL", new BigDecimal("150.00"));
            
            assertTrue(tick.getBid().compareTo(tick.getAsk()) < 0, 
                    "Bid should be less than ask");
            
            BigDecimal spread = tick.getAsk().subtract(tick.getBid());
            BigDecimal spreadPercent = spread.divide(tick.getPrice(), 4, java.math.RoundingMode.HALF_UP);
            
            assertTrue(spreadPercent.compareTo(BigDecimal.valueOf(0.002)) > 0, "Spread too small");
            assertTrue(spreadPercent.compareTo(BigDecimal.valueOf(0.01)) < 0, "Spread too large");
        }
    }
}
