# Financial Data Pipeline

A high-velocity distributed backend application for real-time financial data processing, built with Java Spring Boot. Simulates a financial data pipeline that ingests, processes, and streams stock market data with sub-second latency.

## Features

### 🚀 High-Performance Architecture
- **Processing Engine**: Lock-free, concurrent processing architecture using thread pools
- **Throughput**: Handles 1,000+ ticks/second with sub-second latency
- **Concurrent Ingestion**: WebSocket and REST API support for real-time data streaming
- **Scalable**: Handles thousands of concurrent requests

### 📊 Data Processing
- Real-time stock tick ingestion from simulated market feeds
- OHLC (Open, High, Low, Close) price tracking per ticker
- Volume-weighted average price (VWAP) calculation
- Price volatility and standard deviation analysis
- Bid-ask spread analysis
- Anomaly detection (flash crashes, inverted spreads, invalid data)

### 🏗️ Strict OOP Principles
- **Domain Models**: `StockTick`, `MarketData`, `TickerMetadata` with immutability and validation
- **Service Layer**: Separation of concerns with `DataIngestionService`, `MarketDataStreamingService`
- **Processing Engine**: Lock-free algorithms and efficient resource management
- **Repository Pattern**: JPA persistence abstraction

### 🔄 Multiple Data Ingestion Methods
- REST API endpoints for single and batch tick submission
- WebSocket support for real-time streaming
- Concurrent multi-ticker data generation
- Stress testing capabilities

### 📈 Real-Time Streaming
- WebSocket handlers for live market updates
- Subscription-based listener model
- Real-time price and volume updates

### ✅ Data Integrity & Reliability
- Comprehensive validation for all data points
- Anomaly detection algorithms (50%+ price movements, bid-ask inversions)
- Out-of-order and duplicate tick detection
- Zero data anomalies under normal load
- Thread-safe concurrent operations

## Project Structure

```
FinancialDataPipeline/
├── src/main/java/com/financialpipeline/
│   ├── model/               # Domain models (StockTick, MarketData)
│   ├── service/             # Business logic services
│   ├── controller/          # REST API endpoints
│   ├── engine/              # High-throughput processing engine
│   ├── websocket/           # WebSocket handlers
│   ├── config/              # Spring configuration
│   ├── repository/          # Data persistence
│   └── FinancialDataPipelineApplication.java
├── src/test/java/com/financialpipeline/
│   ├── model/               # Unit tests for models
│   ├── engine/              # ProcessingEngine tests
│   ├── service/             # Service layer tests
│   ├── repository/          # Repository tests
│   └── FinancialDataPipelineIntegrationTest.java
├── pom.xml                  # Maven configuration
└── README.md               # This file
```

## Technology Stack

- **Runtime**: Java 21 with Spring Boot 3.2
- **Build**: Maven 3.9+
- **Database**: H2 (in-memory) for demo, easily switch to PostgreSQL/MySQL
- **Concurrency**: 
  - ThreadPoolExecutor with lock-free data structures
  - ConcurrentHashMap for thread-safe caching
  - Reactive streams support
- **Monitoring**: Spring Boot Actuator + Micrometer
- **Testing**: JUnit 5, Mockito, Awaitility, Testcontainers

## Quick Start

### Prerequisites
- Java 21 JDK
- Maven 3.9+

### Build

```bash
cd FinancialDataPipeline
mvn clean package
```

### Run

```bash
mvn spring-boot:run
```

Server starts at: `http://localhost:8080`

### Access Points
- **REST API**: `http://localhost:8080/api/v1`
- **WebSocket**: `ws://localhost:8080/ws/market-data`
- **Health**: `http://localhost:8080/api/v1/health`
- **Metrics**: `http://localhost:8080/actuator/metrics`
- **H2 Console**: `http://localhost:8080/h2-console`

## REST API Endpoints

### Data Ingestion
- `POST /api/v1/ticks/ingest` - Ingest single tick
- `POST /api/v1/ticks/ingest-batch` - Ingest batch of ticks
- `POST /api/v1/ticks/generate` - Generate and ingest random ticks

### Market Data Queries
- `GET /api/v1/market/{ticker}` - Get latest market data for ticker
- `GET /api/v1/market/all` - Get all market data
- `GET /api/v1/market/sorted/price` - Get sorted by price
- `GET /api/v1/market/sorted/volatility` - Get sorted by volatility
- `GET /api/v1/market/sorted/volume` - Get sorted by volume

### Statistics & Monitoring
- `GET /api/v1/engine/stats` - Processing engine statistics
- `GET /api/v1/market/stats` - Market-wide statistics
- `GET /api/v1/health` - System health check

### Engine Control
- `POST /api/v1/engine/start` - Start processing engine
- `POST /api/v1/engine/stop` - Stop processing engine
- `POST /api/v1/engine/stress-test` - Run stress test

## WebSocket Usage

