package com.beanbliss.domain.user.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.domain.user.entity.BalanceEntity
import com.beanbliss.domain.user.exception.BalanceNotFoundException
import com.beanbliss.domain.user.exception.InsufficientBalanceException
import com.beanbliss.domain.user.repository.BalanceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 사용자 잔액 비즈니스 로직 처리
 * - 잔액 조회 (레코드 없으면 null 반환)
 * - 잔액 충전/차감은 BalanceHelper에 위임
 */
@Service
class BalanceService(
    private val balanceRepository: BalanceRepository,
    private val balanceHelper: BalanceHelper
) {

    /**
     * 잔액 정보 (Service DTO)
     */
    data class BalanceInfo(
        val userId: Long,
        val amount: Int,
        val updatedAt: LocalDateTime
    )

    @Transactional(readOnly = true)
    fun getBalance(userId: Long): BalanceInfo? {
        // Repository에서 잔액 조회 (레코드 없으면 null 반환)
        val balanceEntity = balanceRepository.findByUserId(userId) ?: return null

        // Entity → Service DTO 변환
        return BalanceInfo(
            userId = balanceEntity.userId,
            amount = balanceEntity.amount.toInt(),
            updatedAt = balanceEntity.updatedAt
        )
    }

    fun chargeBalance(userId: Long, chargeAmount: Int): BalanceInfo {
        val savedBalance = balanceHelper.chargeBalance(userId, chargeAmount)

        return BalanceInfo(
            userId = savedBalance.userId,
            amount = savedBalance.amount.toInt(),
            updatedAt = savedBalance.updatedAt
        )
    }

    fun deductBalance(userId: Long, amount: Int) {
        balanceHelper.deductBalance(userId, amount)
    }
}
