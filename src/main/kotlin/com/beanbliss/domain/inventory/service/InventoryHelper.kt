package com.beanbliss.domain.inventory.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.common.exception.ResourceNotFoundException
import com.beanbliss.domain.cart.domain.CartItemDetail
import com.beanbliss.domain.inventory.domain.Inventory
import com.beanbliss.domain.inventory.entity.InventoryReservationEntity
import com.beanbliss.domain.inventory.entity.InventoryReservationStatus
import com.beanbliss.domain.inventory.repository.InventoryRepository
import com.beanbliss.domain.inventory.repository.InventoryReservationRepository
import com.beanbliss.domain.order.exception.DuplicateReservationException
import com.beanbliss.domain.order.exception.InsufficientAvailableStockException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 재고 추가/차감/예약 헬퍼 (분산 락 적용)
 * - Self-invocation 문제 해결을 위한 별도 컴포넌트
 */
@Component
class InventoryHelper(
    private val inventoryRepository: InventoryRepository,
    private val inventoryReservationRepository: InventoryReservationRepository
) {

    @DistributedLock(key = "'inventory:update:' + #productOptionId")
    @Transactional
    open fun addStock(productOptionId: Long, quantity: Int): Int {
        val inventory = inventoryRepository.findByProductOptionId(productOptionId)
            ?: throw ResourceNotFoundException("상품 옵션 ID: $productOptionId 의 재고 정보를 찾을 수 없습니다.")

        val currentStock = inventory.addStock(quantity)
        inventoryRepository.save(inventory)

        return currentStock
    }

    @DistributedLock(key = "'inventory:update:' + #cartItems.![productOptionId].toString()")
    @Transactional
    open fun reserveInventory(
        userId: Long,
        cartItems: List<CartItemDetail>
    ): List<InventoryService.ReservationItem> {
        // 데드락 방지를 위해 productOptionId 기준으로 정렬
        val sortedCartItems = cartItems.sortedBy { it.productOptionId }
        val productOptionIds = sortedCartItems.map { it.productOptionId }
        val inventories = inventoryRepository.findAllByProductOptionIds(productOptionIds)

        if (inventories.size != productOptionIds.size) {
            val foundIds = inventories.map { it.productOptionId }.toSet()
            val missingIds = productOptionIds.filterNot { it in foundIds }
            throw ResourceNotFoundException("재고 정보를 찾을 수 없습니다. 상품 옵션 ID: ${missingIds.joinToString()}")
        }

        val activeReservationCount = inventoryReservationRepository.countActiveReservations(userId)
        if (activeReservationCount > 0) {
            throw DuplicateReservationException("이미 진행 중인 주문 예약이 있습니다.")
        }

        val inventoryMap = inventories.associateBy { it.productOptionId }
        val availableStocks = productOptionIds.associateWith { optionId ->
            val inventory = inventoryMap[optionId]!!
            val reservedQuantity = inventoryReservationRepository.sumQuantityByProductOptionIdAndStatus(
                optionId,
                listOf(InventoryReservationStatus.RESERVED, InventoryReservationStatus.CONFIRMED)
            )
            inventory.stockQuantity - reservedQuantity
        }

        cartItems.forEach { cartItem ->
            val availableStock = availableStocks[cartItem.productOptionId] ?: 0
            if (availableStock < cartItem.quantity) {
                throw InsufficientAvailableStockException(
                    "가용 재고가 부족합니다. 상품 옵션 ID: ${cartItem.productOptionId}, 가용 재고: $availableStock, 요청 수량: ${cartItem.quantity}"
                )
            }
        }

        val now = LocalDateTime.now()
        val expiresAt = now.plusMinutes(30)
        val reservationEntities = cartItems.map { cartItem ->
            InventoryReservationEntity(
                id = 0L,
                productOptionId = cartItem.productOptionId,
                userId = userId,
                quantity = cartItem.quantity,
                status = InventoryReservationStatus.RESERVED,
                reservedAt = now,
                expiresAt = expiresAt,
                updatedAt = now
            )
        }

        val savedReservations = inventoryReservationRepository.saveAll(reservationEntities)

        return savedReservations.mapIndexed { index, savedReservation ->
            val cartItem = cartItems[index]
            val availableStock = availableStocks[cartItem.productOptionId]!!

            InventoryService.ReservationItem(
                reservationEntity = savedReservation,
                productName = cartItem.productName,
                optionCode = cartItem.optionCode,
                availableStockAfterReservation = availableStock - cartItem.quantity
            )
        }
    }

    @DistributedLock(key = "'inventory:update:' + #cartItems.![productOptionId].sort().toString()")
    @Transactional
    open fun reduceStockForOrder(cartItems: List<CartItemDetail>) {
        val productOptionIds = cartItems.map { it.productOptionId }
        val inventories = inventoryRepository.findAllByProductOptionIds(productOptionIds)

        if (inventories.size != productOptionIds.size) {
            val foundIds = inventories.map { it.productOptionId }.toSet()
            val missingIds = productOptionIds.filterNot { it in foundIds }
            throw ResourceNotFoundException("재고 정보를 찾을 수 없습니다. 상품 옵션 ID: ${missingIds.joinToString()}")
        }

        val inventoryMap = inventories.associateBy { it.productOptionId }
        cartItems.forEach { cartItem ->
            val inventory = inventoryMap[cartItem.productOptionId]!!

            if (inventory.stockQuantity < cartItem.quantity) {
                throw com.beanbliss.domain.inventory.exception.InsufficientStockException(
                    "재고가 부족합니다. 상품 옵션 ID: ${cartItem.productOptionId}, 현재 재고: ${inventory.stockQuantity}, 요청 수량: ${cartItem.quantity}"
                )
            }
        }

        cartItems.forEach { cartItem ->
            val inventory = inventoryMap[cartItem.productOptionId]!!
            inventory.stockQuantity = inventory.stockQuantity - cartItem.quantity
            inventoryRepository.save(inventory)
        }
    }
}
