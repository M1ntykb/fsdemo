package com.fsdemo.common.satoken;

import cn.dev33.satoken.dao.auto.SaTokenDaoBySessionFollowObject;
import cn.dev33.satoken.util.SaFoxUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 精简版 RuoYi PlusSaTokenDao：Caffeine + Redisson，不引入 ruoyi-common。
 */
public class SaTokenDaoRedis implements SaTokenDaoBySessionFollowObject {

    private final RedissonClient redissonClient;

    private static final Cache<String, Object> CAFFEINE = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.SECONDS)
            .initialCapacity(100)
            .maximumSize(1000)
            .build();

    public SaTokenDaoRedis(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @Override
    public String get(String key) {
        Object value = CAFFEINE.get(key, k -> redissonClient.<String>getBucket(k).get());
        return value == null ? null : String.valueOf(value);
    }

    @Override
    public void set(String key, String value, long timeout) {
        if (timeout == 0 || timeout <= NOT_VALUE_EXPIRE) {
            return;
        }
        RBucket<String> bucket = redissonClient.getBucket(key);
        if (timeout == NEVER_EXPIRE) {
            bucket.set(value);
        } else {
            bucket.set(value, Duration.ofSeconds(timeout));
        }
        CAFFEINE.invalidate(key);
    }

    @Override
    public void update(String key, String value) {
        RBucket<String> bucket = redissonClient.getBucket(key);
        long ttl = bucket.remainTimeToLive();
        if (ttl == -2) {
            return;
        }
        if (ttl == -1) {
            bucket.set(value);
        } else {
            bucket.set(value, Duration.ofMillis(ttl));
        }
        CAFFEINE.invalidate(key);
    }

    @Override
    public void delete(String key) {
        redissonClient.getBucket(key).delete();
        CAFFEINE.invalidate(key);
    }

    @Override
    public long getTimeout(String key) {
        long ttlMs = redissonClient.getBucket(key).remainTimeToLive();
        if (ttlMs == -2) {
            return NOT_VALUE_EXPIRE;
        }
        if (ttlMs == -1) {
            return NEVER_EXPIRE;
        }
        return ttlMs / 1000 + 1;
    }

    @Override
    public void updateTimeout(String key, long timeout) {
        if (timeout == NEVER_EXPIRE) {
            String value = get(key);
            if (value != null) {
                redissonClient.getBucket(key).set(value);
            }
            return;
        }
        redissonClient.getBucket(key).expire(Duration.ofSeconds(timeout));
    }

    @Override
    public Object getObject(String key) {
        return CAFFEINE.get(key, k -> redissonClient.getBucket(k).get());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getObject(String key, Class<T> classType) {
        return (T) getObject(key);
    }

    @Override
    public void setObject(String key, Object object, long timeout) {
        if (timeout == 0 || timeout <= NOT_VALUE_EXPIRE) {
            return;
        }
        RBucket<Object> bucket = redissonClient.getBucket(key);
        if (timeout == NEVER_EXPIRE) {
            bucket.set(object);
        } else {
            bucket.set(object, Duration.ofSeconds(timeout));
        }
        CAFFEINE.invalidate(key);
    }

    @Override
    public void updateObject(String key, Object object) {
        RBucket<Object> bucket = redissonClient.getBucket(key);
        long ttl = bucket.remainTimeToLive();
        if (ttl == -2) {
            return;
        }
        if (ttl == -1) {
            bucket.set(object);
        } else {
            bucket.set(object, Duration.ofMillis(ttl));
        }
        CAFFEINE.invalidate(key);
    }

    @Override
    public void deleteObject(String key) {
        redissonClient.getBucket(key).delete();
        CAFFEINE.invalidate(key);
    }

    @Override
    public long getObjectTimeout(String key) {
        return getTimeout(key);
    }

    @Override
    public void updateObjectTimeout(String key, long timeout) {
        updateTimeout(key, timeout);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> searchData(String prefix, String keyword, int start, int size, boolean sortType) {
        String keyStr = prefix + "*" + keyword + "*";
        return (List<String>) CAFFEINE.get(keyStr, k -> {
            List<String> list = new ArrayList<>();
            for (String keyItem : redissonClient.getKeys().getKeysByPattern(keyStr)) {
                list.add(keyItem);
            }
            return SaFoxUtil.searchList(list, start, size, sortType);
        });
    }
}