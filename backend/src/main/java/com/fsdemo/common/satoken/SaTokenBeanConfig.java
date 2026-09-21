package com.fsdemo.common.satoken;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpLogic;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * 对齐 RuoYi：JWT 简单模式 + Redis 会话持久化。
 * h2 profile 不装配 Redis DAO，回退 Sa-Token 默认内存实现。
 */
@Configuration
public class SaTokenBeanConfig {

    @Bean
    public StpLogic getStpLogicJwt() {
        return new StpLogicJwtForSimple();
    }

    @Bean
    @Profile("mysql")
    @ConditionalOnBean(RedissonClient.class)
    public SaTokenDao saTokenDaoRedis(RedissonClient redissonClient) {
        return new SaTokenDaoRedis(redissonClient);
    }
}
