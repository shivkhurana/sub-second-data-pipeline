package com.financialpipeline.engine;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.*;

/**
 * High-throughput processing engine optimized for sub-second latency.
 * Implements lock-free algorithms and concurrent data structures for maximum performance.
 * Capable of handling thousands of concurrent requests.
 */
@Slf4j
@Component
@Getter
public class ProcessingEngine {
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors() * 2;
    private static final int QUEUE_CAPACITY = 100000;
    private static final int BATCH_SIZE = 500;

    private final ExecutorService executorService;
    private final BlockingQueue<StockTick> inputQueue;
    private final ConcurrentHashMap<String, MarketData> marketDataCache;
    private final MeterRegistry meterRegistry;

    // Performance metrics
    private final AtomicLong ticksProcessed = new AtomicLong(0);
    private final AtomicLong anomaliesDetected = new AtomicLong(0);
    private final AtomicLong processingErrors = new AtomicLong(0);
    private final AtomicLong lastProcessingTime = new AtomicLong(0);

    private volatile boolean isRunning = false;
    private final ConcurrentHashMap<String, Long> lastTickTimestamp = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> processingLatencies = new ConcurrentHashMap<>();

    public ProcessingEngine(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.executorService = createOptimizedExecutorService();
        this.inputQueue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
        this.marketDataCache = new ConcurrentHashMap<>();
        initializeMetrics();
    }

    /**
     * Create an optimized executor service with appropriate thread pool configuration
     */
    private ExecutorService createOptimizedExecutorService() {
        return new ThreadPoolExecutor(
                THREAD_POOL_SIZE,
                THREAD_POOL_SIZE * 2,
                60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(QUEUE_CAPACITY * 2),
                new ThreadFactory() {
                    private final AtomicLong counter = new AtomicLong(0);
                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = new Thread(r, "FinPipeline-Worker-" + counter.incrementAndGet());
                        t.setDaemon(false);
                        t.setPriority(Thread.MAX_PRIORITY);
                        return t;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    /**
     * Initialize performance metrics
     */
    private void initializeMetrics() {
        meterRegistry.gauge("pipeline.ticks.processed", ticksProcessed);
        meterRegistry.gauge("pipeline.anomalies.detected", anomaliesDetected);
        meterRegistry.gauge("pipeline.processing.errors", processingErrors);
        meterRegistry.gauge("pipeline.last.processing.time.ms", lastProcessingTime);
        meterRegistry.gauge("pipeline.queue.size", inputQueue::size);
        meterRegistry.gauge("pipeline.cache.size", marketDataCache::size);
    }

    /**
     * Start the processing engine
     */
    public synchronized void start() {
        if (isRunning) {
            log.warn("Processing engine is already running");
            return;
        }
        
        isRunning = true;
        log.info("Starting processing engine with {} threads", THREAD_POOL_SIZE);
        
        // Start batch processor workers
        for (int i = 0; i < THREAD_POOL_SIZE; i++) {
            executorService.submit(this::processBatch);
        }
    }

    /**
     * Stop the processing engine
     */
    public synchronized void stop() {
        if (!isRunning) {
            return;
        }
        
        isRunning = false;
        log.info("Shutting down processing engine");
        
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
                log.warn("Executor service terminated forcefully");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executorService.shutdownNow();
        }
    }

    /**
     * Submit a stock tick for processing
     */
    public boolean submitTick(StockTick tick) {
        if (tick == null) {
            processingErrors.incrementAndGet();
            return false;
        }
        
        try {
            return inputQueue.offer(tick, 100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            processingErrors.incrementAndGet();
            return false;
        }
    }

    /**
     * Process ticks in batches for optimal throughput
     */
    private void processBatch() {
        List<StockTick> batch = new ArrayList<>(BATCH_SIZE);
        
        while (isRunning || !inputQueue.isEmpty()) {
            try {
                // Try to get first tick with timeout
                StockTick firstTick = inputQueue.poll(100, TimeUnit.MILLISECONDS);
                if (firstTick == null) {
                    continue;
                }

                batch.add(firstTick);
                
                // Drain up to BATCH_SIZE - 1 more ticks
                inputQueue.drainTo(batch, BATCH_SIZE - 1);

                // Process the entire batch
                long startTime = System.nanoTime();
                processBatchInternal(batch);
                long endTime = System.nanoTime();

                lastProcessingTime.set((endTime - startTime) / 1_000_000); // Convert to milliseconds
                batch.clear();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Error processing batch", e);
                processingErrors.incrementAndGet();
                batch.clear();
            }
        }
    }

    /**
     * Internal batch processing logic with data validation and caching
     */
    private void processBatchInternal(List<StockTick> batch) {
        for (StockTick tick : batch) {
            try {
                // Validate tick integrity
                if (!tick.isValid()) {
                    log.warn("Invalid tick received: {}", tick.getTicker());
                    processingErrors.incrementAndGet();
                    continue;
                }

                // Detect anomalies
                if (tick.hasAnomaly()) {
                    anomaliesDetected.incrementAndGet();
                    log.warn("Anomaly detected in ticker {}: price={}, previous={}", 
                            tick.getTicker(), tick.getPrice(), tick.getPreviousPrice());
                }

                // Check for duplicate or out-of-order data
                String ticker = tick.getTicker();
                Long lastTimestamp = lastTickTimestamp.get(ticker);
                if (lastTimestamp != null && tick.getTimestamp() <= lastTimestamp) {
                    log.warn("Out-of-order or duplicate tick for {}: current={}, last={}", 
                            ticker, tick.getTimestamp(), lastTimestamp);
                }

                // Update market data cache
                MarketData marketData = marketDataCache.computeIfAbsent(
                        ticker,
                        k -> MarketData.builder()
                                .ticker(k)
                                .totalVolume(0L)
                                .tickCount(0L)
                                .build()
                );

                marketData.updateWithTick(tick);
                lastTickTimestamp.put(ticker, tick.getTimestamp());

                // Validate data integrity after update
                if (!marketData.isDataIntegrityValid()) {
                    log.error("Data integrity violation detected for ticker {}", ticker);
                    anomaliesDetected.incrementAndGet();
                }

                ticksProcessed.incrementAndGet();

            } catch (Exception e) {
                log.error("Error processing individual tick", e);
                processingErrors.incrementAndGet();
            }
        }
    }

    /**
     * Get market data for a specific ticker
     */
    public MarketData getMarketData(String ticker) {
        return marketDataCache.get(ticker);
    }

    /**
     * Get all cached market data
     */
    public Map<String, MarketData> getAllMarketData() {
        return new ConcurrentHashMap<>(marketDataCache);
    }

    /**
     * Clear cache (useful for testing)
     */
    public void clearCache() {
        marketDataCache.clear();
        lastTickTimestamp.clear();
        processingLatencies.clear();
    }

    /**
     * Get engine statistics
     */
    public EngineStatistics getStatistics() {
        return EngineStatistics.builder()
                .ticksProcessed(ticksProcessed.get())
                .anomaliesDetected(anomaliesDetected.get())
                .processingErrors(processingErrors.get())
                .lastProcessingTimeMs(lastProcessingTime.get())
                .queueSize(inputQueue.size())
                .cacheSize(marketDataCache.size())
                .isRunning(isRunning)
                .build();
    }
}
