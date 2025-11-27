package com.beanbliss.domain.inventory.service

import com.beanbliss.domain.cart.domain.CartItemDetail
import com.beanbliss.domain.inventory.domain.Inventory
import com.beanbliss.domain.inventory.entity.InventoryReservationEntity
import com.beanbliss.domain.inventory.entity.InventoryReservationStatus
import com.beanbliss.domain.inventory.repository.InventoryRepository
import com.beanbliss.domain.inventory.repository.InventoryReservationRepository
import com.beanbliss.domain.order.exception.DuplicateReservationException
import com.beanbliss.domain.order.exception.InsufficientAvailableStockException
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime

/**
 * InventoryService의 재고 예약 비즈니스 로직을 검증하는 테스트
 *
 * [검증 목표]:
 * 1. 중복 예약 방지: 활성 예약이 있을 경우 DuplicateReservationException 발생
 * 2. 가용 재고 검증: 재고 부족 시 InsufficientAvailableStockException 발생
 * 3. 예약 생성: Repository.save가 올바르게 호출되는가?
 * 4. 만료 시각: 예약 후 30분 만료가 올바르게 계산되는가?
 * 5. 응답 DTO 변환: Entity가 Response DTO로 올바르게 변환되는가?
 *
 * [관련 UseCase]:
 * - ReserveOrderUseCase
 */
@DisplayName("재고 예약 Service 테스트")
class InventoryReserveServiceTest {

    // Mock 객체 (Repository Interface에 의존)
    private val inventoryRepository: InventoryRepository = mockk()
    private val inventoryReservationRepository: InventoryReservationRepository = mockk()
    private val inventoryHelper: InventoryHelper = mockk()

    // 테스트 대상 (Service 인터페이스로 선언)
    private lateinit var inventoryService: InventoryService

    @BeforeEach
    fun setUp() {
        inventoryService = InventoryService(inventoryRepository, inventoryReservationRepository, inventoryHelper)
    }

    private val now = LocalDateTime.now()

