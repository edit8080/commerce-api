package com.beanbliss.common.annotation

import java.util.concurrent.TimeUnit

/**
 * Redisson 분산 락 어노테이션
 *
 * **목적:**
 * - AOP를 통해 메서드 실행 시 자동으로 분산 락 획득/해제
 * - 비즈니스 로직과 락 로직 분리 (관심사 분리)
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class DistributedLock(
    val key: String,
    val waitTime: Long = 5L,
    val leaseTime: Long = 3L,
    val timeUnit: TimeUnit = TimeUnit.SECONDS
)
