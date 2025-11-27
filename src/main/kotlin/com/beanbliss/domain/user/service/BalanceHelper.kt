package com.beanbliss.domain.user.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.domain.user.entity.BalanceEntity
import com.beanbliss.domain.user.exception.BalanceNotFoundException
import com.beanbliss.domain.user.exception.InsufficientBalanceException
import com.beanbliss.domain.user.repository.BalanceRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 잔액 충전/차감 헬퍼 (분산 락 적용)
 * - Self-invocation 문제 해결을 위한 별도 컴포넌트
 */
@Component
class BalanceHelper(
    private val balanceRepository: BalanceRepository
) {

    @DistributedLock(key = "'balance:' + #userId")
    @Transactional
    fun chargeBalance(userId: Long, chargeAmount: Int): BalanceEntity {
        val existingBalance = balanceRepository.findByUserId(userId)
        val now = LocalDateTime.now()

        return if (existingBalance != null) {
            existingBalance.amount = existingBalance.amount.add(chargeAmount.toBigDecimal())
            existingBalance.updatedAt = now
            balanceRepository.save(existingBalance)
        } else {
            val newBalance = BalanceEntity(
                id = 0,
                userId = userId,
                amount = chargeAmount.toBigDecimal(),
                createdAt = now,
                updatedAt = now
            )
            balanceRepository.save(newBalance)
        }
    }

    @DistributedLock(key = "'balance:' + #userId")
    @Transactional
    fun deductBalance(userId: Long, amount: Int) {
        val balance = balanceRepository.findByUserId(userId)
            ?: throw BalanceNotFoundException("사용자 ID: $userId 의 잔액 정보를 찾을 수 없습니다.")

        val amountDecimal = amount.toBigDecimal()
        if (balance.amount < amountDecimal) {
            throw InsufficientBalanceException(
                "잔액이 부족합니다. 현재 잔액: ${balance.amount.toInt()}원, 결제 금액: ${amount}원"
            )
        }

        balance.amount = balance.amount.subtract(amountDecimal)
        balance.updatedAt = LocalDateTime.now()

        balanceRepository.save(balance)
    }
}
