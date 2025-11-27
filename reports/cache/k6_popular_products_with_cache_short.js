import http from 'k6/http';
import { check, sleep } from 'k6';
import { htmlReport } from "https://raw.githubusercontent.com/benc-uk/k6-reporter/main/dist/bundle.js";
import { textSummary } from "https://jslib.k6.io/k6-summary/0.0.1/index.js";

// 짧은 버전: 총 1분 30초
export let options = {
    stages: [
        { duration: '20s', target: 100 },  // 20초 동안 100명으로 증가
        { duration: '30s', target: 100 },  // 30초 동안 100명 유지
        { duration: '20s', target: 300 },  // 20초 동안 300명으로 증가
        { duration: '20s', target: 0 },    // 20초 동안 0명으로 감소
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

    sleep(0.5);
}

// HTML 리포트 생성
export function handleSummary(data) {
    return {
        "reports/popular_products_with_cache_report.html": htmlReport(data),
        stdout: textSummary(data, { indent: " ", enableColors: true }),
    };
}
