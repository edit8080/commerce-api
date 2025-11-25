package com.beanbliss.domain.cart.service

import com.beanbliss.common.annotation.DistributedLock
import com.beanbliss.common.exception.InvalidParameterException
import com.beanbliss.domain.cart.domain.CartItem
import com.beanbliss.domain.cart.repository.CartItemRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * [책임]: 장바구니 아이템 추가 헬퍼 (분산 락 적용)
 */
@Component
class CartHelper(
    private val cartItemRepository: CartItemRepository
) {

    companion object {
        private const val MAX_QUANTITY = 999
    }

    @DistributedLock(key = "'cart:add:' + #userId + ':' + #productOptionId")
    @Transactional
    fun addCartItem(
        userId: Long,
        productOptionId: Long,
        quantity: Int
    ): CartItemUpsertResult {
        if (quantity > MAX_QUANTITY) {
            throw InvalidParameterException("장바구니 내 동일 옵션의 최대 수량은 ${MAX_QUANTITY}개입니다.")
        }

        val existingCartItem = cartItemRepository.findByUserIdAndProductOptionId(userId, productOptionId)
        val now = LocalDateTime.now()

        val (savedCartItem, isNewItem) = if (existingCartItem != null) {
            val newQuantity = existingCartItem.quantity + quantity
            if (newQuantity > MAX_QUANTITY) {
                throw InvalidParameterException("장바구니 내 동일 옵션의 최대 수량은 ${MAX_QUANTITY}개입니다.")
            }

            val updatedCartItem = CartItem(
                id = existingCartItem.id,
                userId = existingCartItem.userId,
                productOptionId = existingCartItem.productOptionId,
                quantity = newQuantity,
                createdAt = existingCartItem.createdAt,
                updatedAt = now
            )
            cartItemRepository.save(updatedCartItem) to false
        } else {
            val newCartItem = CartItem(
                id = 0L,
                userId = userId,
                productOptionId = productOptionId,
                quantity = quantity,
                createdAt = now,
                updatedAt = now
            )
            cartItemRepository.save(newCartItem) to true
        }

        return CartItemUpsertResult(
            cartItem = savedCartItem,
            isNewItem = isNewItem
        )
    }
}
