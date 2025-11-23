@echo off
REM ============================================================================
REM Test Environment Setup Script
REM ============================================================================
REM Purpose:
REM   - Start Docker containers required for testing (MySQL, Redis)
REM   - Wait for services to be ready before running tests
REM
REM Usage:
REM   scripts\setup-test.bat
REM
REM Containers:
REM   - MySQL:  localhost:3307 (user: test, password: test, db: testdb)
REM   - Redis:  localhost:6380
REM ============================================================================

echo.
echo ============================================================================
echo   Starting Test Environment Containers
echo ============================================================================
echo.

REM Start Docker Compose services
echo [1/3] Starting MySQL and Redis containers...
docker-compose -f docker-compose.test.yml up -d

if errorlevel 1 (
    echo.
    echo [ERROR] Failed to start containers. Please check:
    echo   - Docker Desktop is running
    echo   - Ports 3307 and 6380 are available
    echo.
    exit /b 1
)

echo [2/3] Waiting for services to be ready...
timeout /t 5 /nobreak >nul

echo [3/3] Checking container status...
docker ps --filter "name=commerce-mysql-test" --filter "name=commerce-redis-test" --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

echo.
echo ============================================================================
echo   Test Environment Ready!
echo ============================================================================
echo   MySQL: localhost:3307 (test/test)
echo   Redis: localhost:6380
echo.
echo   Run tests: gradlew test
echo   Stop containers: scripts\teardown-test.bat
echo ============================================================================
echo.
