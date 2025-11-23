package com.beanbliss.domain.coupon.service

import com.beanbliss.domain.coupon.dto.IssueCouponResponse
import com.beanbliss.domain.user.service.UserService
import org.springframework.stereotype.Component

/**
 * [책임]: 쿠폰 발급 비즈니스 플로우 조율
 * - 검증 로직은 트랜잭션 외부에서 수행하여 Connection 점유 최소화
 * - 실제 발급은 CouponIssueHelper에 위임 (Self-invocation 방지)
 */
@Component
class CouponIssueUseCase(
    private val userService: UserService,
    private val couponService: CouponService,
    private val userCouponService: UserCouponService,
    private val couponIssueHelper: CouponIssueHelper
) {
    fun issueCoupon(couponId: Long, userId: Long): IssueCouponResponse {
        userService.validateUserExists(userId)
        val coupon = couponService.getValidCoupon(couponId)
        userCouponService.validateNotAlreadyIssued(userId, couponId)

        return couponIssueHelper.issueTicketToUser(couponId, userId, coupon)
    }
}
