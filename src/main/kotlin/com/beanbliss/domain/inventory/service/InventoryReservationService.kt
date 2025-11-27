package com.beanbliss.domain.inventory.service

import com.beanbliss.domain.cart.domain.CartItemDetail
import com.beanbliss.domain.inventory.entity.InventoryReservationStatus
import com.beanbliss.domain.inventory.repository.InventoryReservationRepository
import com.beanbliss.domain.order.exception.InventoryReservationExpiredException
import com.beanbliss.domain.order.exception.InventoryReservationNotFoundException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 재고 예약 비즈니스 로직 구현
 * - 재고 예약 검증/확정은 InventoryReservationHelper에 위임
 *
 * [DIP 준수]:
 * - InventoryReservationRepository Interface에만 의존
 */
@Service
class InventoryReservationService(
    private val inventoryReservationRepository: InventoryReservationRepository,
    private val inventoryReservationHelper: InventoryReservationHelper
) {

    fun validateReservations(userId: Long, cartItems: List<CartItemDetail>) {
        inventoryReservationHelper.validateReservations(userId, cartItems)
    }

    fun confirmReservations(userId: Long, cartItems: List<CartItemDetail>) {
        inventoryReservationHelper.confirmReservations(userId, cartItems)
    }
}
