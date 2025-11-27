@echo off
REM ============================================================================
REM Test Environment Teardown Script
REM ============================================================================
REM Purpose:
REM   - Stop and remove Docker containers used for testing
REM   - Optionally remove volumes to reset test data
REM
REM Usage:
REM   scripts\teardown-test.bat           (stop containers, keep data)
REM   scripts\teardown-test.bat --volumes (stop containers, remove all data)
REM
REM Containers:
REM   - commerce-mysql-test
REM   - commerce-redis-test
REM ============================================================================

echo.
echo ============================================================================
echo   Stopping Test Environment Containers
echo ============================================================================
echo.

if "%1"=="--volumes" (
    echo [INFO] Removing containers AND volumes (data will be lost)
    docker-compose -f docker-compose.test.yml down -v

    if errorlevel 1 (
        echo.
        echo [ERROR] Failed to stop containers and remove volumes.
        echo.
        exit /b 1
    )

    echo.
    echo ============================================================================
    echo   Containers and volumes removed successfully!
    echo ============================================================================
    echo   All test data has been deleted.
    echo   Next run will start with a fresh database.
    echo ============================================================================
    echo.
) else (
    echo [INFO] Removing containers only (data will be preserved)
    docker-compose -f docker-compose.test.yml down

    if errorlevel 1 (
        echo.
        echo [ERROR] Failed to stop containers.
        echo.
        exit /b 1
    )

    echo.
    echo ============================================================================
    echo   Containers stopped successfully!
    echo ============================================================================
    echo   Data volumes preserved for next run.
    echo   To remove all data: scripts\teardown-test.bat --volumes
    echo ============================================================================
    echo.
)
