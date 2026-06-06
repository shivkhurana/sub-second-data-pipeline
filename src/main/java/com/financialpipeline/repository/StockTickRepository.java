package com.financialpipeline.repository;

import com.financialpipeline.model.StockTick;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for StockTick persistence
 */
@Repository
public interface StockTickRepository extends JpaRepository<StockTick, Long> {
    List<StockTick> findByTicker(String ticker);
    List<StockTick> findByTickerOrderByTimestampDesc(String ticker);
    List<StockTick> findAllByTickerIn(List<String> tickers);
}
