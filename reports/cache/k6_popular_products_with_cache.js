import http from 'k6/http';
import { check, sleep } from 'k6';
import { htmlReport } from "https://raw.githubusercontent.com/benc-uk/k6-reporter/main/dist/bundle.js";
import { textSummary } from "https://jslib.k6.io/k6-summary/0.0.1/index.js";

// 테스트 시나리오: Redis 캐시가 적용된 인기 상품 조회 성능 테스트
export let options = {
    stages: [
        { duration: '30s', target: 100 },  // 30초 동안 100명의 가상 사용자로 증가
        { duration: '1m', target: 100 },   // 1분 동안 100명 유지
        { duration: '30s', target: 200 },  // 30초 동안 200명으로 증가
        { duration: '1m', target: 200 },   // 1분 동안 200명 유지
        { duration: '30s', target: 500 },  // 30초 동안 500명으로 증가
        { duration: '1m', target: 500 },   // 1분 동안 500명 유지
        { duration: '30s', target: 0 },    // 30초 동안 0명으로 감소
    ],
    thresholds: {
        'http_req_duration': ['p(95)<500'],  // 95% 요청이 500ms 이내 (캐시 적용 시 빠름)
        'http_req_failed': ['rate<0.01'],    // 실패율 1% 미만
    },
};

// 테스트 파라미터 변형
const periods = [7, 14, 30];
const limits = [5, 10, 20];

export default function () {
    // 랜덤으로 period와 limit 선택
    const period = periods[Math.floor(Math.random() * periods.length)];
    const limit = limits[Math.floor(Math.random() * limits.length)];

    const res = http.get(
        `http://localhost:8080/api/products/popular?period=${period}&limit=${limit}`,
        {
            timeout: '5s'
        }
    );

    check(res, {
        '[인기상품 조회 - 캐시적용] 상태 200': (r) => r.status === 200,
        '[인기상품 조회 - 캐시적용] products 배열 존재': (r) => {
            if (r.status !== 200) return false;
            const data = r.json();
            return data && data.data && Array.isArray(data.data.products);
        },
        '[인기상품 조회 - 캐시적용] 응답시간 < 500ms': (r) => r.timings.duration < 500,
    });

    sleep(0.5); // 짧은 대기 시간 (읽기 작업이므로)
}

// HTML 리포트 생성
export function handleSummary(data) {
    return {
        "reports/popular_products_with_cache_report.html": htmlReport(data),
        stdout: textSummary(data, { indent: " ", enableColors: true }),
    };
}
