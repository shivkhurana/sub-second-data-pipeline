package com.financialpipeline.service;

import lombok.*;

/**
 * Market-wide statistics and metrics
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class MarketStatistics {
    private int tickerCount;
    private long totalVolume;
    private double averageVolatility;
    private int dataQualityScore;
}
