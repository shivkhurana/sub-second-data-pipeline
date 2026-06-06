package com.financialpipeline.repository;

import com.financialpipeline.model.StockTick;
import com.financialpipeline.model.MarketData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for StockTickRepository
 */
@DataJpaTest
@DisplayName("StockTickRepository Tests")
public class StockTickRepositoryTest {

    @Autowired
    private StockTickRepository repository;

    private StockTick testTick;

    @BeforeEach
    void setUp() {
        testTick = StockTick.builder()
                .ticker("AAPL")
                .price(new BigDecimal("150.25"))
                .previousPrice(new BigDecimal("149.50"))
                .volume(1000000L)
                .timestamp(System.currentTimeMillis())
                .bid(new BigDecimal("150.20"))
                .ask(new BigDecimal("150.30"))
                .bidSize(5000L)
                .askSize(5000L)
                .exchange("NASDAQ")
                .currency("USD")
                .build();
    }

    @Test
    @DisplayName("Should save and retrieve stock tick")
    void testSaveAndRetrieve() {
        StockTick saved = repository.save(testTick);
        
        assertNotNull(saved.getId());
        
        StockTick retrieved = repository.findById(saved.getId()).orElse(null);
        assertNotNull(retrieved);
        assertEquals("AAPL", retrieved.getTicker());
        assertEquals(new BigDecimal("150.25"), retrieved.getPrice());
    }

    @Test
    @DisplayName("Should find ticks by ticker")
    void testFindByTicker() {
        repository.save(testTick);
        
        List<StockTick> ticks = repository.findByTicker("AAPL");
        
        assertTrue(ticks.size() > 0);
        ticks.forEach(tick -> assertEquals("AAPL", tick.getTicker()));
    }

    @Test
    @DisplayName("Should return empty list for non-existent ticker")
    void testFindByTickerNotFound() {
        List<StockTick> ticks = repository.findByTicker("NONEXISTENT");
        
        assertTrue(ticks.isEmpty());
    }

    @Test
    @DisplayName("Should order ticks by timestamp descending")
    void testFindByTickerOrderedByTimestamp() {
        long baseTime = System.currentTimeMillis();
        
        StockTick tick1 = testTick.toBuilder().timestamp(baseTime).build();
        StockTick tick2 = testTick.toBuilder().timestamp(baseTime + 1000).build();
        StockTick tick3 = testTick.toBuilder().timestamp(baseTime + 2000).build();

        repository.save(tick1);
        repository.save(tick2);
        repository.save(tick3);

        List<StockTick> ticks = repository.findByTickerOrderByTimestampDesc("AAPL");

        assertEquals(3, ticks.size());
        // Should be in descending order
        for (int i = 0; i < ticks.size() - 1; i++) {
            assertTrue(ticks.get(i).getTimestamp() >= ticks.get(i + 1).getTimestamp());
        }
    }

    @Test
    @DisplayName("Should find ticks by multiple tickers")
    void testFindAllByTickersIn() {
        StockTick aaplTick = testTick.toBuilder().ticker("AAPL").build();
        StockTick msftTick = testTick.toBuilder().ticker("MSFT").build();
        StockTick googlTick = testTick.toBuilder().ticker("GOOGL").build();

        repository.save(aaplTick);
        repository.save(msftTick);
        repository.save(googlTick);

        List<StockTick> ticks = repository.findAllByTickerIn(List.of("AAPL", "MSFT"));

        assertEquals(2, ticks.size());
        long uniqueTickers = ticks.stream()
                .map(StockTick::getTicker)
                .distinct()
                .count();
        assertEquals(2, uniqueTickers);
    }
}
