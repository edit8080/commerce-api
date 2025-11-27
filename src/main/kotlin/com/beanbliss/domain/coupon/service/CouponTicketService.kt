package com.beanbliss.domain.coupon.service

import com.beanbliss.domain.coupon.entity.CouponTicketEntity
import com.beanbliss.domain.coupon.entity.CouponTicketStatus
import com.beanbliss.domain.coupon.exception.CouponOutOfStockException
import com.beanbliss.domain.coupon.repository.CouponTicketRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * [책임]: 쿠폰 티켓 비즈니스 로직 처리
 * - 티켓 일괄 생성
 * - 티켓 조회 및 선점
 * - 티켓을 사용자에게 발급 (상태 변경 + 사용자 정보 기록)
 */
@Service
class CouponTicketService(
    private val couponTicketRepository: CouponTicketRepository
) {

    @Transactional
    fun createTickets(couponId: Long, totalQuantity: Int): List<CouponTicketEntity> {
        // 1. totalQuantity만큼 CouponTicketEntity 생성 (AVAILABLE 상태)
        val tickets = (1..totalQuantity).map {
            CouponTicketEntity(
                couponId = couponId,
                status = CouponTicketStatus.AVAILABLE
            )
        }

        // 2. 배치 삽입으로 저장
        return couponTicketRepository.saveAll(tickets)
    }

    @Transactional
    fun findAvailableTicket(couponId: Long): CouponTicketEntity {
        return couponTicketRepository.findAvailableTicket(couponId)
            ?: throw CouponOutOfStockException("쿠폰 재고가 부족합니다.")
    }

    @Transactional
    fun issueTicketToUser(ticketId: Long, userId: Long, userCouponId: Long) {
        couponTicketRepository.issueTicketToUser(ticketId, userId, userCouponId)
    }
}
