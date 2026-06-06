package com.financialpipeline.controller;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import com.financialpipeline.service.DataIngestionService;
import com.financialpipeline.service.MarketDataStreamingService;
import com.financialpipeline.service.MarketStatistics;
import com.financialpipeline.engine.EngineStatistics;
import com.financialpipeline.engine.ProcessingEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST API Controller for financial data pipeline.
 * Provides endpoints for data ingestion, querying, and monitoring.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
public class FinancialDataController {
    private final DataIngestionService dataIngestionService;
    private final MarketDataStreamingService streamingService;
    private final ProcessingEngine processingEngine;

    public FinancialDataController(
            DataIngestionService dataIngestionService,
            MarketDataStreamingService streamingService,
            ProcessingEngine processingEngine) {
        this.dataIngestionService = dataIngestionService;
        this.streamingService = streamingService;
        this.processingEngine = processingEngine;
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        EngineStatistics stats = processingEngine.getStatistics();
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("engine_running", stats.isRunning());
        response.put("ticks_processed", stats.getTicksProcessed());
        response.put("queue_size", stats.getQueueSize());
        return ResponseEntity.ok(response);
    }

    /**
     * Ingest a single stock tick
     */
    @PostMapping("/ticks/ingest")
    public ResponseEntity<Map<String, Object>> ingestTick(@RequestBody StockTick tick) {
        if (tick == null || tick.getTicker() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid stock tick"));
        }

        boolean success = dataIngestionService.ingestStockTick(tick);
        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("ticker", tick.getTicker());
        response.put("price", tick.getPrice());
        response.put("timestamp", tick.getTimestamp());

        return success ? ResponseEntity.accepted().body(response)
                : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    /**
     * Ingest batch of ticks
     */
    @PostMapping("/ticks/ingest-batch")
    public ResponseEntity<Map<String, Object>> ingestBatch(@RequestBody List<StockTick> ticks) {
        if (ticks == null || ticks.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Batch cannot be empty"));
        }

        int successCount = dataIngestionService.ingestStockTicksBatch(ticks);
        Map<String, Object> response = new HashMap<>();
        response.put("total", ticks.size());
        response.put("ingested", successCount);
        response.put("failed", ticks.size() - successCount);

        return ResponseEntity.accepted().body(response);
    }

    /**
     * Generate and ingest random ticks
     */
    @PostMapping("/ticks/generate")
    public ResponseEntity<Map<String, Object>> generateAndIngest(
            @RequestParam(defaultValue = "100") int count) {
        if (count <= 0 || count > 10000) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Count must be between 1 and 10000"));
        }

        List<StockTick> batch = dataIngestionService.generateRandomTickBatch(count);
        int successCount = dataIngestionService.ingestStockTicksBatch(batch);

        Map<String, Object> response = new HashMap<>();
        response.put("generated", count);
        response.put("ingested", successCount);
        response.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.accepted().body(response);
    }

    /**
     * Get market data for a specific ticker
     */
    @GetMapping("/market/{ticker}")
    public ResponseEntity<MarketData> getMarketData(@PathVariable String ticker) {
        MarketData data = streamingService.getLatestMarketData(ticker);
        return data != null ? ResponseEntity.ok(data)
                : ResponseEntity.notFound().build();
    }

    /**
     * Get market data for multiple tickers
     */
    @GetMapping("/market/batch")
    public ResponseEntity<Map<String, MarketData>> getMarketDataBatch(
            @RequestParam List<String> tickers) {
        Map<String, MarketData> data = streamingService.getLatestMarketDataBatch(tickers);
        return data.isEmpty() ? ResponseEntity.notFound().build()
                : ResponseEntity.ok(data);
    }

    /**
     * Get all market data
     */
    @GetMapping("/market/all")
    public ResponseEntity<Map<String, MarketData>> getAllMarketData() {
        Map<String, MarketData> data = streamingService.getAllMarketData();
        return data.isEmpty() ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(data);
    }

    /**
     * Get market data sorted by price
     */
    @GetMapping("/market/sorted/price")
    public ResponseEntity<List<MarketData>> getMarketDataByPrice() {
        List<MarketData> data = streamingService.getMarketDataSortedByPrice();
        return data.isEmpty() ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(data);
    }

    /**
     * Get market data sorted by volatility
     */
    @GetMapping("/market/sorted/volatility")
    public ResponseEntity<List<MarketData>> getMarketDataByVolatility() {
        List<MarketData> data = streamingService.getMarketDataSortedByVolatility();
        return data.isEmpty() ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(data);
    }

    /**
     * Get market data sorted by volume
     */
    @GetMapping("/market/sorted/volume")
    public ResponseEntity<List<MarketData>> getMarketDataByVolume() {
        List<MarketData> data = streamingService.getMarketDataSortedByVolume();
        return data.isEmpty() ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(data);
    }

    /**
     * Get processing engine statistics
     */
    @GetMapping("/engine/stats")
    public ResponseEntity<EngineStatistics> getEngineStats() {
        return ResponseEntity.ok(processingEngine.getStatistics());
    }

    /**
     * Get market-wide statistics
     */
    @GetMapping("/market/stats")
    public ResponseEntity<MarketStatistics> getMarketStats() {
        return ResponseEntity.ok(streamingService.getMarketStatistics());
    }

    /**
     * Start the processing engine
     */
    @PostMapping("/engine/start")
    public ResponseEntity<Map<String, Object>> startEngine() {
        processingEngine.start();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Processing engine started");
        response.put("status", "RUNNING");
        return ResponseEntity.accepted().body(response);
    }

    /**
     * Stop the processing engine
     */
    @PostMapping("/engine/stop")
    public ResponseEntity<Map<String, Object>> stopEngine() {
        processingEngine.stop();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Processing engine stopped");
        response.put("status", "STOPPED");
        return ResponseEntity.accepted().body(response);
    }

    /**
     * Run stress test
     */
    @PostMapping("/engine/stress-test")
    public ResponseEntity<Map<String, Object>> runStressTest(
            @RequestParam(defaultValue = "100") int threads,
            @RequestParam(defaultValue = "1000") int ticksPerThread) {
        
        if (threads <= 0 || threads > 1000 || ticksPerThread <= 0 || ticksPerThread > 100000) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid test parameters"));
        }

        long startTime = System.currentTimeMillis();
        dataIngestionService.ingestStressTestData(threads, ticksPerThread);
        long endTime = System.currentTimeMillis();

        Map<String, Object> response = new HashMap<>();
        response.put("threads", threads);
        response.put("ticks_per_thread", ticksPerThread);
        response.put("total_ticks", threads * ticksPerThread);
        response.put("duration_ms", endTime - startTime);
        response.put("throughput_ticks_per_second", 
                (threads * ticksPerThread * 1000.0) / (endTime - startTime));

        return ResponseEntity.accepted().body(response);
    }

    /**
     * Get available tickers
     */
    @GetMapping("/tickers")
    public ResponseEntity<Map<String, Object>> getAvailableTickers() {
        String[] tickers = dataIngestionService.getAvailableTickers();
        Map<String, Object> response = new HashMap<>();
        response.put("count", tickers.length);
        response.put("tickers", tickers);
        return ResponseEntity.ok(response);
    }
}
