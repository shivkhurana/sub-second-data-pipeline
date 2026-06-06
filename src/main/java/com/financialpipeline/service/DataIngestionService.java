package com.financialpipeline.service;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import com.financialpipeline.engine.ProcessingEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Service for simulating and ingesting real-time financial data.
 * Generates realistic stock market data with concurrent stream processing.
 */
@Slf4j
@Service
public class DataIngestionService {
    private static final String[] TICKERS = {
            "AAPL", "MSFT", "GOOGL", "AMZN", "TSLA", "NVDA", "META", "NFLX", 
            "JPM", "BAC", "GS", "WFC", "BRK.A", "V", "MC", "INTC"
    };

    private static final String[] EXCHANGES = {"NASDAQ", "NYSE", "AMEX"};
    private static final String CURRENCY = "USD";

    private final ProcessingEngine processingEngine;
    private final Random random;

    public DataIngestionService(ProcessingEngine processingEngine) {
        this.processingEngine = processingEngine;
        this.random = ThreadLocalRandom.current();
    }

    /**
     * Generate a realistic stock tick for a given ticker
     */
    public StockTick generateStockTick(String ticker, BigDecimal basePriceInput) {
        BigDecimal basePrice = basePriceInput != null ? basePriceInput : generateBasePrice();
        
        // Generate realistic price movement (-2% to +2%)
        double priceVariation = (random.nextDouble() - 0.5) * 0.04;
        BigDecimal price = basePrice.multiply(BigDecimal.valueOf(1.0 + priceVariation));
        price = price.setScale(2, java.math.RoundingMode.HALF_UP);

        // Previous price with smaller variance
        double prevVariation = (random.nextDouble() - 0.5) * 0.01;
        BigDecimal previousPrice = basePrice.multiply(BigDecimal.valueOf(1.0 + prevVariation));
        previousPrice = previousPrice.setScale(2, java.math.RoundingMode.HALF_UP);

        // Generate bid-ask spread (typically 0.5% to 1%)
        double spreadPercent = 0.005 + random.nextDouble() * 0.005;
        BigDecimal spread = price.multiply(BigDecimal.valueOf(spreadPercent));
        BigDecimal bid = price.subtract(spread.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP));
        BigDecimal ask = price.add(spread.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP));

        // Generate volume (10K to 1M shares)
        long volume = 10000L + random.nextLong(990000L);
        long bidSize = 1000L + random.nextLong(9000L);
        long askSize = 1000L + random.nextLong(9000L);

        return StockTick.builder()
                .ticker(ticker)
                .price(price)
                .previousPrice(previousPrice)
                .volume(volume)
                .timestamp(System.currentTimeMillis())
                .bid(bid.setScale(2, java.math.RoundingMode.HALF_UP))
                .ask(ask.setScale(2, java.math.RoundingMode.HALF_UP))
                .bidSize(bidSize)
                .askSize(askSize)
                .exchange(EXCHANGES[random.nextInt(EXCHANGES.length)])
                .currency(CURRENCY)
                .build();
    }

    /**
     * Generate a base price for simulation
     */
    private BigDecimal generateBasePrice() {
        double basePrice = 50.0 + random.nextDouble() * 350.0; // Price between $50 - $400
        return BigDecimal.valueOf(basePrice).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Ingest a single stock tick
     */
    public boolean ingestStockTick(StockTick tick) {
        if (tick == null || tick.getTicker() == null) {
            log.warn("Attempted to ingest null or invalid tick");
            return false;
        }
        return processingEngine.submitTick(tick);
    }

    /**
     * Ingest multiple ticks concurrently
     */
    public int ingestStockTicksBatch(List<StockTick> ticks) {
        int successCount = 0;
        for (StockTick tick : ticks) {
            if (ingestStockTick(tick)) {
                successCount++;
            }
        }
        return successCount;
    }

    /**
     * Generate and ingest a stream of ticks for a specific ticker
     */
    public void ingestStreamForTicker(String ticker, int tickCount, long delayMs) {
        BigDecimal currentPrice = generateBasePrice();
        
        for (int i = 0; i < tickCount; i++) {
            StockTick tick = generateStockTick(ticker, currentPrice);
            ingestStockTick(tick);
            currentPrice = tick.getPrice();

            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("Ingestion stream interrupted for ticker: {}", ticker);
                    break;
                }
            }
        }
    }

    /**
     * Generate and ingest ticks for all default tickers
     */
    public void ingestMultiTickerStream(int ticksPerTicker, long delayMs) {
        for (String ticker : TICKERS) {
            new Thread(() -> ingestStreamForTicker(ticker, ticksPerTicker, delayMs))
                    .start();
        }
    }

    /**
     * Generate a batch of random ticks for multiple tickers
     */
    public List<StockTick> generateRandomTickBatch(int batchSize) {
        List<StockTick> batch = new ArrayList<>(batchSize);
        for (int i = 0; i < batchSize; i++) {
            String ticker = TICKERS[random.nextInt(TICKERS.length)];
            batch.add(generateStockTick(ticker, null));
        }
        return batch;
    }

    /**
     * Get available tickers
     */
    public String[] getAvailableTickers() {
        return TICKERS.clone();
    }

    /**
     * Ingest stress test data - high volume concurrent ingestion
     */
    public void ingestStressTestData(int concurrentThreads, int ticksPerThread) {
        List<Thread> threads = new ArrayList<>();
        
        for (int i = 0; i < concurrentThreads; i++) {
            Thread t = new Thread(() -> {
                List<StockTick> batch = generateRandomTickBatch(ticksPerThread);
                ingestStockTicksBatch(batch);
            });
            threads.add(t);
            t.start();
        }

        // Wait for all threads to complete
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
