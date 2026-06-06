package com.financialpipeline.model;

import lombok.*;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents ticker metadata and statistics.
 * Immutable value object for ticker information following OOP principles.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
@EqualsAndHashCode(of = "ticker")
public class TickerMetadata {
    private String ticker;
    private String companyName;
    private String sector;
    private String industry;
    private BigDecimal marketCap;
    private String exchange;
    private String currency;
    private Boolean isActive;

    /**
     * Validate metadata completeness
     */
    public boolean isValidMetadata() {
        return Objects.nonNull(ticker) && !ticker.trim().isEmpty()
                && Objects.nonNull(exchange) && !exchange.trim().isEmpty()
                && Objects.nonNull(currency) && !currency.trim().isEmpty();
    }
}
