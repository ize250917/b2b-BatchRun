/**
 * 文件：CacheService.java
 * 模块：common（公共基础组件）
 * 作用：Redis 缓存统一封装：JSON 序列化读写、过期时间、空值标记（防缓存穿透）与降级。
 * 主要内容：
 *   - get：读取并反序列化；命中空值标记时返回 hit(null)；Redis 异常时视为未命中并降级查库；
 *   - set / setNull：写入正常值与空值标记，均带 TTL；
 *   - delete：删除缓存，异常只记录日志不影响业务；
 *   - orderDetailKey / reviewSummaryKey：统一生成缓存 key。
 * 依赖：StringRedisTemplate、ObjectMapper。
 * 被谁使用：OrderQueryService、ReviewService、AdminTaskService、MobileOrderService、MobilePaymentService。
 */
package com.dineflow.common.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Redis 缓存服务（Cache-Aside 旁路缓存）。
 *
 * <p>Redis 不可用时不抛异常，读写均降级：读返回未命中让调用方查库，写/删仅记录日志。</p>
 */
@Slf4j
@Service
public class CacheService {

    /** 订单详情缓存 key 前缀：task:status:{orderId} */
    public static final String ORDER_DETAIL_PREFIX = "task:status:";
    /** 评价汇总缓存 key 前缀：review:summary:vehicle:{vehicleId} */
    public static final String REVIEW_SUMMARY_PREFIX = "review:summary:vehicle:";
    /** 全部车辆评价汇总 key */
    public static final String REVIEW_SUMMARY_ALL_KEY = REVIEW_SUMMARY_PREFIX + "all";

    /** 订单详情缓存时长 */
    public static final Duration ORDER_DETAIL_TTL = Duration.ofMinutes(10);
    /** 评价汇总缓存时长 */
    public static final Duration REVIEW_SUMMARY_TTL = Duration.ofMinutes(10);
    /** 空值标记时长（防缓存穿透） */
    public static final Duration NULL_VALUE_TTL = Duration.ofSeconds(60);

    private static final String NULL_MARKER = "__NULL__";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public CacheService(StringRedisTemplate redisTemplate,
                        ObjectMapper objectMapper,
                        @Value("${app.cache.enabled:true}") boolean enabled) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    /** 订单详情缓存 key：task:status:{orderId} */
    public static String orderDetailKey(Long orderId) {
        return ORDER_DETAIL_PREFIX + orderId;
    }

    /** 评价汇总缓存 key：vehicleId 为空时使用 all */
    public static String reviewSummaryKey(Long vehicleId) {
        return vehicleId == null ? REVIEW_SUMMARY_ALL_KEY : REVIEW_SUMMARY_PREFIX + vehicleId;
    }

    /**
     * 缓存读取结果：hit=false 表示未命中（或缓存不可用）；hit=true 且 value=null 表示命中了空值标记。
     */
    public record CacheResult<T>(boolean hit, T value) {
        public static <T> CacheResult<T> miss() {
            return new CacheResult<>(false, null);
        }

        public static <T> CacheResult<T> hit(T value) {
            return new CacheResult<>(true, value);
        }
    }

    /**
     * 读取缓存。Redis 异常、JSON 解析失败都视为未命中，由调用方降级查库。
     */
    public <T> CacheResult<T> get(String key, Class<T> type) {
        if (!enabled) {
            return CacheResult.miss();
        }
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null) {
                return CacheResult.miss();
            }
            if (NULL_MARKER.equals(raw)) {
                return CacheResult.hit(null);
            }
            return CacheResult.hit(objectMapper.readValue(raw, type));
        } catch (Exception e) {
            log.warn("读取缓存失败，降级查库 key={}: {}", key, e.getMessage());
            return CacheResult.miss();
        }
    }

    /**
     * 写入缓存（默认使用调用方传入的 TTL）。
     */
    public void set(String key, Object value, Duration ttl) {
        if (!enabled) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("写入缓存失败 key={}: {}", key, e.getMessage());
        }
    }

    /**
     * 写入空值标记，短 TTL，用于防止缓存穿透。
     */
    public void setNull(String key, Duration ttl) {
        if (!enabled) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, NULL_MARKER, ttl);
        } catch (Exception e) {
            log.warn("写入空值缓存失败 key={}: {}", key, e.getMessage());
        }
    }

    /**
     * 删除缓存。失败只记录日志，不影响数据库写入。
     */
    public void delete(String key) {
        if (!enabled) {
            return;
        }
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("删除缓存失败 key={}: {}", key, e.getMessage());
        }
    }
}
