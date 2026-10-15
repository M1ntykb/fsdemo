package com.fsdemo.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class ProductionProfileGuard {

    public ProductionProfileGuard(Environment environment) {
        boolean production = Boolean.TRUE.equals(environment.getProperty("fsdemo.production", Boolean.class, false));
        boolean h2 = false;
        for (String profile : environment.getActiveProfiles()) {
            if ("h2".equals(profile)) {
                h2 = true;
                break;
            }
        }
        if (production && h2) {
            throw new IllegalStateException("生产配置不能与 h2 同时启用");
        }
    }
}
