# Setup Guide

## Environment Requirements

- **Java**: Version 21 or higher (LTS release)
- **Maven**: Version 3.9.0 or higher
- **Operating System**: Windows, macOS, or Linux

## Installation Steps

### 1. Verify Java Installation

```bash
java -version
# Should output Java 21.x.x
```

If Java is not installed, download from https://www.oracle.com/java/technologies/downloads/

### 2. Verify Maven Installation

```bash
mvn -version
# Should output Maven 3.9.0 or higher
```

If Maven is not installed, download from https://maven.apache.org/download.cgi

### 3. Clone/Extract Project

```bash
cd FinancialDataPipeline
```

### 4. Build the Project

```bash
mvn clean compile
```

This downloads all dependencies and compiles the source code.

### 5. Run Tests

```bash
mvn test
```

This runs the full test suite to verify the installation.

### 6. Package the Application

```bash
mvn package
```

This creates a JAR file: `target/financial-data-pipeline-1.0.0-RELEASE.jar`

### 7. Run the Application

```bash
mvn spring-boot:run
```

Or run the packaged JAR:

```bash
java -jar target/financial-data-pipeline-1.0.0-RELEASE.jar
```

## Verify Installation

Once the application starts, verify it's running:

```bash
# In another terminal
curl http://localhost:8080/api/v1/health

# Expected response:
# {
#   "status": "UP",
#   "engine_running": true,
#   "ticks_processed": 0,
#   "queue_size": 0
# }
```

## IDE Setup (IntelliJ IDEA / VS Code)

### IntelliJ IDEA
1. File → Open → Select FinancialDataPipeline directory
2. IntelliJ will detect Maven project automatically
3. Right-click on pom.xml → Run Maven → Install
4. Right-click on FinancialDataPipelineApplication.java → Run

### VS Code
1. Open FinancialDataPipeline folder
2. Install Extension Pack for Java
3. Open terminal → `mvn spring-boot:run`

## Common Issues & Solutions

### Issue: Maven not found
**Solution**: Add Maven bin folder to PATH environment variable

### Issue: Java version mismatch
**Solution**: Ensure Java 21 is in PATH
```bash
java -version
# If wrong version, update JAVA_HOME environment variable
```

### Issue: Port 8080 already in use
**Solution**: Change server port in application.properties
```properties
server.port=8081
```

### Issue: Build failures
**Solution**: 
```bash
mvn clean install -U
# -U forces update of dependencies
```

## Next Steps

1. Read [README.md](./README.md) for API documentation
2. Try test endpoints:
   ```bash
   curl -X POST http://localhost:8080/api/v1/ticks/generate?count=100
   curl http://localhost:8080/api/v1/market/all
   ```
3. Run the integration test:
   ```bash
   mvn test -Dtest=FinancialDataPipelineIntegrationTest
   ```
4. Test WebSocket connection (see README for client examples)

## Running Specific Tests

```bash
# All tests
mvn test

# Specific test class
mvn test -Dtest=ProcessingEngineTest

# Specific test method
mvn test -Dtest=ProcessingEngineTest#testHighThroughput

# Tests matching pattern
mvn test -Dtest=*ServiceTest
```

## Performance Tuning

Edit `application.properties`:

```properties
# Increase thread pool for high throughput
server.tomcat.threads.max=1000
server.tomcat.accept-count=500

# Increase database connection pool
spring.datasource.hikari.maximum-pool-size=50
```

## Logs Location

Logs are output to console by default. To enable file logging:

```properties
# In application.properties
logging.file.name=logs/app.log
logging.file.max-size=10MB
logging.file.max-history=30
```

## Database

By default, H2 in-memory database is used. To switch to PostgreSQL:

1. Add PostgreSQL driver to pom.xml
2. Update application.properties:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/financialdb
spring.datasource.username=postgres
spring.datasource.password=your_password
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
```

## Documentation

- [README.md](./README.md) - Full API and feature documentation
- [Code comments](./src/main/java) - Inline documentation
- Test files - Example usage patterns
