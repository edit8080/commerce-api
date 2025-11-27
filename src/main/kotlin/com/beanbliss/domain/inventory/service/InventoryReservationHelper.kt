package com.beanbliss.domain.inventory.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.domain.cart.domain.CartItemDetail
import com.beanbliss.domain.inventory.entity.InventoryReservationStatus
import com.beanbliss.domain.inventory.repository.InventoryReservationRepository
import com.beanbliss.domain.order.exception.InventoryReservationExpiredException
import com.beanbliss.domain.order.exception.InventoryReservationNotFoundException
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/**
 * [책임]: 재고 예약 확정 헬퍼 (분산 락 적용)
 * - Self-invocation 문제 해결을 위한 별도 컴포넌트
 */
@Component
class InventoryReservationHelper(
    private val inventoryReservationRepository: InventoryReservationRepository
) {

    @DistributedLock(key = "'inventory:reservation:validate:' + #userId")
    fun validateReservations(userId: Long, cartItems: List<CartItemDetail>) {
        val reservations = inventoryReservationRepository.findActiveReservationsByUserId(userId)

        if (reservations.isEmpty()) {
            throw InventoryReservationNotFoundException("재고 예약을 찾을 수 없습니다.")
        }

        val now = LocalDateTime.now()
        reservations.forEach { reservation ->
            if (reservation.expiresAt <= now) {
                throw InventoryReservationExpiredException("재고 예약이 만료되었습니다.")
            }
        }
    }

    @DistributedLock(key = "'inventory:reservation:confirm:' + #userId")
    fun confirmReservations(userId: Long, cartItems: List<CartItemDetail>) {
        val reservations = inventoryReservationRepository.findActiveReservationsByUserId(userId)

        val now = LocalDateTime.now()
        reservations.forEach { reservation ->
            reservation.status = InventoryReservationStatus.CONFIRMED
            reservation.updatedAt = now
            inventoryReservationRepository.save(reservation)
        }
    }
}
