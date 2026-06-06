package com.financialpipeline.engine;

import lombok.*;

/**
 * Statistics and metrics from the processing engine
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class EngineStatistics {
    private long ticksProcessed;
    private long anomaliesDetected;
    private long processingErrors;
    private long lastProcessingTimeMs;
    private int queueSize;
    private int cacheSize;
    private boolean isRunning;
}
