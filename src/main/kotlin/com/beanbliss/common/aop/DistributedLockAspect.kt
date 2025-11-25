package com.beanbliss.common.aop

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.common.util.CustomSpringELParser
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.reflect.MethodSignature
import org.redisson.api.RedissonClient
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

/**
 * 분산 락 AOP
 *
 * **목적:**
 * - @DistributedLock 어노테이션이 붙은 메서드에 자동으로 분산 락 적용
 * - 락 로직과 비즈니스 로직 분리 (관심사 분리)
 * - SpEL(Spring Expression Language)로 동적 락 키 생성
 * - 트랜잭션 순서 보장: 락 획득 → 트랜잭션 시작 → 로직 실행 → 트랜잭션 커밋 → 락 해제
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class DistributedLockAspect(
    private val redissonClient: RedissonClient
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Around("@annotation(com.beanbliss.common.annotation.DistributedLock)")
    fun aroundDistributedLock(joinPoint: ProceedingJoinPoint): Any? {
        val signature = joinPoint.signature as MethodSignature
        val method = signature.method
        val distributedLock = method.getAnnotation(DistributedLock::class.java)
        val parameterNames = signature.parameterNames
        val args = joinPoint.args

        // 1. SpEL 표현식으로 lockKey 동적 생성
        val lockKey = CustomSpringELParser.getDynamicValue(
            parameterNames = parameterNames,
            args = args,
            key = distributedLock.key
        )

        logger.debug("Attempting to acquire distributed lock: {}", lockKey)

        // 2. Redisson Lock 객체 생성
        val lock = redissonClient.getLock(lockKey)

        try {
            // 3. 락 획득 시도
            val isLocked = lock.tryLock(
                distributedLock.waitTime,
                distributedLock.leaseTime,
                distributedLock.timeUnit
            )

            if (!isLocked) {
                logger.warn(
                    "Failed to acquire distributed lock: {} (waited {} {})",
                    lockKey,
                    distributedLock.waitTime,
                    distributedLock.timeUnit
                )
                throw DistributedLockException("락 획득에 실패했습니다. 잠시 후 다시 시도해주세요.")
            }

            logger.debug("Distributed lock acquired: {}", lockKey)

            // 4. 메서드 실행 (비즈니스 로직)
            // @Transactional이 설정된 메서드의 경우 이 시점에 트랜잭션이 시작됨
            return joinPoint.proceed()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            logger.error("Lock acquisition interrupted: {}", lockKey, e)
            throw DistributedLockException("락 획득 중 인터럽트가 발생했습니다.", e)
        } finally {
            try {
                if (lock.isHeldByCurrentThread) {
                    lock.unlock()
                    logger.debug("Distributed lock released: {}", lockKey)
                }
            } catch (e: IllegalMonitorStateException) {
                logger.warn(
                    "Redisson Lock Already Unlocked - lockKey: {}, thread: {}",
                    lockKey,
                    Thread.currentThread().name,
                    e
                )
            }
        }
    }
}

/**
 * 분산 락 관련 예외
 */
class DistributedLockException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
