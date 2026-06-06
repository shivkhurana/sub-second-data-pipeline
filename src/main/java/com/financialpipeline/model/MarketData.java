package com.financialpipeline.model;

import lombok.*;

import java.math.BigDecimal;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * Aggregated market data for a single ticker.
 * Maintains statistics and rolling window of recent ticks.
 * Thread-safe when using proper synchronization mechanisms.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class MarketData {
    private String ticker;
    private BigDecimal lastPrice;
    private BigDecimal openPrice;
    private BigDecimal highPrice;
    private BigDecimal lowPrice;
    private BigDecimal closePrice;
    
    private Long totalVolume;
    private Long tickCount;
    
    private Long lastUpdateTime;
    
    @Builder.Default
    private LinkedList<StockTick> recentTicks = new LinkedList<>();
    
    @Builder.Default
    private Integer windowSize = 100; // Keep last 100 ticks for analysis
    
    private BigDecimal avgPrice;
    private BigDecimal priceStdDev;
    private BigDecimal vwap; // Volume Weighted Average Price

    /**
     * Update market data with new tick
     */
    public synchronized void updateWithTick(StockTick tick) {
        Objects.requireNonNull(tick, "StockTick cannot be null");
        
        if (!tick.getTicker().equals(ticker)) {
            throw new IllegalArgumentException("Ticker mismatch: expected " + ticker + " but got " + tick.getTicker());
        }

        // Update OHLC
        if (openPrice == null) {
            openPrice = tick.getPrice();
        }
        lastPrice = tick.getPrice();
        
        if (highPrice == null || tick.getPrice().compareTo(highPrice) > 0) {
            highPrice = tick.getPrice();
        }
        
        if (lowPrice == null || tick.getPrice().compareTo(lowPrice) < 0) {
            lowPrice = tick.getPrice();
        }
        
        closePrice = tick.getPrice();

        // Update volume
        if (tick.getVolume() != null) {
            totalVolume = (totalVolume == null ? 0L : totalVolume) + tick.getVolume();
        }

        tickCount = (tickCount == null ? 0L : tickCount) + 1;
        lastUpdateTime = System.currentTimeMillis();

        // Add to rolling window
        recentTicks.addLast(tick);
        if (recentTicks.size() > windowSize) {
            recentTicks.removeFirst();
        }

        // Recalculate aggregates
        recalculateAggregates();
    }

    /**
     * Recalculate statistical aggregates
     */
    private void recalculateAggregates() {
        if (recentTicks.isEmpty()) {
            return;
        }

        // Calculate average price
        BigDecimal sum = BigDecimal.ZERO;
        Long totalVol = 0L;
        
        for (StockTick tick : recentTicks) {
            sum = sum.add(tick.getPrice());
            if (tick.getVolume() != null) {
                totalVol += tick.getVolume();
            }
        }

        avgPrice = sum.divide(BigDecimal.valueOf(recentTicks.size()), 2, java.math.RoundingMode.HALF_UP);

        // Calculate VWAP (Volume Weighted Average Price)
        calculateVWAP(totalVol);

        // Calculate standard deviation
        calculatePriceStdDev();
    }

    /**
     * Calculate Volume Weighted Average Price
     */
    private void calculateVWAP(Long totalVolume) {
        if (totalVolume == null || totalVolume == 0) {
            vwap = avgPrice;
            return;
        }

        BigDecimal numerator = BigDecimal.ZERO;
        for (StockTick tick : recentTicks) {
            if (tick.getVolume() != null && tick.getVolume() > 0) {
                numerator = numerator.add(tick.getPrice().multiply(BigDecimal.valueOf(tick.getVolume())));
            }
        }

        vwap = numerator.divide(BigDecimal.valueOf(totalVolume), 2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Calculate price standard deviation
     */
    private void calculatePriceStdDev() {
        if (recentTicks.size() < 2 || avgPrice == null) {
            priceStdDev = BigDecimal.ZERO;
            return;
        }

        BigDecimal sumOfSquares = BigDecimal.ZERO;
        for (StockTick tick : recentTicks) {
            BigDecimal diff = tick.getPrice().subtract(avgPrice);
            sumOfSquares = sumOfSquares.add(diff.multiply(diff));
        }

        BigDecimal variance = sumOfSquares.divide(BigDecimal.valueOf(recentTicks.size() - 1), 4, java.math.RoundingMode.HALF_UP);
        priceStdDev = new BigDecimal(Math.sqrt(variance.doubleValue()));
    }

    /**
     * Validate market data integrity
     */
    public boolean isDataIntegrityValid() {
        if (lastPrice == null || openPrice == null) {
            return false;
        }

        // High price must be >= Low price
        if (highPrice != null && lowPrice != null && highPrice.compareTo(lowPrice) < 0) {
            return false;
        }

        // All prices must be positive
        if (lastPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        if (avgPrice != null && avgPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        return true;
    }

    /**
     * Get price volatility as percentage
     */
    public BigDecimal getPriceVolatility() {
        if (avgPrice == null || avgPrice.compareTo(BigDecimal.ZERO) == 0 || priceStdDev == null) {
            return BigDecimal.ZERO;
        }
        return priceStdDev.divide(avgPrice, 4, java.math.RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
    }
}
