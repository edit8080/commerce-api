package com.beanbliss.common.config

import org.redisson.Redisson
import org.redisson.api.RedissonClient
import org.redisson.config.Config
import org.redisson.spring.cache.CacheConfig
import org.redisson.spring.cache.RedissonSpringCacheManager
import org.redisson.spring.data.connection.RedissonConnectionFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.CacheManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary // Add this import
import java.time.Duration // Add this import

/**
 * Redisson 분산 락 및 캐시 설정
 *
 * **목적:**
 * - 분산 환경에서 동시성 제어를 위한 Redisson 클라이언트 설정
 * - DB의 Pessimistic Lock 대체하여 성능 개선 및 확장성 확보
 * - Spring Cache 추상화를 Redisson 기반으로 사용하도록 CacheManager 설정
 */
@Configuration
class RedissonConfig(
    @Value("\${spring.data.redis.host}")
    private val redisHost: String,

    @Value("\${spring.data.redis.port}")
    private val redisPort: Int
) {
    @Bean
    @Primary // Mark this as the primary RedissonClient if multiple are present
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

    @Bean
    fun redissonConnectionFactory(redissonClient: RedissonClient): RedissonConnectionFactory {
        return RedissonConnectionFactory(redissonClient)
    }

    @Bean
    fun cacheManager(redissonClient: RedissonClient): CacheManager {
        val configMap: MutableMap<String, CacheConfig> = HashMap()

        // Cache TTL 30분 적용
        val defaultCacheConfig = CacheConfig(Duration.ofMinutes(30).toMillis(), Duration.ofMinutes(30).toMillis())
        configMap["default"] = defaultCacheConfig

        return RedissonSpringCacheManager(redissonClient, configMap)
    }
}

