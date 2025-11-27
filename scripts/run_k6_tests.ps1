# K6 성능 테스트 실행 스크립트
#
# 이 스크립트는 다음 테스트를 순차적으로 실행합니다:
# 1. 인기상품 조회 - 캐시 적용
# 2. 인기상품 조회 - 캐시 없음 (캐시 비활성화 필요)

# 작업 디렉토리를 프로젝트 루트로 변경
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "K6 성능 테스트 실행 스크립트 - 인기상품 조회" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# reports 디렉토리 생성
if (-not (Test-Path "reports")) {
    New-Item -ItemType Directory -Path "reports" | Out-Null
    Write-Host "[INFO] reports 디렉토리 생성 완료" -ForegroundColor Green
}

# 테스트 실행 함수
function Run-K6Test {
    param(
        [string]$TestName,
        [string]$ScriptPath,
        [string]$Description,
        [bool]$RequiresCodeChange = $false,
        [string]$CodeChangeInstructions = ""
    )

    Write-Host ""
    Write-Host "========================================" -ForegroundColor Yellow
    Write-Host "테스트: $TestName" -ForegroundColor Yellow
    Write-Host "설명: $Description" -ForegroundColor Yellow
    Write-Host "========================================" -ForegroundColor Yellow

    if ($RequiresCodeChange) {
        Write-Host ""
        Write-Host "[주의] 이 테스트는 코드 수정이 필요합니다:" -ForegroundColor Red
        Write-Host $CodeChangeInstructions -ForegroundColor Yellow
        Write-Host ""
        $response = Read-Host "코드 수정을 완료하고 애플리케이션을 재시작했습니까? (y/n)"

        if ($response -ne "y") {
            Write-Host "[건너뛰기] $TestName 테스트를 건너뜁니다." -ForegroundColor Yellow
            return
        }
    }

    Write-Host ""
    Write-Host "[실행] k6 run $ScriptPath" -ForegroundColor Green
    k6 run $ScriptPath

    if ($LASTEXITCODE -eq 0) {
        Write-Host ""
        Write-Host "[완료] $TestName 테스트 완료" -ForegroundColor Green
    } else {
        Write-Host ""
        Write-Host "[오류] $TestName 테스트 실패 (Exit Code: $LASTEXITCODE)" -ForegroundColor Red
    }
}

# 메인 테스트 실행
Write-Host "[1/2] 인기상품 조회 테스트 - 캐시 적용" -ForegroundColor Cyan
Run-K6Test `
    -TestName "인기상품 조회 - 캐시 적용" `
    -ScriptPath "k6_popular_products_with_cache.js" `
    -Description "Redis 캐시(@Cacheable)가 적용된 인기상품 조회 API 성능 테스트" `
    -RequiresCodeChange $true `
    -CodeChangeInstructions @"
1. 브랜치 전환: git checkout improvement.apply-redis-for-lock-and-cache
   (분산락과 캐시가 모두 적용된 브랜치로 복귀)
2. 애플리케이션 재시작: ./gradlew bootRun
"@

Write-Host ""
Write-Host "다음 테스트로 진행하려면 Enter를 누르세요..."
Read-Host

Write-Host "[2/2] 인기상품 조회 테스트 - 캐시 없음" -ForegroundColor Cyan
Run-K6Test `
    -TestName "인기상품 조회 - 캐시 없음" `
    -ScriptPath "k6_popular_products_without_cache.js" `
    -Description "캐시 없이 인기상품 조회 API 성능 테스트" `
    -RequiresCodeChange $true `
    -CodeChangeInstructions @"
1. src/main/kotlin/com/beanbliss/domain/product/usecase/GetPopularProductsUseCase.kt 파일 열기
2. Line 60: @Cacheable(value = ["popularProducts"], key = "#period + '_' + #limit") 주석 처리
   // @Cacheable(value = ["popularProducts"], key = "#period + '_' + #limit")
3. 애플리케이션 재시작: ./gradlew bootRun
"@

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "모든 테스트 완료!" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "생성된 HTML 리포트:" -ForegroundColor Green
Write-Host "  1. reports/popular_products_with_cache_report.html" -ForegroundColor White
Write-Host "  2. reports/popular_products_without_cache_report.html" -ForegroundColor White
Write-Host ""
Write-Host "[참고] 테스트 완료 후 다음 작업을 수행하세요:" -ForegroundColor Yellow
Write-Host "  1. GetPopularProductsUseCase의 @Cacheable 주석 해제" -ForegroundColor White
Write-Host "  2. git checkout improvement.apply-redis-for-lock-and-cache" -ForegroundColor White
Write-Host "  3. ./gradlew bootRun (애플리케이션 재시작)" -ForegroundColor White
