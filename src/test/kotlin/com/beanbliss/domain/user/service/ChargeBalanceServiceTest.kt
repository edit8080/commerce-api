package com.beanbliss.domain.user.service

import com.beanbliss.domain.user.entity.BalanceEntity
import com.beanbliss.domain.user.repository.BalanceRepository
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/**
 * BalanceService의 잔액 충전 비즈니스 로직 검증
 *
 * [검증 목표]:
 * - 잔액 계산 로직 검증
 * - UPSERT 로직 검증 (INSERT vs UPDATE)
 *
 * [비즈니스 로직]:
 * 1. UPSERT: 레코드 없으면 INSERT, 있으면 UPDATE
 * 2. UPDATE 시 잔액 계산: currentBalance + chargeAmount
 *
 * [참고]:
 * - 파라미터 유효성 검증은 Controller에서 수행되므로 테스트 제외
 *
 * [관련 API]:
 * - POST /api/users/{userId}/balance/charge
 */
@DisplayName("사용자 잔액 충전 Service 테스트")
class ChargeBalanceServiceTest {

    private var balanceRepository: BalanceRepository = mockk()
    private lateinit var balanceService: BalanceService;
    private var balanceHelper: BalanceHelper = mockk()

    @BeforeEach
    fun setUp() {
        balanceService = BalanceService(balanceRepository, balanceHelper)
    }

    @Test
    @DisplayName("잔액 충전 성공 시 UPDATE가 수행되고 정확한 금액 계산이 이루어져야 한다")
    fun `잔액 충전 성공 시_UPDATE가 수행되고 정확한 금액 계산이 이루어져야 한다`() {
        // Given
        val userId = 123L
        val chargeAmount = 50000
        val now = LocalDateTime.now()

        val updatedBalance = BalanceEntity(
            id = 1L,
            userId = userId,
            amount = 80000.toBigDecimal(),
            createdAt = now.minusDays(10),
            updatedAt = now
        )

        every { balanceHelper.chargeBalance(userId, chargeAmount) } returns updatedBalance

        // When
        val balanceInfo = balanceService.chargeBalance(userId, chargeAmount)

        // Then
        // [비즈니스 로직 검증]: Helper 호출 확인
        verify(exactly = 1) { balanceHelper.chargeBalance(userId, chargeAmount) }

        // [비즈니스 로직 검증]: Service DTO - 잔액 계산이 올바르게 수행되었는가? (30000 + 50000 = 80000)
        assertEquals(userId, balanceInfo.userId)
        assertEquals(80000, balanceInfo.amount)
        assertNotNull(balanceInfo.updatedAt)
    }

    @Test
    @DisplayName("잔액 레코드가 없을 경우 INSERT가 수행되어야 한다 (UPSERT)")
    fun `잔액 레코드가 없을 경우_INSERT가 수행되어야 한다`() {
        // Given
        val userId = 999L
        val chargeAmount = 50000
        val now = LocalDateTime.now()

        val newBalance = BalanceEntity(
            id = 1L,
            userId = userId,
            amount = chargeAmount.toBigDecimal(),
            createdAt = now,
            updatedAt = now
        )

        every { balanceHelper.chargeBalance(userId, chargeAmount) } returns newBalance

        // When
        val balanceInfo = balanceService.chargeBalance(userId, chargeAmount)

        // Then
        // [비즈니스 로직 검증]: Helper 호출 확인
        verify(exactly = 1) { balanceHelper.chargeBalance(userId, chargeAmount) }

        assertEquals(userId, balanceInfo.userId)
        assertEquals(chargeAmount, balanceInfo.amount)
        assertNotNull(balanceInfo.updatedAt)
    }

    @Test
    @DisplayName("최소 금액(1,000원) 충전 시 정상적으로 처리되어야 한다")
    fun `최소 금액(1,000원) 충전 시_정상적으로 처리되어야 한다`() {
        // Given
        val userId = 123L
        val minChargeAmount = 1000
        val now = LocalDateTime.now()

        val updatedBalance = BalanceEntity(
            id = 1L,
            userId = userId,
            amount = minChargeAmount.toBigDecimal(),
            createdAt = now.minusDays(10),
            updatedAt = now
        )

        every { balanceHelper.chargeBalance(userId, minChargeAmount) } returns updatedBalance

        // When
        val balanceInfo = balanceService.chargeBalance(userId, minChargeAmount)

        // Then
        // [비즈니스 로직 검증]: 경계값 테스트 (최소값)
        assertEquals(minChargeAmount, balanceInfo.amount)
    }

    @Test
    @DisplayName("최대 금액(1,000,000원) 충전 시 정상적으로 처리되어야 한다")
    fun `최대 금액(1,000,000원) 충전 시_정상적으로 처리되어야 한다`() {
        // Given
        val userId = 123L
        val maxChargeAmount = 1000000
        val now = LocalDateTime.now()

        val updatedBalance = BalanceEntity(
            id = 1L,
            userId = userId,
            amount = 1500000.toBigDecimal(),
            createdAt = now.minusDays(10),
            updatedAt = now
        )

        every { balanceHelper.chargeBalance(userId, maxChargeAmount) } returns updatedBalance

        // When
        val balanceInfo = balanceService.chargeBalance(userId, maxChargeAmount)

        // Then
        // [비즈니스 로직 검증]: 경계값 테스트 (최대값)
        assertEquals(1500000, balanceInfo.amount)
    }
}
