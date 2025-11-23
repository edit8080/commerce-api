package com.beanbliss.common.config

import org.redisson.Redisson
import org.redisson.api.RedissonClient
import org.redisson.config.Config
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Redisson 분산 락 설정
 *
 * **목적:**
 * - 분산 환경에서 동시성 제어를 위한 Redisson 클라이언트 설정
 * - DB의 Pessimistic Lock 대체하여 성능 개선 및 확장성 확보
 */
@Configuration
class RedissonConfig(
    @Value("\${spring.data.redis.host}")
    private val redisHost: String,

    @Value("\${spring.data.redis.port}")
    private val redisPort: Int
) {
    @Bean
    fun redissonClient(): RedissonClient {
        val config = Config().apply {
            useSingleServer().apply {
                address = "redis://$redisHost:$redisPort"
                connectionPoolSize = 64
                connectionMinimumIdleSize = 24
                timeout = 3000
                retryAttempts = 3
                retryInterval = 1500
            }
        }
        return Redisson.create(config)
    }
}