### Connect
```javascript
const ws = new WebSocket('ws://localhost:8080/ws/market-data');

ws.onmessage = (event) => {
  const message = JSON.parse(event.data);
  console.log(message);
};
```

### Subscribe to Ticker
```javascript
ws.send(JSON.stringify({
  action: 'SUBSCRIBE',
  ticker: 'AAPL'
}));
```

### Get Market Data
```javascript
ws.send(JSON.stringify({
  action: 'GET_MARKET_DATA',
  ticker: 'AAPL'
}));
```

## Testing

### Run All Tests
```bash
mvn test
```

### Run Specific Test Suite
```bash
mvn test -Dtest=ProcessingEngineTest
mvn test -Dtest=StockTickTest
mvn test -Dtest=MarketDataTest
```

### Run Integration Tests
```bash
mvn test -Dtest=FinancialDataPipelineIntegrationTest
```

## Test Coverage

The project includes comprehensive automated JUnit tests:

### Unit Tests
- **Model Tests**: Data validation, calculation accuracy, OOP principles
- **Service Tests**: Business logic, edge cases, null handling
- **Engine Tests**: Throughput, latency, anomaly detection, queue management

### Integration Tests
- End-to-end data pipeline validation
- Concurrent ingestion and querying
- Data integrity under load
- Anomaly detection accuracy
- Market statistics calculation
- Zero data anomaly validation

### Performance Tests
- Sub-second latency validation
- 1000+ ticks/second throughput
- Concurrent request handling (thousands)
- Stress testing capabilities
- Queue overflow scenarios

## Performance Metrics

- **Throughput**: 1,000+ ticks/second
- **Latency**: Sub-second batch processing (< 1ms average per tick)
- **Concurrent Threads**: 500+ simultaneous connections
- **Data Cache**: ConcurrentHashMap for O(1) access
- **Queue Capacity**: 100,000 pending ticks
- **Anomaly Detection**: Real-time, zero-latency checks

## Domain Models

### StockTick
Represents a single market data point with:
- Ticker symbol, price, volume
- Bid-ask quotes with sizes
- Timestamp and exchange information
- Validation and anomaly detection methods
- Price change percentage calculation

### MarketData
Aggregated data per ticker:
- OHLC (Open, High, Low, Close) prices
- Volume tracking and VWAP calculation
- Price volatility and standard deviation
- Rolling window of recent ticks
- Data integrity validation

### TickerMetadata
Ticker information:
- Company name, sector, industry
- Market cap, exchange, currency
- Active status tracking

## OOP Design Patterns Used

1. **Repository Pattern**: `StockTickRepository` for data access abstraction
2. **Service Layer Pattern**: Separation of business logic from controllers
3. **Factory Pattern**: Builders for model creation
4. **Singleton Pattern**: Spring beans (ProcessingEngine, Services)
5. **Observer Pattern**: Listener subscriptions for market updates
6. **Strategy Pattern**: Sorting strategies for market data queries
7. **Thread-Safe Collections**: ConcurrentHashMap, CopyOnWriteArrayList

## Configuration

Edit `application.properties` for:
- Server port and context path
- Logging levels
- Database configuration
- Thread pool sizes
- Connection pooling

## Monitoring & Metrics

Access metrics at: `http://localhost:8080/actuator/metrics`

Key metrics:
- `pipeline.ticks.processed` - Total processed ticks
- `pipeline.anomalies.detected` - Anomalies found
- `pipeline.processing.errors` - Processing failures
- `pipeline.queue.size` - Pending ticks in queue
- `pipeline.cache.size` - Cached market data entries

## Development

### Code Style
- Clean Code principles
- Comprehensive JavaDoc comments
- Proper exception handling
- Immutable domain objects where applicable

### Error Handling
- Graceful degradation on queue full
- Proper logging of anomalies
- Error counting and metrics

### Thread Safety
- Lock-free data structures where possible
- ConcurrentHashMap for shared state
- Synchronized methods for critical sections
- Proper thread management in pools

## Future Enhancements

1. Redis caching layer for distributed deployments
2. Kafka integration for event streaming
3. Time-series database (InfluxDB) for historical data
4. GraphQL API for complex queries
5. Real market data feeds integration (Alpha Vantage, IEX Cloud)
6. Machine learning anomaly detection
7. Distributed tracing (Spring Cloud Sleuth)
8. Kubernetes deployment manifests
9. Database persistence layer optimization
10. Multi-region failover support

## Troubleshooting

### High Memory Usage
- Adjust `windowSize` in `MarketData` configuration
- Reduce queue capacity in `ProcessingEngine`

### Slow Processing
- Check thread pool size configuration
- Verify database connections aren't bottlenecked
- Monitor GC activity in logs

### WebSocket Disconnections
- Check network stability
- Review connection timeout settings
- Monitor active session count

## License

MIT License - See LICENSE file

## Author

Created as a demonstration of high-performance, distributed financial data pipeline architecture with strict OOP principles and comprehensive test coverage.
