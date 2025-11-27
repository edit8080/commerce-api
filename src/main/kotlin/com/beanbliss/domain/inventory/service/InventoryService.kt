package com.beanbliss.domain.inventory.service

import com.beanbliss.common.exception.ResourceNotFoundException
import com.beanbliss.domain.cart.domain.CartItemDetail
import com.beanbliss.domain.inventory.domain.Inventory
import com.beanbliss.domain.inventory.entity.InventoryReservationEntity
import com.beanbliss.domain.inventory.entity.InventoryReservationStatus
import com.beanbliss.domain.inventory.repository.InventoryRepository
import com.beanbliss.domain.inventory.repository.InventoryReservationRepository
import com.beanbliss.domain.order.exception.DuplicateReservationException
import com.beanbliss.domain.order.exception.InsufficientAvailableStockException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 재고 관리 비즈니스 로직 구현
 *
 * [주요 기능]:
 * 1. Repository 호출 및 결과 조립
 * 2. 페이지 정보 계산
 * 3. 재고 추가/차감/예약은 InventoryHelper에 위임
 *
 * [DIP 준수]:
 * - InventoryRepository Interface에만 의존
 *
 * [참고]:
 * - 파라미터 유효성 검증은 Controller에서 Jakarta Validator로 수행됨
 */
@Service
class InventoryService(
    private val inventoryRepository: InventoryRepository,
    private val inventoryReservationRepository: InventoryReservationRepository,
    private val inventoryHelper: InventoryHelper
) {

    /**
     * 재고 목록 조회 결과 (INVENTORY 도메인만)
     *
     * [설계 변경]:
     * - PRODUCT 정보 제거
     * - INVENTORY 도메인만 반환
     * - UseCase에서 PRODUCT 정보와 조합
     */
    data class InventoriesResult(
        val inventories: List<Inventory>,
        val totalElements: Long
    )

    /**
     * 재고 예약 정보 (도메인 데이터)
     */
    data class ReservationItem(
        val reservationEntity: InventoryReservationEntity,
        val productName: String,
        val optionCode: String,
        val availableStockAfterReservation: Int
    )

    /**
     * 재고 목록 조회 (INVENTORY 도메인만)
     *
     * [비즈니스 로직]:
     * 1. INVENTORY 테이블에서 재고 목록 조회
     * 2. 전체 재고 개수 조회 (페이징용)
     * 3. INVENTORY 도메인 데이터 반환
     *
     * @param page 페이지 번호
     * @param size 페이지 크기
     * @return 재고 목록 + 전체 개수
     */
    fun getInventories(page: Int, size: Int): InventoriesResult {
        // 1. 재고 목록 조회 (product_option_id DESC 정렬)
        val inventories = inventoryRepository.findAll(
            page = page,
            size = size,
            sortBy = "product_option_id",
            sortDirection = "DESC"
        )

        // 2. 전체 재고 개수 조회
        val totalElements = inventoryRepository.count()

        // 3. INVENTORY 도메인 데이터 반환
        return InventoriesResult(
            inventories = inventories,
            totalElements = totalElements
        )
    }

    fun addStock(productOptionId: Long, quantity: Int): Int {
        return inventoryHelper.addStock(productOptionId, quantity)
    }

    @Transactional(readOnly = true)
    fun calculateAvailableStockBatch(optionIds: List<Long>): Map<Long, Int> {
        // 빈 목록인 경우 조기 반환
        if (optionIds.isEmpty()) {
            return emptyMap()
        }

        // Repository에 위임: Batch 쿼리로 모든 옵션의 가용 재고 조회
        // 계산식: 총 재고 - 예약 재고 (INVENTORY_RESERVATION)
        return inventoryRepository.calculateAvailableStockBatch(optionIds)
    }

    fun reserveInventory(userId: Long, cartItems: List<CartItemDetail>): List<ReservationItem> {
        return inventoryHelper.reserveInventory(userId, cartItems)
    }

    fun reduceStockForOrder(cartItems: List<CartItemDetail>) {
        inventoryHelper.reduceStockForOrder(cartItems)
    }
}