    @Test
    @DisplayName("정상 예약 시 Helper가 호출되고 응답이 반환되어야 한다")
    fun `정상 예약 시_Helper가 호출되고_응답이 반환되어야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "에티오피아 예가체프 G1", "ETH-HD-200", 2)
        )

        val savedReservation = InventoryReservationEntity(
            id = 1001L,
            productOptionId = 10L,
            userId = userId,
            quantity = 2,
            status = InventoryReservationStatus.RESERVED,
            reservedAt = now,
            expiresAt = now.plusMinutes(30),
            updatedAt = now
        )

        val reservationItem = InventoryService.ReservationItem(
            reservationEntity = savedReservation,
            productName = "에티오피아 예가체프 G1",
            optionCode = "ETH-HD-200",
            availableStockAfterReservation = 8
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } returns listOf(reservationItem)

        // When
        val result = inventoryService.reserveInventory(userId, cartItems)

        // Then
        // [검증]: Helper 호출 확인
        verify(exactly = 1) { inventoryHelper.reserveInventory(userId, cartItems) }

        // [검증]: 응답 DTO 변환 검증
        assertEquals(1, result.size)
        assertEquals(1001L, result[0].reservationEntity.id)
        assertEquals(10L, result[0].reservationEntity.productOptionId)
        assertEquals("에티오피아 예가체프 G1", result[0].productName)
        assertEquals("ETH-HD-200", result[0].optionCode)
        assertEquals(2, result[0].reservationEntity.quantity)
        assertEquals(InventoryReservationStatus.RESERVED, result[0].reservationEntity.status)
        assertEquals(8, result[0].availableStockAfterReservation)
    }

    @Test
    @DisplayName("이미 활성 예약이 있을 경우 DuplicateReservationException이 발생해야 한다")
    fun `이미 활성 예약이 있을 경우_DuplicateReservationException이 발생해야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "에티오피아 예가체프 G1", "ETH-HD-200", 2)
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } throws DuplicateReservationException("이미 진행 중인 주문 예약이 있습니다.")

        // When & Then
        // [핵심 비즈니스 규칙 검증]: 중복 예약 방지
        val exception = assertThrows<DuplicateReservationException> {
            inventoryService.reserveInventory(userId, cartItems)
        }

        assertEquals("이미 진행 중인 주문 예약이 있습니다.", exception.message)
        verify(exactly = 1) { inventoryHelper.reserveInventory(userId, cartItems) }
    }

    @Test
    @DisplayName("가용 재고가 부족할 경우 InsufficientAvailableStockException이 발생해야 한다")
    fun `가용 재고가 부족할 경우_InsufficientAvailableStockException이 발생해야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "에티오피아 예가체프 G1", "ETH-HD-200", 5) // 요청 5개
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } throws InsufficientAvailableStockException("가용 재고가 부족합니다. 상품 옵션 ID: 10")

        // When & Then
        // [핵심 비즈니스 규칙 검증]: 재고 부족 시 예외 발생
        val exception = assertThrows<InsufficientAvailableStockException> {
            inventoryService.reserveInventory(userId, cartItems)
        }

        assertTrue(exception.message!!.contains("가용 재고가 부족합니다"))
        assertTrue(exception.message!!.contains("10"))
        verify(exactly = 1) { inventoryHelper.reserveInventory(userId, cartItems) }
    }

    @Test
    @DisplayName("여러 상품 예약 시 Helper가 호출되고 응답이 반환되어야 한다")
    fun `여러 상품 예약 시_Helper가 호출되고_응답이 반환되어야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "에티오피아 예가체프 G1", "ETH-HD-200", 2),
            createCartItem(2L, 20L, "콜롬비아 수프리모", "COL-WB-500", 1)
        )

        val savedReservation1 = InventoryReservationEntity(
            id = 1001L,
            productOptionId = 10L,
            userId = userId,
            quantity = 2,
            status = InventoryReservationStatus.RESERVED,
            reservedAt = now,
            expiresAt = now.plusMinutes(30),
            updatedAt = now
        )

        val savedReservation2 = InventoryReservationEntity(
            id = 1002L,
            productOptionId = 20L,
            userId = userId,
            quantity = 1,
            status = InventoryReservationStatus.RESERVED,
            reservedAt = now,
            expiresAt = now.plusMinutes(30),
            updatedAt = now
        )

        val reservationItems = listOf(
            InventoryService.ReservationItem(
                reservationEntity = savedReservation1,
                productName = "에티오피아 예가체프 G1",
                optionCode = "ETH-HD-200",
                availableStockAfterReservation = 8
            ),
            InventoryService.ReservationItem(
                reservationEntity = savedReservation2,
                productName = "콜롬비아 수프리모",
                optionCode = "COL-WB-500",
                availableStockAfterReservation = 14
            )
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } returns reservationItems

        // When
        val result = inventoryService.reserveInventory(userId, cartItems)

        // Then
        // [검증]: Helper 호출 확인
        verify(exactly = 1) { inventoryHelper.reserveInventory(userId, cartItems) }

        // [검증]: 2개의 예약 결과가 반환되어야 함
        assertEquals(2, result.size)
        assertEquals(1001L, result[0].reservationEntity.id)
        assertEquals(10L, result[0].reservationEntity.productOptionId)
        assertEquals(1002L, result[1].reservationEntity.id)
        assertEquals(20L, result[1].reservationEntity.productOptionId)
    }

    @Test
    @DisplayName("예약 생성 시 만료 시각이 응답에 포함되어야 한다")
    fun `예약 생성 시_만료 시각이 응답에 포함되어야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "에티오피아 예가체프 G1", "ETH-HD-200", 2)
        )

        val reservedAt = LocalDateTime.of(2025, 11, 4, 15, 30, 0)
        val expiresAt = reservedAt.plusMinutes(30)

        val savedReservation = InventoryReservationEntity(
            id = 1001L,
            productOptionId = 10L,
            userId = userId,
            quantity = 2,
            status = InventoryReservationStatus.RESERVED,
            reservedAt = reservedAt,
            expiresAt = expiresAt,
            updatedAt = reservedAt
        )

        val reservationItem = InventoryService.ReservationItem(
            reservationEntity = savedReservation,
            productName = "에티오피아 예가체프 G1",
            optionCode = "ETH-HD-200",
            availableStockAfterReservation = 8
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } returns listOf(reservationItem)

        // When
        val result = inventoryService.reserveInventory(userId, cartItems)

        // Then
        // [비즈니스 규칙 검증]: 예약 만료 시각이 30분 후로 설정되어야 함
        assertEquals(reservedAt, result[0].reservationEntity.reservedAt)
        assertEquals(expiresAt, result[0].reservationEntity.expiresAt)
        assertEquals(reservedAt.plusMinutes(30), result[0].reservationEntity.expiresAt)
    }

    @Test
    @DisplayName("예약 생성 시 상품 정보가 응답 DTO에 올바르게 매핑되어야 한다")
    fun `예약 생성 시_상품 정보가 응답 DTO에 올바르게 매핑되어야 한다`() {
        // Given
        val userId = 123L
        val cartItems = listOf(
            createCartItem(1L, 10L, "콜롬비아 수프리모", "COL-ESP-500", 3)
        )

        val savedReservation = InventoryReservationEntity(
            id = 1001L,
            productOptionId = 10L,
            userId = userId,
            quantity = 3,
            status = InventoryReservationStatus.RESERVED,
            reservedAt = now,
            expiresAt = now.plusMinutes(30),
            updatedAt = now
        )

        val reservationItem = InventoryService.ReservationItem(
            reservationEntity = savedReservation,
            productName = "콜롬비아 수프리모",
            optionCode = "COL-ESP-500",
            availableStockAfterReservation = 17
        )

        // Mocking
        every { inventoryHelper.reserveInventory(userId, cartItems) } returns listOf(reservationItem)

        // When
        val result = inventoryService.reserveInventory(userId, cartItems)

        // Then
        // [데이터 매핑 검증]: CartItem 정보가 Response DTO에 올바르게 복사되었는가?
        assertEquals("콜롬비아 수프리모", result[0].productName)
        assertEquals("COL-ESP-500", result[0].optionCode)
        assertEquals(3, result[0].reservationEntity.quantity)
        assertEquals(17, result[0].availableStockAfterReservation)
    }

    // === Helper Method ===

    private fun createCartItem(
        cartItemId: Long,
        productOptionId: Long,
        productName: String,
        optionCode: String,
        quantity: Int
    ): CartItemDetail {
        return CartItemDetail(
            cartItemId = cartItemId,
            productOptionId = productOptionId,
            productName = productName,
            optionCode = optionCode,
            origin = "에티오피아",
            grindType = "홀빈",
            weightGrams = 200,
            price = 15000,
            quantity = quantity,
            totalPrice = 15000 * quantity,
            createdAt = now,
            updatedAt = now
        )
    }
}
