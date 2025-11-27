package com.beanbliss.domain.cart.service

import com.beanbliss.domain.cart.domain.CartItem
import com.beanbliss.domain.cart.repository.CartItemRepository
import com.beanbliss.common.exception.InvalidParameterException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * [책임]: 장바구니 비즈니스 로직 구현
 */
@Service
class CartService(
    private val cartItemRepository: CartItemRepository,
    private val cartHelper: CartHelper
) {

    /**
     * 장바구니 아이템 조회
     */
    @Transactional(readOnly = true)
    fun getCartItems(userId: Long): List<CartItem> {
        return cartItemRepository.findByUserId(userId)
    }

    fun addCartItem(
        userId: Long,
        productOptionId: Long,
        quantity: Int
    ): CartItemUpsertResult {
        return cartHelper.addCartItem(userId, productOptionId, quantity)
    }

    /**
     * 사용자의 장바구니 비우기
     */
    @Transactional
    fun clearCart(userId: Long) {
        cartItemRepository.deleteByUserId(userId)
    }
}

/**
 * 장바구니 Upsert 결과
 */
data class CartItemUpsertResult(
    val cartItem: CartItem,
    val isNewItem: Boolean
)
