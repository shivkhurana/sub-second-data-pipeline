package com.financialpipeline.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a single stock market data point (tick).
 * Models a real-time stock quote with pricing and volume information.
 * Immutable value object following OOP principles.
 */
@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class StockTick implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ticker;
    private BigDecimal price;
    private BigDecimal previousPrice;
    private Long volume;
    private Long timestamp; // Unix timestamp in milliseconds

    private BigDecimal bid;
    private BigDecimal ask;
    private Long bidSize;
    private Long askSize;

    private String exchange;
    private String currency;

    @Builder.Default
    private Long ingestedAt = System.currentTimeMillis();

    @Builder.Default
    private Long processedAt = 0L;

    /**
     * Calculate price change percentage
     */
    public BigDecimal calculatePriceChangePercent() {
        if (previousPrice == null || previousPrice.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return price.subtract(previousPrice)
                .divide(previousPrice, 4, java.math.RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
    }

    /**
     * Calculate mid price between bid and ask
     */
    public BigDecimal calculateMidPrice() {
        if (bid == null || ask == null) {
            return price;
        }
        return bid.add(ask).divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Calculate spread between ask and bid
     */
    public BigDecimal calculateSpread() {
        if (bid == null || ask == null) {
            return BigDecimal.ZERO;
        }
        return ask.subtract(bid);
    }

    /**
     * Validate data integrity
     */
    public boolean isValid() {
        return ticker != null && !ticker.trim().isEmpty()
                && price != null && price.compareTo(BigDecimal.ZERO) > 0
                && timestamp > 0
                && bid != null && ask != null
                && bid.compareTo(BigDecimal.ZERO) > 0
                && ask.compareTo(BigDecimal.ZERO) > 0
                && bid.compareTo(ask) <= 0; // Bid must be <= Ask
    }

    /**
     * Check if data is anomalous
     */
    public boolean hasAnomaly() {
        if (!isValid()) return true;
        
        // Check for unrealistic price movements (e.g., > 50% in single tick)
        if (previousPrice != null && previousPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal changePercent = calculatePriceChangePercent().abs();
            if (changePercent.compareTo(BigDecimal.valueOf(50)) > 0) {
                return true; // Potential flash crash or data error
            }
        }

        // Check for inverted bid-ask spread
        if (bid.compareTo(ask) > 0) {
            return true;
        }

        // Check for zero volume anomalies (optional, depends on business rules)
        if (volume != null && volume < 0) {
            return true;
        }

        return false;
    }
}
