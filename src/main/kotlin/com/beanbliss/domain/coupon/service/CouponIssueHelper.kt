package com.beanbliss.domain.coupon.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.domain.coupon.dto.IssueCouponResponse
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * [책임]: 쿠폰 티켓 발급 헬퍼 (분산 락 적용)
 * - Self-invocation 문제 해결을 위한 별도 컴포넌트
 * - 분산 락 및 트랜잭션이 정상 동작하도록 AOP Proxy 보장
 */
@Component
class CouponIssueHelper(
    private val couponTicketService: CouponTicketService,
    private val userCouponService: UserCouponService
) {
    /**
     * 쿠폰 티켓 발급
     */
    @DistributedLock(key = "'coupon:issue:' + #couponId")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun issueTicketToUser(
        couponId: Long,
        userId: Long,
        coupon: CouponService.CouponInfo
    ): IssueCouponResponse {
        val ticket = couponTicketService.findAvailableTicket(couponId)
        val userCoupon = userCouponService.createUserCoupon(userId, couponId)
        couponTicketService.issueTicketToUser(ticket.id, userId, userCoupon.id)

        return IssueCouponResponse(
            userCouponId = userCoupon.id,
            couponId = coupon.id,
            userId = userId,
            couponName = coupon.name,
            discountType = coupon.discountType,
            discountValue = coupon.discountValue,
            minOrderAmount = coupon.minOrderAmount,
            maxDiscountAmount = coupon.maxDiscountAmount,
            status = userCoupon.status,
            validFrom = coupon.validFrom,
            validUntil = coupon.validUntil,
            issuedAt = userCoupon.createdAt
        )
    }
}
