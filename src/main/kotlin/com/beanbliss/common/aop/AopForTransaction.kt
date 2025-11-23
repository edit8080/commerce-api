package com.beanbliss.common.aop

import org.aspectj.lang.ProceedingJoinPoint
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * 트랜잭션 AOP 헬퍼
 *
 * **목적:**
 * - DistributedLockAspect 내부에서 트랜잭션을 보장하기 위한 헬퍼 컴포넌트
 * - 분산 락 → 트랜잭션 순서를 명시적으로 보장
 */
@Component
class AopForTransaction {
    @Transactional
    fun proceed(joinPoint: ProceedingJoinPoint): Any? {
        return joinPoint.proceed()
    }
}
