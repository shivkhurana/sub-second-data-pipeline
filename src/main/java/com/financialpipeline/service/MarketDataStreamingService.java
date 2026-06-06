package com.financialpipeline.service;

import com.financialpipeline.model.MarketData;
import com.financialpipeline.engine.ProcessingEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;

/**
 * Service for querying and streaming market data.
 * Provides real-time access to processed market data with various query capabilities.
 */
@Slf4j
@Service
public class MarketDataStreamingService {
    private final ProcessingEngine processingEngine;
    private final ConcurrentHashMap<String, List<MarketDataListener>> listeners;

    public interface MarketDataListener {
        void onMarketDataUpdate(MarketData marketData);
    }

    public MarketDataStreamingService(ProcessingEngine processingEngine) {
        this.processingEngine = processingEngine;
        this.listeners = new ConcurrentHashMap<>();
    }

    /**
     * Subscribe to updates for a specific ticker
     */
    public void subscribeToTicker(String ticker, MarketDataListener listener) {
        listeners.computeIfAbsent(ticker, k -> new CopyOnWriteArrayList<>())
                .add(listener);
        log.debug("Listener subscribed to ticker: {}", ticker);
    }

    /**
     * Unsubscribe from ticker updates
     */
    public void unsubscribeFromTicker(String ticker, MarketDataListener listener) {
        List<MarketDataListener> tickerListeners = listeners.get(ticker);
        if (tickerListeners != null) {
            tickerListeners.remove(listener);
        }
    }

    /**
     * Get current market data for a ticker
     */
    public MarketData getLatestMarketData(String ticker) {
        return processingEngine.getMarketData(ticker);
    }

    /**
     * Get market data for multiple tickers
     */
    public Map<String, MarketData> getLatestMarketDataBatch(List<String> tickers) {
        Map<String, MarketData> result = new HashMap<>();
        for (String ticker : tickers) {
            MarketData data = getLatestMarketData(ticker);
            if (data != null) {
                result.put(ticker, data);
            }
        }
        return result;
    }

    /**
     * Get all available market data
     */
    public Map<String, MarketData> getAllMarketData() {
        return processingEngine.getAllMarketData();
    }

    /**
     * Get market data sorted by specific criteria
     */
    public List<MarketData> getMarketDataSortedByPrice() {
        return processingEngine.getAllMarketData().values().stream()
                .sorted((a, b) -> {
                    if (a.getLastPrice() == null || b.getLastPrice() == null) {
                        return 0;
                    }
                    return b.getLastPrice().compareTo(a.getLastPrice());
                })
                .toList();
    }

    /**
     * Get market data sorted by volatility
     */
    public List<MarketData> getMarketDataSortedByVolatility() {
        return processingEngine.getAllMarketData().values().stream()
                .sorted((a, b) -> {
                    if (a.getPriceVolatility() == null || b.getPriceVolatility() == null) {
                        return 0;
                    }
                    return b.getPriceVolatility().compareTo(a.getPriceVolatility());
                })
                .toList();
    }

    /**
     * Get market data sorted by volume
     */
    public List<MarketData> getMarketDataSortedByVolume() {
        return processingEngine.getAllMarketData().values().stream()
                .sorted((a, b) -> {
                    Long volA = a.getTotalVolume() != null ? a.getTotalVolume() : 0L;
                    Long volB = b.getTotalVolume() != null ? b.getTotalVolume() : 0L;
                    return volB.compareTo(volA);
                })
                .toList();
    }

    /**
     * Notify all listeners for a ticker update
     */
    protected void notifyListeners(String ticker, MarketData marketData) {
        List<MarketDataListener> tickerListeners = listeners.get(ticker);
        if (tickerListeners != null) {
            for (MarketDataListener listener : tickerListeners) {
                try {
                    listener.onMarketDataUpdate(marketData);
                } catch (Exception e) {
                    log.error("Error notifying listener for ticker: {}", ticker, e);
                }
            }
        }
    }

    /**
     * Get market statistics
     */
    public MarketStatistics getMarketStatistics() {
        Map<String, MarketData> allData = processingEngine.getAllMarketData();
        
        if (allData.isEmpty()) {
            return MarketStatistics.builder().build();
        }

        double avgVolatility = allData.values().stream()
                .mapToDouble(md -> md.getPriceVolatility() != null ? md.getPriceVolatility().doubleValue() : 0)
                .average()
                .orElse(0);

        long totalVolume = allData.values().stream()
                .mapToLong(md -> md.getTotalVolume() != null ? md.getTotalVolume() : 0L)
                .sum();

        int dataQualityScore = calculateDataQualityScore(allData);

        return MarketStatistics.builder()
                .tickerCount(allData.size())
                .totalVolume(totalVolume)
                .averageVolatility(avgVolatility)
                .dataQualityScore(dataQualityScore)
                .build();
    }

    /**
     * Calculate overall data quality score (0-100)
     */
    private int calculateDataQualityScore(Map<String, MarketData> allData) {
        long validCount = allData.values().stream()
                .filter(MarketData::isDataIntegrityValid)
                .count();

        if (allData.isEmpty()) {
            return 100;
        }

        return (int) (validCount * 100 / allData.size());
    }
}
